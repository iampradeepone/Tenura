package com.tenura.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.Deduction
import com.tenura.app.domain.ExpenseCategory
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.ExtraKind
import com.tenura.app.domain.LateFeeType
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.LeaseValidator
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.ValidationResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/** Phase 2: escalation, late fees, meter bills, expenses, deposit settlement and the v1 -> v2 migration. */
@RunWith(AndroidJUnit4::class)
class Phase2RepositoryTest {

    private lateinit var db: RentDatabase
    private lateinit var repo: RentRepository
    private var today = LocalDate.of(2026, 11, 30)

    @Before fun setUp() {
        db = RentDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repo = RentRepository(db) { today }
    }

    @After fun tearDown() = db.close()

    private suspend fun leaseId(
        rent: String = "10000", deposit: String = "30000", start: LocalDate = LocalDate.of(2026, 10, 1),
        escalationBp: Int = 0, label: String = "A-101",
    ): Long {
        val p = db.propertyDao().getAll().firstOrNull()?.id ?: repo.addProperty("Residency", PropertyKind.BUILDING, "")
        val u = repo.addUnit(p, label, UnitType.BHK2, "1")
        val form = LeaseForm(
            unitId = u, tenantName = "Ramesh Kumar", phone = "9876543210", startDate = start,
            rent = rent, deposit = deposit, dueDay = "5", escalationBp = escalationBp,
        )
        return repo.createLease((LeaseValidator.validate(form) as ValidationResult.Valid).value)
    }

    private suspend fun lease(id: Long) = repo.currentPortfolio().leases.getValue(id)

    // ---------------------------------------------------------------- escalation

    @Test fun escalationSetAtSignupStartsOnAnniversaryAndIsBilled() = runTest {
        val id = leaseId(start = LocalDate.of(2025, 12, 1), escalationBp = 500)
        val esc = lease(id).lease.escalation!!
        assertEquals(YearMonth.of(2026, 12), esc.firstPeriod)
        today = LocalDate.of(2026, 12, 1)
        repo.ensureChargesUpToDate()
        val dec = lease(id).charges.first { it.period == YearMonth.of(2026, 12) }
        assertEquals(Money.rupees(10_500), dec.rent)
    }

    @Test fun setEscalationRebasesOnCurrentRentAndCanBeRemoved() = runTest {
        val id = leaseId()
        try { repo.setEscalation(id, 500, 12, YearMonth.of(2026, 11)); fail("first increase must be in the future") } catch (e: RentException) { }
        repo.setEscalation(id, 1_000, 12, YearMonth.of(2027, 1))
        today = LocalDate.of(2027, 2, 1)
        repo.ensureChargesUpToDate()
        assertEquals(Money.rupees(11_000), lease(id).charges.first { it.period == YearMonth.of(2027, 1) }.rent)
        repo.setEscalation(id, 0, 12, null)
        val l = lease(id).lease
        assertNull(l.escalation)
        assertEquals(Money.rupees(11_000), l.rent)   // keeps the rent already reached
    }

    // ---------------------------------------------------------------- late fees

    @Test fun lateFeesAreAddedOnceAndCanBeWaived() = runTest {
        val id = leaseId(start = LocalDate.of(2026, 11, 1))
        today = LocalDate.of(2026, 11, 8)
        repo.saveLateFeeRule(true, 5, LateFeeType.FIXED, Money.rupees(300))
        assertEquals(0, repo.applyLateFees())           // 3 days late: within grace
        today = LocalDate.of(2026, 11, 11)
        assertEquals(1, repo.applyLateFees())
        assertEquals(0, repo.applyLateFees())           // never twice
        val fee = lease(id).extras.single()
        assertEquals(ExtraKind.LATE_FEE, fee.kind)
        assertEquals(Money.rupees(10_300), lease(id).allocation.outstanding)
        repo.setChargeWaived(fee.id, true)
        assertEquals(Money.rupees(10_000), lease(id).allocation.outstanding)
        assertEquals(0, repo.applyLateFees())           // a waived fee is not re-added
    }

    @Test fun turningLateFeesOnNeverFinesEarlierMonths() = runTest {
        leaseId(start = LocalDate.of(2026, 10, 1))      // Oct and Nov unpaid
        repo.saveLateFeeRule(true, 5, LateFeeType.FIXED, Money.rupees(300))
        val fees = db.extraChargeDao().getAll()
        assertEquals(listOf(202611), fees.map { it.period })
    }

    // ---------------------------------------------------------------- meters & other charges

    @Test fun meterBillUsesLastReadingAndIsOncePerMonth() = runTest {
        val id = leaseId()
        val unitId = lease(id).unit.id
        assertNull(repo.lastMeterReading(unitId, ExtraKind.ELECTRICITY))
        repo.addMeterBill(id, ExtraKind.ELECTRICITY, YearMonth.of(2026, 10), "1000", "1120", 800)
        assertEquals(1120L, repo.lastMeterReading(unitId, ExtraKind.ELECTRICITY))
        val bill = repo.addMeterBill(id, ExtraKind.ELECTRICITY, YearMonth.of(2026, 11), "1120", "1250", 800)
        assertEquals(Money.rupees(1_040), bill.amountPaise)
        try { repo.addMeterBill(id, ExtraKind.ELECTRICITY, YearMonth.of(2026, 11), "1250", "1300", 800); fail() } catch (e: RentException) {
            assertTrue(e.message!!.contains("already billed"))
        }
        // Water is separate from electricity.
        repo.addMeterBill(id, ExtraKind.WATER, YearMonth.of(2026, 11), "10", "15", 5_000)
        try { repo.addMeterBill(id, ExtraKind.ELECTRICITY, YearMonth.of(2026, 12), "1", "2", 800); fail("future month") } catch (e: RentException) { }
    }

    @Test fun otherChargesAndSettlementEntriesCantBeWaived() = runTest {
        val id = leaseId()
        val other = repo.addOtherCharge(id, "Parking", Money.rupees(500), today)
        repo.setChargeWaived(other, true)
        repo.settleAndMoveOut(id, today, listOf(Deduction("Painting", Money.rupees(1_000))), PaymentMode.CASH, "", "")
        val deduction = lease(id).extras.first { it.kind == ExtraKind.DEDUCTION }
        try { repo.setChargeWaived(deduction.id, true); fail() } catch (e: RentException) { }
    }

    // ---------------------------------------------------------------- expenses

    @Test fun expensesAddEditDelete() = runTest {
        val p = repo.addProperty("House", PropertyKind.HOUSE, "")
        val id = repo.saveExpense(ExpenseLine(0, p, ExpenseCategory.REPAIRS, Money.rupees(2_500), today, PaymentMode.CASH, "Plumber"))
        repo.saveExpense(ExpenseLine(id, p, ExpenseCategory.REPAIRS, Money.rupees(2_750), today, PaymentMode.UPI, "Plumber"))
        val saved = repo.expenses.first().single()
        assertEquals(Money.rupees(2_750), saved.amount)
        assertEquals(PaymentMode.UPI, saved.mode)
        try { repo.saveExpense(saved.copy(id = 0, date = today.plusDays(1))); fail() } catch (e: RentException) { }
        repo.deleteExpense(id)
        assertTrue(repo.currentExpenses().isEmpty())
    }

    @Test fun deletingAPropertyKeepsItsExpensesAsGeneral() = runTest {
        val p = repo.addProperty("Old plot", PropertyKind.HOUSE, "")
        repo.saveExpense(ExpenseLine(0, p, ExpenseCategory.PROPERTY_TAX, Money.rupees(4_000), today, PaymentMode.BANK))
        repo.deleteProperty(p)
        assertNull(repo.currentExpenses().single().propertyId)
    }

    // ---------------------------------------------------------------- undo (3.11)

    @Test fun undoBringsBackAnExpenseAPropertyWithItsExpenseLinksAndAUnit() = runTest {
        val p = repo.addProperty("Undo house", PropertyKind.BUILDING, "")
        val e = repo.saveExpense(ExpenseLine(0, p, ExpenseCategory.REPAIRS, Money.rupees(900), today, PaymentMode.CASH, "Tap"))
        repo.restoreExpense(repo.deleteExpense(e))
        assertEquals(Money.rupees(900), repo.currentExpenses().single { it.id == e }.amount)

        val removed = repo.deleteProperty(p)
        assertNull(repo.currentExpenses().single { it.id == e }.propertyId)
        repo.restoreProperty(removed)
        assertEquals("Undo house", db.propertyDao().get(p)!!.name)
        assertEquals(p, repo.currentExpenses().single { it.id == e }.propertyId)

        val u = repo.addUnit(p, "G1", UnitType.OTHER, "0")
        repo.restoreUnit(repo.deleteUnit(u))
        assertEquals("G1", db.unitDao().get(u)!!.label)
    }

    @Test fun undoingAReversalCountsThePaymentAgainWithTheSameReceipt() = runTest {
        val id = leaseId()
        val pay = repo.recordPayment(id, Money.rupees(10_000), today, PaymentMode.UPI, "", "", null)
        repo.reversePayment(pay.id, "Bounced")
        repo.undoReversal(pay.id)
        val back = db.paymentDao().get(pay.id)!!
        assertTrue(!back.reversed)
        assertEquals(pay.receiptNo, back.receiptNo)
        try { repo.undoReversal(pay.id); fail() } catch (e: RentException) { }
    }

    // ---------------------------------------------------------------- deposit settlement

    @Test fun settlementRecoversDuesFromDepositAndClearsBalance() = runTest {
        val id = leaseId()                              // Oct + Nov unpaid = ₹20,000; deposit ₹30,000
        val s = repo.settleAndMoveOut(id, today, listOf(Deduction("Painting", Money.rupees(4_000))), PaymentMode.UPI, "UTR9", "")
        assertEquals(Money.rupees(24_000), s.adjustedPaise)
        assertEquals(Money.rupees(6_000), s.refundPaise)
        val view = lease(id)
        assertTrue(!view.lease.isActive)
        assertEquals(0L, view.allocation.outstanding)
        val depositPayment = view.payments.single()
        assertEquals(PaymentMode.DEPOSIT, depositPayment.mode)
        assertNotNull(repo.receiptData(depositPayment.id))
        val data = repo.settlementData(id)!!
        assertEquals(listOf(Deduction("Painting", Money.rupees(4_000))), data.deductions)
        assertEquals(PaymentMode.UPI, data.refundMode)
        assertEquals(setOf(id), repo.settledLeaseIds.first())
        try { repo.settleAndMoveOut(id, today, emptyList(), PaymentMode.CASH, "", ""); fail("only once") } catch (e: RentException) { }
    }

    @Test fun settlementReturnsAdvance() = runTest {
        val id = leaseId(start = LocalDate.of(2026, 11, 1))
        repo.recordPayment(id, Money.rupees(15_000), today, PaymentMode.CASH, "", "", null)   // ₹5,000 advance
        val s = repo.settleAndMoveOut(id, today, emptyList(), PaymentMode.CASH, "", "")
        assertEquals(Money.rupees(35_000), s.refundPaise)
        assertEquals(0L, lease(id).allocation.outstanding)
    }

    @Test fun lateMoveOutRemovesChargesAfterMoveOutMonth() = runTest {
        val id = leaseId()
        repo.endLease(id, LocalDate.of(2026, 10, 20))   // recorded in November
        assertEquals(listOf(YearMonth.of(2026, 10)), lease(id).charges.map { it.period })
    }

    @Test fun depositModeCantBePickedByHand() = runTest {
        val id = leaseId()
        try { repo.recordPayment(id, 100, today, PaymentMode.DEPOSIT, "", "", null); fail() } catch (e: RentException) { }
    }

    // ---------------------------------------------------------------- migration

    @Test fun migratesVersion1DatabaseKeepingData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-test.db"
        context.deleteDatabase(name)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { v1 ->
            V1_SCHEMA.forEach { v1.execSQL(it) }
            v1.execSQL("INSERT INTO properties (id, name, kind, address, createdAt) VALUES (1, 'Residency', 'BUILDING', '', 0)")
            v1.execSQL("INSERT INTO units (id, propertyId, label, type, floor) VALUES (1, 1, 'A-101', 'BHK2', '1')")
            v1.execSQL("INSERT INTO tenants (id, name, phone, idProof, createdAt) VALUES (1, 'Ramesh', '9876543210', '', 0)")
            v1.execSQL(
                "INSERT INTO leases (id, unitId, tenantId, startEpochDay, endEpochDay, rentPaise, maintenancePaise, depositPaise, dueDay, " +
                    "billingStartPeriod, openingBalancePaise, endedOnEpochDay, createdAt) VALUES (1, 1, 1, ${LocalDate.of(2026, 10, 1).toEpochDay()}, NULL, 1000000, 0, 3000000, 5, 202610, 0, NULL, 0)"
            )
            v1.execSQL("INSERT INTO settings (id, businessName, address, phone, upiId, receiptPrefix, receiptYear, receiptSequence, biometricLock) VALUES (1, 'Lakeview Rentals', '', '', '', 'SSH', 2026, 42, 0)")
            v1.version = 1
        }

        val migrated = Room.databaseBuilder(context, RentDatabase::class.java, name)
            .addMigrations(*RentDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            runTest {
                val r = RentRepository(migrated) { today }
                val l = migrated.leaseDao().get(1)!!
                assertEquals(0, l.escalationBp)
                assertEquals(12, l.escalationEveryMonths)
                val s = r.currentSettings()
                assertEquals(42, s.receiptSequence)
                assertTrue(!s.lateFeeEnabled)
                assertEquals(800L, s.electricityRatePaise)
                r.addMeterBill(1, ExtraKind.ELECTRICITY, YearMonth.of(2026, 11), "0", "10", 800)
                assertEquals(1, r.currentPortfolio().leases.getValue(1).extras.size)
                // v3 tables exist too
                r.addDocument(1, com.tenura.app.domain.DocumentKind.ID_PROOF, "", "lease_1/a.jpg", "image/jpeg", 10)
                r.logReminder(1, 100)
                assertEquals(1, r.currentDocuments().size)
                // v4: the old tenancy is a rental with no parking; tenant details start empty; vehicles table works
                val v = r.currentPortfolio().leases.getValue(1)
                assertEquals(com.tenura.app.domain.TenancyType.RENTAL, v.lease.type)
                assertEquals(0L, v.lease.parking)
                assertEquals("", v.tenant.details.email)
                migrated.vehicleDao().insertAll(listOf(VehicleEntity(leaseId = 1, type = "TWO_WHEELER", number = "KA 01 AB 1234")))
                assertEquals(1, r.currentPortfolio().leases.getValue(1).vehicles.size)
                // v5: the old address is kept as the street; city, PIN, email and PAN start empty and save
                assertEquals("", r.currentSettings().city)
                r.saveSettings { it.copy(city = "Bengaluru", pinCode = "560011", ownerPan = "ABCPK1234F") }
                assertEquals("Bengaluru 560011", r.currentSettings().fullAddress.substringAfterLast(", "))
            }
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun migratesVersion2KeepingExpenses() = verifyLaterMigration(2)
    @Test fun migratesVersion3KeepingDocuments() = verifyLaterMigration(3)
    @Test fun migratesVersion4KeepingVehiclesAndBusinessAddress() = verifyLaterMigration(4)

    @Test fun migratesVersion5KeepingTheManualPropertyAddress() = verifyLaterMigration(5)

    private fun verifyLaterMigration(sourceVersion: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-test-from-$sourceVersion.db"
        context.deleteDatabase(name)
        try {
            val callback = object : SupportSQLiteOpenHelper.Callback(sourceVersion) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    V1_SCHEMA.forEach { db.execSQL(it) }
                    RentDatabase.ALL_MIGRATIONS.take(sourceVersion - 1).forEach { it.migrate(db) }
                    db.execSQL("INSERT INTO properties VALUES (1, 'Legacy property', 'BUILDING', 'Bengaluru', 0)")
                    db.execSQL("INSERT INTO units VALUES (1, 1, 'A-1', 'BHK2', '1')")
                    db.execSQL("INSERT INTO tenants (id, name, phone, idProof, createdAt) VALUES (1, 'ಆಶಾ', '9876543210', '', 0)")
                    db.execSQL("INSERT INTO leases (id, unitId, tenantId, startEpochDay, rentPaise, maintenancePaise, depositPaise, dueDay, billingStartPeriod, openingBalancePaise, createdAt) VALUES (1, 1, 1, 20727, 1000000, 0, 3000000, 5, 202610, 0, 0)")
                    db.execSQL("INSERT INTO settings (id, businessName, address, phone, upiId, receiptPrefix, receiptYear, receiptSequence, biometricLock) VALUES (1, 'Legacy business', 'Old Street', '', '', 'SSH', 2026, 42, 0)")
                    db.execSQL("INSERT INTO expenses VALUES (1, 1, 'REPAIRS', 530000, 20727, 'CASH', 'Legacy vendor', '', 0)")
                    if (sourceVersion >= 3) {
                        db.execSQL("INSERT INTO documents VALUES (1, 1, 'ID_PROOF', 'Legacy ID', 'lease_1/id.pdf', 'application/pdf', 10, 0)")
                    }
                    if (sourceVersion >= 4) {
                        db.execSQL("INSERT INTO vehicles VALUES (1, 1, 'TWO_WHEELER', 'KA 01 AB 1234', 'B1', 0)")
                    }
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                    error("The fixture is always created from scratch")
            }
            val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(callback).build()
            FrameworkSQLiteOpenHelperFactory().create(config).use { assertEquals(sourceVersion, it.writableDatabase.version) }

            val migrated = RentDatabase.create(context, name)
            try {
                runTest {
                    val repository = RentRepository(migrated) { today }
                    val portfolio = repository.currentPortfolio()
                    val property = portfolio.properties.single()
                    assertEquals("Bengaluru", property.address)
                    assertNull(property.location)
                    val pin = com.tenura.app.domain.PropertyLocation.parse("12.9716, 77.5946")
                    repository.updateProperty(property.id, property.name, property.kind, property.address, pin)
                    assertEquals(pin, repository.currentPortfolio().properties.single().location)
                    repository.updateProperty(property.id, property.name, property.kind, property.address, null)
                    assertNull(repository.currentPortfolio().properties.single().location)
                    assertEquals("Bengaluru", repository.currentPortfolio().properties.single().address)
                    assertEquals("ಆಶಾ", portfolio.leases.getValue(1).tenant.name)
                    assertEquals(530000L, repository.currentExpenses().single().amount)
                    if (sourceVersion >= 3) assertEquals("Legacy ID", repository.currentDocuments().single().title)
                    if (sourceVersion >= 4) assertEquals("KA 01 AB 1234", portfolio.leases.getValue(1).vehicles.single().number)
                    val settings = repository.currentSettings()
                    assertEquals("Old Street", settings.fullAddress)
                    assertEquals(42, settings.receiptSequence)
                }
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private companion object {
        /** The schema as shipped in the MVP (Room version 1). */
        val V1_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `properties` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `address` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `units` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `propertyId` INTEGER NOT NULL, `label` TEXT NOT NULL, `type` TEXT NOT NULL, `floor` TEXT NOT NULL, FOREIGN KEY(`propertyId`) REFERENCES `properties`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
            "CREATE INDEX IF NOT EXISTS `index_units_propertyId` ON `units` (`propertyId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_units_propertyId_label` ON `units` (`propertyId`, `label`)",
            "CREATE TABLE IF NOT EXISTS `tenants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `idProof` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `leases` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `unitId` INTEGER NOT NULL, `tenantId` INTEGER NOT NULL, `startEpochDay` INTEGER NOT NULL, `endEpochDay` INTEGER, `rentPaise` INTEGER NOT NULL, `maintenancePaise` INTEGER NOT NULL, `depositPaise` INTEGER NOT NULL, `dueDay` INTEGER NOT NULL, `billingStartPeriod` INTEGER NOT NULL, `openingBalancePaise` INTEGER NOT NULL, `endedOnEpochDay` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`unitId`) REFERENCES `units`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenantId`) REFERENCES `tenants`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
            "CREATE INDEX IF NOT EXISTS `index_leases_unitId` ON `leases` (`unitId`)",
            "CREATE INDEX IF NOT EXISTS `index_leases_tenantId` ON `leases` (`tenantId`)",
            "CREATE TABLE IF NOT EXISTS `charges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `leaseId` INTEGER NOT NULL, `period` INTEGER NOT NULL, `rentPaise` INTEGER NOT NULL, `maintenancePaise` INTEGER NOT NULL, `dueEpochDay` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`leaseId`) REFERENCES `leases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_charges_leaseId_period` ON `charges` (`leaseId`, `period`)",
            "CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `leaseId` INTEGER NOT NULL, `amountPaise` INTEGER NOT NULL, `paidOnEpochDay` INTEGER NOT NULL, `mode` TEXT NOT NULL, `reference` TEXT NOT NULL, `note` TEXT NOT NULL, `forPeriod` INTEGER, `receiptNo` TEXT NOT NULL, `reversed` INTEGER NOT NULL, `reversalReason` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`leaseId`) REFERENCES `leases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_payments_leaseId` ON `payments` (`leaseId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_payments_receiptNo` ON `payments` (`receiptNo`)",
            "CREATE TABLE IF NOT EXISTS `settings` (`id` INTEGER NOT NULL, `businessName` TEXT NOT NULL, `address` TEXT NOT NULL, `phone` TEXT NOT NULL, `upiId` TEXT NOT NULL, `receiptPrefix` TEXT NOT NULL, `receiptYear` INTEGER NOT NULL, `receiptSequence` INTEGER NOT NULL, `biometricLock` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }
}
