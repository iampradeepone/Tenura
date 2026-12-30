package com.tenura.app.ui.settings

import com.tenura.app.ui.components.fontAwareHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tenura.app.data.SettingsEntity
import com.tenura.app.domain.BusinessProfile
import com.tenura.app.domain.Email
import com.tenura.app.domain.LateFeeExample
import com.tenura.app.domain.LateFeeType
import com.tenura.app.domain.MeterExample
import com.tenura.app.domain.Money
import com.tenura.app.domain.Pan
import com.tenura.app.domain.Percent
import com.tenura.app.domain.Phone
import com.tenura.app.domain.PinCode
import com.tenura.app.domain.ReceiptNumbers
import com.tenura.app.domain.Upi
import com.tenura.app.domain.UpiHandles
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.AppSwitch
import com.tenura.app.ui.components.FieldLabel
import com.tenura.app.ui.components.Kicker
import com.tenura.app.ui.components.LogoSeal
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.PhoneField
import com.tenura.app.ui.components.QrCode
import com.tenura.app.ui.components.QuickChips
import com.tenura.app.ui.components.SaveBarState
import com.tenura.app.ui.components.StepperField
import com.tenura.app.ui.components.SuggestChip
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.components.premiumShadow
import com.tenura.app.ui.theme.Brand
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// ====================================================================== Business details

/**
 * Name, street, PIN (fills the city for well-known areas), phone, and optional email and owner PAN.
 * The receipt header above the form updates as you type, so you see exactly what tenants will get.
 */
@Composable
fun BusinessDetailsSheet(settings: SettingsEntity, onDismiss: () -> Unit, onSave: (BusinessProfile.Draft) -> Unit) {
    var name by rememberSaveable { mutableStateOf(settings.businessName) }
    var street by rememberSaveable { mutableStateOf(settings.address) }
    var pin by rememberSaveable { mutableStateOf(settings.pinCode) }
    var city by rememberSaveable { mutableStateOf(settings.city) }
    var cityAuto by rememberSaveable { mutableStateOf(false) }
    var phone by rememberSaveable { mutableStateOf(Phone.normalize(settings.phone) ?: settings.phone.filter { it.isDigit() }.take(10)) }
    var email by rememberSaveable { mutableStateOf(settings.email) }
    var pan by rememberSaveable { mutableStateOf(settings.ownerPan) }

    val draft = BusinessProfile.Draft(name, street, pin, city, phone, email, pan)
    val errors = BusinessProfile.errors(draft)
    val changes = SaveBarState.changed(
        settings.businessName to name, settings.address to street, settings.pinCode to pin, settings.city to city,
        (Phone.normalize(settings.phone) ?: settings.phone) to phone, settings.email to email, settings.ownerPan to pan,
    )
    AppSheet(
        onDismiss = onDismiss, title = "Business details", subtitle = "Printed at the top of every receipt and statement.",
        saveBar = SaveBarState(changes, errors.size), onSave = { onSave(draft) }, testTag = "business_sheet",
    ) {
        ReceiptHeaderPreview(
            name.ifBlank { "Your business name" },
            BusinessProfile.receiptContactLines(BusinessProfile.letterheadAddress(street, city, pin), phone, email.takeIf { Email.isValid(it) }.orEmpty()).joinToString("\n"),
            pan.takeIf { Pan.isValid(it) },
        )
        Spacer(Modifier.height(6.dp))
        TextInput(
            name, { name = it }, "Business name", capitalization = KeyboardCapitalization.Words, testTag = "business_name",
            helper = "As tenants know you", maxLength = BusinessProfile.NAME_MAX, error = errors[BusinessProfile.Field.NAME],
        )
        TextInput(
            street, { street = it }, "Street address", capitalization = KeyboardCapitalization.Words, placeholder = "12, 9th Main, Jayanagar",
            helper = "House no., street, area", maxLength = BusinessProfile.STREET_MAX, singleLine = false, minLines = 2, testTag = "business_street",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextInput(
                pin,
                { typed ->
                    pin = typed.filter { it.isDigit() }.take(6)
                    val found = PinCode.city(pin)
                    if (found != null && (city.isBlank() || cityAuto)) { city = found; cityAuto = true }
                },
                "PIN code", Modifier.weight(1f), keyboardType = KeyboardType.Number, testTag = "business_pin",
                error = errors[BusinessProfile.Field.PIN], deferError = true, helper = "6 digits",
            )
            TextInput(
                city, { city = it; cityAuto = false }, "City", Modifier.weight(1f), capitalization = KeyboardCapitalization.Words,
                testTag = "business_city", filledByApp = cityAuto, helper = if (cityAuto) "Filled from PIN" else null,
            )
        }
        PhoneField(
            phone, { phone = it }, "Phone", testTag = "business_phone",
            error = errors[BusinessProfile.Field.PHONE],
        )
        val emailCheck = Email.check(email)
        TextInput(
            email, { email = it.trim() }, "Email · optional", keyboardType = KeyboardType.Email, capitalization = KeyboardCapitalization.None,
            testTag = "business_email", error = errors[BusinessProfile.Field.EMAIL], deferError = true,
            valid = emailCheck == Email.Result.Valid,
        )
        val suggestion = (emailCheck as? Email.Result.Invalid)?.suggestion
        if (suggestion != null) {
            SuggestChip("Use $suggestion", { email = suggestion }, Modifier.testTag("email_suggestion"))
        }
        TextInput(
            pan, { pan = Pan.clean(it) }, "Owner PAN · optional", capitalization = KeyboardCapitalization.Characters,
            imeAction = ImeAction.Done, testTag = "business_pan", error = errors[BusinessProfile.Field.PAN], deferError = true,
            valid = Pan.isValid(pan), helper = "Printed on receipts so tenants can claim HRA",
        )
    }
}

/** A small copy of the receipt letterhead: teal band, seal, name, contact line, PAN. */
@Composable
fun ReceiptHeaderPreview(name: String, contact: String, pan: String?) {
    Column(
        Modifier.fillMaxWidth().premiumShadow(RoundedCornerShape(18.dp), 4.dp).clip(RoundedCornerShape(18.dp)).background(Brand.Card)
            .testTag("receipt_preview"),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Kicker("Live receipt preview", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().background(Brand.Teal).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LogoSeal(Modifier.size(38.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("preview_name"))
                if (contact.isNotEmpty()) Text(contact, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("preview_contact"))
                if (pan != null) Text("Owner PAN: $pan", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(Brand.Brass))
    }
}

// ====================================================================== UPI

@Composable
fun UpiSheet(current: String, businessName: String, onDismiss: () -> Unit, onSave: (String) -> Unit, onCheckWithOneRupee: (String) -> Unit) {
    var upi by rememberSaveable { mutableStateOf(current) }
    // Read once here: the preview below is drawn only for this exact, checked ID. (Reading the state again inside
    // the preview let it redraw on its own with a half-typed ID, which crashed while deleting characters.)
    val typed = upi
    val valid = Upi.isValidId(typed)
    val needsCheck = UpiHandles.needsCheck(typed)
    val previewUri = if (valid) Upi.payUriOrNull(typed, businessName, null, "Rent") else null
    val problems = if (upi.isNotBlank() && !valid) 1 else 0
    AppSheet(
        onDismiss = onDismiss, title = "UPI ID", subtitle = "Tenants pay straight from reminders and the QR code.",
        saveBar = SaveBarState(SaveBarState.changed(current to upi), problems, "Save UPI ID"), onSave = { onSave(upi.trim()) }, testTag = "upi_sheet",
    ) {
        TextInput(
            upi, { upi = it.trim() }, "Your UPI ID", placeholder = "yourname@okhdfcbank", keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.None, testTag = "upi_input",
            valid = valid && !needsCheck, helper = if (needsCheck) null else UpiHandles.hint(upi),
        )
        // A warning, not an error: the ID can still be saved.
        if (needsCheck) {
            Text(
                UpiHandles.hint(upi), style = MaterialTheme.typography.bodyMedium, color = Brand.BrassText,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.BrassTint)
                    .padding(horizontal = 14.dp, vertical = 10.dp).testTag("upi_warning"),
            )
        }
        FieldLabel("Your bank or app — tap to finish the ID")
        QuickChips(
            UpiHandles.COMMON.map { "@" + it.handle }, "@" + UpiHandles.split(upi).second.lowercase(),
            { upi = UpiHandles.withHandle(upi, it.removePrefix("@")) }, tagPrefix = "handle",
        )
        if (previewUri != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brand.Teal).padding(16.dp).testTag("upi_qr_preview"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(8.dp)) {
                    QrCode(previewUri, size = 104.dp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("LIVE PREVIEW", style = MaterialTheme.typography.labelSmall, color = Brand.Brass)
                    Text("Pay $businessName", style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 2)
                    Text(typed, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                    Text("This is the code tenants will scan.", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 6.dp))
                }
            }
            ActionTile(
                "Check it with ₹1",
                "Opens your UPI app to send ₹1 to yourself, so a typo is caught before tenants see it",
                Modifier.testTag("upi_check"),
            ) { onCheckWithOneRupee(typed) }
        }
    }
}

@Composable
private fun ActionTile(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brand.BrassTint).clickable(onClick = onClick).padding(14.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Brand.BrassText)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    }
}

// ====================================================================== Receipt numbering

@Composable
fun ReceiptPrefixSheet(settings: SettingsEntity, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var prefix by rememberSaveable { mutableStateOf(settings.receiptPrefix) }
    val year = LocalDate.now().year
    val next = ReceiptNumbers.format(prefix.ifEmpty { BusinessProfile.DEFAULT_RECEIPT_PREFIX }, year, if (settings.receiptYear == year) settings.receiptSequence + 1 else 1)
    AppSheet(
        onDismiss = onDismiss, title = "Receipt numbering", subtitle = "Numbers continue from where they are and restart at 0001 each January.",
        saveBar = SaveBarState(SaveBarState.changed(settings.receiptPrefix to prefix), 0), onSave = { onSave(prefix) }, testTag = "prefix_sheet",
    ) {
        TextInput(
            prefix, { prefix = it.uppercase().filter { c -> c.isLetterOrDigit() } }, "Prefix", maxLength = 6,
            capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done, helper = "Letters and digits", testTag = "prefix_input",
        )
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.TealTint).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Next receipt", style = MaterialTheme.typography.bodyMedium, color = Brand.TealLink, modifier = Modifier.weight(1f))
            Text(next, style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace), color = Brand.TealLink, modifier = Modifier.testTag("prefix_next"))
        }
    }
}

// ====================================================================== Late fee

private val FIXED_QUICK = listOf(200L, 500L, 1_000L, 1_500L)
private val PERCENT_QUICK = listOf("1", "2", "5")

@Composable
fun LateFeeSheet(settings: SettingsEntity, currentType: LateFeeType, onDismiss: () -> Unit, onSave: (enabled: Boolean, grace: Int, type: LateFeeType, value: String) -> Unit) {
    val savedValue = if (currentType == LateFeeType.FIXED) Money.toInputText(settings.lateFeeValue) else Percent.label(settings.lateFeeValue.toInt()).removeSuffix("%")
    var enabled by rememberSaveable { mutableStateOf(settings.lateFeeEnabled) }
    var grace by rememberSaveable { mutableStateOf(settings.lateFeeGraceDays.coerceIn(LateFeeExample.MIN_GRACE, LateFeeExample.MAX_GRACE)) }
    var type by rememberSaveable { mutableStateOf(currentType) }
    var value by rememberSaveable { mutableStateOf(if (settings.lateFeeEnabled) savedValue else "500") }

    val parsed: Long? = when (type) {
        LateFeeType.FIXED -> Money.parseRupees(value)?.takeIf { it > 0 }
        LateFeeType.PERCENT -> Percent.parse(value)?.toLong()
    }
    val problems = if (enabled && parsed == null) 1 else 0
    val changes = if (!enabled && !settings.lateFeeEnabled) 0 else SaveBarState.changed(
        settings.lateFeeEnabled.toString() to enabled.toString(),
        settings.lateFeeGraceDays.toString() to grace.toString(),
        currentType.name to type.name,
        (if (settings.lateFeeEnabled) savedValue else "") to (if (enabled) value else ""),
    )
    AppSheet(
        onDismiss = onDismiss, title = "Late fee", subtitle = "Added once per unpaid month, from now on only. Never on old dues.",
        saveBar = SaveBarState(changes, problems), onSave = { onSave(enabled, grace, type, value) }, testTag = "late_fee_sheet",
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brand.Background).clickable { enabled = !enabled }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Charge a late fee", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text(if (enabled) "On" else "Off — no fees are added", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            AppSwitch(enabled, { enabled = it }, "Charge a late fee", Modifier.testTag("late_fee_switch"))
        }
        if (enabled) {
            SegmentedChoice(listOf("Fixed amount", "% of rent"), LateFeeType.entries.indexOf(type), "fee_type") {
                val t = LateFeeType.entries[it]
                if (t != type) { type = t; value = if (t == LateFeeType.FIXED) "500" else "2" }
            }
            if (type == LateFeeType.FIXED) {
                MoneyField(value, { value = it }, "Late fee", suffix = "per month", testTag = "late_fee_value")
                QuickChips(FIXED_QUICK.map { Money.format(Money.rupees(it)) }, Money.parseRupees(value)?.let { Money.format(it) }, { value = Money.toInputText(Money.parseRupees(it) ?: 0) }, tagPrefix = "fee_quick")
            } else {
                TextInput(
                    value, { value = it.filter { c -> c.isDigit() || c == '.' }.take(5) }, "Late fee", keyboardType = KeyboardType.Decimal,
                    suffix = "% of rent", testTag = "late_fee_value", placeholder = "2",
                    helper = parsed?.let { "${Money.format(com.tenura.app.domain.LateFees.feeFor(com.tenura.app.domain.LateFeePolicy(true, grace, type, it, YearMonth.now()), SAMPLE_RENT))} on ${Money.format(SAMPLE_RENT)} rent" },
                )
                QuickChips(PERCENT_QUICK.map { "$it%" }, value.takeIf { it.isNotBlank() }?.let { "$it%" }, { value = it.removeSuffix("%") }, tagPrefix = "fee_quick")
            }
            FieldLabel("Grace period")
            StepperField(grace, { grace = it }, LateFeeExample.MIN_GRACE..LateFeeExample.MAX_GRACE, { if (it == 1) "day after the due date" else "days after the due date" }, testTag = "grace")
            if (parsed != null) LateFeeTimeline(LateFeeExample.of(YearMonth.now(), 5, grace, type, parsed, SAMPLE_RENT))
            Text("You can waive any late fee from the tenant's statement.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

private val SAMPLE_RENT = Money.rupees(18_500)

/** "5 Dec rent due → 6–10 Dec grace → 11 Dec +₹500 if unpaid". */
@Composable
fun LateFeeTimeline(e: LateFeeExample) {
    val day = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    val dayOnly = DateTimeFormatter.ofPattern("d", Locale.ENGLISH)
    Column(
        Modifier.fillMaxWidth().premiumShadow(RoundedCornerShape(18.dp), 4.dp).clip(RoundedCornerShape(18.dp)).background(Brand.Card).padding(14.dp)
            .testTag("late_fee_example"),
    ) {
        Kicker("How it works · " + e.dueDate.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH))
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(Brand.Teal); Box(Modifier.weight(1f).height(3.dp).background(Brand.Teal))
            Dot(Brand.Brass); Box(Modifier.weight(1f).height(3.dp).background(Brand.DangerText.copy(alpha = 0.5f)))
            Dot(Brand.DangerText)
        }
        Spacer(Modifier.height(8.dp))
        Row {
            TimelineLabel(e.dueDate.format(day), "Rent due", TextAlign.Start, Modifier.weight(1f))
            val graceLabel = when {
                e.graceEnd == e.dueDate -> "No grace"
                e.graceEnd.month == e.dueDate.month -> e.dueDate.plusDays(1).format(dayOnly) + "–" + e.graceEnd.format(day)
                else -> e.dueDate.plusDays(1).format(day) + " – " + e.graceEnd.format(day)
            }
            TimelineLabel(graceLabel, "Grace, no fee", TextAlign.Center, Modifier.weight(1f))
            TimelineLabel(e.feeDate.format(day), "+${Money.format(e.fee)} if unpaid", TextAlign.End, Modifier.weight(1f), danger = true)
        }
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(color))

@Composable
private fun TimelineLabel(top: String, bottom: String, align: TextAlign, modifier: Modifier, danger: Boolean = false) {
    Column(modifier) {
        Text(top, style = MaterialTheme.typography.labelLarge, color = if (danger) Brand.DangerText else Brand.Ink, textAlign = align, modifier = Modifier.fillMaxWidth())
        Text(bottom, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, textAlign = align, modifier = Modifier.fillMaxWidth())
    }
}

/** Two or three equal options in a grey track; the chosen one is a white pill. */
@Composable
internal fun SegmentedChoice(options: List<String>, selected: Int, tagPrefix: String, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Segment).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(fontAwareHeight(42.dp)).clip(RoundedCornerShape(11.dp)).background(if (on) Brand.Card else Color.Transparent)
                    .clickable { onSelect(i) }.testTag("${tagPrefix}_$i"),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Brand.TealLink else Brand.Muted, maxLines = 1)
            }
        }
    }
}

// ====================================================================== Meter rates

@Composable
fun MeterRatesSheet(settings: SettingsEntity, onDismiss: () -> Unit, onSave: (electricity: String, water: String) -> Unit) {
    val savedE = Money.toInputText(settings.electricityRatePaise)
    val savedW = Money.toInputText(settings.waterRatePaise)
    var electricity by rememberSaveable { mutableStateOf(savedE) }
    var water by rememberSaveable { mutableStateOf(savedW) }
    val problems = listOf(electricity, water).count { it.isNotBlank() && Money.parseRupees(it) == null }
    AppSheet(
        onDismiss = onDismiss, title = "Meter rates", subtitle = "Filled in for you on every meter bill. You can change it per bill.",
        saveBar = SaveBarState(SaveBarState.changed(savedE to electricity, savedW to water), problems, "Save rates"),
        onSave = { onSave(electricity, water) }, testTag = "meter_sheet",
    ) {
        MoneyField(electricity, { electricity = it }, "Electricity", suffix = "per kWh", testTag = "rate_electricity")
        MoneyField(water, { water = it }, "Water", suffix = "per kL", imeAction = ImeAction.Done, testTag = "rate_water")
        val example = Money.parseRupees(electricity)?.let { MeterExample.line(it) }
        if (example != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.TealTint)
                    .padding(horizontal = 14.dp, vertical = 12.dp).testTag("meter_example"),
            ) {
                Text("Example: $example", style = MaterialTheme.typography.bodyMedium, color = Brand.TealLink)
            }
        }
    }
}
