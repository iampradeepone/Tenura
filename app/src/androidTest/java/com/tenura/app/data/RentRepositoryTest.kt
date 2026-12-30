package com.tenura.app.data

import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.LeaseValidator
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.RentStatus
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.ValidationResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/** Runs on a device/emulator against a real (in-memory) Room database. */
@RunWith(AndroidJUnit4::class)
class RentRepositoryTest {

    private lateinit var db: RentDatabase
    private lateinit var repo: RentRepository
    private var today = LocalDate.of(2026, 11, 30)

    @Before fun setUp() {
        db = RentDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repo = RentRepository(db) { today }
    }

    @After fun tearDown() = db.close()

    private suspend fun unit(label: String = "A-203", propertyName: String = "Residency A"): Long {
        val propertyId = db.propertyDao().getAll().firstOrNull { it.name == propertyName }?.id
            ?: repo.addProperty(propertyName, PropertyKind.BUILDING, "")
        return repo.addUnit(propertyId, label, UnitType.BHK2, "2")
    }

    private fun lease(unitId: Long, billingStart: YearMonth = YearMonth.of(2026, 10), opening: String = "") =
        (LeaseValidator.validate(
            LeaseForm(
                unitId = unitId, tenantName = "Ramesh Kumar", phone = "9876543210",
                startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2027, 3, 31),
                rent = "17000", maintenance = "1500", deposit = "55000", dueDay = "18",
                billingStart = billingStart, openingBalance = opening,
            )
        ) as ValidationResult.Valid).value

    // ---------------------------------------------------------------- properties & units

    @Test fun addPropertyRequiresName() = runTest {
        try { repo.addProperty("  ", PropertyKind.HOUSE, ""); fail() } catch (e: RentException) { }
    }

    @Test fun duplicateUnitLabelInSamePropertyIsRejected() = runTest {
        val p = repo.addProperty("Residency A", PropertyKind.BUILDING, "")
        repo.addUnit(p, "101", UnitType.BHK1, "")
        try { repo.addUnit(p, "101", UnitType.BHK2, ""); fail("expected duplicate error") } catch (e: RentException) {
            assertTrue(e.message!!.contains("already exists"))
        }
        // Same label in a different property is fine.
        val other = repo.addProperty("Residency B", PropertyKind.BUILDING, "")
        repo.addUnit(other, "101", UnitType.BHK1, "")
    }

    @Test fun cannotDeletePropertyWithUnitsOrUnitWithHistory() = runTest {
        val unitId = unit()
        val propertyId = db.unitDao().get(unitId)!!.propertyId
        try { repo.deleteProperty(propertyId); fail() } catch (e: RentException) { }
        repo.createLease(lease(unitId))
        try { repo.deleteUnit(unitId); fail() } catch (e: RentException) { }
    }

    @Test fun vacantUnitCanBeDeleted() = runTest {
        val unitId = unit()
        repo.deleteUnit(unitId)
        assertNull(db.unitDao().get(unitId))
    }

    // ---------------------------------------------------------------- leases & billing

    @Test fun createLeaseBillsFromBillingStartToCurrentMonth() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val charges = db.chargeDao().forLease(leaseId)
        assertEquals(listOf(202610, 202611), charges.map { it.period })
        assertTrue(charges.all { it.rentPaise + it.maintenancePaise == Money.rupees(18_500) })
        assertEquals(LocalDate.of(2026, 11, 18).toEpochDay(), charges.last().dueEpochDay)
    }

    @Test fun ensureChargesIsIdempotentAndCatchesUpNewMonths() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        assertEquals(0, repo.ensureChargesUpToDate())
        today = LocalDate.of(2027, 1, 2)
        assertEquals(2, repo.ensureChargesUpToDate())
        assertEquals(listOf(202610, 202611, 202612, 202701), db.chargeDao().forLease(leaseId).map { it.period })
    }

    @Test fun occupiedUnitCannotGetSecondTenant() = runTest {
        val unitId = unit()
        repo.createLease(lease(unitId))
        try { repo.createLease(lease(unitId)); fail() } catch (e: RentException) {
            assertTrue(e.message!!.contains("already has a tenant"))
        }
    }

    @Test fun moveOutStopsBillingAndFreesUnit() = runTest {
        val unitId = unit()
        val leaseId = repo.createLease(lease(unitId))
        repo.endLease(leaseId, LocalDate.of(2026, 11, 25))
        today = LocalDate.of(2027, 2, 1)
        repo.ensureChargesUpToDate()
        assertEquals(listOf(202610, 202611), db.chargeDao().forLease(leaseId).map { it.period })

        val portfolio = repo.currentPortfolio()
        assertEquals(RentStatus.VACANT, portfolio.units.single().status.status)
        // A new tenant can now move in.
        repo.createLease(lease(unitId, billingStart = YearMonth.of(2027, 2)))
    }

    @Test fun openingBalanceCountsTowardsOutstanding() = runTest {
        val leaseId = repo.createLease(lease(unit(), billingStart = YearMonth.of(2026, 11), opening = "4000"))
        val view = repo.currentPortfolio().leases.getValue(leaseId)
        assertEquals(Money.rupees(22_500), view.status.outstanding)
        assertEquals(RentStatus.OVERDUE, view.status.status)
    }

    // ---------------------------------------------------------------- payments & receipts

    @Test fun duplicateTransferWarnsBeforeIssuingAndRequiresCurrentConfirmation() = runTest {
        val originalLease = repo.createLease(lease(unit()))
        val otherLease = repo.createLease(lease(unit("B-101")))
        val first = repo.recordPayment(originalLease, 50000, today, PaymentMode.UPI, " UtrABC ", "", null)

        suspend fun recordAgain(confirmation: Long? = null) =
            repo.recordPayment(otherLease, 50000, today, PaymentMode.BANK, "utrabc", "", null, confirmation)

        val warning = runCatching { recordAgain() }.exceptionOrNull() as DuplicatePaymentReference
        assertEquals(first.id, warning.payment.id)
        assertEquals(1, repo.currentSettings().receiptSequence)
        val second = recordAgain(first.id)
        assertEquals("RCPT/2026/0002", second.receiptNo)
        val newerWarning = runCatching { recordAgain(first.id) }.exceptionOrNull() as DuplicatePaymentReference
        assertEquals(second.id, newerWarning.payment.id)
        assertEquals(2, repo.currentSettings().receiptSequence)
    }

    @Test fun blankNonTransferAndReversedReferencesCanBeRecordedAgain() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val first = repo.recordPayment(leaseId, 50000, today, PaymentMode.UPI, "UTR123", "", null)
        repo.reversePayment(first.id, "Correcting reference entry")
        repo.recordPayment(leaseId, 50000, today, PaymentMode.BANK, "UTR123", "", null)
        repo.recordPayment(leaseId, 50000, today, PaymentMode.CHEQUE, "UTR123", "", null)
        repeat(2) { repo.recordPayment(leaseId, 50000, today, PaymentMode.UPI, "", "", null) }
        assertEquals(5, repo.currentSettings().receiptSequence)
    }

    @Test fun concurrentMarkPaidUsesRemainingBalanceOnce() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        repo.recordPayment(leaseId, Money.rupees(1_000), today, PaymentMode.UPI, "", "", null)

        val results = List(4) { async { repo.markBalancePaid(leaseId) } }.awaitAll().filterNotNull()

        assertEquals(listOf(Money.rupees(36_000)), results.map { it.payment.amountPaise })
        val ledger = repo.currentPortfolio().leases.getValue(leaseId)
        assertEquals(2, ledger.payments.size)
        assertEquals(0L, ledger.status.outstanding)
    }

    @Test fun paymentsGetSequentialReceiptNumbers() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val p1 = repo.recordPayment(leaseId, Money.rupees(18_500), today, PaymentMode.UPI, "4302", "", YearMonth.of(2026, 10))
        val p2 = repo.recordPayment(leaseId, Money.rupees(9_000), today, PaymentMode.CASH, "", "", YearMonth.of(2026, 11))
        assertEquals("RCPT/2026/0001", p1.receiptNo)
        assertEquals("RCPT/2026/0002", p2.receiptNo)
    }

    @Test fun receiptNumberingRestartsInNewYear() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        repo.recordPayment(leaseId, Money.rupees(100), today, PaymentMode.CASH, "", "", null)
        today = LocalDate.of(2027, 1, 3)
        val p = repo.recordPayment(leaseId, Money.rupees(100), today, PaymentMode.CASH, "", "", null)
        assertEquals("RCPT/2027/0001", p.receiptNo)
    }

    @Test fun paymentUpdatesStatusFromOverdueToPaid() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        assertEquals(RentStatus.OVERDUE, repo.currentPortfolio().leases.getValue(leaseId).status.status)

        repo.recordPayment(leaseId, Money.rupees(37_000), today, PaymentMode.BANK, "NEFT1", "", YearMonth.of(2026, 10))
        val status = repo.currentPortfolio().leases.getValue(leaseId).status
        assertEquals(RentStatus.PAID, status.status)
        assertEquals(0L, status.outstanding)
    }

    @Test fun invalidPaymentsAreRejected() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        try { repo.recordPayment(leaseId, 0, today, PaymentMode.CASH, "", "", null); fail() } catch (e: RentException) { }
        try { repo.recordPayment(leaseId, 100, today.plusDays(1), PaymentMode.CASH, "", "", null); fail() } catch (e: RentException) { }
        try { repo.recordPayment(999, 100, today, PaymentMode.CASH, "", "", null); fail() } catch (e: RentException) { }
        // Failed attempts must not consume receipt numbers.
        val ok = repo.recordPayment(leaseId, 100, today, PaymentMode.CASH, "", "", null)
        assertEquals("RCPT/2026/0001", ok.receiptNo)
    }

    @Test fun reversalRestoresBalanceAndKeepsHistory() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val p = repo.recordPayment(leaseId, Money.rupees(37_000), today, PaymentMode.UPI, "", "", null)
        repo.reversePayment(p.id, "Entered twice")

        val view = repo.currentPortfolio().leases.getValue(leaseId)
        assertEquals(Money.rupees(37_000), view.status.outstanding)
        assertEquals(1, view.payments.size)
        assertTrue(view.payments.single().reversed)
        assertTrue(repo.receiptData(p.id)!!.reversed)

        try { repo.reversePayment(p.id, "again"); fail() } catch (e: RentException) { }
        try { repo.reversePayment(p.id, " "); fail() } catch (e: RentException) { }
    }

    @Test fun receiptDataShowsBreakdownOnlyForExactMonthPayment() = runTest {
        repo.saveSettings { it.copy(address = "Jayanagar", city = "Bengaluru", pinCode = "560011", phone = "080 1234 5678") }
        val leaseId = repo.createLease(lease(unit()))
        val exact = repo.recordPayment(leaseId, Money.rupees(18_500), today, PaymentMode.UPI, "4302", "", YearMonth.of(2026, 11))
        val partial = repo.recordPayment(leaseId, Money.rupees(5_000), today, PaymentMode.CASH, "", "", YearMonth.of(2026, 10))

        val r1 = repo.receiptData(exact.id)!!
        assertEquals("November 2026", r1.periodLabel)
        assertEquals(Money.rupees(17_000), r1.rentPart)
        assertEquals(Money.rupees(1_500), r1.maintenancePart)
        assertEquals("Rupees Eighteen Thousand Five Hundred Only", r1.amountInWords)
        assertEquals("Jayanagar\nBengaluru, Pin: 560011", r1.businessAddress)
        assertEquals("A-203", r1.unitLabel)

        val r2 = repo.receiptData(partial.id)!!
        assertNull(r2.rentPart)
        assertFalse(r2.reversed)
    }

    @Test fun settingsSaveCannotResetReceiptCounter() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        repo.recordPayment(leaseId, 100, today, PaymentMode.CASH, "", "", null)
        repo.saveSettings { it.copy(receiptSequence = 0, receiptPrefix = "SSR") }
        val p = repo.recordPayment(leaseId, 100, today, PaymentMode.CASH, "", "", null)
        assertEquals("SSR/2026/0002", p.receiptNo)
        repo.saveSettings { it.copy(businessName = "Lakeview Rentals") }
        try { repo.saveSettings { it.copy(businessName = " ") }; fail() } catch (e: RentException) { }
    }

    @Test fun tenantContactValidation() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val tenantId = db.leaseDao().get(leaseId)!!.tenantId
        repo.updateTenantContact(tenantId, "Ramesh K", "+91 91234 56780", "")
        assertEquals("9123456780", db.tenantDao().get(tenantId)!!.phone)
        try { repo.updateTenantContact(tenantId, "Ramesh", "12345", ""); fail() } catch (e: RentException) { }
    }

    @Test fun renewKeepsOldChargesAndUsesNewRentForNewMonths() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        repo.renewLease(leaseId, LocalDate.of(2028, 2, 29), Money.rupees(19_000), Money.rupees(1_500))
        today = LocalDate.of(2026, 12, 1)
        repo.ensureChargesUpToDate()
        val charges = db.chargeDao().forLease(leaseId)
        assertEquals(Money.rupees(17_000), charges.first { it.period == 202611 }.rentPaise)
        assertEquals(Money.rupees(19_000), charges.first { it.period == 202612 }.rentPaise)
    }

    @Test fun portfolioFlowEmitsDashboardNumbers() = runTest {
        repo.createLease(lease(unit("A-203")))
        unit("A-204")
        val portfolio = repo.portfolio.first()
        val summary = portfolio.summary(YearMonth.of(2026, 11))
        assertEquals(Money.rupees(18_500), summary.expected)
        assertEquals(0L, summary.collected)
        assertEquals(1, portfolio.counts().vacant)
        assertEquals(1, portfolio.counts().overdue)
        assertEquals(listOf("Ramesh Kumar"), portfolio.needsAttention().map { it.tenant.name })
    }

    // ---------------------------------------------------------------- database constraints

    @Test fun databaseRejectsDuplicateChargeForSameMonth() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val ids = db.chargeDao().insertAll(listOf(ChargeEntity(leaseId = leaseId, period = 202611, rentPaise = 1, maintenancePaise = 0, dueEpochDay = 0)))
        assertEquals(listOf(-1L), ids)
    }

    @Test fun databaseRejectsDuplicateReceiptNumbers() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val p = repo.recordPayment(leaseId, 100, today, PaymentMode.CASH, "", "", null)
        try {
            db.paymentDao().insert(PaymentEntity(leaseId = leaseId, amountPaise = 1, paidOnEpochDay = 0, mode = "CASH", forPeriod = null, receiptNo = p.receiptNo))
            fail("expected unique constraint")
        } catch (e: SQLiteConstraintException) { }
    }

    @Test fun aSecondIdenticalPaymentTheSameDayIsQuestionedOnce() = runTest {
        val leaseId = repo.createLease(lease(unit()))
        val first = repo.recordPayment(leaseId, 50_000, today, PaymentMode.CASH, "", "", null, askIfRepeated = true)
        val asked = try {
            repo.recordPayment(leaseId, 50_000, today, PaymentMode.CASH, "", "", null, askIfRepeated = true); fail(); return@runTest
        } catch (e: DuplicatePaymentReference) { e }
        assertEquals(first.id, asked.payment.id)
        assertTrue(!asked.sameReference)
        repo.recordPayment(leaseId, 40_000, today, PaymentMode.CASH, "", "", null, askIfRepeated = true)
        repo.recordPayment(leaseId, 50_000, today, PaymentMode.CASH, "", "", null, asked.payment.id, askIfRepeated = true)
        assertEquals(3, repo.currentPortfolio().leases.getValue(leaseId).payments.size)
    }
}
