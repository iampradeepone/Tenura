package com.tenura.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tenura.app.CrashReports
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.theme.Brand

/** After a crash, offers the saved report once: copy or share it to the developer, or dismiss. */
@Composable
fun CrashReportPrompt() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashReports.read(context)) }
    val text = report ?: return
    val clipboard = LocalClipboardManager.current
    fun done() { CrashReports.clear(context); report = null }
    Dialog(onDismissRequest = ::done) {
        Column(
            Modifier.fillMaxWidth().premiumShadow(RoundedCornerShape(28.dp), 18.dp).clip(RoundedCornerShape(28.dp))
                .background(Brand.Card).padding(24.dp).testTag("crash_report"),
        ) {
            Text("Tenura closed unexpectedly", style = MaterialTheme.typography.titleLarge, color = Brand.Ink)
            Spacer(Modifier.height(6.dp))
            Text(
                "Sorry about that. Your records are safe. Sharing the report with the developer helps fix it quickly.",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text.lineSequence().drop(5).firstOrNull { it.isNotBlank() }.orEmpty().take(160),
                style = MaterialTheme.typography.labelSmall, color = Brand.Muted,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Brand.Segment).padding(8.dp),
            )
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Share report", { Sharing.shareText(context, text, "Share crash report"); done() }, Modifier.fillMaxWidth().testTag("crash_share"))
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Copy report", {
                clipboard.setText(AnnotatedString(text)); UndoCenter.say("Crash report copied"); done()
            }, Modifier.fillMaxWidth().testTag("crash_copy"))
            Spacer(Modifier.height(4.dp))
            LinkButton("Dismiss", ::done, Modifier.fillMaxWidth(), tone = ButtonTone.Neutral)
        }
    }
}
