package com.tenura.app.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.tenura.app.TenuraApp
import com.tenura.app.domain.OnTime
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Wakes the app at the right time even when it hasn't been opened: about 9 AM for bills and rent notifications,
 * about 2 AM for the nightly backup. WorkManager's daily jobs are kept as a back-up, but Android may hold those
 * for hours on an idle phone; an alarm that's allowed while the phone dozes fires within minutes of its time.
 * Alarms are cleared when the phone restarts or the app is updated, so they're set again then (and on every open).
 */
object OnTimeScheduler {
    private const val ACTION_RENT = "com.tenura.app.action.DAILY_RENT"
    private const val ACTION_BACKUP = "com.tenura.app.action.NIGHTLY_BACKUP"

    fun scheduleAll(context: Context) {
        schedule(context, ACTION_RENT, OnTime.next(LocalDateTime.now(), OnTime.RENT_HOUR))
        val backup = (context.applicationContext as TenuraApp).container.autoBackup.state.value
        if (backup.enabled) schedule(context, ACTION_BACKUP, OnTime.next(LocalDateTime.now(), OnTime.BACKUP_HOUR))
        else cancel(context, ACTION_BACKUP)
    }

    private fun schedule(context: Context, action: String, at: LocalDateTime) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Inexact but allowed while idle: no special "exact alarm" permission, and it still fires during Doze.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending(context, action))
    }

    private fun cancel(context: Context, action: String) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context, action))
    }

    private fun pending(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        context, action.hashCode(), Intent(context, OnTimeReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal fun handle(context: Context, action: String?) {
        val wm = WorkManager.getInstance(context)
        when (action) {
            ACTION_RENT -> wm.enqueueUniqueWork(
                "daily-rent-on-time", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<DailyRentWorker>().build(),
            )
            ACTION_BACKUP -> wm.enqueueUniqueWork(
                "auto-backup-on-time", ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<AutoBackupWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .setInputData(workDataOf(AutoBackupWorker.KEY_SCHEDULED to true))
                    .build(),
            )
        }
        scheduleAll(context)   // set tomorrow's alarm
    }
}

/** Receives the 9 AM / 2 AM alarms, and the phone restarting or the app updating (which clear alarms). */
class OnTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> OnTimeScheduler.scheduleAll(context)
            else -> OnTimeScheduler.handle(context, intent.action)
        }
    }
}
