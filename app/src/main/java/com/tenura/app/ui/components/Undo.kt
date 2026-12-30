package com.tenura.app.ui.components

import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenura.app.domain.UndoQueue
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * App-wide "Deleted · Undo" bar. Deleting (or reversing) happens at once and this offers a way back,
 * instead of asking "Are you sure?" first.
 *
 * [undo] puts things back; [finalise] runs when the chance to undo has passed (e.g. erasing a document's file,
 * which is kept until then). It lives for the whole app, so the bar can follow you to the previous screen.
 */
object UndoCenter {
    class Action(val undo: suspend () -> Unit, val restoredMessage: String, val finalise: suspend () -> Unit)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queue = UndoQueue<Action>()
    private val _current = MutableStateFlow<UndoQueue.Entry<Action>?>(null)
    val current: StateFlow<UndoQueue.Entry<Action>?> = _current.asStateFlow()

    /** "Expense deleted · Undo". */
    fun offer(message: String, restoredMessage: String, finalise: suspend () -> Unit = {}, undo: suspend () -> Unit) =
        post(message, Action(undo, restoredMessage, finalise))

    /** A plain message on the same bar (no Undo button). */
    fun say(message: String) = post(message, null)

    private fun post(message: String, action: Action?) {
        val (entry, previous) = queue.offer(message, action)
        previous?.payload?.let { scope.launch { runCatching { it.finalise() } } }
        _current.value = entry
    }

    fun undo(id: Long) {
        val action = queue.take(id)?.payload ?: return clear(id)
        _current.value = null
        scope.launch {
            val ok = runCatching { action.undo() }
            if (queue.current == null) {
                say(if (ok.isSuccess) action.restoredMessage else "Couldn't undo: " + (ok.exceptionOrNull()?.message ?: "something went wrong"))
            }
        }
    }

    /** The bar timed out or was swiped away: the change is final now. */
    fun expire(id: Long) {
        val entry = queue.take(id) ?: return
        _current.value = null
        entry.payload?.let { scope.launch { runCatching { it.finalise() } } }
    }

    private fun clear(id: Long) { if (_current.value?.id == id) _current.value = null }
}

/** Shows [UndoCenter]'s bar. Placed once, in the app's Scaffold, so it sits above the bottom bar and the FAB. */
@Composable
fun UndoSnackbarHost(modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    val entry by UndoCenter.current.collectAsStateWithLifecycle()
    LaunchedEffect(entry?.id) {
        val e = entry ?: run { host.currentSnackbarData?.dismiss(); return@LaunchedEffect }
        host.currentSnackbarData?.dismiss()
        if (e.payload == null) {
            launch { delay(4_000); UndoCenter.expire(e.id) }
            host.showSnackbar(e.message, duration = SnackbarDuration.Indefinite, withDismissAction = true)
            UndoCenter.expire(e.id)
        } else {
            launch { delay(UndoQueue.SHOW_MS); host.currentSnackbarData?.dismiss() }
            when (host.showSnackbar(e.message, actionLabel = "Undo", duration = SnackbarDuration.Indefinite, withDismissAction = true)) {
                SnackbarResult.ActionPerformed -> UndoCenter.undo(e.id)
                SnackbarResult.Dismissed -> UndoCenter.expire(e.id)
            }
        }
    }
    SnackbarHost(host, modifier.testTag("undo_bar")) { data -> AppSnackbar(data) }
}

/**
 * The app's one message bar: dark with white text in both themes, rounded like the cards, a brass action and a
 * brass accent on the left. Used for Undo and for every screen's short confirmations ("Saved", "Copied").
 */
@Composable
fun AppSnackbar(data: androidx.compose.material3.SnackbarData) {
    Snackbar(
        data,
        modifier = Modifier.padding(horizontal = 4.dp)
            .drawWithContent {
                drawContent()
                // Material keeps 12 dp around the bar itself; the accent follows the bar's rounded left edge.
                val inset = 12.dp.toPx()
                val bar = androidx.compose.ui.geometry.RoundRect(
                    inset, inset, size.width - inset, size.height - inset, androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                )
                clipPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(bar) }) {
                    drawRect(Brand.Brass, androidx.compose.ui.geometry.Offset(inset, inset), androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height - 2 * inset))
                }
            },
        shape = RoundedCornerShape(16.dp),
        containerColor = Color(0xFF16262B),
        contentColor = Color.White,
        actionColor = Brand.Brass,
        dismissActionContentColor = Color.White.copy(alpha = 0.8f),
    )
}

/** A screen's own message bar, in the [AppSnackbar] style. */
@Composable
fun AppSnackbarHost(host: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(host, modifier) { data -> AppSnackbar(data) }
}
