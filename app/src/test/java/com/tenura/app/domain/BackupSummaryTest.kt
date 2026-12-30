package com.tenura.app.domain

import com.tenura.app.domain.BackupSummary.Nightly
import com.tenura.app.domain.BackupSummary.Tone
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSummaryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()
    private val now = at(4, 9)

    private fun line(nightly: Nightly, connected: Boolean = true, paused: Boolean = false, drive: Long? = null, file: Long? = null, error: String? = null) =
        BackupSummary.line(nightly, connected, paused, drive, file, error, "Tenura-auto-backup.zip", now, zone)

    @Test fun healthyDriveAndFileBackupsSayWhen() {
        val drive = line(Nightly.DRIVE, drive = at(4, 2, 5))
        assertEquals(Tone.GOOD, drive.tone)
        assertEquals("Your records are backed up", drive.title)
        assertEquals("Last backup today, 2:05 AM · checked on Google Drive", drive.detail)
        val file = line(Nightly.FILE, connected = false, file = at(3, 2, 4))
        assertEquals("Last file saved yesterday, 2:04 AM · Tenura-auto-backup.zip", file.detail)
    }

    @Test fun pausedFailedAndStaleAreCalledOut() {
        val paused = line(Nightly.DRIVE, paused = true, drive = at(1, 2, 6))
        assertEquals(Tone.BAD, paused.tone)
        assertEquals("Last Drive backup Tue 1 Dec, 2:06 AM. Tap Reconnect below to resume.", paused.detail)
        assertEquals(Tone.BAD, line(Nightly.DRIVE, drive = at(4, 2), error = "Google Drive is full").tone)
        val stale = line(Nightly.DRIVE, drive = LocalDateTime.of(2026, 11, 29, 2, 0).atZone(zone).toInstant().toEpochMilli())
        assertEquals(Tone.WARN, stale.tone)
        assertEquals("Last backup was 5 days ago", stale.title)
    }

    @Test fun offAndFirstTimeNudgeGently() {
        assertEquals("No backup yet", line(Nightly.OFF, connected = false).title)
        val off = line(Nightly.OFF, drive = at(2, 2))
        assertEquals("Nightly backup is off", off.title)
        assertTrue(off.detail.startsWith("Last backup Wed 2 Dec, 2:00 AM."))
        assertEquals("First backup is on its way", line(Nightly.DRIVE).title)
    }

    @Test fun aFileSavedByHandCountsButNeverHidesTheNightlyBackup() {
        fun manual(nightly: Nightly, drive: Long? = null) =
            BackupSummary.line(nightly, false, false, drive, null, null, now = now, zone = zone, lastManual = at(4, 8, 14))
        assertEquals("Last backup today, 8:14 AM. Turn on “every night” below.", manual(Nightly.OFF).detail)
        assertEquals("First backup is on its way", manual(Nightly.DRIVE).title)
        assertEquals("Last backup was 4 days ago", BackupSummary.line(Nightly.DRIVE, true, false,
            LocalDateTime.of(2026, 11, 30, 2, 0).atZone(zone).toInstant().toEpochMilli(), null, null, now = now, zone = zone, lastManual = at(4, 8)).title)
    }
}
