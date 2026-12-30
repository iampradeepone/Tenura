package com.tenura.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tenura.app.TenuraApp
import com.tenura.app.domain.DueNotices
import com.tenura.app.domain.LeaseAlertKind
import com.tenura.app.domain.RentStatus
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Runs once a day (around 9 AM):
 *  1. Creates this month's rent charges (with any agreed increase) and late fees, if turned on.
 *  2. Notifies the owner about overdue rent.
 *  3. Notifies about agreements ending in 30 / 7 / 1 / 0 days, or expired (weekly reminder).
 */
class DailyRentWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as TenuraApp
        val repository = app.container.repository
        return try {
            repository.runDailyBilling()
            // The 9 AM alarm and the daily job can both run: notify only once a day.
            val marks = applicationContext.getSharedPreferences("daily_work", Context.MODE_PRIVATE)
            val today = java.time.LocalDate.now().toEpochDay()
            if (com.tenura.app.domain.OnTime.notifiedToday(marks.getLong("notifiedDay", -1), today)) return Result.success()
            marks.edit().putLong("notifiedDay", today).apply()
            val portfolio = repository.currentPortfolio()

            val overdue = portfolio.activeLeases.filter { it.status.status == RentStatus.OVERDUE }
            if (overdue.isNotEmpty() && app.container.messaging.reminders.value.notifyOverdue) {
                Notifier.showOverdue(
                    applicationContext,
                    count = overdue.size,
                    total = overdue.sumOf { it.status.outstanding },
                    firstName = overdue.maxBy { it.status.daysLate }.tenant.name.substringBefore(" "),
                    notices = DueNotices.individual(overdue.map {
                        DueNotices.Overdue(it.lease.id, it.tenant.name, it.unit.label, it.status.outstanding, it.status.daysLate)
                    }),
                )
            }

            portfolio.alerts
                .filter { alert ->
                    when (alert.kind) {
                        LeaseAlertKind.ENDING_SOON -> alert.days in setOf(30, 7, 1, 0)
                        LeaseAlertKind.EXPIRED -> alert.days % 7 == 1
                    }
                }
                .forEach { alert ->
                    val lease = portfolio.leases[alert.leaseId] ?: return@forEach
                    Notifier.showLeaseAlert(
                        applicationContext, alert.leaseId,
                        title = lease.tenant.name + " · " + lease.unit.label,
                        text = alert.message,
                    )
                }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val WORK_NAME = "daily-rent"

        fun schedule(context: Context) {
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(LocalTime.of(9, 0))
            if (!next.isAfter(now)) next = next.plusDays(1)
            val request = PeriodicWorkRequestBuilder<DailyRentWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
