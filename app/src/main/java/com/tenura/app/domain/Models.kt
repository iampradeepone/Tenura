package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

enum class PropertyKind(val label: String) { BUILDING("Apartment building"), HOUSE("Standalone house") }

enum class UnitType(val label: String) {
    RK1("1RK"), BHK1("1BHK"), BHK2("2BHK"), BHK3("3BHK"), BHK4("4BHK"), BHK5_PLUS("5+ BHK"),
    STUDIO("Studio apartment"), DUPLEX("Duplex"), PENTHOUSE("Penthouse"), VILLA("Villa"),
    ROW_HOUSE("Row house"), INDEPENDENT_FLOOR("Independent floor"), ROOM("Single room"), OTHER("Other");

    companion object {
        fun fromName(name: String): UnitType = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class PaymentMode(val label: String) {
    UPI("UPI"), CASH("Cash"), BANK("Bank transfer"), CHEQUE("Cheque"),
    /** Dues recovered from the security deposit at move-out. Created by the app, never picked by hand. */
    DEPOSIT("Adjusted from deposit");

    /** Cash and deposit adjustments have no reference number; everything else should. */
    val needsReference: Boolean get() = this != CASH && this != DEPOSIT

    companion object {
        fun fromName(name: String): PaymentMode = entries.firstOrNull { it.name == name } ?: CASH

        /** Modes offered on the "Record payment" and expense forms. */
        val selectable: List<PaymentMode> = listOf(UPI, CASH, BANK, CHEQUE)
    }
}

/** Collection status of a unit / lease, in order of urgency (most urgent last). */
enum class RentStatus(val label: String) {
    VACANT("Vacant"),
    PAID("Paid"),
    DUE_SOON("Due soon"),
    PART_PAID("Part paid"),
    OVERDUE("Overdue");
}

/** Billing terms of a lease, as needed by [BillingEngine]. */
data class LeaseTerms(
    val leaseId: Long,
    val startDate: LocalDate,
    /** First month the app should bill (lets you start using the app mid-lease without back-billing). */
    val billingStart: YearMonth,
    /** Move-out date. Billing stops after this month. Null while the tenant still lives there. */
    val endedOn: LocalDate?,
    val rent: Long,
    val maintenance: Long,
    val dueDay: Int,
    /** Automatic periodic rent increase, if agreed. */
    val escalation: Escalation? = null,
)

data class ChargeKey(val leaseId: Long, val period: YearMonth)

data class PlannedCharge(
    val leaseId: Long,
    val period: YearMonth,
    val rent: Long,
    val maintenance: Long,
    val dueDate: LocalDate,
) {
    val total: Long get() = rent + maintenance
}

/** A monthly charge already stored. */
data class ChargeLine(
    val id: Long,
    val period: YearMonth,
    val rent: Long,
    val maintenance: Long,
    val dueDate: LocalDate,
) {
    val total: Long get() = rent + maintenance
}

/** A payment already stored. Reversed payments stay in history but never count towards balances. */
data class PaymentLine(
    val id: Long,
    val amount: Long,
    val paidOn: LocalDate,
    val mode: PaymentMode,
    val reference: String,
    val receiptNo: String,
    val reversed: Boolean,
)

object Periods {
    /** Stores a month as an Int like 202611 so it sorts naturally. */
    fun toInt(period: YearMonth): Int = period.year * 100 + period.monthValue

    fun fromInt(value: Int): YearMonth = YearMonth.of(value / 100, value % 100)

    /** "November 2026" */
    fun label(period: YearMonth): String =
        period.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + period.year

    /** "Nov 2026" */
    fun shortLabel(period: YearMonth): String =
        period.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + period.year

    /** "October to December 2026", "November 2026 to January 2027", or one month when [until] is null or the same month. */
    fun rangeLabel(from: YearMonth, until: YearMonth?): String = when {
        until == null || !until.isAfter(from) -> label(from)
        until.year == from.year -> from.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " to " + label(until)
        else -> label(from) + " to " + label(until)
    }

    /** "Oct-Dec 2026": plain ASCII, so it is safe in a UPI payment note. */
    fun shortRangeLabel(from: YearMonth, until: YearMonth?): String = when {
        until == null || !until.isAfter(from) -> shortLabel(from)
        until.year == from.year -> from.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + "-" + shortLabel(until)
        else -> shortLabel(from) + "-" + shortLabel(until)
    }

    /** "18 Nov 2026" */
    fun dateLabel(date: LocalDate): String =
        date.dayOfMonth.toString() + " " + date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + date.year
}
