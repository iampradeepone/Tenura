package com.tenura.app.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class InputFormatTest {

    @Test fun sanitizesAmounts() {
        assertEquals("18500", InputFormat.sanitizeAmount("18,500"))
        assertEquals("18500.5", InputFormat.sanitizeAmount("₹ 18500.5"))
        assertEquals("18500.55", InputFormat.sanitizeAmount("18500.559"))
        assertEquals("12.34", InputFormat.sanitizeAmount("12.3.4"))
        assertEquals("0.5", InputFormat.sanitizeAmount(".5"))
        assertEquals("7", InputFormat.sanitizeAmount("007"))
        assertEquals("0", InputFormat.sanitizeAmount("0"))
        assertEquals("0.5", InputFormat.sanitizeAmount("00.5"))
        assertEquals("", InputFormat.sanitizeAmount("abc"))
    }

    @Test fun sanitizesPhones() {
        assertEquals("9876543210", InputFormat.sanitizePhone("+91 98765 43210"))
        assertEquals("9876543210", InputFormat.sanitizePhone("098765-43210"))
        assertEquals("98765", InputFormat.sanitizePhone("98765"))
        assertEquals("9876543210", InputFormat.sanitizePhone("98765432109999"))
    }

    @Test fun groupsAmountsIndianStyle() {
        assertEquals("", InputFormat.groupAmount("").text)
        assertEquals("500", InputFormat.groupAmount("500").text)
        assertEquals("18,500", InputFormat.groupAmount("18500").text)
        assertEquals("1,25,000", InputFormat.groupAmount("125000").text)
        assertEquals("12,34,567.50", InputFormat.groupAmount("1234567.50").text)
        assertEquals("1,000.", InputFormat.groupAmount("1000.").text)
    }

    @Test fun groupedAmountsParseBackToSameValue() {
        listOf("18500", "125000", "1234567.5").forEach { raw ->
            assertEquals(Money.parseRupees(raw), Money.parseRupees(InputFormat.groupAmount(raw).text))
        }
    }

    @Test fun cursorMappingsSkipSeparators() {
        val f = InputFormat.groupAmount("125000") // 1,25,000
        assertArrayEquals(intArrayOf(0, 2, 3, 5, 6, 7, 8), f.rawToShown)
        assertEquals(f.text.length + 1, f.shownToRaw.size)
        // Cursor after "1," maps to raw index 1; end maps to end.
        assertEquals(1, f.shownToRaw[2])
        assertEquals(6, f.shownToRaw[f.text.length])
        // Round trip for every raw position.
        for (i in 0..6) assertEquals(i, f.shownToRaw[f.rawToShown[i]])
    }

    @Test fun groupsPhones() {
        assertEquals("98765 43210", InputFormat.groupPhone("9876543210").text)
        assertEquals("98765", InputFormat.groupPhone("98765").text)
        assertEquals("98765 4", InputFormat.groupPhone("987654").text)
        val f = InputFormat.groupPhone("9876543210")
        for (i in 0..10) assertEquals(i, f.shownToRaw[f.rawToShown[i]])
    }
}
