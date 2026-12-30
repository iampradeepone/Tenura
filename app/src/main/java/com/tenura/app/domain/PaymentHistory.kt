package com.tenura.app.domain

import java.time.LocalDate

enum class PaymentHistoryStatus(val label: String) {
    ALL("All"), RECORDED("Recorded"), REVERSED("Reversed"),
}

fun filterPayments(
    payments: List<PaymentRow>,
    query: String = "",
    propertyId: Long? = null,
    status: PaymentHistoryStatus = PaymentHistoryStatus.ALL,
    from: LocalDate? = null,
    through: LocalDate? = null,
): List<PaymentRow> {
    val search = query.trim()
    val amount = Money.parseRupees(search)
    return payments.filter { payment ->
        (propertyId == null || payment.propertyId == propertyId) &&
            (status == PaymentHistoryStatus.ALL || payment.reversed == (status == PaymentHistoryStatus.REVERSED)) &&
            (from == null || !payment.date.isBefore(from)) &&
            (through == null || !payment.date.isAfter(through)) &&
            (search.isEmpty() || amount == payment.amount || payment.receiptNo.contains(search, ignoreCase = true) ||
                payment.reference.contains(search, ignoreCase = true) || payment.tenant.contains(search, ignoreCase = true))
    }
}

/** Quick date ranges for the payments filter. */
enum class PaymentDatePreset(val label: String) {
    THIS_MONTH("This month"), LAST_MONTH("Last month"), LAST_3_MONTHS("Last 3 months"), THIS_FY("This financial year");

    fun range(today: LocalDate): Pair<LocalDate, LocalDate> = when (this) {
        THIS_MONTH -> today.withDayOfMonth(1) to today.withDayOfMonth(today.lengthOfMonth())
        LAST_MONTH -> today.minusMonths(1).let { it.withDayOfMonth(1) to it.withDayOfMonth(it.lengthOfMonth()) }
        LAST_3_MONTHS -> today.minusMonths(2).withDayOfMonth(1) to today.withDayOfMonth(today.lengthOfMonth())
        THIS_FY -> FinancialYear.of(today).let { it.start to it.end }
    }

    companion object {
        /** The preset whose range is exactly [from]–[through], if any (so its chip shows as selected). */
        fun matching(from: LocalDate?, through: LocalDate?, today: LocalDate): PaymentDatePreset? =
            if (from == null || through == null) null else entries.firstOrNull { it.range(today) == (from to through) }
    }
}

/** "1 Nov – 30 Nov 2026", "From 1 Nov 2026", "Until 30 Nov 2026" for the active date filter. */
fun dateRangeLabel(from: LocalDate?, through: LocalDate?): String? = when {
    from != null && through != null ->
        if (from.year == through.year) "${from.dayOfMonth} ${from.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)} – ${Periods.dateLabel(through)}"
        else "${Periods.dateLabel(from)} – ${Periods.dateLabel(through)}"
    from != null -> "From ${Periods.dateLabel(from)}"
    through != null -> "Until ${Periods.dateLabel(through)}"
    else -> null
}

/** Money received across [rows], leaving out reversed payments. */
fun receivedTotal(rows: List<PaymentRow>): Long = rows.filterNot { it.reversed }.sumOf { it.amount }
