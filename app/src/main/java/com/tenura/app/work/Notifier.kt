package com.tenura.app.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tenura.app.MainActivity
import com.tenura.app.R
import com.tenura.app.domain.DueNotice
import com.tenura.app.domain.Money
import com.tenura.app.domain.OpenRequest

object Notifier {
    const val CHANNEL_DUES = "rent_dues"
    const val CHANNEL_LEASES = "lease_alerts"
    private const val ID_DUES = 1001
    private const val ID_LEASE_BASE = 2000
    private const val ID_BACKUP = 3001
    const val CHANNEL_BACKUP = "backup"

    /** Intent extra telling MainActivity which screen to open (e.g. the "Remind all" screen). */
    const val EXTRA_OPEN = "open"
    const val OPEN_REMIND_ALL = "remind_all"
    const val OPEN_BACKUP = "backup"

    /** One notification per overdue tenant (ids 4000…4999), grouped under the daily summary. */
    private const val ID_DUE_BASE = 4000
    private const val GROUP_DUES = "rent_dues_group"
    private const val PAID_CONFIRMATION = "paidConfirmation"
    const val ACTION_MARK_PAID = "com.tenura.app.MARK_PAID"
    const val ACTION_UNDO_PAID = "com.tenura.app.UNDO_PAID"
    const val EXTRA_LEASE = "leaseId"
    const val EXTRA_PAYMENT = "paymentId"

    fun dueId(leaseId: Long) = ID_DUE_BASE + (leaseId % 1000).toInt()

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DUES, "Overdue rent", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Daily summary of tenants whose rent is overdue"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_BACKUP, "Backup problems", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you if the automatic Google Drive backup stops working"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_LEASES, "Agreement renewals", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Rental agreements ending soon or expired"
            }
        )
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(context: Context, open: String? = null, requestCode: Int = 0): PendingIntent = PendingIntent.getActivity(
        context, requestCode,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { if (open != null) putExtra(EXTRA_OPEN, open) },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    fun showBackupProblem(context: Context) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Automatic backup needs attention")
            .setContentText("Your records couldn't be saved to Google Drive. Tap to fix.")
            .setContentIntent(openAppIntent(context, OPEN_BACKUP, requestCode = 2))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID_BACKUP, notification)
    }

    /** Google has withdrawn Drive permission: opening the app shows the one-tap Reconnect prompt. */
    @SuppressLint("MissingPermission")
    fun showDriveReconnect(context: Context) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Google Drive backup paused")
            .setContentText("Google needs you to confirm access again. Tap to reconnect.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Google needs you to confirm Tenura's access to its backup folder again. Tap to reconnect; " +
                    "your records stay safe on this phone meanwhile."))
            .setContentIntent(openAppIntent(context, requestCode = 3))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID_BACKUP, notification)
    }

    fun clearBackupProblem(context: Context) = NotificationManagerCompat.from(context).cancel(ID_BACKUP)

    /**
     * Daily overdue notifications. With up to [DueNotices.MAX_SINGLE] overdue tenants each gets their own
     * notification with **Mark paid** and **Remind**, bundled under a summary; with more, just the summary.
     */
    @SuppressLint("MissingPermission")
    fun showOverdue(context: Context, count: Int, total: Long, firstName: String, notices: List<DueNotice> = emptyList()) {
        if (!canNotify(context)) return
        val manager = NotificationManagerCompat.from(context)
        // Yesterday's per-tenant notices for people who have paid since.
        val keep = notices.map { dueId(it.leaseId) }.toSet()
        runCatching {
            context.getSystemService(NotificationManager::class.java)?.activeNotifications
                ?.filter { it.id in ID_DUE_BASE until ID_DUE_BASE + 1000 && it.id !in keep }
                ?.forEach { manager.cancel(it.id) }
        }
        notices.forEach { n -> manager.notify(dueId(n.leaseId), dueNotification(context, n, grouped = notices.size > 1)) }
        if (notices.size == 1) { manager.cancel(ID_DUES); return }

        val title = if (count == 1) "$firstName's rent is overdue" else "$count tenants have overdue rent"
        val text = "Total pending: ${Money.format(total)}. Tap to send reminders."
        val notification = NotificationCompat.Builder(context, CHANNEL_DUES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context))
            .addAction(0, "Remind all", openAppIntent(context, OPEN_REMIND_ALL, requestCode = 1))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicDues(context))
            .setAutoCancel(true)
            .apply { if (notices.size > 1) setGroup(GROUP_DUES).setGroupSummary(true) }
            .build()
        manager.notify(ID_DUES, notification)
    }

    /** What the lock screen shows instead of names and amounts. */
    private fun publicDues(context: Context) = NotificationCompat.Builder(context, CHANNEL_DUES)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("Rent overdue")
        .setContentText("Unlock to see who and how much")
        .build()

    private fun dueNotification(context: Context, n: DueNotice, grouped: Boolean) =
        NotificationCompat.Builder(context, CHANNEL_DUES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(n.title)
            .setContentText(n.text)
            .setContentIntent(openAppIntent(context, OpenRequest.lease(n.leaseId), requestCode = 10_000 + n.leaseId.toInt()))
            .addAction(paymentAction(context, "Mark paid", ACTION_MARK_PAID, n.leaseId))
            .addAction(0, "Remind", openAppIntent(context, OpenRequest.lease(n.leaseId), requestCode = 20_000 + n.leaseId.toInt()))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicDues(context))
            .setAutoCancel(true)
            .apply { if (grouped) setGroup(GROUP_DUES) }
            .build()

    /**
     * A button that runs in the background without opening the app. The phone must be unlocked first
     * (Android 12+), so nobody can mark rent as paid from the lock screen.
     */
    private fun paymentAction(context: Context, label: String, action: String, leaseId: Long, paymentId: Long = 0): NotificationCompat.Action {
        val intent = Intent(context, PaymentActionReceiver::class.java).setAction(action)
            .putExtra(EXTRA_LEASE, leaseId).putExtra(EXTRA_PAYMENT, paymentId)
        val pending = PendingIntent.getBroadcast(
            context, (if (action == ACTION_MARK_PAID) 30_000 else 40_000) + leaseId.toInt(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Action.Builder(0, label, pending).setAuthenticationRequired(true).build()
    }

    /** Replaces the tenant's notice after Mark paid: what was recorded, with Undo and a link to the receipt. */
    @SuppressLint("MissingPermission")
    fun showPaid(context: Context, leaseId: Long, paymentId: Long, title: String, text: String) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_DUES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .addExtras(Bundle().apply { putBoolean(PAID_CONFIRMATION, true) })
            .setContentIntent(openAppIntent(context, OpenRequest.receipt(paymentId), requestCode = 50_000 + paymentId.toInt()))
            .addAction(paymentAction(context, "Undo", ACTION_UNDO_PAID, leaseId, paymentId))
            .addAction(0, "View receipt", openAppIntent(context, OpenRequest.receipt(paymentId), requestCode = 60_000 + paymentId.toInt()))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicDues(context))
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(30 * 60_000L)
            .build()
        NotificationManagerCompat.from(context).notify(dueId(leaseId), notification)
    }

    fun showNothingToRecord(context: Context, leaseId: Long) {
        val active = context.getSystemService(NotificationManager::class.java)?.activeNotifications.orEmpty()
        if (active.any { it.id == dueId(leaseId) && it.notification.extras.getBoolean(PAID_CONFIRMATION) }) return
        showDueNote(context, leaseId, "Nothing to record", "There is no remaining balance for this tenant.")
    }

    /** A short note in place of the tenant's notice ("Nothing to record", "Payment undone"); goes away by itself. */
    @SuppressLint("MissingPermission")
    fun showDueNote(context: Context, leaseId: Long, title: String, text: String) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_DUES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context, OpenRequest.lease(leaseId), requestCode = 10_000 + leaseId.toInt()))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicDues(context))
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(8_000L)
            .build()
        NotificationManagerCompat.from(context).notify(dueId(leaseId), notification)
    }

    @SuppressLint("MissingPermission")
    fun showLeaseAlert(context: Context, leaseId: Long, title: String, text: String) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_LEASES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID_LEASE_BASE + (leaseId % 1000).toInt(), notification)
    }
}
