package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** One amount a tenant owes: the opening balance or a month's charge. Payments are applied oldest-first. */
data class DueBucket(
    /** Null for the opening (previous pending) balance. */
    val period: YearMonth?,
    val dueDate: LocalDate,
    val amount: Long,
    val paid: Long,
    /** Null for the monthly rent charge and the opening balance. */
    val extraKind: ExtraKind? = null,
) {
    val unpaid: Long get() = amount - paid
    val isSettled: Boolean get() = paid >= amount
}

data class Allocation(
    val buckets: List<DueBucket>,
    /** Money paid beyond everything owed (advance). */
    val credit: Long,
) {
    val totalDue: Long get() = buckets.sumOf { it.amount }
    val totalPaid: Long get() = buckets.sumOf { it.paid } + credit
    /** Positive = tenant owes money. Negative = tenant has paid in advance. */
    val outstanding: Long get() = totalDue - totalPaid
    val oldestUnpaid: DueBucket? get() = buckets.firstOrNull { !it.isSettled }
}

enum class EntryKind { OPENING, CHARGE, EXTRA, WAIVED, PAYMENT, REVERSED_PAYMENT }

data class LedgerEntry(
    val date: LocalDate,
    val kind: EntryKind,
    val title: String,
    /** Positive for money owed (charges), negative for money received. Zero for reversed payments. */
    val amount: Long,
    val balanceAfter: Long,
    val period: YearMonth? = null,
    val paymentId: Long? = null,
    val detail: String = "",
    /** Set for extra charges (meter bills, late fees …) so they can be waived from the statement. */
    val extraId: Long? = null,
    val extraKind: ExtraKind? = null,
    /** Receipt number, for payments. */
    val receiptNo: String = "",
)

object LedgerCalculator {

    fun activePayments(payments: List<PaymentLine>): List<PaymentLine> = payments.filter { !it.reversed }

    fun activeExtras(extras: List<ExtraChargeLine>): List<ExtraChargeLine> = extras.filter { !it.waived }

    fun balance(opening: Long, charges: List<ChargeLine>, payments: List<PaymentLine>, extras: List<ExtraChargeLine> = emptyList()): Long =
        opening + charges.sumOf { it.total } + activeExtras(extras).sumOf { it.amount } - activePayments(payments).sumOf { it.amount }

    /**
     * Applies all (non-reversed) payments first-in-first-out: opening balance first,
     * then each amount owed in due-date order (monthly rent before extras due the same day).
     * Waived extras are ignored. Whatever is left over is credit.
     */
    fun allocate(
        opening: Long,
        openingDue: LocalDate,
        charges: List<ChargeLine>,
        payments: List<PaymentLine>,
        extras: List<ExtraChargeLine> = emptyList(),
    ): Allocation {
        data class Raw(val period: YearMonth?, val due: LocalDate, val amount: Long, val kind: ExtraKind?, val order: Int)
        val raw = mutableListOf<Raw>()
        charges.forEach { raw += Raw(it.period, it.dueDate, it.total, null, 0) }
        activeExtras(extras).filter { it.amount > 0 }.forEach { raw += Raw(it.period, it.dueDate, it.amount, it.kind, 1) }
        raw.sortWith(compareBy<Raw> { it.due }.thenBy { it.order }.thenBy { it.period })
        if (opening > 0) raw.add(0, Raw(null, openingDue, opening, null, -1))

        var pool = activePayments(payments).sumOf { it.amount }
        val buckets = raw.map { r ->
            val applied = minOf(pool, r.amount)
            pool -= applied
            DueBucket(period = r.period, dueDate = r.due, amount = r.amount, paid = applied, extraKind = r.kind)
        }
        // A negative opening balance (advance carried over from before) adds to the credit.
        val extraCredit = if (opening < 0) -opening else 0L
        return Allocation(buckets = buckets, credit = pool + extraCredit)
    }

    /** Chronological statement with a running balance (oldest first). */
    fun statement(
        opening: Long,
        openingDate: LocalDate,
        charges: List<ChargeLine>,
        payments: List<PaymentLine>,
        extras: List<ExtraChargeLine> = emptyList(),
    ): List<LedgerEntry> {
        data class Raw(val date: LocalDate, val order: Int, val build: (Long) -> LedgerEntry, val delta: Long)

        val raws = mutableListOf<Raw>()
        if (opening != 0L) {
            raws += Raw(openingDate, 0, { bal ->
                LedgerEntry(openingDate, EntryKind.OPENING, "Previous balance", opening, bal)
            }, opening)
        }
        charges.forEach { c ->
            val chargedOn = c.period.atDay(1)
            raws += Raw(chargedOn, 1, { bal ->
                LedgerEntry(
                    date = chargedOn, kind = EntryKind.CHARGE,
                    title = c.period.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) +
                        if (c.rent == 0L && c.maintenance > 0) " maintenance" else " rent",
                    amount = c.total, balanceAfter = bal, period = c.period,
                    detail = "Due " + Periods.dateLabel(c.dueDate),
                )
            }, c.total)
        }
        extras.forEach { e ->
            val delta = if (e.waived) 0L else e.amount
            raws += Raw(e.chargedOn, 1, { bal ->
                LedgerEntry(
                    date = e.chargedOn,
                    kind = if (e.waived) EntryKind.WAIVED else EntryKind.EXTRA,
                    title = e.title,
                    amount = delta, balanceAfter = bal, period = e.period,
                    detail = if (e.waived) "Waived" else e.detail,
                    extraId = e.id, extraKind = e.kind,
                )
            }, delta)
        }
        payments.forEach { p ->
            val delta = if (p.reversed) 0L else -p.amount
            raws += Raw(p.paidOn, 2, { bal ->
                LedgerEntry(
                    date = p.paidOn,
                    kind = if (p.reversed) EntryKind.REVERSED_PAYMENT else EntryKind.PAYMENT,
                    title = if (p.reversed) "Payment reversed" else "Payment received",
                    amount = delta, balanceAfter = bal, paymentId = p.id, receiptNo = p.receiptNo,
                    detail = listOf(p.mode.label, p.reference).filter { it.isNotBlank() }.joinToString(" · "),
                )
            }, delta)
        }

        var running = 0L
        return raws.sortedWith(compareBy<Raw> { it.date }.thenBy { it.order }).map { raw ->
            running += raw.delta
            raw.build(running)
        }
    }
}
