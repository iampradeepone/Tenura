package com.tenura.app.ui.backup

import com.tenura.app.domain.DriveReconnect
import com.tenura.app.TenuraApp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.LinkButton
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.tenura.app.data.AutoBackupState
import com.tenura.app.data.BackupTarget
import com.tenura.app.domain.BackupFormat
import com.tenura.app.domain.DocumentRules
import com.tenura.app.domain.DriveBackupPolicy
import com.tenura.app.domain.RemoteBackup
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.AppSwitch
import com.tenura.app.ui.components.ConfirmDialog
import com.tenura.app.ui.components.LogoSeal
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.theme.Brand

/** Shows Google's account picker / consent screen whenever the view model asks for it. */
@Composable
fun DriveConsentHandler(state: DriveUiState, onResult: (Int, android.content.Intent?) -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { onResult(it.resultCode, it.data) }
    LaunchedEffect(state.consent) {
        state.consent?.let { launcher.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }
}

/** What the last backup achieved, in plain words: verified on Drive, only written to a file, failed, or never. */
data class BackupStatus(val title: String, val detail: String, val good: Boolean)

fun backupStatus(
    auto: AutoBackupState, account: String?, now: Long = System.currentTimeMillis(), needsReconnect: Boolean = false,
): BackupStatus = when {
    !auto.enabled -> BackupStatus("Automatic backup is off", "Choose a destination for nightly backups.", false)
    auto.target == BackupTarget.DRIVE && account.isNullOrBlank() -> BackupStatus("Not connected", "Connect your Google account to start.", false)
    auto.target == BackupTarget.DRIVE && needsReconnect -> BackupStatus(
        "Paused · reconnect Google Drive",
        "Google needs you to confirm access again. " + DriveReconnect.lastBackupLine(auto.lastVerified ?: 0L, now) + ".",
        false,
    )
    auto.lastError != null -> BackupStatus("Last backup failed", auto.lastError, false)
    auto.target == BackupTarget.DRIVE && auto.lastVerified != null -> BackupStatus(
        "Backed up to Google Drive · verified",
        "${DriveBackupPolicy.whenLabel(auto.lastVerified)} · ${DocumentRules.sizeLabel(auto.lastSizeBytes)}",
        !BackupFormat.isStale(auto.enabled, auto.lastVerified, auto.enabledAt, now),
    )
    auto.target == BackupTarget.FILE && auto.lastSuccess != null -> BackupStatus(
        "Saved to a file · upload not confirmed",
        BackupFormat.ageLabel(auto.lastSuccess, now) + ". Cloud upload depends on your file provider.",
        false,
    )
    else -> BackupStatus("Not backed up yet", "The first backup runs when the phone is online.", false)
}

/** The Google Drive part of Settings › Automatic backup. */
@Composable
fun DriveBackupPanel(
    auto: AutoBackupState,
    drive: DriveUiState,
    onChangeAccount: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onBackUpNow: () -> Unit,
    onCheck: () -> Unit,
    onRestore: (RemoteBackup) -> Unit,
) {
    val account = drive.account ?: return
    val context = LocalContext.current
    val needsReconnect by remember { (context.applicationContext as TenuraApp).container.driveLink.needsReconnect }.collectAsStateWithLifecycle()
    val status = backupStatus(auto, account, needsReconnect = needsReconnect)
    var confirm by remember { mutableStateOf<RemoteBackup?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusBox(status, Modifier.testTag("backup_status"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Google account", style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
                Text(account, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.testTag("drive_account"))
            }
            LinkButton("Change", onChangeAccount, enabled = !drive.busy)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Back up every night", style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.weight(1f))
            AppSwitch(auto.enabled, onToggle, "Back up every night", Modifier.testTag("auto_backup_switch"))
        }
        // When Google has withdrawn permission, the same button asks for it again and then backs up.
        PrimaryButton(if (drive.busy) busyLabel(drive.phase) else if (needsReconnect) "Reconnect and back up" else "Back up now", onBackUpNow, Modifier.fillMaxWidth().testTag("backup_now"), enabled = !drive.busy)
        SecondaryButton("See backups on Google Drive", onCheck, Modifier.fillMaxWidth().testTag("check_drive"), enabled = !drive.busy, tone = ButtonTone.Teal)
        drive.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.TealLink, modifier = Modifier.testTag("drive_message")) }
        drive.setupHelp?.let { DriveSetupHelp(it) }
        drive.backups?.let { list -> BackupList(list, drive.busy) { confirm = it } }
        Text(
            "The newest ${DriveBackupPolicy.KEEP} backups are kept. They don't appear in your Drive file list; you can see their size in " +
                "Google Drive › Settings › Manage apps. On a new phone, install the app and tap “Find my backup” on Home.",
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
        )
    }
    confirm?.let { b ->
        ConfirmDialog(
            title = "Restore this backup?",
            message = "From ${DriveBackupPolicy.describe(b)}. It replaces ALL current data and documents on this phone. The app will restart.",
            confirmLabel = "Restore",
            onConfirm = { confirm = null; onRestore(b) },
            onDismiss = { confirm = null },
        )
    }
}

internal fun busyLabel(phase: DrivePhase) = when (phase) {
    DrivePhase.CONNECTING -> "Connecting to Google…"
    DrivePhase.CHECKING -> "Checking Google Drive…"
    DrivePhase.BACKING_UP -> "Uploading and verifying…"
    DrivePhase.RESTORING -> "Restoring…"
    DrivePhase.IDLE -> ""
}

@Composable
private fun StatusBox(status: BackupStatus, modifier: Modifier = Modifier) {
    val (fg, bg, icon) = if (status.good) Triple(Brand.SuccessText, Brand.SuccessTint, Icons.Filled.CheckCircle)
    else Triple(Brand.BrassText, Brand.BrassTint, Icons.Filled.Warning)
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).padding(14.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(status.title, style = MaterialTheme.typography.titleSmall, color = fg)
            Text(status.detail, style = MaterialTheme.typography.bodySmall, color = Brand.Ink)
        }
    }
}

@Composable
private fun BackupList(list: List<RemoteBackup>, busy: Boolean, onRestore: (RemoteBackup) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("drive_backups"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (list.isEmpty()) "No backups on Google Drive yet" else "On Google Drive (${list.size})",
            style = MaterialTheme.typography.labelLarge, color = Brand.Ink,
        )
        list.forEachIndexed { i, b ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.Background).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (i == 0) "Latest backup" else "Earlier backup", style = MaterialTheme.typography.labelMedium, color = if (i == 0) Brand.SuccessText else Brand.Muted)
                    Text(DriveBackupPolicy.describe(b), style = MaterialTheme.typography.bodySmall, color = Brand.Ink)
                }
                LinkButton("Restore", { onRestore(b) }, Modifier.testTag("restore_$i"), enabled = !busy)
            }
        }
    }
}

/**
 * Shown on a fresh install (no data yet): like WhatsApp, offers to bring everything back from Google Drive.
 * If Android's own backup brought over the linked account, it's named, and the latest backup is looked up
 * without any prompt when permission already exists.
 */
@Composable
fun DriveRestoreCard(
    drive: DriveUiState,
    onFind: (chooseAccount: Boolean) -> Unit,
    onRestore: (RemoteBackup) -> Unit,
    modifier: Modifier = Modifier,
    onRestoreFile: (() -> Unit)? = null,
    restoringFile: Boolean = false,
) {
    var confirm by remember { mutableStateOf<RemoteBackup?>(null) }
    AppCard(modifier.fillMaxWidth().testTag("drive_restore_card"), padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Brand.Teal), contentAlignment = Alignment.Center) {
                LogoSeal(Modifier.size(36.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Moving from another phone?", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text(
                    if (onRestoreFile != null) "Bring back your records from Google Drive or a backup file."
                    else drive.account?.let { "Your backups may be on Google Drive ($it)." } ?: "Bring back your records from Google Drive.",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val list = drive.backups
        val latest = list?.firstOrNull()
        when {
            drive.busy || restoringFile -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Brand.TealLink)
                Spacer(Modifier.width(10.dp))
                Text(if (restoringFile) "Restoring backup…" else busyLabel(drive.phase), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
            }
            latest != null -> {
                Text("Backup found", style = MaterialTheme.typography.labelLarge, color = Brand.SuccessText)
                Text(DriveBackupPolicy.describe(latest), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.testTag("found_backup"))
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Restore this backup", { confirm = latest }, Modifier.fillMaxWidth().testTag("restore_latest"))
                if (list.size > 1) Text("${list.size - 1} earlier ${if (list.size == 2) "backup" else "backups"} also available in Settings.",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 6.dp))
            }
            list != null -> {
                Text("No backup found${drive.account?.let { " for $it" } ?: ""}.", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
                LinkButton("Try another Google account", { onFind(true) }, Modifier.testTag("try_other_account"))
            }
            else -> PrimaryButton("Find my backup", { onFind(false) }, Modifier.fillMaxWidth().testTag("find_backup"))
        }
        if (onRestoreFile != null) {
            LinkButton("Restore from file", onRestoreFile, Modifier.fillMaxWidth().testTag("restore_local_file"), enabled = !drive.busy && !restoringFile)
        }
        drive.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.DangerText, modifier = Modifier.padding(top = 6.dp)) }
        drive.setupHelp?.let { DriveSetupHelp(it, Modifier.padding(top = 6.dp)) }
    }
    confirm?.let { b ->
        ConfirmDialog(
            title = "Restore from Google Drive?",
            message = "This replaces the properties, tenants, payments, receipts and documents on this phone with the backup from ${DriveBackupPolicy.describe(b)}. The app will restart.",
            confirmLabel = "Restore",
            destructive = false,
            onConfirm = { confirm = null; onRestore(b) },
            onDismiss = { confirm = null },
        )
    }
}

/**
 * Shown when Google rejects this build's sign-in setup: the exact package name and signing SHA-1 to register as an
 * Android client in Google Cloud, with a Copy button.
 */
@Composable
fun DriveSetupHelp(details: String, modifier: Modifier = Modifier) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    Column(
        modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(Brand.Segment).padding(12.dp).testTag("drive_setup_help"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Register this build in Google Cloud", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
        Text(
            "Google Auth Platform › Clients › Create client › Android, with exactly these values (debug and release builds have different SHA-1s):",
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
        )
        Text(
            details, style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
            color = Brand.Ink, modifier = Modifier.testTag("drive_setup_details"),
        )
        com.tenura.app.ui.components.LinkButton("Copy details", {
            clipboard.setText(androidx.compose.ui.text.AnnotatedString(details))
            com.tenura.app.ui.components.UndoCenter.say("Package name and SHA-1 copied")
        })
    }
}
