package com.tenura.app.ui.dashboard

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.Flow
import com.tenura.app.domain.ReminderSettings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.LeaseAlertKind
import com.tenura.app.domain.PeriodSummary
import com.tenura.app.domain.Portfolio
import com.tenura.app.domain.Reminder
import com.tenura.app.domain.StatusCounts
import com.tenura.app.domain.StatusResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

data class AttentionItem(
    val leaseId: Long,
    val tenantName: String,
    val unitLabel: String,
    val amount: Long,
    val status: StatusResult,
    val reminderUrl: String,
    /** Pre-filled one-tap payment; null when there's nothing to record (e.g. a lease with no monthly bill). */
    val quickPay: com.tenura.app.ui.payment.QuickPayTarget? = null,
)

data class AlertItem(val leaseId: Long, val title: String, val message: String, val expired: Boolean)

data class DashboardUiState(
    val loading: Boolean = true,
    val isEmpty: Boolean = false,
    val hasTenants: Boolean = false,
    val businessName: String = "",
    val month: YearMonth = YearMonth.now(),
    val canGoForward: Boolean = false,
    val summary: PeriodSummary = PeriodSummary(YearMonth.now(), 0, 0),
    val trend: List<PeriodSummary> = emptyList(),
    val counts: StatusCounts = StatusCounts(0, 0, 0, 0, 0),
    val attention: List<AttentionItem> = emptyList(),
    val alerts: List<AlertItem> = emptyList(),
    /** Overdue · due this week · agreements ending — the "Today" card. */
    val today: com.tenura.app.domain.TodaySummary = com.tenura.app.domain.TodaySummary(0, 0, 0, 0, 0),
    /** True while the "(sample)" properties are in the app. */
    val hasSampleData: Boolean = false,
    /** For the "Getting started" checklist. */
    val businessPhone: String = "",
    val upiId: String = "",
)

/** Loading or erasing sample data (shown as a spinner label; null when idle). */
enum class SampleWork { LOADING, ERASING }

class DashboardViewModel(
    private val repository: RentRepository,
    private val documents: com.tenura.app.data.DocumentStore? = null,
    /** Reminder style from Settings › Reminders. */
    private val reminders: Flow<ReminderSettings> = flowOf(ReminderSettings()),
) : ViewModel() {

    private val _sampleWork = MutableStateFlow<SampleWork?>(null)
    val sampleWork: StateFlow<SampleWork?> = _sampleWork.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    /** Fills an empty app with sample records. */
    fun loadSampleData() {
        if (_sampleWork.value != null) return
        _sampleWork.value = SampleWork.LOADING
        viewModelScope.launch {
            _message.value = try {
                repository.loadSampleData(); "Sample data added — explore every page"
            } catch (e: com.tenura.app.data.RentException) { e.message } finally { _sampleWork.value = null }
        }
    }

    /** Removes the sample properties and everything in them. */
    fun eraseSampleData() {
        if (_sampleWork.value != null) return
        _sampleWork.value = SampleWork.ERASING
        viewModelScope.launch {
            _message.value = try {
                val files = repository.eraseSampleData()
                files.forEach { documents?.delete(it) }
                "Sample data erased"
            } catch (e: com.tenura.app.data.RentException) { e.message } finally { _sampleWork.value = null }
        }
    }

    /** Records a single WhatsApp reminder sent from the Home list. */
    fun logReminder(leaseId: Long, amount: Long) {
        viewModelScope.launch { repository.logReminder(leaseId, amount) }
    }


    private val month = MutableStateFlow(YearMonth.now())

    val state: StateFlow<DashboardUiState> =
        combine(repository.portfolio, repository.settings, month, repository.hasSampleData, reminders) { portfolio, settings, selected, sample, r ->
            toState(portfolio, settings.businessName, settings.upiId, selected, r).copy(hasSampleData = sample, businessPhone = settings.phone, upiId = settings.upiId)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun previousMonth() = month.update { it.minusMonths(1) }

    fun nextMonth() = month.update { if (it < YearMonth.now()) it.plusMonths(1) else it }

    companion object {
        fun toState(portfolio: Portfolio, businessName: String, upiId: String, selected: YearMonth, reminders: ReminderSettings = ReminderSettings()): DashboardUiState {
            val current = YearMonth.from(portfolio.today)
            val attention = portfolio.needsAttention().map { lease ->
                AttentionItem(
                    leaseId = lease.lease.id,
                    tenantName = lease.tenant.name,
                    unitLabel = lease.unitLabel,
                    amount = lease.status.outstanding,
                    status = lease.status,
                    reminderUrl = Reminder.whatsAppUrl(
                        lease.tenant.phone,
                        reminders.message(lease.tenant.name, lease.unit.label, lease.status.outstanding, lease.oldestUnpaidPeriod, lease.status.daysLate, businessName, upiId, until = lease.latestUnpaidPeriod),
                    ),
                    quickPay = com.tenura.app.ui.payment.QuickPayTarget.of(lease, portfolio.today),
                )
            }
            val alerts = portfolio.alerts.mapNotNull { alert ->
                val lease = portfolio.leases[alert.leaseId] ?: return@mapNotNull null
                AlertItem(alert.leaseId, lease.tenant.name + " · " + lease.unit.label, alert.message, alert.kind == LeaseAlertKind.EXPIRED)
            }
            return DashboardUiState(
                loading = false,
                isEmpty = portfolio.isEmpty,
                hasTenants = portfolio.activeLeases.isNotEmpty(),
                businessName = businessName,
                month = selected,
                canGoForward = selected < current,
                summary = portfolio.summary(selected),
                // Show the last 6 months; if an older month is selected, end the chart at that month.
                trend = portfolio.trend(if (selected > current.minusMonths(6)) current else selected),
                counts = portfolio.counts(),
                attention = attention,
                alerts = alerts,
                today = com.tenura.app.domain.TodayRules.of(portfolio),
            )
        }
    }
}
