package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LedgerAndStatusTest {

    private val rent = Money.rupees(18_500)
    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val octCharge = ChargeLine(1, oct, Money.rupees(17_000), Money.rupees(1_500), LocalDate.of(2026, 10, 18))
    private val novCharge = ChargeLine(2, nov, Money.rupees(17_000), Money.rupees(1_500), LocalDate.of(2026, 11, 18))
    private val openingDue = LocalDate.of(2026, 10, 1)

    private fun pay(id: Long, amount: Long, on: LocalDate, reversed: Boolean = false) =
        PaymentLine(id, amount, on, PaymentMode.UPI, "REF$id", "RCPT/2026/000$id", reversed)

    // ---- balance & allocation ----

    @Test fun balanceIsChargesMinusPayments() {
        val payments = listOf(pay(1, rent, LocalDate.of(2026, 10, 16)))
        assertEquals(rent, LedgerCalculator.balance(0, listOf(octCharge, novCharge), payments))
    }

    @Test fun reversedPaymentsDoNotCount() {
        val payments = listOf(pay(1, rent, LocalDate.of(2026, 10, 16), reversed = true))
        assertEquals(rent * 2, LedgerCalculator.balance(0, listOf(octCharge, novCharge), payments))
    }

    @Test fun paymentsAreAppliedOldestFirst() {
        val payments = listOf(pay(1, Money.rupees(25_000), LocalDate.of(2026, 11, 20)))
        val a = LedgerCalculator.allocate(Money.rupees(2_000), openingDue, listOf(novCharge, octCharge), payments)
        assertEquals(listOf(null, oct, nov), a.buckets.map { it.period })
        assertEquals(Money.rupees(2_000), a.buckets[0].paid)
        assertEquals(rent, a.buckets[1].paid)
        assertEquals(Money.rupees(4_500), a.buckets[2].paid)
        assertEquals(Money.rupees(14_000), a.outstanding)
        assertEquals(nov, a.oldestUnpaid?.period)
    }

    @Test fun overpaymentBecomesCredit() {
        val payments = listOf(pay(1, Money.rupees(40_000), LocalDate.of(2026, 11, 1)))
        val a = LedgerCalculator.allocate(0, openingDue, listOf(octCharge, novCharge), payments)
        assertEquals(Money.rupees(3_000), a.credit)
        assertEquals(-Money.rupees(3_000), a.outstanding)
        assertNull(a.oldestUnpaid)
    }

    @Test fun negativeOpeningBalanceIsAdvance() {
        val a = LedgerCalculator.allocate(-Money.rupees(5_000), openingDue, listOf(novCharge), emptyList())
        assertEquals(Money.rupees(13_500), a.outstanding)
    }

    // ---- status ----

    private val today = LocalDate.of(2026, 11, 30)

    @Test fun vacantWhenNoActiveLease() {
        val a = LedgerCalculator.allocate(0, openingDue, emptyList(), emptyList())
        assertEquals(RentStatus.VACANT, StatusCalculator.status(false, a, today).status)
    }

    @Test fun paidWhenNothingOwed() {
        val a = LedgerCalculator.allocate(0, openingDue, listOf(octCharge), listOf(pay(1, rent, LocalDate.of(2026, 10, 16))))
        val s = StatusCalculator.status(true, a, today)
        assertEquals(RentStatus.PAID, s.status)
        assertEquals(0L, s.outstanding)
        assertEquals("Paid", s.shortLabel)
    }

    @Test fun paidWithAdvanceShowsAdvance() {
        val a = LedgerCalculator.allocate(0, openingDue, listOf(octCharge), listOf(pay(1, rent + Money.rupees(500), LocalDate.of(2026, 10, 16))))
        val s = StatusCalculator.status(true, a, today)
        assertEquals(RentStatus.PAID, s.status)
        assertEquals(Money.rupees(500), s.advance)
        assertEquals("Advance ₹500", s.shortLabel)
    }

    @Test fun overdueCountsDaysFromOldestUnpaidDueDate() {
        val a = LedgerCalculator.allocate(0, openingDue, listOf(octCharge, novCharge), listOf(pay(1, rent, LocalDate.of(2026, 10, 16))))
        val s = StatusCalculator.status(true, a, today)
        assertEquals(RentStatus.OVERDUE, s.status)
        assertEquals(12, s.daysLate)
        assertEquals(rent, s.outstanding)
        assertEquals("Overdue 12 days", s.shortLabel)
    }

    @Test fun dueSoonBeforeDueDate() {
        val a = LedgerCalculator.allocate(0, openingDue, listOf(novCharge), emptyList())
        val s = StatusCalculator.status(true, a, LocalDate.of(2026, 11, 10))
        assertEquals(RentStatus.DUE_SOON, s.status)
        assertEquals("Due 18 Nov", s.shortLabel)
    }

    @Test fun onTheDueDateItIsNotYetOverdue() {
        val a = LedgerCalculator.allocate(0, openingDue, listOf(novCharge), emptyList())
        assertEquals(RentStatus.DUE_SOON, StatusCalculator.status(true, a, LocalDate.of(2026, 11, 18)).status)
        assertEquals(RentStatus.OVERDUE, StatusCalculator.status(true, a, LocalDate.of(2026, 11, 19)).status)
    }

    @Test fun partPaidBeforeDueDate() {
        val a = LedgerCalculator.allocate(0, openingDue, listOf(novCharge), listOf(pay(1, Money.rupees(9_500), LocalDate.of(2026, 11, 5))))
        val s = StatusCalculator.status(true, a, LocalDate.of(2026, 11, 10))
        assertEquals(RentStatus.PART_PAID, s.status)
        assertEquals(Money.rupees(9_000), s.outstanding)
    }

    @Test fun openingArrearsAreOverdueImmediately() {
        val a = LedgerCalculator.allocate(Money.rupees(4_000), LocalDate.of(2026, 11, 1), emptyList(), emptyList())
        val s = StatusCalculator.status(true, a, LocalDate.of(2026, 11, 3))
        assertEquals(RentStatus.OVERDUE, s.status)
        assertEquals(2, s.daysLate)
    }

    // ---- statement ----

    @Test fun statementRunsChronologicallyWithRunningBalance() {
        val entries = LedgerCalculator.statement(
            opening = 0, openingDate = openingDue,
            charges = listOf(novCharge, octCharge),
            payments = listOf(pay(1, rent, LocalDate.of(2026, 10, 16)), pay(2, rent, LocalDate.of(2026, 11, 2), reversed = true)),
        )
        assertEquals(listOf(EntryKind.CHARGE, EntryKind.PAYMENT, EntryKind.CHARGE, EntryKind.REVERSED_PAYMENT), entries.map { it.kind })
        assertEquals(listOf(rent, 0L, rent, rent), entries.map { it.balanceAfter })
        assertEquals("October rent", entries.first().title)
        assertEquals("UPI · REF1", entries[1].detail)
        assertEquals(0L, entries.last().amount)
    }

    @Test fun chargeOnSameDayAsPaymentIsListedFirst() {
        val entries = LedgerCalculator.statement(0, openingDue, listOf(novCharge), listOf(pay(1, rent, LocalDate.of(2026, 11, 1))))
        assertEquals(EntryKind.CHARGE, entries[0].kind)
        assertEquals(0L, entries[1].balanceAfter)
    }

    @Test fun statementIncludesOpeningBalance() {
        val entries = LedgerCalculator.statement(Money.rupees(2_000), openingDue, listOf(octCharge), emptyList())
        assertEquals(EntryKind.OPENING, entries.first().kind)
        assertEquals(Money.rupees(20_500), entries.last().balanceAfter)
    }

    // ---- period summaries ----

    @Test fun periodSummaryUsesAllocatedAmounts() {
        val lease1 = LedgerCalculator.allocate(0, openingDue, listOf(octCharge, novCharge), listOf(pay(1, rent, LocalDate.of(2026, 10, 16))))
        val lease2 = LedgerCalculator.allocate(0, openingDue,
            listOf(ChargeLine(3, nov, Money.rupees(12_000), 0, LocalDate.of(2026, 11, 5))),
            listOf(pay(2, Money.rupees(12_000), LocalDate.of(2026, 11, 4))))
        val s = PeriodSummaries.forPeriod(nov, listOf(lease1, lease2))
        assertEquals(Money.rupees(30_500), s.expected)
        assertEquals(Money.rupees(12_000), s.collected)
        assertEquals(Money.rupees(18_500), s.pending)
        assertEquals(39, s.percent)
    }

    @Test fun emptyPeriodIsHundredPercent() {
        assertEquals(100, PeriodSummary(nov, 0, 0).percent)
    }

    @Test fun trendReturnsMonthsOldestFirst() {
        val trend = PeriodSummaries.trend(nov, 3, emptyList())
        assertEquals(listOf(YearMonth.of(2026, 9), oct, nov), trend.map { it.period })
    }

    @Test fun statusCountsAddUp() {
        val c = StatusCounts.of(listOf(RentStatus.PAID, RentStatus.PAID, RentStatus.OVERDUE, RentStatus.VACANT, RentStatus.PART_PAID, RentStatus.DUE_SOON))
        assertEquals(2, c.paid); assertEquals(1, c.overdue); assertEquals(1, c.vacant)
        assertEquals(6, c.total)
        assertTrue(c.dueSoon == 1 && c.partPaid == 1)
    }
}
