package com.tenura.app.ui.finance

import com.tenura.app.ui.components.TextWithTotalsInfo
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.tenura.app.ui.components.FieldError
import androidx.compose.material.icons.filled.Delete
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.ui.components.AppSnackbarHost
import com.tenura.app.ui.components.StreetHeroHeight
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.MoneyStreetScene
import com.tenura.app.ui.components.StreetHero
import com.tenura.app.ui.components.rememberHaptics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.tenura.app.domain.MoneyCompact
import com.tenura.app.domain.YearComparison
import com.tenura.app.domain.MonthDetail
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.lazy.LazyColumn
import com.tenura.app.ui.components.ListSkeleton
import com.tenura.app.ui.components.EmptyArt
import com.tenura.app.receipt.PdfPreview
import com.tenura.app.receipt.LocalPdfPreview
import com.tenura.app.ui.components.SuggestChip
import com.tenura.app.ui.components.SuggestionRow
import com.tenura.app.domain.SmartSuggest
import androidx.compose.ui.unit.sp
import com.tenura.app.domain.Words
import com.tenura.app.ui.components.FitText
import com.tenura.app.ui.components.SegmentedTabs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.ExpenseField
import com.tenura.app.domain.ExpenseForm
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Periods
import com.tenura.app.domain.RentStatus
import com.tenura.app.receipt.ExportFormat
import com.tenura.app.receipt.ReportFiles
import com.tenura.app.receipt.ReportKind
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AnimatedMoney
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.DateField
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.components.InfoRow
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.SectionTitle
import com.tenura.app.ui.components.isLargeText
import com.tenura.app.ui.components.skylineStatusBar
import com.tenura.app.ui.dashboard.rememberSkylinePhase
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.theme.statusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.format.TextStyle
import java.util.Locale

/** Callbacks of the Money tab, so the content can be tested without a view model. */
data class FinanceActions(
    val onPreviousYear: () -> Unit = {},
    val onNextYear: () -> Unit = {},
    val onPreviousMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
    val onAddExpense: () -> Unit = {},
    val onEditExpense: (ExpenseLine) -> Unit = {},
    val onExport: (ReportKind, ExportFormat) -> Unit = { _, _ -> },
    val onOpenLease: (Long) -> Unit = {},
    val onOpenHistory: () -> Unit = {},
)

@Composable
fun FinanceScreen(
    onOpenLease: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: FinanceViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(FinanceTab.OVERVIEW) }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() } }

    val preview = LocalPdfPreview.current
    fun export(kind: ReportKind, format: ExportFormat) {
        val s = state
        scope.launch {
            try {
                val file: File = withContext(Dispatchers.IO) {
                    when (kind) {
                        ReportKind.COLLECTION -> ReportFiles.collection(context, s.business, s.collection!!, format)
                        ReportKind.DUES -> ReportFiles.dues(context, s.business, s.dues, format)
                        ReportKind.INCOME -> ReportFiles.income(context, s.business, s.statement!!, s.year, format)
                        ReportKind.PAYMENTS -> ReportFiles.payments(context, s.business, s.payments, s.year, format)
                        ReportKind.EXPENSES -> ReportFiles.expenses(context, s.business, s.expenses, s::propertyName, s.year, format)
                    }
                }
                if (format == ExportFormat.PDF) preview(context, PdfPreview(file, kind.title, "${kind.title} · ${s.business.name}"))
                else Sharing.shareFile(context, file, format.mime, "${kind.title} · ${s.business.name}", "Share ${kind.title.lowercase()}")
            } catch (e: Exception) {
                UndoCenter.say("Couldn't create the report")
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Brand.Background)) {
        if (state.loading) {
            ListSkeleton(Modifier.skylineStatusBar(rememberSkylinePhase()).statusBarsPadding(), rows = 4, heroHeight = StreetHeroHeight)
        } else FinanceContent(
            state = state, tab = tab, onTab = { tab = it },
            actions = FinanceActions(
                onPreviousYear = viewModel::previousYear, onNextYear = viewModel::nextYear,
                onPreviousMonth = viewModel::previousMonth, onNextMonth = viewModel::nextMonth,
                onAddExpense = { viewModel.startExpense() }, onEditExpense = viewModel::editExpense,
                onExport = ::export, onOpenLease = onOpenLease, onOpenHistory = onOpenHistory,
            ),
        )
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    editor?.let { e ->
        ExpenseSheet(
            editor = e, properties = state.properties.map { it.id to it.name }, history = state.allExpenses,
            onChange = viewModel::updateExpense, onSave = viewModel::saveExpense,
            onDelete = { viewModel.deleteExpense(e.form.id) }, onDismiss = viewModel::closeEditor,
        )
    }
}

@Composable
fun FinanceContent(state: FinanceUiState, tab: FinanceTab, onTab: (FinanceTab) -> Unit, actions: FinanceActions) {
    val statement = state.statement
    val phase = rememberSkylinePhase()
    LazyColumn(Modifier.fillMaxSize().background(Brand.Background).skylineStatusBar(phase).testTag("finance_list")) {
        item {
            val largeText = isLargeText()
            StreetHero(
                phase,
                Modifier.testTag("money_hero"),
                // The street stands on the tiles at the bottom of the hero.
                scene = { MoneyStreetScene(phase, statement?.months?.map { it.received } ?: emptyList(), groundInset = if (largeText) 120.dp else 64.dp) },
                top = {
                    HeroHeading {
                        Text("Money", color = Color.White, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        if (!largeText) YearSwitcher(state.year.label, actions.onPreviousYear, actions.onNextYear)
                    }
                    if (largeText) {
                        Spacer(Modifier.height(8.dp))
                        Row { YearSwitcher(state.year.label, actions.onPreviousYear, actions.onNextYear) }
                    }
                },
                bottom = {
                    TextWithTotalsInfo("Net income", Color.White.copy(alpha = 0.88f), MaterialTheme.typography.labelLarge)
                    AnimatedMoney(statement?.net ?: 0, MaterialTheme.typography.headlineLarge, Color.White,
                        Modifier.fillMaxWidth(if (largeText) 1f else 0.64f).testTag("net_income"))
                    Spacer(Modifier.height(10.dp))
                    val received = Money.format(statement?.totalReceived ?: 0)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (largeText) {
                            HeaderTile("Received by date", received, Modifier.fillMaxWidth().testTag("received_total"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!largeText) {
                                HeaderTile("Received by date", received, Modifier.weight(1f).testTag("received_total"))
                            }
                            HeaderTile("Expenses", Money.format(statement?.totalExpenses ?: 0), Modifier.weight(1f))
                            HeaderTile("Kept", "${statement?.marginPercent ?: 0}%", Modifier.weight(if (largeText) 1f else 0.7f), Color(0xFF31574A).copy(alpha = 0.94f))
                        }
                    }
                },
            )
        }
        item {
            AppCard(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp).testTag("open_payment_history"),
                onClick = actions.onOpenHistory,
            ) {
                Text("Payments & receipts", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text("Find a payment or open its receipt", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        item {
            SegmentedTabs(
                FinanceTab.entries.map { it.label }, FinanceTab.entries.indexOf(tab), { onTab(FinanceTab.entries[it]) },
                Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
                tags = FinanceTab.entries.map { "finance_tab_${it.name}" },
            )
        }
        when (tab) {
            FinanceTab.OVERVIEW -> overviewSection(state, actions)
            FinanceTab.EXPENSES -> expensesSection(state, actions)
            FinanceTab.REPORTS -> reportsSection(state, actions)
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun YearSwitcher(label: String, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp).testTag("year_prev")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year", tint = Color.White)
        }
        Text(label, color = Brand.Brass, style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("year_label"))
        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year", tint = Color.White)
        }
    }
}

@Composable
private fun HeaderTile(label: String, value: String, modifier: Modifier, background: Color = Color(0xFF123F49).copy(alpha = 0.9f)) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(background).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        // Amounts shrink to fit rather than being cut off ("₹12,45,0…" would be wrong).
        FitText(value, MaterialTheme.typography.titleSmall, Color.White, minFontSize = 10.sp)
    }
}

// ================================================================== overview

private fun androidx.compose.foundation.lazy.LazyListScope.overviewSection(state: FinanceUiState, actions: FinanceActions) {
    val s = state.statement ?: return
    if (state.comparison.isNotEmpty()) {
        item { YearComparisonCard(state.comparison, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
    }
    item {
        // Which month's bar is open (by index into the year); kept across rotation.
        var picked by rememberSaveable(state.year.startYear) { mutableStateOf<Int?>(null) }
        AppCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Month by month", style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.weight(1f))
                LegendDot(Brand.Control, "Received")
                Spacer(Modifier.width(10.dp))
                LegendDot(Brand.Brass, "Expenses")
            }
            Spacer(Modifier.height(14.dp))
            if (s.months.all { it.received == 0L && it.expenses == 0L }) {
                // A flat empty chart reads as broken; say what will fill it instead.
                Text(
                    "Nothing yet for ${state.year.label}. Rent you record and expenses you add will show up here month by month.",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    modifier = Modifier.padding(vertical = 18.dp).testTag("overview_empty"),
                )
            } else {
                MonthBars(
                    s.months.map { Triple(it.period.month.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), it.received, it.expenses) },
                    spokenNames = s.months.map { it.period.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) },
                    selected = picked,
                    onSelect = { i -> picked = if (picked == i) null else i },
                )
                val month = picked?.let { s.months.getOrNull(it) }
                androidx.compose.animation.AnimatedContent(month, label = "month-detail") { m ->
                    if (m == null) {
                        Text("Tap a month to see its payments and expenses", style = MaterialTheme.typography.labelSmall, color = Brand.Muted,
                            modifier = Modifier.padding(top = 10.dp).testTag("month_hint"))
                    } else {
                        MonthDetailView(MonthDetail.of(m, state.payments, state.expenses), onEditExpense = actions.onEditExpense, onClose = { picked = null })
                    }
                }
            }
        }
    }
    item { SectionTitle("By property", Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) }
    if (s.properties.isEmpty()) {
        item { Text("Add a property to see income here.", color = Brand.Muted, modifier = Modifier.padding(horizontal = 20.dp)) }
    }
    items(s.properties, key = { "p_${it.propertyId}" }) { p ->
        AppCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Received ${Money.format(p.rentReceived)} · Spent ${Money.format(p.expenses)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Text(Money.format(p.net), style = MaterialTheme.typography.titleMedium, color = if (p.net < 0) Brand.DangerText else Brand.SuccessText)
            }
        }
    }
    if (s.byCategory.isNotEmpty()) {
        item { SectionTitle("Where the money went", Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) }
        item {
            AppCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(), padding = 14.dp) {
                val max = s.byCategory.values.maxOrNull() ?: 1L
                s.byCategory.forEach { (category, amount) ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row {
                            Text(category.label, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.weight(1f))
                            Text(Money.format(amount), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Segment)) {
                            Box(Modifier.fillMaxWidth(amount.toFloat() / max).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Brand.Brass))
                        }
                    }
                }
            }
        }
    }
    state.houseProperty?.let { hp ->
        item { SectionTitle("For your tax return", Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) }
        item {
            AppCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().testTag("tax_card"), padding = 14.dp) {
                Text("Income from house property · ${state.year.label}", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
                Spacer(Modifier.height(4.dp))
                InfoRow("Gross rent received", Money.format(hp.grossRent))
                InfoRow("Less property tax paid", "− " + Money.format(hp.municipalTax))
                InfoRow("Less 30% standard deduction", "− " + Money.format(hp.standardDeduction))
                InfoRow("Less home loan interest", "− " + Money.format(hp.loanInterest))
                HorizontalDivider(color = Brand.Line, modifier = Modifier.padding(vertical = 4.dp))
                InfoRow("Income from house property", Money.format(hp.taxable), valueColor = Brand.TealLink)
                Text(
                    "A planning aid only — confirm with your CA before filing. Record property tax and loan interest as expenses to include them.",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
    if (s.depositsHeld > 0) {
        item {
            Text(
                "Deposits and lease amounts held: ${Money.format(s.depositsHeld)} (not income — returned at move-out).",
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
    }
}

/** Paired bars per month: received (teal) and expenses (brass). */
/**
 * Received (teal) and spent (brass) per month. Each month is a button: tap it to open that month's payments and
 * expenses underneath; the chosen month gets a soft band behind its bars.
 */
@Composable
private fun MonthBars(
    months: List<Triple<String, Long, Long>>,
    spokenNames: List<String> = months.map { it.first },
    selected: Int? = null,
    onSelect: (Int) -> Unit = {},
) {
    val max = months.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
    val teal = Brand.Control
    val brass = Brand.Brass
    val line = Brand.Line
    val band = Brand.TealTint
    val haptics = rememberHaptics()
    Column {
        Box(Modifier.fillMaxWidth().height(120.dp)) {
            Canvas(Modifier.matchParentSize().testTag("month_bars")) {
                val slot = size.width / months.size.coerceAtLeast(1)
                val bar = (slot * 0.28f).coerceAtMost(12.dp.toPx())
                if (selected != null) drawRoundRect(band, Offset(slot * selected + 2.dp.toPx(), 0f), Size(slot - 4.dp.toPx(), size.height), CornerRadius(8.dp.toPx()))
                drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                months.forEachIndexed { i, (_, received, spent) ->
                    val cx = slot * i + slot / 2
                    val rh = size.height * received / max
                    val eh = size.height * spent / max
                    val dim = selected != null && selected != i
                    if (rh > 0) drawRoundRect(teal.copy(alpha = if (dim) 0.45f else 1f), Offset(cx - bar - 1.dp.toPx(), size.height - rh), Size(bar, rh), CornerRadius(3.dp.toPx()))
                    if (eh > 0) drawRoundRect(brass.copy(alpha = if (dim) 0.45f else 1f), Offset(cx + 1.dp.toPx(), size.height - eh), Size(bar, eh), CornerRadius(3.dp.toPx()))
                }
            }
            // One invisible button per month on top of the drawing: easy to tap, and TalkBack reads each month.
            Row(Modifier.matchParentSize()) {
                months.forEachIndexed { i, (_, inn, out) ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(onClickLabel = "Show this month") { haptics.tap(); onSelect(i) }
                            .semantics {
                                contentDescription = "${spokenNames.getOrElse(i) { "" }}: ${Money.format(inn)} in, ${Money.format(out)} out"
                                this.selected = selected == i
                            }
                            .testTag("month_bar_$i"),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
            months.forEachIndexed { i, (label, _, _) ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected == i) Brand.TealLink else Brand.Muted,
                    fontWeight = if (selected == i) FontWeight.Bold else null, modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** The month under a tapped bar: in, out and net, then each payment and expense (expenses open for editing). */
@Composable
private fun MonthDetailView(d: MonthDetail, onEditExpense: (ExpenseLine) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).testTag("month_detail"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Periods.label(d.month), style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.weight(1f).testTag("month_detail_title"))
            LinkButton("Close", onClose)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat("Received", Money.format(d.received), Brand.SuccessText, Modifier.weight(1f))
            MiniStat("Expenses", Money.format(d.spent), Brand.BrassText, Modifier.weight(1f))
            MiniStat("Net", Money.format(d.net), if (d.net < 0) Brand.DangerText else Brand.Ink, Modifier.weight(1f))
        }
        if (d.isEmpty) {
            Text("Nothing received or spent this month.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        d.payments.forEach { p ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.tenant + " · " + p.unit, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${Periods.dateLabel(p.date)} · ${p.mode.label}" + if (p.reversed) " · reversed" else "", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                }
                Text(
                    "+" + Money.format(p.amount), style = MaterialTheme.typography.titleSmall,
                    color = if (p.reversed) Brand.Muted else Brand.SuccessText,
                    textDecoration = if (p.reversed) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                )
            }
        }
        if (d.advanceReturned > 0L) {
            Text("Advance returned · −${Money.format(d.advanceReturned)}", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        }
        d.expenses.forEach { e ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Edit expense") { onEditExpense(e) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(e.category.label, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Periods.dateLabel(e.date) + if (e.vendor.isNotBlank()) " · ${e.vendor}" else "", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                }
                Text("−" + Money.format(e.amount), style = MaterialTheme.typography.titleSmall, color = Brand.BrassText)
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Brand.Background).semantics(mergeDescendants = true) {}.padding(10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
        FitText(value, MaterialTheme.typography.titleSmall, color, minFontSize = 10.sp)
    }
}

/**
 * "Collected ₹4.2L this year, ₹38k more than this time last year", then the same for each property with an
 * up / down arrow (shape and words, not just colour).
 */
@Composable
private fun YearComparisonCard(rows: List<Pair<Long?, YearComparison>>, modifier: Modifier = Modifier) {
    val total = rows.first().second
    AppCard(modifier.fillMaxWidth().testTag("year_comparison")) {
        Text(if (total.toDate) "This year so far vs last year" else "This year vs last year", style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
        Spacer(Modifier.height(4.dp))
        Text(total.sentence, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.testTag("yoy_sentence"))
        val perProperty = rows.drop(1)
        if (perProperty.size > 1) {
            Spacer(Modifier.height(10.dp))
            perProperty.forEach { (id, c) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).semantics(mergeDescendants = true) { contentDescription = c.label + ". " + c.sentence }
                        .testTag("yoy_$id"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(c.label, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(MoneyCompact.format(c.thisYear), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                    Spacer(Modifier.width(8.dp))
                    DeltaChip(c)
                }
            }
        }
    }
}

@Composable
private fun DeltaChip(c: YearComparison) {
    val (text, fg, bg) = when {
        c.lastYear <= 0 -> Triple("new", Brand.Muted, Brand.Segment)
        c.difference > 0 -> Triple("▲ " + MoneyCompact.format(c.difference), Brand.SuccessText, Brand.SuccessTint)
        c.difference < 0 -> Triple("▼ " + MoneyCompact.format(-c.difference), Brand.DangerText, Brand.DangerTint)
        else -> Triple("= same", Brand.Muted, Brand.Segment)
    }
    Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp))
}

// ================================================================== expenses

private fun androidx.compose.foundation.lazy.LazyListScope.expensesSection(state: FinanceUiState, actions: FinanceActions) {
    item {
        PrimaryButton("Add expense", actions.onAddExpense, Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().testTag("add_expense"))
    }
    if (state.expenses.isEmpty()) {
        item {
            EmptyState(
                "No expenses in ${state.year.label}",
                "Record repairs, property tax, society charges and salaries to see your real profit.",
                actionLabel = null, onAction = {}, art = EmptyArt.MONEY,
            )
        }
        return
    }
    state.expenses.groupBy { java.time.YearMonth.from(it.date) }.forEach { (month, list) ->
        item(key = "m_$month") {
            SectionTitle(Periods.label(month), Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                Text(Money.format(list.sumOf { it.amount }), style = MaterialTheme.typography.titleSmall, color = Brand.Muted)
            }
        }
        items(list, key = { "e_${it.id}" }) { e ->
            AppCard(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().testTag("expense_${e.id}"),
                padding = 14.dp, onClick = { actions.onEditExpense(e) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Brand.BrassTint), contentAlignment = Alignment.Center) {
                        Text(e.category.label.take(1), style = MaterialTheme.typography.titleSmall, color = Brand.BrassText)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.category.label, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(state.propertyName(e.propertyId), e.vendor, Periods.dateLabel(e.date)).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(Money.format(e.amount), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseSheet(
    editor: ExpenseEditor,
    properties: List<Pair<Long, String>>,
    onChange: ((ExpenseForm) -> ExpenseForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    /** Past expenses, for vendor suggestions and monthly bills that are due again. */
    history: List<ExpenseLine> = emptyList(),
) {
    val f = editor.form
    val e = editor.errors
    // Picking a known vendor fills in what was used last time; the owner only checks the amount.
    fun fill(v: SmartSuggest.VendorFill, amountToo: Boolean) = onChange {
        it.copy(
            vendor = v.vendor, category = v.category, mode = v.mode, propertyId = v.propertyId,
            amount = if (amountToo || it.amount.isBlank()) Money.toInputText(v.amount) else it.amount,
        )
    }
    val dueAgain = remember(history) { if (editor.isNew) SmartSuggest.dueAgain(history) else emptyList() }
    val vendorHints = remember(history, f.vendor) { SmartSuggest.vendors(history, f.vendor) }
    val categories = remember(history) { SmartSuggest.categoriesByUse(history) }
    AppSheet(
        onDismiss = onDismiss, title = if (editor.isNew) "Add expense" else "Edit expense",
        primaryLabel = if (editor.saving) "Saving…" else "Save", onPrimary = onSave, testTag = "expense_sheet",
        unsaved = editor.changed && !editor.saving,
    ) {
        if (dueAgain.isNotEmpty() && f.vendor.isBlank()) {
            SuggestionRow(Modifier.testTag("due_again"), label = "Due again") {
                dueAgain.forEach { v -> SuggestChip("${v.vendor} · ${Money.format(v.amount)}", { fill(v, amountToo = true) }) }
            }
            Spacer(Modifier.height(4.dp))
        }
        Text("For", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("General", f.propertyId == null, { onChange { it.copy(propertyId = null) } })
            properties.forEach { (id, name) -> Chip(name, f.propertyId == id, { onChange { it.copy(propertyId = id) } }) }
        }
        TextInput(f.vendor, { v -> onChange { it.copy(vendor = v) } }, "Paid to (optional)", placeholder = "Plumber, BBMP, society…",
            capitalization = KeyboardCapitalization.Words, testTag = "expense_vendor")
        if (vendorHints.isNotEmpty()) {
            SuggestionRow(Modifier.testTag("vendor_hints")) {
                vendorHints.forEach { v -> SuggestChip(v.vendor, { fill(v, amountToo = false) }) }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("Category", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c ->
                Chip(c.label, f.category == c, { onChange { it.copy(category = c) } }, modifier = Modifier.testTag("category_${c.name}"))
            }
        }
        e[ExpenseField.CATEGORY]?.let { FieldError(it) }
        MoneyField(f.amount, { v -> onChange { it.copy(amount = v) } }, "Amount", error = e[ExpenseField.AMOUNT], testTag = "expense_amount")
        DateField("Paid on", f.date, { d -> onChange { it.copy(date = d) } }, error = e[ExpenseField.DATE])
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaymentMode.selectable.forEach { m -> Chip(m.label, f.mode == m, { onChange { it.copy(mode = m) } }) }
        }
        TextInput(f.note, { v -> onChange { it.copy(note = v) } }, "Note (optional)", imeAction = ImeAction.Done)
        if (!editor.isNew) {
            LinkButton("Delete expense", onDelete, Modifier.fillMaxWidth().testTag("delete_expense"), icon = Icons.Filled.Delete, tone = ButtonTone.Danger)
        }
    }
}

// ================================================================== reports

private fun androidx.compose.foundation.lazy.LazyListScope.reportsSection(state: FinanceUiState, actions: FinanceActions) {
    val collection = state.collection
    item {
        ReportCard(ReportKind.COLLECTION, actions, headline = collection?.let { "${it.percent}% collected · ${Money.format(it.pending)} pending" }) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                IconButton(onClick = actions.onPreviousMonth, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = Brand.TealLink)
                }
                Text(Periods.label(state.collectionMonth), style = MaterialTheme.typography.titleSmall, color = Brand.Ink,
                    modifier = Modifier.weight(1f).testTag("collection_month"), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = actions.onNextMonth, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = Brand.TealLink)
                }
            }
            var expanded by rememberSaveable { mutableStateOf(false) }
            if (collection != null && collection.rows.isNotEmpty()) {
                LinkButton(if (expanded) "Hide tenants" else "Show ${collection.rows.size} tenants", { expanded = !expanded },
                    icon = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown)
                AnimatedVisibility(expanded) {
                    Column {
                        collection.rows.forEach { r ->
                            Row(
                                Modifier.fillMaxWidth().clickable { actions.onOpenLease(r.leaseId) }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(statusColors(r.status).text))
                                Spacer(Modifier.width(8.dp))
                                Text("${r.unit} · ${r.tenant}", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.weight(1f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (r.pending > 0) Money.format(r.pending) + " due" else "Paid", style = MaterialTheme.typography.labelLarge,
                                    color = if (r.pending > 0) statusColors(RentStatus.OVERDUE).text else Brand.SuccessText)
                            }
                        }
                    }
                }
            }
        }
    }
    item {
        ReportCard(ReportKind.DUES, actions, headline = "${Words.plural(state.dues.size, "tenant")} · ${Money.format(state.dues.sumOf { it.outstanding })} outstanding") {
            state.dues.take(5).forEach { d ->
                Row(Modifier.fillMaxWidth().clickable { actions.onOpenLease(d.leaseId) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.tenant + if (d.active) "" else " (moved out)", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
                        Text("${d.unit} · ${d.dueText}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    Text(Money.format(d.outstanding), style = MaterialTheme.typography.titleSmall, color = statusColors(RentStatus.OVERDUE).text)
                }
            }
        }
    }
    item { ReportCard(ReportKind.INCOME, actions, headline = state.year.label + " · net " + Money.format(state.statement?.net ?: 0)) }
    item { ReportCard(ReportKind.PAYMENTS, actions, headline = "${Words.plural(state.payments.size, "receipt")} in ${state.year.label}") }
    item { ReportCard(ReportKind.EXPENSES, actions, headline = "${Words.plural(state.expenses.size, "expense")} in ${state.year.label}") }
    item {
        Text(
            "PDF is best for printing or sending to your CA. Excel (CSV) opens in Excel or Google Sheets for your own calculations.",
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ReportCard(kind: ReportKind, actions: FinanceActions, headline: String?, extra: (@Composable () -> Unit)? = null) {
    AppCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().testTag("report_${kind.name}"), padding = 16.dp) {
        Text(kind.title, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
        Text(kind.description, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        if (headline != null) {
            Spacer(Modifier.height(6.dp))
            Text(headline, style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
        }
        if (extra != null) {
            Spacer(Modifier.height(6.dp))
            extra()
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportFormat.entries.forEach { format ->
                SecondaryButton(format.label, { actions.onExport(kind, format) }, Modifier.weight(1f).testTag("export_${kind.name}_${format.name}"),
                    icon = Icons.Filled.Share, tone = ButtonTone.Teal, compact = true)
            }
        }
    }
}
