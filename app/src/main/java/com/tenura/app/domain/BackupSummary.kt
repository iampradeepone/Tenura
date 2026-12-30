package com.tenura.app.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The one line at the top of Settings › Backup that answers "am I safe?", and the wording the two backup cards
 * share. Nightly backup goes to one place: Google Drive or a file.
 */
object BackupSummary {
    enum class Tone { GOOD, WARN, BAD }
    enum class Nightly { OFF, DRIVE, FILE }

    data class Line(val tone: Tone, val title: String, val detail: String)

    /** A backup older than this is called out, even if nightly backup is on. */
    const val STALE_DAYS = 3L

    fun line(
        nightly: Nightly,
        driveConnected: Boolean,
        drivePaused: Boolean,
        lastDriveVerified: Long?,
        lastFileSaved: Long?,
        lastError: String?,
        fileName: String = "",
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        /** A backup file saved by hand. Counts as a backup, but not as proof that the nightly one works. */
        lastManual: Long? = null,
    ): Line {
        val last = listOfNotNull(lastDriveVerified, lastFileSaved, lastManual).maxOrNull()
        return when {
            nightly == Nightly.DRIVE && drivePaused -> Line(
                Tone.BAD, "Google Drive backup is paused",
                (lastDriveVerified?.let { "Last Drive backup ${whenText(it, now, zone)}. " } ?: "") + "Tap Reconnect below to resume.",
            )
            nightly != Nightly.OFF && !lastError.isNullOrBlank() -> Line(Tone.BAD, "Last backup didn't finish", lastError)
            nightly == Nightly.DRIVE && lastDriveVerified != null -> fresh(
                lastDriveVerified, now, zone, "Last backup ${whenText(lastDriveVerified, now, zone)} · checked on Google Drive",
            )
            nightly == Nightly.FILE && lastFileSaved != null -> fresh(
                lastFileSaved, now, zone,
                "Last file saved ${whenText(lastFileSaved, now, zone)}" + (fileName.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
            )
            nightly != Nightly.OFF -> Line(Tone.WARN, "First backup is on its way", "It runs tonight, or back up now below.")
            last != null || driveConnected -> Line(
                Tone.WARN, "Nightly backup is off",
                (last?.let { "Last backup ${whenText(it, now, zone)}. " } ?: "") + "Turn on “every night” below.",
            )
            else -> Line(Tone.WARN, "No backup yet", "Connect Google Drive or save a backup file, so a lost phone never means lost records.")
        }
    }

    private fun fresh(at: Long, now: Long, zone: ZoneId, detail: String): Line {
        val days = ChronoUnit.DAYS.between(day(at, zone), day(now, zone))
        return if (days > STALE_DAYS) Line(Tone.WARN, "Last backup was $days days ago", detail)
        else Line(Tone.GOOD, "Your records are backed up", detail)
    }

    /** "today, 2:05 AM", "yesterday, 2:03 AM", "Tue 1 Dec, 2:06 AM". */
    fun whenText(at: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val time = Instant.ofEpochMilli(at).atZone(zone).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
        return when (ChronoUnit.DAYS.between(day(at, zone), day(now, zone))) {
            0L -> "today, $time"
            1L -> "yesterday, $time"
            else -> Instant.ofEpochMilli(at).atZone(zone).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)) + ", $time"
        }
    }

    private fun day(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
}
