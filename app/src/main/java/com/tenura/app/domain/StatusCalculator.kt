package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class StatusResult(
    val status: RentStatus,
    /** Amount still owed (0 when paid or in advance). */
    val outstanding: Long,
    /** Advance paid beyond everything owed. */
    val advance: Long = 0,
    val daysLate: Int = 0,
    /** Due date of the oldest unpaid amount, if any. */
    val nextDue: LocalDate? = null,
) {
    val shortLabel: String
        get() = when (status) {
            RentStatus.OVERDUE -> "Overdue $daysLate ${if (daysLate == 1) "day" else "days"}"
            RentStatus.DUE_SOON -> nextDue?.let { "Due " + it.dayOfMonth + " " + it.month.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() } } ?: "Due"
            RentStatus.PAID -> if (advance > 0) "Advance " + Money.format(advance) else "Paid"
            else -> status.label
        }

    companion object {
        val Vacant = StatusResult(RentStatus.VACANT, outstanding = 0)
    }
}

object StatusCalculator {

    /**
     * - No active lease -> VACANT
     * - Nothing owed -> PAID
     * - Oldest unpaid amount past its due date -> OVERDUE (with days late)
     * - Not yet due but partly paid -> PART_PAID
     * - Not yet due, nothing paid -> DUE_SOON
     */
    fun status(hasActiveLease: Boolean, allocation: Allocation, today: LocalDate): StatusResult {
        if (!hasActiveLease) return StatusResult.Vacant
        val outstanding = allocation.outstanding
        if (outstanding <= 0) {
            return StatusResult(RentStatus.PAID, outstanding = 0, advance = -outstanding)
        }
        val oldest = allocation.oldestUnpaid
            ?: return StatusResult(RentStatus.PAID, outstanding = 0)
        return when {
            today.isAfter(oldest.dueDate) -> StatusResult(
                status = RentStatus.OVERDUE,
                outstanding = outstanding,
                daysLate = ChronoUnit.DAYS.between(oldest.dueDate, today).toInt(),
                nextDue = oldest.dueDate,
            )
            oldest.paid > 0 -> StatusResult(RentStatus.PART_PAID, outstanding, nextDue = oldest.dueDate)
            else -> StatusResult(RentStatus.DUE_SOON, outstanding, nextDue = oldest.dueDate)
        }
    }
}

data class PeriodSummary(val period: YearMonth, val expected: Long, val collected: Long) {
    val pending: Long get() = (expected - collected).coerceAtLeast(0)
    /** 0..100, rounded down. 100 when nothing was expected. */
    val percent: Int get() = if (expected <= 0) 100 else ((collected * 100) / expected).toInt().coerceIn(0, 100)
}

object PeriodSummaries {
    /** Expected = all charges for the month; collected = how much of those charges payments have covered (FIFO). */
    fun forPeriod(period: YearMonth, allocations: List<Allocation>): PeriodSummary {
        var expected = 0L
        var collected = 0L
        allocations.forEach { allocation ->
            // An advance given back at move-out is not rent the owner expected to collect.
            allocation.buckets.filter { it.period == period && it.extraKind != ExtraKind.ADVANCE_REFUND }.forEach {
                expected += it.amount
                collected += it.paid
            }
        }
        return PeriodSummary(period, expected, collected)
    }

    fun trend(endPeriod: YearMonth, months: Int, allocations: List<Allocation>): List<PeriodSummary> =
        (months - 1 downTo 0).map { forPeriod(endPeriod.minusMonths(it.toLong()), allocations) }
}

data class StatusCounts(val paid: Int, val dueSoon: Int, val partPaid: Int, val overdue: Int, val vacant: Int) {
    val total: Int get() = paid + dueSoon + partPaid + overdue + vacant

    companion object {
        fun of(statuses: List<RentStatus>) = StatusCounts(
            paid = statuses.count { it == RentStatus.PAID },
            dueSoon = statuses.count { it == RentStatus.DUE_SOON },
            partPaid = statuses.count { it == RentStatus.PART_PAID },
            overdue = statuses.count { it == RentStatus.OVERDUE },
            vacant = statuses.count { it == RentStatus.VACANT },
        )
    }
}
