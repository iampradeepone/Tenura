package com.tenura.app.ui.units

import com.tenura.app.ui.components.yieldsStatusInsetToStickyBar
import com.tenura.app.ui.components.StickyBarInset
import com.tenura.app.ui.components.LinkButton
import androidx.compose.foundation.shape.CircleShape
import com.tenura.app.ui.components.UnitsStreetScene
import com.tenura.app.ui.components.StreetHero
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import com.tenura.app.ui.components.isLargeText
import com.tenura.app.ui.components.AnimatedMoney
import com.tenura.app.ui.components.UnitsSkeleton
import com.tenura.app.ui.components.EmptyArt
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import com.tenura.app.domain.Words
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ripple
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import com.tenura.app.ui.components.premiumShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.Money
import com.tenura.app.domain.RentStatus
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.components.StatusDot
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.theme.statusColors
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.skylineStatusBar
import com.tenura.app.ui.dashboard.rememberSkylinePhase
import androidx.compose.foundation.layout.width

@Composable
fun UnitsScreen(
    onOpenLease: (Long) -> Unit,
    onAddTenantToUnit: (Long) -> Unit,
    onManageProperties: () -> Unit,
    viewModel: UnitsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    UnitsContent(state, viewModel::selectProperty, viewModel::setFilter, onOpenLease, onAddTenantToUnit, onManageProperties)
}

@Composable
fun UnitsContent(
    state: UnitsUiState,
    onSelectProperty: (Long?) -> Unit,
    onFilter: (RentStatus?) -> Unit,
    onOpenLease: (Long) -> Unit,
    onAddTenantToUnit: (Long) -> Unit,
    onManageProperties: () -> Unit,
) {
    val clockPhase = rememberSkylinePhase()
    Column(Modifier.fillMaxSize().background(Brand.Background).skylineStatusBar(clockPhase)) {
        when {
            state.loading -> {
                UnitsHero(state, clockPhase, onManageProperties)
                UnitsSkeleton()
            }
            state.properties.isEmpty() -> {
                UnitsHero(state, clockPhase, onManageProperties)
                EmptyState("No units yet", "Add your buildings and houses, then the units inside them.", "Add property & units", onManageProperties, art = EmptyArt.UNITS)
            }
            else -> UnitsBody(state, clockPhase, onSelectProperty, onFilter, onOpenLease, onAddTenantToUnit, onManageProperties)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnitsBody(
    state: UnitsUiState,
    clockPhase: Float,
    onSelectProperty: (Long?) -> Unit,
    onFilter: (RentStatus?) -> Unit,
    onOpenLease: (Long) -> Unit,
    onAddTenantToUnit: (Long) -> Unit,
    onManageProperties: () -> Unit = {},
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("units_grid"),
    ) {
        // The property chips stick under the status bar; below the hero they overlap its clear inset.
        item { Box(Modifier.yieldsStatusInsetToStickyBar()) { UnitsHero(state, clockPhase, onManageProperties) } }
        stickyHeader {
            Column(Modifier.fillMaxWidth()) {
                StickyBarInset()
                Row(
                    Modifier.fillMaxWidth().background(Brand.Background).horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Chip("All", state.selectedPropertyId == null, { onSelectProperty(null) })
                    state.properties.forEach { p -> Chip(p.name, state.selectedPropertyId == p.id, { onSelectProperty(p.id) }) }
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("All ${state.counts.total}", state.filter == null, { onFilter(null) })
                listOf(
                    RentStatus.PAID to state.counts.paid,
                    RentStatus.DUE_SOON to state.counts.dueSoon,
                    RentStatus.PART_PAID to state.counts.partPaid,
                    RentStatus.OVERDUE to state.counts.overdue,
                    RentStatus.VACANT to state.counts.vacant,
                ).forEach { (status, count) ->
                    Chip("${status.label} $count", state.filter == status, { onFilter(status) }, dotStatus = status)
                }
            }
        }
        items(state.sections, key = { "p_" + it.propertyId }) { section ->
            BuildingCard(
                section, showName = state.sections.size > 1 || state.selectedPropertyId == null,
                onTile = { tile -> if (tile.leaseId != null) onOpenLease(tile.leaseId) else onAddTenantToUnit(tile.unitId) },
                modifier = Modifier.animateItem().padding(horizontal = 16.dp),
            )
        }
        if (state.tiles.isEmpty()) {
            item {
                if (state.counts.total == 0) {
                    // A property with no units yet: say so, and offer the way forward.
                    Column(Modifier.fillMaxWidth().padding(24.dp).testTag("units_none"), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No units in ${state.selectedName} yet", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                        Text("Add the flats, floors or portions you let out.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        LinkButton("Add units", onManageProperties)
                    }
                } else {
                    Text("No units with this status here.", color = Brand.Muted, modifier = Modifier.padding(24.dp))
                }
            }
        }
    }
}

/**
 * One building drawn like the real thing: a brass roof line, then floors from the top down, each with its number
 * on the left and its units side by side. Tiles show the unit, who lives there and how the rent stands.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildingCard(section: PlanSection, showName: Boolean, onTile: (UnitTile) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().premiumShadow(shape, 6.dp).clip(shape).background(Brand.Card).testTag("building_${section.propertyId}")) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(Brand.Brass))
        if (showName) {
            Text(
                section.propertyName, style = MaterialTheme.typography.titleSmall, color = Brand.Ink,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        section.floors.forEachIndexed { i, floor ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(Brand.Line))
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp).testTag("floor_${floor.short}"), verticalAlignment = Alignment.Top) {
                if (section.hasFloors) {
                    Column(
                        Modifier.width(40.dp).padding(top = 6.dp).semantics(mergeDescendants = true) { contentDescription = floor.label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(floor.short, style = MaterialTheme.typography.titleLarge, color = Brand.TealLink)
                        com.tenura.app.ui.components.CapFontScale(1.3f) { Text(if (floor.floor == null) "other" else "floor", style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1, softWrap = false) }
                    }
                    Spacer(Modifier.width(6.dp))
                }
                BoxWithConstraints(Modifier.weight(1f)) {
                    // Two units side by side on a phone; three where there's room (tablets, landscape).
                    // Large text keeps two unless the space is really narrow.
                    val columns = UnitsGrid.columns(maxWidth.value, isLargeText())
                    val gap = 8.dp
                    // Rows of equal-weight cells: always exactly [columns] per row, no rounding spill-over.
                    // (Fixed widths that add up to the full width could round 1 px over and drop each tile to its
                    // own line, which made the floor look like a single column.)
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        floor.tiles.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { tile ->
                                    UnitTileCard(tile, onClick = { onTile(tile) }, modifier = Modifier.weight(1f).fillMaxHeight())
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitsHero(state: UnitsUiState, clockPhase: Float, onManageProperties: () -> Unit) {
    val showSummary = !state.loading && state.properties.isNotEmpty()
    val narrow = if (isLargeText()) 1f else 0.58f
    StreetHero(
        clockPhase, Modifier.testTag("units_hero"),
        scene = { UnitsStreetScene(clockPhase, state.occupied, state.totalUnits) },
        top = {
            HeroHeading {
                Text("Units", color = Color.White, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onManageProperties, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
                    Icon(Icons.Filled.Edit, contentDescription = "Manage properties and units", tint = Color.White)
                }
            }
            if (!state.loading) {
                Text(
                    "${Words.plural(state.totalUnits, "unit")} · ${state.occupied} let",
                    color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        bottom = {
            if (!showSummary) return@StreetHero
            // Left side only, wrapping if needed: the building on the right must stay clear.
            Column(Modifier.fillMaxWidth(narrow)) {
                Text(state.selectedName + " · this month", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                AnimatedMoney(state.summary.collected, MaterialTheme.typography.headlineMedium, Color.White, countFromZero = false)
                Text("of ${Money.format(state.summary.expected)} expected", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${state.summary.percent}%", color = Brand.Brass, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(6.dp))
                    Text("collected", color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 3.dp))
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.18f))
                        .semantics { contentDescription = "${state.summary.percent} percent of this month's rent collected" },
                ) {
                    val fraction by animateFloatAsState(state.summary.percent / 100f, tween(700, easing = FastOutSlowInEasing), label = "progress")
                    Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Brass))
                }
            }
        },
    )
}

@Composable
private fun UnitTileCard(tile: UnitTile, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val vacant = tile.status.status == RentStatus.VACANT
    val colors = statusColors(tile.status.status)
    val shape = RoundedCornerShape(14.dp)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(140), label = "tile")
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 92.dp)
            .clip(shape)
            .background(if (vacant) Color.Transparent else colors.tint)
            .border(if (vacant) 1.5.dp else 0.dp, if (vacant) Brand.Outline else Color.Transparent, shape)
            .clickable(interactionSource = source, indication = ripple(color = Brand.TealLink), onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Unit ${tile.label}, ${tile.tenantName ?: "vacant"}, ${tile.status.status.label}, ${tile.amountText}"
            }
            .padding(10.dp)
            .testTag("unit_${tile.label}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tile.label, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            StatusDot(tile.status.status)
        }
        Text(
            tile.occupant, style = MaterialTheme.typography.labelLarge,
            color = if (vacant) Brand.Muted else Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(tile.amountText, style = MaterialTheme.typography.labelSmall, color = if (tile.status.outstanding > 0) colors.text else Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(tile.type, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** How many unit tiles sit side by side on one floor. */
object UnitsGrid {
    /** [widthDp]: the space next to the floor number. */
    fun columns(widthDp: Float, largeText: Boolean): Int = when {
        largeText -> if (widthDp < 220f) 1 else 2
        widthDp >= 420f -> 3
        widthDp < 180f -> 1
        else -> 2
    }
}

