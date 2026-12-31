package wottrich.github.io.smartchecklist.backup.domain

/**
 * User-presentable failure causes of the backup feature. Lets the ViewModel
 * pick a localized message without knowing any backup provider detail.
 */
sealed class BackupError(exception: Exception? = null) : Exception(exception) {

    /** The user must grant the backup provider's consent interactively. */
    class NeedsConsent : BackupError()

    /** No backup file exists at the provider yet. */
    class NoBackupFound : BackupError()

    /** Any I/O failure while talking to the backup provider. */
    class ProviderIoError(exception: Exception) : BackupError(exception)

    /** The local data could not be encoded for upload. */
    class SerializationError(exception: Exception) : BackupError(exception)

    /** The stored backup file exists but cannot be parsed (or its schema is unknown). */
    class CorruptedBackupFile : BackupError()
}
