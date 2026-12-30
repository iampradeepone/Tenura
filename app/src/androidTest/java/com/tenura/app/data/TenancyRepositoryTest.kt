package com.tenura.app.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.ExtraKind
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.LeaseValidator
import com.tenura.app.domain.Money
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.RentStatus
import com.tenura.app.domain.TenancyEditForm
import com.tenura.app.domain.TenancyType
import com.tenura.app.domain.TenancyValidator
import com.tenura.app.domain.TenantDetails
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.ValidationResult
import com.tenura.app.domain.VehicleDraft
import com.tenura.app.domain.VehicleType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/** Rental vs lease, parking charges, vehicles, tenant details and editing a tenancy, against a real database. */
@RunWith(AndroidJUnit4::class)
class TenancyRepositoryTest {
    private lateinit var db: RentDatabase
    private lateinit var repo: RentRepository
    private var today = LocalDate.of(2026, 11, 30)

    @Before fun setUp() {
        db = RentDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repo = RentRepository(db) { today }
    }

    @After fun tearDown() = db.close()

    private suspend fun create(form: LeaseForm): Long {
        val p = db.propertyDao().getAll().firstOrNull()?.id ?: repo.addProperty("Residency", PropertyKind.BUILDING, "")
        val u = repo.addUnit(p, "A-" + (100 + db.unitDao().getAll().size), UnitType.BHK2, "1")
        return repo.createLease((LeaseValidator.validate(form.copy(unitId = u)) as ValidationResult.Valid).value)
    }

    private val base = LeaseForm(tenantName = "Ramesh Kumar", phone = "9876543210", startDate = LocalDate.of(2026, 10, 1), dueDay = "5")

    @Test fun recordPaymentButtonOnlyOnceSomeoneLivesThere() = runTest {
        assertEquals(false, repo.hasActiveTenants.first())     // fresh install: no "Record payment" button
        create(base.copy(rent = "18500", deposit = "50000"))
        assertEquals(true, repo.hasActiveTenants.first())
    }

    @Test fun aLeaseBillsOnlyMaintenanceAndKeepsTheLeaseAmount() = runTest {
        val id = create(base.copy(type = TenancyType.LEASE, deposit = "800000", maintenance = "1000"))
        val v = repo.currentPortfolio().leases.getValue(id)
        assertEquals(TenancyType.LEASE, v.lease.type)
        assertEquals(0L, v.lease.rent)
        assertEquals(Money.rupees(8_00_000), v.lease.deposit)
        assertEquals(listOf(Money.rupees(1_000), Money.rupees(1_000)), v.charges.map { it.rent + it.maintenance })   // Oct, Nov
        val bare = create(base.copy(type = TenancyType.LEASE, deposit = "500000"))
        val b = repo.currentPortfolio().leases.getValue(bare)
        assertTrue(b.charges.isEmpty())                        // nothing monthly → no ₹0 bills
        assertEquals(RentStatus.PAID, b.status.status)
    }

    @Test fun parkingIsBilledMonthlyWithVehiclesAndDetailsSaved() = runTest {
        val id = create(
            base.copy(
                rent = "18000", parking = "1000",
                vehicles = listOf(VehicleDraft(VehicleType.FOUR_WHEELER, "ka03mn4521", "B1-07")),
                details = TenantDetails(email = "r@example.com", emergencyName = "suresh", emergencyPhone = "9845099001"),
            )
        )
        val v = repo.currentPortfolio().leases.getValue(id)
        val parking = v.extras.filter { it.kind == ExtraKind.PARKING }
        assertEquals(listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11)), parking.map { it.period })
        assertEquals("KA 03 MN 4521", v.vehicles.single().number)
        assertEquals("Suresh", v.tenant.details.emergencyName)
        assertEquals(Money.rupees(19_000) * 2, v.status.outstanding)          // rent + parking, two months
        repo.runDailyBilling()
        repo.runDailyBilling()
        assertEquals(2, repo.currentPortfolio().leases.getValue(id).extras.count { it.kind == ExtraKind.PARKING })   // never twice
    }

    @Test fun editingChangesMoneyFromNextMonthAndEverythingElseNow() = runTest {
        val id = create(base.copy(rent = "18000", deposit = "36000"))
        val start = LocalDate.of(2026, 10, 1)
        val form = TenancyEditForm(
            type = TenancyType.RENTAL, name = "Ramesh K", phone = "9876500000", rent = "20000", maintenance = "500", deposit = "40000",
            dueDay = "10", endDate = LocalDate.of(2027, 8, 31), parking = "500",
            vehicles = listOf(VehicleDraft(VehicleType.TWO_WHEELER, "KA05JQ7781")),
            details = TenantDetails(pan = "ABCPS1234K", emergencyName = "Suresh", emergencyPhone = "9845099001"),
        )
        repo.updateTenancy(id, (TenancyValidator.validate(form, start) as TenancyValidator.Result.Ok).value)
        var v = repo.currentPortfolio().leases.getValue(id)
        assertEquals("Ramesh K", v.tenant.name)
        assertEquals("9876500000", v.tenant.phone)
        assertEquals("ABCPS1234K", v.tenant.details.pan)
        assertEquals(Money.rupees(40_000), v.lease.deposit)
        assertEquals(10, v.lease.dueDay)
        assertEquals(LocalDate.of(2027, 8, 31), v.lease.endDate)
        assertEquals(1, v.vehicles.size)
        // November was billed at the old rent and stays that way; December uses the new one, with parking.
        assertEquals(Money.rupees(18_000), v.charges.last().rent)
        assertTrue(v.extras.none { it.kind == ExtraKind.PARKING })
        today = LocalDate.of(2026, 12, 1)
        repo.runDailyBilling()
        v = repo.currentPortfolio().leases.getValue(id)
        assertEquals(Money.rupees(20_000), v.charges.last().rent)
        assertEquals(Money.rupees(500), v.charges.last().maintenance)
        assertEquals(LocalDate.of(2026, 12, 10), v.charges.last().dueDate)
        assertEquals(listOf(YearMonth.of(2026, 12)), v.extras.filter { it.kind == ExtraKind.PARKING }.map { it.period })
    }

    @Test fun removingParkingStopsFutureCharges() = runTest {
        val id = create(base.copy(rent = "18000", parking = "1000"))
        val start = LocalDate.of(2026, 10, 1)
        val v0 = repo.currentPortfolio().leases.getValue(id)
        val form = com.tenura.app.ui.lease.EditTenancyViewModel.formFrom(v0, YearMonth.from(today)).copy(parking = "")
        repo.updateTenancy(id, (TenancyValidator.validate(form, start) as TenancyValidator.Result.Ok).value)
        today = LocalDate.of(2027, 1, 2)
        repo.runDailyBilling()
        val v = repo.currentPortfolio().leases.getValue(id)
        assertEquals(2, v.extras.count { it.kind == ExtraKind.PARKING })   // Oct and Nov only
    }
}
