package com.tenura.app.work

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tenura.app.TenuraApp
import com.tenura.app.domain.DueNotices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The **Mark paid** and **Undo** buttons on a tenant's overdue notification. Runs in the background without
 * opening the app (Android asks to unlock the phone first).
 *
 * Mark paid records the tenant's whole balance as it is at that moment, in the way they usually pay, dated today,
 * with the next receipt number — the same as "Got paid" in the app. Undo reverses that payment (the receipt number
 * stays used, marked reversed, so numbers never repeat).
 */
class PaymentActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val leaseId = intent.getLongExtra(Notifier.EXTRA_LEASE, -1L)
        if (leaseId <= 0 || context.getSystemService(KeyguardManager::class.java).isDeviceLocked) return
        val app = context.applicationContext as TenuraApp
        val done = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                actions.withLock {
                    when (intent.action) {
                        Notifier.ACTION_MARK_PAID -> markPaid(context, app, leaseId)
                        Notifier.ACTION_UNDO_PAID -> undo(context, app, leaseId, intent.getLongExtra(Notifier.EXTRA_PAYMENT, -1L))
                    }
                }
            } catch (e: Exception) {
                Notifier.showDueNote(context, leaseId, "Couldn't do that", e.message ?: "Open the app to try again.")
            } finally {
                done.finish()
            }
        }
    }

    private suspend fun markPaid(context: Context, app: TenuraApp, leaseId: Long) {
        val result = app.container.repository.markBalancePaid(leaseId)
            ?: return Notifier.showNothingToRecord(context, leaseId)
        Notifier.showPaid(
            context, leaseId, result.payment.id,
            title = DueNotices.paidTitle(result.tenantName, result.payment.amountPaise),
            text = DueNotices.paidText(result.payment.receiptNo, result.mode),
        )
    }

    private suspend fun undo(context: Context, app: TenuraApp, leaseId: Long, paymentId: Long) {
        if (paymentId <= 0) return
        val repository = app.container.repository
        val receipt = repository.receiptData(paymentId)
            ?: return Notifier.showDueNote(context, leaseId, "Payment not found", "Open the app to check.")
        if (receipt.reversed) return Notifier.showDueNote(context, leaseId, "Already undone", "Receipt ${receipt.receiptNo} is reversed.")
        repository.reversePayment(paymentId, DueNotices.UNDO_REASON)
        Notifier.showDueNote(context, leaseId, "Payment undone", DueNotices.undoneText(receipt.tenantName, receipt.amount))
    }

    private companion object {
        val actions = Mutex()
    }
}
