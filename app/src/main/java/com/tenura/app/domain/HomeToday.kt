package com.tenura.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * "What needs doing now" on Home: overdue, due this week, agreements ending.
 * Each number opens the Tenants list already filtered to exactly those tenants.
 */
data class TodaySummary(
    val overdue: Int,
    val overdueAmount: Long,
    val dueThisWeek: Int,
    val dueThisWeekAmount: Long,
    val agreementsEnding: Int,
    /** Everything unpaid, late or not, including tenants who moved out. Same total as Reports › Outstanding dues. */
    val owedInAll: Long = 0,
) {
    val allClear: Boolean get() = overdue == 0 && dueThisWeek == 0 && agreementsEnding == 0

    /** "3 overdue · 2 due this week · 1 agreement ending", skipping zeros. */
    val headline: String
        get() = if (allClear) "Nothing needs doing today" else listOfNotNull(
            overdue.takeIf { it > 0 }?.let { "$it overdue" },
            dueThisWeek.takeIf { it > 0 }?.let { "$it due this week" },
            agreementsEnding.takeIf { it > 0 }?.let { if (it == 1) "1 agreement ending" else "$it agreements ending" },
        ).joinToString(" · ")
}

object TodayRules {
    const val WEEK_DAYS = 7L

    /** Not late yet, still owes something, and the due date is within the next 7 days. */
    fun dueThisWeek(status: StatusResult, today: LocalDate): Boolean {
        if (status.status != RentStatus.DUE_SOON && status.status != RentStatus.PART_PAID) return false
        val due = status.nextDue ?: return false
        return status.outstanding > 0 && ChronoUnit.DAYS.between(today, due) in 0..WEEK_DAYS
    }

    /** Agreement ended (still living there) or ends within the alert window. */
    fun endingLeaseIds(alerts: List<LeaseAlert>): Set<Long> = alerts.map { it.leaseId }.toSet()

    fun of(portfolio: Portfolio): TodaySummary {
        val active = portfolio.activeLeases
        val overdue = active.filter { it.status.status == RentStatus.OVERDUE }
        val week = active.filter { dueThisWeek(it.status, portfolio.today) }
        val ending = endingLeaseIds(portfolio.alerts).intersect(active.map { it.lease.id }.toSet())
        return TodaySummary(
            overdue = overdue.size, overdueAmount = overdue.sumOf { it.status.outstanding },
            dueThisWeek = week.size, dueThisWeekAmount = week.sumOf { it.status.outstanding },
            agreementsEnding = ending.size,
            owedInAll = portfolio.leases.values.sumOf { it.allocation.outstanding.coerceAtLeast(0) },   // one tenant's advance never hides another's dues
        )
    }
}

/** One-tap "Got paid": the amount to pre-fill and what to say. */
object QuickPay {
    /** Whole balance when something is owed; otherwise this month's total (paying ahead). */
    fun suggestedAmount(status: StatusResult, monthly: Long): Long = if (status.outstanding > 0) status.outstanding else monthly

    fun canQuickPay(isActive: Boolean, status: StatusResult, monthly: Long): Boolean = isActive && suggestedAmount(status, monthly) > 0

    /** "Record ₹18,500 from Ramesh?" */
    fun question(tenantName: String, amount: Long): String = "Record ${Money.format(amount)} from ${tenantName.trim().substringBefore(' ')}?"
}

/** The Units tab laid out like the building: floors top to bottom, units left to right. */
object FloorPlan {
    /**
     * Floor number for a unit: the floor typed for it if any ("Ground", "G", "3"), otherwise read from the
     * label ("401" → 4, "A-203" → 2, "1203" → 12, "G01" → 0). Null when it can't be told (a house, "Shop 1").
     */
    fun floorOf(label: String, floorText: String = ""): Int? {
        parseFloorText(floorText)?.let { return it }
        val l = label.trim().uppercase()
        if (Regex("^(?:[A-Z]{1,2}[- ]?)?G[- ]?\\d{1,2}$").matches(l) || l.startsWith("GF")) return 0
        val digits = Regex("\\d+").findAll(l).map { it.value }.lastOrNull() ?: return null
        if (digits.length < 3) return null
        return digits.dropLast(2).toIntOrNull()
    }

    private fun parseFloorText(text: String): Int? {
        val t = text.trim().lowercase()
        if (t.isEmpty()) return null
        if (t == "g" || t.startsWith("ground") || t == "gf") return 0
        return Regex("\\d+").find(t)?.value?.toIntOrNull()
    }

    /** "Ground floor", "1st floor", "12th floor", "Other units". */
    fun label(floor: Int?): String = when (floor) {
        null -> "Other units"
        0 -> "Ground floor"
        else -> ordinal(floor) + " floor"
    }

    /** "G", "1", "12": the big number in the floor column. */
    fun short(floor: Int?): String = when (floor) { null -> "–"; 0 -> "G"; else -> floor.toString() }

    fun ordinal(n: Int): String {
        val suffix = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
        return "$n$suffix"
    }

    /** Groups items by floor, top floor first and "other" last; units keep their order within a floor. */
    fun <T> group(items: List<T>, floorOf: (T) -> Int?): List<Pair<Int?, List<T>>> =
        items.groupBy(floorOf).entries
            .sortedWith(compareBy<Map.Entry<Int?, List<T>>> { it.key == null }.thenByDescending { it.key ?: -1 })
            .map { it.key to it.value }

    /** First name for a tile: "Ramesh Kumar" → "Ramesh"; long names are cut by the tile itself. */
    fun firstName(name: String?): String? = name?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.takeIf { it.isNotEmpty() }
}

/** The four tiles on a tenant's page. */
object TenantTiles {
    /** "Ends 31 Mar 2027 · 120 days", "Ended 2 months ago" style text for the agreement tile. */
    fun agreement(end: LocalDate?, movedOut: LocalDate?, today: LocalDate): Pair<String, String> {
        if (movedOut != null) return "Moved out" to Periods.dateLabel(movedOut)
        if (end == null) return "No end date" to "Open-ended"
        val days = ChronoUnit.DAYS.between(today, end)
        val note = when {
            days < 0 -> "Ended ${-days} ${if (days == -1L) "day" else "days"} ago"
            days == 0L -> "Ends today"
            days <= 60 -> "$days ${if (days == 1L) "day" else "days"} left · renew soon"
            else -> "$days days left"
        }
        return Periods.dateLabel(end) to note
    }

    fun endingSoon(end: LocalDate?, movedOut: LocalDate?, today: LocalDate): Boolean =
        movedOut == null && end != null && ChronoUnit.DAYS.between(today, end) <= 60
}
