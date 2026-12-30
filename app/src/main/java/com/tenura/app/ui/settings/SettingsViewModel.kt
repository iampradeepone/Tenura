package com.tenura.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.data.SettingsEntity
import com.tenura.app.domain.LateFeeType
import com.tenura.app.domain.LateFeePolicy
import com.tenura.app.domain.Money
import com.tenura.app.domain.Percent
import com.tenura.app.domain.ReceiptNumbers
import com.tenura.app.domain.BusinessProfile
import com.tenura.app.domain.MeterExample
import com.tenura.app.domain.Pan
import com.tenura.app.domain.Phone
import com.tenura.app.domain.Upi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SettingsUiState(
    val loaded: Boolean = false,
    val settings: SettingsEntity = SettingsEntity(),
    val propertyCount: Int = 0,
    val unitCount: Int = 0,
    val hasSampleData: Boolean = false,
    /** Sample data is offered only while the app has no properties or tenants. */
    val canLoadSample: Boolean = false,
    val sampleBusy: Boolean = false,
) {
    /** "RCPT/2026/0043" — what the next receipt will be numbered. */
    val nextReceipt: String
        get() {
            val (year, seq) = ReceiptNumbers.next(settings.receiptYear, settings.receiptSequence, LocalDate.now().year)
            return ReceiptNumbers.format(settings.receiptPrefix, year, seq)
        }
    val issuedThisYear: Int get() = if (settings.receiptYear == LocalDate.now().year) settings.receiptSequence else 0

    val lateFeeType: LateFeeType get() = LateFeeType.entries.firstOrNull { it.name == settings.lateFeeType } ?: LateFeeType.FIXED

    val lateFeeSummary: String
        get() = LateFeePolicy(settings.lateFeeEnabled, settings.lateFeeGraceDays, lateFeeType, settings.lateFeeValue, java.time.YearMonth.now()).summary

    val meterSummary: String
        get() = listOfNotNull(
            settings.electricityRatePaise.takeIf { it > 0 }?.let { "Electricity ${MeterExample.rate(it)}/kWh" },
            settings.waterRatePaise.takeIf { it > 0 }?.let { "Water ${MeterExample.rate(it)}/kL" },
        ).joinToString(" · ").ifEmpty { "Not set" }

    /** Name, address, phone, UPI: how ready receipts are. */
    val profile: BusinessProfile.Completeness
        get() = BusinessProfile.completeness(settings.businessName, settings.address, settings.phone, settings.upiId)

    /** "Lakeview Rentals · +91 98450 12345" for the Business details row. */
    val businessSummary: String
        get() = listOf(settings.businessName, BusinessProfile.phoneLabel(settings.phone)).filter { it.isNotBlank() }.joinToString(" · ")

    val addressLines: List<String>
        get() = BusinessProfile.addressLines(settings.address, settings.city, settings.pinCode)
}

/** Each change is saved immediately — there is no separate "Save settings" step. */
class SettingsViewModel(
    private val repository: RentRepository,
    private val documents: com.tenura.app.data.DocumentStore? = null,
) : ViewModel() {

    private val sampleBusy = MutableStateFlow(false)

    val state: StateFlow<SettingsUiState> = combine(repository.settings, repository.portfolio, repository.hasSampleData, sampleBusy) { settings, portfolio, sample, busy ->
        SettingsUiState(
            loaded = true, settings = settings, propertyCount = portfolio.properties.size, unitCount = portfolio.units.size,
            hasSampleData = sample, canLoadSample = portfolio.properties.isEmpty() && portfolio.leases.isEmpty(), sampleBusy = busy,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun loadSampleData() {
        if (sampleBusy.value) return
        sampleBusy.value = true
        viewModelScope.launch {
            _message.value = try { repository.loadSampleData(); "Sample data added — explore every page" }
            catch (e: RentException) { e.message } finally { sampleBusy.value = false }
        }
    }

    fun eraseSampleData() {
        if (sampleBusy.value) return
        sampleBusy.value = true
        viewModelScope.launch {
            _message.value = try {
                repository.eraseSampleData().forEach { documents?.delete(it) }
                "Sample data erased"
            } catch (e: RentException) { e.message } finally { sampleBusy.value = false }
        }
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private fun save(success: String?, transform: (SettingsEntity) -> SettingsEntity) {
        viewModelScope.launch {
            try {
                repository.saveSettings(transform)
                if (success != null) _message.value = success
            } catch (e: RentException) {
                _message.value = e.message
            }
        }
    }

    fun saveBusiness(d: BusinessProfile.Draft) {
        if (BusinessProfile.errors(d).isNotEmpty()) { _message.value = "Fix the highlighted fields first"; return }
        save("Business details saved") {
            it.copy(
                businessName = d.name.trim(), address = d.street.trim(), pinCode = d.pin.trim(), city = d.city.trim(),
                phone = Phone.normalize(d.phone) ?: d.phone.trim(), email = d.email.trim(), ownerPan = Pan.clean(d.pan),
            )
        }
    }

    fun saveUpi(upi: String) {
        if (upi.isNotBlank() && !Upi.isValidId(upi)) { _message.value = "That doesn't look like a UPI ID"; return }
        save(if (upi.isBlank()) "UPI ID removed" else "UPI ID saved") { it.copy(upiId = upi.trim()) }
    }

    fun savePrefix(prefix: String) = save("Receipt prefix saved") { it.copy(receiptPrefix = prefix.trim().uppercase().ifEmpty { BusinessProfile.DEFAULT_RECEIPT_PREFIX }) }

    fun saveLateFee(enabled: Boolean, graceDays: Int, type: LateFeeType, valueText: String) {
        viewModelScope.launch {
            _message.value = try {
                val value = when (type) {
                    LateFeeType.FIXED -> Money.parseRupees(valueText) ?: if (enabled) throw RentException("Enter the late fee") else 0L
                    LateFeeType.PERCENT -> Percent.parse(valueText)?.toLong() ?: if (enabled) throw RentException("Enter a percentage like 2 or 2.5") else 0L
                }
                repository.saveLateFeeRule(enabled, graceDays, type, if (enabled) value else 0L)
                if (enabled) "Late fee rule saved" else "Late fees turned off"
            } catch (e: RentException) { e.message }
        }
    }

    fun saveMeterRates(electricityText: String, waterText: String) {
        viewModelScope.launch {
            _message.value = try {
                val e = if (electricityText.isBlank()) 0L else Money.parseRupees(electricityText) ?: throw RentException("Enter a valid electricity rate")
                val w = if (waterText.isBlank()) 0L else Money.parseRupees(waterText) ?: throw RentException("Enter a valid water rate")
                repository.saveMeterRates(e, w)
                "Meter rates saved"
            } catch (ex: RentException) { ex.message }
        }
    }

    fun setBiometricLock(on: Boolean) = save(if (on) "App lock turned on" else "App lock turned off") { it.copy(biometricLock = on) }

    fun showMessage(text: String) { _message.value = text }
    fun clearMessage() { _message.value = null }
}
