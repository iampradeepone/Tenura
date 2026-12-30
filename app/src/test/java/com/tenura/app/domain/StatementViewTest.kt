package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The tenant statement grouped by month: bills and payments kept apart, balances carried between months. */
class StatementViewTest {
    private fun charge(id: Long, m: YearMonth, rent: Long) = ChargeLine(id, m, Money.rupees(rent), 0, m.atDay(5))
    private fun pay(id: Long, d: LocalDate, rupees: Long, reversed: Boolean = false) =
        PaymentLine(id, Money.rupees(rupees), d, PaymentMode.UPI, "UTR$id", "RCPT/2026/$id", reversed)

    private val sep = YearMonth.of(2026, 9)
    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val entries = LedgerCalculator.statement(
        0, sep.atDay(1),
        listOf(charge(1, sep, 10_000), charge(2, oct, 10_000), charge(3, nov, 10_000)),
        listOf(pay(1, LocalDate.of(2026, 9, 3), 10_000), pay(2, LocalDate.of(2026, 10, 20), 6_000), pay(3, LocalDate.of(2026, 11, 2), 3_000, reversed = true)),
        listOf(ExtraChargeLine(9, ExtraKind.PARKING, nov, Money.rupees(500), nov.atDay(1), nov.atDay(5), "Parking · Nov 2026")),
    )
    private val months = StatementView.months(entries)

    @Test fun newestMonthFirstWithBillsAndPaymentsApart() {
        assertEquals(listOf(nov, oct, sep), months.map { it.month })
        val n = months.first()
        assertEquals(listOf("November rent", "Parking · Nov 2026"), n.bills.map { it.title })
        assertEquals(listOf(EntryKind.REVERSED_PAYMENT), n.payments.map { it.kind })
        assertEquals(Money.rupees(10_500), n.billed)
        assertEquals(0L, n.paid)                        // a reversed payment doesn't count
    }

    @Test fun balancesCarryFromMonthToMonth() {
        val (n, o, s) = months
        assertEquals(0L, s.closingBalance)
        assertEquals(StatementView.MonthStatus.CLEARED, s.status)
        assertEquals(Money.rupees(4_000), o.closingBalance)
        assertEquals(StatementView.MonthStatus.PART_PAID, o.status)
        assertEquals(Money.rupees(4_000), n.openingBalance)
        assertEquals(Money.rupees(14_500), n.closingBalance)
        assertEquals(StatementView.MonthStatus.UNPAID, n.status)
    }

    @Test fun totalsAndReceiptNumbers() {
        val t = StatementView.totals(entries)
        assertEquals(Money.rupees(30_500), t.billed)
        assertEquals(Money.rupees(16_000), t.paid)
        assertEquals(Money.rupees(14_500), t.balance)
        assertEquals("RCPT/2026/1", months.last().payments.single().receiptNo)
    }

    @Test fun advanceShowsAsAdvance() {
        val e = LedgerCalculator.statement(0, sep.atDay(1), listOf(charge(1, sep, 10_000)), listOf(pay(1, LocalDate.of(2026, 9, 2), 15_000)))
        assertEquals(StatementView.MonthStatus.ADVANCE, StatementView.months(e).single().status)
        assertTrue(StatementView.months(emptyList()).isEmpty())
    }
}
