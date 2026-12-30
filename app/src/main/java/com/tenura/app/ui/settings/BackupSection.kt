package com.tenura.app.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tenura.app.domain.BackupSummary
import com.tenura.app.domain.DriveBackupPolicy
import com.tenura.app.domain.RemoteBackup
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.AppSwitch
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.ConfirmDialog
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.premiumShadow
import com.tenura.app.ui.theme.Brand

// =====================================================================================
//  Settings › Backup: one section with a status line ("am I safe?"), a Google Drive card and a Backup file card.
//  Both cards share one shape: what it is, its state, one main action. Nightly backup goes to one place, so
//  turning on "every night" in one card turns it off in the other (the screen says so).
// =====================================================================================

/** Everything the Google Drive card shows. */
internal data class DriveCardState(
    val account: String?,
    val nightlyOn: Boolean,
    /** Nightly backup currently saves a file instead. */
    val nightlyToFile: Boolean,
    val paused: Boolean,
    val busy: Boolean,
    val busyLabel: String?,
    val backupsCount: Int?,
    val message: String?,
    val setupHelp: String?,
)

/** Everything the Backup file card shows. */
internal data class FileCardState(
    val documentsSize: String,
    val nightlyOn: Boolean,
    /** Nightly backup currently goes to Google Drive instead. */
    val nightlyToDrive: Boolean,
    val fileName: String,
    val lastSaved: Long?,
    val busy: Boolean,
    val restoring: Boolean,
)

@Composable
internal fun BackupSection(
    line: BackupSummary.Line,
    drive: DriveCardState,
    file: FileCardState,
    onConnect: () -> Unit,
    onChangeAccount: () -> Unit,
    onDriveNightly: (Boolean) -> Unit,
    onBackUpNow: () -> Unit,
    onOpenBackups: () -> Unit,
    onSaveFile: () -> Unit,
    onFileNightly: (Boolean) -> Unit,
    onRestoreFile: () -> Unit,
    modifier: Modifier = Modifier,
    /** Nightly backup or rent notifications are on, so the battery setting matters. */
    showBackgroundNotice: Boolean = false,
) {
    Column(modifier.fillMaxWidth().testTag("backup_section"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Backup", style = MaterialTheme.typography.labelLarge, color = Brand.Muted,
            modifier = Modifier.padding(start = 6.dp).semantics { heading() },
        )
        BackupStatusLine(line)
        if (showBackgroundNotice) BackgroundAccessNotice()
        DriveBackupCard(drive, onConnect, onChangeAccount, onDriveNightly, onBackUpNow, onOpenBackups)
        FileBackupCard(file, onSaveFile, onFileNightly, onRestoreFile)
    }
}

/** The answer to "am I safe?": green when a recent backup is confirmed, amber for a nudge, red when it's stuck. */
@Composable
internal fun BackupStatusLine(line: BackupSummary.Line, modifier: Modifier = Modifier) {
    val (fg, sub, bg) = when (line.tone) {
        BackupSummary.Tone.GOOD -> Triple(Brand.SuccessText, Brand.Ink.copy(alpha = 0.75f), Brand.SuccessTint)
        BackupSummary.Tone.WARN -> Triple(Brand.BrassText, Brand.Ink.copy(alpha = 0.75f), Brand.BrassTint)
        BackupSummary.Tone.BAD -> Triple(Brand.DangerText, Brand.Ink.copy(alpha = 0.75f), Brand.DangerTint)
    }
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg).padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {}.testTag("backup_status_line"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Brand.Card), contentAlignment = Alignment.Center) {
            StrokeIcon(fg, 20.dp) { c, s -> drawShield(c, s, ok = line.tone == BackupSummary.Tone.GOOD) }
        }
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line.title, style = MaterialTheme.typography.titleSmall, color = fg, modifier = Modifier.testTag("backup_status_title"))
            Text(line.detail, style = MaterialTheme.typography.bodySmall, color = sub)
        }
    }
}

@Composable
private fun BackupCardShell(tag: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().premiumShadow(RoundedCornerShape(22.dp), 6.dp).clip(RoundedCornerShape(22.dp))
            .background(Brand.Card).animateContentSize().testTag(tag),
        content = content,
    )
}

@Composable
private fun CardHeader(title: String, subtitle: String, iconBg: Color, icon: @Composable () -> Unit, pill: PillLook? = null, pillTag: String = "") {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(iconBg), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        pill?.let { Pill(it.text, it.fg, it.bg, pillTag) }
    }
}

private data class PillLook(val text: String, val fg: Color, val bg: Color)

@Composable
private fun Pill(text: String, fg: Color, bg: Color, tag: String) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 9.dp, vertical = 5.dp).testTag(tag),
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, enabled: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Switch, onClickLabel = title) { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Spacer(Modifier.width(12.dp))
        AppSwitch(checked, { if (enabled) onChange(it) }, title, Modifier.testTag(tag))
    }
}

@Composable
private fun CardDivider() = Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(Brand.Line))

// ------------------------------------------------------------------ Google Drive

@Composable
internal fun DriveBackupCard(
    s: DriveCardState,
    onConnect: () -> Unit,
    onChangeAccount: () -> Unit,
    onNightly: (Boolean) -> Unit,
    onBackUpNow: () -> Unit,
    onOpenBackups: () -> Unit,
) {
    val connected = !s.account.isNullOrBlank()
    BackupCardShell("drive_card") {
        CardHeader(
            "Google Drive", "A private folder only Tenura can open", Brand.TealTint,
            icon = { StrokeIcon(Brand.TealLink, 22.dp) { c, sz -> drawCloud(c, sz) } },
            pill = when {
                !connected -> PillLook("Not connected", Brand.Muted, Brand.Segment)
                s.paused && s.nightlyOn -> PillLook("Paused", Brand.DangerText, Brand.DangerTint)
                s.nightlyOn -> PillLook("On", Brand.SuccessText, Brand.SuccessTint)
                else -> PillLook("Off", Brand.Muted, Brand.Segment)
            },
            pillTag = "drive_pill",
        )
        if (!connected) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Benefit("Backs up every night by itself")
                Benefit("Tenura sees only its own folder, nothing else in your Drive")
                Benefit("Move to a new phone in one tap")
            }
            PrimaryButton(
                if (s.busy) s.busyLabel ?: "Connecting…" else "Connect Google Drive", onConnect,
                Modifier.padding(16.dp).fillMaxWidth().testTag("backup_connect"), enabled = !s.busy,
            )
        } else {
            // The account the backups go to.
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Background)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(Brand.Teal), contentAlignment = Alignment.Center) {
                    Text(s.account.orEmpty().take(1).uppercase(), style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    s.account.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("drive_account"),
                )
                LinkButton("Change", onChangeAccount, enabled = !s.busy)
            }
            if (s.paused && s.nightlyOn) {
                Text(
                    "Google needs you to confirm Tenura's access again. One tap, then the missed backup runs.",
                    style = MaterialTheme.typography.bodyMedium, color = Brand.Ink,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
            } else {
                SwitchRow(
                    "Back up every night",
                    when {
                        s.nightlyOn -> "Around 2 AM, when the phone is idle"
                        s.nightlyToFile -> "Off · a backup file is saved every night instead"
                        else -> "Off"
                    },
                    s.nightlyOn, !s.busy, "auto_backup_switch", onNightly,
                )
                CardDivider()
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    when {
                        s.busy -> s.busyLabel ?: "Working…"
                        s.paused && s.nightlyOn -> "Reconnect"
                        else -> "Back up now"
                    },
                    onBackUpNow, Modifier.weight(1f).testTag("backup_now"), enabled = !s.busy,
                )
                SecondaryButton(
                    s.backupsCount?.let { "Backups ($it)" } ?: "Backups", onOpenBackups,
                    Modifier.weight(1f).testTag("backup_open"), enabled = !s.busy, tone = ButtonTone.Teal,
                )
            }
            Text(
                "Each backup is checked against the phone's copy. Restore from the Backups list.",
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
        s.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.TealLink,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).testTag("backup_card_message"))
        }
        s.setupHelp?.let { com.tenura.app.ui.backup.DriveSetupHelp(it, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) }
    }
}

@Composable
private fun Benefit(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        StrokeIcon(Brand.SuccessText, 16.dp, Modifier.padding(top = 2.dp)) { c, s -> drawTick(c, s) }
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
    }
}

// ------------------------------------------------------------------ Backup file

@Composable
internal fun FileBackupCard(
    s: FileCardState,
    onSave: () -> Unit,
    onNightly: (Boolean) -> Unit,
    onRestore: () -> Unit,
) {
    BackupCardShell("file_card") {
        CardHeader(
            "Backup file", "Everything in one file you keep yourself", Brand.BrassTint,
            icon = { StrokeIcon(Brand.BrassText, 22.dp) { c, sz -> drawFile(c, sz) } },
            pill = if (s.nightlyOn) PillLook("Nightly", Brand.SuccessText, Brand.SuccessTint) else null,
            pillTag = "file_pill",
        )
        Text(
            "Records, receipts and ${s.documentsSize} of documents. Keep it on a pen drive, in email or another cloud.",
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 16.dp),
        )
        SecondaryButton(
            "Save a backup file", onSave, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().testTag("row_save_file"),
            enabled = !s.busy, tone = ButtonTone.Neutral,
        )
        Spacer(Modifier.height(4.dp))
        SwitchRow(
            "Save a file every night",
            when {
                s.nightlyOn -> "On · ${s.fileName.ifBlank { "your chosen file" }}"
                s.nightlyToDrive -> "Off · nightly backup goes to Google Drive"
                else -> "Off · you choose where the file goes"
            },
            s.nightlyOn, !s.busy, "backup_to_file", onNightly,
        )
        if (s.nightlyOn && s.lastSaved != null) {
            Text(
                "Last file saved ${BackupSummary.whenText(s.lastSaved)}",
                style = MaterialTheme.typography.labelMedium, color = Brand.SuccessText,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brand.SuccessTint).padding(horizontal = 10.dp, vertical = 7.dp).testTag("last_file_saved"),
            )
        }
        CardDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(enabled = !s.busy, onClickLabel = "Restore from a file", onClick = onRestore)
                .padding(horizontal = 16.dp, vertical = 12.dp).testTag("settings_restore_file"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StrokeIcon(Brand.TealLink, 20.dp) { c, sz -> drawRestore(c, sz) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (s.restoring) "Restoring…" else "Restore from a file", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
                Text("Replaces the records on this phone", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            if (s.restoring) CircularProgressIndicator(Modifier.size(18.dp), color = Brand.TealLink, strokeWidth = 2.dp)
            else StrokeIcon(Brand.Muted, 16.dp) { c, sz -> drawChevron(c, sz) }
        }
    }
}

// ------------------------------------------------------------------ Backups on Google Drive (sheet)

@Composable
internal fun DriveBackupsSheet(
    account: String?,
    backups: List<RemoteBackup>?,
    loading: Boolean,
    busy: Boolean,
    onRestore: (RemoteBackup) -> Unit,
    onDismiss: () -> Unit,
) {
    var confirm by remember { mutableStateOf<RemoteBackup?>(null) }
    AppSheet(
        onDismiss = onDismiss, title = "Backups on Google Drive",
        subtitle = listOfNotNull(account, "the newest ${DriveBackupPolicy.KEEP} are kept").joinToString(" · "),
        primaryLabel = "Close", onPrimary = onDismiss, secondaryLabel = null, testTag = "drive_backups_sheet",
    ) {
        when {
            backups == null || (loading && backups.isEmpty()) -> Row(
                Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Brand.TealLink, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Checking Google Drive…", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            }
            backups.isEmpty() -> Text("No backups on Google Drive yet. Tap Back up now to make the first one.",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.padding(vertical = 12.dp))
            else -> Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brand.Background).testTag("drive_backups"),
            ) {
                backups.forEachIndexed { i, b ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(BackupSummary.whenText(b.modifiedMillis).replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                            Text(
                                (if (i == 0) "Latest · " else "") + DriveBackupPolicy.describe(b).substringAfter(" · ", ""),
                                style = MaterialTheme.typography.bodySmall, color = if (i == 0) Brand.SuccessText else Brand.Muted,
                            )
                        }
                        SecondaryButton("Restore", { confirm = b }, Modifier.testTag("restore_$i"), enabled = !busy, tone = ButtonTone.Teal, compact = true)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.BrassTint).padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            StrokeIcon(Brand.BrassText, 18.dp) { c, s -> drawAlert(c, s) }
            Spacer(Modifier.width(10.dp))
            Text("Restoring replaces the records on this phone with the backup you pick. The app restarts afterwards.",
                style = MaterialTheme.typography.bodySmall, color = Brand.Ink)
        }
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

// ------------------------------------------------------------------ small line icons (drawn, so they match)

@Composable
private fun StrokeIcon(color: Color, size: Dp, modifier: Modifier = Modifier, draw: DrawScope.(Color, Float) -> Unit) {
    Canvas(modifier.size(size)) { draw(color, this.size.minDimension) }
}

private fun DrawScope.line(color: Color, s: Float) = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawCloud(c: Color, s: Float) {
    val p = Path().apply {
        moveTo(s * 0.29f, s * 0.76f); lineTo(s * 0.71f, s * 0.76f)
        cubicTo(s * 0.92f, s * 0.76f, s * 0.95f, s * 0.46f, s * 0.74f, s * 0.43f)
        cubicTo(s * 0.70f, s * 0.22f, s * 0.40f, s * 0.18f, s * 0.30f, s * 0.38f)
        cubicTo(s * 0.10f, s * 0.38f, s * 0.06f, s * 0.74f, s * 0.29f, s * 0.76f)
        close()
    }
    drawPath(p, c, style = line(c, s))
}

private fun DrawScope.drawFile(c: Color, s: Float) {
    val p = Path().apply {
        moveTo(s * 0.58f, s * 0.13f); lineTo(s * 0.29f, s * 0.13f); lineTo(s * 0.29f, s * 0.87f); lineTo(s * 0.75f, s * 0.87f); lineTo(s * 0.75f, s * 0.31f); close()
        moveTo(s * 0.58f, s * 0.13f); lineTo(s * 0.58f, s * 0.31f); lineTo(s * 0.75f, s * 0.31f)
        moveTo(s * 0.52f, s * 0.47f); lineTo(s * 0.52f, s * 0.70f)
        moveTo(s * 0.42f, s * 0.61f); lineTo(s * 0.52f, s * 0.71f); lineTo(s * 0.62f, s * 0.61f)
    }
    drawPath(p, c, style = line(c, s))
}

private fun DrawScope.drawShield(c: Color, s: Float, ok: Boolean) {
    val p = Path().apply {
        moveTo(s * 0.5f, s * 0.12f); lineTo(s * 0.83f, s * 0.25f); lineTo(s * 0.83f, s * 0.5f)
        cubicTo(s * 0.83f, s * 0.71f, s * 0.68f, s * 0.84f, s * 0.5f, s * 0.88f)
        cubicTo(s * 0.32f, s * 0.84f, s * 0.17f, s * 0.71f, s * 0.17f, s * 0.5f)
        lineTo(s * 0.17f, s * 0.25f); close()
    }
    drawPath(p, c, style = line(c, s))
    if (ok) {
        drawPath(Path().apply { moveTo(s * 0.36f, s * 0.5f); lineTo(s * 0.46f, s * 0.6f); lineTo(s * 0.65f, s * 0.4f) }, c, style = line(c, s))
    } else {
        drawLine(c, Offset(s * 0.5f, s * 0.34f), Offset(s * 0.5f, s * 0.55f), s * 0.09f, StrokeCap.Round)
        drawCircle(c, s * 0.05f, Offset(s * 0.5f, s * 0.68f))
    }
}

private fun DrawScope.drawTick(c: Color, s: Float) =
    drawPath(Path().apply { moveTo(s * 0.2f, s * 0.52f); lineTo(s * 0.4f, s * 0.72f); lineTo(s * 0.8f, s * 0.3f) }, c, style = Stroke(s * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun DrawScope.drawRestore(c: Color, s: Float) {
    drawArc(c, -200f, 290f, false, Offset(s * 0.14f, s * 0.14f), androidx.compose.ui.geometry.Size(s * 0.72f, s * 0.72f), style = line(c, s))
    drawPath(Path().apply { moveTo(s * 0.12f, s * 0.2f); lineTo(s * 0.14f, s * 0.42f); lineTo(s * 0.36f, s * 0.4f) }, c, style = line(c, s))
}

private fun DrawScope.drawChevron(c: Color, s: Float) =
    drawPath(Path().apply { moveTo(s * 0.38f, s * 0.22f); lineTo(s * 0.66f, s * 0.5f); lineTo(s * 0.38f, s * 0.78f) }, c, style = Stroke(s * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun DrawScope.drawAlert(c: Color, s: Float) {
    drawCircle(c, s * 0.4f, Offset(s / 2, s / 2), style = line(c, s))
    drawLine(c, Offset(s * 0.5f, s * 0.3f), Offset(s * 0.5f, s * 0.54f), s * 0.09f, StrokeCap.Round)
    drawCircle(c, s * 0.05f, Offset(s * 0.5f, s * 0.68f))
}

/**
 * Shown while Android may hold back Tenura's background work (battery "Optimized" or "Restricted"): nightly backups
 * and 9 AM rent notifications can then wait until the app is opened. Opens App info, where Battery › Unrestricted
 * lets them run on time. Disappears once allowed.
 */
@Composable
internal fun BackgroundAccessNotice(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    fun allowed(): Boolean {
        val power = context.getSystemService(android.os.PowerManager::class.java) ?: return true
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }
    var unrestricted by remember { mutableStateOf(allowed()) }
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) unrestricted = allowed()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (unrestricted) return
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brand.BrassTint).padding(14.dp).testTag("background_access"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            StrokeIcon(Brand.BrassText, 18.dp, Modifier.padding(top = 2.dp)) { c, s -> drawAlert(c, s) }
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Let Tenura run on time", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text(
                    "Android is saving battery by holding back Tenura, so nightly backups and 9 AM rent reminders may wait " +
                        "until you open the app. In App info, open Battery and choose Unrestricted.",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Ink.copy(alpha = 0.8f),
                )
            }
        }
        SecondaryButton(
            "Open App info", {
                runCatching {
                    context.startActivity(
                        android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(android.net.Uri.fromParts("package", context.packageName, null))
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
            Modifier.fillMaxWidth().testTag("background_access_open"), tone = ButtonTone.Neutral, compact = true,
        )
    }
}
