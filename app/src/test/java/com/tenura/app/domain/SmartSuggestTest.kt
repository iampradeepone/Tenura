package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SmartSuggestTest {
    private val today = LocalDate.of(2026, 11, 30)

    // ------------------------------------------------------------ words

    @Test fun pluralsReadNaturally() {
        assertEquals("1 unit", Words.plural(1, "unit"))
        assertEquals("0 units", Words.plural(0, "unit"))
        assertEquals("3 properties", Words.plural(3, "property"))
        assertEquals("1 day", Words.plural(1, "day"))
        assertEquals("2 days", Words.plural(2, "day"))
        assertEquals("2 branches", Words.plural(2, "branch"))
        assertEquals("4 people", Words.plural(4, "person", "people"))
    }

    // ------------------------------------------------------------ names

    @Test fun tidyNameFixesCaseAndSpaces() {
        assertEquals("Ramesh Kumar", SmartSuggest.tidyName("  ramesh   KUMAR "))
        assertEquals("K.R. Rao", SmartSuggest.tidyName("k.r. rao"))
        assertEquals("McDonald Dsouza", SmartSuggest.tidyName("McDonald dsouza"))
        assertEquals("Anne-Marie", SmartSuggest.tidyName("anne-marie"))
        assertEquals("", SmartSuggest.tidyName("   "))
    }

    // ------------------------------------------------------------ references

    @Test fun findsUpiUtrInABankSms() {
        val sms = "Rs.18500.00 credited to A/c XX1234 on 30-11-26 by UPI ref 433512345678. -SBI"
        assertEquals("433512345678", SmartSuggest.extractReference(sms, PaymentMode.UPI))
    }

    @Test fun ignoresPhoneNumbersAndAmountsForUpi() {
        assertNull(SmartSuggest.extractReference("Call me on 9876543210", PaymentMode.UPI))
        assertNull(SmartSuggest.extractReference("₹18,500 paid", PaymentMode.UPI))
        assertNull(SmartSuggest.extractReference("1234567890123", PaymentMode.UPI))   // 13 digits isn't a UTR
        assertNull(SmartSuggest.extractReference(null, PaymentMode.UPI))
    }

    @Test fun findsBankReferenceAndSkipsCashOrCheque() {
        assertEquals("SBIN326334512345", SmartSuggest.extractReference("NEFT ref sbin326334512345 credited", PaymentMode.BANK))
        assertEquals("433512345678", SmartSuggest.extractReference("IMPS 433512345678", PaymentMode.BANK))
        assertNull(SmartSuggest.extractReference("Transferred today, thanks", PaymentMode.BANK))
        assertNull(SmartSuggest.extractReference("433512345678", PaymentMode.CASH))
        assertNull(SmartSuggest.extractReference("433512345678", PaymentMode.CHEQUE))
    }

    // ------------------------------------------------------------ payments

    private fun pay(day: Int, mode: PaymentMode, reversed: Boolean = false) =
        PaymentLine(day.toLong(), 100_00, LocalDate.of(2026, 1, 1).plusDays(day.toLong()), mode, "", "R$day", reversed)

    @Test fun usualModeIsTheMostCommonRecentMode() {
        val p = listOf(pay(1, PaymentMode.CASH), pay(30, PaymentMode.CASH), pay(60, PaymentMode.UPI), pay(90, PaymentMode.CASH))
        assertEquals(PaymentMode.CASH, SmartSuggest.usualMode(p))
    }

    @Test fun usualModeBreaksTiesWithTheLatestAndIgnoresReversals() {
        val p = listOf(pay(1, PaymentMode.CASH), pay(30, PaymentMode.BANK), pay(60, PaymentMode.CHEQUE, reversed = true))
        assertEquals(PaymentMode.BANK, SmartSuggest.usualMode(p))
        assertEquals(PaymentMode.UPI, SmartSuggest.usualMode(emptyList()))
        assertEquals(PaymentMode.UPI, SmartSuggest.usualMode(listOf(pay(1, PaymentMode.DEPOSIT))))
    }

    @Test fun usualModeLooksOnlyAtTheRecentWindow() {
        val old = (1..10).map { pay(it, PaymentMode.CASH) }
        val recent = (100..105).map { pay(it, PaymentMode.UPI) }
        assertEquals(PaymentMode.UPI, SmartSuggest.usualMode(old + recent))
    }

    // ------------------------------------------------------------ lease defaults

    private val units = listOf(
        UnitInfo(1, 10, "A-101", UnitType.BHK2), UnitInfo(2, 10, "A-102", UnitType.BHK2),
        UnitInfo(3, 10, "A-103", UnitType.BHK2), UnitInfo(4, 10, "A-201", UnitType.BHK1),
        UnitInfo(5, 20, "H-1", UnitType.BHK2),
    )

    private fun lease(id: Long, unit: Long, rent: Long, due: Int = 5, maint: Long = 0, deposit: Long = 0, ended: LocalDate? = null) = LeaseInfo(
        id, unit, id, LocalDate.of(2025, 1, 1), null, ended, YearMonth.of(2025, 1), rent, maint, deposit, due, 0,
    )

    @Test fun rentHintsComeFromTheLastTenantAndSimilarUnits() {
        val leases = listOf(
            lease(1, 1, 15_000_00, ended = LocalDate.of(2026, 9, 30)),   // last tenant of A-101
            lease(2, 2, 18_000_00), lease(3, 3, 20_000_00),             // other 2BHKs in the building
            lease(4, 4, 9_000_00),                                      // 1BHK — not similar
            lease(5, 5, 30_000_00),                                     // 2BHK in another property — not similar
        )
        val d = SmartSuggest.leaseDefaults(units[0], units, leases, today)
        assertEquals(listOf("Last tenant" to 15_000_00L, "Similar 2BHK" to 20_000_00L), d.rentHints.map { it.label to it.amount })
    }

    @Test fun lastTenantRentIncludesAutomaticIncreases() {
        val escalated = lease(1, 1, 10_000_00, ended = LocalDate.of(2026, 6, 30)).copy(escalation = Escalation(1000, 12, YearMonth.of(2026, 1)))
        val d = SmartSuggest.leaseDefaults(units[0], units, listOf(escalated), today)
        assertEquals(11_000_00L, d.rentHints.single().amount)
    }

    @Test fun noHistoryMeansNoHintsAndTheFifthAsDueDay() {
        val d = SmartSuggest.leaseDefaults(units[0], units, emptyList(), today)
        assertTrue(d.rentHints.isEmpty())
        assertNull(d.maintenance)
        assertEquals(5, d.dueDay)
        assertNull(d.depositMonths)
    }

    @Test fun learnsDueDayMaintenanceAndDepositHabit() {
        val leases = listOf(
            lease(2, 2, 18_000_00, due = 10, maint = 1_500_00, deposit = 36_000_00),
            lease(3, 3, 20_000_00, due = 10, maint = 1_500_00, deposit = 40_000_00),
            lease(4, 4, 9_000_00, due = 1, maint = 1_000_00, deposit = 54_000_00),
        )
        val d = SmartSuggest.leaseDefaults(units[0], units, leases, today)
        assertEquals(10, d.dueDay)
        assertEquals(1_500_00L, d.maintenance)
        assertEquals(2, d.depositMonths)
    }

    // ------------------------------------------------------------ expenses

    private fun exp(id: Long, vendor: String, cat: ExpenseCategory, amount: Long, date: LocalDate, mode: PaymentMode = PaymentMode.CASH, property: Long? = 10) =
        ExpenseLine(id, property, cat, amount, date, mode, vendor)

    @Test fun vendorSuggestionsMatchWordStartsAndRankByUse() {
        val e = listOf(
            exp(1, "Raju plumber", ExpenseCategory.REPAIRS, 800_00, today.minusDays(40)),
            exp(2, "Raju plumber", ExpenseCategory.REPAIRS, 1_200_00, today.minusDays(5), PaymentMode.UPI),
            exp(3, "Ravi electrician", ExpenseCategory.REPAIRS, 500_00, today.minusDays(2)),
            exp(4, "BBMP", ExpenseCategory.PROPERTY_TAX, 12_000_00, today.minusDays(100), property = null),
        )
        val ra = SmartSuggest.vendors(e, "ra")
        assertEquals(listOf("Raju plumber", "Ravi electrician"), ra.map { it.vendor })
        assertEquals(1_200_00L, ra.first().amount)            // the latest amount
        assertEquals(PaymentMode.UPI, ra.first().mode)
        assertEquals(listOf("Ravi electrician"), SmartSuggest.vendors(e, "elec").map { it.vendor })
        assertTrue(SmartSuggest.vendors(e, "Raju plumber").isEmpty())   // already typed in full
        assertEquals(3, SmartSuggest.vendors(e, "").size)
    }

    @Test fun dueAgainFindsMonthlyExpensesNotYetLoggedThisMonth() {
        val e = listOf(
            exp(1, "Watchman Suresh", ExpenseCategory.SALARIES, 8_000_00, LocalDate.of(2026, 9, 1)),
            exp(2, "Watchman Suresh", ExpenseCategory.SALARIES, 8_500_00, LocalDate.of(2026, 10, 1)),
            exp(3, "Society", ExpenseCategory.SOCIETY, 2_000_00, LocalDate.of(2026, 9, 5)),
            exp(4, "Society", ExpenseCategory.SOCIETY, 2_000_00, LocalDate.of(2026, 10, 5)),
            exp(5, "Society", ExpenseCategory.SOCIETY, 2_000_00, LocalDate.of(2026, 11, 5)),   // already done this month
            exp(6, "Raju plumber", ExpenseCategory.REPAIRS, 900_00, LocalDate.of(2026, 10, 9)), // only once
        )
        val due = SmartSuggest.dueAgain(e, today)
        assertEquals(listOf("Watchman Suresh"), due.map { it.vendor })
        assertEquals(8_500_00L, due.single().amount)
    }

    @Test fun categoriesByUsePutsFavouritesFirstAndKeepsAll() {
        val e = listOf(
            exp(1, "", ExpenseCategory.SALARIES, 1, today), exp(2, "", ExpenseCategory.SALARIES, 1, today),
            exp(3, "", ExpenseCategory.WATER, 1, today),
        )
        val order = SmartSuggest.categoriesByUse(e)
        assertEquals(ExpenseCategory.SALARIES, order[0])
        assertEquals(ExpenseCategory.WATER, order[1])
        assertEquals(ExpenseCategory.entries.size, order.size)
    }
}
