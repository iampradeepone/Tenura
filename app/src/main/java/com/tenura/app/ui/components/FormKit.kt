package com.tenura.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tenura.app.ui.theme.Brand

/** What a form sheet's save bar shows: how many fields changed and how many still need fixing. */
data class SaveBarState(val changes: Int, val problems: Int, val saveLabel: String = "Save") {
    val canSave: Boolean get() = changes > 0 && problems == 0

    /** "No changes yet" · "2 changes" · "Fix 1 field to save". */
    val status: String
        get() = when {
            problems > 0 -> if (problems == 1) "Fix 1 field to save" else "Fix $problems fields to save"
            changes == 0 -> "No changes yet"
            changes == 1 -> "1 change"
            else -> "$changes changes"
        }

    companion object {
        /** Counts the pairs (saved value, typed value) that differ, ignoring spaces at the ends. */
        fun changed(vararg pairs: Pair<String, String>): Int = pairs.count { (a, b) -> a.trim() != b.trim() }
    }
}

/** Bottom of a form sheet: change count (or what to fix) on the left, Discard / Save on the right. */
@Composable
fun SaveBar(state: SaveBarState, onDiscard: () -> Unit, onSave: () -> Unit, modifier: Modifier = Modifier) {
    if (isLargeText()) {
        // Large text: status on its own line, buttons below, so neither is squeezed.
        Column(modifier.fillMaxWidth().testTag("save_bar"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                state.status, style = MaterialTheme.typography.labelLarge,
                color = when { state.problems > 0 -> Brand.DangerText; state.changes > 0 -> Brand.BrassText; else -> Brand.Muted },
                modifier = Modifier.testTag("save_bar_status"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(if (state.changes > 0) "Discard" else "Close", onDiscard, Modifier.weight(1f).testTag("save_bar_discard"))
                PrimaryButton(state.saveLabel, onSave, Modifier.weight(1f).testTag("sheet_primary"), enabled = state.canSave)
            }
        }
        return
    }
    Row(modifier.fillMaxWidth().testTag("save_bar"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            state.status,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                state.problems > 0 -> Brand.DangerText
                state.changes > 0 -> Brand.BrassText
                else -> Brand.Muted
            },
            modifier = Modifier.weight(1f).testTag("save_bar_status"),
        )
        SecondaryButton(if (state.changes > 0) "Discard" else "Close", onDiscard, Modifier.testTag("save_bar_discard"))
        PrimaryButton(state.saveLabel, onSave, Modifier.testTag("sheet_primary"), enabled = state.canSave)
    }
}

/**
 * "Discard 2 changes?" — asked when a form sheet with unsaved edits is swiped away or closed.
 * A centred card with a brass warning mark; "Keep editing" is the main button so a slip never loses work.
 */
@Composable
fun DiscardChangesDialog(changes: Int, what: String, onDiscard: () -> Unit, onKeep: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onKeep) {
        Column(
            Modifier.fillMaxWidth().premiumShadow(RoundedCornerShape(28.dp), 18.dp).clip(RoundedCornerShape(28.dp))
                .background(Brand.Card).padding(24.dp).testTag("discard_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Brand.BrassTint), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = Brand.BrassText, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(when { changes <= 0 -> "Discard changes?"; changes == 1 -> "Discard 1 change?"; else -> "Discard $changes changes?" }, style = MaterialTheme.typography.titleLarge, color = Brand.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(if (changes <= 0) "What you've typed won't be saved." else "Your edits to $what won't be saved.", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Keep editing", onKeep, Modifier.fillMaxWidth().testTag("discard_keep"))
            Spacer(Modifier.height(10.dp))
            SecondaryButton("Discard", onDiscard, Modifier.fillMaxWidth().testTag("discard_confirm"), tone = ButtonTone.Danger)
        }
    }
}

/**
 * For full-screen forms: while [dirty], Back asks "Discard changes?" first. Returns the action for the screen's own back arrow.
 */
@Composable
fun rememberDiscardGuard(dirty: Boolean, onLeave: () -> Unit): () -> Unit {
    var asking by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = dirty) { asking = true }
    if (asking) {
        DiscardChangesDialog(changes = 0, what = "", onDiscard = { asking = false; onLeave() }, onKeep = { asking = false })
    }
    return { if (dirty) asking = true else onLeave() }
}

/** Remembers where each field of a long form is, so a failed save can scroll to the first one that needs fixing. */
@OptIn(ExperimentalFoundationApi::class)
class ErrorAnchors {
    private class Anchor(val requester: BringIntoViewRequester = BringIntoViewRequester(), var y: Float = Float.MAX_VALUE)
    private val anchors = mutableMapOf<Any, Anchor>()

    /** Marks a field, or a card that holds the fields [keys]. */
    fun mark(modifier: Modifier, vararg keys: Any): Modifier {
        val anchor = keys.firstNotNullOfOrNull { anchors[it] } ?: Anchor()
        keys.forEach { anchors[it] = anchor }
        return modifier.bringIntoViewRequester(anchor.requester).onGloballyPositioned { anchor.y = it.positionInRoot().y }
    }

    /** Scrolls to whichever of [keys] is highest on the screen. */
    suspend fun showFirst(keys: Collection<Any>) {
        keys.mapNotNull { anchors[it] }.minByOrNull { it.y }?.requester?.bringIntoView()
    }
}

/** Small green "AUTO" tag for a value the app filled in (the owner can still change it). */
@Composable
fun AutoBadge(modifier: Modifier = Modifier) {
    Text(
        "AUTO",
        style = MaterialTheme.typography.labelSmall,
        color = Brand.SuccessText,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(Brand.SuccessTint).padding(horizontal = 6.dp, vertical = 3.dp)
            .semantics { contentDescription = "Filled in for you" },
    )
}

/** − value + : for small whole numbers like grace days. Buttons are 44 dp so they're easy to hit. */
@Composable
fun StepperField(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    unit: (Int) -> String,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(Brand.Card)
            .border(1.dp, Brand.Outline, RoundedCornerShape(16.dp)).padding(6.dp).testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton("−", "One less", enabled = value > range.first, filled = false, tag = "${testTag}_minus") { onValueChange(value - 1) }
        Text(
            "$value ${unit(value)}", style = MaterialTheme.typography.titleMedium, color = Brand.Ink, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).testTag("${testTag}_value"),
        )
        StepButton("+", "One more", enabled = value < range.last, filled = true, tag = "${testTag}_plus") { onValueChange(value + 1) }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, enabled: Boolean, filled: Boolean, tag: String, onClick: () -> Unit) {
    val bg by animateColorAsState(
        when {
            !enabled -> Brand.Segment.copy(alpha = 0.5f)
            filled -> Brand.Teal
            else -> Brand.Segment
        }, tween(150), label = "step",
    )
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.titleLarge, color = if (filled && enabled) androidx.compose.ui.graphics.Color.White else Brand.TealLink)
    }
}

/** One-tap values for a field (₹500, @okhdfcbank…). Teal when it matches what's in the field. */
@Composable
fun QuickChips(options: List<String>, selected: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier, tagPrefix: String = "quick") {
    val haptics = rememberHaptics()
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, option ->
            val on = option == selected
            val bg by animateColorAsState(if (on) Brand.TealTint else Brand.Card, tween(150), label = "quick")
            Text(
                option,
                style = MaterialTheme.typography.labelLarge,
                color = Brand.TealLink,
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(bg)
                    .border(if (on) 1.5.dp else 1.dp, if (on) Brand.TealLink else Brand.Outline, RoundedCornerShape(20.dp))
                    .clickable { haptics.tap(); onPick(option) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("${tagPrefix}_$i"),
            )
        }
    }
}

/** Small brass caps label above a preview card: "LIVE RECEIPT PREVIEW". */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.BrassText, modifier = modifier)
}

/** Label for a group of controls inside a sheet. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 6.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
        Spacer(Modifier.height(2.dp))
    }
}

/** A field's error, under the field: a small warning mark and the reason, in the app's red. */
@Composable
fun FieldError(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(start = 4.dp, top = 2.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusGlyph(com.tenura.app.domain.RentStatus.OVERDUE, 12.dp)
        Spacer(Modifier.width(6.dp))
        Text(text, color = Brand.DangerText, style = MaterialTheme.typography.bodySmall)
    }
}

/** A problem with the whole form (it couldn't be saved): a soft red banner with the reason. */
@Composable
fun FormErrorBanner(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.DangerTint)
            .border(1.dp, Brand.DangerText.copy(alpha = 0.25f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusGlyph(com.tenura.app.domain.RentStatus.OVERDUE, 16.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = Brand.DangerText, style = MaterialTheme.typography.bodyMedium)
    }
}
