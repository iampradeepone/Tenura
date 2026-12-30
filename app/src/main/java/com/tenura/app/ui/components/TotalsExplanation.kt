package com.tenura.app.ui.components

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.tenura.app.ui.theme.Brand

/**
 * A small ⓘ beside a hero's main figure. Tapping it explains how Home and Money count their totals.
 * The touch target is 40 dp even though the circle is small.
 */
@Composable
fun TotalsInfoButton(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(
        modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = "How totals work", role = Role.Button) { open = true }
            .semantics { contentDescription = "How totals work" }.testTag("totals_explanation"),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(20.dp).border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("i", color = Color.White, style = MaterialTheme.typography.labelMedium) }
    }
    TotalsSheet(open) { open = false }
}

@Composable
private fun TotalsSheet(open: Boolean, onClose: () -> Unit) {
    if (open) {
        AppSheet(onDismiss = onClose, title = "How totals work", primaryLabel = "Done", onPrimary = onClose) {
            Text("Home shows how much of the selected month's bills has been paid. A payment received this month can cover bills from earlier months.", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
            Text("Money groups receipts by payment date, even when they cover earlier bills. Amounts recovered from deposits count when applied, and refunded advances reduce the total. Net income also subtracts expenses.", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
        }
    }
}

/**
 * A line of hero text that ends with the ⓘ. The ⓘ flows with the words, so when the text wraps it sits right after
 * the last word instead of staying pinned beside the first line.
 */
@Composable
fun TextWithTotalsInfo(text: String, color: Color, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val content = androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        append(" ")
        appendInlineContent("info", "[How totals work]")
    }
    val inline = mapOf(
        "info" to androidx.compose.foundation.text.InlineTextContent(
            androidx.compose.ui.text.Placeholder(
                width = androidx.compose.ui.unit.TextUnit(1.75f, androidx.compose.ui.unit.TextUnitType.Em),
                height = androidx.compose.ui.unit.TextUnit(1.75f, androidx.compose.ui.unit.TextUnitType.Em),
                placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter,
            ),
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().clip(CircleShape)
                    .clickable(onClickLabel = "How totals work", role = Role.Button) { open = true }
                    .semantics { contentDescription = "How totals work" }.testTag("totals_explanation"),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(18.dp).border(1.5.dp, color.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("i", color = color, style = MaterialTheme.typography.labelSmall) }
            }
        },
    )
    Text(content, color = color, style = style, inlineContent = inline, modifier = modifier)
    TotalsSheet(open) { open = false }
}
