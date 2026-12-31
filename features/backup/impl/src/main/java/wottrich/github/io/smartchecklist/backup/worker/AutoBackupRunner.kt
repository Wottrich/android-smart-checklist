package wottrich.github.io.smartchecklist.backup.worker

import wottrich.github.io.smartchecklist.backup.data.BackupPreferencesDatasource
import wottrich.github.io.smartchecklist.backup.domain.BackupError
import wottrich.github.io.smartchecklist.backup.domain.CreateBackupUseCase
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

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

    suspend fun runAttempt(runAttemptCount: Int = 0): AutoBackupAttempt {
        val canRun = backupPreferencesDatasource.isConnected() &&
            backupPreferencesDatasource.isAutoBackupEnabled() &&
            backupPreferencesDatasource.isAutoBackupApproved()
        if (!canRun) return AutoBackupAttempt.Skipped

        val backup = createBackupUseCase()
        val error = backup.exceptionOrNull()
        return when {
            error == null -> AutoBackupAttempt.BackedUp
            error is BackupError.ProviderIoError &&
                error.cause.isTransientNetworkFailure() &&
                runAttemptCount < MAX_RETRIES -> AutoBackupAttempt.Retry
            // Resume at the next periodic run for other errors or after
            // exhausting the network retry budget.
            else -> AutoBackupAttempt.Skipped
        }
    }

    private fun Throwable?.isTransientNetworkFailure(): Boolean =
        generateSequence(this) { it.cause }.take(8).any {
            it is SocketTimeoutException || it is SocketException || it is UnknownHostException
        }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
