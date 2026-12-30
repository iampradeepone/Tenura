package com.tenura.app.ui.ledger

import com.tenura.app.data.SettingsEntity
import com.tenura.app.domain.Portfolio
import com.tenura.app.data.letterheadAddress
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.Flow
import com.tenura.app.domain.ReminderSettings
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.LeaseView
import com.tenura.app.domain.LedgerEntry
import com.tenura.app.domain.StatementView
import com.tenura.app.domain.Money
import com.tenura.app.domain.Reminder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.net.Uri
import com.tenura.app.data.DocumentStore
import com.tenura.app.data.StoredFile
import com.tenura.app.domain.DocumentInfo
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.ExtraKind
import com.tenura.app.domain.Periods
import com.tenura.app.domain.RentEscalation
import com.tenura.app.domain.Upi
import java.time.LocalDate
import java.time.YearMonth

data class LedgerUiState(
    val loading: Boolean = true,
    val lease: LeaseView? = null,
    /** Newest first. */
    val statement: List<LedgerEntry> = emptyList(),
    /** The statement grouped by month, newest first, and the totals over the whole tenancy. */
    val months: List<StatementView.Month> = emptyList(),
    val totals: StatementView.Totals = StatementView.Totals(0, 0, 0),
    val reminderUrl: String = "",
    val businessName: String = "",
    val businessAddress: String = "",
    val businessPhone: String = "",
    val businessEmail: String = "",
    val ownerPan: String = "",
    val upiId: String = "",
    val electricityRate: Long = 0,
    val waterRate: Long = 0,
    /** True once the deposit settlement has been recorded (statement can be shared). */
    val settled: Boolean = false,
    /** Next automatic rent increase: month and new rent. */
    val nextIncrease: Pair<YearMonth, Long>? = null,
    /** Rent billed this month (after any increases). */
    val currentRent: Long = 0,
    val documents: List<DocumentInfo> = emptyList(),
    val lastReminded: LocalDate? = null,
) {
    val canCollectByUpi: Boolean get() = Upi.isValidId(upiId)

    /** UPI link for a QR code; null amount lets the tenant type it. */
    fun upiUri(amount: Long?): String? = lease?.takeIf { canCollectByUpi }?.let {
        // The whole balance can cover several months; any other amount goes to the oldest one.
        val until = it.latestUnpaidPeriod.takeIf { _ -> amount == it.status.outstanding }
        Upi.payUri(upiId, businessName, amount, Upi.rentNote(it.unit.label, it.oldestUnpaidPeriod?.let { p -> Periods.shortRangeLabel(p, until) }))
    }
}

class LedgerViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: RentRepository,
    val documentStore: DocumentStore,
    /** Reminder style from Settings › Reminders. */
    reminders: Flow<ReminderSettings> = flowOf(ReminderSettings()),
) : ViewModel() {

    private val leaseId: Long = checkNotNull(savedStateHandle.get<Long>("leaseId"))

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _lastReadings = MutableStateFlow<Map<ExtraKind, Long>>(emptyMap())
    /** Last meter readings for this unit, to pre-fill the meter sheet. */
    val lastReadings: StateFlow<Map<ExtraKind, Long>> = _lastReadings.asStateFlow()

    val state: StateFlow<LedgerUiState> = combine(
        repository.portfolio, repository.settings.combine(reminders) { s, r -> s to r }, repository.settledLeaseIds, repository.documents, repository.lastReminded,
    ) { portfolio, (settings, reminderSettings), settledIds, documents, lastReminded ->
        build(portfolio, settings, reminderSettings, settledIds, documents, lastReminded)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), firstFrame())

    /**
     * What the page shows on its first frame: built from data the app already has in memory (Home or Tenants just
     * showed this tenant), so the header is there at once and the row can grow into it smoothly. Replaced by the
     * full state a moment later. Falls back to the loading skeleton when nothing is cached (e.g. from a notification).
     */
    private fun firstFrame(): LedgerUiState {
        val portfolio = repository.lastPortfolio ?: return LedgerUiState()
        if (portfolio.leases[leaseId] == null) return LedgerUiState()
        return build(portfolio, repository.lastSettings ?: SettingsEntity(), ReminderSettings(), emptySet(), repository.lastDocuments, emptyMap())
    }

    private fun build(
        portfolio: Portfolio,
        settings: SettingsEntity,
        reminderSettings: ReminderSettings,
        settledIds: Set<Long>,
        documents: List<DocumentInfo>,
        lastReminded: Map<Long, java.time.LocalDate>,
    ): LedgerUiState {
        val lease = portfolio.leases[leaseId]
        val thisMonth = YearMonth.from(portfolio.today)
        return LedgerUiState(
            loading = false,
            lease = lease,
            statement = lease?.statement()?.reversed().orEmpty(),
            months = lease?.statement()?.let { StatementView.months(it) }.orEmpty(),
            totals = lease?.statement()?.let { StatementView.totals(it) } ?: StatementView.Totals(0, 0, 0),
            reminderUrl = lease?.let {
                Reminder.whatsAppUrl(
                    it.tenant.phone,
                    reminderSettings.message(it.tenant.name, it.unit.label, it.status.outstanding, it.oldestUnpaidPeriod, it.status.daysLate, settings.businessName, settings.upiId, until = it.latestUnpaidPeriod),
                )
            }.orEmpty(),
            businessName = settings.businessName,
            businessAddress = settings.letterheadAddress,
            businessPhone = settings.phone,
            businessEmail = settings.email,
            ownerPan = settings.ownerPan,
            upiId = settings.upiId,
            electricityRate = settings.electricityRatePaise,
            waterRate = settings.waterRatePaise,
            settled = leaseId in settledIds,
            nextIncrease = lease?.let { RentEscalation.nextIncrease(it.lease.rent, it.lease.escalation, thisMonth) },
            currentRent = lease?.lease?.rentFor(thisMonth) ?: 0,
            documents = documents.filter { it.leaseId == leaseId },
            lastReminded = lastReminded[leaseId],
        )
    }

    fun clearMessage() { _message.value = null }

    private fun perform(success: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _message.value = try {
                block(); success
            } catch (e: RentException) {
                e.message
            }
        }
    }

    /** For sheets: [onResult] gets null once saved, or the reason it wasn't, so the sheet can stay open and show it. */
    private fun save(success: String, onResult: (String?) -> Unit, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _message.value = success
                onResult(null)
            } catch (e: RentException) {
                onResult(e.message)
            }
        }
    }

    fun renew(newEnd: LocalDate, rentText: String, maintenanceText: String, onResult: (String?) -> Unit) = save("Agreement renewed", onResult) {
        val rent = Money.parseRupees(rentText) ?: throw RentException("Enter the monthly rent")   // "0" for a lease
        val maintenance = if (maintenanceText.isBlank()) 0L else Money.parseRupees(maintenanceText) ?: throw RentException("Enter a valid maintenance amount")
        repository.renewLease(leaseId, newEnd, rent, maintenance)
    }

    fun loadLastReadings() {
        val unitId = state.value.lease?.unit?.id ?: return
        viewModelScope.launch {
            _lastReadings.value = listOf(ExtraKind.ELECTRICITY, ExtraKind.WATER)
                .mapNotNull { k -> repository.lastMeterReading(unitId, k)?.let { k to it } }.toMap()
        }
    }

    fun addMeterBill(kind: ExtraKind, period: YearMonth, previous: String, current: String, rateText: String, onResult: (String?) -> Unit) =
        save("${kind.label} bill added", onResult) {
            val rate = Money.parseRupees(rateText) ?: throw RentException("Enter the rate per unit")
            repository.addMeterBill(leaseId, kind, period, previous, current, rate)
        }

    fun addOtherCharge(title: String, amountText: String, date: LocalDate, onResult: (String?) -> Unit) = save("Charge added", onResult) {
        val amount = Money.parseRupees(amountText) ?: throw RentException("Enter the amount")
        repository.addOtherCharge(leaseId, title, amount, date)
    }

    fun setWaived(extraId: Long, waived: Boolean) =
        perform(if (waived) "Charge waived" else "Charge restored") { repository.setChargeWaived(extraId, waived) }

    fun setEscalation(percentBp: Int, everyMonths: Int, first: YearMonth?, onResult: (String?) -> Unit) =
        save(if (percentBp == 0) "Automatic increase removed" else "Automatic increase saved", onResult) {
            repository.setEscalation(leaseId, percentBp, everyMonths, first)
        }

    suspend fun settlementData() = repository.settlementData(leaseId)

    // ---- documents

    private val _savingDocument = MutableStateFlow(false)
    val savingDocument: StateFlow<Boolean> = _savingDocument.asStateFlow()

    /** Copies the picked photo/PDF into private storage, then records it. Returns true when saved. */
    fun addDocument(source: Uri, kind: DocumentKind, title: String, onSaved: () -> Unit) {
        if (_savingDocument.value) return
        _savingDocument.value = true
        viewModelScope.launch {
            var stored: StoredFile? = null
            try {
                stored = documentStore.import(source, leaseId)
                repository.addDocument(leaseId, kind, title, stored.fileName, stored.mimeType, stored.sizeBytes)
                _message.value = "${kind.label} added"
                onSaved()
            } catch (e: RentException) {
                stored?.let { documentStore.delete(it.fileName) }
                _message.value = e.message
            } catch (e: Exception) {
                stored?.let { documentStore.delete(it.fileName) }
                _message.value = "Couldn't save that file"
            } finally {
                _savingDocument.value = false
            }
        }
    }

    fun newCameraUri(): Uri = documentStore.newCameraUri()

    /** Records that a WhatsApp reminder was opened for this tenant. */
    fun logReminder(amount: Long) = viewModelScope.launch { repository.logReminder(leaseId, amount) }
}
