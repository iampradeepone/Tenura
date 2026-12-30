package com.tenura.app.ui.payment

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.DuplicatePaymentReference
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.LeaseView
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Periods
import com.tenura.app.domain.QuickPay
import com.tenura.app.domain.SmartSuggest
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.AppSwitch
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.QuickChips
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Who the one-tap "Got paid" is for, with the amount and payment mode already worked out. */
data class QuickPayTarget(
    val leaseId: Long,
    val tenantName: String,
    val unitLabel: String,
    val amount: Long,
    val usualMode: PaymentMode,
) {
    companion object {
        fun of(lease: LeaseView, today: LocalDate = LocalDate.now()): QuickPayTarget? {
            val monthly = lease.currentMonthly(today)
            if (!QuickPay.canQuickPay(lease.lease.isActive, lease.status, monthly)) return null
            return QuickPayTarget(
                lease.lease.id, lease.tenant.name, lease.unit.label,
                QuickPay.suggestedAmount(lease.status, monthly), SmartSuggest.usualMode(lease.payments),
            )
        }
    }
}

class QuickPayViewModel(private val repository: RentRepository) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _warning = MutableStateFlow<PaymentWarning?>(null)
    val warning: StateFlow<PaymentWarning?> = _warning.asStateFlow()
    fun dismissWarning() { _warning.value = null }
    fun clearError() { _error.value = null; dismissWarning() }

    /** Saves the payment (oldest dues first, like the full form) and hands back its id for the receipt. */
    fun record(target: QuickPayTarget, amountText: String, mode: PaymentMode, reference: String, onDone: (Long) -> Unit) =
        record(target, amountText, mode, reference, null, onDone)

    private fun record(target: QuickPayTarget, amountText: String, mode: PaymentMode, reference: String, confirmedDuplicateId: Long?, onDone: (Long) -> Unit) {
        val amount = Money.parseRupees(amountText)
        if (amount == null || amount <= 0) { _error.value = "Enter the amount received"; return }
        if (_busy.value) return
        clearError()
        _busy.value = true
        viewModelScope.launch {
            try {
                val today = LocalDate.now()
                // The receipt names the month it settles; several months go in its note.
                val months = repository.currentPortfolio().leases[target.leaseId]?.monthsSettledBy(amount, today)
                val oneMonth = months?.takeIf { it.first == it.second }?.first
                val note = if (months != null && oneMonth == null) "For " + Periods.rangeLabel(months.first, months.second) else ""
                val payment = repository.recordPayment(target.leaseId, amount, today, mode, reference, note, oneMonth, confirmedDuplicateId, askIfRepeated = true)
                onDone(payment.id)
            } catch (e: DuplicatePaymentReference) {
                _warning.value = PaymentWarning(e.payment, e.sameReference) { record(target, amountText, mode, reference, e.payment.id, onDone) }
            } catch (e: RentException) {
                _error.value = e.message
            } finally {
                _busy.value = false
            }
        }
    }
}

/**
 * "Got paid": the whole balance and the tenant's usual payment mode are already filled in, so most payments are
 * one tap to open and one to save. Anything unusual (part payment, a past date, a note) uses the full form.
 */
@Composable
fun QuickPaySheet(
    target: QuickPayTarget,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onFullForm: () -> Unit,
    duplicateWarning: PaymentWarning? = null,
    onDismissWarning: () -> Unit = {},
    onConfirm: (amount: String, mode: PaymentMode, reference: String, shareReceipt: Boolean) -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf(Money.toInputText(target.amount)) }
    var mode by rememberSaveable { mutableStateOf(target.usualMode) }
    var reference by rememberSaveable { mutableStateOf("") }
    var share by rememberSaveable { mutableStateOf(true) }
    if (duplicateWarning != null) {
        DuplicatePaymentDialog(duplicateWarning, onDismissWarning)
        return
    }
    val parsed = Money.parseRupees(amount)
    AppSheet(
        onDismiss = onDismiss,
        dismissEnabled = !busy,
        title = QuickPay.question(target.tenantName, parsed ?: target.amount),
        subtitle = "${target.unitLabel} · received today, ${Periods.dateLabel(LocalDate.now())}",
        primaryLabel = if (busy) "Saving…" else "Save payment",
        onPrimary = { if (!busy) onConfirm(amount, mode, reference, share) },
        testTag = "quick_pay_sheet",
        unsaved = !busy && (reference.isNotBlank() || (parsed != null && parsed != target.amount)),
    ) {
        MoneyField(amount, { amount = it }, "Amount received", error = error, testTag = "quick_amount", showWords = true)
        QuickChips(
            PaymentMode.selectable.map { it.label }, mode.label,
            { label -> mode = PaymentMode.selectable.first { it.label == label } }, tagPrefix = "quick_mode",
        )
        if (mode.needsReference) {
            TextInput(
                reference, { reference = it }, if (mode == PaymentMode.CHEQUE) "Cheque number · optional" else "UTR / reference · optional",
                capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done, testTag = "quick_reference",
            )
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brand.Background).clickable { share = !share }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Share the receipt", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text("Opens the PDF preview after saving", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            AppSwitch(share, { share = it }, "Share the receipt", Modifier.testTag("quick_share"))
        }
        Text(
            "Part payment, another date or a note? Use the full form",
            style = MaterialTheme.typography.labelLarge, color = Brand.TealLink,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !busy, onClick = onFullForm).padding(vertical = 8.dp, horizontal = 4.dp).testTag("quick_full_form"),
        )
    }
}
