package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** One-off amounts added to a tenant's dues on top of the monthly rent. */
enum class ExtraKind(val label: String) {
    ELECTRICITY("Electricity"),
    WATER("Water"),
    LATE_FEE("Late fee"),
    DEDUCTION("Deposit deduction"),
    /** Advance (overpayment) given back at move-out; brings the balance back to zero. */
    ADVANCE_REFUND("Advance refunded"),
    /** Monthly charge for a parking space, billed with the rent. */
    PARKING("Parking"),
    OTHER("Other charge");

    /** The owner may waive these from the statement. Settlement entries are fixed. */
    val waivable: Boolean get() = this != DEDUCTION && this != ADVANCE_REFUND

    val isMeter: Boolean get() = this == ELECTRICITY || this == WATER

    companion object {
        fun fromName(name: String): ExtraKind = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

/** An extra charge already stored. Waived charges stay in history but never count. */
data class ExtraChargeLine(
    val id: Long,
    val kind: ExtraKind,
    /** Month it belongs to (for reports). */
    val period: YearMonth,
    val amount: Long,
    /** Day it was added to the account. */
    val chargedOn: LocalDate,
    val dueDate: LocalDate,
    val title: String,
    val detail: String = "",
    val waived: Boolean = false,
)

/** An extra charge the app decided to create (late fee, meter bill). */
data class PlannedExtra(
    val leaseId: Long,
    val kind: ExtraKind,
    val period: YearMonth,
    val amount: Long,
    val chargedOn: LocalDate,
    val dueDate: LocalDate,
    val title: String,
    val detail: String,
) {
    /** Stops the same late fee / meter bill being added twice for a month. */
    val uniqueKey: String get() = ExtraKeys.key(kind, period)
}

object ExtraKeys {
    fun key(kind: ExtraKind, period: YearMonth): String = kind.name + ":" + Periods.toInt(period)
}

// ------------------------------------------------------------------ late fees

enum class LateFeeType(val label: String) { FIXED("Fixed amount"), PERCENT("% of the month's rent") }

/**
 * @param value paise for [LateFeeType.FIXED], basis points (200 = 2%) for [LateFeeType.PERCENT].
 * @param appliesFrom only months from here on get late fees, so turning the rule on never fines old dues.
 */
data class LateFeePolicy(
    val enabled: Boolean,
    val graceDays: Int,
    val type: LateFeeType,
    val value: Long,
    val appliesFrom: YearMonth,
) {
    val summary: String
        get() = if (!enabled) "Off" else {
            val amount = if (type == LateFeeType.FIXED) Money.format(value) else Percent.label(value.toInt()) + " of rent"
            "$amount after $graceDays ${if (graceDays == 1) "day" else "days"} grace"
        }
}

object LateFees {

    /** Fee for one unpaid month. Percent fees are rounded to the nearest rupee. */
    fun feeFor(policy: LateFeePolicy, monthCharge: Long): Long = when (policy.type) {
        LateFeeType.FIXED -> policy.value
        LateFeeType.PERCENT -> ((monthCharge * policy.value + 500_000) / 1_000_000) * 100
    }.coerceAtLeast(0)

    /**
     * One late fee per unpaid month, once the due date plus the grace period has passed.
     * Only monthly rent counts (not electricity or earlier late fees), only from [LateFeePolicy.appliesFrom],
     * and only for tenants still living there.
     */
    fun plan(
        policy: LateFeePolicy,
        leases: List<Pair<Long, Allocation>>,
        existingKeys: Set<Pair<Long, String>>,
        today: LocalDate,
    ): List<PlannedExtra> {
        if (!policy.enabled) return emptyList()
        val result = mutableListOf<PlannedExtra>()
        for ((leaseId, allocation) in leases) {
            allocation.buckets
                .filter { it.extraKind == null && it.period != null && !it.isSettled }
                .filter { !it.period!!.isBefore(policy.appliesFrom) }
                .filter { ChronoUnit.DAYS.between(it.dueDate, today) > policy.graceDays }
                .forEach { bucket ->
                    val period = bucket.period!!
                    if (leaseId to ExtraKeys.key(ExtraKind.LATE_FEE, period) in existingKeys) return@forEach
                    val fee = feeFor(policy, bucket.amount)
                    if (fee <= 0) return@forEach
                    result += PlannedExtra(
                        leaseId = leaseId, kind = ExtraKind.LATE_FEE, period = period, amount = fee,
                        chargedOn = today, dueDate = today,
                        title = "Late fee · " + Periods.shortLabel(period),
                        detail = "Rent unpaid ${policy.graceDays} days after " + Periods.dateLabel(bucket.dueDate),
                    )
                }
        }
        return result
    }
}

object Percent {
    /** 500 -> "5%", 250 -> "2.5%", 1275 -> "12.75%" */
    fun label(bp: Int): String {
        val whole = bp / 100
        val frac = (bp % 100).toString().padStart(2, '0').trimEnd('0')
        return if (frac.isEmpty()) "$whole%" else "$whole.$frac%"
    }

    /** "5" -> 500, "2.5" -> 250. Null if invalid or over 100%. */
    fun parse(text: String): Int? {
        val clean = text.trim().removeSuffix("%").trim()
        if (!Regex("""\d{1,3}(\.\d{1,2})?""").matches(clean)) return null
        val parts = clean.split(".")
        val bp = parts[0].toInt() * 100 + (if (parts.size > 1) parts[1].padEnd(2, '0').toInt() else 0)
        return bp.takeIf { it in 1..10_000 }
    }
}

// ------------------------------------------------------------------ meters

object MeterBilling {

    sealed interface Result {
        data class Ok(val unitsUsed: Long, val amount: Long, val detail: String) : Result
        data class Error(val message: String) : Result
    }

    /** Largest believable monthly consumption; protects against a missing or extra digit. */
    const val MAX_UNITS = 20_000L

    fun parseReading(text: String): Long? = text.trim().takeIf { Regex("""\d{1,9}""").matches(it) }?.toLong()

    /**
     * Bill = units used × rate, rounded to the nearest rupee.
     * @param ratePaise price per unit in paise (₹8.50 = 850).
     */
    fun bill(previousText: String, currentText: String, ratePaise: Long?): Result {
        val previous = parseReading(previousText) ?: return Result.Error("Enter the previous reading")
        val current = parseReading(currentText) ?: return Result.Error("Enter the current reading")
        if (current < previous) return Result.Error("Current reading can't be lower than the previous one")
        if (ratePaise == null || ratePaise <= 0) return Result.Error("Enter the rate per unit")
        val units = current - previous
        if (units > MAX_UNITS) return Result.Error("$units units looks too high — check the readings")
        val amount = ((units * ratePaise + 50) / 100) * 100
        return Result.Ok(units, amount, "$previous → $current = $units units × ${Money.format(ratePaise)}")
    }
}
