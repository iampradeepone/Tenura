package com.tenura.app.ui.ledger

import com.tenura.app.domain.RentStatus
import com.tenura.app.ui.components.StatusGlyph
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenura.app.domain.EntryKind
import com.tenura.app.domain.ExtraKind
import com.tenura.app.domain.LedgerEntry
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.domain.StatementView
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.AppIcons
import com.tenura.app.ui.components.FitText
import com.tenura.app.ui.theme.Brand

enum class StatementFilter(val label: String) { ALL("All"), BILLS("Bills"), PAYMENTS("Payments") }

/** Three figures for the whole tenancy: billed, paid and the balance now. */
@Composable
fun StatementSummary(totals: StatementView.Totals, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().testTag("statement_summary"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryTile("Billed", Money.format(totals.billed), Brand.Ink, Brand.Card, Modifier.weight(1f))
        SummaryTile("Paid", Money.format(totals.paid), Brand.SuccessText, Brand.Card, Modifier.weight(1f))
        val owes = totals.balance > 0
        SummaryTile(
            when { totals.balance > 0 -> "Balance due"; totals.balance < 0 -> "Advance"; else -> "Balance" },
            Money.format(kotlin.math.abs(totals.balance)),
            if (owes) Brand.DangerText else Brand.SuccessText,
            if (owes) Brand.DangerTint else Brand.SuccessTint,
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryTile(label: String, value: String, color: Color, bg: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1)
        FitText(value, MaterialTheme.typography.titleSmall, color, minFontSize = 10.sp)
    }
}

/**
 * One month of the statement: a header with what was billed and paid and how the month ended,
 * then (when expanded) the bills and the payments in two clearly labelled groups.
 */
@Composable
fun StatementMonthCard(
    month: StatementView.Month,
    expanded: Boolean,
    onToggle: () -> Unit,
    filter: StatementFilter,
    onOpenReceipt: (Long) -> Unit,
    onWaive: ((LedgerEntry) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val tag = "month_" + Periods.toInt(month.month)
    AppCard(modifier.fillMaxWidth().testTag(tag), padding = 0.dp) {
        // ---- header
        val arrow by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (expanded) "Collapse" else "Expand", onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(Periods.label(month.month), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text(
                    buildList {
                        if (month.bills.isNotEmpty()) add("Billed " + Money.format(month.billed))
                        if (month.payments.isNotEmpty()) add("Paid " + Money.format(month.paid))
                    }.joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                MonthStatusPill(month.status, Modifier.testTag("${tag}_status"))
                Spacer(Modifier.height(3.dp))
                Text(
                    when {
                        month.closingBalance > 0 -> "Due " + Money.format(month.closingBalance)
                        month.closingBalance < 0 -> "Ahead " + Money.format(-month.closingBalance)
                        else -> "All clear"
                    },
                    style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1,
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Brand.Muted, modifier = Modifier.rotate(arrow))
        }

        // ---- lines
        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                HorizontalDivider(color = Brand.Line)
                if (month.openingBalance != 0L) {
                    Text(
                        if (month.openingBalance > 0) "Brought forward · ${Money.format(month.openingBalance)} due"
                        else "Brought forward · ${Money.format(-month.openingBalance)} in advance",
                        style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.padding(top = 10.dp),
                    )
                }
                val bills = if (filter == StatementFilter.PAYMENTS) emptyList() else month.bills
                val payments = if (filter == StatementFilter.BILLS) emptyList() else month.payments
                if (bills.isNotEmpty()) {
                    GroupLabel("Billed", Brand.BrassText)
                    bills.forEach { e ->
                        val click = if (onWaive != null && e.extraId != null && e.extraKind?.waivable == true) ({ onWaive(e) }) else null
                        StatementLine(e, click)
                    }
                }
                if (payments.isNotEmpty()) {
                    GroupLabel("Received", Brand.SuccessText)
                    payments.forEach { e -> StatementLine(e, e.paymentId?.let { id -> { onOpenReceipt(id) } }) }
                }
                if (bills.isEmpty() && payments.isEmpty()) {
                    Text(
                        if (filter == StatementFilter.BILLS) "No bills this month" else "No payments this month",
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String, color: Color) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
}

@Composable
fun MonthStatusPill(status: StatementView.MonthStatus, modifier: Modifier = Modifier) {
    val (fg, bg) = when (status) {
        StatementView.MonthStatus.CLEARED -> Brand.SuccessText to Brand.SuccessTint
        StatementView.MonthStatus.ADVANCE -> Brand.TealLink to Brand.TealTint
        StatementView.MonthStatus.PART_PAID -> Brand.BrassText to Brand.BrassTint
        StatementView.MonthStatus.UNPAID -> Brand.DangerText to Brand.DangerTint
    }
    // Shape as well as colour, matching the rent status shapes.
    val glyph = when (status) {
        StatementView.MonthStatus.CLEARED, StatementView.MonthStatus.ADVANCE -> RentStatus.PAID
        StatementView.MonthStatus.PART_PAID -> RentStatus.PART_PAID
        StatementView.MonthStatus.UNPAID -> RentStatus.OVERDUE
    }
    Row(
        modifier.clip(RoundedCornerShape(9.dp)).background(bg).semantics(mergeDescendants = true) {}
            .padding(start = 5.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusGlyph(glyph, 12.dp)
        Spacer(Modifier.width(4.dp))
        Text(status.label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

/**
 * One line. Bills: brass icon, amount in ink. Payments: green tick, amount in green with "Received".
 * Waived charges and reversed payments are struck through. Payments open their receipt; waivable charges
 * offer "Waive" / "Restore".
 */
@Composable
fun StatementLine(entry: LedgerEntry, onClick: (() -> Unit)?) {
    val isBill = StatementView.isBill(entry)
    val crossed = entry.kind == EntryKind.WAIVED || entry.kind == EntryKind.REVERSED_PAYMENT
    val (icon, tint, bg) = lineIcon(entry)
    val amount = when (entry.kind) {
        EntryKind.PAYMENT -> Money.format(-entry.amount)
        EntryKind.REVERSED_PAYMENT, EntryKind.WAIVED -> ""
        else -> Money.format(entry.amount)
    }
    val subtitle = buildList {
        add(Periods.dateLabel(entry.date))
        if (entry.detail.isNotBlank()) add(entry.detail)
        if (entry.receiptNo.isNotBlank()) add(entry.receiptNo)
    }.joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = (if (isBill) "Bill: " else "Payment: ") + entry.title + ", " + Money.format(kotlin.math.abs(entry.amount))
            }
            .testTag(if (isBill) "bill_line" else "payment_line"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, color = if (crossed) Brand.Muted else Brand.Ink, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textDecoration = if (crossed) TextDecoration.LineThrough else null)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (onClick != null) {
                Text(
                    when (entry.kind) { EntryKind.PAYMENT, EntryKind.REVERSED_PAYMENT -> "View receipt"; EntryKind.WAIVED -> "Restore"; else -> "Waive" },
                    style = MaterialTheme.typography.labelSmall, color = Brand.TealLink,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            when (entry.kind) {
                EntryKind.WAIVED -> Text("Waived", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                EntryKind.REVERSED_PAYMENT -> Text("Reversed", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                else -> Text(amount, style = MaterialTheme.typography.titleSmall, color = if (isBill) Brand.Ink else Brand.SuccessText, maxLines = 1)
            }
            Text(if (isBill) "billed" else "received", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
        }
    }
}

private fun lineIcon(entry: LedgerEntry): Triple<ImageVector, Color, Color> = when (entry.kind) {
    EntryKind.PAYMENT -> Triple(Icons.Filled.Check, Brand.SuccessText, Brand.SuccessTint)
    EntryKind.REVERSED_PAYMENT, EntryKind.WAIVED -> Triple(Icons.Filled.Close, Brand.Muted, Brand.Line)
    EntryKind.OPENING -> Triple(Icons.Filled.Lock, Brand.BrassText, Brand.BrassTint)
    EntryKind.CHARGE -> Triple(Icons.Filled.Add, Brand.TealLink, Brand.TealTint)
    EntryKind.EXTRA -> Triple(
        when (entry.extraKind) { ExtraKind.ELECTRICITY, ExtraKind.WATER -> AppIcons.Meter; else -> Icons.Filled.Add },
        Brand.BrassText, Brand.BrassTint,
    )
}
