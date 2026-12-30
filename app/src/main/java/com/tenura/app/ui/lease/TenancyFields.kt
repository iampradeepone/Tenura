package com.tenura.app.ui.lease

import com.tenura.app.ui.components.FieldError
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tenura.app.domain.OccupationType
import com.tenura.app.domain.Pan
import com.tenura.app.domain.TenancyType
import com.tenura.app.domain.TenantDetails
import com.tenura.app.domain.VehicleDraft
import com.tenura.app.domain.VehicleType
import com.tenura.app.ui.components.AppIcons
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.PhoneField
import com.tenura.app.ui.components.SegmentedTabs
import com.tenura.app.ui.components.SuggestChip
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand

/** Error keys shared by the add and edit forms (they map to LeaseField / TenancyField by name). */
object DetailKeys {
    const val ALT_PHONE = "ALT_PHONE"
    const val EMAIL = "EMAIL"
    const val PAN = "PAN"
    const val EMERGENCY_PHONE = "EMERGENCY_PHONE"
    const val PARKING = "PARKING"
    const val VEHICLE = "VEHICLE"
}

/** Rental (monthly rent) or lease (one-time lease amount), with a one-line explanation of the choice. */
@Composable
fun TenancyTypePicker(type: TenancyType, onType: (TenancyType) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Column(modifier) {
        if (enabled) {
            SegmentedTabs(
                TenancyType.entries.map { it.short }, TenancyType.entries.indexOf(type), { onType(TenancyType.entries[it]) },
                tags = TenancyType.entries.map { "type_${it.name}" },
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(type.explainer, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.testTag("type_explainer"))
    }
}

/**
 * Contact, work and emergency details. Everything is optional. [errors] uses the names in [DetailKeys].
 * [onPickEmergencyContact] fills the emergency contact from the phone's contacts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TenantDetailsFields(
    details: TenantDetails,
    errors: Map<String, String>,
    onChange: (TenantDetails) -> Unit,
    onPickEmergencyContact: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Contact", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
        PhoneField(details.alternatePhone, { onChange(details.copy(alternatePhone = it)) }, label = "Alternate mobile (optional)",
            error = errors[DetailKeys.ALT_PHONE], testTag = "alt_phone")
        TextInput(details.email, { onChange(details.copy(email = it.trim())) }, "Email (optional)", keyboardType = KeyboardType.Email,
            capitalization = KeyboardCapitalization.None, error = errors[DetailKeys.EMAIL], testTag = "email")
        TextInput(details.permanentAddress, { onChange(details.copy(permanentAddress = it)) }, "Permanent address (optional)",
            placeholder = "House, street, city, PIN", testTag = "permanent_address")
        TextInput(details.pan, { onChange(details.copy(pan = Pan.clean(it))) }, "PAN (optional)", placeholder = "ABCDE1234F",
            capitalization = KeyboardCapitalization.Characters, error = errors[DetailKeys.PAN], testTag = "pan")

        Spacer(Modifier.height(6.dp))
        Text("Work or study", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OccupationType.entries.forEach { o ->
                Chip(o.label, details.occupation == o, { onChange(details.copy(occupation = if (details.occupation == o) null else o)) },
                    modifier = Modifier.testTag("occupation_${o.name}"))
            }
        }
        AnimatedVisibility(details.occupation != null) {
            TextInput(
                details.occupationDetail, { onChange(details.copy(occupationDetail = it)) },
                if (details.occupation == OccupationType.STUDENT) "College / institute" else "Company or business name",
                capitalization = KeyboardCapitalization.Words, modifier = Modifier.padding(top = 6.dp), testTag = "occupation_detail",
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Emergency contact", style = MaterialTheme.typography.labelLarge, color = Brand.Ink, modifier = Modifier.weight(1f))
            if (onPickEmergencyContact != null) {
                SuggestChip("From contacts", onPickEmergencyContact, Modifier.testTag("pick_emergency"), icon = AppIcons.Contacts)
            }
        }
        TextInput(details.emergencyName, { onChange(details.copy(emergencyName = it)) }, "Name", capitalization = KeyboardCapitalization.Words,
            testTag = "emergency_name")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TenantDetails.relations.forEach { r ->
                Chip(r, details.emergencyRelation == r, { onChange(details.copy(emergencyRelation = if (details.emergencyRelation == r) "" else r)) })
            }
        }
        PhoneField(details.emergencyPhone, { onChange(details.copy(emergencyPhone = it)) }, label = "Their mobile",
            error = errors[DetailKeys.EMERGENCY_PHONE], testTag = "emergency_phone", imeAction = ImeAction.Done)
    }
}

/** Parking charge per month and the tenant's vehicles (type, registration number, slot). */
@Composable
fun ParkingFields(
    type: TenancyType,
    parking: String,
    vehicles: List<VehicleDraft>,
    errors: Map<String, String>,
    onParking: (String) -> Unit,
    onVehicles: (List<VehicleDraft>) -> Unit,
    note: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MoneyField(parking, onParking, "Parking charge per month (optional)", error = errors[DetailKeys.PARKING], testTag = "parking_charge")
        Text(
            note ?: if (type == TenancyType.LEASE) "Billed every month, even on a lease. Leave empty if parking is free."
            else "Billed every month with the rent, as its own line. Leave empty if parking is free.",
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
        )
        vehicles.forEachIndexed { i, v ->
            VehicleRow(v, i, onChange = { nv -> onVehicles(vehicles.toMutableList().also { it[i] = nv }) }, onRemove = { onVehicles(vehicles.filterIndexed { j, _ -> j != i }) })
        }
        errors[DetailKeys.VEHICLE]?.let { FieldError(it) }
        TextButton(onClick = { onVehicles(vehicles + VehicleDraft(type = if (vehicles.any { it.type == VehicleType.TWO_WHEELER }) VehicleType.FOUR_WHEELER else VehicleType.TWO_WHEELER)) },
            modifier = Modifier.testTag("add_vehicle")) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Brand.TealLink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (vehicles.isEmpty()) "Add a vehicle" else "Add another vehicle", color = Brand.TealLink)
        }
    }
}

@Composable
private fun VehicleRow(v: VehicleDraft, index: Int, onChange: (VehicleDraft) -> Unit, onRemove: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("vehicle_$index")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VehicleType.entries.forEach { t -> Chip(t.short, v.type == t, { onChange(v.copy(type = t)) }, modifier = Modifier.testTag("vehicle_${index}_${t.name}")) }
            }
            IconButton(onClick = onRemove, modifier = Modifier.testTag("remove_vehicle_$index")) {
                Icon(Icons.Filled.Close, contentDescription = "Remove vehicle", tint = Brand.Muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextInput(v.number, { onChange(v.copy(number = it.uppercase().take(16))) }, "Number", placeholder = "KA 01 AB 1234",
                capitalization = KeyboardCapitalization.Characters, modifier = Modifier.weight(1.6f), testTag = "vehicle_number_$index")
            TextInput(v.slot, { onChange(v.copy(slot = it.take(12))) }, "Slot", placeholder = "B1-07",
                capitalization = KeyboardCapitalization.Characters, modifier = Modifier.weight(1f), testTag = "vehicle_slot_$index")
        }
    }
}
