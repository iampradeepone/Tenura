package com.tenura.app.ui.payment

import com.tenura.app.domain.SmartSuggest
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.DuplicatePaymentReference
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.LeaseView
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.PaymentValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class PaymentForm(
    val leaseId: Long? = null,
    val amountText: String = "",
    val mode: PaymentMode = PaymentMode.UPI,
    val reference: String = "",
    val paidOn: LocalDate = LocalDate.now(),
    val note: String = "",
    val forPeriod: YearMonth? = null,
    val shareReceipt: Boolean = true,
    val error: String? = null,
    val saving: Boolean = false,
)

/** Compares what the owner can type; choosing the tenant or the share switch alone is nothing to lose. */
internal fun PaymentForm.hasEditsSince(start: PaymentForm): Boolean =
    copy(leaseId = start.leaseId, shareReceipt = start.shareReceipt, error = start.error, saving = start.saving) != start

data class PaymentUiState(
    val loading: Boolean = true,
    val form: PaymentForm = PaymentForm(),
    val lease: LeaseView? = null,
    val choices: List<LeaseView> = emptyList(),
    /** Something differs from what the app filled in, so leaving should ask first. */
    val changed: Boolean = false,
) {
    val amount: Long get() = Money.parseRupees(form.amountText) ?: 0L
    val outstanding: Long get() = lease?.status?.outstanding ?: 0L
    /** Positive = still pending after this payment, negative = advance. */
    val balanceAfter: Long get() = outstanding - amount
}

class RecordPaymentViewModel(savedStateHandle: SavedStateHandle, private val repository: RentRepository) : ViewModel() {

    private val form = MutableStateFlow(PaymentForm(leaseId = savedStateHandle.get<Long>("leaseId")?.takeIf { it > 0 }))
    private var prefilledFor: Long? = null
    private var prefilled = form.value

    private val _savedPayment = MutableStateFlow<Pair<Long, Boolean>?>(null)
    /** (paymentId, share receipt) once saved. */
    val savedPayment: StateFlow<Pair<Long, Boolean>?> = _savedPayment.asStateFlow()
    private val _warning = MutableStateFlow<PaymentWarning?>(null)
    val warning: StateFlow<PaymentWarning?> = _warning.asStateFlow()
    fun dismissWarning() { _warning.value = null }

    val state: StateFlow<PaymentUiState> = combine(repository.portfolio, form) { portfolio, f ->
        val lease = f.leaseId?.let { portfolio.leases[it] }
        if (lease != null && prefilledFor != lease.lease.id) {
            prefilledFor = lease.lease.id
            prefill(lease)
        }
        PaymentUiState(
            loading = false,
            form = f,
            lease = lease,
            changed = f.hasEditsSince(prefilled),
            choices = portfolio.activeLeases.sortedWith(compareByDescending<LeaseView> { it.status.outstanding }.thenBy { it.tenant.name }),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PaymentUiState())

    private fun prefill(lease: LeaseView) {
        val suggested = if (lease.status.outstanding > 0) lease.status.outstanding else lease.lease.monthlyTotal
        form.update {
            it.copy(
                amountText = Money.toInputText(suggested),
                forPeriod = lease.nextPaymentPeriod(LocalDate.now()),
                // The way this tenant usually pays, learned from their past payments.
                mode = SmartSuggest.usualMode(lease.payments),
                reference = "",
                error = null,
            )
        }
        prefilled = form.value
    }

    fun selectLease(id: Long) = form.update { it.copy(leaseId = id) }
    fun setAmount(text: String) = form.update { it.copy(amountText = text, error = null) }
    fun setMode(mode: PaymentMode) = form.update { it.copy(mode = mode, error = null) }
    fun setReference(text: String) = form.update { it.copy(reference = text, error = null) }
    fun setDate(date: LocalDate) = form.update { it.copy(paidOn = date, error = null) }
    fun setNote(text: String) = form.update { it.copy(note = text) }
    fun setForPeriod(period: YearMonth) = form.update { it.copy(forPeriod = period) }
    fun setShareReceipt(value: Boolean) = form.update { it.copy(shareReceipt = value) }

    fun save() = save(null)

    private fun save(confirmedDuplicateId: Long?) {
        val f = form.value
        if (f.saving) return
        dismissWarning()
        val leaseId = f.leaseId ?: run { form.update { it.copy(error = "Choose the tenant who paid") }; return }
        when (val result = PaymentValidator.validate(f.amountText, f.mode, f.reference, f.paidOn, LocalDate.now())) {
            is PaymentValidator.Result.Error -> form.update { it.copy(error = result.message) }
            is PaymentValidator.Result.Ok -> {
                form.update { it.copy(saving = true, error = null) }
                viewModelScope.launch {
                    try {
                        val payment = repository.recordPayment(leaseId, result.amount, f.paidOn, f.mode, f.reference, f.note, f.forPeriod, confirmedDuplicateId, askIfRepeated = true)
                        _savedPayment.value = payment.id to f.shareReceipt
                    } catch (e: DuplicatePaymentReference) {
                        form.update { it.copy(saving = false) }
                        _warning.value = PaymentWarning(e.payment, e.sameReference) { save(e.payment.id) }
                    } catch (e: RentException) {
                        form.update { it.copy(saving = false, error = e.message) }
                    }
                }
            }
        }
    }
}
