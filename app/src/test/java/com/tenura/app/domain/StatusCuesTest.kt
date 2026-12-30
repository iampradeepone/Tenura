package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StatusCuesTest {
    private val overdue = StatusResult(RentStatus.OVERDUE, Money.rupees(18_500), daysLate = 12, nextDue = LocalDate.of(2026, 11, 18))

    @Test fun everyStatusHasItsOwnShape() {
        val shapes = RentStatus.entries.map { StatusCues.shape(it) }
        assertEquals(RentStatus.entries.size, shapes.toSet().size)
        assertEquals(StatusShape.CHECK, StatusCues.shape(RentStatus.PAID))
        assertEquals(StatusShape.ALERT, StatusCues.shape(RentStatus.OVERDUE))
        assertEquals(StatusShape.HALF, StatusCues.shape(RentStatus.PART_PAID))
    }

    @Test fun lateLabel() {
        assertEquals("12 days late", StatusCues.lateLabel(overdue))
        assertEquals("1 day late", StatusCues.lateLabel(overdue.copy(daysLate = 1)))
        assertNull(StatusCues.lateLabel(StatusResult(RentStatus.PAID, 0)))
    }

    @Test fun spokenSentences() {
        assertEquals("Overdue by 12 days, ₹18,500 due", StatusCues.spoken(overdue))
        assertEquals("Part paid, ₹9,000 still due by 30 Nov 2026",
            StatusCues.spoken(StatusResult(RentStatus.PART_PAID, Money.rupees(9_000), nextDue = LocalDate.of(2026, 11, 30))))
        assertEquals("Paid, ₹2,000 in advance", StatusCues.spoken(StatusResult(RentStatus.PAID, 0, advance = Money.rupees(2_000))))
        assertEquals("Ramesh Kumar, A-203, Residency A. Overdue by 12 days, ₹18,500 due. Papers missing.",
            StatusCues.tenantRow("Ramesh Kumar", "A-203", "Residency A", overdue, papersMissing = true))
    }

    @Test fun chartDescriptions() {
        assertEquals("14 units: 9 paid, 2 due soon, 1 part paid, 1 overdue, 1 vacant.", StatusCues.counts(StatusCounts(9, 2, 1, 1, 1)))
        assertEquals("0 units: none yet.", StatusCues.counts(StatusCounts(0, 0, 0, 0, 0)))
        val t = StatusCues.trend(listOf(PeriodSummary(YearMonth.of(2026, 10), Money.rupees(50_000), Money.rupees(40_000))))
        assertEquals("Collection, last 1 month. Oct 2026: 80% of ₹50,000 collected.", t)
    }
}
