package wottrich.github.io.smartchecklist.backup.drive.google

import wottrich.github.io.smartchecklist.backup.domain.BackupProvider
import wottrich.github.io.smartchecklist.backup.domain.BackupProviderOutcome
import wottrich.github.io.smartchecklist.backup.drive.google.GoogleDriveAuthorization.AuthorizationOutcome

/**
 * [BackupProvider] implementation of the Google Drive destination: composes the
 * consent-aware [GoogleDriveAuthorization] with the `appDataFolder`
 * [DriveBackupDatasource]. This is the only Drive class the backup feature can
 * reach through the neutral seam — everything else stays internal to the Drive
 * module.
 */
internal class GoogleDriveProvider(
    private val googleDriveAuthorization: GoogleDriveAuthorization,
    private val driveBackupDatasource: DriveBackupDatasource,
) : BackupProvider {

    override suspend fun connect(): BackupProviderOutcome<String?> =
        when (val outcome = googleDriveAuthorization.authorize()) {
            is AuthorizationOutcome.Granted ->
                BackupProviderOutcome.Completed(outcome.accountEmail)

            is AuthorizationOutcome.NeedsConsent ->
                BackupProviderOutcome.NeedsUserConsent

            is AuthorizationOutcome.Failed ->
                BackupProviderOutcome.Failed(outcome.exception)
        }

    override suspend fun disconnect() {
        // Best-effort by contract: revokeAccess already swallows its own errors.
        googleDriveAuthorization.revokeAccess()
    }

    override suspend fun write(content: ByteArray): BackupProviderOutcome<Unit> =
        when (val authorization = googleDriveAuthorization.authorize()) {
            is AuthorizationOutcome.Granted -> {
                val writeResult = driveBackupDatasource.write(
                    accessToken = authorization.accessToken,
                    fileName = GoogleDriveBackupConfig.BACKUP_FILE_NAME,
                    content = content
                )
                if (writeResult.isSuccess) {
                    BackupProviderOutcome.Completed(Unit)
                } else {
                    BackupProviderOutcome.Failed(toException(checkNotNull(writeResult.exceptionOrNull())))
                }
            }

            is AuthorizationOutcome.NeedsConsent -> BackupProviderOutcome.NeedsUserConsent

            is AuthorizationOutcome.Failed -> BackupProviderOutcome.Failed(authorization.exception)
        }

    override suspend fun read(): BackupProviderOutcome<ByteArray?> =
        when (val authorization = googleDriveAuthorization.authorize()) {
            is AuthorizationOutcome.Granted -> {
                val readResult = driveBackupDatasource.read(
                    accessToken = authorization.accessToken,
                    fileName = GoogleDriveBackupConfig.BACKUP_FILE_NAME
                )
                if (readResult.isSuccess) {
                    BackupProviderOutcome.Completed(readResult.getOrNull())
                } else {
                    BackupProviderOutcome.Failed(toException(checkNotNull(readResult.exceptionOrNull())))
                }
            }

            is AuthorizationOutcome.NeedsConsent -> BackupProviderOutcome.NeedsUserConsent

            is AuthorizationOutcome.Failed -> BackupProviderOutcome.Failed(authorization.exception)
        }

    /**
     * `Result.exceptionOrNull()` is `Throwable?` by contract; the provider
     * outcome carries an `Exception` — same defensive wrap the repository
     * used to apply.
     */
    private fun toException(throwable: Throwable): Exception =
        throwable as? Exception ?: Exception(throwable)
}
