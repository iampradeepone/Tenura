package com.tenura.app.ui.settlement

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.DepositSettlement
import com.tenura.app.domain.LeaseView
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.SettlementResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class DeductionRow(val label: String = "", val amount: String = "")

data class SettlementForm(
    val movedOutOn: LocalDate = LocalDate.now(),
    val deductions: List<DeductionRow> = emptyList(),
    val refundMode: PaymentMode = PaymentMode.UPI,
    val reference: String = "",
    val note: String = "",
)

data class SettlementUiState(
    val loading: Boolean = true,
    val lease: LeaseView? = null,
    val form: SettlementForm = SettlementForm(),
    /** Balance on the move-out date: positive = owes, negative = advance. */
    val balance: Long = 0,
    val preview: SettlementResult? = null,
    val error: String? = null,
    val saving: Boolean = false,
    val done: Boolean = false,
)

class SettlementViewModel(savedStateHandle: SavedStateHandle, private val repository: RentRepository) : ViewModel() {

    private val leaseId: Long = checkNotNull(savedStateHandle.get<Long>("leaseId"))
    private val form = MutableStateFlow(SettlementForm())
    private val status = MutableStateFlow(Triple<String?, Boolean, Boolean>(null, false, false)) // error, saving, done

    val state: StateFlow<SettlementUiState> = combine(repository.portfolio, form, status) { portfolio, f, (error, saving, done) ->
        val lease = portfolio.leases[leaseId]
        val balance = lease?.let { balanceOn(it, f.movedOutOn) } ?: 0L
        val parsed = DepositSettlement.parse(f.deductions.map { it.label to it.amount })
        val preview = lease?.let {
            val deductions = (parsed as? DepositSettlement.Parsed.Ok)?.deductions.orEmpty()
            DepositSettlement.compute(it.lease.deposit, balance, deductions)
        }
        SettlementUiState(false, lease, f, balance, preview, error, saving, done)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettlementUiState())

    fun update(transform: (SettlementForm) -> SettlementForm) {
        form.update(transform)
        status.update { it.copy(first = null) }
    }

    fun addDeduction(label: String = "") = update { it.copy(deductions = it.deductions + DeductionRow(label)) }
    fun removeDeduction(index: Int) = update { it.copy(deductions = it.deductions.filterIndexed { i, _ -> i != index }) }
    fun setDeduction(index: Int, row: DeductionRow) = update { f -> f.copy(deductions = f.deductions.mapIndexed { i, r -> if (i == index) row else r }) }

    fun confirm() {
        val f = form.value
        if (status.value.second) return
        val deductions = when (val p = DepositSettlement.parse(f.deductions.map { it.label to it.amount })) {
            is DepositSettlement.Parsed.Error -> { status.value = Triple(p.message, false, false); return }
            is DepositSettlement.Parsed.Ok -> p.deductions
        }
        status.value = Triple(null, true, false)
        viewModelScope.launch {
            try {
                repository.settleAndMoveOut(leaseId, f.movedOutOn, deductions, f.refundMode, f.reference, f.note)
                status.value = Triple(null, false, true)
            } catch (e: RentException) {
                status.value = Triple(e.message, false, false)
            }
        }
    }

    suspend fun statementData() = repository.settlementData(leaseId)

    companion object {
        /**
         * Balance as it will be after the move-out is recorded: months billed after the move-out month
         * (when move-out is recorded late) are removed, so they don't count.
         */
        fun balanceOn(lease: LeaseView, movedOutOn: LocalDate): Long {
            val last = YearMonth.from(movedOutOn)
            val removed = lease.charges.filter { it.period.isAfter(last) }.sumOf { it.total }
            return lease.allocation.outstanding - removed
        }
    }
}
