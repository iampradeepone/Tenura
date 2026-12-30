package com.tenura.app.ui.lease

import com.tenura.app.domain.TenancyType
import com.tenura.app.domain.InputFormat
import com.tenura.app.domain.SmartSuggest
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.LeaseField
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.LeaseValidator
import com.tenura.app.domain.UnitView
import com.tenura.app.domain.ValidationResult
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

data class AddLeaseUiState(
    val loading: Boolean = true,
    val form: LeaseForm = LeaseForm(),
    val errors: Map<LeaseField, String> = emptyMap(),
    val vacantUnits: List<UnitView> = emptyList(),
    val hasAnyUnits: Boolean = false,
    val saving: Boolean = false,
    val generalError: String? = null,
    /** Goes up each time Save finds a problem, so the form can scroll to it again. */
    val failedSaves: Int = 0,
    /** What the owner's other leases suggest for the chosen unit (rent, maintenance, due day, deposit). */
    val defaults: SmartSuggest.LeaseDefaults? = null,
) {
    val selectedUnit: UnitView? get() = vacantUnits.firstOrNull { it.unit.id == form.unitId }
}

class AddLeaseViewModel(savedStateHandle: SavedStateHandle, private val repository: RentRepository) : ViewModel() {

    private val today = LocalDate.now()

    private val form = MutableStateFlow(
        LeaseForm(
            unitId = savedStateHandle.get<Long>("unitId")?.takeIf { it > 0 },
            startDate = today,
            endDate = LeaseValidator.defaultEndDate(today),
            dueDay = "5",
            billingStart = YearMonth.from(today),
        )
    )
    private val extra = MutableStateFlow(Triple<Map<LeaseField, String>, Boolean, String?>(emptyMap(), false, null))

    private val failedSaves = MutableStateFlow(0)

    /** The unit whose learned defaults were last applied, and whether the owner picked the due day themselves. */
    private var learnedFor: Long? = null
    private var dueDayTouched = false

    private val _savedLeaseId = MutableStateFlow<Long?>(null)
    val savedLeaseId: StateFlow<Long?> = _savedLeaseId.asStateFlow()

    val state: StateFlow<AddLeaseUiState> = combine(repository.portfolio, form, extra, failedSaves) { portfolio, f, (errors, saving, general), failed ->
        val unit = portfolio.units.firstOrNull { it.unit.id == f.unitId && it.lease == null }
        val defaults = unit?.let {
            SmartSuggest.leaseDefaults(it.unit, portfolio.units.map { u -> u.unit }, portfolio.leases.values.map { l -> l.lease })
        }
        if (unit != null && defaults != null && learnedFor != unit.unit.id) {
            learnedFor = unit.unit.id
            // Use the owner's usual due day, unless they already chose one.
            if (!dueDayTouched && f.dueDay != defaults.dueDay.toString()) form.update { it.copy(dueDay = defaults.dueDay.toString()) }
        }
        AddLeaseUiState(
            defaults = defaults,
            loading = false,
            form = f,
            errors = errors,
            vacantUnits = portfolio.units.filter { it.lease == null },
            hasAnyUnits = portfolio.units.isNotEmpty(),
            saving = saving,
            generalError = general,
            failedSaves = failed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddLeaseUiState())

    /** Applies a change and clears only the errors of the fields that changed, so other hints stay visible. */
    fun update(transform: (LeaseForm) -> LeaseForm) {
        val before = form.value
        form.update(transform)
        val changed = changedFields(before, form.value)
        if (LeaseField.DUE_DAY in changed) dueDayTouched = true
        extra.update { (errors, saving, _) -> Triple(errors - changed, saving, null) }
    }

    companion object {
        fun fixMessage(count: Int): String = if (count == 1) "Fix 1 highlighted field to save" else "Fix $count highlighted fields to save"

        fun changedFields(a: LeaseForm, b: LeaseForm): Set<LeaseField> = buildSet {
            if (a.unitId != b.unitId) add(LeaseField.UNIT)
            if (a.tenantName != b.tenantName) add(LeaseField.NAME)
            if (a.phone != b.phone) add(LeaseField.PHONE)
            if (a.startDate != b.startDate) { add(LeaseField.START); add(LeaseField.END); add(LeaseField.BILLING_START) }
            if (a.endDate != b.endDate) add(LeaseField.END)
            if (a.rent != b.rent) add(LeaseField.RENT)
            if (a.maintenance != b.maintenance) add(LeaseField.MAINTENANCE)
            if (a.deposit != b.deposit) add(LeaseField.DEPOSIT)
            if (a.dueDay != b.dueDay) add(LeaseField.DUE_DAY)
            if (a.billingStart != b.billingStart) add(LeaseField.BILLING_START)
            if (a.openingBalance != b.openingBalance) add(LeaseField.OPENING)
            if (a.type != b.type) { add(LeaseField.RENT); add(LeaseField.DEPOSIT) }
            if (a.parking != b.parking) add(LeaseField.PARKING)
            if (a.vehicles != b.vehicles) add(LeaseField.VEHICLE)
            if (a.details.alternatePhone != b.details.alternatePhone) add(LeaseField.ALT_PHONE)
            if (a.details.email != b.details.email) add(LeaseField.EMAIL)
            if (a.details.pan != b.details.pan) add(LeaseField.PAN)
            if (a.details.emergencyPhone != b.details.emergencyPhone) add(LeaseField.EMERGENCY_PHONE)
        }
    }

    /** When the start date changes, keep the 11-month agreement and billing month in step (unless the user changed them). */
    fun setStartDate(date: LocalDate) = update { current ->
        val endWasDefault = current.startDate != null && current.endDate == LeaseValidator.defaultEndDate(current.startDate, current.type)
        val billingWasDefault = current.billingStart == null || current.billingStart == YearMonth.from(current.startDate ?: date) ||
            current.billingStart == YearMonth.from(today)
        current.copy(
            startDate = date,
            endDate = if (endWasDefault || current.endDate == null) LeaseValidator.defaultEndDate(date, current.type) else current.endDate,
            // Someone who moved in long ago: start billing from this month, so old months aren't charged again.
            billingStart = if (billingWasDefault) maxOf(YearMonth.from(date), YearMonth.from(today)) else current.billingStart,
        )
    }

    /** Rental or lease. A default-length agreement follows the type (11 months / 3 years); lease has no rent increase. */
    fun setType(type: TenancyType) = update { current ->
        val start = current.startDate
        val endWasDefault = start != null && current.endDate == LeaseValidator.defaultEndDate(start, current.type)
        current.copy(
            type = type,
            endDate = if (start != null && (endWasDefault || current.endDate == null)) LeaseValidator.defaultEndDate(start, type) else current.endDate,
            escalationBp = if (type == TenancyType.LEASE) 0 else current.escalationBp,
        )
    }

    fun fillEmergencyFromContact(name: String, phone: String) = update {
        it.copy(details = it.details.copy(emergencyName = SmartSuggest.tidyName(name), emergencyPhone = InputFormat.sanitizePhone(phone)))
    }

    /** Fills name and number from a phone contact the owner picked. */
    fun fillFromContact(name: String, phone: String) = update {
        it.copy(
            tenantName = SmartSuggest.tidyName(name).ifBlank { it.tenantName },
            phone = InputFormat.sanitizePhone(phone).ifBlank { it.phone },
        )
    }

    fun save() {
        if (extra.value.second) return
        // "ramesh  KUMAR " is saved as "Ramesh Kumar".
        form.update { it.copy(tenantName = SmartSuggest.tidyName(it.tenantName)) }
        when (val result = LeaseValidator.validate(form.value)) {
            is ValidationResult.Invalid -> {
                extra.value = Triple(result.errors, false, fixMessage(result.errors.size))
                failedSaves.update { it + 1 }
            }
            is ValidationResult.Valid -> {
                extra.value = Triple(emptyMap(), true, null)
                viewModelScope.launch {
                    try {
                        _savedLeaseId.value = repository.createLease(result.value)
                    } catch (e: RentException) {
                        extra.value = Triple(emptyMap(), false, e.message)
                    }
                }
            }
        }
    }
}
