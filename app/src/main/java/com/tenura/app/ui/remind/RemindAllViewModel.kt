package com.tenura.app.ui.remind

import com.tenura.app.domain.ReminderStyle
import com.tenura.app.domain.ReminderSettings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.BulkReminders
import com.tenura.app.domain.Reminder
import com.tenura.app.domain.ReminderCandidate
import com.tenura.app.domain.ReminderRun
import com.tenura.app.domain.ReminderTone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RemindAllUiState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val candidates: List<ReminderCandidate> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val tone: ReminderTone = ReminderTone.GENTLE,
    val businessName: String = "",
    val upiId: String = "",
    /** Null until the owner taps Start. */
    val run: ReminderRun? = null,
    /** True while WhatsApp is open for the current tenant. */
    val awaitingReturn: Boolean = false,
    /** Back from WhatsApp: waiting for the answer to "Did you send it?". */
    val confirming: Boolean = false,
    val paused: Boolean = false,
    /** The tenants as they were when the run started, so someone paying mid-run doesn't break it. */
    val runCandidates: List<ReminderCandidate> = emptyList(),
) {
    val selectedCandidates: List<ReminderCandidate> get() = candidates.filter { it.leaseId in selected }
    val selectedTotal: Long get() = selectedCandidates.sumOf { it.amount }
    fun candidate(leaseId: Long?): ReminderCandidate? =
        runCandidates.firstOrNull { it.leaseId == leaseId } ?: candidates.firstOrNull { it.leaseId == leaseId }
    fun message(c: ReminderCandidate): String = BulkReminders.message(c, tone, businessName, upiId)
    fun whatsAppUrl(c: ReminderCandidate): String = Reminder.whatsAppUrl(c.phone, message(c))
}

/** One tap starts a run; each tenant's chat opens with the message ready, and the run moves on once the owner says it was sent. */
class RemindAllViewModel(
    private val repository: RentRepository,
    /** Reminder style from Settings › Reminders: sets the starting tone and whether the UPI ID is added. */
    private val reminders: StateFlow<ReminderSettings> = MutableStateFlow(ReminderSettings()),
) : ViewModel() {

    private data class Local(
        val selected: Set<Long>? = null,     // null = use defaults
        val tone: ReminderTone? = null,
        val run: ReminderRun? = null,
        val awaiting: Boolean = false,
        val confirming: Boolean = false,
        val paused: Boolean = false,
        val snapshot: List<ReminderCandidate> = emptyList(),
    )

    private val local = MutableStateFlow(Local())

    val state: StateFlow<RemindAllUiState> = combine(repository.portfolio, repository.lastReminded, repository.settings, local) { portfolio, last, settings, l ->
        val candidates = BulkReminders.candidates(portfolio, last)
        RemindAllUiState(
            loading = false,
            today = portfolio.today,
            candidates = candidates,
            selected = l.selected ?: candidates.filter { it.selectedByDefault }.map { it.leaseId }.toSet(),
            tone = l.tone ?: when (reminders.value.style) {
                ReminderStyle.GENTLE -> ReminderTone.GENTLE
                ReminderStyle.FIRM -> ReminderTone.FIRM
                ReminderStyle.AUTO -> if (candidates.isNotEmpty() && candidates.all { it.daysLate > ReminderSettings.AUTO_FIRM_AFTER_DAYS }) ReminderTone.FIRM else ReminderTone.GENTLE
            },
            businessName = settings.businessName,
            upiId = if (reminders.value.includeUpi) settings.upiId else "",
            run = l.run,
            awaitingReturn = l.awaiting,
            confirming = l.confirming,
            paused = l.paused,
            runCandidates = l.snapshot,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RemindAllUiState())

    fun toggle(leaseId: Long) = local.update { l ->
        val current = l.selected ?: state.value.selected
        l.copy(selected = if (leaseId in current) current - leaseId else current + leaseId)
    }

    fun selectAll(all: Boolean) = local.update { it.copy(selected = if (all) state.value.candidates.map { c -> c.leaseId }.toSet() else emptySet()) }

    fun setTone(tone: ReminderTone) = local.update { it.copy(tone = tone) }

    /** Starts the run in the on-screen order. Returns the first tenant to open, if any. */
    fun start(): ReminderCandidate? {
        val s = state.value
        val queue = s.candidates.filter { it.leaseId in s.selected }.map { it.leaseId }
        if (queue.isEmpty()) return null
        val snapshot = s.candidates.filter { it.leaseId in s.selected }
        local.update { it.copy(run = ReminderRun(queue), paused = false, selected = s.selected, snapshot = snapshot) }
        return s.candidate(queue.first())
    }

    /** WhatsApp opened for the current tenant. */
    fun opened() = local.update { it.copy(awaiting = true, confirming = false) }

    /** The owner came back from WhatsApp, which doesn't say whether the message was sent: ask. */
    fun returned() = local.update { if (it.awaiting) it.copy(awaiting = false, confirming = true) else it }

    /** "Yes, sent": count the current tenant as reminded and move on. */
    fun confirmSent() {
        val s = state.value
        val run = s.run ?: return
        if (!s.confirming) return
        val current = s.candidate(run.current)
        local.update { it.copy(run = run.markSent(), confirming = false) }
        if (current != null) viewModelScope.launch { repository.logReminder(current.leaseId, current.amount) }
    }

    fun skip() = local.update { l -> l.copy(run = l.run?.skip(), awaiting = false, confirming = false) }
    fun setPaused(paused: Boolean) = local.update { it.copy(paused = paused) }
    fun reset() = local.update { Local() }
}
