package wottrich.github.io.smartchecklist.backup.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Schedules/cancels the periodic auto-backup (issue #94, Phase 2).
 *
 * Kept behind an impl-level interface so the repository can drive the schedule
 * (connect/disconnect/toggle) without any WorkManager type leaking above the
 * data layer — and so tests can fake it.
 */
internal interface AutoBackupScheduler {

    /**
     * Enqueues the daily [BackupWorker] if it is not already enqueued
     * ([ExistingPeriodicWorkPolicy.KEEP] — re-scheduling must not reset the timer).
     */
    fun scheduleAutoBackup()

    fun cancelAutoBackup()
}

internal class WorkManagerAutoBackupScheduler(
    private val context: Context,
) : AutoBackupScheduler {

    override fun scheduleAutoBackup() {
        val autoBackupRequest = PeriodicWorkRequestBuilder<BackupWorker>(
            AUTO_BACKUP_INTERVAL_HOURS,
            TimeUnit.HOURS
        )
            .setConstraints(
                Constraints.Builder()
                    // Backups talk to Drive — nothing to do while offline.
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            autoBackupRequest
        )
    }

    override fun cancelAutoBackup() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    private companion object {
        /**
         * Daily cadence — enough for a checklist app; "Backup now" remains
         * available for on-demand backups at any time.
         */
        const val AUTO_BACKUP_INTERVAL_HOURS = 24L

        /** Unique name keeps a single periodic work across repeated schedules. */
        const val UNIQUE_WORK_NAME = "smart-checklist-auto-backup"
    }
}
