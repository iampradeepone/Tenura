package com.tenura.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class LeaseAlertKind { ENDING_SOON, EXPIRED }

data class LeaseAlert(val leaseId: Long, val kind: LeaseAlertKind, val endDate: LocalDate, val days: Int) {
    val message: String
        get() = when (kind) {
            LeaseAlertKind.ENDING_SOON -> if (days == 0) "Agreement ends today" else "Agreement ends in $days ${if (days == 1) "day" else "days"}"
            LeaseAlertKind.EXPIRED -> "Agreement expired $days ${if (days == 1) "day" else "days"} ago — renew it"
        }
}

object LeaseAlerts {
    /**
     * @param leases pairs of (leaseId, agreement end date) for leases where the tenant still lives there.
     * @return alerts sorted most urgent first: expired agreements, then soonest-ending.
     */
    fun compute(leases: List<Pair<Long, LocalDate?>>, today: LocalDate, windowDays: Int = 30): List<LeaseAlert> =
        leases.mapNotNull { (id, end) ->
            if (end == null) return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, end).toInt()
            when {
                days < 0 -> LeaseAlert(id, LeaseAlertKind.EXPIRED, end, -days)
                days <= windowDays -> LeaseAlert(id, LeaseAlertKind.ENDING_SOON, end, days)
                else -> null
            }
        }.sortedWith(compareBy<LeaseAlert> { it.kind != LeaseAlertKind.EXPIRED }.thenBy { it.endDate })
}
