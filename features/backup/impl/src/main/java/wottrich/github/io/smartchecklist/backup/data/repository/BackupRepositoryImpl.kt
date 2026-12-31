package wottrich.github.io.smartchecklist.backup.data.repository

import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import wottrich.github.io.smartchecklist.backup.data.BackupPreferencesDatasource
import wottrich.github.io.smartchecklist.backup.data.backupfile.BackupFileModel
import wottrich.github.io.smartchecklist.backup.data.mapper.toBackupModel
import wottrich.github.io.smartchecklist.backup.data.mapper.toChecklistsWithTasks
import wottrich.github.io.smartchecklist.backup.data.serializer.BackupFileSerializer
import wottrich.github.io.smartchecklist.backup.data.serializer.BackupFileSerializerException
import wottrich.github.io.smartchecklist.backup.domain.BackupError
import wottrich.github.io.smartchecklist.backup.domain.BackupProvider
import wottrich.github.io.smartchecklist.backup.domain.BackupProviderOutcome
import wottrich.github.io.smartchecklist.backup.worker.AutoBackupScheduler
import wottrich.github.io.smartchecklist.coroutines.UseCase
import wottrich.github.io.smartchecklist.coroutines.base.Result
import wottrich.github.io.smartchecklist.coroutines.dispatcher.DispatchersProviders
import wottrich.github.io.smartchecklist.datasource.data.datasource.ChecklistDatasource

/**
 * Orchestrates the backup feature against a provider-neutral [BackupProvider]:
 * provider connect/disconnect, Room fetch (or restore), serialize/deserialize,
 * connection-state persistence and the auto-backup schedule sync. Which
 * destination serves the provider (Google Drive today) is a Koin registration —
 * this class never knows.
 *
 * Consent seam: `BackupError.NeedsConsent` carries no Android type on purpose —
 * the ViewModel resolves the interactive consent through the provider module's
 * own authorization seam and relaunches the action once consent is granted.
 */
internal class BackupRepositoryImpl(
    private val dispatchersProviders: DispatchersProviders,
    private val checklistDatasource: ChecklistDatasource,
    private val backupProvider: BackupProvider,
    private val backupPreferencesDatasource: BackupPreferencesDatasource,
    private val backupFileSerializer: BackupFileSerializer,
    private val autoBackupScheduler: AutoBackupScheduler,
    private val backupWriteLock: BackupWriteLock,
) : BackupRepository {

    override suspend fun getBackupStatus(): BackupStatusModel = BackupStatusModel(
        isConnected = backupPreferencesDatasource.isConnected(),
        connectedAccountEmail = backupPreferencesDatasource.getConnectedAccountEmail(),
        lastBackupDate = backupPreferencesDatasource.getLastBackupDate(),
        isAutoBackupEnabled = isAutoBackupActive()
    )

    override suspend fun connect(): Result<BackupStatusModel> {
        return when (val outcome = backupProvider.connect()) {
            is BackupProviderOutcome.Completed -> {
                // The account name is best-effort: the grant itself — not the
                // name — is what "connected" means.
                val status = withContext(dispatchersProviders.io) {
                    // A new connection may refer to a different Drive account.
                    backupPreferencesDatasource.setAutoBackupApproved(false)
                    backupPreferencesDatasource.setConnectionState(
                        connected = true,
                        connectedAccountEmail = outcome.value,
                        lastBackupDate = backupPreferencesDatasource.getLastBackupDate()
                    )
                    syncAutoBackupSchedule()
                    getBackupStatus()
                }
                Result.success(status)
            }

            BackupProviderOutcome.NeedsUserConsent ->
                Result.failure(BackupError.NeedsConsent())

            is BackupProviderOutcome.Failed ->
                Result.failure(BackupError.ProviderIoError(outcome.exception))
        }
    }

    override suspend fun disconnect(): Result<UseCase.Empty> {
        return withContext(dispatchersProviders.io) {
            backupPreferencesDatasource.setAutoBackupApproved(false)
            autoBackupScheduler.cancelAutoBackup()
            backupProvider.disconnect()
            backupPreferencesDatasource.setConnectionState(
                connected = false,
                connectedAccountEmail = null,
                lastBackupDate = null
            )
            Result.success(UseCase.Empty())
        }
    }

    override suspend fun setAutoBackupEnabled(enabled: Boolean): Result<UseCase.Empty> {
        return withContext(dispatchersProviders.io) {
            backupPreferencesDatasource.setAutoBackupEnabled(enabled)
            backupPreferencesDatasource.setAutoBackupApproved(enabled)
            syncAutoBackupSchedule()
            Result.success(UseCase.Empty())
        }
    }

    /**
     * Keeps the periodic work in step with the persisted preference — safe to call
     * repeatedly (`KEEP` never resets the schedule timer). A new connection
     * requires fresh approval before automatic writes can resume.
     */
    private fun syncAutoBackupSchedule() {
        if (isAutoBackupActive()) {
            autoBackupScheduler.scheduleAutoBackup()
        } else {
            autoBackupScheduler.cancelAutoBackup()
        }
    }

    private fun isAutoBackupActive(): Boolean =
        backupPreferencesDatasource.isConnected() &&
            backupPreferencesDatasource.isAutoBackupEnabled() &&
            backupPreferencesDatasource.isAutoBackupApproved()

    override suspend fun createBackup(): Result<UseCase.Empty> {
        return backupWriteLock.withLock { writeBackup() }
    }

    private suspend fun writeBackup(): Result<UseCase.Empty> {
        return withContext(dispatchersProviders.io) {
            val now = System.currentTimeMillis()
            val backupFile = BackupFileModel(
                createdAt = now,
                checklists = checklistDatasource.getAllChecklistsWithTasks().map { it.toBackupModel() }
            )
            val content = try {
                backupFileSerializer.serialize(backupFile).toByteArray(Charsets.UTF_8)
            } catch (exception: Exception) {
                return@withContext Result.failure(BackupError.SerializationError(exception))
            }
            when (val outcome = backupProvider.write(content)) {
                is BackupProviderOutcome.Completed -> {
                    backupPreferencesDatasource.setLastBackupDate(now)
                    Result.success(UseCase.Empty())
                }

                BackupProviderOutcome.NeedsUserConsent ->
                    Result.failure(BackupError.NeedsConsent())

                is BackupProviderOutcome.Failed ->
                    Result.failure(BackupError.ProviderIoError(outcome.exception))
            }
        }
    }

    override suspend fun restoreBackup(): Result<UseCase.Empty> {
        return withContext(dispatchersProviders.io) {
            val content: ByteArray? = when (val outcome = backupProvider.read()) {
                is BackupProviderOutcome.Completed -> outcome.value

                BackupProviderOutcome.NeedsUserConsent ->
                    return@withContext Result.failure(BackupError.NeedsConsent())

                is BackupProviderOutcome.Failed ->
                    return@withContext Result.failure(BackupError.ProviderIoError(outcome.exception))
            }
            if (content == null) {
                return@withContext Result.failure(BackupError.NoBackupFound())
            }

            val backupFile = try {
                backupFileSerializer.deserialize(content.toString(Charsets.UTF_8))
            } catch (expected: BackupFileSerializerException) {
                return@withContext Result.failure(BackupError.CorruptedBackupFile())
            } catch (exception: Exception) {
                return@withContext Result.failure(BackupError.ProviderIoError(exception))
            }

            checklistDatasource.replaceAllChecklists(backupFile.toChecklistsWithTasks())
            Result.success(UseCase.Empty())
        }
    }
}

/** Shared across repository instances so snapshots and uploads cannot overtake each other. */
internal class BackupWriteLock {
    private val mutex = Mutex()

    suspend fun <T> withLock(block: suspend () -> T): T = mutex.withLock { block() }
}
