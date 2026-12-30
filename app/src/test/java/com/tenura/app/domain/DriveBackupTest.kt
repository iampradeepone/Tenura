package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class DriveBackupTest {
    private val ist = ZoneId.of("Asia/Kolkata")

    private fun backup(id: String, at: Long, size: Long = 2048, md5: String = "abc", schema: Int = 4, name: String? = null) =
        RemoteBackup(id, name ?: "tenura-backup-$id.zip", size, at, md5, schemaVersion = schema)

    @Test fun fileNameIsDatedAndRecognised() {
        val name = DriveBackupPolicy.fileName(LocalDateTime.of(2026, 11, 30, 2, 5))
        assertEquals("tenura-backup-2026-11-30-0205.zip", name)
        assertTrue(DriveBackupPolicy.isOurs("shivashree-backup-2026-11-30-0205.zip"))   // made before the rename
        assertTrue(DriveBackupPolicy.isOurs(name))
        assertFalse(DriveBackupPolicy.isOurs("notes.txt"))
        assertFalse(DriveBackupPolicy.isOurs("tenura-backup-2026.json"))
    }

    @Test fun verifiedOnlyWhenDriveHasTheSameBytes() {
        val remote = backup("a", 1, size = 5000, md5 = "9E107D9D372BB6826BD81D3542A419D6")
        assertTrue(DriveBackupPolicy.isVerified("9e107d9d372bb6826bd81d3542a419d6", 5000, remote))
        assertFalse("different checksum", DriveBackupPolicy.isVerified("00007d9d372bb6826bd81d3542a419d6", 5000, remote))
        assertFalse("different size", DriveBackupPolicy.isVerified("9e107d9d372bb6826bd81d3542a419d6", 4999, remote))
        assertFalse("Drive reported no checksum", DriveBackupPolicy.isVerified("", 5000, remote.copy(md5 = "")))
    }

    @Test fun hexMatchesDriveFormat() {
        val md5 = MessageDigest.getInstance("MD5").digest("The quick brown fox jumps over the lazy dog".toByteArray())
        assertEquals("9e107d9d372bb6826bd81d3542a419d6", DriveBackupPolicy.hex(md5))
    }

    @Test fun latestRestorableIsNewestThisVersionCanOpen() {
        val all = listOf(
            backup("old", 100), backup("new", 300), backup("future", 400, schema = 9),
            backup("empty", 500, size = 0), backup("other", 600, name = "photo.jpg"),
        )
        assertEquals(listOf("new", "old"), DriveBackupPolicy.restorable(all, currentSchema = 4).map { it.id })
        assertEquals("new", DriveBackupPolicy.latest(all, 4)?.id)
        assertNull(DriveBackupPolicy.latest(emptyList(), 4))
    }

    @Test fun keepsNewestThreeAndNeverDeletesTheFreshUpload() {
        val all = (1..5).map { backup("b$it", it * 10L) } + backup("x", 1, name = "notes.txt")
        assertEquals(listOf("b2", "b1"), DriveBackupPolicy.toDelete(all, justUploaded = "b5").map { it.id })
        // Clock skew: the fresh upload sorts as oldest — still kept.
        val skewed = all.map { if (it.id == "b1") it.copy(modifiedMillis = 0) else it }
        assertFalse(DriveBackupPolicy.toDelete(skewed, justUploaded = "b1").any { it.id == "b1" })
        assertTrue(DriveBackupPolicy.toDelete(all.take(3), null).isEmpty())
    }

    @Test fun describeReadsNaturally() {
        val at = LocalDateTime.of(2026, 11, 30, 14, 1).atZone(ist).toInstant().toEpochMilli()
        val b = RemoteBackup("1", "tenura-backup-x.zip", 4_404_019, at, "m", device = "Pixel 8", tenants = 12)
        assertEquals("30 Nov 2026, 2:01 PM · 4.2 MB · 12 tenants · Pixel 8", DriveBackupPolicy.describe(b, ist))
        assertEquals("1 Jan 1970, 12:00 AM", DriveBackupPolicy.whenLabel(0, ZoneOffset.UTC))
    }
}

class SetupChecklistTest {
    private val fresh = SetupChecklist.Input(false, false, false, false, false)

    @Test fun freshOwnerSeesEveryStepInOrder() {
        assertEquals(SetupChecklist.Step.entries.toList(), SetupChecklist.pending(fresh))
        assertEquals(0f, SetupChecklist.progress(fresh), 0f)
    }

    @Test fun stepsTickOffIndependently() {
        val i = fresh.copy(hasProperty = true, hasTenant = true, hasUpi = true)
        assertEquals(listOf(SetupChecklist.Step.DETAILS, SetupChecklist.Step.BACKUP), SetupChecklist.pending(i))
        assertEquals(0.6f, SetupChecklist.progress(i), 0.001f)
    }

    @Test fun activeOwnerHasNothingPending() {
        val all = SetupChecklist.Input(true, true, true, true, true)
        assertTrue(SetupChecklist.pending(all).isEmpty())
        assertEquals(1f, SetupChecklist.progress(all), 0f)
    }
}
