package com.tenura.app.data

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.DocumentRules
import com.tenura.app.domain.ExpenseCategory
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.LeaseValidator
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.RentStatus
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.ValidationResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Loading sample data into an empty app, and erasing it without touching real records. */
@RunWith(AndroidJUnit4::class)
class SampleDataRepositoryTest {

    private lateinit var db: RentDatabase
    private lateinit var repo: RentRepository
    private lateinit var documents: DocumentStore
    private val today = LocalDate.of(2026, 11, 30)

    @Before fun setUp() {
        db = RentDatabase.inMemory(ApplicationProvider.getApplicationContext())
        documents = DocumentStore(ApplicationProvider.getApplicationContext())
        repo = RentRepository(db, documents) { today }
    }

    @After fun tearDown() = runTest {
        repo.eraseSampleData().forEach(documents::delete)
        db.close()
    }

    @Test fun loadsAFullPortfolioWithoutTouchingTheReceiptCounter() = runTest {
        assertTrue(repo.canLoadSampleData())
        val before = repo.currentSettings().receiptSequence
        repo.loadSampleData()
        val p = repo.currentPortfolio()
        assertEquals(3, p.properties.size)
        assertEquals(17, p.units.size)
        assertEquals(13, p.activeLeases.size)
        assertTrue(p.activeLeases.any { it.tenant.name == "Arjun Shetty" })
        assertTrue(p.leases.values.flatMap { it.payments }.all { it.receiptNo.startsWith("DEMO/") })
        assertEquals(before, repo.currentSettings().receiptSequence)
        assertEquals(RentStatus.OVERDUE, p.activeLeases.first { it.tenant.name == "Sneha Rao" }.status.status)
        assertTrue(repo.currentExpenses().size > 20)
        assertTrue(repo.hasSampleData.first())
        assertFalse(repo.canLoadSampleData())                       // only once, and only on an empty app
        try { repo.loadSampleData(); fail() } catch (e: RentException) { }
    }

    @Test fun samplePapersOpenAndAreRemovedWithSampleRecords() = runTest {
        repo.loadSampleData()
        val p = repo.currentPortfolio()
        val ramesh = p.activeLeases.first { it.tenant.name == "Ramesh Kumar" }
        val allPapers = repo.currentDocuments()
        val rameshPapers = allPapers.filter { it.leaseId == ramesh.lease.id }
        assertEquals(DocumentKind.requiredKinds.toSet(), rameshPapers.map { it.kind }.toSet())
        assertTrue(allPapers.all { it.title.endsWith("(sample)") && documents.file(it.fileName).length() == it.sizeBytes && it.sizeBytes > 0 })
        val agreement = documents.file(rameshPapers.single { it.kind == DocumentKind.AGREEMENT }.fileName)
        val pdf = PdfRenderer(ParcelFileDescriptor.open(agreement, ParcelFileDescriptor.MODE_READ_ONLY))
        try {
            assertEquals(1, pdf.pageCount)
        } finally {
            pdf.close()
        }
        val portrait = rameshPapers.single { it.kind == DocumentKind.PHOTO }
        assertEquals(DocumentRules.JPEG, portrait.mimeType)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(documents.file(portrait.fileName).path, bounds)
        assertEquals(480, bounds.outWidth)

        val erased = repo.eraseSampleData()
        assertEquals(allPapers.map { it.fileName }.toSet(), erased.toSet())
        erased.forEach(documents::delete)
        assertTrue(repo.currentDocuments().isEmpty())
        assertTrue(erased.none { documents.file(it).exists() })
    }

    @Test fun duplicateSampleTransferTriggersWarningWithoutTakingAReceiptNumber() = runTest {
        repo.loadSampleData()
        val nila = repo.currentPortfolio().activeLeases.first { it.tenant.name == "Nila Nair" }
        val before = repo.currentSettings().receiptSequence
        try {
            repo.recordPayment(nila.lease.id, 52_500, today, PaymentMode.UPI, "  demo-upi-water  ", "", null)
            fail("Expected the sample transfer reference to be detected")
        } catch (duplicate: DuplicatePaymentReference) {
            assertEquals("DEMO-UPI-WATER", duplicate.payment.reference)
        }
        assertEquals(before, repo.currentSettings().receiptSequence)
    }

    @Test fun refusedWhenRealDataExists() = runTest {
        repo.addProperty("My building", PropertyKind.BUILDING, "")
        assertFalse(repo.canLoadSampleData())
        try { repo.loadSampleData(); fail() } catch (e: RentException) { }
    }

    @Test fun eraseRemovesOnlySampleRecords() = runTest {
        repo.loadSampleData()
        // a real property, tenant and expense added afterwards
        val real = repo.addProperty("My building", PropertyKind.BUILDING, "")
        val unit = repo.addUnit(real, "G1", UnitType.BHK2, "0")
        val form = LeaseForm(unitId = unit, tenantName = "Real Tenant", phone = "9000000001", startDate = today, rent = "10000")
        repo.createLease((LeaseValidator.validate(form) as ValidationResult.Valid).value)
        repo.saveExpense(ExpenseLine(0, real, ExpenseCategory.REPAIRS, 50_000, today, PaymentMode.CASH, "Real plumber"))
        repo.saveExpense(ExpenseLine(0, null, ExpenseCategory.OTHER, 20_000, today, PaymentMode.CASH, "Real general"))

        repo.eraseSampleData().forEach(documents::delete)

        val p = repo.currentPortfolio()
        assertEquals(listOf("My building"), p.properties.map { it.name })
        assertEquals(listOf("Real Tenant"), p.activeLeases.map { it.tenant.name })
        assertEquals(setOf("Real plumber", "Real general"), repo.currentExpenses().map { it.vendor }.toSet())
        assertFalse(repo.hasSampleData.first())
        assertTrue(p.leases.values.flatMap { it.payments }.none { it.receiptNo.startsWith("DEMO/") })
    }

    @Test fun eraseThenLoadAgainOnAnEmptyApp() = runTest {
        repo.loadSampleData()
        repo.eraseSampleData().forEach(documents::delete)
        assertTrue(repo.canLoadSampleData())
        assertTrue(repo.currentPortfolio().leases.isEmpty())
        repo.loadSampleData()
        assertEquals(15, repo.currentPortfolio().leases.size)
    }
}
