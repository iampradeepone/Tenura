package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Deposit settlement, expenses, reports, CSV export and UPI links. */
class MoneyReportsTest {

    // ---- deposit settlement ----

    @Test fun depositCoversDuesAndDeductions() {
        val r = DepositSettlement.compute(Money.rupees(50_000), Money.rupees(12_000), listOf(Deduction("Painting", Money.rupees(8_000))))
        assertEquals(Money.rupees(20_000), r.adjusted)
        assertEquals(Money.rupees(30_000), r.refund)
        assertEquals(0L, r.stillOwed)
    }

    @Test fun duesBiggerThanDepositLeaveAmountOwed() {
        val r = DepositSettlement.compute(Money.rupees(20_000), Money.rupees(26_000), emptyList())
        assertEquals(Money.rupees(20_000), r.adjusted)
        assertEquals(0L, r.refund)
        assertEquals(Money.rupees(6_000), r.stillOwed)
    }

    @Test fun advanceIsReturnedWithTheDeposit() {
        val r = DepositSettlement.compute(Money.rupees(30_000), -Money.rupees(5_000), listOf(Deduction("Cleaning", Money.rupees(2_000))))
        assertEquals(0L, r.adjusted)
        assertEquals(Money.rupees(3_000), r.advanceReturned)
        assertEquals(Money.rupees(33_000), r.refund)
        // advance smaller than deductions: the rest comes from the deposit
        val r2 = DepositSettlement.compute(Money.rupees(30_000), -Money.rupees(1_000), listOf(Deduction("Repairs", Money.rupees(4_000))))
        assertEquals(Money.rupees(3_000), r2.adjusted)
        assertEquals(Money.rupees(27_000), r2.refund)
    }

    @Test fun ledgerEndsAtStillOwedAfterSettlement() {
        listOf(Money.rupees(12_000), -Money.rupees(5_000), Money.rupees(70_000), 0L).forEach { balance ->
            val ded = Money.rupees(3_000)
            val r = DepositSettlement.compute(Money.rupees(50_000), balance, listOf(Deduction("x", ded)))
            assertEquals(r.stillOwed, balance + ded - r.adjusted + r.advanceReturned)
        }
    }

    @Test fun deductionRowsAreValidated() {
        val ok = DepositSettlement.parse(listOf("Painting" to "8,000", "" to "", " Keys " to "500")) as DepositSettlement.Parsed.Ok
        assertEquals(listOf(Deduction("Painting", Money.rupees(8_000)), Deduction("Keys", Money.rupees(500))), ok.deductions)
        assertTrue(DepositSettlement.parse(listOf("Painting" to "")) is DepositSettlement.Parsed.Error)
        assertTrue(DepositSettlement.parse(listOf("" to "500")) is DepositSettlement.Parsed.Error)
    }

    // ---- expenses ----

    private val today = LocalDate.of(2026, 11, 30)

    @Test fun expenseValidation() {
        val bad = ExpenseValidator.validate(ExpenseForm(amount = "0", date = today.plusDays(1)), today) as ExpenseValidator.Result.Invalid
        assertEquals(setOf(ExpenseField.CATEGORY, ExpenseField.AMOUNT, ExpenseField.DATE), bad.errors.keys)
        val ok = ExpenseValidator.validate(ExpenseForm(propertyId = 1, category = ExpenseCategory.REPAIRS, amount = "2,450.50", date = today, vendor = " Ravi Plumber "), today)
            as ExpenseValidator.Result.Ok
        assertEquals(245_050L, ok.expense.amount)
        assertEquals("Ravi Plumber", ok.expense.vendor)
    }

    // ---- financial year ----

    @Test fun financialYearRunsAprilToMarch() {
        assertEquals(FinancialYear(2026), FinancialYear.of(LocalDate.of(2026, 11, 30)))
        assertEquals(FinancialYear(2025), FinancialYear.of(LocalDate.of(2026, 3, 31)))
        assertEquals("FY 2026-27", FinancialYear(2026).label)
        assertEquals("FY 1999-00", FinancialYear(1999).label)
        assertEquals(12, FinancialYear(2026).range.months.size)
        assertEquals(YearMonth.of(2026, 4), FinancialYear(2026).range.months.first())
    }

    // ---- reports from a small portfolio ----

    private val nov = YearMonth.of(2026, 11)
    private val props = listOf(PropertyInfo(1, "Residency", PropertyKind.BUILDING), PropertyInfo(2, "House", PropertyKind.HOUSE))
    private val units = listOf(UnitInfo(10, 1, "A-2", UnitType.BHK1), UnitInfo(11, 1, "A-10", UnitType.BHK2), UnitInfo(20, 2, "Ground", UnitType.BHK3))
    private val tenants = listOf(TenantInfo(100, "Ramesh", "9876543210"), TenantInfo(101, "Priya", "9123456780"), TenantInfo(102, "Imran", "9988776655"))
    private fun lease(id: Long, unit: Long, tenant: Long, rent: Long, deposit: Long = 0, endedOn: LocalDate? = null) = LeaseInfo(
        id, unit, tenant, LocalDate.of(2026, 5, 1), null, endedOn, nov, Money.rupees(rent), 0, Money.rupees(deposit), 5, 0,
    )
    private fun pay(id: Long, amount: Long, on: LocalDate, mode: PaymentMode = PaymentMode.UPI, reversed: Boolean = false) =
        PaymentLine(id, Money.rupees(amount), on, mode, "", "RCPT/2026/$id", reversed)

    private val portfolio = PortfolioBuilder.build(
        today, props, units, tenants,
        listOf(lease(1, 10, 100, 10_000, deposit = 30_000), lease(2, 11, 101, 15_000, deposit = 45_000), lease(3, 20, 102, 20_000, endedOn = LocalDate.of(2026, 11, 20))),
        listOf(
            1L to ChargeLine(1, nov, Money.rupees(10_000), 0, LocalDate.of(2026, 11, 5)),
            2L to ChargeLine(2, nov, Money.rupees(15_000), 0, LocalDate.of(2026, 11, 5)),
            3L to ChargeLine(3, nov, Money.rupees(20_000), 0, LocalDate.of(2026, 11, 5)),
        ),
        listOf(
            1L to pay(1, 10_000, LocalDate.of(2026, 11, 3)),
            2L to pay(2, 5_000, LocalDate.of(2026, 11, 10)),
            2L to pay(3, 5_000, LocalDate.of(2026, 11, 11), reversed = true),
            3L to pay(4, 20_000, LocalDate.of(2026, 11, 20), mode = PaymentMode.DEPOSIT),
        ),
        listOf(3L to ExtraChargeLine(9, ExtraKind.DEDUCTION, nov, Money.rupees(2_000), LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 20), "Painting")),
    )
    private val expenses = listOf(
        ExpenseLine(1, 1, ExpenseCategory.REPAIRS, Money.rupees(3_000), LocalDate.of(2026, 11, 12), PaymentMode.CASH),
        ExpenseLine(2, 1, ExpenseCategory.PROPERTY_TAX, Money.rupees(6_000), LocalDate.of(2026, 7, 1), PaymentMode.BANK),
        ExpenseLine(3, null, ExpenseCategory.LOAN_INTEREST, Money.rupees(4_000), LocalDate.of(2026, 11, 1), PaymentMode.BANK),
        ExpenseLine(4, 2, ExpenseCategory.REPAIRS, Money.rupees(999), LocalDate.of(2025, 11, 1), PaymentMode.CASH), // previous FY
    )

    @Test fun incomeStatementPerPropertyAndMonth() {
        val s = Reports.income(portfolio, expenses, FinancialYear(2026).range)
        val residency = s.properties.first { it.propertyId == 1L }
        assertEquals(Money.rupees(15_000), residency.rentReceived)   // reversed payment excluded
        assertEquals(Money.rupees(9_000), residency.expenses)
        assertEquals(Money.rupees(20_000), s.properties.first { it.propertyId == 2L }.rentReceived)
        assertEquals("General", s.properties.last().name)
        assertEquals(Money.rupees(35_000), s.totalReceived)
        assertEquals(Money.rupees(13_000), s.totalExpenses)
        assertEquals(Money.rupees(22_000), s.net)
        assertEquals(62, s.marginPercent)
        assertEquals(Money.rupees(20_000), s.adjustedFromDeposits)
        assertEquals(Money.rupees(75_000), s.depositsHeld)            // only tenants still living there
        val novMonth = s.months.first { it.period == nov }
        assertEquals(Money.rupees(35_000), novMonth.received)
        assertEquals(Money.rupees(7_000), novMonth.expenses)
        assertEquals(ExpenseCategory.PROPERTY_TAX, s.byCategory.keys.first())
    }

    @Test fun housePropertyWorking() {
        val hp = Reports.houseProperty(Reports.income(portfolio, expenses, FinancialYear(2026).range))
        assertEquals(Money.rupees(29_000), hp.netAnnualValue)       // 35,000 − 6,000 property tax
        assertEquals(Money.rupees(8_700), hp.standardDeduction)      // 30%
        assertEquals(Money.rupees(16_300), hp.taxable)               // − 4,000 loan interest
    }

    @Test fun collectionReportForMonth() {
        val r = Reports.collection(portfolio, nov)
        assertEquals(listOf("Ground", "A-2", "A-10"), r.rows.map { it.unit })  // House before Residency, natural unit order
        // Ground: deposit covered the rent but not the painting deduction
        assertEquals(listOf(RentStatus.OVERDUE, RentStatus.PAID, RentStatus.OVERDUE), r.rows.map { it.status })
        assertEquals(Money.rupees(47_000), r.expected)   // includes the painting deduction
        assertEquals(Money.rupees(12_000), r.pending)
        assertEquals(74, r.percent)
    }

    @Test fun duesIncludeMovedOutTenants() {
        val dues = Reports.dues(portfolio)
        assertEquals(listOf("Priya", "Imran"), dues.map { it.tenant })
        assertEquals(25, dues[0].daysLate)
        assertFalse(dues[1].active)
        assertEquals(Money.rupees(2_000), dues[1].outstanding)
    }

    @Test fun paymentsRegisterMarksReversals() {
        val rows = Reports.payments(portfolio, DateRange.month(nov))
        assertEquals(listOf(1L, 2L, 3L, 4L), rows.map { it.paymentId })
        assertTrue(rows[2].reversed)
    }

    // ---- CSV ----

    @Test fun csvEscapingAndFormulaProtection() {
        assertEquals("Ramesh", Csv.text("Ramesh"))
        assertEquals("\"Kumar, R\"", Csv.text("Kumar, R"))
        assertEquals("\"He said \"\"hi\"\"\"", Csv.text("He said \"hi\""))
        assertEquals("'=SUM(A1)", Csv.text("=SUM(A1)"))
        assertEquals("'+91 98765", Csv.text("+91 98765"))
        assertEquals("line one line two", Csv.text("line one\nline two"))
        assertEquals("18500.50", Csv.amount(1_850_050))
        assertEquals("-12.05", Csv.amount(-1_205))
    }

    @Test fun csvExportsHaveBomHeaderAndTotals() {
        val csv = Exports.collectionCsv(Reports.collection(portfolio, nov))
        assertTrue(csv.startsWith(Csv.BOM + "Property,Unit,Tenant,"))
        val lines = csv.removePrefix(Csv.BOM).trimEnd().split("\r\n")
        assertEquals(5, lines.size)
        assertEquals("Total,,,47000.00,35000.00,12000.00,", lines.last())
        val dues = Exports.duesCsv(Reports.dues(portfolio))
        assertTrue(dues.contains("Imran,'+91 99887 76655,Ground,House,Moved out,2026-11-20,10,2000.00"))
    }

    // ---- UPI ----

    @Test fun upiIdValidation() {
        assertTrue(Upi.isValidId("lakeview@okhdfcbank"))
        assertTrue(Upi.isValidId("98765.43210@ybl"))
        assertFalse(Upi.isValidId("no-at-sign"))
        assertFalse(Upi.isValidId("a b@upi"))
        assertFalse(Upi.isValidId("@upi"))
    }

    @Test fun upiPayLink() {
        assertEquals(
            "upi://pay?pa=lakeview@okhdfcbank&pn=Lakeview%20Rentals&am=12500.00&cu=INR&tn=Rent%20Nov%202026%20A-101",
            Upi.payUri("lakeview@okhdfcbank", "Lakeview Rentals", Money.rupees(12_500), Upi.rentNote("A-101", "Nov 2026")),
        )
        assertEquals("upi://pay?pa=xy@ybl&pn=S%26S&cu=INR", Upi.payUri("xy@ybl", "S&S", null, ""))
        assertEquals("1250.05", Upi.amountText(125_005))
    }

    @Test fun upiPreviewNeverFailsOnAHalfTypedId() {
        // The UPI sheet draws a QR while the owner types or deletes characters; half-typed IDs must not crash it.
        for (typed in listOf("", "r", "ram@", "ram@o", "@ybl", "ram@ybl@")) assertNull(Upi.payUriOrNull(typed, "Lakeview", null, "Rent"))
        assertEquals(Upi.payUri("ram@ybl", "Lakeview", null, "Rent"), Upi.payUriOrNull("ram@ybl", "Lakeview", null, "Rent"))
    }
}
