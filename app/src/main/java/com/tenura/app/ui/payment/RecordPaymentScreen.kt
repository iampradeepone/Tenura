package com.tenura.app.ui.payment

import com.tenura.app.domain.PaymentValidator
import com.tenura.app.ui.components.formFields
import com.tenura.app.ui.components.isTypingInShortWindow
import com.tenura.app.ui.components.scrollWhenCramped
import com.tenura.app.ui.components.FormErrorBanner
import com.tenura.app.ui.components.EmptyArt
import com.tenura.app.ui.components.EmptyState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalClipboardManager
import com.tenura.app.ui.components.AppIcons
import com.tenura.app.ui.components.SuggestChip
import com.tenura.app.ui.components.SuggestionRow
import com.tenura.app.domain.SmartSuggest
import com.tenura.app.ui.components.AppSwitch
import androidx.compose.ui.text.input.ImeAction
import com.tenura.app.domain.InputFormat
import com.tenura.app.ui.components.AmountTransformation
import com.tenura.app.ui.components.premiumShadow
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Periods
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.Avatar
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.ChoiceDialog
import com.tenura.app.ui.components.DatePickerPopup
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.components.rememberDiscardGuard
import com.tenura.app.ui.components.tapToToggle
import com.tenura.app.ui.theme.AppFont
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.tenura.app.ui.theme.Brand
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun RecordPaymentScreen(
    onBack: () -> Unit,
    onSaved: (paymentId: Long, shareReceipt: Boolean) -> Unit,
    onAddTenant: () -> Unit = {},
    viewModel: RecordPaymentViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saved by viewModel.savedPayment.collectAsStateWithLifecycle()
    val warning by viewModel.warning.collectAsStateWithLifecycle()
    LaunchedEffect(saved) { saved?.let { (id, share) -> onSaved(id, share) } }

    RecordPaymentForm(
        state = state,
        onBack = onBack,
        onAddTenant = onAddTenant,
        actions = PaymentFormActions(
            selectLease = viewModel::selectLease,
            setAmount = viewModel::setAmount,
            setMode = viewModel::setMode,
            setReference = viewModel::setReference,
            setDate = viewModel::setDate,
            setNote = viewModel::setNote,
            setForPeriod = viewModel::setForPeriod,
            setShareReceipt = viewModel::setShareReceipt,
            save = viewModel::save,
        ),
    )
    DuplicatePaymentDialog(warning, viewModel::dismissWarning)
}

data class PaymentFormActions(
    val selectLease: (Long) -> Unit = {},
    val setAmount: (String) -> Unit = {},
    val setMode: (PaymentMode) -> Unit = {},
    val setReference: (String) -> Unit = {},
    val setDate: (LocalDate) -> Unit = {},
    val setNote: (String) -> Unit = {},
    val setForPeriod: (YearMonth) -> Unit = {},
    val setShareReceipt: (Boolean) -> Unit = {},
    val save: () -> Unit = {},
)

/** Stateless form, used by the screen and by UI tests. */
@Composable
fun RecordPaymentForm(state: PaymentUiState, onBack: () -> Unit, actions: PaymentFormActions, onAddTenant: () -> Unit = {}) {
    val form = state.form
    val lease = state.lease
    val leave = rememberDiscardGuard(state.changed, onBack)
    var choosingTenant by remember { mutableStateOf(false) }
    // Opened from the + button with nobody chosen yet: show the list straight away (once), it's the first question.
    var autoAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.loading, lease, state.choices.size) {
        if (!autoAsked && !state.loading && lease == null && state.choices.isNotEmpty()) { autoAsked = true; choosingTenant = true }
    }
    val clipboard = LocalClipboardManager.current
    var pasteMiss by remember(form.mode) { mutableStateOf(false) }
    var choosingMonth by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }

    val cramped = isTypingInShortWindow()
    Column(Modifier.fillMaxSize().background(Brand.Background).statusBarsPadding().imePadding().scrollWhenCramped(cramped)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Record payment", style = MaterialTheme.typography.titleLarge)
        }

        // Nobody to take money from yet: no form, just the way forward.
        if (!state.loading && lease == null && state.choices.isEmpty()) {
            EmptyState(
                "No tenants yet", "Add a tenant first; then their payments can be recorded here.",
                "Add tenant", onAddTenant, Modifier.testTag("payment_empty"), art = EmptyArt.PAYMENT,
            )
            return@Column
        }
        Column(
            (if (cramped) Modifier else Modifier.weight(1f)).formFields(cramped).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Tenant
            AppCard(Modifier.fillMaxWidth().testTag("tenant_picker"), padding = 14.dp, onClick = { choosingTenant = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (lease != null) {
                        Avatar(lease.tenant.name, background = Brand.Brass, foreground = Brand.TealDeep)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(lease.tenant.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                lease.unit.label + " · due " + Money.format(lease.status.outstanding),
                                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                            )
                        }
                    } else {
                        Column(Modifier.weight(1f)) {
                            Text("Who paid?", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (state.choices.isEmpty()) "Add a tenant first from the Tenants tab" else "Tap to choose the tenant",
                                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                            )
                        }
                    }
                    Text("Change", color = Brand.TealLink, style = MaterialTheme.typography.labelMedium)
                }
            }

            // Amount
            Column(Modifier.fillMaxWidth().premiumShadow(RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Brand.Teal).padding(18.dp)) {
                Text("Amount received", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("₹", color = Brand.Brass, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(
                        value = form.amountText,
                        onValueChange = { new -> actions.setAmount(InputFormat.sanitizeAmount(new)) },
                        visualTransformation = AmountTransformation,
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, fontFamily = AppFont),
                        cursorBrush = SolidColor(Brand.Brass),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Amount received, in rupees" }.testTag("amount_input"),
                    )
                }
                if (lease != null && state.outstanding > 0) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Full " + Money.format(state.outstanding), state.amount == state.outstanding,
                            { actions.setAmount(Money.toInputText(state.outstanding)) }, onDark = true, modifier = Modifier.testTag("quick_full"))
                        val half = state.outstanding / 2
                        Chip("Half " + Money.format(half), state.amount == half && half > 0,
                            { actions.setAmount(Money.toInputText(half)) }, onDark = true, modifier = Modifier.testTag("quick_half"))
                        Chip("Clear", false, { actions.setAmount("") }, onDark = true)
                    }
                }
                if (Money.isTooLarge(form.amountText)) {
                    Text(PaymentValidator.AMOUNT_TOO_LARGE, color = Color(0xFFFFB48F), style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 12.dp).testTag("amount_too_large"))
                } else if (lease != null) {
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Text("Balance after this", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        val after = state.balanceAfter
                        Text(
                            when {
                                after > 0 -> Money.format(after) + " pending"
                                after < 0 -> Money.format(-after) + " advance"
                                else -> "₹0 · fully paid"
                            },
                            color = if (after > 0) Color(0xFFFFB48F) else Color(0xFF7FE0AE),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.testTag("balance_after"),
                        )
                    }
                }
            }

            // Mode
            Text("Payment mode", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMode.selectable.forEach { mode ->
                    Chip(mode.label, form.mode == mode, { actions.setMode(mode) }, modifier = Modifier.testTag("mode_${mode.name}"))
                }
            }
            if (form.mode.needsReference) {
                TextInput(
                    value = form.reference, onValueChange = actions.setReference,
                    label = when (form.mode) {
                        PaymentMode.UPI -> "UPI reference no. (optional)"
                        PaymentMode.BANK -> "Transaction ID (optional)"
                        else -> "Cheque no. & bank"
                    },
                    testTag = "reference_input",
                )
                // Paste from a bank SMS or UPI app: picks out just the reference number. Reads the clipboard only on tap.
                if (form.reference.isBlank() && form.mode != PaymentMode.CHEQUE) {
                    SuggestionRow(Modifier.testTag("paste_reference")) {
                        SuggestChip(if (pasteMiss) "No reference in copied text" else "Paste from SMS / UPI app", {
                            val found = SmartSuggest.extractReference(clipboard.getText()?.text, form.mode)
                            if (found != null) { pasteMiss = false; actions.setReference(found) } else pasteMiss = true
                        }, icon = AppIcons.Paste)
                    }
                }
            }
            Text("Received on", style = MaterialTheme.typography.titleSmall)
            val today = LocalDate.now()
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("Today", form.paidOn == today, { actions.setDate(today) }, modifier = Modifier.testTag("date_today"))
                Chip("Yesterday", form.paidOn == today.minusDays(1), { actions.setDate(today.minusDays(1)) })
                val other = form.paidOn != today && form.paidOn != today.minusDays(1)
                Chip(if (other) Periods.dateLabel(form.paidOn) else "Other date…", other, { pickingDate = true })
            }
            if (pickingDate) {
                DatePickerPopup(form.paidOn, onPick = { actions.setDate(it); pickingDate = false }, onDismiss = { pickingDate = false })
            }
            AppCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = { choosingMonth = true }) {
                Row {
                    Text("For month", color = Brand.Muted, modifier = Modifier.weight(1f))
                    Text(form.forPeriod?.let { Periods.label(it) } ?: "Choose", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
                }
            }
            TextInput(form.note, actions.setNote, "Note (optional)", placeholder = "Paid by his brother", imeAction = ImeAction.Done)
            Row(Modifier.tapToToggle { actions.setShareReceipt(!form.shareReceipt) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Share receipt after saving", style = MaterialTheme.typography.titleSmall)
                    Text("Opens WhatsApp / share sheet with the PDF", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                AppSwitch(form.shareReceipt, actions.setShareReceipt, "Share receipt after saving", Modifier.testTag("share_switch"))
            }
            form.error?.let {
                FormErrorBanner(it, Modifier.testTag("payment_error"))
            }
            Spacer(Modifier.height(8.dp))
        }

        PrimaryButton(
            text = if (form.saving) "Saving…" else if (state.amount == 0L) "Save payment" else "Save · " + Money.format(state.amount),
            onClick = actions.save,
            enabled = !form.saving,
            modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("save_payment"),
        )
    }

    if (choosingTenant) {
        ChoiceDialog(
            title = "Who paid?",
            options = state.choices,
            label = { it.tenant.name },
            sublabel = { it.unitLabel + " · due " + Money.format(it.status.outstanding) },
            onPick = { actions.selectLease(it.lease.id); choosingTenant = false },
            onDismiss = { choosingTenant = false },
        )
    }
    if (choosingMonth) {
        val now = YearMonth.now()
        ChoiceDialog(
            title = "Payment is for",
            // Newest first, with next month (or a later one already chosen) for advances.
            options = generateSequence(maxOf(now.plusMonths(1), form.forPeriod ?: now)) { it.minusMonths(1) }.takeWhile { it > now.minusMonths(12) }.toList(),
            label = { Periods.label(it) },
            onPick = { actions.setForPeriod(it); choosingMonth = false },
            onDismiss = { choosingMonth = false },
        )
    }
}
