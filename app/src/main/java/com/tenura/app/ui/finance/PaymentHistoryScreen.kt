package com.tenura.app.ui.finance

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.tenura.app.ui.components.rememberPressScale
import com.tenura.app.ui.components.rememberHaptics
import com.tenura.app.ui.components.SegmentedTabs
import com.tenura.app.ui.components.Chip
import com.tenura.app.domain.receivedTotal
import com.tenura.app.domain.dateRangeLabel
import com.tenura.app.domain.PaymentDatePreset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.material3.ripple
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.LinkButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentHistoryStatus
import com.tenura.app.domain.PaymentRow
import com.tenura.app.domain.Periods
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.Reports
import com.tenura.app.domain.filterPayments
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.DateField
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.ListSkeleton
import com.tenura.app.ui.components.SearchField
import com.tenura.app.ui.components.TealHeader
import com.tenura.app.ui.components.skylineStatusBar
import com.tenura.app.ui.dashboard.rememberSkylinePhase
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

class PaymentHistoryViewModel(repository: RentRepository) : ViewModel() {
    val history = repository.portfolio.map {
        Reports.payments(it).sortedWith(compareByDescending<PaymentRow> { row -> row.date }.thenByDescending { row -> row.paymentId }) to it.properties
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun PaymentHistoryScreen(
    onBack: () -> Unit,
    onOpenReceipt: (Long) -> Unit,
    viewModel: PaymentHistoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val (payments, properties) = history ?: return ListSkeleton(
        Modifier.background(Brand.Background).skylineStatusBar(rememberSkylinePhase()).statusBarsPadding(),
        rows = 5,
    )
    PaymentHistoryContent(payments, properties, onBack, onOpenReceipt)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaymentHistoryContent(
    payments: List<PaymentRow>,
    properties: List<PropertyInfo>,
    onBack: () -> Unit,
    onOpenReceipt: (Long) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var propertyId by rememberSaveable { mutableStateOf<Long?>(null) }
    var status by rememberSaveable { mutableStateOf(PaymentHistoryStatus.ALL) }
    var fromDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var throughDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val from = fromDay?.let(LocalDate::ofEpochDay)
    val through = throughDay?.let(LocalDate::ofEpochDay)
    val invalidDates = from != null && through != null && from.isAfter(through)
    val propertyName = properties.firstOrNull { it.id == propertyId }?.name ?: "All properties"
    val today = remember { LocalDate.now() }
    val filterCount = listOf(propertyId != null, status != PaymentHistoryStatus.ALL, from != null || through != null).count { it }
    val results = remember(payments, query, propertyId, status, from, through) {
        filterPayments(payments, query, propertyId, status, from, through)
    }

    Column(Modifier.fillMaxSize().background(Brand.Background).imePadding()) {
        TealHeader {
            HeroHeading {
                IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Text("Payments & receipts", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            SearchField(query, { query = it }, "Tenant, receipt, UTR or amount", testTag = "payment_history_search")
            // Count and total on the left, a roomy Filters button on the right.
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${results.size} ${if (results.size == 1) "payment" else "payments"}",
                        style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.testTag("payment_history_count"),
                    )
                    Text("${Money.format(receivedTotal(results))} received", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                FiltersButton(filterCount, { showFilters = true }, Modifier.testTag("payment_history_filters"))
            }
            // What's filtered, as chips you can tap to remove.
            AnimatedVisibility(filterCount > 0) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (propertyId != null) RemovableFilterChip(propertyName, { propertyId = null }, Modifier.testTag("filter_chip_property"))
                    if (status != PaymentHistoryStatus.ALL) RemovableFilterChip(status.label, { status = PaymentHistoryStatus.ALL }, Modifier.testTag("filter_chip_status"))
                    dateRangeLabel(from, through)?.let { label ->
                        RemovableFilterChip(label, { fromDay = null; throughDay = null }, Modifier.testTag("filter_chip_dates"))
                    }
                    LinkButton("Clear all", { propertyId = null; status = PaymentHistoryStatus.ALL; fromDay = null; throughDay = null }, tone = ButtonTone.Neutral)
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp).testTag("payment_history_results"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (results.isEmpty()) item {
                Text(
                    when {
                        invalidDates -> "The end date must be on or after the start date."
                        payments.isEmpty() -> "Recorded payments and their receipts will appear here."
                        else -> "No matching payments. Try another search or clear your filters."
                    },
                    Modifier.padding(vertical = 20.dp), color = Brand.Muted,
                )
            }
            items(results, key = { it.paymentId }) { payment ->
                AppCard(
                    Modifier.fillMaxWidth().testTag("history_payment_${payment.paymentId}"),
                    onClick = { onOpenReceipt(payment.paymentId) },
                ) {
                    Text(payment.tenant, style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                    Text("${payment.property} · ${payment.unit}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    Text(payment.receiptNo, style = MaterialTheme.typography.labelLarge, color = Brand.TealLink)
                    Text("${Periods.dateLabel(payment.date)} · ${payment.mode.label}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    if (payment.reference.isNotBlank()) {
                        Text("Reference ${payment.reference}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    Text(
                        Money.format(payment.amount) + if (payment.reversed) " · Reversed" else " · Recorded",
                        style = MaterialTheme.typography.titleSmall, color = if (payment.reversed) Brand.DangerText else Brand.Ink,
                    )
                }
            }
        }
    }
    if (showFilters) {
        val preset = PaymentDatePreset.matching(from, through, today)
        val showing = results.size
        AppSheet(
            onDismiss = { showFilters = false }, title = "Filter payments",
            subtitle = "Narrow the list by property, status and date.",
            primaryLabel = if (showing == 1) "Show 1 payment" else "Show $showing payments",
            onPrimary = { showFilters = false }, secondaryLabel = null, testTag = "payment_filter_sheet",
        ) {
            FilterSection("Property") {
                FlowRow(
                    Modifier.fillMaxWidth().testTag("filter_property"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Chip("All properties", propertyId == null, { propertyId = null }, Modifier.testTag("filter_property_all"))
                    properties.forEach { p -> Chip(p.name, propertyId == p.id, { propertyId = p.id }, Modifier.testTag("filter_property_${p.id}")) }
                }
            }
            FilterSection("Status") {
                SegmentedTabs(
                    PaymentHistoryStatus.entries.map { it.label }, status.ordinal, { status = PaymentHistoryStatus.entries[it] },
                    Modifier.fillMaxWidth().testTag("filter_status"),
                    tags = PaymentHistoryStatus.entries.map { "filter_status_${it.name.lowercase()}" },
                )
            }
            FilterSection("Date") {
                FlowRow(
                    Modifier.fillMaxWidth().testTag("filter_dates"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Chip("Any time", from == null && through == null, { fromDay = null; throughDay = null }, Modifier.testTag("filter_date_any"))
                    PaymentDatePreset.entries.forEach { p ->
                        Chip(p.label, preset == p, {
                            val (start, end) = p.range(today)
                            fromDay = start.toEpochDay(); throughDay = end.toEpochDay()
                        }, Modifier.testTag("filter_date_${p.name.lowercase()}"))
                    }
                }
                Spacer(Modifier.height(4.dp))
                DateField("From", from, { fromDay = it.toEpochDay() }, allowClear = true, onClear = { fromDay = null })
                DateField(
                    "Through", through, { throughDay = it.toEpochDay() },
                    error = if (invalidDates) "Choose a date on or after the start date" else null,
                    allowClear = true, onClear = { throughDay = null },
                )
            }
            if (filterCount > 0) {
                LinkButton(
                    "Reset all filters", { propertyId = null; status = PaymentHistoryStatus.ALL; fromDay = null; throughDay = null },
                    Modifier.align(Alignment.CenterHorizontally).testTag("filter_reset"), tone = ButtonTone.Neutral,
                )
            }
        }
    }
}

/** A labelled group in the filter sheet: small caps heading, then its controls. */
@Composable
private fun FilterSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold),
            color = Brand.Muted,
        )
        content()
    }
}

/** "Filters" with a tuning icon, and a brass count badge when any filter is on. 44 dp tall, easy to hit. */
@Composable
private fun FiltersButton(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val active = count > 0
    val source = remember { MutableInteractionSource() }
    val scale = rememberPressScale(source, 0.96f)
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(22.dp)
    val bg by animateColorAsState(if (active) Brand.TealTint else Brand.Card, tween(180), label = "filters-bg")
    val tint = if (active) Brand.TealLink else Brand.Ink
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (active) Brand.TealLink.copy(alpha = 0.5f) else Brand.Outline, shape)
            .clickable(interactionSource = source, indication = ripple(), onClickLabel = "Change filters") { haptics.tap(); onClick() }
            .semantics { contentDescription = if (active) "Filters, $count on" else "Filters" }
            .padding(start = 14.dp, end = if (active) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A light tuning mark: two slim sliders, smaller than the label so it reads as a hint, not a heavy icon.
        val iconTint = if (active) Brand.TealLink else Brand.Muted
        Canvas(Modifier.size(14.dp)) {
            val w = size.width; val stroke = 1.3.dp.toPx(); val knob = 2.4.dp.toPx()
            listOf(0.3f to 0.68f, 0.72f to 0.32f).forEach { (y, at) ->
                val cy = size.height * y
                drawLine(iconTint.copy(alpha = 0.85f), Offset(0f, cy), Offset(w, cy), stroke, cap = StrokeCap.Round)
                drawCircle(bg, knob + stroke, Offset(w * at, cy))
                drawCircle(iconTint, knob, Offset(w * at, cy), style = Stroke(stroke))
            }
        }
        Spacer(Modifier.width(7.dp))
        Text("Filters", style = MaterialTheme.typography.labelLarge, color = tint)
        if (active) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(22.dp).clip(CircleShape).background(Brand.Brass), contentAlignment = Alignment.Center) {
                Text("$count", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF16262B))
            }
        }
    }
}

/** An active filter as a chip with ×; tapping it removes that filter. */
@Composable
private fun RemovableFilterChip(label: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.heightIn(min = 36.dp).clip(shape).background(Brand.TealTint)
            .border(1.dp, Brand.TealLink.copy(alpha = 0.35f), shape)
            .clickable(onClickLabel = "Remove filter $label") { haptics.tap(); onRemove() }
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Brand.TealLink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 200.dp))
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Filled.Close, contentDescription = null, tint = Brand.TealLink, modifier = Modifier.size(16.dp))
    }
}
