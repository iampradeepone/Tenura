package com.tenura.app.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.BulkReminders
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.DocumentRules
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.LeaseValidator
import com.tenura.app.domain.PropertyKind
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

/** Phase 3: lease documents and the reminder log. */
@RunWith(AndroidJUnit4::class)
class Phase3RepositoryTest {

    private lateinit var db: RentDatabase
    private lateinit var repo: RentRepository
    private var today = LocalDate.of(2026, 11, 30)

    @Before fun setUp() {
        db = RentDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repo = RentRepository(db) { today }
    }

    @After fun tearDown() = db.close()

    private suspend fun leaseId(label: String = "A-101", start: LocalDate = LocalDate.of(2026, 10, 1)): Long {
        val p = db.propertyDao().getAll().firstOrNull()?.id ?: repo.addProperty("Residency", PropertyKind.BUILDING, "")
        val u = repo.addUnit(p, label, UnitType.BHK2, "1")
        val form = LeaseForm(unitId = u, tenantName = "Ramesh Kumar", phone = "9876543210", startDate = start, rent = "10000", dueDay = "5")
        return repo.createLease((LeaseValidator.validate(form) as ValidationResult.Valid).value)
    }

    @Test fun documentsAreStoredWithDefaultTitlesAndChecklist() = runTest {
        val id = leaseId()
        repo.addDocument(id, DocumentKind.ID_PROOF, "", "lease_$id/a.jpg", DocumentRules.JPEG, 1200)
        repo.addDocument(id, DocumentKind.ID_PROOF, "  ", "lease_$id/b.jpg", DocumentRules.JPEG, 1300)
        repo.addDocument(id, DocumentKind.AGREEMENT, "Agreement 2026", "lease_$id/c.pdf", DocumentRules.PDF, 50_000)
        val docs = repo.documents.first()
        assertEquals(listOf("ID proof", "ID proof 2", "Agreement 2026"), docs.map { it.title })
        assertTrue(docs.last().isPdf)
        assertEquals(mapOf(id to listOf(DocumentKind.PHOTO, DocumentKind.POLICE_VERIFICATION)), DocumentRules.missingByLease(listOf(id), docs))
    }

    @Test fun unsupportedFilesAreRejected() = runTest {
        val id = leaseId()
        try { repo.addDocument(id, DocumentKind.OTHER, "", "lease_$id/v.mp4", "video/mp4", 10); fail() } catch (e: RentException) { }
        try { repo.addDocument(999, DocumentKind.OTHER, "", "x.jpg", DocumentRules.JPEG, 10); fail() } catch (e: RentException) { }
    }

    @Test fun renameAndDeleteDocument() = runTest {
        val id = leaseId()
        val docId = repo.addDocument(id, DocumentKind.OTHER, "", "lease_$id/a.jpg", DocumentRules.JPEG, 10)
        repo.renameDocument(docId, "Police verification", DocumentKind.POLICE_VERIFICATION)
        assertEquals(DocumentKind.POLICE_VERIFICATION, repo.document(docId)!!.kind)
        try { repo.renameDocument(docId, " ", DocumentKind.OTHER); fail() } catch (e: RentException) { }
        assertEquals("lease_$id/a.jpg", repo.deleteDocument(docId).fileName)
        assertTrue(repo.currentDocuments().isEmpty())
        try { repo.deleteDocument(docId); fail() } catch (e: RentException) { }
    }

    @Test fun reminderLogKeepsLatestDayAndQuietensCandidates() = runTest {
        val id = leaseId()                                   // overdue: Oct + Nov unpaid
        assertTrue(BulkReminders.candidates(repo.currentPortfolio(), repo.lastReminded.first()).single().selectedByDefault)
        today = LocalDate.of(2026, 11, 25)
        repo.logReminder(id, 100)
        today = LocalDate.of(2026, 11, 29)
        repo.logReminder(id, 200)
        today = LocalDate.of(2026, 11, 30)
        val last = repo.lastReminded.first()
        assertEquals(LocalDate.of(2026, 11, 29), last[id])
        assertFalse(BulkReminders.candidates(repo.currentPortfolio(), last).single().selectedByDefault)
        assertEquals(2, repo.remindersFor(id).size)
    }
}
