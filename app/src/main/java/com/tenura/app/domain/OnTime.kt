package com.tenura.app.domain

import java.time.LocalDateTime
import java.time.LocalTime

/** When the app wakes by itself, and how it avoids doing the same daily job twice. */
object OnTime {
    const val RENT_HOUR = 9
    const val BACKUP_HOUR = 2

    /** The next [hour]:00 strictly after [now]. */
    fun next(now: LocalDateTime, hour: Int): LocalDateTime {
        val today = now.toLocalDate().atTime(LocalTime.of(hour, 0))
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** A scheduled backup is skipped if one already succeeded within the last 18 hours (so two triggers don't both run). */
    fun backupAlreadyDone(lastSuccess: Long?, now: Long): Boolean =
        lastSuccess != null && lastSuccess > 0 && now - lastSuccess in 0 until 18L * 60 * 60 * 1000

    /** Rent notifications go out once a day, however many triggers fire. [lastDay] and [today] are epoch days. */
    fun notifiedToday(lastDay: Long, today: Long): Boolean = lastDay == today
}
