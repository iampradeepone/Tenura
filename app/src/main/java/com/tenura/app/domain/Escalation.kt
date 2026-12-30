package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * An agreed automatic rent increase, e.g. 5% every 12 months.
 *
 * @param percentBp increase in basis points (500 = 5%).
 * @param everyMonths how often the increase repeats (usually 11 or 12).
 * @param firstPeriod the first month the increased rent is billed.
 */
data class Escalation(val percentBp: Int, val everyMonths: Int, val firstPeriod: YearMonth) {
    init {
        require(percentBp in 1..10_000) { "percentBp must be 1..10000" }
        require(everyMonths in 1..60) { "everyMonths must be 1..60" }
    }

    /** "5%" or "7.5%" */
    val percentLabel: String get() = Percent.label(percentBp)

    /** "5% every 12 months" */
    val summary: String get() = "$percentLabel every $everyMonths months"
}

object RentEscalation {

    /** Increased rents are rounded to the nearest ₹10, as most landlords do. */
    const val ROUND_TO_PAISE = 1_000L

    /** Typical first increase: one cycle after the lease starts (12 months after a 1 Apr start -> April next year). */
    fun defaultFirstPeriod(startDate: LocalDate, everyMonths: Int): YearMonth =
        YearMonth.from(startDate).plusMonths(everyMonths.toLong())

    /** First increase that is still in the future: the next lease anniversary after [current]. */
    fun nextAnniversary(startDate: LocalDate, everyMonths: Int, current: YearMonth): YearMonth {
        var first = defaultFirstPeriod(startDate, everyMonths)
        while (!first.isAfter(current)) first = first.plusMonths(everyMonths.toLong())
        return first
    }

    /** How many increases have applied by [period] (0 before the first increase). */
    fun steps(escalation: Escalation?, period: YearMonth): Int {
        if (escalation == null || period.isBefore(escalation.firstPeriod)) return 0
        val months = ChronoUnit.MONTHS.between(escalation.firstPeriod, period)
        return 1 + (months / escalation.everyMonths).toInt()
    }

    /** One increase step, rounded to the nearest ₹10 (half up). */
    fun increase(rent: Long, percentBp: Int): Long {
        val raised = rent * (10_000 + percentBp) / 10_000
        return ((raised + ROUND_TO_PAISE / 2) / ROUND_TO_PAISE) * ROUND_TO_PAISE
    }

    /** Rent billed for [period], given the lease's base rent. */
    fun rentFor(baseRent: Long, escalation: Escalation?, period: YearMonth): Long {
        var rent = baseRent
        repeat(steps(escalation, period)) { rent = increase(rent, escalation!!.percentBp) }
        return rent
    }

    /** The next increase after [current]: the month it starts and the new rent. Null when no increase is set. */
    fun nextIncrease(baseRent: Long, escalation: Escalation?, current: YearMonth): Pair<YearMonth, Long>? {
        escalation ?: return null
        val next = if (current.isBefore(escalation.firstPeriod)) {
            escalation.firstPeriod
        } else {
            escalation.firstPeriod.plusMonths(steps(escalation, current).toLong() * escalation.everyMonths)
        }
        return next to rentFor(baseRent, escalation, next)
    }
}
