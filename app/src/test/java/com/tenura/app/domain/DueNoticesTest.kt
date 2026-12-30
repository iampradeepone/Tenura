package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DueNoticesTest {
    private fun o(id: Long, days: Int, owed: Long = Money.rupees(12_000)) = DueNotices.Overdue(id, "Ravi Kumar", "101", owed, days)

    @Test fun eachTenantGetsTheirOwnNoticeMostLateFirst() {
        val n = DueNotices.individual(listOf(o(1, 3), o(2, 20), o(3, 9)))
        assertEquals(listOf(2L, 3L, 1L), n.map { it.leaseId })
        assertEquals("Ravi Kumar · 101", n.first().title)
        assertEquals("₹12,000 overdue · 20 days late", n.first().text)
    }

    @Test fun tooManyMeansSummaryOnly() {
        assertTrue(DueNotices.individual((1L..7L).map { o(it, 5) }).isEmpty())
        assertEquals(6, DueNotices.individual((1L..6L).map { o(it, 5) }).size)
    }

    @Test fun nothingOwedIsLeftOut() {
        assertTrue(DueNotices.individual(listOf(o(1, 5, owed = 0))).isEmpty())
    }

    @Test fun lateWording() {
        assertTrue(DueNotices.text(100, 0).endsWith("due today"))
        assertTrue(DueNotices.text(100, 1).endsWith("1 day late"))
    }

    @Test fun markPaidUsesTheBalanceAtTapTimeAndNeverPaysAhead() {
        assertEquals(Money.rupees(500), DueNotices.markPaidAmount(true, Money.rupees(500)))
        assertNull(DueNotices.markPaidAmount(true, 0))
        assertNull(DueNotices.markPaidAmount(true, -100))      // in credit
        assertNull(DueNotices.markPaidAmount(false, Money.rupees(500)))  // moved out
    }

    @Test fun paidAndUndoneTexts() {
        assertEquals("Recorded ₹12,000 from Ravi", DueNotices.paidTitle("Ravi Kumar", Money.rupees(12_000)))
        assertEquals("Receipt RCPT/2026/0012 · Cash", DueNotices.paidText("RCPT/2026/0012", PaymentMode.CASH))
        assertEquals("Ravi's ₹12,000 is unpaid again.", DueNotices.undoneText("Ravi Kumar", Money.rupees(12_000)))
    }

    @Test fun openRequestsRoundTrip() {
        assertEquals(OpenRequest.Lease(12), OpenRequest.parse(OpenRequest.lease(12)))
        assertEquals(OpenRequest.Receipt(34), OpenRequest.parse(OpenRequest.receipt(34)))
        assertNull(OpenRequest.parse("remind_all"))
        assertNull(OpenRequest.parse("lease:x"))
        assertNull(OpenRequest.parse("lease:0"))
        assertNull(OpenRequest.parse(null))
    }
}
