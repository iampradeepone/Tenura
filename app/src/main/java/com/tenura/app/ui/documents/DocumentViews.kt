package com.tenura.app.ui.documents

import androidx.compose.foundation.border
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.SecondaryButton
import androidx.compose.foundation.layout.heightIn
import com.tenura.app.domain.TenantDetails
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tenura.app.domain.DocumentInfo
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.DocumentRules
import com.tenura.app.domain.Periods
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// ---------------------------------------------------------------- loading pictures

/** Small preview: photos decoded at reduced size, PDFs show their first page. */
suspend fun loadThumbnail(file: File, isPdf: Boolean, targetPx: Int): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        if (!file.exists()) return@runCatching null
        if (isPdf) renderPdfPages(file, targetPx, maxPages = 1).firstOrNull()
        else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
                inSampleSize = DocumentRules.sampleSize(bounds.outWidth.coerceAtLeast(1), bounds.outHeight.coerceAtLeast(1), targetPx)
            })
        }
    }.getOrNull()
}

/** Renders PDF pages to white-backed bitmaps [widthPx] wide. */
fun renderPdfPages(file: File, widthPx: Int, maxPages: Int = 40): List<Bitmap> {
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(pfd)
    try {
        val pages = mutableListOf<Bitmap>()
        for (i in 0 until minOf(renderer.pageCount, maxPages)) {
            val page = renderer.openPage(i)
            try {
                val height = (widthPx.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AndroidColor.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                pages += bmp
            } finally {
                page.close()
            }
        }
        return pages
    } finally {
        renderer.close()
        pfd.close()
    }
}

@Composable
fun DocumentThumbnail(file: File, isPdf: Boolean, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(null, file.path) { value = loadThumbnail(file, isPdf, 240) }
    // The outline keeps a mostly white page visible on the white card.
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(Brand.Segment).border(1.dp, Brand.Outline, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) {
            Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
        } else {
            Text(if (isPdf) "PDF" else "…", style = MaterialTheme.typography.titleMedium, color = Brand.Muted)
        }
        if (isPdf && b != null) {
            Text(
                "PDF", style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).clip(RoundedCornerShape(6.dp))
                    .background(Brand.DangerText).padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

// ---------------------------------------------------------------- ledger section

/** One checklist line: a tick when on file, otherwise an "Add" button. Recommended items use a softer style. */
@Composable
private fun ChecklistRow(
    label: String, have: Boolean, editable: Boolean, tag: String, recommended: Boolean = false, actionLabel: String = "Add", onAction: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 2.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        // pops briefly when a paper is added
        val pop by androidx.compose.animation.core.animateFloatAsState(
            if (have) 1f else 0.82f,
            androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 300f), label = "check_pop",
        )
        val todoBg = if (recommended) Brand.Segment else Brand.BrassTint
        val todoFg = if (recommended) Brand.Muted else Brand.BrassText
        Box(
            Modifier.size(26.dp).graphicsLayer { scaleX = pop; scaleY = pop }.clip(CircleShape).background(if (have) Brand.SuccessTint else todoBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (have) Icons.Filled.Check else Icons.Filled.Add, contentDescription = null,
                tint = if (have) Brand.SuccessText else todoFg, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.weight(1f))
        if (!have && editable) LinkButton(actionLabel, onAction)
        else if (have) Text("On file", style = MaterialTheme.typography.labelMedium, color = Brand.SuccessText)
    }
}

data class DocumentActions(
    val onAdd: (DocumentKind?) -> Unit = {},
    val onOpen: (Long) -> Unit = {},
)

/** Checklist of required and recommended papers (and the tenant's contact/emergency details), plus everything on file. */
@Composable
fun DocumentsSection(
    documents: List<DocumentInfo>,
    fileFor: (DocumentInfo) -> File,
    actions: DocumentActions,
    editable: Boolean,
    modifier: Modifier = Modifier,
    /** The tenant's details; when given, "Contact details" and "Emergency contact" are part of the checklist. */
    details: TenantDetails? = null,
    onEditDetails: () -> Unit = {},
) {
    val documentsByKind = documents.groupBy { it.kind }
    val present = documentsByKind.keys
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (documents.isNotEmpty()) {
            Text(
                "Documents on file", style = MaterialTheme.typography.titleMedium, color = Brand.Ink,
                modifier = Modifier.padding(top = 4.dp).semantics { heading() },
            )
            DocumentKind.entries.forEach { kind ->
                documentsByKind[kind]?.let { group ->
                    DocumentGroup(kind, group, fileFor, actions.onOpen)
                }
            }
        }
        AppCard(Modifier.fillMaxWidth().testTag("doc_checklist"), padding = 16.dp) {
            val missing = DocumentRules.missing(present)
            Text(
                if (missing.isEmpty()) "All required papers on file" else "${missing.size} required ${if (missing.size == 1) "paper" else "papers"} missing",
                style = MaterialTheme.typography.titleSmall, color = if (missing.isEmpty()) Brand.SuccessText else Brand.BrassText,
            )
            Spacer(Modifier.height(8.dp))
            DocumentKind.requiredKinds.forEach { kind ->
                ChecklistRow(kind.label, kind in present, editable, "check_${kind.name}") { actions.onAdd(kind) }
            }
            Spacer(Modifier.height(10.dp))
            Text("Recommended", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
            Spacer(Modifier.height(4.dp))
            DocumentKind.recommendedKinds.forEach { kind ->
                ChecklistRow(kind.label, kind in present, editable, "check_${kind.name}", recommended = true) { actions.onAdd(kind) }
            }
            if (details != null) {
                Spacer(Modifier.height(10.dp))
                Text("Details", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                Spacer(Modifier.height(4.dp))
                ChecklistRow("Contact details & permanent address", details.hasContactDetails, editable, "check_contact", recommended = true, actionLabel = "Edit", onAction = onEditDetails)
                ChecklistRow("Emergency contact", details.hasEmergencyContact, editable, "check_emergency", recommended = true, actionLabel = "Edit", onAction = onEditDetails)
            }
        }
        if (editable) {
            PrimaryButton("Add document", { actions.onAdd(null) }, Modifier.fillMaxWidth().testTag("add_document"))
        }
        Text(
            "Stored privately in the app and included in your backups. Shared only when you tap Share.",
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
        )
    }
}

@Composable
private fun DocumentGroup(
    kind: DocumentKind,
    documents: List<DocumentInfo>,
    fileFor: (DocumentInfo) -> File,
    onOpen: (Long) -> Unit,
) {
    AppCard(Modifier.fillMaxWidth().testTag("doc_group_${kind.name}"), padding = 0.dp) {
        Text(
            kind.label,
            style = MaterialTheme.typography.titleSmall,
            color = Brand.TealLink,
            modifier = Modifier.fillMaxWidth().background(Brand.TealTint)
                .padding(horizontal = 14.dp, vertical = 10.dp).semantics { heading() },
        )
        documents.forEachIndexed { index, doc ->
            key(doc.id) {
                if (index > 0) HorizontalDivider(color = Brand.Line)
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("doc_${doc.id}")
                        .clickable { onOpen(doc.id) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DocumentThumbnail(fileFor(doc), doc.isPdf, Modifier.size(width = 52.dp, height = 60.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(doc.title, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${Periods.dateLabel(doc.addedOn)} · ${DocumentRules.sizeLabel(doc.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall, color = Brand.Muted,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.TealLink)
                }
            }
        }
    }
}

enum class DocumentSource { CAMERA, PHOTO, PDF }

/** Pick what the paper is, then where it comes from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDocumentSheet(initialKind: DocumentKind?, busy: Boolean, onDismiss: () -> Unit, onPick: (DocumentKind, String, DocumentSource) -> Unit) {
    var kind by rememberSaveable { mutableStateOf(initialKind ?: DocumentKind.AGREEMENT) }
    var title by rememberSaveable { mutableStateOf("") }
    AppSheet(onDismiss = onDismiss, title = "Add document", subtitle = "Photograph the paper or pick a photo or PDF.", secondaryLabel = null, testTag = "add_document_sheet") {
        // All kinds visible at once (8 of them no longer fit a sideways-scrolling row).
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DocumentKind.entries.forEach { k -> Chip(k.label, kind == k, { kind = k }, modifier = Modifier.testTag("kind_${k.name}")) }
        }
        TextInput(title, { title = it }, "Name (optional)", placeholder = kind.label, imeAction = ImeAction.Done)
        if (busy) {
            Text("Saving…", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
        } else {
            PrimaryButton("Take photo", { onPick(kind, title, DocumentSource.CAMERA) }, Modifier.fillMaxWidth().testTag("source_camera"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Choose photo", { onPick(kind, title, DocumentSource.PHOTO) }, Modifier.weight(1f))
                SecondaryButton("Choose PDF", { onPick(kind, title, DocumentSource.PDF) }, Modifier.weight(1f))
            }
        }
    }
}
