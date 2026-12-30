package com.tenura.app.ui.ledger

import com.tenura.app.ui.remind.rememberSentCheck
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.SecondaryButton
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.ui.components.AppSnackbarHost
import com.tenura.app.ui.dashboard.rememberSkylinePhase
import com.tenura.app.ui.components.TenantDoorScene
import com.tenura.app.ui.components.StreetHero
import com.tenura.app.ui.components.sharedTenantElement
import com.tenura.app.ui.components.sharedTenantBounds
import com.tenura.app.ui.components.SharedKeys
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.tenura.app.ui.components.isLargeText
import com.tenura.app.ui.components.TenantPageSkeleton
import com.tenura.app.ui.components.premiumShadow
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import com.tenura.app.domain.ReminderSettings
import com.tenura.app.domain.TenantTiles
import com.tenura.app.domain.BusinessProfile
import com.tenura.app.domain.Reminder
import com.tenura.app.ui.payment.QuickPaySheet
import com.tenura.app.ui.payment.QuickPayTarget
import com.tenura.app.ui.payment.QuickPayViewModel
import com.tenura.app.receipt.PdfBusiness
import com.tenura.app.receipt.PdfPreview
import com.tenura.app.receipt.LocalPdfPreview
import com.tenura.app.ui.components.ScrimLazyColumn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.layout.heightIn
import com.tenura.app.domain.Words
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import com.tenura.app.ui.components.FitText
import com.tenura.app.ui.components.SegmentedTabs
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.tenura.app.ui.components.AppSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.EntryKind
import com.tenura.app.domain.DocumentKind
import com.tenura.app.ui.documents.AddDocumentSheet
import com.tenura.app.ui.documents.DocumentActions
import com.tenura.app.ui.documents.DocumentSource
import com.tenura.app.ui.documents.DocumentsSection
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.tenura.app.domain.ExtraKind
import com.tenura.app.domain.MeterBilling
import com.tenura.app.domain.Percent
import com.tenura.app.domain.RentEscalation
import com.tenura.app.receipt.PaymentRequestImage
import com.tenura.app.receipt.ReportFiles
import com.tenura.app.ui.components.AppIcons
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.LeaseArc
import com.tenura.app.ui.components.rememberSceneMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import com.tenura.app.ui.components.entranceStateFor
import java.time.LocalDate
import com.tenura.app.ui.components.ConfirmDialog
import com.tenura.app.ui.components.QrCode
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tenura.app.domain.LeaseValidator
import com.tenura.app.domain.LeaseView
import com.tenura.app.domain.LedgerEntry
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.domain.Phone
import com.tenura.app.domain.RentStatus
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.Avatar
import com.tenura.app.ui.components.Chip
import com.tenura.app.ui.components.DateField
import com.tenura.app.ui.components.InfoRow
import com.tenura.app.ui.components.MoneyField
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.StatusPill
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.theme.statusColors
import java.time.YearMonth

@Composable
fun LedgerScreen(
    onBack: () -> Unit,
    onRecordPayment: (Long) -> Unit,
    onOpenReceipt: (Long) -> Unit,
    onSettle: (Long) -> Unit = {},
    onOpenDocument: (Long) -> Unit = {},
    /** Opens the full "Edit tenant" screen (contact, rent, deposit, parking, emergency details…). */
    onEdit: (Long) -> Unit = {},
    /** After a one-tap "Got paid": open the new receipt (and share it if asked). */
    onPaymentSaved: (paymentId: Long, shareReceipt: Boolean) -> Unit = { id, _ -> onOpenReceipt(id) },
    viewModel: LedgerViewModel = viewModel(factory = AppViewModelProvider.Factory),
    quickPayVm: QuickPayViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() }
    }

    var tab by rememberSaveable { mutableStateOf(0) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    // A sheet closes only once its save worked; otherwise it stays open with the reason.
    var sheetError by remember(dialog) { mutableStateOf<String?>(null) }
    val onSheetResult: (String?) -> Unit = { error -> if (error == null) dialog = null else sheetError = error }
    var waiveEntry by remember { mutableStateOf<LedgerEntry?>(null) }
    var statementFilter by rememberSaveable { mutableStateOf(StatementFilter.ALL) }
    // The two latest months start open; the owner's own taps are remembered.
    var expandedMonths by rememberSaveable { mutableStateOf(setOf<Int>()) }
    var collapsedMonths by rememberSaveable { mutableStateOf(setOf<Int>()) }
    val lastReadings by viewModel.lastReadings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val preview = LocalPdfPreview.current
    val onShareStatement: () -> Unit = {
        val v = state.lease
        if (v != null) scope.launch {
            try {
                val business = PdfBusiness(BusinessProfile.documentName(state.businessName), state.businessAddress, state.businessPhone, state.businessEmail, state.ownerPan)
                val file = withContext(Dispatchers.IO) { ReportFiles.tenantStatement(context, business, v) }
                preview(context, PdfPreview(file, "Statement · " + v.tenant.name, com.tenura.app.domain.ShareMessages.document("Account statement", v.tenant.name, v.unit.label, state.businessName)))
            } catch (e: Exception) {
                UndoCenter.say("Couldn't create the statement")
            }
        }
    }
    val lease = state.lease
    val savingDocument by viewModel.savingDocument.collectAsStateWithLifecycle()
    val messaging = remember { (context.applicationContext as com.tenura.app.TenuraApp).container.messaging }
    val reminderSettings by messaging.reminders.collectAsStateWithLifecycle()
    val askIfSent = rememberSentCheck { _, amount -> viewModel.logReminder(amount) }
    val openTextReminder = {
        if (lease != null) {
            if (Sharing.openWhatsApp(context, state.reminderUrl, messaging.packageToUse())) askIfSent(lease.lease.id, lease.status.outstanding, lease.tenant.name)
        }
    }
    var paying by remember { mutableStateOf<QuickPayTarget?>(null) }
    val payBusy by quickPayVm.busy.collectAsStateWithLifecycle()
    val payError by quickPayVm.error.collectAsStateWithLifecycle()
    val payWarning by quickPayVm.warning.collectAsStateWithLifecycle()
    paying?.let { target ->
        QuickPaySheet(
            target, payBusy, payError,
            duplicateWarning = payWarning, onDismissWarning = quickPayVm::dismissWarning,
            onDismiss = { paying = null },
            onFullForm = { paying = null; onRecordPayment(target.leaseId) },
            onConfirm = { amount, mode, ref, share -> quickPayVm.record(target, amount, mode, ref) { id -> paying = null; onPaymentSaved(id, share) } },
        )
    }
    val photo = state.documents.lastOrNull { it.kind == DocumentKind.PHOTO && it.mimeType.startsWith("image/") }

    // ---- adding documents: what it is (kind/title) is chosen first, then the source app opens
    var addingDocument by rememberSaveable { mutableStateOf(false) }
    var docKind by rememberSaveable { mutableStateOf<DocumentKind?>(null) }
    var docTitle by rememberSaveable { mutableStateOf("") }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    fun saveDocument(uri: Uri?) {
        if (uri != null) viewModel.addDocument(uri, docKind ?: DocumentKind.OTHER, docTitle) { addingDocument = false }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) saveDocument(cameraUri) }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> saveDocument(uri) }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> saveDocument(uri) }

    Box(Modifier.fillMaxSize().background(Brand.Background)) {
        if (state.loading) TenantPageSkeleton()
        if (!state.loading && lease == null) {
            Column(Modifier.padding(24.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("This tenant record no longer exists.")
            }
        }
        if (lease != null) {
            ScrimLazyColumn(Modifier.fillMaxSize().testTag("ledger_list"), clockPhase = rememberSkylinePhase(), heroFirst = true) {
                item {
                    LedgerHeader(
                        lease, onBack, onEdit = { onEdit(lease.lease.id) },
                        photo = photo?.let { viewModel.documentStore.file(it.fileName) },
                        nextIncrease = state.nextIncrease?.first,
                    )
                }
                val recordPayment: () -> Unit = {
                    val target = QuickPayTarget.of(lease)
                    if (target != null) { quickPayVm.clearError(); paying = target } else onRecordPayment(lease.lease.id)
                }
                item {
                    TenantTilesGrid(
                        lease = lease,
                        monthly = state.currentRent + lease.lease.maintenance + lease.lease.parking,
                        canShowQr = state.canCollectByUpi && lease.lease.isActive,
                        onQr = { dialog = "qr" },
                        onPay = recordPayment,
                        onRenew = { dialog = "renew" },
                        lastReminded = state.lastReminded?.let { d ->
                            val days = java.time.temporal.ChronoUnit.DAYS.between(d, java.time.LocalDate.now())
                            when (days) { 0L -> "Reminded today"; 1L -> "Reminded yesterday"; else -> "Reminded $days days ago" }
                        },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
                    )
                }
                item {
                    QuickActionsBar(
                        active = lease.lease.isActive,
                        owes = lease.status.outstanding > 0,
                        onCall = { Sharing.dial(context, lease.tenant.phone) },
                        onWhatsApp = { Sharing.openWhatsApp(context, Reminder.whatsAppUrl(lease.tenant.phone, ""), messaging.packageToUse()) },
                        onRemind = {
                            if (reminderSettings.includeUpi && state.canCollectByUpi) dialog = "reminder"
                            else openTextReminder()
                        },
                        onPay = recordPayment,
                        onStatement = onShareStatement,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    )
                }
                item {
                    val onFile = DocumentKind.requiredKinds.count { k -> state.documents.any { it.kind == k } }
                    SegmentedTabs(
                        listOf("Statement", "Details", "Papers $onFile/${DocumentKind.requiredKinds.size}"), tab, { tab = it },
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
                        tags = listOf("tab_statement", "tab_lease", "tab_documents"),
                    )
                }
                if (tab == 0) {
                    if (state.months.isEmpty()) {
                        item { Text("No bills yet. Rent is added automatically on the 1st of each month.", color = Brand.Muted, modifier = Modifier.padding(horizontal = 20.dp)) }
                    } else {
                        item {
                            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatementSummary(state.totals)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatementFilter.entries.forEach { f ->
                                            Chip(f.label, statementFilter == f, { statementFilter = f }, modifier = Modifier.testTag("filter_${f.name}"))
                                        }
                                    }
                                    TextButton(onClick = onShareStatement, modifier = Modifier.testTag("statement_pdf")) {
                                        Icon(Icons.Filled.Share, contentDescription = null, tint = Brand.TealLink, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF", color = Brand.TealLink)
                                    }
                                }
                            }
                        }
                    }
                    items(state.months, key = { "m_" + Periods.toInt(it.month) }) { m ->
                        val key = Periods.toInt(m.month)
                        StatementMonthCard(
                            m, expanded = key in expandedMonths || (key !in collapsedMonths && state.months.indexOf(m) < 2),
                            onToggle = {
                                val open = key in expandedMonths || (key !in collapsedMonths && state.months.indexOf(m) < 2)
                                if (open) { expandedMonths = expandedMonths - key; collapsedMonths = collapsedMonths + key }
                                else { expandedMonths = expandedMonths + key; collapsedMonths = collapsedMonths - key }
                            },
                            filter = statementFilter,
                            onOpenReceipt = onOpenReceipt,
                            onWaive = if (lease.lease.isActive) ({ e -> waiveEntry = e }) else null,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem(),
                        )
                    }
                } else if (tab == 2) {
                    item {
                        DocumentsSection(
                            documents = state.documents,
                            fileFor = { viewModel.documentStore.file(it.fileName) },
                            actions = DocumentActions(
                                onAdd = { kind -> docKind = kind; docTitle = ""; addingDocument = true },
                                onOpen = onOpenDocument,
                            ),
                            editable = true,
                            details = lease.tenant.details,
                            onEditDetails = { onEdit(lease.lease.id) },
                        )
                    }
                } else {
                    item {
                        LeaseDetails(
                            lease, state,
                            onEdit = { onEdit(lease.lease.id) }, onRenew = { dialog = "renew" },
                            onMoveOut = { onSettle(lease.lease.id) },
                            onMeter = { viewModel.loadLastReadings(); dialog = "meter" },
                            onCharge = { dialog = "charge" },
                            onEscalation = { dialog = "escalation" },
                            onShareSettlement = {
                                scope.launch {
                                    val data = viewModel.settlementData() ?: return@launch
                                    try {
                                        val file = withContext(Dispatchers.IO) { ReportFiles.settlement(context, data) }
                                        preview(context, PdfPreview(file, data.depositLabel + " settlement", com.tenura.app.domain.ShareMessages.document(data.depositLabel + " settlement", data.tenantName, data.unitLabel, data.businessName)))
                                    } catch (e: Exception) {
                                        UndoCenter.say("Couldn't create the statement")
                                    }
                                }
                            },
                        )
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (lease != null) {
        when (dialog) {
            "renew" -> RenewDialog(lease, sheetError, onDismiss = { dialog = null }) { end, rent, maint ->
                viewModel.renew(end, rent, maint, onSheetResult)
            }
            "qr", "reminder" -> QrSheet(
                state, reminderSettings, messaging.packageToUse() ?: messaging.installed().singleOrNull()?.packageName,
                onDismiss = { dialog = null },
                onTextReminder = if (dialog == "reminder") ({ dialog = null; openTextReminder() }) else null,
            )
            "meter" -> MeterSheet(state, lastReadings, sheetError, onDismiss = { dialog = null }) { kind, period, prev, cur, rate ->
                viewModel.addMeterBill(kind, period, prev, cur, rate, onSheetResult)
            }
            "charge" -> OtherChargeSheet(sheetError, onDismiss = { dialog = null }) { title, amount, date ->
                viewModel.addOtherCharge(title, amount, date, onSheetResult)
            }
            "escalation" -> EscalationSheet(lease, state.currentRent, sheetError, onDismiss = { dialog = null }) { bp, every, first ->
                viewModel.setEscalation(bp, every, first, onSheetResult)
            }
        }
        if (addingDocument) {
            AddDocumentSheet(docKind, savingDocument, onDismiss = { addingDocument = false }) { kind, title, source ->
                docKind = kind; docTitle = title
                when (source) {
                    DocumentSource.CAMERA -> {
                        val uri = viewModel.newCameraUri()
                        cameraUri = uri
                        runCatching { cameraLauncher.launch(uri) }.onFailure { UndoCenter.say("No camera app found") }
                    }
                    DocumentSource.PHOTO -> photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    DocumentSource.PDF -> pdfLauncher.launch(arrayOf("application/pdf"))
                }
            }
        }
        waiveEntry?.let { entry ->
            val waived = entry.kind == EntryKind.WAIVED
            ConfirmDialog(
                title = if (waived) "Restore this charge?" else "Waive ${entry.title}?",
                message = if (waived) "It will be added back to ${lease.tenant.name.substringBefore(" ")}'s dues."
                else "${lease.tenant.name.substringBefore(" ")} won't have to pay it. It stays in the statement marked as waived.",
                confirmLabel = if (waived) "Restore" else "Waive",
                destructive = !waived,
                onConfirm = { viewModel.setWaived(entry.extraId!!, !waived); waiveEntry = null },
                onDismiss = { waiveEntry = null },
            )
        }
    }
}

@Composable
private fun LedgerHeader(lease: LeaseView, onBack: () -> Unit, onEdit: () -> Unit, photo: java.io.File?, nextIncrease: YearMonth?) {
    val entrance = entranceStateFor(lease.lease.isActive, lease.status.status)
    val clockPhase = rememberSkylinePhase()
    // The tenant's row grows into this header (shared bounds), with the avatar and name flying into place.
    StreetHero(
        clockPhase,
        Modifier.sharedTenantBounds(SharedKeys.card(lease.lease.id)).testTag("tenant_detail_hero"),
        // The page's own list shows the status-bar sky (it may sit beside the tenants list).
        reportsToStatusBar = false,
        scene = { TenantDoorScene(clockPhase, entrance, lease.unit.label) },
        top = {
            HeroHeading {
                IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Text(if (lease.lease.isLease) "Tenant · lease" else "Tenant", color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                // Always visible, top right: everything about the tenant and the tenancy is edited from here.
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Brand.Brass).clickable(onClick = onEdit)
                        .heightIn(min = 36.dp).padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp).testTag("edit_tenancy"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = Brand.TealDeep, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit", color = Brand.TealDeep, style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        bottom = {
            // Left side only: the right side belongs to the tenant's front door.
            Column(Modifier.fillMaxWidth(if (isLargeText()) 1f else 0.56f)) {
                TenantPhoto(lease.tenant.name, photo, 52.dp, Modifier.sharedTenantElement(SharedKeys.avatar(lease.lease.id)))
                Spacer(Modifier.height(8.dp))
                Text(lease.tenant.name, color = Color.White, style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.sharedTenantElement(SharedKeys.name(lease.lease.id)).testTag("tenant_name"))
                Text(
                    "${lease.unit.label} · ${lease.unit.type.label} · ${lease.property.name}", color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (lease.tenant.phone.isNotBlank()) {
                    Text(BusinessProfile.phoneLabel(lease.tenant.phone), color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(8.dp))
                if (lease.lease.isActive) {
                    StatusPill(lease.status)
                } else {
                    Text("Moved out", color = Color.White.copy(alpha = 0.88f), style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp))
                }
                Spacer(Modifier.height(10.dp))
                LeaseArc(
                    start = lease.lease.startDate,
                    end = lease.lease.endedOn ?: lease.lease.endDate,
                    today = LocalDate.now(),
                    increaseOn = nextIncrease?.atDay(1),
                    modifier = Modifier.fillMaxWidth().height(22.dp),
                )
            }
        },
    )
}

/** The tenant's photograph if one is on file (Papers › Tenant photograph), otherwise their initials. */
@Composable
private fun TenantPhoto(name: String, file: java.io.File?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    // Decoded photos are kept in a small memory cache so reopening a tenant shows the photo on the first frame.
    val bitmap by produceState(file?.path?.let { PhotoCache.get(it) }, file?.path) {
        if (value != null) return@produceState
        value = file?.takeIf { it.exists() }?.let { f ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(f.path, bounds)
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= px * 2 && bounds.outHeight / (sample * 2) >= px * 2) sample *= 2
                    android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                        ?.asImageBitmap()
                }.getOrNull()
            }
        }?.also { PhotoCache.put(file!!.path, it) }
    }
    val shape = RoundedCornerShape(size / 3)
    val image = bitmap
    if (image != null) {
        androidx.compose.foundation.Image(
            image, contentDescription = "Photo of $name", contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier.size(size).clip(shape).border(2.dp, Brand.Brass, shape).testTag("tenant_photo"),
        )
    } else {
        Avatar(name, modifier, size = size, background = Brand.Brass, foreground = Brand.TealDeep)
    }
}

/**
 * Call · WhatsApp · Remind · Got paid · Statement — everything you do with a tenant, one tap each, right under
 * their name. Moved-out tenants keep only Call, WhatsApp and Statement.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickActionsBar(
    active: Boolean,
    owes: Boolean,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onRemind: () -> Unit,
    onPay: () -> Unit,
    onStatement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val large = isLargeText()
    AppCard(modifier.fillMaxWidth().testTag("tenant_actions"), padding = 10.dp) {
        // Large text: wider buttons that wrap onto a second line instead of squeezing their labels.
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = if (large) 3 else 5,
        ) {
            QuickAction(Icons.Filled.Call, "Call", Brand.TealTint, Brand.TealLink, onCall, "action_call")
            QuickAction(AppIcons.Chat, "WhatsApp", Brand.SuccessTint, Brand.SuccessText, onWhatsApp, "action_whatsapp")
            if (active) {
                QuickAction(Icons.AutoMirrored.Filled.Send, "Remind", Brand.SuccessTint, Brand.SuccessText, onRemind, "action_remind", enabled = owes)
                if (!owes) QuickAction(Icons.Filled.Check, "Got paid", Brand.Teal, Color.White, onPay, "ledger_record_payment")
            }
            QuickAction(Icons.Filled.Share, "Statement", Brand.BrassTint, Brand.BrassText, onStatement, "action_statement")
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, bg: Color, fg: Color, onClick: () -> Unit, tag: String, enabled: Boolean = true) {
    Column(
        Modifier.width(if (isLargeText()) 114.dp else 62.dp).clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 6.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(if (enabled) bg else Brand.Segment),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = if (enabled) fg else Brand.Muted, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (enabled) Brand.Ink else Brand.Muted, maxLines = 2, textAlign = TextAlign.Center)
    }
}

/** Unit · Rent · Balance · Agreement — the four things you look up about a tenant, in a 2 × 2 grid. */
@Composable
internal fun TenantTilesGrid(
    lease: LeaseView,
    monthly: Long,
    canShowQr: Boolean,
    onQr: () -> Unit,
    onPay: () -> Unit,
    onRenew: () -> Unit,
    lastReminded: String?,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
) {
    val status = lease.status
    val large = isLargeText()
    val unitTile: @Composable (Modifier) -> Unit = { m ->
        InfoTile("Unit", lease.unit.label, "${lease.unit.type.label} · ${lease.property.name}", m.testTag("tile_unit"))
    }
    val rentTile: @Composable (Modifier) -> Unit = { m ->
        val due = "due ${lease.lease.dueDay}${ordinal(lease.lease.dueDay)}"
        if (lease.lease.isLease) {
            InfoTile("Lease amount", Money.format(lease.lease.deposit), if (monthly > 0) "+ ${Money.format(monthly)}/month $due" else "held · nothing monthly", m.testTag("tile_rent"))
        } else {
            InfoTile("Rent", Money.format(monthly), "per month · $due · deposit ${Money.format(lease.lease.deposit)}", m.testTag("tile_rent"))
        }
    }
    val balanceTile: @Composable (Modifier) -> Unit = { m -> BalanceTile(lease, canShowQr, onQr, onPay, lastReminded, m) }
    val agreementTile: @Composable (Modifier) -> Unit = { m ->
        val (title, note) = TenantTiles.agreement(lease.lease.endDate, lease.lease.endedOn, today)
        val soon = TenantTiles.endingSoon(lease.lease.endDate, lease.lease.endedOn, today)
        InfoTile(
            "Agreement", title, note, m.testTag("tile_agreement"),
            noteColor = if (soon) Brand.BrassText else Brand.Muted,
            tint = if (soon) Brand.BrassTint else Brand.Card,
        ) {
            if (soon && lease.lease.isActive) {
                TextButton(onClick = onRenew, modifier = Modifier.testTag("agreement_renew")) {
                    Text("Renew", color = Brand.TealLink)
                }
            }
        }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (large) {
            // Large text: one tile per line, full width, so amounts and dates are never squeezed.
            listOf(unitTile, rentTile, balanceTile, agreementTile).forEach { it(Modifier.fillMaxWidth()) }
        } else {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                unitTile(Modifier.weight(1f).fillMaxHeight()); rentTile(Modifier.weight(1f).fillMaxHeight())
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                balanceTile(Modifier.weight(1f).fillMaxHeight()); agreementTile(Modifier.weight(1f).fillMaxHeight())
            }
        }
        if (status.status == RentStatus.OVERDUE && lease.lease.isActive) {
            Text(
                "${Words.plural(status.daysLate, "day")} late · oldest unpaid ${lease.oldestUnpaidPeriod?.let { Periods.shortLabel(it) } ?: ""}",
                style = MaterialTheme.typography.labelMedium, color = statusColors(RentStatus.OVERDUE).text, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun InfoTile(
    label: String, value: String, note: String, modifier: Modifier,
    noteColor: Color = Brand.Muted, tint: Color = Brand.Card, action: @Composable () -> Unit = {},
) {
    Column(
        modifier.premiumShadow(RoundedCornerShape(18.dp), 4.dp).clip(RoundedCornerShape(18.dp)).background(tint)
            .semantics(mergeDescendants = true) {}.padding(14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
        Spacer(Modifier.height(4.dp))
        FitText(value, MaterialTheme.typography.titleMedium, Brand.Ink, minFontSize = 12.sp)
        Spacer(Modifier.height(2.dp))
        Text(note, style = MaterialTheme.typography.labelSmall, color = noteColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
        action()
    }
}

/** Balance due (or advance), counting down when a payment comes in, coloured by status. */
@Composable
private fun BalanceTile(lease: LeaseView, canShowQr: Boolean, onQr: () -> Unit, onPay: () -> Unit, lastReminded: String?, modifier: Modifier) {
    val status = lease.status
    val amount = if (status.advance > 0) status.advance else status.outstanding
    val motion = rememberSceneMotion()
    val shown = remember { Animatable(amount.toFloat()) }
    var last by remember { mutableStateOf(amount) }
    LaunchedEffect(amount) {
        if (amount == last) return@LaunchedEffect
        last = amount
        shown.animateTo(amount.toFloat(), tween(if (motion) 900 else 0, easing = FastOutSlowInEasing))
    }
    val colors = statusColors(status.status)
    val owes = status.outstanding > 0
    Column(
        modifier.premiumShadow(RoundedCornerShape(18.dp), 4.dp).clip(RoundedCornerShape(18.dp))
            .background(if (owes && lease.lease.isActive) colors.tint else Brand.Card)
            .semantics(mergeDescendants = true) {}.padding(14.dp).testTag("tile_balance"),
    ) {
        Text(if (status.advance > 0) "Advance paid" else "Balance due", style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
        Spacer(Modifier.height(4.dp))
        FitText(
            Money.format(if (shown.isRunning) shown.value.toLong() else amount),
            MaterialTheme.typography.titleMedium,
            if (owes) colors.text else Brand.Ink,
            Modifier.testTag("balance_amount"),
            fitTo = Money.format(maxOf(amount, last)), minFontSize = 12.sp,
        )
        Spacer(Modifier.height(4.dp))
        if (lease.lease.isActive) StatusPill(status) else Text("Moved out", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
        if (lastReminded != null && owes && lease.lease.isActive) {
            Text("✓ $lastReminded", style = MaterialTheme.typography.labelSmall, color = Brand.SuccessText,
                modifier = Modifier.padding(top = 4.dp).testTag("reminded_label"))
        }
        if (owes && lease.lease.isActive) {
            // Filled: this is the one thing to do on an overdue tenant's page.
            androidx.compose.material3.Button(
                onClick = onPay, modifier = Modifier.padding(top = 6.dp).testTag("ledger_record_payment"),
                shape = RoundedCornerShape(12.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Brand.Teal, contentColor = Color.White),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            ) { Text("Got paid", style = MaterialTheme.typography.labelLarge) }
        }
        if (canShowQr && owes) {
            Text(
                "Show UPI QR", style = MaterialTheme.typography.labelMedium, color = Brand.TealLink,
                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onQr).padding(vertical = 4.dp).testTag("balance_qr"),
            )
        }
    }
}

@Composable
private fun LeaseDetails(
    lease: LeaseView,
    state: LedgerUiState,
    onEdit: () -> Unit,
    onRenew: () -> Unit,
    onMoveOut: () -> Unit,
    onMeter: () -> Unit,
    onCharge: () -> Unit,
    onEscalation: () -> Unit,
    onShareSettlement: () -> Unit,
) = Column(Modifier.fillMaxWidth()) {
    val l = lease.lease
    val d = lease.tenant.details
    // ---- the agreement and money
    AppCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("agreement_card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Agreement", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink, modifier = Modifier.weight(1f))
            Text(l.type.label, style = MaterialTheme.typography.labelMedium, color = Brand.BrassText,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Brand.BrassTint).padding(horizontal = 10.dp, vertical = 4.dp).testTag("tenancy_type"))
        }
        InfoRow("Moved in", Periods.dateLabel(l.startDate))
        InfoRow("Agreement ends", l.endDate?.let { Periods.dateLabel(it) } ?: "Not set")
        if (!l.isLease) InfoRow("Rent this month", Money.format(state.currentRent))
        if (l.maintenance > 0) InfoRow("Maintenance", Money.format(l.maintenance) + " / month")
        if (l.parking > 0) InfoRow("Parking", Money.format(l.parking) + " / month")
        if (l.monthlyTotal > 0 || !l.isLease) InfoRow("Due every month on", "${l.dueDay}${ordinal(l.dueDay)}")
        InfoRow(l.type.depositLabel, Money.format(l.deposit))
        InfoRow("Billing in app since", Periods.label(l.billingStart))
        if (l.openingBalance != 0L) InfoRow("Previous balance", Money.format(l.openingBalance))
        if (l.isActive) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Edit", onEdit, Modifier.weight(1f).testTag("details_edit"))
                SecondaryButton("Renew", onRenew, Modifier.weight(1f), tone = ButtonTone.Teal)
            }
        }
    }
    // ---- the tenant
    AppCard(Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth().testTag("tenant_card")) {
        Text("Tenant", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
        InfoRow("Mobile", Phone.display(lease.tenant.phone))
        if (d.alternatePhone.isNotBlank()) InfoRow("Alternate", Phone.display(d.alternatePhone))
        if (d.email.isNotBlank()) InfoRow("Email", d.email)
        if (lease.tenant.idProof.isNotBlank()) InfoRow("ID proof", lease.tenant.idProof)
        if (d.pan.isNotBlank()) InfoRow("PAN", d.pan)
        d.occupation?.let { InfoRow(it.label, d.occupationDetail.ifBlank { "—" }) }
        if (d.permanentAddress.isNotBlank()) InfoRow("Permanent address", d.permanentAddress)
        Spacer(Modifier.height(6.dp))
        Text("Emergency contact", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
        if (d.hasEmergencyContact) {
            InfoRow(d.emergencyName + if (d.emergencyRelation.isNotBlank()) " (${d.emergencyRelation})" else "", Phone.display(d.emergencyPhone))
        } else {
            LinkButton("Add an emergency contact", onEdit, Modifier.testTag("add_emergency"))
        }
    }
    // ---- vehicles
    if (lease.vehicles.isNotEmpty() || l.parking > 0) {
        AppCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp).fillMaxWidth().testTag("vehicles_card"), onClick = onEdit) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Parking & vehicles", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink, modifier = Modifier.weight(1f))
                Text(if (l.parking > 0) Money.format(l.parking) + " / month" else "Free", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
            }
            lease.vehicles.forEach { v ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(v.type.short, style = MaterialTheme.typography.labelSmall, color = Brand.TealLink,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Brand.TealTint).padding(horizontal = 8.dp, vertical = 3.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(v.number, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.weight(1f))
                    if (v.slot.isNotBlank()) Text("Slot ${v.slot}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
        }
    }
    if (lease.lease.isActive && !lease.lease.isLease) {
        // ---- automatic increase
        AppCard(Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth().testTag("escalation_card"), onClick = onEscalation, padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Automatic rent increase", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                    val esc = lease.lease.escalation
                    val next = state.nextIncrease
                    Text(
                        if (esc == null || next == null) "Not set — tap to add a yearly increase"
                        else esc.summary + " · next ${Periods.shortLabel(next.first)} → ${Money.format(next.second)}",
                        style = MaterialTheme.typography.bodySmall, color = if (esc == null) Brand.Muted else Brand.TealLink,
                    )
                }
                Text(if (lease.lease.escalation == null) "Set" else "Change", style = MaterialTheme.typography.labelLarge, color = Brand.BrassText)
            }
        }
    }
    if (lease.lease.isActive) {
        // ---- charges
        AppCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), padding = 16.dp) {
            Text("Add to dues", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
            Text("Electricity or water from meter readings, or any other charge.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Meter bill", onMeter, Modifier.weight(1f).testTag("add_meter"), icon = AppIcons.Meter, compact = true)
                SecondaryButton("Other charge", onCharge, Modifier.weight(1f).testTag("add_charge"), icon = Icons.Filled.Add, compact = true)
            }
        }
        SecondaryButton(
            if (lease.lease.isLease) "Move out & return lease amount" else "Move out & settle deposit", onMoveOut,
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth().testTag("move_out"), tone = ButtonTone.Danger,
        )
    } else if (state.settled) {
        AppCard(Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(), padding = 16.dp) {
            Text("Deposit settled", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
            Text("Share the settlement statement again if the tenant needs it.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Share settlement statement", onShareSettlement, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun QrSheet(
    state: LedgerUiState,
    reminderSettings: ReminderSettings,
    whatsAppPackage: String?,
    onDismiss: () -> Unit,
    onTextReminder: (() -> Unit)?,
) {
    val lease = state.lease ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val due = lease.status.outstanding
    val monthly = state.currentRent + lease.lease.maintenance
    var amount by rememberSaveable { mutableStateOf(if (due > 0) due else monthly) }
    AppSheet(
        onDismiss = onDismiss, title = if (onTextReminder != null) "Rent reminder" else "Collect by UPI",
        subtitle = "Scan the QR in a UPI app, or share it with a reminder. Choose the tenant’s chat when sharing.",
        secondaryLabel = null,
    ) {
        if (!state.canCollectByUpi) {
            Text("Add your UPI ID in Settings › Business & receipts to show a payment QR code.", color = Brand.DangerText, style = MaterialTheme.typography.bodyMedium)
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (due > 0) Chip("Balance · ${Money.format(due)}", amount == due, { amount = due })
                if (monthly != due) Chip("Monthly · ${Money.format(monthly)}", amount == monthly, { amount = monthly })
                Chip("Any amount", amount == 0L, { amount = 0L })
            }
            val uri = state.upiUri(amount.takeIf { it > 0 })
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (uri != null) QrCode(uri, Modifier.padding(vertical = 8.dp).testTag("upi_qr"))
                Text(if (amount > 0) Money.format(amount) else "Tenant enters the amount", style = MaterialTheme.typography.headlineSmall, color = Brand.Ink)
                if (uri != null) {
                    TextButton(onClick = { Sharing.openUpi(context, uri) }, modifier = Modifier.testTag("open_upi")) {
                        Text("Open UPI · ${state.upiId}", color = Brand.TealLink)
                    }
                }
            }
            PrimaryButton("Share QR with reminder", {
                if (uri != null) scope.launch {
                    try {
                        val file = withContext(Dispatchers.IO) {
                            PaymentRequestImage.write(
                                context, uri, state.upiId, BusinessProfile.documentName(state.businessName), lease.tenant.name, lease.unit.label,
                                lease.oldestUnpaidPeriod?.let { "Rent for " + Periods.rangeLabel(it, lease.latestUnpaidPeriod.takeIf { amount == due }) } ?: "", amount.takeIf { it > 0 },
                            )
                        }
                        val period = lease.oldestUnpaidPeriod
                        val caption = if (amount > 0 && amount == due) {
                            reminderSettings.copy(includeUpi = true).message(
                                lease.tenant.name, lease.unit.label, amount, period, lease.status.daysLate, state.businessName, state.upiId,
                                qrAttached = true, until = lease.latestUnpaidPeriod,
                            )
                        } else {
                            Reminder.paymentRequest(
                                lease.tenant.name, lease.unit.label, amount.takeIf { it > 0 }, period, state.businessName, state.upiId, qrAttached = true,
                            )
                        }
                        Sharing.shareFile(context, file, "image/png", caption, "Share rent reminder", whatsAppPackage)
                    } catch (e: Exception) {
                        UndoCenter.say("Couldn't create the QR image")
                    }
                }
            }, Modifier.fillMaxWidth().testTag("share_qr"))
            if (onTextReminder != null) {
                LinkButton("Send text only", onTextReminder, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun MeterSheet(
    state: LedgerUiState,
    lastReadings: Map<ExtraKind, Long>,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (ExtraKind, YearMonth, String, String, String) -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(ExtraKind.ELECTRICITY) }
    val thisMonth = YearMonth.now()
    var period by remember { mutableStateOf(thisMonth.minusMonths(1)) }
    var previous by rememberSaveable(kind) { mutableStateOf("") }
    var current by rememberSaveable(kind) { mutableStateOf("") }
    val defaultRate = if (kind == ExtraKind.ELECTRICITY) state.electricityRate else state.waterRate
    var rate by rememberSaveable(kind) { mutableStateOf(Money.toInputText(defaultRate)) }
    LaunchedEffect(kind, lastReadings) {
        if (previous.isBlank()) lastReadings[kind]?.let { previous = it.toString() }
    }
    val bill = MeterBilling.bill(previous, current, Money.parseRupees(rate))
    AppSheet(
        onDismiss = onDismiss, title = "Meter bill", subtitle = "Added to the tenant's dues, due in 10 days.",
        primaryLabel = "Add bill", onPrimary = { onSave(kind, period, previous, current, rate) }, testTag = "meter_sheet",
        unsaved = current.isNotBlank(), error = error,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ExtraKind.ELECTRICITY, ExtraKind.WATER).forEach { k -> Chip(k.label, kind == k, { kind = k }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(thisMonth.minusMonths(1), thisMonth).forEach { m -> Chip(Periods.shortLabel(m), period == m, { period = m }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextInput(previous, { previous = it.filter(Char::isDigit).take(9) }, "Previous", keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f), testTag = "meter_previous")
            TextInput(current, { current = it.filter(Char::isDigit).take(9) }, "Current", keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f), testTag = "meter_current")
        }
        MoneyField(rate, { rate = it }, "Rate per unit", imeAction = ImeAction.Done)
        when (bill) {
            is MeterBilling.Result.Ok -> Text("${Words.plural(bill.unitsUsed.toInt(), "unit")} · ${Money.format(bill.amount)}", style = MaterialTheme.typography.titleMedium,
                color = Brand.TealLink, modifier = Modifier.testTag("meter_total"))
            is MeterBilling.Result.Error -> if (current.isNotBlank()) Text(bill.message, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

@Composable
private fun OtherChargeSheet(error: String?, onDismiss: () -> Unit, onSave: (String, String, LocalDate) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    AppSheet(onDismiss = onDismiss, title = "Other charge", primaryLabel = "Add charge", onPrimary = { onSave(title, amount, date) },
        unsaved = title.isNotBlank() || amount.isNotBlank(), error = error) {
        TextInput(title, { title = it }, "What for", placeholder = "Parking, gas cylinder, key copy…", testTag = "charge_title")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Parking", "Water tanker", "Gas", "Repairs").forEach { t -> Chip(t, title == t, { title = t }) }
        }
        MoneyField(amount, { amount = it }, "Amount", testTag = "charge_amount")
        DateField("Date", date, { date = it })
    }
}

@Composable
private fun EscalationSheet(lease: LeaseView, currentRent: Long, error: String?, onDismiss: () -> Unit, onSave: (Int, Int, YearMonth?) -> Unit) {
    val existing = lease.lease.escalation
    var bp by rememberSaveable { mutableStateOf(existing?.percentBp ?: 500) }
    var custom by rememberSaveable { mutableStateOf(if (existing != null && existing.percentBp !in listOf(500, 800, 1000)) Percent.label(existing.percentBp).removeSuffix("%") else "") }
    var every by rememberSaveable { mutableStateOf(existing?.everyMonths ?: 12) }
    var first by remember { mutableStateOf(RentEscalation.nextAnniversary(lease.lease.startDate, every, YearMonth.now())) }
    val customAtStart = rememberSaveable { custom }
    val effectiveBp = if (custom.isNotBlank()) Percent.parse(custom) ?: 0 else bp
    AppSheet(
        onDismiss = onDismiss, title = "Automatic rent increase",
        subtitle = "Rent goes up by itself on schedule. Current rent: ${Money.format(currentRent)}.",
        primaryLabel = "Save", onPrimary = { onSave(effectiveBp, every, first) }, testTag = "escalation_sheet",
        unsaved = custom != customAtStart || bp != (existing?.percentBp ?: 500) || every != (existing?.everyMonths ?: 12), error = error,
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(500, 800, 1000).forEach { v -> Chip(Percent.label(v), custom.isBlank() && bp == v, { bp = v; custom = "" }) }
        }
        TextInput(custom, { custom = it.filter { c -> c.isDigit() || c == '.' }.take(5) }, "Other %", keyboardType = KeyboardType.Decimal,
            placeholder = "e.g. 7.5", imeAction = ImeAction.Done)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(11, 12).forEach { m ->
                Chip("Every $m months", every == m, {
                    every = m
                    first = RentEscalation.nextAnniversary(lease.lease.startDate, m, YearMonth.now())
                })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("First increase", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.weight(1f))
            IconButton(onClick = { if (first.minusMonths(1).isAfter(YearMonth.now())) first = first.minusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Earlier", tint = Brand.TealLink)
            }
            Text(Periods.shortLabel(first), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
            IconButton(onClick = { first = first.plusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Later", tint = Brand.TealLink)
            }
        }
        if (effectiveBp > 0) {
            Text(
                "From ${Periods.shortLabel(first)}: ${Money.format(RentEscalation.increase(currentRent, effectiveBp))} · then every $every months",
                style = MaterialTheme.typography.titleSmall, color = Brand.TealLink, modifier = Modifier.testTag("escalation_result"),
            )
        }
        if (existing != null) {
            LinkButton("Remove automatic increase", { onSave(0, every, null) }, Modifier.fillMaxWidth(), tone = ButtonTone.Danger)
        }
    }
}

@Composable
private fun RenewDialog(lease: LeaseView, error: String?, onDismiss: () -> Unit, onSave: (LocalDate, String, String) -> Unit) {
    val currentEnd = lease.lease.endDate ?: LocalDate.now()
    var end by remember { mutableStateOf(LeaseValidator.defaultEndDate(currentEnd.plusDays(1), lease.lease.type)) }
    val billedNow = lease.lease.rentFor(YearMonth.now())
    var rent by rememberSaveable { mutableStateOf(Money.toInputText(billedNow)) }
    var maintenance by rememberSaveable { mutableStateOf(Money.toInputText(lease.lease.maintenance)) }
    val currentRent = Money.parseRupees(rent) ?: 0L
    AppSheet(
        onDismiss = onDismiss, title = "Renew agreement", subtitle = "Bills already created keep their old amount.",
        primaryLabel = "Renew", onPrimary = { onSave(end, if (lease.lease.isLease) "0" else rent, maintenance) },
        unsaved = rent != Money.toInputText(billedNow) || maintenance != Money.toInputText(lease.lease.maintenance), error = error,
    ) {
        DateField("New end date", end, { end = it })
        if (!lease.lease.isLease) {
            MoneyField(rent, { rent = it }, "Monthly rent from next bill")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 8, 10).forEach { pct ->
                    val raised = RentEscalation.increase(billedNow, pct * 100)
                    Chip("+$pct% · ${Money.format(raised)}", currentRent == raised, { rent = Money.toInputText(raised) })
                }
            }
        }
        MoneyField(maintenance, { maintenance = it }, "Maintenance (optional)", imeAction = ImeAction.Done)
    }
}

internal fun ordinal(day: Int): String = when {
    day in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}

/** The last few tenant photos, already decoded. */
private object PhotoCache {
    private val cache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(12)
    fun get(path: String): androidx.compose.ui.graphics.ImageBitmap? = cache.get(path)
    fun put(path: String, bitmap: androidx.compose.ui.graphics.ImageBitmap) { cache.put(path, bitmap) }
}

