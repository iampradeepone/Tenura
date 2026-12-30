package com.tenura.app.receipt

import android.content.Context
import com.tenura.app.data.SettlementData
import com.tenura.app.domain.CollectionReport
import com.tenura.app.domain.DateRange
import com.tenura.app.domain.DueRow
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.Exports
import com.tenura.app.domain.FinancialYear
import com.tenura.app.domain.IncomeStatement
import com.tenura.app.domain.LeaseView
import com.tenura.app.domain.StatementView
import com.tenura.app.domain.EntryKind
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentRow
import com.tenura.app.domain.Periods
import com.tenura.app.domain.Phone
import com.tenura.app.domain.Reports
import java.io.File

/** The reports the owner can share, each as a PDF (to read/print) or CSV (opens in Excel / Google Sheets). */
enum class ReportKind(val title: String, val description: String) {
    COLLECTION("Monthly collection", "Billed, collected and pending per tenant for a month"),
    DUES("Dues list", "Everyone who owes money, most overdue first"),
    INCOME("Income & expenses", "Rent received, expenses and net income per property for the year"),
    PAYMENTS("Payments register", "Every receipt issued in the year"),
    EXPENSES("Expenses register", "Every expense recorded in the year"),
}

enum class ExportFormat(val label: String, val mime: String, val extension: String) {
    PDF("PDF", "application/pdf", "pdf"),
    CSV("Excel (CSV)", "text/csv", "csv"),
}

object ReportFiles {

    private fun range(range: DateRange) = Periods.dateLabel(range.start) + " – " + Periods.dateLabel(range.end)

    fun collection(context: Context, business: PdfBusiness, report: CollectionReport, format: ExportFormat): File {
        val name = "Collection-${Periods.shortLabel(report.period)}.${format.extension}"
        if (format == ExportFormat.CSV) return Sharing.writeText(context, name, Exports.collectionCsv(report))
        return ReportPdf.write(
            context, name, business, "Monthly collection · " + Periods.label(report.period), "${report.rows.size} tenants billed",
            summary = listOf(
                "Billed" to Money.format(report.expected), "Collected" to Money.format(report.collected),
                "Pending" to Money.format(report.pending), "Collection rate" to "${report.percent}%",
            ),
            tables = listOf(
                PdfTable(
                    null,
                    listOf(PdfColumn("Property", 1.4f), PdfColumn("Unit", 0.8f), PdfColumn("Tenant", 1.6f), PdfColumn("Billed", 1f, true),
                        PdfColumn("Collected", 1f, true), PdfColumn("Pending", 1f, true), PdfColumn("Status", 0.9f, pill = true)),
                    report.rows.map { listOf(it.property, it.unit, it.tenant, Money.format(it.expected), Money.format(it.collected), Money.format(it.pending), it.status.label) },
                    totals = listOf("Total", "", "", Money.format(report.expected), Money.format(report.collected), Money.format(report.pending), ""),
                ),
            ),
        )
    }

    fun dues(context: Context, business: PdfBusiness, rows: List<DueRow>, format: ExportFormat): File {
        val name = "Dues-list.${format.extension}"
        if (format == ExportFormat.CSV) return Sharing.writeText(context, name, Exports.duesCsv(rows))
        val total = rows.sumOf { it.outstanding }
        return ReportPdf.write(
            context, name, business, "Dues list", "As on " + Periods.dateLabel(java.time.LocalDate.now()) + " · most overdue first",
            summary = listOf(
                "Tenants" to rows.size.toString(),
                "Over 30 days" to rows.count { it.daysLate > 30 }.toString(), "Moved out" to rows.count { !it.active }.toString(),
            ),
            highlight = PdfHighlight("Total outstanding", Money.format(total), com.tenura.app.domain.Words.plural(rows.size, "tenant"), good = total == 0L),
            tables = listOf(
                PdfTable(
                    null,
                    listOf(PdfColumn("Tenant", 1.6f), PdfColumn("Mobile", 1.3f), PdfColumn("Unit", 0.8f), PdfColumn("Property", 1.3f),
                        PdfColumn("Oldest due", 1f), PdfColumn("Days", 0.5f, true), PdfColumn("Outstanding", 1.1f, true)),
                    rows.map {
                        listOf(it.tenant + if (it.active) "" else " (moved out)", Phone.display(it.phone), it.unit, it.property,
                            it.oldestDue?.let { d -> Periods.dateLabel(d) } ?: "", it.daysLate.toString(), Money.format(it.outstanding))
                    },
                    totals = listOf("Total", "", "", "", "", "", Money.format(total)),
                ),
            ),
        )
    }

    fun income(context: Context, business: PdfBusiness, statement: IncomeStatement, year: FinancialYear, format: ExportFormat): File {
        val name = "Income-${year.label}.${format.extension}"
        if (format == ExportFormat.CSV) return Sharing.writeText(context, name, Exports.incomeCsv(statement))
        val hp = Reports.houseProperty(statement)
        return ReportPdf.write(
            context, name, business, "Income & expenses · " + year.label, range(statement.range),
            highlight = PdfHighlight("Net income", Money.format(statement.net), "Rent received less expenses", good = statement.net >= 0),
            summary = listOf(
                "Rent received" to Money.format(statement.totalReceived), "Expenses" to Money.format(statement.totalExpenses),
                "Net income" to Money.format(statement.net), "Deposits held" to Money.format(statement.depositsHeld),
            ),
            tables = listOf(
                PdfTable(
                    "By property",
                    listOf(PdfColumn("Property", 2f), PdfColumn("Rent received", 1f, true), PdfColumn("Expenses", 1f, true), PdfColumn("Net", 1f, true)),
                    statement.properties.map { listOf(it.name, Money.format(it.rentReceived), Money.format(it.expenses), Money.format(it.net)) },
                    totals = listOf("Total", Money.format(statement.totalReceived), Money.format(statement.totalExpenses), Money.format(statement.net)),
                ),
                PdfTable(
                    "By month",
                    listOf(PdfColumn("Month", 2f), PdfColumn("Received", 1f, true), PdfColumn("Expenses", 1f, true), PdfColumn("Net", 1f, true)),
                    statement.months.map { listOf(Periods.label(it.period), Money.format(it.received), Money.format(it.expenses), Money.format(it.net)) },
                ),
                PdfTable(
                    "Expenses by category",
                    listOf(PdfColumn("Category", 3f), PdfColumn("Amount", 1f, true)),
                    statement.byCategory.map { (k, v) -> listOf(k.label, Money.format(v)) },
                ),
                PdfTable(
                    "Income from house property (for your tax return)",
                    listOf(PdfColumn("Item", 3f), PdfColumn("Amount", 1f, true)),
                    listOf(
                        listOf("Gross rent received", Money.format(hp.grossRent)),
                        listOf("Less: property tax paid", Money.format(hp.municipalTax)),
                        listOf("Net annual value", Money.format(hp.netAnnualValue)),
                        listOf("Less: 30% standard deduction", Money.format(hp.standardDeduction)),
                        listOf("Less: home loan interest", Money.format(hp.loanInterest)),
                    ),
                    totals = listOf("Income from house property", Money.format(hp.taxable)),
                ),
            ),
            footnote = "Rent received is counted when the money came in (cash basis). Amounts recovered from deposits at move-out are " +
                "included (${Money.format(statement.adjustedFromDeposits)}); deposits still held are not income. The house-property " +
                "working is a planning aid only — please confirm with your CA before filing.",
        )
    }

    fun payments(context: Context, business: PdfBusiness, rows: List<PaymentRow>, year: FinancialYear, format: ExportFormat): File {
        val name = "Payments-${year.label}.${format.extension}"
        if (format == ExportFormat.CSV) return Sharing.writeText(context, name, Exports.paymentsCsv(rows))
        val received = rows.filter { !it.reversed }
        return ReportPdf.write(
            context, name, business, "Payments register · " + year.label, range(year.range),
            summary = listOf("Receipts" to rows.size.toString(), "Received" to Money.format(received.sumOf { it.amount }),
                "Reversed" to rows.count { it.reversed }.toString()),
            tables = listOf(
                PdfTable(
                    null,
                    listOf(PdfColumn("Date", 0.9f), PdfColumn("Receipt", 1.2f), PdfColumn("Tenant", 1.5f), PdfColumn("Unit", 0.7f),
                        PdfColumn("Mode", 1f), PdfColumn("Status", 0.8f, pill = true), PdfColumn("Amount", 1f, true)),
                    rows.map {
                        listOf(Periods.dateLabel(it.date), it.receiptNo, it.tenant, it.unit, it.mode.label,
                            if (it.reversed) "Reversed" else "Received", Money.format(it.amount))
                    },
                    totals = listOf("Total received", "", "", "", "", "", Money.format(received.sumOf { it.amount })),
                ),
            ),
        )
    }

    fun expenses(context: Context, business: PdfBusiness, rows: List<ExpenseLine>, propertyName: (Long?) -> String, year: FinancialYear, format: ExportFormat): File {
        val name = "Expenses-${year.label}.${format.extension}"
        if (format == ExportFormat.CSV) return Sharing.writeText(context, name, Exports.expensesCsv(rows, propertyName))
        val total = rows.sumOf { it.amount }
        return ReportPdf.write(
            context, name, business, "Expenses register · " + year.label, range(year.range),
            summary = listOf("Entries" to rows.size.toString(), "Total spent" to Money.format(total)),
            tables = listOf(
                PdfTable(
                    null,
                    listOf(PdfColumn("Date", 0.9f), PdfColumn("Property", 1.2f), PdfColumn("Category", 1.5f), PdfColumn("Paid to", 1.2f),
                        PdfColumn("Mode", 0.9f), PdfColumn("Amount", 1f, true)),
                    rows.sortedBy { it.date }.map {
                        listOf(Periods.dateLabel(it.date), propertyName(it.propertyId), it.category.label, it.vendor.ifBlank { it.note }, it.mode.label, Money.format(it.amount))
                    },
                    totals = listOf("Total", "", "", "", "", Money.format(total)),
                ),
            ),
        )
    }

    /**
     * The tenant's account statement: a month-by-month list of bills and payments with the running balance,
     * like a bank passbook. Oldest month first, as statements are read.
     */
    fun tenantStatement(context: Context, business: PdfBusiness, lease: LeaseView, today: java.time.LocalDate = java.time.LocalDate.now()): File {
        val entries = lease.statement()
        val months = StatementView.months(entries).reversed()
        val totals = StatementView.totals(entries)
        val l = lease.lease
        val balance = totals.balance
        return ReportPdf.write(
            context, "Statement-${lease.unit.label}-${lease.tenant.name.substringBefore(" ")}.pdf", business,
            "Account statement · " + lease.tenant.name,
            "${lease.unit.label} (${lease.unit.type.label}) · ${lease.property.name} · ${l.type.label} since ${Periods.dateLabel(l.startDate)}" +
                (l.endedOn?.let { " · moved out ${Periods.dateLabel(it)}" } ?: ""),
            summary = listOf(
                "Total billed" to Money.format(totals.billed), "Total received" to Money.format(totals.paid),
                "Each month" to (if (l.monthlyTotal > 0) Money.format(lease.currentMonthly(today)) else "—"),
                l.type.depositLabel to Money.format(l.deposit),
            ),
            highlight = when {
                balance > 0 -> PdfHighlight("Balance due", Money.format(balance), "As on " + Periods.dateLabel(today), good = false)
                balance < 0 -> PdfHighlight("Paid in advance", Money.format(-balance), "As on " + Periods.dateLabel(today))
                else -> PdfHighlight("All paid up", Money.format(0), "As on " + Periods.dateLabel(today))
            },
            kicker = "Account statement",
            tables = months.map { m ->
                val lines = (m.bills + m.payments).sortedWith(compareBy({ it.date }, { if (StatementView.isBill(it)) 0 else 1 }))
                PdfTable(
                    Periods.label(m.month) + "  ·  billed " + Money.format(m.billed) + ", received " + Money.format(m.paid),
                    listOf(PdfColumn("Date", 0.9f), PdfColumn("Details", 2.4f), PdfColumn("Billed", 1f, true), PdfColumn("Received", 1f, true), PdfColumn("Balance", 1f, true)),
                    lines.map { e ->
                        val details = listOf(e.title, e.detail, e.receiptNo).filter { it.isNotBlank() }.joinToString(" · ")
                        listOf(
                            Periods.dateLabel(e.date), details,
                            if (StatementView.isBill(e)) (if (e.kind == EntryKind.WAIVED) "Waived" else Money.format(e.amount)) else "",
                            if (!StatementView.isBill(e)) (if (e.kind == EntryKind.REVERSED_PAYMENT) "Reversed" else Money.format(-e.amount)) else "",
                            balanceLabel(e.balanceAfter),
                        )
                    },
                    totals = listOf("Closing balance", "", "", "", balanceLabel(m.closingBalance)),
                    badge = m.status.label,
                )
            },
            footnote = "Bills are added on the 1st of each month and fall due on the ${l.dueDay}${ordinalOf(l.dueDay)}. " +
                "Balance is what was owed after each line; Advance means paid ahead. Questions? Contact ${business.name}" +
                (if (business.phone.isNotBlank()) " on ${business.phone}." else "."),
        )
    }

    private fun balanceLabel(balance: Long): String = when {
        balance > 0 -> Money.format(balance)
        balance < 0 -> "Advance " + Money.format(-balance)
        else -> "Nil"
    }

    private fun ordinalOf(day: Int): String = when {
        day in 11..13 -> "th"; day % 10 == 1 -> "st"; day % 10 == 2 -> "nd"; day % 10 == 3 -> "rd"; else -> "th"
    }

    /** Deposit settlement statement handed to the tenant at move-out, with signature lines. */
    fun settlement(context: Context, data: SettlementData): File {
        val r = data.result
        val lines = buildList {
            add(listOf(data.depositLabel + " held", Money.format(r.deposit)))
            if (r.dues > 0) add(listOf("Less: unpaid rent & charges", "− " + Money.format(r.dues)))
            data.deductions.forEach { add(listOf("Less: " + it.label, "− " + Money.format(it.amount))) }
            if (r.advance > 0) add(listOf("Add: advance paid by tenant", Money.format(r.advance)))
        }
        val outcome = if (r.stillOwed > 0) {
            listOf("Still payable by tenant", Money.format(r.stillOwed))
        } else listOf("Refund to tenant", Money.format(r.refund))
        return ReportPdf.write(
            context, "Deposit-settlement-${data.unitLabel}.pdf",
            PdfBusiness(data.businessName, data.businessAddress, data.businessPhone),
            data.depositLabel + " settlement",
            "${data.tenantName} · ${data.unitLabel} (${data.unitType}) · ${data.propertyName}",
            summary = listOf(
                "Moved in" to Periods.dateLabel(data.leaseStart), "Moved out" to Periods.dateLabel(data.movedOutOn),
                data.depositLabel to Money.format(r.deposit), "Settled on" to Periods.dateLabel(data.settledOn),
            ),
            highlight = PdfHighlight(outcome[0], outcome[1], if (r.refund > 0) "Paid by ${data.refundMode.label}" else "", good = r.stillOwed == 0L),
            kicker = "Settlement statement",
            tables = listOf(
                PdfTable("Settlement", listOf(PdfColumn("Item", 3f), PdfColumn("Amount", 1f, true)), lines, totals = outcome),
            ),
            footnote = buildString {
                if (r.refund > 0) append("Refund paid by ${data.refundMode.label}" + (if (data.refundReference.isNotBlank()) " (ref ${data.refundReference})" else "") + ". ")
                if (data.note.isNotBlank()) append(data.note.trim() + " ")
                append("Settled on ${Periods.dateLabel(data.settledOn)}. Both parties agree this settles the ${data.depositLabel.lowercase()} in full.")
            },
            signatures = listOf("Tenant: ${data.tenantName}", "For ${data.businessName}"),
        )
    }
}
