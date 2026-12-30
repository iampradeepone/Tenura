package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class ReminderTone(val label: String) { GENTLE("Gentle"), FIRM("Firm") }

/** An overdue tenant who could get a reminder in a "Remind all" run. */
data class ReminderCandidate(
    val leaseId: Long,
    val tenantName: String,
    val phone: String,
    val unitLabel: String,
    val amount: Long,
    val period: YearMonth?,
    val daysLate: Int,
    val lastRemindedOn: LocalDate?,
    /** Ticked by default unless they were reminded in the last few days. */
    val selectedByDefault: Boolean,
    /** Last unpaid month, when more than one is owed. */
    val until: YearMonth? = null,
) {
    val firstName: String get() = tenantName.trim().substringBefore(" ").ifEmpty { tenantName.trim() }

    fun lastRemindedLabel(today: LocalDate): String? = lastRemindedOn?.let {
        when (val days = ChronoUnit.DAYS.between(it, today).toInt()) {
            0 -> "Reminded today"
            1 -> "Reminded yesterday"
            else -> "Reminded $days days ago"
        }
    }
}

object BulkReminders {

    /** Tenants reminded within this many days are left unticked, so nobody gets nagged every day. */
    const val QUIET_DAYS = 3

    /** Above this many days late, the firm message is suggested. */
    const val FIRM_AFTER_DAYS = 30

    fun candidates(portfolio: Portfolio, lastReminded: Map<Long, LocalDate>, quietDays: Int = QUIET_DAYS): List<ReminderCandidate> =
        portfolio.activeLeases
            .filter { it.status.status == RentStatus.OVERDUE }
            .map { lv ->
                val last = lastReminded[lv.lease.id]
                val recent = last != null && ChronoUnit.DAYS.between(last, portfolio.today) < quietDays
                ReminderCandidate(
                    leaseId = lv.lease.id, tenantName = lv.tenant.name, phone = lv.tenant.phone, unitLabel = lv.unit.label,
                    amount = lv.status.outstanding, period = lv.oldestUnpaidPeriod, daysLate = lv.status.daysLate,
                    lastRemindedOn = last, selectedByDefault = !recent, until = lv.latestUnpaidPeriod,
                )
            }
            .sortedWith(compareByDescending<ReminderCandidate> { it.daysLate }.thenByDescending { it.amount })

    fun suggestedTone(candidates: List<ReminderCandidate>): ReminderTone =
        if (candidates.isNotEmpty() && candidates.all { it.daysLate > FIRM_AFTER_DAYS }) ReminderTone.FIRM else ReminderTone.GENTLE

    fun message(c: ReminderCandidate, tone: ReminderTone, businessName: String, upiId: String): String = when (tone) {
        ReminderTone.GENTLE -> Reminder.message(c.tenantName, c.unitLabel, c.amount, c.period, businessName, upiId, until = c.until)
        ReminderTone.FIRM -> Reminder.firmMessage(c.tenantName, c.unitLabel, c.amount, c.daysLate, businessName, upiId, c.period, until = c.until)
    }
}

/**
 * Progress through a "Remind all" run. Each step opens one WhatsApp chat; when the owner comes back
 * to the app, the current tenant is marked sent and the run moves on.
 */
data class ReminderRun(
    val queue: List<Long>,
    val index: Int = 0,
    val sent: List<Long> = emptyList(),
    val skipped: List<Long> = emptyList(),
) {
    val current: Long? get() = queue.getOrNull(index)
    val next: Long? get() = queue.getOrNull(index + 1)
    val isFinished: Boolean get() = index >= queue.size
    val total: Int get() = queue.size
    /** 0..1 */
    val progress: Float get() = if (queue.isEmpty()) 1f else index.toFloat() / queue.size

    fun markSent(): ReminderRun = current?.let { copy(index = index + 1, sent = sent + it) } ?: this
    fun skip(): ReminderRun = current?.let { copy(index = index + 1, skipped = skipped + it) } ?: this
}

/** How reminder messages are worded, chosen in Settings › Reminders. */
enum class ReminderStyle(val label: String, val caption: String) {
    AUTO("Auto", "gentle, then firm"),
    GENTLE("Gentle", "always"),
    FIRM("Firm", "always");

    companion object {
        val DEFAULT = GENTLE

        fun fromName(name: String?): ReminderStyle = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** The owner's reminder preferences; used by every reminder the app writes. */
data class ReminderSettings(
    val style: ReminderStyle = ReminderStyle.DEFAULT,
    /** Add the owner's UPI ID to the message so the tenant can pay straight away. */
    val includeUpi: Boolean = true,
    /** Show the daily "rent is overdue" notification. */
    val notifyOverdue: Boolean = true,
) {
    fun toneFor(daysLate: Int): ReminderTone = when (style) {
        ReminderStyle.GENTLE -> ReminderTone.GENTLE
        ReminderStyle.FIRM -> ReminderTone.FIRM
        ReminderStyle.AUTO -> if (daysLate > AUTO_FIRM_AFTER_DAYS) ReminderTone.FIRM else ReminderTone.GENTLE
    }

    /** The reminder text for one tenant, in the chosen style. */
    fun message(
        tenantName: String, unitLabel: String, amount: Long, period: java.time.YearMonth?, daysLate: Int, businessName: String, upiId: String,
        qrAttached: Boolean = false, until: java.time.YearMonth? = null,
    ): String {
        val upi = if (includeUpi) upiId else ""
        return when (toneFor(daysLate)) {
            ReminderTone.GENTLE -> Reminder.message(tenantName, unitLabel, amount, period, businessName, upi, qrAttached, until)
            ReminderTone.FIRM -> Reminder.firmMessage(tenantName, unitLabel, amount, daysLate, businessName, upi, period, qrAttached, until)
        }
    }

    companion object {
        /** In Auto style, reminders turn firm once rent is this many days late. */
        const val AUTO_FIRM_AFTER_DAYS = 15
    }
}
