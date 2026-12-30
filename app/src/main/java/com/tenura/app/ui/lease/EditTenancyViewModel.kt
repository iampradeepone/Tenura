package com.tenura.app.ui.lease

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.InputFormat
import com.tenura.app.domain.LeaseView
import com.tenura.app.domain.Money
import com.tenura.app.domain.SmartSuggest
import com.tenura.app.domain.TenancyEditForm
import com.tenura.app.domain.TenancyField
import com.tenura.app.domain.TenancyValidator
import com.tenura.app.domain.VehicleDraft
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

data class EditTenancyUiState(
    val loading: Boolean = true,
    val lease: LeaseView? = null,
    val form: TenancyEditForm = TenancyEditForm(),
    val errors: Map<TenancyField, String> = emptyMap(),
    val saving: Boolean = false,
    val error: String? = null,
    /** Something differs from what is saved. */
    val changed: Boolean = false,
    val failedSaves: Int = 0,
    /** This month's billed rent, for "this month stays at ₹X". */
    val billedRentNow: Long = 0,
    val thisMonth: YearMonth = YearMonth.now(),
) {
    val active: Boolean get() = lease?.lease?.isActive == true
}

class EditTenancyViewModel(savedStateHandle: SavedStateHandle, private val repository: RentRepository) : ViewModel() {
    private val leaseId: Long = savedStateHandle.get<Long>("leaseId") ?: -1L
    private val form = MutableStateFlow<TenancyEditForm?>(null)
    private val extra = MutableStateFlow(Triple<Map<TenancyField, String>, Boolean, String?>(emptyMap(), false, null))

    private val failedSaves = MutableStateFlow(0)
    private var original: TenancyEditForm? = null

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    val state: StateFlow<EditTenancyUiState> = combine(repository.portfolio, form, extra, failedSaves) { portfolio, f, (errors, saving, error), failed ->
        val lease = portfolio.leases[leaseId]
        val month = YearMonth.from(portfolio.today)
        val current = f ?: lease?.let { formFrom(it, month) }?.also { original = it; form.value = it }
        EditTenancyUiState(
            loading = false, lease = lease, form = current ?: TenancyEditForm(), errors = errors, saving = saving, error = error,
            changed = f != null && f != original, failedSaves = failed,
            billedRentNow = lease?.lease?.rentFor(month) ?: 0, thisMonth = month,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditTenancyUiState())

    fun update(transform: (TenancyEditForm) -> TenancyEditForm) {
        form.update { it?.let(transform) }
        extra.update { Triple(emptyMap(), it.second, null) }
    }

    fun fillEmergencyFromContact(name: String, phone: String) = update {
        it.copy(details = it.details.copy(emergencyName = SmartSuggest.tidyName(name), emergencyPhone = InputFormat.sanitizePhone(phone)))
    }

    fun save() {
        val f = form.value ?: return
        val lease = state.value.lease ?: return
        if (extra.value.second) return
        when (val r = TenancyValidator.validate(f, lease.lease.startDate)) {
            is TenancyValidator.Result.Invalid -> {
                extra.value = Triple(r.errors, false, AddLeaseViewModel.fixMessage(r.errors.size))
                failedSaves.update { it + 1 }
            }
            is TenancyValidator.Result.Ok -> {
                extra.value = Triple(emptyMap(), true, null)
                viewModelScope.launch {
                    try {
                        repository.updateTenancy(leaseId, r.value)
                        _saved.value = true
                    } catch (e: RentException) {
                        extra.value = Triple(emptyMap(), false, e.message)
                    }
                }
            }
        }
    }

    companion object {
        fun formFrom(v: LeaseView, month: YearMonth): TenancyEditForm = TenancyEditForm(
            type = v.lease.type,
            name = v.tenant.name,
            phone = v.tenant.phone,
            idProof = v.tenant.idProof,
            details = v.tenant.details,
            rent = if (v.lease.isLease) "" else Money.toInputText(v.lease.rentFor(month)),
            maintenance = if (v.lease.maintenance > 0) Money.toInputText(v.lease.maintenance) else "",
            deposit = if (v.lease.deposit > 0) Money.toInputText(v.lease.deposit) else "",
            dueDay = v.lease.dueDay.toString(),
            endDate = v.lease.endDate,
            parking = if (v.lease.parking > 0) Money.toInputText(v.lease.parking) else "",
            vehicles = v.vehicles.map { VehicleDraft(it.type, it.number, it.slot) },
        )

        /** When a change to money takes effect: the month after this one (this month is already billed). */
        fun effectiveFrom(today: LocalDate): YearMonth = YearMonth.from(today).plusMonths(1)
    }
}
