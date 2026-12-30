package com.tenura.app.ui.lease

import com.tenura.app.ui.components.formFields
import com.tenura.app.ui.components.isTypingInShortWindow
import com.tenura.app.ui.components.scrollWhenCramped
import com.tenura.app.ui.components.ErrorAnchors
import com.tenura.app.ui.components.FormErrorBanner
import com.tenura.app.ui.components.rememberDiscardGuard
import com.tenura.app.ui.components.FieldError
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.ui.components.EmptyArt
import com.tenura.app.domain.TenancyType
import com.tenura.app.domain.BillingEngine
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.platform.LocalContext
import com.tenura.app.ui.components.AppIcons
import com.tenura.app.ui.components.SuggestChip
import com.tenura.app.ui.components.SuggestionRow
import com.tenura.app.ui.components.AppSwitch
import com.tenura.app.ui.components.tapToToggle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.LeaseField
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.ChoiceDialog
import com.tenura.app.ui.components.DateField
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.components.LogoMark
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.PhoneField
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.SectionCard
import com.tenura.app.domain.Percent
import com.tenura.app.domain.RentEscalation
import java.time.YearMonth
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import java.time.LocalDate

@Composable
fun AddLeaseScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    onManageProperties: () -> Unit,
    viewModel: AddLeaseViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saved by viewModel.savedLeaseId.collectAsStateWithLifecycle()
    LaunchedEffect(saved) { saved?.let(onSaved) }
    val context = LocalContext.current
    val pickContact = rememberLauncherForActivityResult(PickPhoneContact()) { uri ->
        uri?.let { ContactReader.read(context, it) }?.let { (name, phone) -> viewModel.fillFromContact(name, phone) }
    }
    val pickEmergency = rememberLauncherForActivityResult(PickPhoneContact()) { uri ->
        uri?.let { ContactReader.read(context, it) }?.let { (name, phone) -> viewModel.fillEmergencyFromContact(name, phone) }
    }
    fun launch(block: () -> Unit) = runCatching(block).onFailure { UndoCenter.say("No contacts app found") }
    AddLeaseForm(
        state, onBack, onManageProperties, viewModel::update, viewModel::setStartDate, viewModel::save,
        onPickContact = { launch { pickContact.launch(Unit) } },
        onType = viewModel::setType,
        onPickEmergencyContact = { launch { pickEmergency.launch(Unit) } },
    )
}

/** Stateless form, used by the screen and by UI tests. */
@Composable
fun AddLeaseForm(
    state: AddLeaseUiState,
    onBack: () -> Unit,
    onManageProperties: () -> Unit,
    onChange: ((LeaseForm) -> LeaseForm) -> Unit,
    onStartDate: (LocalDate) -> Unit,
    onSave: () -> Unit,
    /** Opens the phone's contacts to fill name and number; null hides the button. */
    onPickContact: (() -> Unit)? = null,
    /** Switches rental / lease (the screen also adjusts the default end date). */
    onType: (TenancyType) -> Unit = { t -> onChange { it.copy(type = t) } },
    onPickEmergencyContact: (() -> Unit)? = null,
) {
    val f = state.form
    val e = state.errors
    var pickingUnit by remember { mutableStateOf(false) }
    var pickingBillingMonth by remember { mutableStateOf(false) }
    var alreadyLiving by rememberSaveable { mutableStateOf(false) }
    val rent = Money.parseRupees(f.rent) ?: 0L
    val isLease = f.type == TenancyType.LEASE
    val detailErrors = e.mapKeys { it.key.name }
    val leave = rememberDiscardGuard(f.hasInput, onBack)
    val anchors = remember { ErrorAnchors() }
    LaunchedEffect(state.failedSaves) {
        if (state.failedSaves > 0 && e.isNotEmpty()) {
            if (LeaseField.BILLING_START in e) alreadyLiving = true
            anchors.showFirst(e.keys)
        }
    }
    var showParking by rememberSaveable { mutableStateOf(false) }
    var showMore by rememberSaveable { mutableStateOf(false) }

    // Only one vacant unit? Pick it for the owner.
    LaunchedEffect(state.vacantUnits.size, f.unitId) {
        if (f.unitId == null && state.vacantUnits.size == 1) onChange { it.copy(unitId = state.vacantUnits.single().unit.id) }
    }

    val cramped = isTypingInShortWindow()
    Column(Modifier.fillMaxSize().background(Brand.Background).statusBarsPadding().imePadding().scrollWhenCramped(cramped)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column {
                Text("Add tenant", style = MaterialTheme.typography.titleLarge)
                Text("Takes about a minute", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        if (!state.loading && state.vacantUnits.isEmpty()) {
            EmptyState(
                title = if (state.hasAnyUnits) "No vacant units" else "Add units first",
                message = if (state.hasAnyUnits) "Every unit has a tenant. Record a move-out or add a new unit." else "Add your property and its units, then come back to add tenants.",
                actionLabel = "Manage properties & units",
                onAction = onManageProperties,
                art = EmptyArt.UNITS,
            )
        } else {
            Column(
                (if (cramped) Modifier else Modifier.weight(1f)).formFields(cramped).testTag("add_lease_fields")
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // ---- Unit
                val unit = state.selectedUnit
                AppCard(anchors.mark(Modifier, LeaseField.UNIT).fillMaxWidth().testTag("unit_picker"), padding = 14.dp, onClick = { pickingUnit = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (unit != null) Brand.Teal else Brand.TealTint), contentAlignment = Alignment.Center) {
                            LogoMark(Modifier.size(24.dp), color = if (unit != null) Brand.Brass else Brand.TealLink)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                unit?.let { it.unit.label + " · " + it.unit.type.label } ?: "Choose a vacant unit",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (e.containsKey(LeaseField.UNIT)) Brand.DangerText else Brand.Ink,
                            )
                            Text(unit?.property?.name ?: "${state.vacantUnits.size} vacant", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        Text(if (unit == null) "Choose" else "Change", color = Brand.TealLink, style = MaterialTheme.typography.labelMedium)
                    }
                }

                // ---- Rental or lease
                SectionCard("Type of letting") {
                    TenancyTypePicker(f.type, onType)
                }

                // ---- Tenant
                SectionCard("Tenant") {
                    if (onPickContact != null) {
                        SuggestChip("Pick from contacts", onPickContact, Modifier.testTag("pick_contact"), icon = AppIcons.Contacts)
                        Spacer(Modifier.height(4.dp))
                    }
                    TextInput(f.tenantName, { v -> onChange { it.copy(tenantName = v) } }, "Full name", anchors.mark(Modifier, LeaseField.NAME), error = e[LeaseField.NAME],
                        testTag = "name_input", capitalization = KeyboardCapitalization.Words)
                    PhoneField(f.phone, { v -> onChange { it.copy(phone = v) } }, modifier = anchors.mark(Modifier, LeaseField.PHONE), error = e[LeaseField.PHONE], testTag = "phone_input")
                    TextInput(f.idProof, { v -> onChange { it.copy(idProof = v) } }, "ID proof (optional)", placeholder = "Aadhaar XXXX 1234")
                }

                // ---- Rent
                SectionCard(
                    if (isLease) "Lease amount" else "Rent",
                    subtitle = if (isLease) "Paid once up front, refunded in full when the tenant leaves" else "Billed automatically every month",
                ) {
                    if (!isLease) {
                    MoneyField(f.rent, { v -> onChange { it.copy(rent = v) } }, "Monthly rent", anchors.mark(Modifier, LeaseField.RENT), error = e[LeaseField.RENT], testTag = "rent_input")
                    val hints = state.defaults?.rentHints.orEmpty()
                    if (hints.isNotEmpty()) {
                        SuggestionRow(Modifier.testTag("rent_hints")) {
                            hints.forEach { h ->
                                SuggestChip("${h.label} · ${Money.format(h.amount)}", { onChange { it.copy(rent = Money.toInputText(h.amount)) } }, selected = rent == h.amount)
                            }
                        }
                    }
                    }
                    if (isLease) {
                        MoneyField(f.deposit, { v -> onChange { it.copy(deposit = v) } }, "Lease amount", anchors.mark(Modifier, LeaseField.DEPOSIT), error = e[LeaseField.DEPOSIT], testTag = "lease_amount", showWords = true)
                    }
                    MoneyField(f.maintenance, { v -> onChange { it.copy(maintenance = v) } }, "Maintenance per month (optional)", anchors.mark(Modifier, LeaseField.MAINTENANCE), error = e[LeaseField.MAINTENANCE])
                    state.defaults?.maintenance?.let { usual ->
                        if (f.maintenance.isBlank()) {
                            SuggestionRow(Modifier.testTag("maintenance_hint")) {
                                SuggestChip("Usual here · ${Money.format(usual)}", { onChange { it.copy(maintenance = Money.toInputText(usual)) } })
                            }
                        }
                    }
                    if (!isLease) {
                        MoneyField(f.deposit, { v -> onChange { it.copy(deposit = v) } }, "Security deposit (optional)", anchors.mark(Modifier, LeaseField.DEPOSIT), error = e[LeaseField.DEPOSIT], imeAction = ImeAction.Done, showWords = true)
                    }
                    if (!isLease && rent > 0) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 3, 6).forEach { months ->
                                val amount = rent * months
                                val usual = if (state.defaults?.depositMonths == months) " · usual" else ""
                                Chip("$months months · ${Money.format(amount)}$usual", Money.parseRupees(f.deposit) == amount,
                                    { onChange { it.copy(deposit = Money.toInputText(amount)) } })
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(if (isLease) "Maintenance & parking due every month on" else "Rent due every month on", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                    Spacer(Modifier.height(6.dp))
                    val presets = listOf(1, 5, 7, 10, 15)
                    var otherDay by rememberSaveable { mutableStateOf(f.dueDay.isNotBlank() && f.dueDay.toIntOrNull() !in presets) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { day ->
                            Chip(day.toString() + ordinalSuffix(day), !otherDay && f.dueDay == day.toString(), {
                                otherDay = false
                                onChange { it.copy(dueDay = day.toString()) }
                            }, modifier = Modifier.testTag("due_$day"))
                        }
                        Chip("Other", otherDay, { otherDay = true })
                    }
                    AnimatedVisibility(visible = otherDay) {
                        TextInput(f.dueDay, { v -> onChange { it.copy(dueDay = v.filter(Char::isDigit).take(2)) } }, "Day of month (1–31)",
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Done, modifier = Modifier.padding(top = 8.dp))
                    }
                    Box(anchors.mark(Modifier, LeaseField.DUE_DAY)) { e[LeaseField.DUE_DAY]?.let { FieldError(it) } }
                }

                // ---- Agreement
                SectionCard("Agreement", subtitle = if (isLease) "3 years is filled in for you" else "11 months is filled in for you") {
                    DateField("Move-in date", f.startDate, onStartDate, anchors.mark(Modifier, LeaseField.START), error = e[LeaseField.START])
                    firstBill(f)?.let { bill ->
                        Text(
                            "First bill: ${Money.format(bill.amount)} for all of ${Periods.label(bill.period)}, due ${Periods.dateLabel(bill.dueDate)}",
                            style = MaterialTheme.typography.bodySmall, color = Brand.TealLink,
                            modifier = Modifier.padding(bottom = 8.dp).testTag("first_bill"),
                        )
                    }
                    DateField("Agreement ends", f.endDate, { d -> onChange { it.copy(endDate = d) } }, anchors.mark(Modifier, LeaseField.END), error = e[LeaseField.END],
                        allowClear = true, onClear = { onChange { it.copy(endDate = null) } })
                    if (!isLease) {
                    Spacer(Modifier.height(10.dp))
                    Text("Automatic rent increase", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 500, 800, 1000).forEach { bp ->
                            Chip(if (bp == 0) "None" else Percent.label(bp), f.escalationBp == bp, { onChange { it.copy(escalationBp = bp) } },
                                modifier = Modifier.testTag("escalation_$bp"))
                        }
                    }
                    AnimatedVisibility(visible = f.escalationBp > 0) {
                        Column(Modifier.padding(top = 8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(11, 12).forEach { m ->
                                    Chip("Every $m months", f.escalationEveryMonths == m, { onChange { it.copy(escalationEveryMonths = m) } })
                                }
                            }
                            val start = f.startDate
                            if (start != null && rent > 0) {
                                val first = RentEscalation.nextAnniversary(start, f.escalationEveryMonths, YearMonth.now())
                                Text(
                                    "First increase: ${Periods.shortLabel(first)} → ${Money.format(RentEscalation.increase(rent, f.escalationBp))}",
                                    style = MaterialTheme.typography.bodySmall, color = Brand.TealLink, modifier = Modifier.padding(top = 6.dp).testTag("escalation_preview"),
                                )
                            }
                        }
                    }
                    }
                }

                // ---- Parking & vehicles (optional)
                ExpandableCard(
                    "Parking & vehicles", "Parking charge and vehicle numbers",
                    expanded = showParking || f.parking.isNotBlank() || f.vehicles.isNotEmpty(), onExpand = { showParking = it }, tag = "parking_switch",
                    modifier = anchors.mark(Modifier, LeaseField.PARKING, LeaseField.VEHICLE),
                ) {
                    ParkingFields(f.type, f.parking, f.vehicles, detailErrors, { v -> onChange { it.copy(parking = v) } }, { v -> onChange { it.copy(vehicles = v) } })
                }

                // ---- More about the tenant (optional)
                ExpandableCard(
                    "More about the tenant", "Email, PAN, work or college, permanent address, emergency contact",
                    expanded = showMore || f.details != com.tenura.app.domain.TenantDetails(), onExpand = { showMore = it }, tag = "more_details_switch",
                    modifier = anchors.mark(Modifier, LeaseField.ALT_PHONE, LeaseField.EMAIL, LeaseField.PAN, LeaseField.EMERGENCY_PHONE),
                ) {
                    TenantDetailsFields(f.details, detailErrors, { d -> onChange { it.copy(details = d) } }, onPickEmergencyContact)
                }

                // ---- Already living here (optional, collapsed by default)
                AppCard(anchors.mark(Modifier, LeaseField.BILLING_START, LeaseField.OPENING).fillMaxWidth(), padding = 14.dp) {
                    Row(Modifier.tapToToggle { alreadyLiving = !alreadyLiving }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Already living here?", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
                            Text("For tenants who moved in before you started using the app", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        AppSwitch(alreadyLiving || f.openingBalance.isNotBlank(), { alreadyLiving = it }, "Already living here?", Modifier.testTag("already_living"))
                    }
                    AnimatedVisibility(visible = alreadyLiving || f.openingBalance.isNotBlank(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = { pickingBillingMonth = true }) {
                                Row {
                                    Text("Start billing from", color = Brand.Muted, modifier = Modifier.weight(1f))
                                    Text(f.billingStart?.let { Periods.label(it) } ?: "Lease start month", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
                                }
                                e[LeaseField.BILLING_START]?.let { FieldError(it) }
                            }
                            MoneyField(f.openingBalance, { v -> onChange { it.copy(openingBalance = v) } }, "Rent still pending from before (optional)",
                                error = e[LeaseField.OPENING], imeAction = ImeAction.Done)
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }
            Column(Modifier.background(Brand.Background).navigationBarsPadding()) {
                HorizontalDivider(color = Brand.Line)
                state.generalError?.let { FormErrorBanner(it, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).testTag("form_error")) }
                PrimaryButton(
                    if (state.saving) "Saving…" else "Save tenant",
                    onSave,
                    Modifier.fillMaxWidth().padding(16.dp).testTag("save_lease"),
                    enabled = !state.saving,
                )
            }
        }
    }

    if (pickingUnit) {
        ChoiceDialog(
            title = "Vacant units",
            options = state.vacantUnits,
            label = { it.unit.label + " · " + it.unit.type.label },
            sublabel = { it.property.name },
            onPick = { picked -> onChange { it.copy(unitId = picked.unit.id) }; pickingUnit = false },
            onDismiss = { pickingUnit = false },
        )
    }
    if (pickingBillingMonth) {
        val now = YearMonth.now()
        ChoiceDialog(
            title = "Start billing from",
            options = (0L..12L).map { now.minusMonths(it) },
            label = { Periods.label(it) },
            onPick = { month -> onChange { it.copy(billingStart = month) }; pickingBillingMonth = false },
            onDismiss = { pickingBillingMonth = false },
        )
    }
}

/** What the first bill will be with the form as it stands; null until there is enough to say. */
private fun firstBill(f: LeaseForm): BillingEngine.FirstBill? {
    val start = f.startDate ?: return null
    val day = f.dueDay.toIntOrNull()?.takeIf { it in 1..31 } ?: return null
    val rent = if (f.type == TenancyType.LEASE) 0L else Money.parseRupees(f.rent) ?: return null
    return BillingEngine.firstBill(start, f.billingStart, day, rent + (Money.parseRupees(f.maintenance) ?: 0L) + (Money.parseRupees(f.parking) ?: 0L))
}

private fun ordinalSuffix(day: Int): String = when {
    day in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}

/** A card with a title, a one-line description and a switch that reveals optional fields. */
@Composable
internal fun ExpandableCard(title: String, subtitle: String, expanded: Boolean, onExpand: (Boolean) -> Unit, tag: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AppCard(modifier.fillMaxWidth(), padding = 14.dp) {
        Row(Modifier.tapToToggle { onExpand(!expanded) }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            AppSwitch(expanded, onExpand, title, Modifier.testTag(tag))
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(top = 12.dp)) { content() }
        }
    }
}
