package com.tenura.app.ui.receipt

import androidx.compose.ui.text.input.KeyboardCapitalization
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.AppSnackbarHost
import androidx.compose.foundation.layout.heightIn
import com.tenura.app.ui.components.SavedCheck
import com.tenura.app.domain.BusinessProfile
import com.tenura.app.receipt.PdfPreview
import com.tenura.app.receipt.LocalPdfPreview
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.input.ImeAction
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.Chip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.tenura.app.domain.Phone
import com.tenura.app.ui.components.premiumShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.data.ReceiptData
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.domain.ReceiptBreakdown
import com.tenura.app.receipt.ReceiptPdf
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.BrassButton
import com.tenura.app.ui.components.LogoMark
import com.tenura.app.ui.components.LogoSeal
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReceiptScreen(onDone: () -> Unit, viewModel: ReceiptViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var autoShared by rememberSaveable { mutableStateOf(false) }
    var reversing by remember { mutableStateOf(false) }
    // "Payment saved": a check that draws itself, then fades after a moment. Once per receipt.
    var greeted by rememberSaveable { mutableStateOf(false) }
    var showSaved by remember { mutableStateOf(false) }
    LaunchedEffect(state.data != null) {
        if (state.data != null && viewModel.justSaved && !greeted) {
            greeted = true; showSaved = true
            kotlinx.coroutines.delay(2_200); showSaved = false
        }
    }

    val openPreview = LocalPdfPreview.current
    // Builds the PDF and opens the preview, where it can be checked before sharing, saving or printing.
    fun preview(data: ReceiptData) {
        scope.launch {
            val file = withContext(Dispatchers.IO) { ReceiptPdf.write(context, data) }
            openPreview(
                context,
                PdfPreview(
                    file, "Receipt ${data.receiptNo}",
                    com.tenura.app.domain.ShareMessages.receipt(data.receiptNo, data.amount, data.tenantName, data.unitLabel, data.periodLabel, data.businessName,
                        if (data.reversed) 0 else data.balanceDue),
                ),
            )
        }
    }

    // Without a business name the tenant would get a receipt from "Your business name", so ask for it first.
    var askingName by rememberSaveable { mutableStateOf(false) }
    fun share(data: ReceiptData) { if (state.named || data.reversed) preview(data) else askingName = true }

    LaunchedEffect(state.data) {
        val data = state.data
        if (data != null && viewModel.shareOnOpen && !autoShared) {
            autoShared = true
            share(data)
        }
    }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() } }

    Box(Modifier.fillMaxSize().background(Brand.Teal)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDone, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Text("Rent receipt", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            val data = state.data
            if (data == null) {
                if (!state.loading) Text("Receipt not found.", color = Color.White, modifier = Modifier.padding(24.dp))
            } else {
                Box(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
                        ReceiptCard(data)
                    }
                    SavedCheck(showSaved, Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
                }
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrassButton("Share PDF", { share(data) }, Modifier.weight(1f).testTag("share_receipt"))
                    if (!data.reversed) {
                        TextButton(onClick = { reversing = true }, modifier = Modifier.heightIn(min = 52.dp)) {
                            Text("Reverse", color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                    TextButton(onClick = onDone, modifier = Modifier.heightIn(min = 52.dp)) { Text("Done", color = Color.White) }
                }
            }
        }
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (askingName) {
        var name by rememberSaveable { mutableStateOf("") }
        AppSheet(
            onDismiss = { askingName = false }, title = "Whose name goes on the receipt?",
            subtitle = "Tenants see it at the top. You can add your phone and address later in Settings.",
            primaryLabel = "Save & continue", primaryEnabled = name.isNotBlank(),
            onPrimary = { viewModel.saveBusinessName(name) { askingName = false; preview(it) } },
            testTag = "receipt_name_sheet",
        ) {
            TextInput(name, { name = it }, "Your name or business name", placeholder = "Lakeview Rentals", maxLength = BusinessProfile.NAME_MAX,
                capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done, testTag = "receipt_name")
            LinkButton("Continue without a name", { askingName = false; state.data?.let(::preview) })
        }
    }

    if (reversing) {
        var reason by remember { mutableStateOf("") }
        AppSheet(
            onDismiss = { reversing = false },
            title = "Reverse this payment?",
            subtitle = "For a payment entered by mistake or a bounced cheque. The receipt stays in history marked REVERSED, and the amount is added back to the balance.",
            primaryLabel = "Reverse payment",
            onPrimary = { viewModel.reverse(reason); reversing = false },
            destructive = true,
            primaryEnabled = reason.isNotBlank(),
        ) {
            Text("Choose or type the reason first", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Entered by mistake", "Cheque bounced", "Duplicate entry").forEach { r ->
                    Chip(r, reason == r, { reason = r })
                }
            }
            TextInput(reason, { reason = it }, "Reason", testTag = "reverse_reason", imeAction = ImeAction.Done)
        }
    }
}

/**
 * Premium "ticket" receipt: teal header, highlighted amount, perforated tear line,
 * details grid, breakdown table and an official round seal.
 * @param notchColor colour behind the card, so the perforation notches look cut out.
 */
@Composable
fun ReceiptCard(data: ReceiptData, notchColor: Color = Brand.Teal) {
    val shape = RoundedCornerShape(24.dp)
    val statusColor = if (data.reversed) Brand.DangerText else Brand.SuccessText
    val statusTint = if (data.reversed) Brand.DangerTint else Brand.SuccessTint

    Box(Modifier.fillMaxWidth().premiumShadow(shape, 18.dp).clip(shape).background(Brand.Card).testTag("receipt_card")) {
        // Faint brand watermark behind the content.
        LogoMark(Modifier.align(Alignment.Center).size(240.dp), color = Brand.TealLink.copy(alpha = 0.03f))

        Column {
            // ---------------- Header
            Box(Modifier.fillMaxWidth().background(Brand.Teal)) {
                LogoMark(Modifier.align(Alignment.CenterEnd).offset(x = 40.dp).size(130.dp), color = Brand.Brass.copy(alpha = 0.07f))
                Row(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    LogoSeal(Modifier.size(52.dp).testTag("receipt_seal"))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(data.businessName, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BusinessProfile.receiptContactLines(data.businessAddress, data.businessPhone, data.businessEmail).forEach { line ->
                            Text(line, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodySmall)
                        }
                        if (data.ownerPan.isNotBlank()) Text("Owner PAN: " + data.ownerPan, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("receipt_pan"))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(Brand.Brass))

            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                // ---------------- Title row
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("RENT RECEIPT", color = Brand.BrassText, style = MaterialTheme.typography.labelMedium, letterSpacing = 2.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            data.receiptNo, color = Brand.TealLink, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Brand.TealTint).padding(horizontal = 8.dp, vertical = 3.dp).testTag("receipt_no"),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Date", color = Brand.Muted, style = MaterialTheme.typography.labelSmall)
                        Text(Periods.dateLabel(data.date), color = Brand.Ink, style = MaterialTheme.typography.titleSmall)
                    }
                }
                Spacer(Modifier.height(16.dp))

                // ---------------- Amount panel
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brand.Background).border(1.dp, Brand.Line, RoundedCornerShape(18.dp)).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(statusTint).padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (data.reversed) Icons.Filled.Close else Icons.Filled.Check, contentDescription = null, tint = statusColor, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (data.reversed) "Reversed" else "Payment received", color = statusColor, style = MaterialTheme.typography.labelMedium, modifier = Modifier.testTag("status_badge"))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        Money.format(data.amount), color = Brand.TealLink, style = MaterialTheme.typography.displaySmall,
                        textDecoration = if (data.reversed) TextDecoration.LineThrough else null,
                    )
                    Text(data.amountInWords, color = Brand.Muted, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
                }
            }

            // ---------------- Perforation
            Perforation(notchColor)

            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                // ---------------- Details grid
                val cells = buildList {
                    add("Received from" to data.tenantName)
                    add("Mobile" to Phone.display(data.tenantPhone))
                    add("Property" to data.propertyName)
                    add("Unit" to data.unitLabel + " · " + data.unitType)
                    add("For the period" to data.periodLabel)
                    add("Paid via" to data.mode.label)
                    if (data.reference.isNotBlank()) add("Reference" to data.reference)
                    if (data.note.isNotBlank()) add("Note" to data.note)
                }
                cells.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        pair.forEach { (label, value) -> DetailCell(label, value, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(12.dp))

                // ---------------- Breakdown
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, Brand.Line, RoundedCornerShape(16.dp))) {
                    ReceiptBreakdown.rows(data.periodLabel, data.amount, data.rentPart, data.maintenancePart).forEach { (label, amount) ->
                        BreakdownRow(label, Money.format(amount))
                    }
                    Row(
                        Modifier.fillMaxWidth().background(Brand.TealTint).padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Total received", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink, modifier = Modifier.weight(1f))
                        Text(Money.format(data.amount), style = MaterialTheme.typography.titleMedium, color = Brand.TealLink)
                    }
                    if (data.balanceDue > 0) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp).testTag("balance_due"), verticalAlignment = Alignment.CenterVertically) {
                            Text("Balance still due", style = MaterialTheme.typography.titleSmall, color = Brand.DangerText, modifier = Modifier.weight(1f))
                            Text(Money.format(data.balanceDue), style = MaterialTheme.typography.titleMedium, color = Brand.DangerText)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))

                // ---------------- Seal + signature
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Seal(initialsOf(data.businessName), com.tenura.app.domain.ReceiptSeal.status(data.reversed, data.balanceDue), data.date, statusColor)
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("for " + data.businessName, color = Brand.TealLink, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(18.dp))
                        Box(Modifier.width(150.dp).height(1.dp).background(Brand.Brass))
                        Spacer(Modifier.height(4.dp))
                        Text("Authorised signatory", color = Brand.Muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Thank you for your payment", color = Brand.Ink, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text("Computer-generated receipt · no signature required", color = Brand.Muted, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun DetailCell(label: String, value: String, modifier: Modifier) {
    Column(modifier.padding(end = 10.dp)) {
        Text(label, color = Brand.Muted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = Brand.Ink, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BreakdownRow(label: String, amount: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(amount, style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
    }
    HorizontalDivider(color = Brand.Line)
}

/** Dashed tear line with half-circle notches cut into both edges. */
@Composable
private fun Perforation(notchColor: Color) {
    Box(Modifier.fillMaxWidth().height(36.dp)) {
        Box(Modifier.align(Alignment.CenterStart).offset(x = (-14).dp).size(28.dp).clip(CircleShape).background(notchColor))
        Box(Modifier.align(Alignment.CenterEnd).offset(x = 14.dp).size(28.dp).clip(CircleShape).background(notchColor))
        val dash = Brand.Outline
        Canvas(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 24.dp).height(2.dp)) {
            drawLine(
                color = dash, start = Offset(0f, size.height / 2), end = Offset(size.width, size.height / 2), strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx())), cap = StrokeCap.Round,
            )
        }
    }
}

/** Round, slightly rotated official seal: business initials, status and date. */
@Composable
private fun Seal(initials: String, status: String, date: java.time.LocalDate, color: Color) {
    Box(
        Modifier.rotate(-10f).size(92.dp).border(2.dp, color, CircleShape).padding(5.dp).border(1.dp, color.copy(alpha = 0.6f), CircleShape).semantics(mergeDescendants = true) {}.testTag("stamp"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(initials, color = color, style = MaterialTheme.typography.labelSmall, letterSpacing = 2.sp)
            Text(status, color = color, style = if (status.length > 4) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleLarge)
            Text(
                com.tenura.app.domain.ReceiptSeal.dateStamp(date.dayOfMonth, date.monthValue, date.year),
                color = color, style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

internal fun initialsOf(name: String): String = com.tenura.app.domain.ReceiptSeal.initials(name)
