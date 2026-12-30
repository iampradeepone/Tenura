package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** End-to-end check of the dashboard numbers from raw records. */
class PortfolioTest {

    private val today = LocalDate.of(2026, 11, 30)
    private val nov = YearMonth.of(2026, 11)

    private val residency = PropertyInfo(1, "Residency A", PropertyKind.BUILDING)
    private val house = PropertyInfo(2, "House 2", PropertyKind.HOUSE)
    private val units = listOf(
        UnitInfo(10, 1, "A-203", UnitType.BHK2),
        UnitInfo(11, 1, "A-10", UnitType.BHK1),
        UnitInfo(12, 1, "A-2", UnitType.RK1),
        UnitInfo(20, 2, "Ground", UnitType.BHK3),
    )
    private val tenants = listOf(
        TenantInfo(100, "Ramesh Kumar", "9876543210"),
        TenantInfo(101, "Priya Sharma", "9123456780"),
        TenantInfo(102, "Mohammed Imran", "9988776655"),
        TenantInfo(103, "Old Tenant", "9000000000"),
    )

    private fun lease(id: Long, unit: Long, tenant: Long, rent: Int, due: Int, endedOn: LocalDate? = null, end: LocalDate? = null) = LeaseInfo(
        id = id, unitId = unit, tenantId = tenant, startDate = LocalDate.of(2026, 5, 1), endDate = end, endedOn = endedOn,
        billingStart = YearMonth.of(2026, 11), rent = Money.rupees(rent.toLong()), maintenance = 0, deposit = 0, dueDay = due, openingBalance = 0,
    )

    private val leases = listOf(
        lease(1, 10, 100, 18_500, 18, end = LocalDate.of(2026, 12, 20)),  // overdue
        lease(2, 11, 101, 12_000, 5),                                      // paid
        lease(3, 20, 102, 14_000, 30),                                     // part paid, not yet due... due 30 = today
        lease(4, 12, 103, 8_000, 5, endedOn = LocalDate.of(2026, 10, 31)), // moved out -> unit vacant
    )

    private fun charge(id: Long, rent: Int, due: Int) =
        ChargeLine(id, nov, Money.rupees(rent.toLong()), 0, LocalDate.of(2026, 11, due))

    private val charges = listOf(
        1L to charge(1, 18_500, 18),
        2L to charge(2, 12_000, 5),
        3L to charge(3, 14_000, 30),
    )
    private val payments = listOf(
        2L to PaymentLine(1, Money.rupees(12_000), LocalDate.of(2026, 11, 4), PaymentMode.CASH, "", "RCPT/2026/0001", false),
        3L to PaymentLine(2, Money.rupees(5_000), LocalDate.of(2026, 11, 25), PaymentMode.UPI, "x", "RCPT/2026/0002", false),
    )

    private val portfolio = PortfolioBuilder.build(today, listOf(residency, house), units, tenants, leases, charges, payments)

    @Test fun statusesPerUnit() {
        val byLabel = portfolio.units.associate { it.unit.label to it.status.status }
        assertEquals(RentStatus.OVERDUE, byLabel["A-203"])
        assertEquals(RentStatus.PAID, byLabel["A-10"])
        assertEquals(RentStatus.VACANT, byLabel["A-2"])
        assertEquals(RentStatus.PART_PAID, byLabel["Ground"])
    }

    @Test fun unitsAreSortedNaturallyWithinProperty() {
        assertEquals(listOf("Ground", "A-2", "A-10", "A-203"), portfolio.units.map { it.unit.label })
    }

    @Test fun monthSummary() {
        val s = portfolio.summary(nov)
        assertEquals(Money.rupees(44_500), s.expected)
        assertEquals(Money.rupees(17_000), s.collected)
        assertEquals(38, s.percent)
        assertEquals(Money.rupees(27_500), portfolio.totalOutstanding())
    }

    @Test fun countsAndFilterByProperty() {
        val all = portfolio.counts()
        assertEquals(StatusCounts(paid = 1, dueSoon = 0, partPaid = 1, overdue = 1, vacant = 1), all)
        assertEquals(3, portfolio.counts(propertyId = 1).total)
    }

    @Test fun needsAttentionMostUrgentFirst() {
        assertEquals(listOf("Ramesh Kumar", "Mohammed Imran"), portfolio.needsAttention().map { it.tenant.name })
    }

    @Test fun endedLeaseIsKeptForHistoryButNotActive() {
        assertTrue(portfolio.leases.containsKey(4))
        assertEquals(3, portfolio.activeLeases.size)
        assertNull(portfolio.units.single { it.unit.label == "A-2" }.lease)
    }

    @Test fun leaseAlertsForActiveLeases() {
        assertEquals(listOf(1L), portfolio.alerts.map { it.leaseId })
    }

    @Test fun oldestUnpaidPeriodIsUsedForReminders() {
        assertEquals(nov, portfolio.leases.getValue(1).oldestUnpaidPeriod)
        assertNull(portfolio.leases.getValue(2).oldestUnpaidPeriod)
    }

    @Test fun recordsWithMissingParentsAreIgnoredSafely() {
        val p = PortfolioBuilder.build(today, listOf(residency), units, tenants, leases, charges, payments)
        assertTrue(p.units.none { it.property.id == 2L })
        assertTrue(p.leases.values.none { it.unit.id == 20L })
    }

    @Test fun emptyPortfolio() {
        val p = PortfolioBuilder.build(today, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        assertTrue(p.isEmpty)
        assertEquals(100, p.summary(nov).percent)
        assertTrue(p.needsAttention().isEmpty())
    }

    // ---------------------------------------------------------------- v3.7: Home "Today", quick pay

    @Test fun todaySummaryCountsWhatNeedsDoing() {
        val t = TodayRules.of(portfolio)
        assertEquals(1, t.overdue)
        assertEquals(Money.rupees(18_500), t.overdueAmount)
        assertEquals(1, t.dueThisWeek)                 // part paid, due today
        assertEquals(Money.rupees(9_000), t.dueThisWeekAmount)
        assertEquals(1, t.agreementsEnding)            // ends 20 Dec
        assertEquals("1 overdue · 1 due this week · 1 agreement ending", t.headline)
    }

    @Test fun dueThisWeekIgnoresFarDates() {
        val farDue = StatusResult(RentStatus.DUE_SOON, Money.rupees(10_000), nextDue = today.plusDays(8))
        val soon = farDue.copy(nextDue = today.plusDays(7))
        assertEquals(false, TodayRules.dueThisWeek(farDue, today))
        assertEquals(true, TodayRules.dueThisWeek(soon, today))
        assertEquals(false, TodayRules.dueThisWeek(soon.copy(outstanding = 0), today))
        assertEquals("Nothing needs doing today", TodaySummary(0, 0, 0, 0, 0).headline)
        assertEquals("2 agreements ending", TodaySummary(0, 0, 0, 0, 2).headline)
    }

    @Test fun quickPayPrefillsTheBalance() {
        val owes = StatusResult(RentStatus.OVERDUE, Money.rupees(18_500), daysLate = 12)
        assertEquals(Money.rupees(18_500), QuickPay.suggestedAmount(owes, Money.rupees(18_500)))
        assertEquals(Money.rupees(12_000), QuickPay.suggestedAmount(StatusResult(RentStatus.PAID, 0), Money.rupees(12_000)))
        assertEquals(false, QuickPay.canQuickPay(false, owes, 100))
        assertEquals(false, QuickPay.canQuickPay(true, StatusResult(RentStatus.PAID, 0), 0))   // lease with nothing monthly
        assertEquals("Record ₹18,500 from Ramesh?", QuickPay.question("Ramesh Kumar", Money.rupees(18_500)))
    }

    /** Older versions saved the first bill as due on the due day even when the tenant moved in later. */
    @Test fun savedBillsDueBeforeMoveInAreNotOverdueAndGetNoLateFee() {
        val moved = lease(9, 10, 100, 18_500, 5).copy(startDate = today)
        val p = PortfolioBuilder.build(today, listOf(residency), units, tenants, listOf(moved), listOf(9L to charge(9, 18_500, 5)), emptyList())
        val view = p.leases.getValue(9)
        assertEquals(RentStatus.DUE_SOON, view.status.status)
        assertEquals(today, view.status.nextDue)
        val policy = LateFeePolicy(enabled = true, graceDays = 5, type = LateFeeType.FIXED, value = Money.rupees(500), appliesFrom = nov)
        assertTrue(LateFees.plan(policy, listOf(9L to view.allocation), emptySet(), today).isEmpty())
    }

    private fun pay(id: Long, rupees: Int, on: LocalDate, reversed: Boolean = false) =
        PaymentLine(id, Money.rupees(rupees.toLong()), on, PaymentMode.CASH, "", "R$id", reversed)

    private fun oneLease(charges: List<ChargeLine>, payments: List<PaymentLine>) = PortfolioBuilder.build(
        today, listOf(residency), units, tenants, listOf(lease(1, 10, 100, 10_000, 5)), charges.map { 1L to it }, payments.map { 1L to it },
    ).leases.getValue(1)

    private fun bill(month: Int) = ChargeLine(month.toLong(), YearMonth.of(2026, month), Money.rupees(10_000), 0, LocalDate.of(2026, month, 5))

    @Test fun paymentWithNothingDueIsForTheNextUnpaidMonth() {
        val paid = oneLease(listOf(bill(11)), listOf(pay(1, 10_000, today)))
        assertEquals(YearMonth.of(2026, 12), paid.nextPaymentPeriod(today))
        val alreadyAdvanced = oneLease(listOf(bill(11)), listOf(pay(1, 20_000, today)))
        assertEquals(YearMonth.of(2027, 1), alreadyAdvanced.nextPaymentPeriod(today))
        assertEquals(nov, oneLease(listOf(bill(11)), emptyList()).nextPaymentPeriod(today))
    }

    @Test fun severalUnpaidMonthsAreNamedAsARange() {
        val v = oneLease(listOf(bill(9), bill(10), bill(11)), listOf(pay(1, 10_000, today)))
        assertEquals(YearMonth.of(2026, 10), v.oldestUnpaidPeriod)
        assertEquals(nov, v.latestUnpaidPeriod)
        val msg = ReminderSettings().message("Ramesh Kumar", "A-1", v.status.outstanding, v.oldestUnpaidPeriod, 25, "S", "owner@upi", until = v.latestUnpaidPeriod)
        assertTrue(msg, msg.contains("📅 Months: *October to November 2026*"))
        assertTrue(msg, msg.contains("Rent Oct-Nov 2026 A-1"))
        assertEquals("November 2026 to January 2027", Periods.rangeLabel(nov, YearMonth.of(2027, 1)))
        assertEquals("November 2026", Periods.rangeLabel(nov, nov))
    }

    @Test fun balanceAfterEachPaymentFollowsTheReceiptDate() {
        val v = oneLease(
            listOf(bill(10), bill(11)),
            listOf(pay(1, 4_000, LocalDate.of(2026, 10, 9)), pay(2, 6_000, today), pay(3, 1_000, today, reversed = true), pay(4, 15_000, today)),
        )
        assertEquals(Money.rupees(6_000), v.balanceAfter(1))   // November wasn't billed yet
        assertEquals(Money.rupees(10_000), v.balanceAfter(2))
        assertNull(v.balanceAfter(3))
        assertEquals(-Money.rupees(5_000), v.balanceAfter(4))
        assertEquals("RECEIVED", ReceiptSeal.status(false, 1))
        assertEquals("PAID", ReceiptSeal.status(false, 0))
        assertEquals("REVERSED", ReceiptSeal.status(true, 1))
    }

    @Test fun wordsFitWhatIsActuallyBilledAndWhen() {
        val row = Reports.dues(oneLeaseDue(today.plusDays(1))).single()
        assertEquals("due 1 Dec 2026", row.dueText)
        assertEquals("1 day late", Reports.dues(oneLeaseDue(today.minusDays(1))).single().dueText)
        val onlyMaintenance = ChargeLine(1, nov, 0, Money.rupees(1_000), today)
        assertEquals("November maintenance", LedgerCalculator.statement(0, today, listOf(onlyMaintenance), emptyList()).single().title)
        assertTrue(Money.isTooLarge("1300000013000"))
        assertTrue(!Money.isTooLarge("99,99,99,999.50") && !Money.isTooLarge(""))
    }

    private fun oneLeaseDue(due: LocalDate) = PortfolioBuilder.build(
        today, listOf(residency), units, tenants, listOf(lease(1, 10, 100, 10_000, 5)),
        listOf(1L to ChargeLine(1, nov, Money.rupees(10_000), 0, due)), emptyList(),
    )

    @Test fun aOneTapPaymentNamesTheMonthsItSettles() {
        val nov = this.nov
        val oct = nov.minusMonths(1)
        val rent = Money.rupees(10_000)
        fun view(vararg months: java.time.YearMonth) = PortfolioBuilder.build(
            today, listOf(residency), units, tenants, listOf(lease(1, 10, 100, 10_000, 5)),
            months.map { 1L to ChargeLine(it.hashCode().toLong(), it, rent, 0, it.atDay(5)) }, emptyList(),
        ).leases.getValue(1)
        assertEquals(nov to nov, view(nov).monthsSettledBy(rent, today))
        assertEquals(oct to nov, view(oct, nov).monthsSettledBy(rent * 2, today))
        assertNull(view(oct, nov).monthsSettledBy(rent, today))
    }

    @Test fun anAdvanceNeverHidesWhatOthersOwe() {
        val rent = Money.rupees(10_000)
        val p = PortfolioBuilder.build(
            today, listOf(residency), units, tenants, listOf(lease(1, 10, 100, 10_000, 5), lease(2, 11, 101, 10_000, 5)),
            listOf(1L to ChargeLine(1, nov, rent, 0, nov.atDay(5))),
            listOf(2L to PaymentLine(1, rent * 3, today, PaymentMode.CASH, "", "R1", false)),
        )
        assertEquals(rent, TodayRules.of(p).owedInAll)
    }
}
