package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/** Short Indian amounts for headlines: ₹950, ₹9.5k, ₹38k, ₹4.2L, ₹1.3Cr. */
object MoneyCompact {
    fun format(paise: Long): String {
        val rupees = abs(paise) / 100.0
        val sign = if (paise < 0) "-" else ""
        return sign + "₹" + when {
            rupees < 1_000 -> rupees.toLong().toString()
            rupees < 10_000 -> one(rupees / 1_000) + "k"
            rupees < 1_00_000 -> (rupees / 1_000).toLong().toString() + "k"
            rupees < 1_00_00_000 -> one(rupees / 1_00_000) + "L"
            else -> one(rupees / 1_00_00_000) + "Cr"
        }
    }

    /** One decimal, dropping ".0": 4.2, 4. */
    private fun one(v: Double): String {
        val t = (v * 10).toLong() / 10.0
        return if (t == t.toLong().toDouble()) t.toLong().toString() else t.toString()
    }
}

/**
 * "Collected ₹4.2L this year, ₹38k more than this time last year." For the year in progress the comparison is
 * like for like: the same stretch of last year (1 Apr to the same date), so a half-finished year isn't compared
 * with a whole one.
 */
data class YearComparison(
    val label: String,
    val thisYear: Long,
    val lastYear: Long,
    /** True when both sides stop at the same date of their year. */
    val toDate: Boolean,
) {
    val difference: Long get() = thisYear - lastYear

    /** Change in percent, or null when last year had nothing to compare with. */
    val percent: Int? get() = if (lastYear <= 0) null else ((difference * 100) / lastYear).toInt()

    val sentence: String
        get() {
            val period = if (toDate) "this time last year" else "last year"
            val head = "Collected ${MoneyCompact.format(thisYear)} this year"
            return when {
                lastYear <= 0 && thisYear <= 0 -> "Nothing collected yet this year"
                lastYear <= 0 -> "$head — nothing to compare with $period"
                difference == 0L -> "$head, the same as $period"
                difference > 0 -> "$head, ${MoneyCompact.format(difference)} more than $period"
                else -> "$head, ${MoneyCompact.format(-difference)} less than $period"
            }
        }
}

object YearOverYear {
    /** Rent received (reversed payments left out) per property, between [from] and [to] inclusive. */
    fun collectedByProperty(portfolio: Portfolio, from: LocalDate, to: LocalDate): Map<Long, Long> {
        val out = mutableMapOf<Long, Long>()
        portfolio.leases.values.forEach { lv ->
            lv.payments.filter { !it.reversed && !it.paidOn.isBefore(from) && !it.paidOn.isAfter(to) }
                .forEach { out.merge(lv.property.id, it.amount, Long::plus) }
        }
        return out
    }

    /** Whole-portfolio comparison first (label "All properties"), then one per property, largest first. */
    fun compare(portfolio: Portfolio, fy: FinancialYear, today: LocalDate): List<Pair<Long?, YearComparison>> {
        val inProgress = !today.isBefore(fy.start) && !today.isAfter(fy.end)
        val thisEnd = if (inProgress) today else fy.end
        val last = fy.previous()
        // Same day of last year's financial year (29 Feb falls back to 28 Feb).
        val lastEnd = if (inProgress) thisEnd.minusYears(1) else last.end
        val now = collectedByProperty(portfolio, fy.start, thisEnd)
        val before = collectedByProperty(portfolio, last.start, lastEnd)
        val total = YearComparison("All properties", now.values.sum(), before.values.sum(), inProgress)
        val perProperty = portfolio.properties.map { p ->
            p.id to YearComparison(p.name, now[p.id] ?: 0, before[p.id] ?: 0, inProgress)
        }.sortedByDescending { it.second.thisYear }
        return listOf<Pair<Long?, YearComparison>>(null to total) + perProperty
    }
}

/** What's behind one bar of the Money chart: that month's payments and expenses. */
data class MonthDetail(
    val summary: MonthIncome,
    val payments: List<PaymentRow>,
    val expenses: List<ExpenseLine>,
) {
    val month get() = summary.period
    val received get() = summary.received
    val spent get() = summary.expenses
    val net get() = summary.net
    val advanceReturned = payments.filter { !it.reversed }.sumOf { it.amount } - received
    val isEmpty: Boolean get() = payments.isEmpty() && expenses.isEmpty() && advanceReturned == 0L

    companion object {
        fun of(summary: MonthIncome, payments: List<PaymentRow>, expenses: List<ExpenseLine>) = MonthDetail(
            summary,
            payments.filter { YearMonth.from(it.date) == summary.period }.sortedByDescending { it.date },
            expenses.filter { YearMonth.from(it.date) == summary.period }.sortedByDescending { it.date },
        )
    }
}
