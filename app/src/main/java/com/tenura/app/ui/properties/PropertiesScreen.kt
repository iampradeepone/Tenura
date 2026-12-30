package com.tenura.app.ui.properties

import androidx.compose.ui.semantics.onLongClick
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.ui.components.rememberHaptics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.material.icons.filled.Delete
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.AppSnackbarHost
import com.tenura.app.ui.components.fontAwareHeight
import com.tenura.app.ui.components.EmptyArt
import com.tenura.app.domain.Words
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.PropertyLocation
import com.tenura.app.receipt.Sharing
import com.tenura.app.domain.UnitPlanner
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.UnitView
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.StatusDot
import com.tenura.app.ui.components.TealHeader
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand

private sealed interface Editing {
    data class PropertyEdit(val property: PropertyInfo?) : Editing
    data class UnitAdd(val group: PropertyGroup) : Editing
    data class UnitEdit(val unit: UnitView) : Editing
}

@Composable
fun PropertiesScreen(onBack: () -> Unit, viewModel: PropertiesViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Editing?>(null) }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() } }

    Box(Modifier.fillMaxSize().background(Brand.Background)) {
        Column(Modifier.fillMaxSize()) {
            TealHeader {
                HeroHeading {
                    IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Properties & units", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text("${Words.plural(state.groups.size, "property")} · ${Words.plural(state.groups.sumOf { it.units.size }, "unit")}",
                            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { editing = Editing.PropertyEdit(null) },
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(Brand.Teal).testTag("add_property"),
                    ) { Icon(Icons.Filled.Add, contentDescription = "Add property", tint = Brand.Brass) }
                }
            }
            if (!state.loading && state.groups.isEmpty()) {
                EmptyState(
                    "Add your first property",
                    "An apartment building with many flats, or a standalone house with one or more portions.",
                    "Add property", { editing = Editing.PropertyEdit(null) }, art = EmptyArt.PROPERTIES,
                )
            }
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(state.groups, key = { it.property.id }) { group ->
                    PropertyCard(
                        group,
                        modifier = Modifier.animateItem(),
                        onEdit = { editing = Editing.PropertyEdit(group.property) },
                        onAddUnits = { editing = Editing.UnitAdd(group) },
                        onEditUnit = { editing = Editing.UnitEdit(it) },
                    )
                }
            }
        }
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    // A sheet closes only once its save worked; otherwise it stays open with the reason.
    var saveError by remember(editing) { mutableStateOf<String?>(null) }
    val onResult: (String?) -> Unit = { error -> if (error == null) editing = null else saveError = error }
    when (val e = editing) {
        is Editing.PropertyEdit -> PropertySheet(
            property = e.property,
            onDismiss = { editing = null },
            onSave = { name, kind, address, location -> viewModel.saveProperty(e.property?.id, name, kind, address, location, onResult) },
            onDelete = e.property?.let { p -> { viewModel.deleteProperty(p.id); editing = null } },
            error = saveError, onEdited = { saveError = null },
        )
        is Editing.UnitAdd -> AddUnitsSheet(
            property = e.group.property,
            existingLabels = e.group.units.map { it.unit.label.lowercase() }.toSet(),
            onDismiss = { editing = null },
            onSave = { drafts -> viewModel.addUnits(e.group.property.id, drafts); editing = null },
        )
        is Editing.UnitEdit -> UnitSheet(
            unit = e.unit,
            onDismiss = { editing = null },
            onSave = { label, type, floor -> viewModel.updateUnit(e.unit.unit.id, label, type, floor, onResult) },
            onDelete = { viewModel.deleteUnit(e.unit.unit.id); editing = null },
            error = saveError, onEdited = { saveError = null },
        )
        null -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PropertyCard(group: PropertyGroup, modifier: Modifier, onEdit: () -> Unit, onAddUnits: () -> Unit, onEditUnit: (UnitView) -> Unit) {
    val context = LocalContext.current
    val property = group.property
    AppCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(group.property.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    property.kind.label + " · ${Words.plural(group.units.size, "unit")}",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit ${group.property.name}", tint = Brand.Muted) }
        }
        val addressLines = property.addressLines
        val location = property.location
        if (addressLines.isNotEmpty() || location != null) {
            Spacer(Modifier.height(10.dp))
            val onDirections: (() -> Unit)? =
                if (location == null) null else ({ Sharing.openLink(context, location.directionsUrl) })
            // Sharing works with just an address too; a pin adds the directions link.
            val onShare: () -> Unit = { property.directionsMessage()?.let { Sharing.shareText(context, it, "Share property address") } }
            PropertyAddressCard(
                addressLines = addressLines,
                pinned = location != null,
                onDirections = onDirections,
                onShare = onShare,
                modifier = Modifier.testTag("property_location_${property.id}"),
                directionsTag = "property_directions_${property.id}",
                shareTag = "share_property_location_${property.id}",
            )
        }
        if (group.units.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.units.forEach { unit ->
                    Row(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(Brand.TealTint).clickable { onEditUnit(unit) }.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusDot(unit.status.status, 8.dp)
                        Text(unit.unit.label, style = MaterialTheme.typography.labelMedium)
                        Text(unit.unit.type.label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(if (group.units.isEmpty()) "Add units" else "Add more units", onAddUnits, Modifier.fillMaxWidth().testTag("add_units_${group.property.id}"))
    }
}

/**
 * The property's address as a small card: a pin badge, a quiet label, the first line in bold with the rest beneath,
 * and "Pinned on map" when there's a map location. Directions and Share sit along the bottom as two even buttons.
 * Press and hold the address to copy it.
 */
@Composable
internal fun PropertyAddressCard(
    addressLines: List<String>,
    pinned: Boolean,
    onDirections: (() -> Unit)?,
    onShare: (() -> Unit)?,
    modifier: Modifier = Modifier,
    directionsTag: String = "property_directions",
    shareTag: String = "share_property_location",
) {
    val clipboard = LocalClipboardManager.current
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(18.dp)
    val address = addressLines.joinToString("\n")
    fun copyAddress() {
        clipboard.setText(AnnotatedString(address))
        haptics.tap()
        UndoCenter.say("Address copied")
    }
    Column(
        modifier.fillMaxWidth().clip(shape).background(Brand.TealTint)
            .border(1.dp, Brand.TealLink.copy(alpha = 0.16f), shape),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .then(
                    if (address.isEmpty()) Modifier
                    // A long-press gesture rather than a clickable, so the address lines stay separate for TalkBack.
                    else Modifier
                        .pointerInput(address) { detectTapGestures(onLongPress = { copyAddress() }) }
                        .semantics { onLongClick(label = "Copy address") { copyAddress(); true } },
                )
                .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Brand.Card).border(1.dp, Brand.Brass.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = Brand.BrassText, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (addressLines.isEmpty()) "MAP LOCATION" else "PROPERTY ADDRESS",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold),
                    color = Brand.Muted,
                )
                Spacer(Modifier.height(3.dp))
                if (addressLines.isEmpty()) {
                    Text("Location pinned on the map", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                } else {
                    Text(addressLines.first(), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                    addressLines.drop(1).forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                    }
                }
                if (pinned && addressLines.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Brand.SuccessText))
                        Spacer(Modifier.width(6.dp))
                        Text("Pinned on map", style = MaterialTheme.typography.labelSmall, color = Brand.SuccessText)
                    }
                }
            }
        }
        if (onDirections != null || onShare != null) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(Brand.TealLink.copy(alpha = 0.14f)))
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDirections != null) {
                    SecondaryButton("Directions", onDirections, Modifier.weight(1f).testTag(directionsTag),
                        icon = Icons.Filled.Place, tone = ButtonTone.Teal, compact = true)
                }
                if (onShare != null) {
                    SecondaryButton("Share address", onShare, Modifier.weight(1f).testTag(shareTag),
                        icon = Icons.Filled.Share, tone = ButtonTone.Teal, compact = true)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PropertySheet(
    property: PropertyInfo?,
    onDismiss: () -> Unit,
    onSave: (String, PropertyKind, String, PropertyLocation?) -> Unit,
    onDelete: (() -> Unit)?,
    /** Why the last save failed; shown on the name, the only required field. */
    error: String? = null,
    onEdited: () -> Unit = {},
) {
    var name by rememberSaveable { mutableStateOf(property?.name ?: "") }
    var kind by rememberSaveable { mutableStateOf(property?.kind ?: PropertyKind.BUILDING) }
    var address by rememberSaveable { mutableStateOf(property?.address ?: "") }
    var coordinates by rememberSaveable { mutableStateOf(property?.location?.coordinates.orEmpty()) }
    var pickingMap by rememberSaveable { mutableStateOf(false) }
    val location = PropertyLocation.parse(coordinates)
    AppSheet(
        onDismiss = onDismiss,
        title = if (property == null) "Add property" else "Edit property",
        primaryLabel = "Save", onPrimary = { onSave(name, kind, address, location) },
        testTag = "property_sheet",
        unsaved = name != property?.name.orEmpty() || address != property?.address.orEmpty() ||
            coordinates != property?.location?.coordinates.orEmpty() || (property != null && kind != property.kind),
    ) {
        Text("Type", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PropertyKind.entries.forEach { k -> Chip(k.label, kind == k, { kind = k }) }
        }
        TextInput(name, { name = it; onEdited() }, "Name", error = error, placeholder = if (kind == PropertyKind.BUILDING) "Lakeview Residences" else "House 2, Jayanagar",
            testTag = "property_name", capitalization = KeyboardCapitalization.Words)
        TextInput(
            address, { address = it }, "Area / address (optional)", imeAction = ImeAction.Done,
            singleLine = false, minLines = 2, testTag = "property_address",
        )
        Text("Map location (optional)", color = Brand.Ink, style = MaterialTheme.typography.labelLarge)
        if (location != null) {
            Text(location.coordinates, color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("property_pin_saved"))
        } else {
            Text("Pin the entrance so you can share directions with tenants.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(if (location == null) "Pick on map" else "Change map pin", { pickingMap = true },
                Modifier.testTag("pick_property_location"), icon = Icons.Filled.Place, tone = ButtonTone.Teal, compact = true)
            if (location != null) LinkButton("Remove pin", { coordinates = "" }, tone = ButtonTone.Neutral)
        }
        if (onDelete != null) LinkButton("Delete property", onDelete, icon = Icons.Filled.Delete, tone = ButtonTone.Danger)
    }
    if (pickingMap) {
        PropertyMapPicker(location, address, onDismiss = { pickingMap = false }) { pin ->
            coordinates = pin.coordinates
            pickingMap = false
        }
    }
}

/**
 * Add many units without typing each one:
 *  - Floor plan: choose floors and units per floor, get 101…403 instantly; tap any unit to change its type or remove it.
 *  - One by one: type a number, tap Add; the next number is suggested automatically.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddUnitsSheet(property: PropertyInfo, existingLabels: Set<String>, onDismiss: () -> Unit, onSave: (List<UnitPlanner.Draft>) -> Unit) {
    val isHouse = property.kind == PropertyKind.HOUSE
    var floorPlan by rememberSaveable { mutableStateOf(!isHouse) }

    // Floor-plan inputs
    var prefix by rememberSaveable { mutableStateOf("") }
    var fromFloor by rememberSaveable { mutableIntStateOf(1) }
    var toFloor by rememberSaveable { mutableIntStateOf(3) }
    var perFloor by rememberSaveable { mutableIntStateOf(3) }
    var scheme by rememberSaveable { mutableStateOf(UnitPlanner.Scheme.FLOOR_HUNDREDS) }
    var defaultType by rememberSaveable { mutableStateOf(UnitType.BHK2) }
    var typeOverrides by remember { mutableStateOf(mapOf<String, UnitType>()) }
    var removed by remember { mutableStateOf(setOf<String>()) }
    var selected by remember { mutableStateOf<String?>(null) }

    // One-by-one inputs
    var label by rememberSaveable { mutableStateOf("") }
    /** False while [label] is only the app's suggestion for the next number. */
    var labelTyped by rememberSaveable { mutableStateOf(false) }
    var oneType by rememberSaveable { mutableStateOf(UnitType.BHK2) }
    var manual by remember { mutableStateOf(listOf<UnitPlanner.Draft>()) }

    val generated = remember(prefix, fromFloor, toFloor, perFloor, scheme, defaultType) {
        UnitPlanner.generate(prefix, fromFloor, toFloor, perFloor, scheme, defaultType)
    }
    val planDrafts = generated
        .filter { it.label !in removed && it.label.lowercase() !in existingLabels }
        .map { d -> typeOverrides[d.label]?.let { d.copy(type = it) } ?: d }
    // A number typed but not yet added with + counts too: "Add 1 unit" does what it says.
    val typed = label.trim().takeIf { t -> labelTyped && t.isNotEmpty() && manual.none { it.label.equals(t, true) } && t.lowercase() !in existingLabels }
        ?.let { UnitPlanner.Draft(it, "", oneType) }
    val finalDrafts = if (floorPlan) planDrafts else manual + listOfNotNull(typed)
    val count = finalDrafts.size

    fun addManual(text: String, type: UnitType) {
        val clean = text.trim()
        if (clean.isEmpty() || manual.any { it.label.equals(clean, true) } || clean.lowercase() in existingLabels) return
        manual = manual + UnitPlanner.Draft(clean, "", type)
        label = UnitPlanner.nextLabel(clean)
        labelTyped = false
    }

    AppSheet(
        onDismiss = onDismiss,
        title = "Add units to ${property.name}",
        primaryLabel = if (count == 0) "Add units" else if (count == 1) "Add 1 unit" else "Add $count units",
        onPrimary = { onSave(finalDrafts) },
        primaryEnabled = count > 0,
        unsaved = manual.isNotEmpty() || typed != null || typeOverrides.isNotEmpty() || removed.isNotEmpty(),
        testTag = "add_units_sheet",
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brand.Segment).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegmentButton("Floor plan", floorPlan, Modifier.weight(1f).testTag("mode_plan")) { floorPlan = true }
            SegmentButton("One by one", !floorPlan, Modifier.weight(1f).testTag("mode_manual")) { floorPlan = false }
        }

        if (floorPlan) {
            Stepper("From floor", UnitPlanner.floorName(fromFloor), { fromFloor = (fromFloor - 1).coerceAtLeast(0) }, { fromFloor = (fromFloor + 1).coerceAtMost(toFloor) })
            Stepper("To floor", UnitPlanner.floorName(toFloor), { toFloor = (toFloor - 1).coerceAtLeast(fromFloor) }, { toFloor = (toFloor + 1).coerceAtMost(40) }, testTag = "to_floor")
            Stepper("Units per floor", perFloor.toString(), { perFloor = (perFloor - 1).coerceAtLeast(1) }, { perFloor = (perFloor + 1).coerceAtMost(26) }, testTag = "per_floor")
            Text("Numbering", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitPlanner.Scheme.entries.forEach { sch -> Chip(sch.example, scheme == sch, { scheme = sch }) }
            }
            TextInput(prefix, { prefix = it.take(6) }, "Prefix (optional)", placeholder = "A-", imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Characters)
            Text("Most units are", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitType.entries.forEach { t -> Chip(t.label, defaultType == t, { defaultType = t; typeOverrides = emptyMap() }) }
            }

            Spacer(Modifier.height(4.dp))
            Text("Preview · tap a unit to change its type or remove it", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            generated.groupBy { it.floor }.forEach { (floor, units) ->
                Text(if (floor == "Ground") "Ground floor" else "$floor floor", style = MaterialTheme.typography.labelMedium, color = Brand.TealLink, modifier = Modifier.padding(top = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    units.forEach { d ->
                        val exists = d.label.lowercase() in existingLabels
                        val isRemoved = d.label in removed
                        val type = typeOverrides[d.label] ?: d.type
                        PreviewUnit(
                            label = d.label,
                            type = if (exists) "exists" else type.label,
                            selected = selected == d.label,
                            muted = exists || isRemoved,
                            onClick = { if (!exists) selected = if (selected == d.label) null else d.label },
                        )
                    }
                }
            }
            val sel = selected
            AnimatedVisibility(visible = sel != null) {
                if (sel != null) {
                    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                        Text("Unit $sel", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            UnitType.entries.forEach { t ->
                                Chip(t.label, (typeOverrides[sel] ?: defaultType) == t && sel !in removed, {
                                    typeOverrides = typeOverrides + (sel to t)
                                    removed = removed - sel
                                })
                            }
                        }
                        TextButton(onClick = {
                            removed = if (sel in removed) removed - sel else removed + sel
                            selected = null
                        }) { Text(if (sel in removed) "Add back" else "Remove this unit", color = if (sel in removed) Brand.TealLink else Brand.DangerText) }
                    }
                }
            }
        } else {
            if (isHouse) {
                Text("Quick add", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnitPlanner.houseSuggestions.forEach { name ->
                        val added = manual.any { it.label == name } || name.lowercase() in existingLabels
                        Chip(if (added) "✓ $name" else "+ $name", added, { if (!added) addManual(name, oneType) })
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextInput(label, { label = it; labelTyped = true }, "Unit number / name", error = if (label.trim().lowercase() in existingLabels) "${label.trim()} already exists here" else null, modifier = Modifier.weight(1f), imeAction = ImeAction.Done,
                    capitalization = KeyboardCapitalization.Characters, testTag = "unit_label")
                IconButton(
                    onClick = { addManual(label, oneType) },
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Brand.Teal).testTag("add_one"),
                ) { Icon(Icons.Filled.Add, contentDescription = "Add unit", tint = Brand.Brass) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitType.entries.forEach { t -> Chip(t.label, oneType == t, { oneType = t }) }
            }
            if (manual.isNotEmpty()) {
                Text("To add", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    manual.forEach { d ->
                        Row(
                            Modifier.clip(RoundedCornerShape(12.dp)).background(Brand.TealTint).padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(d.label + " · " + d.type.label, style = MaterialTheme.typography.labelMedium, color = Brand.TealLink)
                            IconButton(onClick = { manual = manual - d }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove ${d.label}", tint = Brand.Muted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            } else {
                Text("To add several, tap + after each number. The next one (102 after 101) is filled in for you.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }
}

@Composable
private fun SegmentButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(fontAwareHeight(42.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Brand.Card else Brand.Segment)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) Brand.TealLink else Brand.Muted) }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, testTag: String = "") {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink, modifier = Modifier.weight(1f))
        StepButton("−", "Decrease $label", onMinus)
        Text(value, style = MaterialTheme.typography.titleMedium, color = Brand.TealLink, modifier = Modifier.width(86.dp).testTag(testTag),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StepButton("+", "Increase $label", onPlus)
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp).clip(CircleShape).border(1.dp, Brand.Outline, CircleShape).semantics { contentDescription = description },
    ) {
        Text(symbol, style = MaterialTheme.typography.titleLarge, color = Brand.TealLink, modifier = Modifier.padding(bottom = 2.dp))
    }
}

@Composable
private fun PreviewUnit(label: String, type: String, selected: Boolean, muted: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .clip(shape)
            .background(if (selected) Brand.Teal else if (muted) Brand.Background else Brand.TealTint)
            .then(if (selected) Modifier else Modifier.border(1.dp, if (muted) Brand.Line else Brand.TealTint, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("preview_$label"),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) androidx.compose.ui.graphics.Color.White else if (muted) Brand.Muted else Brand.TealLink,
            textDecoration = if (muted && type != "exists") TextDecoration.LineThrough else null,
        )
        Text(type, style = MaterialTheme.typography.labelSmall, color = if (selected) Brand.Brass else Brand.Muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitSheet(unit: UnitView, onDismiss: () -> Unit, onSave: (String, UnitType, String) -> Unit, onDelete: () -> Unit, error: String? = null, onEdited: () -> Unit = {}) {
    var label by rememberSaveable { mutableStateOf(unit.unit.label) }
    var type by rememberSaveable { mutableStateOf(unit.unit.type) }
    var floor by rememberSaveable { mutableStateOf(unit.unit.floor) }
    AppSheet(onDismiss = onDismiss, title = "Edit ${unit.unit.label}", primaryLabel = "Save", onPrimary = { onSave(label, type, floor) },
        unsaved = label != unit.unit.label || type != unit.unit.type || floor != unit.unit.floor) {
        TextInput(label, { label = it; onEdited() }, "Unit number / name", error = error, capitalization = KeyboardCapitalization.Characters)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UnitType.entries.forEach { t -> Chip(t.label, type == t, { type = t }) }
        }
        TextInput(floor, { floor = it }, "Floor (optional)", imeAction = ImeAction.Done)
        if (unit.lease == null) LinkButton("Delete unit", onDelete, icon = Icons.Filled.Delete, tone = ButtonTone.Danger)
    }
}
