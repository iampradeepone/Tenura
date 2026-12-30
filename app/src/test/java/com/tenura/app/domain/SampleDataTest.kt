package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The sample data must look real on every screen: run it through the same billing and status logic the app uses. */
class SampleDataTest {

    private val today = LocalDate.of(2026, 11, 30)
    private val plan = SampleData.build(today)

    /** Turns the plan into a Portfolio exactly as the app would after loading it. */
    private fun portfolio(plan: SampleData.Plan, today: LocalDate): Portfolio {
        val propId = plan.properties.mapIndexed { i, p -> p.key to (i + 1L) }.toMap()
        val unitId = plan.units.mapIndexed { i, u -> u.key to (i + 1L) }.toMap()
        val tenantId = plan.tenants.mapIndexed { i, t -> t.key to (i + 1L) }.toMap()
        val leaseId = plan.leases.mapIndexed { i, l -> l.key to (i + 1L) }.toMap()
        val leases = plan.leases.map { l ->
            LeaseInfo(
                leaseId.getValue(l.key), unitId.getValue(l.unitKey), tenantId.getValue(l.tenantKey), l.start, l.end, l.movedOutOn, l.billingStart,
                l.rent, l.maintenance, l.deposit, l.dueDay, l.openingBalance,
                if (l.escalationBp > 0) Escalation(l.escalationBp, 12, l.escalationFrom!!) else null,
            )
        }
        val charges = BillingEngine.plan(leases.map { it.terms() }, emptySet(), YearMonth.from(today))
            .mapIndexed { i, c -> c.leaseId to ChargeLine(i + 1L, c.period, c.rent, c.maintenance, c.dueDate) }
        return PortfolioBuilder.build(
            today,
            plan.properties.map { PropertyInfo(propId.getValue(it.key), it.name, it.kind, it.address, it.location) },
            plan.units.map { UnitInfo(unitId.getValue(it.key), propId.getValue(it.propertyKey), it.label, it.type) },
            plan.tenants.map { TenantInfo(tenantId.getValue(it.key), it.name, it.phone) },
            leases, charges,
            plan.payments.mapIndexed { i, p -> leaseId.getValue(p.leaseKey) to PaymentLine(i + 1L, p.amount, p.date, p.mode, p.reference, p.receiptNo, p.reversalReason.isNotBlank()) },
            plan.extras.mapIndexed { i, e -> leaseId.getValue(e.leaseKey) to ExtraChargeLine(i + 1L, e.kind, e.period, e.amount, e.chargedOn, e.dueDate, e.title, e.detail, waived = e.waived) },
        )
    }

    private fun lease(p: Portfolio, tenant: String) = p.leases.values.first { it.tenant.name == tenant }

    @Test fun recordsSpanTwoFinancialYearsWithoutFutureTransactions() {
        val first = FinancialYear.of(today).previous().start
        assertTrue(plan.payments.all { !it.date.isAfter(today) && !it.date.isBefore(first) })
        assertTrue(plan.expenses.all { !it.date.isAfter(today) && !it.date.isBefore(first) })
        assertTrue(plan.extras.all { !it.chargedOn.isAfter(today) })
        assertTrue(plan.payments.size > 100)
        val previous = FinancialYear.of(today).previous()
        assertEquals(previous.range.months, plan.payments.filter { it.date in previous.range }
            .map { YearMonth.from(it.date) }.distinct())
        assertTrue(plan.expenses.size > 60)
    }

    @Test fun everythingIsLabelledAsSample() {
        assertTrue(plan.properties.all { it.name.endsWith("(sample)") })
        assertTrue(plan.payments.all { it.receiptNo.startsWith("DEMO/") })
        assertEquals(plan.payments.size, plan.payments.map { it.receiptNo }.toSet().size)
        assertEquals(plan.payments.sortedBy { it.date }.map { it.receiptNo }, plan.payments.map { it.receiptNo })   // numbered in date order
    }

    @Test fun samePlanEveryTime() {
        assertEquals(plan, SampleData.build(today))
    }

    @Test fun everyStatusShowsUp() {
        val p = portfolio(plan, today)
        assertEquals(RentStatus.PAID, lease(p, "Ramesh Kumar").status.status)
        assertEquals(RentStatus.OVERDUE, lease(p, "Sneha Rao").status.status)
        assertTrue(lease(p, "Sneha Rao").status.outstanding >= Money.rupees(19_500) * 2)
        val imran = lease(p, "Mohammed Imran")
        assertTrue(imran.status.outstanding > 0)
        assertTrue(imran.status.outstanding < imran.lease.monthlyTotal)          // paid part of this month
        assertEquals(RentStatus.PAID, lease(p, "Farhan Ali").status.status)
        val statuses = p.units.map { it.status.status }.toSet()
        assertTrue(RentStatus.VACANT in statuses)
        assertTrue(RentStatus.PAID in statuses)
        assertTrue(RentStatus.OVERDUE in statuses)
        assertEquals(setOf("301", "401", "Penthouse", "Row House A"), p.units.filter { it.status.status == RentStatus.VACANT }.map { it.unit.label }.toSet())
    }

    @Test fun moveOutIsFullySettled() {
        val p = portfolio(plan, today)
        val deepak = lease(p, "Deepak Joshi")
        assertFalse(deepak.lease.isActive)
        assertEquals(0L, deepak.allocation.outstanding)
        val s = plan.settlements.first { it.leaseKey == "L10" }
        assertEquals(Money.rupees(58_500), s.result.adjusted)     // last month ₹40,500 + painting 15,000 + cleaning 3,000
        assertEquals(Money.rupees(61_500), s.result.refund)
        assertTrue(deepak.payments.any { it.mode == PaymentMode.DEPOSIT })
        val meera = lease(p, "Meera Das")
        assertFalse(meera.lease.isActive)
        assertEquals(0L, meera.allocation.outstanding)
        assertEquals(0L, meera.allocation.credit)
        val studio = plan.settlements.first { it.leaseKey == "L14" }.result
        assertEquals(Money.rupees(2_000), studio.advanceReturned)
    }

    @Test fun reportsHaveRealNumbers() {
        val p = portfolio(plan, today)
        val propertyIds = plan.properties.mapIndexed { index, property -> property.key to index + 1L }.toMap()
        val expenses = plan.expenses.mapIndexed { i, e -> ExpenseLine(i + 1L, propertyIds[e.propertyKey], e.category, e.amount, e.date, e.mode, e.vendor) }
        val s = Reports.income(p, expenses, FinancialYear.of(today).range)
        assertTrue(s.totalReceived > s.totalExpenses)
        assertTrue(s.net > 0)
        assertTrue(s.byCategory.containsKey(ExpenseCategory.PROPERTY_TAX))
        assertTrue(Reports.dues(p).isNotEmpty())
        assertTrue(BulkReminders.candidates(p, emptyMap()).any { it.tenantName == "Sneha Rao" })
        // Ramesh's agreement ends in 25 days
        assertTrue(LeaseAlerts.compute(p.activeLeases.map { it.lease.id to it.lease.endDate }, today).isNotEmpty())
    }

    @Test fun showsALeaseParkingAndVehicles() {
        val p = portfolio(plan, today)
        val arjun = plan.leases.single { it.type == TenancyType.LEASE }
        assertEquals(0L, arjun.rent)
        assertEquals(Money.rupees(8_00_000), arjun.deposit)
        assertEquals(RentStatus.PAID, lease(p, "Arjun Shetty").status.status)          // only maintenance billed, and paid
        val venky = lease(p, "Venkatesh Iyer")
        assertTrue(venky.extras.count { it.kind == ExtraKind.PARKING } == DateRange(FinancialYear.of(today).previous().start, today).months.size)            // one per month
        assertEquals(0L, venky.allocation.outstanding)                                   // paid with the rent
        assertTrue(plan.vehicles.all { VehicleNumber.isValid(it.number) })
        assertTrue(plan.details.getValue("RAMESH").hasEmergencyContact)
    }

    @Test fun coversCorrectionsCreditsAndAgreementAlerts() {
        val p = portfolio(plan, today)
        val nila = lease(p, "Nila Nair")
        assertEquals(Money.rupees(2_800), nila.allocation.credit)
        assertTrue(nila.payments.single { it.reversed }.reference == "DEMO-UPI-REVERSED")
        assertTrue(nila.extras.any { it.kind == ExtraKind.WATER })
        assertTrue(nila.extras.any { it.waived })
        val priya = lease(p, "Priya Sharma")
        assertTrue(priya.lease.rentFor(YearMonth.from(today)) > priya.lease.rent)
        val vikram = lease(p, "Vikram Rao")
        assertTrue(vikram.lease.endDate!!.isBefore(today))
        assertTrue(vikram.lease.isActive)
        assertEquals(0L, vikram.allocation.outstanding)
        assertTrue(p.properties.single { it.location != null }.directionsMessage()!!.contains("77.5951"))
    }

    @Test fun worksAnyTimeOfYear() {
        listOf(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 3, 31), LocalDate.of(2026, 6, 15), LocalDate.of(2028, 2, 29)).forEach { day ->
            val pl = SampleData.build(day)
            val p = portfolio(pl, day)
            assertEquals(0L, lease(p, "Deepak Joshi").allocation.outstanding)
            assertTrue(pl.payments.all { !it.date.isAfter(day) })
            assertEquals(RentStatus.OVERDUE, lease(p, "Sneha Rao").status.status)
        }
    }
}
