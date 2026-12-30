package com.tenura.app.ui.settlement

import com.tenura.app.ui.dashboard.rememberSkylinePhase
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.FormErrorBanner
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.receipt.PdfPreview
import com.tenura.app.receipt.LocalPdfPreview
import com.tenura.app.ui.components.ScrimScrollColumn
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.DepositSettlement
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Periods
import com.tenura.app.receipt.ReportFiles
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.ConfirmDialog
import com.tenura.app.ui.components.DateField
import com.tenura.app.ui.components.InfoRow
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.SectionCard
import com.tenura.app.ui.components.TealHeader
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettlementActions(
    val onBack: () -> Unit = {},
    val onChange: ((SettlementForm) -> SettlementForm) -> Unit = {},
    val onAddDeduction: (String) -> Unit = {},
    val onSetDeduction: (Int, DeductionRow) -> Unit = { _, _ -> },
    val onRemoveDeduction: (Int) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onDone: () -> Unit = {},
)

@Composable
fun SettlementScreen(onBack: () -> Unit, onDone: () -> Unit, viewModel: SettlementViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }
    val preview = LocalPdfPreview.current

    SettlementContent(
        state = state,
        actions = SettlementActions(
            onBack = onBack,
            onChange = viewModel::update,
            onAddDeduction = { viewModel.addDeduction(it) },
            onSetDeduction = viewModel::setDeduction,
            onRemoveDeduction = viewModel::removeDeduction,
            onConfirm = { confirming = true },
            onShare = {
                scope.launch {
                    val data = viewModel.statementData() ?: return@launch
                    try {
                        val file = withContext(Dispatchers.IO) { ReportFiles.settlement(context, data) }
                        preview(context, PdfPreview(file, data.depositLabel + " settlement", com.tenura.app.domain.ShareMessages.document(data.depositLabel + " settlement", data.tenantName, data.unitLabel, data.businessName)))
                    } catch (e: Exception) {
                        UndoCenter.say("Couldn't create the statement")
                    }
                }
            },
            onDone = onDone,
        ),
    )

    if (confirming) {
        val p = state.preview
        val held = heldLabel(state.lease)
        ConfirmDialog(
            title = "Confirm move-out?",
            message = "${state.lease?.unit?.label ?: "The unit"} becomes vacant and the $held is settled" +
                (if (p == null) "." else if (p.stillOwed > 0) ": the tenant still owes ${Money.format(p.stillOwed)}." else ": refund ${Money.format(p.refund)}.") +
                " This can't be undone.",
            confirmLabel = "Confirm",
            onConfirm = { confirming = false; viewModel.confirm() },
            onDismiss = { confirming = false },
        )
    }
}

/** What the owner is holding: the deposit of a rental, or the lease amount of a lease. */
private fun heldLabel(lease: com.tenura.app.domain.LeaseView?): String = if (lease?.lease?.isLease == true) "lease amount" else "deposit"

@Composable
fun SettlementContent(state: SettlementUiState, actions: SettlementActions) {
    val lease = state.lease
    val p = state.preview
    ScrimScrollColumn(Modifier.fillMaxSize().background(Brand.Background), imePadding = true, clockPhase = rememberSkylinePhase()) {
        TealHeader(bottomPadding = 22.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Text(if (lease?.lease?.isLease == true) "Move out & return lease amount" else "Move out & settle deposit",
                    color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (lease != null) {
                Spacer(Modifier.height(14.dp))
                Text(lease.tenant.name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                Text(lease.unitLabel, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (lease != null && p != null) {
            if (state.done) DoneCard(lease, actions) else SettlementFormSection(state, lease, p, actions)
        }
    }
}

@Composable
private fun DoneCard(lease: com.tenura.app.domain.LeaseView, actions: SettlementActions) {
        Column(Modifier.padding(16.dp)) {
            run {
                AppCard(Modifier.fillMaxWidth().testTag("settlement_done")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Brand.SuccessText, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(if (lease.lease.isLease) "Lease amount settled" else "Deposit settled", style = MaterialTheme.typography.titleLarge, color = Brand.Ink)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${lease.unit.label} is now vacant. Share the statement with ${lease.tenant.name.substringBefore(" ")} so both of you have a record.",
                        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                    )
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("Share settlement statement", actions.onShare, Modifier.fillMaxWidth().testTag("share_settlement"))
                    LinkButton("Done", actions.onDone, Modifier.fillMaxWidth())
                }
            }
        }
}

@Composable
private fun SettlementFormSection(
    state: SettlementUiState,
    lease: com.tenura.app.domain.LeaseView,
    p: com.tenura.app.domain.SettlementResult,
    actions: SettlementActions,
) {
        val f = state.form
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionCard("Move-out") {
                DateField("Moved out on", f.movedOutOn, { d -> actions.onChange { it.copy(movedOutOn = d) } })
                Text(
                    "Rent is billed up to ${Periods.label(java.time.YearMonth.from(f.movedOutOn))}. Months after that are removed.",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }

            SectionCard("Deductions from ${heldLabel(lease)}", subtitle = "Painting, repairs, cleaning, final bills …") {
                f.deductions.forEachIndexed { i, row ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextInput(row.label, { v -> actions.onSetDeduction(i, row.copy(label = v)) }, "For", modifier = Modifier.weight(1.3f),
                            capitalization = KeyboardCapitalization.Sentences, testTag = "deduction_label_$i")
                        Spacer(Modifier.width(8.dp))
                        MoneyField(row.amount, { v -> actions.onSetDeduction(i, row.copy(amount = v)) }, "Amount", modifier = Modifier.weight(1f),
                            testTag = "deduction_amount_$i")
                        IconButton(onClick = { actions.onRemoveDeduction(i) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove deduction", tint = Brand.Muted)
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DepositSettlement.commonDeductions.forEach { label ->
                        Chip("+ $label", false, { actions.onAddDeduction(label) }, modifier = Modifier.testTag("quick_$label"))
                    }
                    Chip("+ Other", false, { actions.onAddDeduction("") })
                }
            }

            // ---- result
            AppCard(Modifier.fillMaxWidth().testTag("settlement_preview")) {
                InfoRow(lease.lease.type.depositLabel, Money.format(p.deposit))
                if (p.dues > 0) InfoRow(if (lease.lease.isLease) "Unpaid maintenance & charges" else "Unpaid rent & charges", "− " + Money.format(p.dues), valueColor = Brand.DangerText)
                if (p.advance > 0) InfoRow("Advance paid by tenant", "+ " + Money.format(p.advance), valueColor = Brand.SuccessText)
                if (p.deductions > 0) InfoRow("Deductions", "− " + Money.format(p.deductions), valueColor = Brand.DangerText)
                HorizontalDivider(color = Brand.Line, modifier = Modifier.padding(vertical = 6.dp))
                val owes = p.stillOwed > 0
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (owes) Brand.DangerTint else Brand.SuccessTint).padding(14.dp),
                ) {
                    Column {
                        Text(if (owes) "Tenant still owes" else "Refund to tenant", style = MaterialTheme.typography.labelLarge,
                            color = if (owes) Brand.DangerText else Brand.SuccessText)
                        Text(Money.format(if (owes) p.stillOwed else p.refund), style = MaterialTheme.typography.headlineMedium,
                            color = if (owes) Brand.DangerText else Brand.SuccessText, modifier = Modifier.testTag("settlement_outcome"))
                        if (p.adjusted > 0) {
                            Text("${Money.format(p.adjusted)} recovered from the ${heldLabel(lease)} (a receipt is issued)",
                                style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                    }
                }
            }

            AnimatedVisibility(p.refund > 0) {
                SectionCard("Refund paid by") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMode.selectable.forEach { m -> Chip(m.label, f.refundMode == m, { actions.onChange { it.copy(refundMode = m) } }) }
                    }
                    if (f.refundMode.needsReference) {
                        TextInput(f.reference, { v -> actions.onChange { it.copy(reference = v) } }, "Reference (optional)")
                    }
                }
            }
            TextInput(f.note, { v -> actions.onChange { it.copy(note = v) } }, "Note on the statement (optional)", imeAction = ImeAction.Done)

            state.error?.let { FormErrorBanner(it, Modifier.testTag("settlement_error")) }
            PrimaryButton(
                if (state.saving) "Saving…" else "Confirm move-out", actions.onConfirm,
                Modifier.fillMaxWidth().testTag("confirm_settlement"), enabled = !state.saving,
                containerColor = Color(0xFFB63E14),
            )
            SecondaryButton("Cancel", actions.onBack, Modifier.fillMaxWidth())
        }
}
