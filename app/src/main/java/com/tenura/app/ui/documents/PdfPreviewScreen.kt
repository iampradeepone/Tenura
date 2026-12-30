package com.tenura.app.ui.documents

import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.UndoCenter
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tenura.app.receipt.PdfActions
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_PAGES = 30

/**
 * Shows a generated PDF exactly as it will look, page by page, before it goes anywhere.
 * Share (WhatsApp, email…), Save (Downloads, Drive…) or Print.
 */
@Composable
fun PdfPreviewScreen(path: String, title: String, shareText: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val file = File(path)
    val widthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx().toInt() }.coerceAtMost(1240)
    val pages by produceState<List<Bitmap>?>(null, path) {
        value = withContext(Dispatchers.IO) { runCatching { renderPdfPages(file, (widthPx * 1.5f).toInt().coerceAtMost(1600), MAX_PAGES) }.getOrDefault(emptyList()) }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val ok = runCatching { PdfActions.saveTo(context, file, uri) }.isSuccess
            UndoCenter.say(if (ok) "Saved" else "Couldn't save the PDF")
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B1F24)).testTag("pdf_preview")) {
        // ---- top bar
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val list = pages
                Text(
                    when {
                        list == null -> "Preparing preview…"
                        list.isEmpty() -> "Preview not available"
                        list.size == 1 -> "1 page · ${file.name}"
                        else -> "${list.size} pages · ${file.name}"
                    },
                    color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // ---- pages
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val list = pages
            when {
                list == null -> CircularProgressIndicator(color = Brand.Brass)
                list.isEmpty() -> Text("This PDF can't be shown here, but you can still share or save it.", color = Color.White, modifier = Modifier.padding(24.dp))
                else -> LazyColumn(
                    Modifier.fillMaxSize().testTag("pdf_preview_pages"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(list) { i, page ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Image(
                                page.asImageBitmap(), contentDescription = "Page ${i + 1}", contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(Color.White),
                            )
                            if (list.size > 1) {
                                Spacer(Modifier.height(6.dp))
                                Text("Page ${i + 1} of ${list.size}", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // ---- actions
        Column(Modifier.fillMaxWidth().background(Color(0xFF0F2A31)).navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Share", { Sharing.shareFile(context, file, "application/pdf", shareText, "Share $title") },
                Modifier.fillMaxWidth().testTag("pdf_share"), containerColor = Brand.Teal)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Save to phone", { save.launch(file.name) }, Modifier.weight(1f).testTag("pdf_save"), onDark = true)
                SecondaryButton("Print", { runCatching { PdfActions.print(context, file, title) }.onFailure { UndoCenter.say("Printing isn't available") } },
                    Modifier.weight(1f).testTag("pdf_print"), onDark = true)
            }
        }
    }
}
