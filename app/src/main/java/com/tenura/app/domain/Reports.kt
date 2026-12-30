package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class DateRange(val start: LocalDate, val end: LocalDate) {
    init { require(!end.isBefore(start)) { "end before start" } }

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    /** Every month this range touches, oldest first. */
    val months: List<YearMonth>
        get() {
            val first = YearMonth.from(start)
            val count = ChronoUnit.MONTHS.between(first, YearMonth.from(end)).toInt()
            return (0..count).map { first.plusMonths(it.toLong()) }
        }

    companion object {
        fun month(period: YearMonth) = DateRange(period.atDay(1), period.atEndOfMonth())
    }
}

/** Indian financial year: 1 April to 31 March. */
data class FinancialYear(val startYear: Int) {
    val start: LocalDate get() = LocalDate.of(startYear, 4, 1)
    val end: LocalDate get() = LocalDate.of(startYear + 1, 3, 31)
    val range: DateRange get() = DateRange(start, end)

    /** "FY 2026-27" */
    val label: String get() = "FY $startYear-" + ((startYear + 1) % 100).toString().padStart(2, '0')

    fun previous() = FinancialYear(startYear - 1)
    fun next() = FinancialYear(startYear + 1)

    companion object {
        fun of(date: LocalDate) = FinancialYear(if (date.monthValue >= 4) date.year else date.year - 1)
    }
}

// ------------------------------------------------------------------ income statement

data class PropertyIncome(
    /** Null = general expenses not tied to one property. */
    val propertyId: Long?,
    val name: String,
    val rentReceived: Long,
    val expenses: Long,
    val byCategory: Map<ExpenseCategory, Long>,
) {
    val net: Long get() = rentReceived - expenses
}

data class MonthIncome(val period: YearMonth, val received: Long, val expenses: Long) {
    val net: Long get() = received - expenses
}

data class IncomeStatement(
    val range: DateRange,
    val properties: List<PropertyIncome>,
    val months: List<MonthIncome>,
    val byCategory: Map<ExpenseCategory, Long>,
    /** Deposits currently held for tenants living in the units (not income). */
    val depositsHeld: Long,
    /** Part of [totalReceived] that came from deposits at move-out. */
    val adjustedFromDeposits: Long,
) {
    val totalReceived: Long get() = properties.sumOf { it.rentReceived }
    val totalExpenses: Long get() = properties.sumOf { it.expenses }
    val net: Long get() = totalReceived - totalExpenses
    /** 0..100: share of income kept after expenses. */
    val marginPercent: Int get() = if (totalReceived <= 0) 0 else ((net * 100) / totalReceived).toInt().coerceIn(-999, 100)
}

/**
 * Rough "Income from house property" working for the owner's income-tax return.
 * Gross rent − municipal (property) tax = net annual value; minus 30% standard deduction and home-loan interest.
 * A planning aid only; the owner's CA should confirm.
 */
data class HousePropertyIncome(
    val grossRent: Long,
    val municipalTax: Long,
    val loanInterest: Long,
) {
    val netAnnualValue: Long get() = grossRent - municipalTax
    val standardDeduction: Long get() = if (netAnnualValue > 0) netAnnualValue * 30 / 100 else 0
    val taxable: Long get() = netAnnualValue - standardDeduction - loanInterest
}

// ------------------------------------------------------------------ collection, dues, registers

data class CollectionRow(
    val leaseId: Long,
    val tenant: String,
    val unit: String,
    val property: String,
    val expected: Long,
    val collected: Long,
    val status: RentStatus,
) {
    val pending: Long get() = (expected - collected).coerceAtLeast(0)
}

data class CollectionReport(val period: YearMonth, val rows: List<CollectionRow>) {
    val expected: Long get() = rows.sumOf { it.expected }
    val collected: Long get() = rows.sumOf { it.collected }
    val pending: Long get() = rows.sumOf { it.pending }
    val percent: Int get() = PeriodSummary(period, expected, collected).percent
}

data class DueRow(
    val leaseId: Long,
    val tenant: String,
    val phone: String,
    val unit: String,
    val property: String,
    val outstanding: Long,
    val oldestDue: LocalDate?,
    val daysLate: Int,
    val active: Boolean,
) {
    /** "86 days late", or "due 31 Dec 2026" while nothing is late yet. */
    val dueText: String
        get() = if (daysLate > 0 || oldestDue == null) Words.plural(daysLate, "day") + " late" else "due " + Periods.dateLabel(oldestDue)
}

data class PaymentRow(
    val paymentId: Long,
    val date: LocalDate,
    val receiptNo: String,
    val tenant: String,
    val unit: String,
    val property: String,
    val mode: PaymentMode,
    val reference: String,
    val amount: Long,
    val reversed: Boolean,
    val propertyId: Long? = null,
)

object Reports {

    fun income(portfolio: Portfolio, expenses: List<ExpenseLine>, range: DateRange): IncomeStatement {
        val leases = portfolio.leases.values
        val receivedByProperty = mutableMapOf<Long, Long>()
        val receivedByMonth = mutableMapOf<YearMonth, Long>()
        var fromDeposits = 0L
        leases.forEach { lv ->
            lv.payments.filter { !it.reversed && it.paidOn in range }.forEach { p ->
                receivedByProperty.merge(lv.property.id, p.amount, Long::plus)
                receivedByMonth.merge(YearMonth.from(p.paidOn), p.amount, Long::plus)
                if (p.mode == PaymentMode.DEPOSIT) fromDeposits += p.amount
            }
            // An advance handed back reduces what was actually earned.
            lv.extras.filter { it.kind == ExtraKind.ADVANCE_REFUND && !it.waived && it.chargedOn in range }.forEach { e ->
                receivedByProperty.merge(lv.property.id, -e.amount, Long::plus)
                receivedByMonth.merge(YearMonth.from(e.chargedOn), -e.amount, Long::plus)
            }
        }

        val inRange = expenses.filter { it.date in range }
        val expensesByProperty = inRange.groupBy { it.propertyId }
        val rows = portfolio.properties.map { property ->
            val list = expensesByProperty[property.id].orEmpty()
            PropertyIncome(
                propertyId = property.id, name = property.name,
                rentReceived = receivedByProperty[property.id] ?: 0,
                expenses = list.sumOf { it.amount },
                byCategory = categoryTotals(list),
            )
        }.toMutableList()
        // Expenses for properties that no longer exist are reported as general.
        val known = portfolio.properties.map { it.id }.toSet()
        val general = inRange.filter { it.propertyId == null || it.propertyId !in known }
        if (general.isNotEmpty()) {
            rows += PropertyIncome(null, "General", 0, general.sumOf { it.amount }, categoryTotals(general))
        }

        val months = range.months.map { ym ->
            MonthIncome(ym, receivedByMonth[ym] ?: 0, inRange.filter { YearMonth.from(it.date) == ym }.sumOf { it.amount })
        }
        return IncomeStatement(
            range = range,
            properties = rows,
            months = months,
            byCategory = categoryTotals(inRange),
            depositsHeld = portfolio.activeLeases.sumOf { it.lease.deposit },
            adjustedFromDeposits = fromDeposits,
        )
    }

    fun houseProperty(statement: IncomeStatement): HousePropertyIncome = HousePropertyIncome(
        grossRent = statement.totalReceived,
        municipalTax = statement.byCategory[ExpenseCategory.PROPERTY_TAX] ?: 0,
        loanInterest = statement.byCategory[ExpenseCategory.LOAN_INTEREST] ?: 0,
    )

    private fun categoryTotals(list: List<ExpenseLine>): Map<ExpenseCategory, Long> =
        list.groupBy { it.category }.mapValues { (_, v) -> v.sumOf { it.amount } }
            .toList().sortedByDescending { it.second }.toMap()

    /** What each tenant was billed for [period] and how much of it is paid. */
    fun collection(portfolio: Portfolio, period: YearMonth): CollectionReport {
        val rows = portfolio.leases.values.mapNotNull { lv ->
            val buckets = lv.allocation.buckets.filter { it.period == period && it.extraKind != ExtraKind.ADVANCE_REFUND }
            if (buckets.isEmpty()) return@mapNotNull null
            val expected = buckets.sumOf { it.amount }
            val collected = buckets.sumOf { it.paid }
            val firstDue = buckets.minOf { it.dueDate }
            val status = when {
                collected >= expected -> RentStatus.PAID
                portfolio.today.isAfter(firstDue) -> RentStatus.OVERDUE
                collected > 0 -> RentStatus.PART_PAID
                else -> RentStatus.DUE_SOON
            }
            CollectionRow(lv.lease.id, lv.tenant.name, lv.unit.label, lv.property.name, expected, collected, status)
        }.sortedWith(compareBy<CollectionRow> { it.property }.thenBy { PortfolioBuilder.naturalKey(it.unit) })
        return CollectionReport(period, rows)
    }

    /** Everyone who owes money, including tenants who have moved out. Most overdue first. */
    fun dues(portfolio: Portfolio): List<DueRow> = portfolio.leases.values
        .filter { it.allocation.outstanding > 0 }
        .map { lv ->
            val oldest = lv.allocation.oldestUnpaid
            val late = oldest?.let { ChronoUnit.DAYS.between(it.dueDate, portfolio.today).toInt().coerceAtLeast(0) } ?: 0
            DueRow(lv.lease.id, lv.tenant.name, lv.tenant.phone, lv.unit.label, lv.property.name,
                lv.allocation.outstanding, oldest?.dueDate, late, lv.lease.isActive)
        }
        .sortedWith(compareByDescending<DueRow> { it.daysLate }.thenByDescending { it.outstanding })

    /** Every receipt issued in [range], oldest first (reversed ones included and marked). */
    fun payments(portfolio: Portfolio, range: DateRange? = null): List<PaymentRow> = portfolio.leases.values
        .flatMap { lv ->
            lv.payments.filter { range == null || it.paidOn in range }.map { p ->
                PaymentRow(p.id, p.paidOn, p.receiptNo, lv.tenant.name, lv.unit.label, lv.property.name, p.mode, p.reference, p.amount, p.reversed, lv.property.id)
            }
        }
        .sortedWith(compareBy<PaymentRow> { it.date }.thenBy { it.receiptNo })
}

// ------------------------------------------------------------------ CSV (opens in Excel / Google Sheets)

object Csv {
    /** Byte-order mark so Excel reads ₹ and Indian names correctly. */
    const val BOM = "﻿"

    /** A text cell: quoted when needed, and protected against spreadsheet formulas (=, +, -, @). */
    fun text(value: String): String {
        var v = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        if (v.isNotEmpty() && v[0] in "=+-@\t") v = "'$v"
        return if (v.any { it == ',' || it == '"' } || v != v.trim()) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    /** A number cell in rupees with two decimals, e.g. 1850050 -> 18500.50 (no ₹ or commas, so Excel can sum it). */
    fun amount(paise: Long): String {
        val sign = if (paise < 0) "-" else ""
        val abs = kotlin.math.abs(paise)
        return sign + (abs / 100) + "." + (abs % 100).toString().padStart(2, '0')
    }

    fun date(date: LocalDate?): String = date?.toString() ?: ""

    /** Header cells are plain text; rows must already be built with [text] / [amount] / [date]. */
    fun build(header: List<String>, rows: List<List<String>>): String =
        BOM + (listOf(header.joinToString(",") { text(it) }) + rows.map { it.joinToString(",") }).joinToString("\r\n") + "\r\n"
}

object Exports {

    fun paymentsCsv(rows: List<PaymentRow>): String = Csv.build(
        listOf("Date", "Receipt no", "Tenant", "Unit", "Property", "Mode", "Reference", "Amount (Rs)", "Status"),
        rows.map {
            listOf(Csv.date(it.date), Csv.text(it.receiptNo), Csv.text(it.tenant), Csv.text(it.unit), Csv.text(it.property),
                Csv.text(it.mode.label), Csv.text(it.reference), Csv.amount(it.amount), Csv.text(if (it.reversed) "Reversed" else "Received"))
        },
    )

    fun expensesCsv(rows: List<ExpenseLine>, propertyName: (Long?) -> String): String = Csv.build(
        listOf("Date", "Property", "Category", "Paid to", "Mode", "Note", "Amount (Rs)"),
        rows.sortedBy { it.date }.map {
            listOf(Csv.date(it.date), Csv.text(propertyName(it.propertyId)), Csv.text(it.category.label), Csv.text(it.vendor),
                Csv.text(it.mode.label), Csv.text(it.note), Csv.amount(it.amount))
        },
    )

    fun duesCsv(rows: List<DueRow>): String = Csv.build(
        listOf("Tenant", "Mobile", "Unit", "Property", "Living there", "Oldest due", "Days late", "Outstanding (Rs)"),
        rows.map {
            listOf(Csv.text(it.tenant), Csv.text(Phone.display(it.phone)), Csv.text(it.unit), Csv.text(it.property),
                Csv.text(if (it.active) "Yes" else "Moved out"), Csv.date(it.oldestDue), it.daysLate.toString(), Csv.amount(it.outstanding))
        },
    )

    fun collectionCsv(report: CollectionReport): String = Csv.build(
        listOf("Property", "Unit", "Tenant", "Billed (Rs)", "Collected (Rs)", "Pending (Rs)", "Status"),
        report.rows.map {
            listOf(Csv.text(it.property), Csv.text(it.unit), Csv.text(it.tenant), Csv.amount(it.expected),
                Csv.amount(it.collected), Csv.amount(it.pending), Csv.text(it.status.label))
        } + listOf(listOf(Csv.text("Total"), "", "", Csv.amount(report.expected), Csv.amount(report.collected), Csv.amount(report.pending), "")),
    )

    fun incomeCsv(statement: IncomeStatement): String {
        val rows = mutableListOf<List<String>>()
        statement.properties.forEach {
            rows += listOf(Csv.text(it.name), Csv.amount(it.rentReceived), Csv.amount(it.expenses), Csv.amount(it.net))
        }
        rows += listOf(Csv.text("Total"), Csv.amount(statement.totalReceived), Csv.amount(statement.totalExpenses), Csv.amount(statement.net))
        rows += listOf("", "", "", "")
        rows += listOf(Csv.text("Month"), Csv.text("Received (Rs)"), Csv.text("Expenses (Rs)"), Csv.text("Net (Rs)"))
        statement.months.forEach {
            rows += listOf(Csv.text(Periods.shortLabel(it.period)), Csv.amount(it.received), Csv.amount(it.expenses), Csv.amount(it.net))
        }
        return Csv.build(listOf("Property", "Rent received (Rs)", "Expenses (Rs)", "Net (Rs)"), rows)
    }
}
