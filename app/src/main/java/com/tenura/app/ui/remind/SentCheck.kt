package com.tenura.app.ui.remind

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.theme.Brand

/**
 * WhatsApp can't tell Tenura whether a message was sent, so ask when the owner comes back. Call the returned function
 * once a tenant's chat has opened; [onSent] runs only after "Yes, sent". Survives rotation and the app lock.
 */
@Composable
fun rememberSentCheck(onSent: (leaseId: Long, amount: Long) -> Unit): (leaseId: Long, amount: Long, tenantName: String) -> Unit {
    var leaseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var amount by rememberSaveable { mutableStateOf(0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var left by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onEvent by rememberUpdatedState { event: Lifecycle.Event ->
        if (leaseId != null) {
            if (event == Lifecycle.Event.ON_PAUSE) left = true
            if (event == Lifecycle.Event.ON_RESUME && left) asking = true
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> onEvent(event) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    fun clear() { leaseId = null; left = false; asking = false }
    val id = leaseId
    if (asking && id != null) {
        AppSheet(
            onDismiss = { clear() }, title = "Did you send it?", testTag = "sent_check",
            primaryLabel = "Yes, sent", onPrimary = { onSent(id, amount); clear() }, secondaryLabel = "Not sent",
        ) {
            Text(
                "$name is marked as reminded only if the WhatsApp message went out.",
                style = MaterialTheme.typography.bodyLarge, color = Brand.Muted,
            )
        }
    }
    return { newLease, newAmount, tenantName -> clear(); leaseId = newLease; amount = newAmount; name = tenantName }
}
