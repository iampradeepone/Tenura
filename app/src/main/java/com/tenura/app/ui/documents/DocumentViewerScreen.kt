package com.tenura.app.ui.documents

import com.tenura.app.ui.components.UndoCenter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.data.DocumentStore
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.DocumentInfo
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.DocumentRules
import com.tenura.app.domain.Periods
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DocumentViewerViewModel(savedStateHandle: SavedStateHandle, private val repository: RentRepository, val store: DocumentStore) : ViewModel() {
    private val documentId: Long = checkNotNull(savedStateHandle.get<Long>("documentId"))

    /** Null while loading or after deletion. */
    val document: StateFlow<DocumentInfo?> = repository.documents.map { list -> list.firstOrNull { it.id == documentId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** [onResult] gets null once saved, or the reason it wasn't. */
    fun rename(title: String, kind: DocumentKind, onResult: (String?) -> Unit) = viewModelScope.launch {
        onResult(try { repository.renameDocument(documentId, title, kind); null } catch (e: RentException) { e.message })
    }

    /**
     * Removes the document from the tenant's page at once and closes the viewer. The file itself is kept until the
     * Undo bar goes away, so Undo brings back the exact same file.
     */
    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        try {
            val removed = repository.deleteDocument(documentId)
            val store = store
            UndoCenter.offer(
                "${removed.title} deleted", "${removed.title} restored",
                finalise = { withContext(Dispatchers.IO) { store.delete(removed.fileName) } },
            ) { repository.restoreDocument(removed) }
            onDone()
        } catch (e: RentException) { _message.value = e.message }
    }
}

/** Full-screen view of an agreement, ID proof or verification: pinch to zoom photos, scroll PDF pages. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentViewerScreen(onBack: () -> Unit, viewModel: DocumentViewerViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val doc by viewModel.document.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var renaming by rememberSaveable { mutableStateOf(false) }
    val d = doc

    Column(Modifier.fillMaxSize().background(Color(0xFF0B1F24))) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f))) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    d?.title.orEmpty(), color = Color.White, style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (d != null) Text(
                    "${d.kind.label} · ${Periods.dateLabel(d.addedOn)} · ${DocumentRules.sizeLabel(d.sizeBytes)}",
                    color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (d != null) {
                val file = remember(d.fileName) { viewModel.store.file(d.fileName) }
                if (d.isPdf) PdfPages(file) else ZoomableImage(file)
            }
        }
        message?.let { Text(it, color = Brand.Brass, modifier = Modifier.padding(horizontal = 16.dp)) }
        if (d != null) {
            DocumentViewerActions(
                onShare = { Sharing.shareUri(context, viewModel.store.shareUri(d.fileName), d.mimeType, d.title) },
                onOpenIn = { Sharing.view(context, viewModel.store.shareUri(d.fileName), d.mimeType) },
                onRename = { renaming = true },
                onDelete = { viewModel.delete(onBack) },
            )
        }
    }

    if (renaming && d != null) {
        var title by rememberSaveable { mutableStateOf(d.title) }
        var kind by rememberSaveable { mutableStateOf(d.kind) }
        var error by remember { mutableStateOf<String?>(null) }
        AppSheet(
            onDismiss = { renaming = false }, title = "Rename document", primaryLabel = "Save",
            onPrimary = { viewModel.rename(title, kind) { problem -> if (problem == null) renaming = false else error = problem } },
            unsaved = title != d.title || kind != d.kind,
        ) {
            TextInput(title, { title = it; error = null }, "Name", error = error, imeAction = ImeAction.Done)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DocumentKind.entries.forEach { k -> Chip(k.label, kind == k, { kind = k }) }
            }
        }
    }
}

@Composable
internal fun DocumentViewerActions(
    onShare: () -> Unit,
    onOpenIn: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(color = Color(0xFF132D34)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ViewerAction(Icons.Filled.Share, "Share", Modifier.weight(1f), onClick = onShare)
                ViewerAction(Icons.AutoMirrored.Filled.ExitToApp, "Open in…", Modifier.weight(1f), onClick = onOpenIn)
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ViewerAction(Icons.Filled.Edit, "Rename", Modifier.weight(1f), onClick = onRename)
                ViewerAction(Icons.Filled.Delete, "Delete", Modifier.weight(1f), destructive = true, onClick = onDelete)
            }
        }
    }
}

@Composable
private fun ViewerAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (destructive) Color(0xFFFFB4A2) else Color.White
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxHeight().heightIn(min = 48.dp).testTag("viewer_$label").semantics { role = Role.Button },
        shape = RoundedCornerShape(12.dp),
        color = if (destructive) Color(0xFF32292A) else Color(0xFF1C3A41),
        contentColor = tint,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.24f)),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ZoomableImage(file: java.io.File) {
    val screenPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx().toInt() * 2 }
    val bitmap by produceState<Bitmap?>(null, file.path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
                    inSampleSize = DocumentRules.sampleSize(bounds.outWidth.coerceAtLeast(1), bounds.outHeight.coerceAtLeast(1), screenPx)
                })
            }.getOrNull()
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val b = bitmap ?: return
    Image(
        b.asImageBitmap(), contentDescription = "Document photo", contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale == 1f) Offset.Zero else offset + pan
                }
            }
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
    )
}

private const val MAX_PREVIEW_PAGES = 15

@Composable
private fun PdfPages(file: java.io.File) {
    // Capped so a long PDF can't run the phone out of memory; "Open in…" shows the rest.
    val widthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx().toInt() }.coerceAtMost(1080)
    val pages by produceState<List<Bitmap>?>(null, file.path) {
        value = withContext(Dispatchers.IO) { runCatching { renderPdfPages(file, widthPx, maxPages = MAX_PREVIEW_PAGES) }.getOrDefault(emptyList()) }
    }
    val list = pages ?: return
    if (list.isEmpty()) {
        Text("This PDF can't be shown here. Use \"Open in…\".", color = Color.White)
        return
    }
    LazyColumn(Modifier.fillMaxSize().testTag("pdf_pages"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (list.size == MAX_PREVIEW_PAGES) {
            item { Text("Showing the first $MAX_PREVIEW_PAGES pages. Use \"Open in…\" for the rest.", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(12.dp)) }
        }
        items(list) { page ->
            Image(page.asImageBitmap(), contentDescription = "PDF page", contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
        }
    }
}
