package wottrich.github.io.smartchecklist.backup.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import org.koin.core.context.GlobalContext

/**
 * Headless auto-backup executed by WorkManager (issue #94, Phase 2).
 *
 * A thin shell by design: WorkManager instantiates workers itself through the
 * default `WorkerFactory`, whose reflection fallback requires a public
 * `(Context, WorkerParameters)` constructor — so dependencies cannot be
 * constructor-injected here. They are resolved from the Koin `GlobalContext`,
 * the same graph `SmartChecklistApplication.startKoin` started; the actual
 * backup logic lives in [AutoBackupRunner], which is unit tested.
 */
class BackupWorker(
    appContext: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(appContext, workerParameters) {

    override suspend fun doWork(): ListenableWorker.Result {
        val runner: AutoBackupRunner = GlobalContext.get().get()
        return when (runner.runAttempt(runAttemptCount)) {
            AutoBackupAttempt.BackedUp, AutoBackupAttempt.Skipped -> ListenableWorker.Result.success()
            AutoBackupAttempt.Retry -> ListenableWorker.Result.retry()
        }
    }
}
