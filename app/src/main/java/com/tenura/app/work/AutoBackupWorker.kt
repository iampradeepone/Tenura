package com.tenura.app.work

import androidx.work.workDataOf
import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tenura.app.TenuraApp
import com.tenura.app.data.RentException
import com.tenura.app.data.BackupTarget
import com.tenura.app.data.drive.DriveAuth
import com.tenura.app.data.drive.DriveException
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Nightly backup (around 2 AM, with a connection, battery not low).
 *
 * Google Drive (default): uploads a fresh ZIP of all data and documents to the app's private Drive folder, then
 * checks Drive's own checksum and size before marking it verified; keeps the newest few copies.
 * File (older setups): overwrites the file the owner chose — written on the phone, upload not confirmable.
 */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TenuraApp).container
        val prefs = container.autoBackup
        val state = prefs.state.value
        if (!state.enabled) return Result.success()
        // The 2 AM alarm and the daily job can both fire; a scheduled run skips if a backup already succeeded today.
        if (inputData.getBoolean(KEY_SCHEDULED, false) &&
            com.tenura.app.domain.OnTime.backupAlreadyDone(state.lastSuccess, System.currentTimeMillis())
        ) return Result.success()
        if (state.target == BackupTarget.DRIVE) return backUpToDrive(container)
        if (state.uri == null) return Result.success()
        if (!prefs.hasPermission()) {
            prefs.recordFailure("The app lost access to the backup file. Choose the Google Drive location again.")
            Notifier.showBackupProblem(applicationContext)
            return Result.failure()
        }
        return try {
            val size = container.backupManager.exportTo(Uri.parse(state.uri))
            prefs.recordSuccess(size)
            Result.success()
        } catch (e: Exception) {
            val message = (e as? RentException)?.message ?: "Backup couldn't be written (${e.javaClass.simpleName})"
            prefs.recordFailure(message)
            if (runAttemptCount < 3) Result.retry() else {
                Notifier.showBackupProblem(applicationContext)
                Result.failure()
            }
        }
    }

    private suspend fun backUpToDrive(container: com.tenura.app.AppContainer): Result {
        val prefs = container.autoBackup
        val account = container.driveLink.account.value
        if (account.isNullOrBlank()) {
            prefs.recordFailure("Connect your Google account to back up to Google Drive.")
            Notifier.showBackupProblem(applicationContext)
            return Result.failure()
        }
        return try {
            val auth = DriveAuth.authorize(applicationContext, account)
            val token = auth.accessToken
            if (auth.hasResolution() || token == null) {
                // Permission was withdrawn or expired: only the owner can grant it again. The app asks on next open.
                container.driveLink.markNeedsReconnect()
                prefs.recordFailure("Google Drive needs your permission again. Tap Reconnect to resume nightly backups.")
                Notifier.showDriveReconnect(applicationContext)
                return Result.failure()
            }
            container.driveLink.markConnected()
            val stored = container.driveBackup.backUp(token)
            prefs.recordVerified(stored.sizeBytes)
            Result.success()
        } catch (e: Exception) {
            prefs.recordFailure((e as? DriveException)?.message ?: "Backup to Google Drive failed (${e.javaClass.simpleName})")
            if (runAttemptCount < 3) Result.retry() else {
                Notifier.showBackupProblem(applicationContext)
                Result.failure()
            }
        }
    }

    companion object {
        private const val PERIODIC = "auto-backup"
        private const val NOW = "auto-backup-now"
        const val KEY_SCHEDULED = "scheduled"

        private val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        /**
         * Schedules (or cancels) the nightly run to match the current setting. [keepExisting] (used when the app
         * opens) leaves an already-scheduled job alone, so opening the app never pushes tonight's backup back.
         */
        fun sync(context: Context, enabled: Boolean, keepExisting: Boolean = false) {
            val wm = WorkManager.getInstance(context)
            OnTimeScheduler.scheduleAll(context)
            if (!enabled) { wm.cancelUniqueWork(PERIODIC); return }
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(LocalTime.of(2, 0))
            if (!next.isAfter(now)) next = next.plusDays(1)
            val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS)
                .setConstraints(constraints)
                .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
                .setInputData(workDataOf(KEY_SCHEDULED to true))
                .build()
            wm.enqueueUniquePeriodicWork(PERIODIC, if (keepExisting) ExistingPeriodicWorkPolicy.KEEP else ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        /** "Back up now" — runs as soon as there is a network connection. */
        fun runNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<AutoBackupWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
