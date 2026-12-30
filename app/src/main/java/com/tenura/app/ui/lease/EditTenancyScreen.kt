package com.tenura.app.ui.lease

import com.tenura.app.ui.components.formFields
import com.tenura.app.ui.components.isTypingInShortWindow
import com.tenura.app.ui.components.scrollWhenCramped
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import com.tenura.app.ui.components.rememberDiscardGuard
import com.tenura.app.ui.components.ErrorAnchors
import com.tenura.app.ui.components.FormErrorBanner
import com.tenura.app.ui.components.FieldError
import com.tenura.app.ui.components.UndoCenter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.domain.TenancyEditForm
import com.tenura.app.domain.TenancyField
import com.tenura.app.domain.TenancyType
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.DateField
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.PhoneField
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.SectionCard
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.ledger.ordinal
import com.tenura.app.ui.theme.Brand

@Composable
fun EditTenancyScreen(onBack: () -> Unit, viewModel: EditTenancyViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(saved) { if (saved) { UndoCenter.say("Saved"); onBack() } }
    val pickContact = rememberLauncherForActivityResult(PickPhoneContact()) { uri ->
        uri?.let { ContactReader.read(context, it) }?.let { (name, phone) -> viewModel.fillEmergencyFromContact(name, phone) }
    }
    EditTenancyForm(
        state, onBack, viewModel::update, viewModel::save,
        onPickEmergencyContact = {
            runCatching { pickContact.launch(Unit) }.onFailure { UndoCenter.say("No contacts app found") }
        },
    )
}

/** Stateless, so it can be UI-tested. */
@Composable
fun EditTenancyForm(
    state: EditTenancyUiState,
    onBack: () -> Unit,
    onChange: ((TenancyEditForm) -> TenancyEditForm) -> Unit,
    onSave: () -> Unit,
    onPickEmergencyContact: (() -> Unit)? = null,
) {
    val f = state.form
    val e = state.errors
    val lease = state.lease
    val isLease = f.type == TenancyType.LEASE
    val next = state.thisMonth.plusMonths(1)
    val detailErrors = e.mapKeys { it.key.name }
    val leave = rememberDiscardGuard(state.changed, onBack)
    val anchors = remember { ErrorAnchors() }
    LaunchedEffect(state.failedSaves) { if (state.failedSaves > 0) anchors.showFirst(e.keys) }

    val cramped = isTypingInShortWindow()
    Column(Modifier.fillMaxSize().background(Brand.Background).statusBarsPadding().imePadding().scrollWhenCramped(cramped)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text("Edit tenant", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text(lease?.unitLabel ?: "", style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (lease == null) {
            if (!state.loading) Text("This tenant record no longer exists.", color = Brand.Muted, modifier = Modifier.padding(24.dp))
            return@Column
        }
        Column(
            (if (cramped) Modifier else Modifier.weight(1f)).formFields(cramped).padding(horizontal = 16.dp, vertical = 4.dp).testTag("edit_tenancy_form"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---- tenant
            SectionCard("Tenant") {
                TextInput(f.name, { v -> onChange { it.copy(name = v) } }, "Full name", anchors.mark(Modifier, TenancyField.NAME), error = e[TenancyField.NAME],
                    capitalization = KeyboardCapitalization.Words, testTag = "edit_name")
                PhoneField(f.phone, { v -> onChange { it.copy(phone = v) } }, modifier = anchors.mark(Modifier, TenancyField.PHONE), error = e[TenancyField.PHONE], testTag = "edit_phone")
                TextInput(f.idProof, { v -> onChange { it.copy(idProof = v) } }, "ID proof (optional)", placeholder = "Aadhaar XXXX 1234")
            }

            if (state.active) {
                // ---- money & agreement
                SectionCard(
                    if (isLease) "Lease" else "Rent & deposit",
                    subtitle = "Changes apply from ${Periods.label(next)}. Bills already created keep their amounts.",
                ) {
                    TenancyTypePicker(f.type, {}, enabled = false)
                    Spacer(Modifier.height(4.dp))
                    if (!isLease) {
                        MoneyField(f.rent, { v -> onChange { it.copy(rent = v) } }, "Monthly rent", anchors.mark(Modifier, TenancyField.RENT), error = e[TenancyField.RENT], testTag = "edit_rent")
                        val newRent = Money.parseRupees(f.rent) ?: 0L
                        if (newRent > 0 && newRent != state.billedRentNow) {
                            Text(
                                "${Periods.label(state.thisMonth)} stays at ${Money.format(state.billedRentNow)}; ${Money.format(newRent)} from ${Periods.shortLabel(next)}.",
                                style = MaterialTheme.typography.bodySmall, color = Brand.TealLink, modifier = Modifier.testTag("rent_change_note"),
                            )
                        }
                    }
                    MoneyField(f.deposit, { v -> onChange { it.copy(deposit = v) } }, f.type.depositLabel, anchors.mark(Modifier, TenancyField.DEPOSIT), error = e[TenancyField.DEPOSIT], testTag = "edit_deposit", showWords = true)
                    MoneyField(f.maintenance, { v -> onChange { it.copy(maintenance = v) } }, "Maintenance per month (optional)", anchors.mark(Modifier, TenancyField.MAINTENANCE), error = e[TenancyField.MAINTENANCE],
                        testTag = "edit_maintenance")
                    Spacer(Modifier.height(6.dp))
                    Text(if (isLease) "Maintenance & parking due on" else "Rent due on", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                    val presets = listOf(1, 5, 7, 10, 15)
                    var otherDay by rememberSaveable { mutableStateOf(f.dueDay.toIntOrNull() !in presets) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { day ->
                            Chip("$day${ordinal(day)}", !otherDay && f.dueDay == day.toString(), { otherDay = false; onChange { it.copy(dueDay = day.toString()) } },
                                modifier = Modifier.testTag("edit_due_$day"))
                        }
                        Chip("Other", otherDay, { otherDay = true })
                    }
                    AnimatedVisibility(otherDay) {
                        TextInput(f.dueDay, { v -> onChange { it.copy(dueDay = v.filter(Char::isDigit).take(2)) } }, "Day of month (1–31)",
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Done, modifier = Modifier.padding(top = 8.dp))
                    }
                    Box(anchors.mark(Modifier, TenancyField.DUE_DAY)) { e[TenancyField.DUE_DAY]?.let { FieldError(it) } }
                    Spacer(Modifier.height(6.dp))
                    Text("Moved in on ${Periods.dateLabel(lease.lease.startDate)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    DateField("Agreement ends", f.endDate, { d -> onChange { it.copy(endDate = d) } }, anchors.mark(Modifier, TenancyField.END), error = e[TenancyField.END],
                        allowClear = true, onClear = { onChange { it.copy(endDate = null) } })
                }
            }

            // ---- parking
            SectionCard("Parking & vehicles", anchors.mark(Modifier, TenancyField.PARKING, TenancyField.VEHICLE)) {
                val newParking = lease.lease.parking == 0L && (Money.parseRupees(f.parking) ?: 0L) > 0
                ParkingFields(
                    f.type, f.parking, f.vehicles, detailErrors,
                    { v -> onChange { it.copy(parking = v) } }, { v -> onChange { it.copy(vehicles = v) } },
                    note = if (newParking) "First parking charge: ${Periods.label(next)}, due with the rent." else null,
                )
            }

            // ---- more details
            SectionCard("More about the tenant", anchors.mark(Modifier, TenancyField.ALT_PHONE, TenancyField.EMAIL, TenancyField.PAN, TenancyField.EMERGENCY_PHONE), subtitle = "Contact, work or study, emergency contact") {
                TenantDetailsFields(f.details, detailErrors, { d -> onChange { it.copy(details = d) } }, onPickEmergencyContact)
            }

            Spacer(Modifier.height(4.dp))
        }
        Column(Modifier.background(Brand.Background).navigationBarsPadding()) {
            HorizontalDivider(color = Brand.Line)
            state.error?.let { FormErrorBanner(it, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).testTag("edit_error")) }
            PrimaryButton(if (state.saving) "Saving…" else "Save changes", onSave,
                Modifier.fillMaxWidth().padding(16.dp).testTag("save_tenancy"), enabled = !state.saving)
        }
    }
}
