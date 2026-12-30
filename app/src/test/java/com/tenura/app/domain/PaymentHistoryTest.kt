package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PaymentHistoryTest {
    private val date = LocalDate.of(2026, 12, 1)
    private val first = PaymentRow(1, date, "RCPT/2026/0042", "Asha Rao", "101", "Residency", PaymentMode.UPI, "UTR123", 1850050, false, 1)
    private val second = PaymentRow(2, date.minusDays(1), "RCPT/2026/0041", "ಆಶಾ", "102", "Villa", PaymentMode.BANK, "BANK456", 1200000, true, 2)
    private val rows = listOf(first, second)

    @Test fun findsReceiptReferenceTenantAndExactPaise() {
        for (query in listOf("rcpt/2026/0042", " utr123 ", "ASHA", "₹18,500.50", "18500.5")) {
            assertEquals(listOf(first), filterPayments(rows, query))
        }
        assertEquals(listOf(second), filterPayments(rows, "ಆಶಾ"))
        assertEquals(emptyList<PaymentRow>(), filterPayments(rows, "18500"))
    }

    @Test fun combinesPropertyStatusAndInclusiveDateFilters() {
        assertEquals(rows, filterPayments(rows))
        assertEquals(listOf(second), filterPayments(rows, status = PaymentHistoryStatus.REVERSED))
        assertEquals(listOf(first), filterPayments(rows, propertyId = 1, status = PaymentHistoryStatus.RECORDED, from = date, through = date))
        assertEquals(emptyList<PaymentRow>(), filterPayments(rows, propertyId = 2, status = PaymentHistoryStatus.REVERSED, from = date))
    }

    @Test fun datePresetsCoverWholeMonthsAndTheFinancialYear() {
        val today = LocalDate.of(2026, 12, 3)
        assertEquals(LocalDate.of(2026, 12, 1) to LocalDate.of(2026, 12, 31), PaymentDatePreset.THIS_MONTH.range(today))
        assertEquals(LocalDate.of(2026, 11, 1) to LocalDate.of(2026, 11, 30), PaymentDatePreset.LAST_MONTH.range(today))
        assertEquals(LocalDate.of(2026, 10, 1) to LocalDate.of(2026, 12, 31), PaymentDatePreset.LAST_3_MONTHS.range(today))
        assertEquals(LocalDate.of(2026, 4, 1) to LocalDate.of(2027, 3, 31), PaymentDatePreset.THIS_FY.range(today))
        assertEquals(PaymentDatePreset.LAST_MONTH, PaymentDatePreset.matching(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), today))
        assertEquals(null, PaymentDatePreset.matching(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 30), today))
        assertEquals(null, PaymentDatePreset.matching(null, null, today))
    }

    @Test fun activeDateChipAndTotalReadClearly() {
        assertEquals("1 Nov – 30 Nov 2026", dateRangeLabel(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
        assertEquals("1 Dec 2026 – 31 Jan 2027", dateRangeLabel(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 31)))
        assertEquals("From 1 Nov 2026", dateRangeLabel(LocalDate.of(2026, 11, 1), null))
        assertEquals("Until 30 Nov 2026", dateRangeLabel(null, LocalDate.of(2026, 11, 30)))
        assertEquals(null, dateRangeLabel(null, null))
        assertEquals(1850050L, receivedTotal(rows))   // the reversed payment isn't counted
    }
}
