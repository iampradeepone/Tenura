package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BillingEngineTest {

    private val nov = YearMonth.of(2026, 11)

    private fun terms(
        id: Long = 1,
        start: LocalDate = LocalDate.of(2026, 5, 1),
        billingStart: YearMonth = YearMonth.of(2026, 9),
        endedOn: LocalDate? = null,
        rent: Long = Money.rupees(17_000),
        maintenance: Long = Money.rupees(1_500),
        dueDay: Int = 18,
    ) = LeaseTerms(id, start, billingStart, endedOn, rent, maintenance, dueDay)

    @Test fun createsOneChargePerMonthFromBillingStartToCurrentMonth() {
        val planned = BillingEngine.plan(listOf(terms()), emptySet(), nov)
        assertEquals(listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 10), nov), planned.map { it.period })
        assertTrue(planned.all { it.total == Money.rupees(18_500) })
        assertEquals(LocalDate.of(2026, 11, 18), planned.last().dueDate)
    }

    @Test fun neverBillsBeforeLeaseStartEvenIfBillingStartIsEarlier() {
        val planned = BillingEngine.plan(
            listOf(terms(start = LocalDate.of(2026, 11, 10), billingStart = YearMonth.of(2026, 1))), emptySet(), nov
        )
        assertEquals(listOf(nov), planned.map { it.period })
    }

    @Test fun isIdempotent_existingChargesAreNotDuplicated() {
        val existing = setOf(ChargeKey(1, YearMonth.of(2026, 9)), ChargeKey(1, YearMonth.of(2026, 10)))
        val planned = BillingEngine.plan(listOf(terms()), existing, nov)
        assertEquals(listOf(nov), planned.map { it.period })

        val all = existing + planned.map { ChargeKey(it.leaseId, it.period) }
        assertTrue(BillingEngine.plan(listOf(terms()), all, nov).isEmpty())
    }

    @Test fun stopsAfterMoveOutMonth() {
        val planned = BillingEngine.plan(listOf(terms(endedOn = LocalDate.of(2026, 10, 20))), emptySet(), nov)
        assertEquals(listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 10)), planned.map { it.period })
    }

    @Test fun futureLeaseCreatesNothingYet() {
        val planned = BillingEngine.plan(
            listOf(terms(start = LocalDate.of(2027, 1, 1), billingStart = YearMonth.of(2027, 1))), emptySet(), nov
        )
        assertTrue(planned.isEmpty())
    }

    @Test fun dueDayIsClampedToMonthLength() {
        assertEquals(LocalDate.of(2026, 2, 28), BillingEngine.dueDate(YearMonth.of(2026, 2), 31))
        assertEquals(LocalDate.of(2028, 2, 29), BillingEngine.dueDate(YearMonth.of(2028, 2), 30))
        assertEquals(LocalDate.of(2026, 4, 30), BillingEngine.dueDate(YearMonth.of(2026, 4), 31))
        assertEquals(LocalDate.of(2026, 1, 1), BillingEngine.dueDate(YearMonth.of(2026, 1), 0))
    }

    @Test fun handlesManyLeasesIndependently() {
        val planned = BillingEngine.plan(
            listOf(terms(id = 1), terms(id = 2, billingStart = nov, rent = Money.rupees(8_000), maintenance = 0)),
            emptySet(), nov
        )
        assertEquals(4, planned.size)
        assertEquals(Money.rupees(8_000), planned.single { it.leaseId == 2L }.total)
    }

    @Test fun crossesYearBoundary() {
        val planned = BillingEngine.plan(listOf(terms(billingStart = YearMonth.of(2026, 12))), emptySet(), YearMonth.of(2027, 2))
        assertEquals(listOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1), YearMonth.of(2027, 2)), planned.map { it.period })
    }

    @Test fun firstBillIsNeverDueBeforeMoveIn() {
        val moveIn = LocalDate.of(2026, 11, 30)
        val planned = BillingEngine.plan(
            listOf(terms(start = moveIn, billingStart = nov, dueDay = 5)), emptySet(), YearMonth.of(2026, 12)
        )
        assertEquals(listOf(moveIn, LocalDate.of(2026, 12, 5)), planned.map { it.dueDate })
        // Moving in before the due day keeps the agreed due day.
        assertEquals(LocalDate.of(2026, 11, 5), BillingEngine.dueDate(nov, 5, LocalDate.of(2026, 11, 2)))
    }

    @Test fun parkingForTheFirstMonthIsNotDueBeforeMoveIn() {
        val moveIn = LocalDate.of(2026, 11, 30)
        val parking = ParkingBilling.ParkingTerms(1, terms(start = moveIn, billingStart = nov, dueDay = 5), Money.rupees(500), nov, "")
        assertEquals(listOf(moveIn), ParkingBilling.plan(listOf(parking), emptySet(), nov, moveIn).map { it.dueDate })
    }

    @Test fun firstBillPreview() {
        val moveIn = LocalDate.of(2026, 12, 30)
        val dec = YearMonth.of(2026, 12)
        assertEquals(BillingEngine.FirstBill(dec, 100, moveIn), BillingEngine.firstBill(moveIn, dec, 5, 100))
        // Moved in long ago, billed from this month: the usual due day.
        assertEquals(BillingEngine.FirstBill(dec, 100, LocalDate.of(2026, 12, 5)), BillingEngine.firstBill(LocalDate.of(2024, 1, 9), dec, 5, 100))
        assertEquals(null, BillingEngine.firstBill(moveIn, dec, 5, 0))
    }
}
