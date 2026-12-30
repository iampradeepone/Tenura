package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class YearOverYearTest {

    @Test fun compactIndianAmounts() {
        assertEquals("₹950", MoneyCompact.format(Money.rupees(950)))
        assertEquals("₹9.5k", MoneyCompact.format(Money.rupees(9_500)))
        assertEquals("₹38k", MoneyCompact.format(Money.rupees(38_400)))
        assertEquals("₹4.2L", MoneyCompact.format(Money.rupees(4_21_000)))
        assertEquals("₹4L", MoneyCompact.format(Money.rupees(4_00_000)))
        assertEquals("₹1.3Cr", MoneyCompact.format(Money.rupees(1_30_00_000)))
        assertEquals("-₹38k", MoneyCompact.format(-Money.rupees(38_000)))
    }

    @Test fun sentences() {
        assertEquals("Collected ₹4.2L this year, ₹38k more than this time last year",
            YearComparison("All", Money.rupees(4_20_000), Money.rupees(3_82_000), true).sentence)
        assertEquals("Collected ₹3L this year, ₹20k less than last year",
            YearComparison("All", Money.rupees(3_00_000), Money.rupees(3_20_000), false).sentence)
        assertEquals("Collected ₹50k this year — nothing to compare with last year",
            YearComparison("All", Money.rupees(50_000), 0, false).sentence)
        assertEquals("Nothing collected yet this year", YearComparison("All", 0, 0, true).sentence)
        assertNull(YearComparison("All", 1, 0, true).percent)
        assertEquals(10, YearComparison("All", Money.rupees(110), Money.rupees(100), true).percent)
    }

    private val residency = PropertyInfo(1, "Residency A", PropertyKind.BUILDING)
    private val house = PropertyInfo(2, "House 2", PropertyKind.HOUSE)
    private fun lease(id: Long, unit: Long) = LeaseInfo(
        id, unit, id, LocalDate.of(2024, 4, 1), null, null, YearMonth.of(2024, 4), Money.rupees(10_000), 0, 0, 5, 0,
    )
    private fun pay(id: Long, date: LocalDate, rupees: Long, reversed: Boolean = false) =
        PaymentLine(id, Money.rupees(rupees), date, PaymentMode.UPI, "", "R$id", reversed)

    @Test fun likeForLikeWhileTheYearIsRunning() {
        val portfolio = PortfolioBuilder.build(
            LocalDate.of(2026, 12, 1), listOf(residency, house),
            listOf(UnitInfo(10, 1, "101", UnitType.BHK1), UnitInfo(20, 2, "G", UnitType.BHK2)),
            listOf(TenantInfo(1, "A", "9876543210"), TenantInfo(2, "B", "9876543211")),
            listOf(lease(1, 10), lease(2, 20)), emptyList(),
            listOf(
                1L to pay(1, LocalDate.of(2026, 5, 5), 10_000),
                1L to pay(2, LocalDate.of(2026, 11, 5), 10_000),
                1L to pay(3, LocalDate.of(2026, 11, 6), 10_000, reversed = true),
                2L to pay(4, LocalDate.of(2026, 6, 5), 25_000),
                1L to pay(5, LocalDate.of(2025, 5, 5), 9_000),
                1L to pay(6, LocalDate.of(2026, 1, 5), 9_000),   // last FY, but after 1 Dec: not like for like
                2L to pay(7, LocalDate.of(2025, 11, 30), 20_000),
            ),
        )
        val rows = YearOverYear.compare(portfolio, FinancialYear(2026), LocalDate.of(2026, 12, 1))
        val total = rows.first().second
        assertTrue(total.toDate)
        assertEquals(Money.rupees(45_000), total.thisYear)
        assertEquals(Money.rupees(29_000), total.lastYear)
        assertEquals(listOf(2L, 1L), rows.drop(1).map { it.first })      // biggest collector first
        assertEquals(Money.rupees(20_000), rows.first { it.first == 1L }.second.thisYear)
        // a past year compares whole years
        val past = YearOverYear.compare(portfolio, FinancialYear(2025), LocalDate.of(2026, 12, 1)).first().second
        assertEquals(false, past.toDate)
        assertEquals(Money.rupees(38_000), past.thisYear)
    }

    @Test fun monthDetailPicksThatMonth() {
        val nov = YearMonth.of(2026, 11)
        val rows = listOf(
            PaymentRow(1, LocalDate.of(2026, 11, 5), "R1", "A", "101", "Res", PaymentMode.UPI, "", Money.rupees(10_000), false),
            PaymentRow(2, LocalDate.of(2026, 11, 6), "R2", "A", "101", "Res", PaymentMode.UPI, "", Money.rupees(5_000), true),
            PaymentRow(3, LocalDate.of(2026, 10, 5), "R3", "A", "101", "Res", PaymentMode.UPI, "", Money.rupees(10_000), false),
        )
        val expenses = listOf(ExpenseLine(1, 1, ExpenseCategory.entries.first(), Money.rupees(2_000), LocalDate.of(2026, 11, 20), PaymentMode.CASH))
        val d = MonthDetail.of(MonthIncome(nov, Money.rupees(10_000), Money.rupees(2_000)), rows, expenses)
        assertEquals(2, d.payments.size)
        assertEquals(Money.rupees(10_000), d.received)
        assertEquals(Money.rupees(8_000), d.net)
        assertTrue(MonthDetail.of(MonthIncome(YearMonth.of(2026, 1), 0, 0), rows, expenses).isEmpty)
    }

    @Test fun monthWithOnlyAnAdvanceRefundMatchesTheChart() {
        val detail = MonthDetail.of(MonthIncome(YearMonth.of(2026, 11), -Money.rupees(2_500), 0), emptyList(), emptyList())
        assertEquals(-Money.rupees(2_500), detail.received)
        assertEquals(-Money.rupees(2_500), detail.net)
        assertEquals(Money.rupees(2_500), detail.advanceReturned)
        assertTrue(!detail.isEmpty)
    }
}
