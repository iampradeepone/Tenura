package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test fun formatsWholeRupeesWithIndianGrouping() {
        assertEquals("₹0", Money.format(0))
        assertEquals("₹500", Money.format(Money.rupees(500)))
        assertEquals("₹18,500", Money.format(Money.rupees(18_500)))
        assertEquals("₹1,25,500", Money.format(Money.rupees(125_500)))
        assertEquals("₹4,58,500", Money.format(Money.rupees(458_500)))
        assertEquals("₹1,00,00,000", Money.format(Money.rupees(10_000_000)))
    }

    @Test fun formatsPaiseAndNegatives() {
        assertEquals("₹18,500.50", Money.format(1_850_050))
        assertEquals("₹0.05", Money.format(5))
        assertEquals("-₹9,000", Money.format(-Money.rupees(9_000)))
        assertEquals("18,500", Money.format(Money.rupees(18_500), withSymbol = false))
    }

    @Test fun groupsIndianDigits() {
        assertEquals("999", Money.groupIndian(999))
        assertEquals("1,000", Money.groupIndian(1_000))
        assertEquals("12,34,567", Money.groupIndian(1_234_567))
    }

    @Test fun parsesUserInput() {
        assertEquals(Money.rupees(18_500), Money.parseRupees("18500"))
        assertEquals(Money.rupees(18_500), Money.parseRupees("18,500"))
        assertEquals(Money.rupees(18_500), Money.parseRupees(" ₹ 18,500 "))
        assertEquals(1_850_050L, Money.parseRupees("18500.5"))
        assertEquals(1_850_005L, Money.parseRupees("18500.05"))
        assertEquals(0L, Money.parseRupees("0"))
    }

    @Test fun rejectsInvalidInput() {
        assertNull(Money.parseRupees(""))
        assertNull(Money.parseRupees("   "))
        assertNull(Money.parseRupees("abc"))
        assertNull(Money.parseRupees("-500"))
        assertNull(Money.parseRupees("12.345"))
        assertNull(Money.parseRupees("1.2.3"))
        assertNull(Money.parseRupees("99999999999"))
    }

    @Test fun inputTextRoundTrips() {
        assertEquals("18500", Money.toInputText(Money.rupees(18_500)))
        assertEquals("18500.50", Money.toInputText(1_850_050))
        assertEquals("", Money.toInputText(0))
        assertEquals(1_850_050L, Money.parseRupees(Money.toInputText(1_850_050)))
    }
}
