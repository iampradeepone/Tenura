package com.tenura.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tenura.app.ui.theme.Brand

/**
 * A tenant row you can swipe: right for "Got paid", left for "Remind". The row springs back after the action;
 * nothing is removed. TalkBack users get the same two actions from the row's actions menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TenantSwipeRow(
    onGotPaid: (() -> Unit)?,
    onRemind: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val paid by rememberUpdatedState(onGotPaid)
    val remind by rememberUpdatedState(onRemind)
    // The swipe state can report the same swipe more than once; act on it once.
    val lastFired = remember { longArrayOf(0L) }
    fun fire(action: (() -> Unit)?) {
        val now = System.currentTimeMillis()
        if (action == null || now - lastFired[0] < 700) return
        lastFired[0] = now
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        action()
    }
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> fire(paid)
                SwipeToDismissBoxValue.EndToStart -> fire(remind)
                SwipeToDismissBoxValue.Settled -> Unit
            }
            false // always spring back
        },
        positionalThreshold = { distance -> distance * 0.32f },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = onGotPaid != null,
        enableDismissFromEndToStart = onRemind != null,
        modifier = modifier.semantics {
            customActions = listOfNotNull(
                onGotPaid?.let { CustomAccessibilityAction("Got paid") { it(); true } },
                onRemind?.let { CustomAccessibilityAction("Send reminder") { it(); true } },
            )
        },
        backgroundContent = {
            val toRight = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val toLeft = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val reveal by animateFloatAsState(if (toRight || toLeft) 1f else 0f, label = "swipe")
            Row(
                Modifier.fillMaxSize().clip(MaterialTheme.shapes.large)
                    .background(if (toLeft) Brand.SuccessTint else Brand.TealTint).padding(horizontal = 20.dp)
                    .graphicsLayer { alpha = reveal },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (toLeft) Arrangement.End else Arrangement.Start,
            ) {
                if (toRight) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Brand.TealLink, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Got paid", style = MaterialTheme.typography.labelLarge, color = Brand.TealLink)
                } else if (toLeft) {
                    Text("Remind", style = MaterialTheme.typography.labelLarge, color = Brand.SuccessText)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Brand.SuccessText, modifier = Modifier.size(20.dp))
                }
            }
        },
    ) { content() }
}
