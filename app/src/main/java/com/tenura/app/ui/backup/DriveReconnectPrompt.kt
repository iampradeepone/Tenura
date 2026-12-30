package com.tenura.app.ui.backup

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenura.app.TenuraApp
import com.tenura.app.data.BackupTarget
import com.tenura.app.data.drive.DriveAuth
import com.tenura.app.domain.DriveReconnect
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.ui.components.premiumShadow
import com.tenura.app.ui.theme.Brand
import com.tenura.app.work.AutoBackupWorker
import com.tenura.app.work.Notifier
import kotlinx.coroutines.launch

/**
 * Quietly checks, when the app is opened, whether Google still lets Tenura use its Drive folder. Google shows no
 * screen for this; it only answers "yes, here's access" or "the owner must confirm". Runs at most every 30 minutes.
 */
suspend fun checkDrivePermissionQuietly(context: Context) {
    val container = (context.applicationContext as TenuraApp).container
    val backup = container.autoBackup.state.value
    val link = container.driveLink
    val account = link.account.value
    if (!backup.enabled || backup.target != BackupTarget.DRIVE || account.isNullOrBlank()) return
    val now = System.currentTimeMillis()
    if (!DriveReconnect.checkDue(link.lastCheck, now) && !link.needsReconnect.value) return
    val result = runCatching { DriveAuth.authorize(context, account) }.getOrNull() ?: return   // offline: try next time
    link.recordCheck(now)
    if (result.hasResolution() || result.accessToken == null) {
        link.markNeedsReconnect()
    } else if (link.needsReconnect.value) {
        // Permission came back by itself (e.g. granted on another screen): resume and catch up straight away.
        link.markConnected()
        Notifier.clearBackupProblem(context)
        AutoBackupWorker.runNow(context)
    }
}

/**
 * The one-tap "Reconnect Google Drive" card, shown over any screen when Google has withdrawn permission.
 * Reconnect opens Google's own confirmation; once granted, the missed backup runs right away.
 */
@Composable
fun DriveReconnectPrompt() {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as TenuraApp).container }
    val needs by container.driveLink.needsReconnect.collectAsStateWithLifecycle()
    val snoozedUntil by container.driveLink.snoozedUntil.collectAsStateWithLifecycle()
    val backup by container.autoBackup.state.collectAsStateWithLifecycle()
    val account by container.driveLink.account.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }

    fun resumed() {
        container.driveLink.markConnected()
        Notifier.clearBackupProblem(context)
        AutoBackupWorker.runNow(context)
        UndoCenter.say("Google Drive reconnected · backing up now")
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        working = false
        val read = runCatching { DriveAuth.fromIntent(context, result.data) }
        if (read.getOrNull()?.accessToken != null) resumed()
        else UndoCenter.say(DriveAuth.failureMessage(result.resultCode, read.exceptionOrNull()) + " You can also reconnect in Settings › Automatic backup.")
    }

    // Look quietly whenever this is first shown (e.g. coming back from Google's screen on another path).
    LaunchedEffect(Unit) { checkDrivePermissionQuietly(context) }

    val driveOn = backup.enabled && backup.target == BackupTarget.DRIVE
    if (!DriveReconnect.shouldPrompt(driveOn, needs, snoozedUntil, System.currentTimeMillis())) return

    Dialog(onDismissRequest = { container.driveLink.snoozeUntil(System.currentTimeMillis() + DriveReconnect.SNOOZE_MS) }) {
        Column(
            Modifier.fillMaxWidth().premiumShadow(RoundedCornerShape(28.dp), 18.dp).clip(RoundedCornerShape(28.dp))
                .background(Brand.Card).padding(24.dp).testTag("drive_reconnect"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Brand.TealTint), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Brand.TealLink, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("Reconnect Google Drive", style = MaterialTheme.typography.titleLarge, color = Brand.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "Google needs you to confirm Tenura's access to its backup folder again, so nightly backups are paused. " +
                    "Your records are safe on this phone.",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(Brand.BrassTint).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    DriveReconnect.lastBackupLine(backup.lastVerified ?: 0L, System.currentTimeMillis()) + (account?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = Brand.BrassText, textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("drive_reconnect_last"),
                )
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                if (working) "Opening Google…" else "Reconnect",
                {
                    if (working) return@PrimaryButton
                    working = true
                    scope.launch {
                        val result = runCatching { DriveAuth.authorize(context, account) }.getOrNull()
                        when {
                            result == null -> { working = false; UndoCenter.say("Couldn't reach Google. Check the internet and try again.") }
                            !result.hasResolution() && result.accessToken != null -> { working = false; resumed() }
                            result.pendingIntent != null -> launcher.launch(IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build())
                            else -> { working = false; UndoCenter.say("Google sign-in isn't available on this phone") }
                        }
                    }
                },
                Modifier.fillMaxWidth().testTag("drive_reconnect_go"),
            )
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                "Later",
                { container.driveLink.snoozeUntil(System.currentTimeMillis() + DriveReconnect.SNOOZE_MS) },
                Modifier.fillMaxWidth().testTag("drive_reconnect_later"),
                tone = ButtonTone.Neutral,
            )
        }
    }
}
