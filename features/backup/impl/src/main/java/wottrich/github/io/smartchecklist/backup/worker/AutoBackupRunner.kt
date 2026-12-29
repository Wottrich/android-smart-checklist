package wottrich.github.io.smartchecklist.backup.worker

import wottrich.github.io.smartchecklist.backup.data.BackupPreferencesDatasource
import wottrich.github.io.smartchecklist.backup.domain.BackupError
import wottrich.github.io.smartchecklist.backup.domain.CreateBackupUseCase

/** Outcome of one headless auto-backup attempt. */
internal sealed class AutoBackupAttempt {
    data object BackedUp : AutoBackupAttempt()
    data object Retry : AutoBackupAttempt()

    /** Nothing to do — not connected/enabled anymore, or an error a background retry cannot fix. */
    data object Skipped : AutoBackupAttempt()
}

/**
 * Runs one auto-backup attempt for [BackupWorker] — the actual logic lives here so
 * it is a plain unit-testable class, with no WorkManager types.
 *
 * Skips the attempt when the user disconnected or disabled auto-backup between
 * scheduling and execution (WorkManager keeps enqueued work across process
 * restarts, so the guard must be evaluated at run time).
 */
internal class AutoBackupRunner(
    private val backupPreferencesDatasource: BackupPreferencesDatasource,
    private val createBackupUseCase: CreateBackupUseCase,
) {

    suspend fun runAttempt(): AutoBackupAttempt {
        val canRun = backupPreferencesDatasource.isConnected() &&
            backupPreferencesDatasource.isAutoBackupEnabled()
        if (!canRun) return AutoBackupAttempt.Skipped

        val backup = createBackupUseCase()
        val error = backup.exceptionOrNull()
        return when {
            error == null -> AutoBackupAttempt.BackedUp
            // Transient Drive/network failure — retrying with backoff may still succeed.
            error is BackupError.ProviderIoError -> AutoBackupAttempt.Retry
            // A background retry cannot fix the remaining failures: consent was
            // revoked outside the app (NeedsConsent) or the error is not an I/O
            // problem. The next attempt happens on the next periodic run;
            // interactive errors surface through the manual flow.
            else -> AutoBackupAttempt.Skipped
        }
    }
}
