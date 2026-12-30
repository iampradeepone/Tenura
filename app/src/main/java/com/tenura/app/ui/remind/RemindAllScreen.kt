package com.tenura.app.ui.remind

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.tenura.app.ui.components.WhatsAppPreviewText
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.EmptyArt
import androidx.compose.animation.AnimatedVisibility
import com.tenura.app.domain.Words
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.TenuraApp
import com.tenura.app.domain.Money
import com.tenura.app.domain.ReminderCandidate
import com.tenura.app.domain.ReminderTone
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.Avatar
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.TealHeader
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.theme.statusColors
import com.tenura.app.domain.RentStatus
import kotlinx.coroutines.delay

data class RemindAllActions(
    val onBack: () -> Unit = {},
    val onToggle: (Long) -> Unit = {},
    val onSelectAll: (Boolean) -> Unit = {},
    val onTone: (ReminderTone) -> Unit = {},
    val onStart: () -> Unit = {},
    val onOpenCurrent: () -> Unit = {},
    val onSent: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onPause: (Boolean) -> Unit = {},
    val onDone: () -> Unit = {},
)

/** Seconds before the next chat opens by itself after the owner returns from WhatsApp. */
private const val AUTO_NEXT_SECONDS = 3

@Composable
fun RemindAllScreen(onBack: () -> Unit, viewModel: RemindAllViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messaging = remember { (context.applicationContext as TenuraApp).container.messaging }

    fun open(c: ReminderCandidate?) {
        if (c == null) return
        if (Sharing.openWhatsApp(context, state.whatsAppUrl(c), messaging.packageToUse())) viewModel.opened()
    }

    // Coming back from WhatsApp asks "Did you send it?".
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onReturn by rememberUpdatedState { viewModel.returned() }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) onReturn() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    RemindAllContent(
        state = state,
        actions = RemindAllActions(
            onBack = onBack,
            onToggle = viewModel::toggle,
            onSelectAll = viewModel::selectAll,
            onTone = viewModel::setTone,
            onStart = { open(viewModel.start()) },
            onOpenCurrent = { open(state.candidate(state.run?.current)) },
            onSent = viewModel::confirmSent,
            onSkip = viewModel::skip,
            onPause = viewModel::setPaused,
            onDone = { viewModel.reset(); onBack() },
        ),
    )
}

@Composable
fun RemindAllContent(state: RemindAllUiState, actions: RemindAllActions, autoAdvance: Boolean = true) {
    val run = state.run
    Column(Modifier.fillMaxSize().background(Brand.Background)) {
        TealHeader(bottomPadding = 22.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Text("Remind overdue tenants", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (state.candidates.isEmpty()) "Nobody is overdue" else "${state.candidates.size} overdue · ${Money.format(state.candidates.sumOf { it.amount })}",
                color = Color.White, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("remind_summary"),
            )
            Text("Each chat opens with the message ready — tap Send in WhatsApp, then come back.", color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodySmall)
        }
        AnimatedContent(
            targetState = when { run == null -> 0; run.isFinished -> 2; else -> 1 },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "remind_mode",
        ) { mode ->
            when (mode) {
                0 -> Setup(state, actions)
                1 -> Running(state, actions, autoAdvance)
                else -> Finished(state, actions)
            }
        }
    }
}

@Composable
private fun Setup(state: RemindAllUiState, actions: RemindAllActions) {
    if (!state.loading && state.candidates.isEmpty()) {
        EmptyState("All clear", "No tenant is overdue right now.", "Back", actions.onBack, art = EmptyArt.ALL_CLEAR)
        return
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).testTag("remind_list")) {
            item {
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Message", style = MaterialTheme.typography.labelLarge, color = Brand.Muted, modifier = Modifier.weight(1f))
                    ReminderTone.entries.forEach { t ->
                        Chip(t.label, state.tone == t, { actions.onTone(t) }, modifier = Modifier.padding(start = 8.dp).testTag("tone_${t.name}"))
                    }
                }
            }
            state.selectedCandidates.firstOrNull()?.let { first ->
                item {
                    AppCard(Modifier.padding(16.dp).fillMaxWidth(), padding = 14.dp) {
                        Text("Preview for ${first.firstName}", style = MaterialTheme.typography.labelLarge, color = Brand.TealLink)
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.ChatBubble).padding(12.dp)) {
                            WhatsAppPreviewText(state.message(first), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.testTag("remind_preview"))
                        }
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${state.selected.size} of ${state.candidates.size} selected", style = MaterialTheme.typography.labelLarge, color = Brand.Muted,
                        modifier = Modifier.weight(1f))
                    val all = state.selected.size == state.candidates.size
                    LinkButton(if (all) "Select none" else "Select all", { actions.onSelectAll(!all) })
                }
            }
            items(state.candidates, key = { it.leaseId }) { c ->
                CandidateRow(c, c.leaseId in state.selected, c.lastRemindedLabel(state.today)) { actions.onToggle(c.leaseId) }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        PrimaryButton(
            when (state.selected.size) {
                0 -> "Choose who to remind"
                1 -> "Start · 1 reminder"
                else -> "Start · ${state.selected.size} reminders"
            },
            { if (state.selected.isNotEmpty()) actions.onStart() },
            Modifier.padding(16.dp).fillMaxWidth().testTag("start_reminders"),
            enabled = state.selected.isNotEmpty(),
        )
    }
}

@Composable
private fun CandidateRow(c: ReminderCandidate, checked: Boolean, lastReminded: String?, onToggle: () -> Unit) {
    Row(
        // The whole row is one checkbox: a screen reader says the tenant's name with it.
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() }).padding(horizontal = 12.dp, vertical = 6.dp).testTag("candidate_${c.leaseId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.size(48.dp), colors = CheckboxDefaults.colors(checkedColor = Brand.Control, checkmarkColor = Brand.OnControl, uncheckedColor = Brand.Outline))
        Avatar(c.tenantName, size = 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(c.tenantName, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(c.unitLabel, "${Words.plural(c.daysLate, "day")} late", lastReminded).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = if (lastReminded != null) Brand.BrassText else Brand.Muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(Money.format(c.amount), style = MaterialTheme.typography.titleSmall, color = statusColors(RentStatus.OVERDUE).text)
    }
}

@Composable
private fun Running(state: RemindAllUiState, actions: RemindAllActions, autoAdvance: Boolean) {
    val run = state.run ?: return
    val current = state.candidate(run.current) ?: return
    val progress by animateFloatAsState(run.progress, label = "progress")
    // After returning from a chat, the next one opens by itself after a short countdown (unless paused).
    var countdown by remember(run.index) { mutableIntStateOf(if (run.sent.isNotEmpty() || run.skipped.isNotEmpty()) AUTO_NEXT_SECONDS else 0) }
    LaunchedEffect(run.index, state.paused, state.awaitingReturn, state.confirming) {
        if (!autoAdvance || state.paused || state.awaitingReturn || state.confirming || countdown == 0) return@LaunchedEffect
        while (countdown > 0) { delay(1_000); countdown-- }
        actions.onOpenCurrent()
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${run.index + 1} of ${run.total}", style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.weight(1f).testTag("run_progress"))
            Text("${run.sent.size} sent", style = MaterialTheme.typography.labelLarge, color = Brand.SuccessText)
        }
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = Brand.Control, trackColor = Brand.Segment)
        AppCard(Modifier.fillMaxWidth().testTag("run_current")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(current.tenantName, size = 52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(current.tenantName, style = MaterialTheme.typography.titleLarge, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${current.unitLabel} · ${Money.format(current.amount)} · ${Words.plural(current.daysLate, "day")} late", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.ChatBubble).padding(12.dp)) {
                WhatsAppPreviewText(state.message(current), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
            }
        }
        val label = when {
            state.awaitingReturn -> "Open chat again"
            countdown > 0 && !state.paused -> "Opening chat in $countdown…"
            else -> "Open ${current.firstName}'s chat"
        }
        AnimatedVisibility(state.awaitingReturn) {
            Text("Tap Send in WhatsApp, then come back here.", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                modifier = Modifier.testTag("awaiting_hint"))
        }
        if (state.confirming) {
            Text("Did you send it?", style = MaterialTheme.typography.titleMedium, color = Brand.Ink, modifier = Modifier.testTag("sent_question"))
            PrimaryButton("Yes, sent", actions.onSent, Modifier.fillMaxWidth().testTag("confirm_sent"), containerColor = Color(0xFF1F7A50))
            SecondaryButton("No, open the chat again", { countdown = 0; actions.onOpenCurrent() }, Modifier.fillMaxWidth().testTag("reopen_chat"))
        } else {
            PrimaryButton(label, { countdown = 0; actions.onOpenCurrent() }, Modifier.fillMaxWidth().testTag("open_current"), containerColor = Color(0xFF1F7A50))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Skip", { countdown = 0; actions.onSkip() }, Modifier.weight(1f).testTag("skip_current"))
            SecondaryButton(if (state.paused) "Resume" else "Pause", { countdown = 0; actions.onPause(!state.paused) }, Modifier.weight(1f))
        }
        state.candidate(run.next)?.let { next ->
            Text("Next: ${next.tenantName} · ${Money.format(next.amount)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

@Composable
private fun Finished(state: RemindAllUiState, actions: RemindAllActions) {
    val run = state.run ?: return
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppCard(Modifier.fillMaxWidth().testTag("run_done")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Brand.SuccessText, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Text("Reminders done", style = MaterialTheme.typography.titleLarge, color = Brand.Ink)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${run.sent.size} sent" + (if (run.skipped.isNotEmpty()) " · ${run.skipped.size} skipped" else "") +
                    "." + (if (run.sent.isNotEmpty()) " Those sent won't be pre-selected again for ${com.tenura.app.domain.BulkReminders.QUIET_DAYS} days." else ""),
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
            )
            Spacer(Modifier.height(10.dp))
            run.sent.mapNotNull { state.candidate(it) }.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Brand.SuccessText, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${c.tenantName} · ${Money.format(c.amount)}", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
                }
            }
        }
        PrimaryButton("Done", actions.onDone, Modifier.fillMaxWidth().testTag("reminders_done"))
    }
}
