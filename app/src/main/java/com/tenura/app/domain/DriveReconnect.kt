package com.tenura.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * When Google withdraws Tenura's Drive permission (in Testing mode it lapses after about a week), nightly backups
 * can't run until the owner confirms again. These rules decide when to look for that quietly and when to ask.
 */
object DriveReconnect {
    /** "Later" hides the prompt for this long. */
    const val SNOOZE_MS = 12L * 60 * 60 * 1000

    /** The quiet permission check on opening the app runs at most this often. */
    const val CHECK_EVERY_MS = 30L * 60 * 1000

    /** Ask only when Drive backup is on, permission is missing, and the owner hasn't just said "Later". */
    fun shouldPrompt(driveBackupOn: Boolean, needsReconnect: Boolean, snoozedUntil: Long, now: Long): Boolean =
        driveBackupOn && needsReconnect && now >= snoozedUntil

    fun checkDue(lastCheck: Long, now: Long): Boolean = lastCheck <= 0L || now - lastCheck >= CHECK_EVERY_MS || now < lastCheck

    /** "Last backup today", "Last backup yesterday", "Last backup 4 days ago (Mon 30 Nov)" or "No backup yet". */
    fun lastBackupLine(lastVerified: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        if (lastVerified <= 0L) return "No backup on Google Drive yet"
        val then = Instant.ofEpochMilli(lastVerified).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(then, today)
        return when {
            days <= 0L -> "Last backup today"
            days == 1L -> "Last backup yesterday"
            else -> "Last backup $days days ago (${day(then)})"
        }
    }

    private fun day(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))
}
