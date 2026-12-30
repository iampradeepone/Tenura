package com.tenura.app.domain

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveReconnectTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(d: Int, h: Int = 10) = LocalDateTime.of(2026, 12, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun asksOnlyWhenDriveIsOnPermissionIsMissingAndNotSnoozed() {
        val now = at(3)
        assertTrue(DriveReconnect.shouldPrompt(driveBackupOn = true, needsReconnect = true, snoozedUntil = 0L, now = now))
        assertFalse(DriveReconnect.shouldPrompt(driveBackupOn = false, needsReconnect = true, snoozedUntil = 0L, now = now))
        assertFalse(DriveReconnect.shouldPrompt(driveBackupOn = true, needsReconnect = false, snoozedUntil = 0L, now = now))
        // "Later" hides it for 12 hours, then it comes back.
        val snoozed = now + DriveReconnect.SNOOZE_MS
        assertFalse(DriveReconnect.shouldPrompt(true, true, snoozed, now + DriveReconnect.SNOOZE_MS - 1))
        assertTrue(DriveReconnect.shouldPrompt(true, true, snoozed, now + DriveReconnect.SNOOZE_MS))
    }

    @Test fun quietCheckRunsAtMostEveryHalfHour() {
        val now = at(3)
        assertTrue(DriveReconnect.checkDue(0L, now))
        assertFalse(DriveReconnect.checkDue(now - DriveReconnect.CHECK_EVERY_MS + 1, now))
        assertTrue(DriveReconnect.checkDue(now - DriveReconnect.CHECK_EVERY_MS, now))
        assertTrue(DriveReconnect.checkDue(now + 60_000, now))   // clock moved back
    }

    @Test fun lastBackupLineReadsNaturally() {
        val now = at(3, 20)
        assertEquals("No backup on Google Drive yet", DriveReconnect.lastBackupLine(0L, now, zone))
        assertEquals("Last backup today", DriveReconnect.lastBackupLine(at(3, 2), now, zone))
        assertEquals("Last backup yesterday", DriveReconnect.lastBackupLine(at(2, 2), now, zone))
        assertEquals("Last backup 3 days ago (Mon 30 Nov)", DriveReconnect.lastBackupLine(LocalDateTime.of(2026, 11, 30, 2, 0).atZone(zone).toInstant().toEpochMilli(), now, zone))
    }
}
