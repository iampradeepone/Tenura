package com.tenura.app.ui

import com.tenura.app.ui.payment.hasEditsSince
import com.tenura.app.domain.ChargeLine
import com.tenura.app.domain.LeaseInfo
import com.tenura.app.domain.Money
import com.tenura.app.domain.PortfolioBuilder
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.RentStatus
import com.tenura.app.domain.TenantInfo
import com.tenura.app.domain.UnitInfo
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.LeaseField
import com.tenura.app.domain.LeaseForm
import com.tenura.app.data.SettingsEntity
import com.tenura.app.ui.dashboard.DashboardViewModel
import com.tenura.app.ui.settings.SettingsUiState
import com.tenura.app.ui.lease.AddLeaseViewModel
import com.tenura.app.ui.properties.PropertiesViewModel
import com.tenura.app.ui.units.UnitsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** JVM tests of the screen-state mapping (no device needed). */
class ScreenStateTest {

    private val today = LocalDate.of(2026, 11, 30)
    private val nov = YearMonth.of(2026, 11)

    private val portfolio = PortfolioBuilder.build(
        today = today,
        properties = listOf(PropertyInfo(1, "Residency A", PropertyKind.BUILDING), PropertyInfo(2, "Houses", PropertyKind.HOUSE)),
        units = listOf(UnitInfo(10, 1, "A-203", UnitType.BHK2), UnitInfo(11, 1, "A-202", UnitType.BHK1), UnitInfo(20, 2, "H1-G", UnitType.BHK3)),
        tenants = listOf(TenantInfo(100, "Ramesh Kumar", "9876543210"), TenantInfo(101, "Mohammed Imran", "9988776655")),
        leases = listOf(
            LeaseInfo(1, 10, 100, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 12, 15), null, nov, Money.rupees(18_500), 0, 0, 18, 0),
            LeaseInfo(2, 20, 101, LocalDate.of(2026, 5, 1), null, null, nov, Money.rupees(14_000), 0, 0, 5, 0),
        ),
        charges = listOf(
            1L to ChargeLine(1, nov, Money.rupees(18_500), 0, LocalDate.of(2026, 11, 18)),
            2L to ChargeLine(2, nov, Money.rupees(14_000), 0, LocalDate.of(2026, 11, 5)),
        ),
        payments = emptyList(),
    )

    @Test fun dashboardStateBuildsRemindersAndAlerts() {
        val s = DashboardViewModel.toState(portfolio, "Lakeview Rentals", "ssh@upi", nov)
        assertFalse(s.loading)
        assertTrue(s.hasTenants)
        assertEquals(Money.rupees(32_500), s.summary.expected)
        assertEquals(2, s.attention.size)
        assertEquals("Mohammed Imran", s.attention.first().tenantName) // 25 days late beats 12
        assertTrue(s.attention.first().reminderUrl.startsWith("https://wa.me/919988776655?text="))
        assertEquals(1, s.alerts.size)
        assertEquals("Agreement ends in 15 days", s.alerts.single().message)
        assertFalse(s.canGoForward)
        assertEquals(6, s.trend.size)
        assertEquals(nov, s.trend.last().period)
    }

    @Test fun dashboardOlderMonthCanGoForward() {
        val s = DashboardViewModel.toState(portfolio, "SSH", "", YearMonth.of(2026, 3))
        assertTrue(s.canGoForward)
        assertEquals(YearMonth.of(2026, 3), s.trend.last().period)
    }

    @Test fun unitsStateFiltersByPropertyAndStatus() {
        val all = UnitsViewModel.build(portfolio, null, null)
        assertEquals(3, all.totalUnits)
        assertEquals(2, all.occupied)

        val residency = UnitsViewModel.build(portfolio, 1, null)
        assertEquals(listOf("A-202", "A-203"), residency.tiles.map { it.label })
        assertEquals("Residency A", residency.selectedName)

        val vacant = UnitsViewModel.build(portfolio, null, RentStatus.VACANT)
        assertEquals(listOf("A-202"), vacant.tiles.map { it.label })
        assertEquals("Ready to let", vacant.tiles.single().amountText)

        val overdue = UnitsViewModel.build(portfolio, 1, RentStatus.OVERDUE)
        assertEquals("₹18,500 due", overdue.tiles.single().amountText)
    }

    @Test fun unitsStateGroupsByFloor() {
        val residency = UnitsViewModel.build(portfolio, 1, null)
        val section = residency.sections.single()
        assertEquals("Residency A", section.propertyName)
        assertEquals(listOf(2), section.floors.map { it.floor })              // A-202, A-203 are on the 2nd floor
        assertEquals("2nd floor", section.floors.single().label)
        assertEquals("Vacant", residency.tiles.first { it.label == "A-202" }.occupant)
    }

    @Test fun unitTilesTwoPerRowOnPhones() {
        assertEquals(2, com.tenura.app.ui.units.UnitsGrid.columns(262f, largeText = false))   // typical phone
        assertEquals(3, com.tenura.app.ui.units.UnitsGrid.columns(520f, largeText = false))   // tablet
        assertEquals(2, com.tenura.app.ui.units.UnitsGrid.columns(262f, largeText = true))
        assertEquals(1, com.tenura.app.ui.units.UnitsGrid.columns(200f, largeText = true))
    }

    @Test fun dashboardStateHasTodayAndQuickPay() {
        val s = DashboardViewModel.toState(portfolio, "SSH", "", YearMonth.of(2026, 11))
        assertEquals(s.attention.count { it.status.status == RentStatus.OVERDUE }, s.today.overdue)
        assertTrue(s.attention.all { it.quickPay == null || it.quickPay!!.amount == it.amount })
    }

    @Test fun unitsStateIgnoresDeletedPropertySelection() {
        val s = UnitsViewModel.build(portfolio, 999, null)
        assertEquals(null, s.selectedPropertyId)
        assertEquals(3, s.tiles.size)
    }

    @Test fun bulkUnitLabelsAreParsed() {
        assertEquals(listOf("101", "102", "103", "Ground floor"), PropertiesViewModel.parseLabels("101, 102,103 ,\nGround floor, 101"))
        assertTrue(PropertiesViewModel.parseLabels(" , ,").isEmpty())
    }

    @Test fun onlyChangedFieldsLoseTheirErrors() {
        val a = LeaseForm(tenantName = "R", phone = "123")
        assertEquals(setOf(LeaseField.NAME), AddLeaseViewModel.changedFields(a, a.copy(tenantName = "Ra")))
        assertTrue(AddLeaseViewModel.changedFields(a, a).isEmpty())
        // Changing the start date can fix end-date and billing errors too.
        assertTrue(AddLeaseViewModel.changedFields(a, a.copy(startDate = LocalDate.of(2026, 1, 1))).containsAll(setOf(LeaseField.START, LeaseField.END, LeaseField.BILLING_START)))
    }

    @Test fun settingsShowsNextReceiptNumber() {
        val year = LocalDate.now().year
        assertEquals("RCPT/$year/0001", SettingsUiState().nextReceipt)
        val state = SettingsUiState(settings = SettingsEntity(receiptPrefix = "SSH", receiptYear = year, receiptSequence = 42))
        assertEquals("SSH/$year/0043", state.nextReceipt)
        assertEquals(42, state.issuedThisYear)
        val lastYear = SettingsUiState(settings = SettingsEntity(receiptPrefix = "SSH", receiptYear = year - 1, receiptSequence = 300))
        assertEquals("SSH/$year/0001", lastYear.nextReceipt)
        assertEquals(0, lastYear.issuedThisYear)
    }

    // ---------------------------------------------------------------- Phase 2

    @Test fun financeStateForYearAndMonth() {
        val expenses = listOf(
            com.tenura.app.domain.ExpenseLine(1, 1, com.tenura.app.domain.ExpenseCategory.REPAIRS, Money.rupees(2_000), today, com.tenura.app.domain.PaymentMode.CASH),
            com.tenura.app.domain.ExpenseLine(2, null, com.tenura.app.domain.ExpenseCategory.OTHER, Money.rupees(500), LocalDate.of(2025, 1, 1), com.tenura.app.domain.PaymentMode.CASH),
        )
        val s = com.tenura.app.ui.finance.FinanceViewModel.build(
            portfolio, expenses, com.tenura.app.domain.FinancialYear(2026), nov, com.tenura.app.receipt.PdfBusiness("SSH", "", ""),
        )
        assertEquals(listOf(1L), s.expenses.map { it.id })                       // other FY filtered out
        assertEquals(-Money.rupees(2_000), s.statement!!.net)                     // nothing received yet
        assertEquals(2, s.collection!!.rows.size)
        assertEquals(2, s.dues.size)
        assertEquals("Residency A", s.propertyName(1))
        assertEquals("General", s.propertyName(null))
    }

    @Test fun settlementBalanceIgnoresMonthsAfterMoveOut() {
        val lv = portfolio.leases.getValue(2)
        // Move-out in October: November's ₹14,000 bill will be removed.
        assertEquals(0L, com.tenura.app.ui.settlement.SettlementViewModel.balanceOn(lv, LocalDate.of(2026, 10, 31)))
        assertEquals(Money.rupees(14_000), com.tenura.app.ui.settlement.SettlementViewModel.balanceOn(lv, today))
    }

    @Test fun ledgerUpiLinkNeedsValidId() {
        val lv = portfolio.leases.getValue(2)
        val none = com.tenura.app.ui.ledger.LedgerUiState(lease = lv, businessName = "SSH", upiId = "")
        assertEquals(null, none.upiUri(100))
        val ok = none.copy(upiId = "ssh@okhdfcbank")
        assertEquals("upi://pay?pa=ssh@okhdfcbank&pn=SSH&am=14000.00&cu=INR&tn=Rent%20Nov%202026%20H1-G", ok.upiUri(Money.rupees(14_000)))
    }

    @Test fun remindAllStateBuildsMessagesAndLinks() {
        val candidates = com.tenura.app.domain.BulkReminders.candidates(portfolio, emptyMap())
        val s = com.tenura.app.ui.remind.RemindAllUiState(
            loading = false, today = today, candidates = candidates, selected = setOf(2L), businessName = "SSH",
        )
        assertEquals(listOf(2L), s.selectedCandidates.map { it.leaseId })
        assertEquals(Money.rupees(14_000), s.selectedTotal)
        val c = s.selectedCandidates.single()
        assertTrue(s.message(c).startsWith("Hi Mohammed"))
        assertTrue(s.whatsAppUrl(c).startsWith("https://wa.me/919988776655?text="))
        val firm = s.copy(tone = com.tenura.app.domain.ReminderTone.FIRM)
        assertTrue(firm.message(c).startsWith("Dear Mohammed"))
    }

    @Test fun formsKnowWhenThereIsSomethingToLose() {
        assertEquals(false, com.tenura.app.domain.LeaseForm(unitId = 3, dueDay = "10", startDate = LocalDate.of(2026, 11, 1)).hasInput)
        assertEquals(true, com.tenura.app.domain.LeaseForm(tenantName = "R").hasInput)
        val start = com.tenura.app.ui.payment.PaymentForm(leaseId = 1, amountText = "18000")
        with(com.tenura.app.ui.payment.PaymentForm(leaseId = 1, amountText = "18000", shareReceipt = false, saving = true, error = "x", paidOn = start.paidOn)) {
            assertEquals(false, hasEditsSince(start))
            assertEquals(true, copy(amountText = "5000").hasEditsSince(start))
            assertEquals(true, copy(note = "cash").hasEditsSince(start))
        }
    }
}
