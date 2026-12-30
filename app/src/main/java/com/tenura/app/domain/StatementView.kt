package com.tenura.app.domain

import java.time.YearMonth

/**
 * A tenant's statement arranged by month, so it reads like a passbook: what was billed that month,
 * what was received, and where the balance stood at the end of it.
 */
object StatementView {

    enum class MonthStatus(val label: String) {
        /** Everything billed up to the end of the month is paid. */
        CLEARED("Paid"),
        /** Some money came in, but something is still due. */
        PART_PAID("Part paid"),
        /** Nothing came in and money is due. */
        UNPAID("Unpaid"),
        /** More was paid than billed so far. */
        ADVANCE("Advance"),
    }

    data class Month(
        val month: YearMonth,
        /** Bills and other dues added this month (rent, maintenance, meter, parking, late fees, waived ones). */
        val bills: List<LedgerEntry>,
        /** Payments received this month (and reversals). */
        val payments: List<LedgerEntry>,
        /** Balance carried in from earlier months: positive = owed, negative = advance. */
        val openingBalance: Long,
        /** Balance after everything this month. */
        val closingBalance: Long,
    ) {
        val billed: Long get() = bills.sumOf { it.amount }
        val paid: Long get() = -payments.sumOf { it.amount }
        val status: MonthStatus
            get() = when {
                closingBalance < 0 -> MonthStatus.ADVANCE
                closingBalance == 0L -> MonthStatus.CLEARED
                paid > 0 -> MonthStatus.PART_PAID
                else -> MonthStatus.UNPAID
            }
    }

    /** Totals over the whole tenancy, for the summary at the top. */
    data class Totals(val billed: Long, val paid: Long, val balance: Long)

    private val billKinds = setOf(EntryKind.OPENING, EntryKind.CHARGE, EntryKind.EXTRA, EntryKind.WAIVED)

    /**
     * Groups [entries] (oldest first, as [LedgerCalculator.statement] returns them) by the month they happened in.
     * Newest month first; within a month, bills first, then payments, each in date order.
     */
    fun months(entries: List<LedgerEntry>): List<Month> {
        if (entries.isEmpty()) return emptyList()
        var balance = 0L
        val result = mutableListOf<Month>()
        entries.groupBy { YearMonth.from(it.date) }.toSortedMap().forEach { (month, list) ->
            val opening = balance
            balance = list.last().balanceAfter
            result += Month(
                month = month,
                bills = list.filter { it.kind in billKinds },
                payments = list.filter { it.kind !in billKinds },
                openingBalance = opening,
                closingBalance = balance,
            )
        }
        return result.reversed()
    }

    fun totals(entries: List<LedgerEntry>): Totals = Totals(
        billed = entries.filter { it.kind in billKinds }.sumOf { it.amount },
        paid = -entries.filter { it.kind !in billKinds }.sumOf { it.amount },
        balance = entries.lastOrNull()?.balanceAfter ?: 0L,
    )

    fun isBill(entry: LedgerEntry): Boolean = entry.kind in billKinds
}
