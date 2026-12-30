package com.tenura.app.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.tenura.app.domain.WhatsAppText

/** WhatsApp-styled text (*bold*, _italic_, ```mono```) as it will look in the chat, without the markers. */
fun whatsAppStyled(text: String): AnnotatedString = buildAnnotatedString {
    WhatsAppText.runs(text).forEach { run ->
        when (run.style) {
            WhatsAppText.Style.PLAIN -> append(run.text)
            WhatsAppText.Style.BOLD -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(run.text) }
            WhatsAppText.Style.ITALIC -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(run.text) }
            WhatsAppText.Style.MONO -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(run.text) }
        }
    }
}

/** A message preview in a chat bubble, styled the way WhatsApp shows it. */
@Composable
fun WhatsAppPreviewText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val styled = remember(text) { whatsAppStyled(text) }
    Text(styled, style = style, color = color, modifier = modifier)
}
