package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Backup file format, lease documents and "Remind all". */
class Phase3Test {

    // ---- backup format ----

    @Test fun detectsZipAndLegacyDatabase() {
        assertEquals(BackupFormat.Kind.ZIP, BackupFormat.detect(byteArrayOf(0x50, 0x4B, 3, 4, 20, 0)))
        assertEquals(BackupFormat.Kind.SQLITE, BackupFormat.detect("SQLite format 3\u0000extra".toByteArray(Charsets.US_ASCII)))
        assertEquals(BackupFormat.Kind.UNKNOWN, BackupFormat.detect("hello".toByteArray()))
        assertEquals(BackupFormat.Kind.UNKNOWN, BackupFormat.detect(ByteArray(0)))
    }

    @Test fun onlySafeEntriesAreRestored() {
        assertTrue(BackupFormat.isSafeEntry("tenura.db"))
        assertTrue(BackupFormat.isSafeEntry("shivashree.db"))   // backups made before the rename still restore
        assertTrue(BackupFormat.isSafeEntry("manifest.json"))
        assertTrue(BackupFormat.isSafeEntry("documents/lease_3/a1b2.jpg"))
        assertFalse(BackupFormat.isSafeEntry("documents/../../shared_prefs/x.xml"))
        assertFalse(BackupFormat.isSafeEntry("/data/data/x"))
        assertFalse(BackupFormat.isSafeEntry("documents\\..\\x"))
        assertFalse(BackupFormat.isSafeEntry("documents/"))
        assertFalse(BackupFormat.isSafeEntry("other.db"))
        assertFalse(BackupFormat.isSafeEntry("documents/./x.jpg"))
    }

    @Test fun manifestAndNames() {
        assertEquals(
            """{"app":"Tenura","appVersion":"3.0.0","createdAt":"2026-11-30T21:00","schemaVersion":3,"documents":12}""",
            BackupFormat.manifest("3.0.0", "2026-11-30T21:00", 3, 12),
        )
        assertEquals("Tenura-backup-2026-11-30.zip", BackupFormat.fileName(LocalDate.of(2026, 11, 30)))
    }

    @Test fun backupLocationFromProvider() {
        assertEquals(BackupFormat.Location.GOOGLE_DRIVE, BackupFormat.location("com.google.android.apps.docs.storage"))
        assertEquals(BackupFormat.Location.THIS_PHONE, BackupFormat.location("com.android.externalstorage.documents"))
        assertFalse(BackupFormat.location("com.android.providers.downloads.documents").offPhone)
        assertEquals(BackupFormat.Location.OTHER_APP, BackupFormat.location("com.dropbox.android.FileCache"))
    }

    @Test fun backupAgeAndStaleness() {
        val now = 1_000_000_000_000L
        val hour = 3_600_000L
        assertEquals("Not backed up yet", BackupFormat.ageLabel(null, now))
        assertEquals("Backed up just now", BackupFormat.ageLabel(now - 30_000, now))
        assertEquals("Backed up 1 hour ago", BackupFormat.ageLabel(now - hour, now))
        assertEquals("Backed up 5 hours ago", BackupFormat.ageLabel(now - 5 * hour, now))
        assertEquals("Backed up yesterday", BackupFormat.ageLabel(now - 30 * hour, now))
        assertEquals("Backed up 4 days ago", BackupFormat.ageLabel(now - 100 * hour, now))
        assertFalse(BackupFormat.isStale(false, null, 0, now))
        assertFalse(BackupFormat.isStale(true, null, now - hour, now))        // just turned on
        assertTrue(BackupFormat.isStale(true, null, now - 80 * hour, now))    // never worked in 3+ days
        assertTrue(BackupFormat.isStale(true, now - 73 * hour, 0, now))
        assertFalse(BackupFormat.isStale(true, now - 10 * hour, 0, now))
    }

    // ---- documents ----

    private fun doc(id: Long, lease: Long, kind: DocumentKind) =
        DocumentInfo(id, lease, kind, kind.label, "lease_$lease/$id.jpg", DocumentRules.JPEG, 1000, LocalDate.of(2026, 11, 1))

    @Test fun checklistShowsMissingRequiredPapers() {
        assertEquals(DocumentKind.requiredKinds, DocumentRules.missing(emptyList()))
        assertEquals(listOf(DocumentKind.POLICE_VERIFICATION), DocumentRules.missing(listOf(DocumentKind.AGREEMENT, DocumentKind.ID_PROOF, DocumentKind.PHOTO)))
        val missing = DocumentRules.missingByLease(
            listOf(1L, 2L),
            listOf(doc(1, 1, DocumentKind.AGREEMENT), doc(2, 1, DocumentKind.ID_PROOF), doc(3, 1, DocumentKind.POLICE_VERIFICATION), doc(4, 2, DocumentKind.ID_PROOF)),
        )
        assertEquals(mapOf(1L to listOf(DocumentKind.PHOTO), 2L to listOf(DocumentKind.AGREEMENT, DocumentKind.PHOTO, DocumentKind.POLICE_VERIFICATION)), missing)
        assertEquals(listOf(DocumentKind.PAN, DocumentKind.ADDRESS_PROOF, DocumentKind.OCCUPATION_PROOF), DocumentKind.recommendedKinds)
    }

    @Test fun photosAreScaledDownNeverUp() {
        assertEquals(2000 to 1500, DocumentRules.scaledSize(4000, 3000))
        assertEquals(1125 to 2000, DocumentRules.scaledSize(2250, 4000))
        assertEquals(800 to 600, DocumentRules.scaledSize(800, 600))
        assertEquals(4, DocumentRules.sampleSize(8000, 6000, 2000))
        assertEquals(1, DocumentRules.sampleSize(1200, 900, 2000))
    }

    @Test fun documentHelpers() {
        assertTrue(DocumentRules.isSupported("image/heic"))
        assertTrue(DocumentRules.isSupported("application/pdf"))
        assertFalse(DocumentRules.isSupported("video/mp4"))
        assertFalse(DocumentRules.isSupported(null))
        assertEquals("ID proof", DocumentRules.defaultTitle(DocumentKind.ID_PROOF, 0))
        assertEquals("ID proof 2", DocumentRules.defaultTitle(DocumentKind.ID_PROOF, 1))
        assertEquals("820 KB", DocumentRules.sizeLabel(820 * 1024))
        assertEquals("1.4 MB", DocumentRules.sizeLabel(1_468_006))
        assertEquals("500 B", DocumentRules.sizeLabel(500))
    }

    // ---- remind all ----

    private val today = LocalDate.of(2026, 11, 30)
    private val nov = YearMonth.of(2026, 11)
    private val portfolio = PortfolioBuilder.build(
        today,
        listOf(PropertyInfo(1, "Residency", PropertyKind.BUILDING)),
        listOf(UnitInfo(10, 1, "A-1", UnitType.BHK1), UnitInfo(11, 1, "A-2", UnitType.BHK1), UnitInfo(12, 1, "A-3", UnitType.BHK1)),
        listOf(TenantInfo(100, "Ramesh Kumar", "9876543210"), TenantInfo(101, "Priya Sharma", "9123456780"), TenantInfo(102, "Anil", "9988776655")),
        listOf(
            LeaseInfo(1, 10, 100, LocalDate.of(2026, 5, 1), null, null, nov, Money.rupees(10_000), 0, 0, 5, 0),   // 25 days late
            LeaseInfo(2, 11, 101, LocalDate.of(2026, 5, 1), null, null, nov, Money.rupees(12_000), 0, 0, 20, 0),  // 10 days late
            LeaseInfo(3, 12, 102, LocalDate.of(2026, 5, 1), null, null, nov, Money.rupees(9_000), 0, 0, 5, 0),    // paid
        ),
        listOf(
            1L to ChargeLine(1, nov, Money.rupees(10_000), 0, LocalDate.of(2026, 11, 5)),
            2L to ChargeLine(2, nov, Money.rupees(12_000), 0, LocalDate.of(2026, 11, 20)),
            3L to ChargeLine(3, nov, Money.rupees(9_000), 0, LocalDate.of(2026, 11, 5)),
        ),
        listOf(3L to PaymentLine(1, Money.rupees(9_000), LocalDate.of(2026, 11, 2), PaymentMode.UPI, "", "R1", false)),
    )

    @Test fun candidatesAreOverdueTenantsMostLateFirst() {
        val c = BulkReminders.candidates(portfolio, mapOf(2L to today.minusDays(1)))
        assertEquals(listOf("Ramesh Kumar", "Priya Sharma"), c.map { it.tenantName })
        assertTrue(c[0].selectedByDefault)
        assertFalse(c[1].selectedByDefault)                       // reminded yesterday
        assertEquals("Reminded yesterday", c[1].lastRemindedLabel(today))
        assertNull(c[0].lastRemindedLabel(today))
        assertEquals(25, c[0].daysLate)
        assertEquals(Money.rupees(10_000), c[0].amount)
        assertTrue(BulkReminders.candidates(portfolio, mapOf(2L to today.minusDays(3)))[1].selectedByDefault)
    }

    @Test fun toneAndMessages() {
        val c = BulkReminders.candidates(portfolio, emptyMap())
        assertEquals(ReminderTone.GENTLE, BulkReminders.suggestedTone(c))
        assertEquals(ReminderTone.FIRM, BulkReminders.suggestedTone(c.map { it.copy(daysLate = 45) }))
        val gentle = BulkReminders.message(c[0], ReminderTone.GENTLE, "Lakeview Rentals", "ssh@ybl")
        assertTrue(gentle.startsWith("Hi Ramesh 🙏\n\nThis is a gentle reminder that your rent is pending."))
        assertTrue(gentle.contains("📅 Month: *November 2026*\n🏠 House no.: *A-1*\n💰 Amount due: *₹10,000*"))
        val firm = BulkReminders.message(c[0], ReminderTone.FIRM, "Lakeview Rentals", "")
        assertEquals(
            "Dear Ramesh,\n\nYour rent is now *25 days overdue*.\n\n" +
                "📅 Month: *November 2026*\n🏠 House no.: *A-1*\n💰 Amount due: *₹10,000*\n\n" +
                "Please clear the dues within *3 days*, or reply with the date you will pay.\n\nRegards,\n*Lakeview Rentals*",
            firm,
        )
    }

    @Test fun reminderRunMovesThroughTheQueue() {
        var run = ReminderRun(listOf(1L, 2L, 3L))
        assertEquals(1L, run.current)
        assertEquals(2L, run.next)
        run = run.markSent()
        run = run.skip()
        assertEquals(3L, run.current)
        assertEquals(2f / 3f, run.progress, 0.001f)
        run = run.markSent()
        assertTrue(run.isFinished)
        assertNull(run.current)
        assertEquals(listOf(1L, 3L), run.sent)
        assertEquals(listOf(2L), run.skipped)
        assertEquals(run, run.markSent())                       // no-op when finished
    }
}
