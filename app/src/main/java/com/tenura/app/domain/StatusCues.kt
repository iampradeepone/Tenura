package com.tenura.app.domain

/**
 * Status that doesn't rely on colour: every status has its own shape, and every screen reader gets a full sentence.
 * Colour-blind owners (about 1 in 12 men) can tell "paid" from "overdue" by the shape alone.
 */
enum class StatusShape(val symbol: String) {
    /** ✓ in a filled circle. */
    CHECK("✓"),
    /** ! in a triangle. */
    ALERT("!"),
    /** Half-filled circle ◔. */
    HALF("◔"),
    /** Clock: due, not late yet. */
    CLOCK("◷"),
    /** Empty dashed square: nobody lives there. */
    EMPTY("□"),
}

object StatusCues {
    fun shape(status: RentStatus): StatusShape = when (status) {
        RentStatus.PAID -> StatusShape.CHECK
        RentStatus.OVERDUE -> StatusShape.ALERT
        RentStatus.PART_PAID -> StatusShape.HALF
        RentStatus.DUE_SOON -> StatusShape.CLOCK
        RentStatus.VACANT -> StatusShape.EMPTY
    }

    /** "12 days late", "1 day late"; null when not late. Shown in bold next to overdue amounts. */
    fun lateLabel(status: StatusResult): String? =
        if (status.status == RentStatus.OVERDUE && status.daysLate > 0) "${status.daysLate} ${if (status.daysLate == 1) "day" else "days"} late" else null

    /** What TalkBack reads for a tenant's rent: "Overdue by 12 days, ₹18,500 due." */
    fun spoken(status: StatusResult): String = when (status.status) {
        RentStatus.OVERDUE -> "Overdue by ${status.daysLate} ${if (status.daysLate == 1) "day" else "days"}, ${Money.format(status.outstanding)} due"
        RentStatus.PART_PAID -> "Part paid, ${Money.format(status.outstanding)} still due" + (status.nextDue?.let { " by ${Periods.dateLabel(it)}" } ?: "")
        RentStatus.DUE_SOON -> "Due" + (status.nextDue?.let { " on ${Periods.dateLabel(it)}" } ?: "") + ", ${Money.format(status.outstanding)}"
        RentStatus.PAID -> if (status.advance > 0) "Paid, ${Money.format(status.advance)} in advance" else "Paid up"
        RentStatus.VACANT -> "Vacant"
    }

    /** A whole tenant row: "Ramesh Kumar, A-203, Residency A. Overdue by 12 days, ₹18,500 due." */
    fun tenantRow(name: String, unit: String, property: String, status: StatusResult, papersMissing: Boolean = false): String =
        "$name, $unit, $property. ${spoken(status)}." + if (papersMissing) " Papers missing." else ""

    /** The collection chart: "Collection, last 6 months. Jun: 80% of ₹50,000. … Nov: 40%." */
    fun trend(summaries: List<PeriodSummary>): String =
        "Collection, last ${summaries.size} ${if (summaries.size == 1) "month" else "months"}. " + summaries.joinToString(" ") {
            "${Periods.shortLabel(it.period)}: ${it.percent}% of ${Money.format(it.expected)} collected."
        }

    /** The units bar: "14 units: 9 paid, 2 due soon, 1 part paid, 1 overdue, 1 vacant." */
    fun counts(c: StatusCounts): String =
        "${c.total} ${if (c.total == 1) "unit" else "units"}: " + listOf(
            c.paid to "paid", c.dueSoon to "due soon", c.partPaid to "part paid", c.overdue to "overdue", c.vacant to "vacant",
        ).filter { it.first > 0 }.joinToString(", ") { "${it.first} ${it.second}" }.ifEmpty { "none yet" } + "."
}
