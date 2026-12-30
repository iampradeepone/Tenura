package com.tenura.app.ui.settings

import com.tenura.app.ui.lock.ConfirmIdentity
import com.tenura.app.ui.backup.DrivePhase
import com.tenura.app.ui.backup.busyLabel
import com.tenura.app.domain.BackupSummary
import com.tenura.app.domain.Email
import com.tenura.app.data.letterheadAddress
import com.tenura.app.ui.components.WhatsAppPreviewText
import com.tenura.app.ui.components.AppSnackbarHost
import com.tenura.app.ui.components.OfficeStreetScene
import com.tenura.app.ui.components.StreetHero
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.tenura.app.ui.theme.DarkPalette
import com.tenura.app.ui.theme.LightPalette
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.border
import com.tenura.app.ui.components.SearchField
import com.tenura.app.domain.Upi
import com.tenura.app.domain.SettingsSearch
import com.tenura.app.domain.BusinessProfile
import com.tenura.app.ui.backup.rememberBackupFileRestore
import com.tenura.app.data.BackupTarget
import com.tenura.app.ui.backup.DriveConsentHandler
import com.tenura.app.ui.backup.DriveBackupViewModel
import com.tenura.app.domain.ReminderStyle
import com.tenura.app.domain.ReminderSettings
import com.tenura.app.ui.components.AppSwitch
import com.tenura.app.domain.Words
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.TenuraApp
import com.tenura.app.data.RentException
import com.tenura.app.domain.DisplaySize
import com.tenura.app.domain.ThemeMode
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.ConfirmDialog
import com.tenura.app.ui.components.LogoMark
import com.tenura.app.ui.components.AppIcons
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.isLargeText
import com.tenura.app.ui.components.skylineStatusBar
import com.tenura.app.ui.components.skylineTextBackground
import com.tenura.app.ui.dashboard.rememberSkylinePhase
import com.tenura.app.data.WhatsAppApp
import com.tenura.app.domain.BackupFormat
import com.tenura.app.domain.DocumentRules
import com.tenura.app.work.AutoBackupWorker
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tenura.app.domain.Money
import androidx.compose.material.icons.filled.Warning
import com.tenura.app.ui.components.premiumShadow
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class SettingsSheet { BUSINESS, UPI, PREFIX, LATE_FEE, METER }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    onManageProperties: () -> Unit,
    onViewTour: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onRestartRequired: () -> Unit,
    openBackup: Boolean = false,
    onBackupOpened: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val s = state.settings
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val aboutSubtitle = remember(context) {
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        version?.let { "Tenura · version $it" } ?: "Tenura"
    }
    val scope = rememberCoroutineScope()
    val backup = remember { (context.applicationContext as TenuraApp).container.backupManager }
    var sheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    val appearancePrefs = remember { (context.applicationContext as TenuraApp).container.appearance }
    val appearance by appearancePrefs.state.collectAsStateWithLifecycle()
    val securityPrefs = remember { (context.applicationContext as TenuraApp).container.security }
    val blockScreenshots by securityPrefs.blockScreenshots.collectAsStateWithLifecycle()

    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() } }

    val container = remember { (context.applicationContext as TenuraApp).container }
    val autoBackupPrefs = container.autoBackup
    val autoBackup by autoBackupPrefs.state.collectAsStateWithLifecycle()
    val whatsApp by container.messaging.app.collectAsStateWithLifecycle()
    val installedWhatsApps = remember { container.messaging.installed() }
    val reminderSettings by container.messaging.reminders.collectAsStateWithLifecycle()
    var showDriveBackups by rememberSaveable { mutableStateOf(false) }
    val needsReconnect by remember { container.driveLink.needsReconnect }.collectAsStateWithLifecycle()
    val driveVm: DriveBackupViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = AppViewModelProvider.Factory)
    val driveState by driveVm.state.collectAsStateWithLifecycle()
    var confirmEraseSample by rememberSaveable { mutableStateOf(false) }
    val documentsBytes by produceState(0L) { value = withContext(Dispatchers.IO) { container.documents.totalBytes() } }

    val autoDestinationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupFormat.MIME)) { uri ->
        if (uri != null) {
            autoBackupPrefs.setDestination(uri)
            AutoBackupWorker.sync(context, true)
            AutoBackupWorker.runNow(context)
            viewModel.showMessage("Automatic backup is on. The first backup is running now.")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupFormat.MIME)) { uri ->
        if (uri != null) scope.launch {
            try {
                val size = backup.exportTo(uri)
                autoBackupPrefs.recordManual()
                viewModel.showMessage("Backup saved · ${DocumentRules.sizeLabel(size)}")
            } catch (e: Exception) {
                viewModel.showMessage((e as? RentException)?.message ?: "Backup failed")
            }
        }
    }
    val localRestore = rememberBackupFileRestore(backup, onRestartRequired, viewModel::showMessage)
    val fileBackupEnabled = autoBackup.enabled && autoBackup.target == BackupTarget.FILE && autoBackup.uri != null

    var query by rememberSaveable { mutableStateOf("") }
    val shown = SettingsSearch.matches(query)
    fun visible(e: SettingsSearch.Entry) = e in shown
    val profile = state.profile
    val settingsScroll = rememberScrollState()
    val backupRequester = remember { BringIntoViewRequester() }
    val backupVisible = visible(SettingsSearch.Entry.BACKUP) || visible(SettingsSearch.Entry.DATA)
    LaunchedEffect(openBackup, backupVisible) {
        // Opened from a backup notification: clear any search so the Backup section shows, then scroll to it.
        if (openBackup && !backupVisible) query = ""
    }

    val clockPhase = rememberSkylinePhase()
    Box(Modifier.fillMaxSize().background(Brand.Background).skylineStatusBar(clockPhase)) {
        Column(Modifier.fillMaxSize().verticalScroll(settingsScroll)) {
            val largeText = isLargeText()
            StreetHero(
                clockPhase,
                Modifier.testTag("profile_card"),
                onClick = { sheet = SettingsSheet.BUSINESS },
                scene = { OfficeStreetScene(clockPhase, s.businessName) },
                top = {
                    HeroHeading {
                        Text("Business profile", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        EditPill { sheet = SettingsSheet.BUSINESS }
                    }
                },
                bottom = {
                    // Left side only: the office front on the right carries the business name on its signboard.
                    // The full letterhead (address, Ph, Email) reads exactly as the receipt prints it.
                    Column(Modifier.fillMaxWidth(if (largeText) 1f else 0.64f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                LogoMark(Modifier.size(24.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(s.businessName.ifBlank { "Add your business name" }, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        val contact = BusinessProfile.receiptContactLines(s.letterheadAddress, s.phone, s.email.takeIf { Email.isValid(it) }.orEmpty())
                        Column(Modifier.testTag("profile_contact"), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            if (contact.isEmpty()) {
                                Text("Add address and phone for receipts", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodySmall)
                            }
                            contact.forEach { line ->
                                val label = line.startsWith("Ph: ") || line.startsWith("Email: ")
                                Text(
                                    line, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    color = Color.White.copy(alpha = if (label) 0.74f else 0.9f),
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        val receiptLabel = "Receipts " + LocalDate.now().year
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Stat("${state.propertyCount}", if (state.propertyCount == 1) "Property" else "Properties", Modifier.weight(1.3f).fillMaxHeight())
                            Stat("${state.unitCount}", if (state.unitCount == 1) "Unit" else "Units", Modifier.weight(0.8f).fillMaxHeight())
                            Stat("${state.issuedThisYear}", receiptLabel, Modifier.weight(1.2f).fillMaxHeight())
                        }
                    }
                },
            )
            // The receipt checklist (until the profile is complete) sits right under the hero, on its own teal card.
            if (!profile.complete) {
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).clip(RoundedCornerShape(20.dp)).background(Brand.Teal).padding(4.dp)) {
                    ProfileMeter(profile) { item -> sheet = if (item == BusinessProfile.Item.UPI) SettingsSheet.UPI else SettingsSheet.BUSINESS }
                }
            }

            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                SearchField(query, { query = it }, "Search settings — e.g. late fee, UPI, backup", testTag = "settings_search")
                if (shown.isEmpty()) {
                    Text(
                        "Nothing matches “${query.trim()}”. Try words like rent, receipt, WhatsApp or backup.",
                        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                        modifier = Modifier.padding(horizontal = 6.dp).testTag("settings_no_match"),
                    )
                }

                val showBusiness = visible(SettingsSearch.Entry.BUSINESS)
                val showUpi = visible(SettingsSearch.Entry.UPI)
                val showReceipt = visible(SettingsSearch.Entry.RECEIPT)
                if (showBusiness || showUpi || showReceipt) Group("Business & receipts") {
                    if (showBusiness) SettingsRow(Icons.Filled.AccountBox, "Business details", state.businessSummary.ifEmpty { "Name, address and phone on receipts" },
                        onClick = { sheet = SettingsSheet.BUSINESS }, testTag = "row_business")
                    if (showBusiness && showUpi) RowDivider()
                    if (showUpi) SettingsRow(
                        AppIcons.Qr, "UPI ID", s.upiId.ifBlank { "For pay-by-QR and reminder links" },
                        onClick = { sheet = SettingsSheet.UPI }, iconTint = Brand.BrassText, iconBg = Brand.BrassTint, testTag = "row_upi",
                        badge = if (s.upiId.isBlank()) ValueBadge("Not set", BadgeTone.WARN) else null,
                    )
                    if ((showBusiness || showUpi) && showReceipt) RowDivider()
                    if (showReceipt) SettingsRow(
                        Icons.Filled.Create, "Receipt numbering", "Restarts at 0001 every January", onClick = { sheet = SettingsSheet.PREFIX },
                        badge = ValueBadge(state.nextReceipt, BadgeTone.CODE), testTag = "row_prefix",
                    )
                }

                val showFee = visible(SettingsSearch.Entry.LATE_FEE)
                val showMeter = visible(SettingsSearch.Entry.METER)
                val showProps = visible(SettingsSearch.Entry.PROPERTIES)
                if (showFee || showMeter || showProps) Group("Billing rules") {
                    if (showFee) SettingsRow(
                        Icons.Filled.Warning, "Late fee", if (s.lateFeeEnabled) state.lateFeeSummary else "No fee for late rent",
                        onClick = { sheet = SettingsSheet.LATE_FEE }, testTag = "row_late_fee",
                        badge = if (s.lateFeeEnabled) ValueBadge("On", BadgeTone.GOOD) else ValueBadge("Off", BadgeTone.NEUTRAL),
                    )
                    if (showFee && showMeter) RowDivider()
                    if (showMeter) SettingsRow(AppIcons.Meter, "Meter rates", state.meterSummary, onClick = { sheet = SettingsSheet.METER }, testTag = "row_meter")
                    if ((showFee || showMeter) && showProps) RowDivider()
                    if (showProps) SettingsRow(Icons.Filled.Home, "Properties & units", "${Words.plural(state.propertyCount, "property")} · ${Words.plural(state.unitCount, "unit")}",
                        onClick = onManageProperties, testTag = "row_properties")
                }

                if (visible(SettingsSearch.Entry.REMINDERS)) Group("Reminders") {
                    ReminderSettingsSection(
                        settings = reminderSettings,
                        onChange = container.messaging::setReminders,
                        businessName = s.businessName,
                        upiId = s.upiId,
                        installed = installedWhatsApps,
                        app = whatsApp,
                        onApp = container.messaging::setApp,
                    )
                }

                if (visible(SettingsSearch.Entry.APPEARANCE)) Group("Appearance") {
                    Column(Modifier.padding(14.dp)) {
                        Text("Theme", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                        Spacer(Modifier.height(10.dp))
                        ThemePicker(appearance.theme) { appearancePrefs.setTheme(it) }
                    }
                    RowDivider()
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Display size", style = MaterialTheme.typography.titleSmall, color = Brand.Ink, modifier = Modifier.weight(1f))
                            Text(appearance.size.description, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        Spacer(Modifier.height(10.dp))
                        DisplaySizePicker(appearance.size) { appearancePrefs.setSize(it) }
                    }
                }

                if (backupVisible) {
                    LaunchedEffect(openBackup) {
                        if (openBackup) {
                            backupRequester.bringIntoView()
                            onBackupOpened()
                        }
                    }
                    val driveOn = autoBackup.enabled && autoBackup.target == BackupTarget.DRIVE && !driveState.account.isNullOrBlank()
                    val nightly = when {
                        fileBackupEnabled -> BackupSummary.Nightly.FILE
                        driveOn -> BackupSummary.Nightly.DRIVE
                        else -> BackupSummary.Nightly.OFF
                    }
                    BackupSection(
                        line = BackupSummary.line(
                            nightly, !driveState.account.isNullOrBlank(), needsReconnect, autoBackup.lastVerified,
                            if (autoBackup.target == BackupTarget.FILE) autoBackup.lastSuccess else null,
                            autoBackup.lastError, autoBackup.locationName, lastManual = autoBackup.lastManual,
                        ),
                        drive = DriveCardState(
                            account = driveState.account, nightlyOn = driveOn, nightlyToFile = fileBackupEnabled, paused = needsReconnect,
                            busy = driveState.busy || localRestore.busy,
                            busyLabel = if (driveState.busy) busyLabel(driveState.phase) else null,
                            backupsCount = driveState.backups?.size,
                            message = driveState.message.takeUnless { showDriveBackups },
                            setupHelp = driveState.setupHelp.takeUnless { showDriveBackups },
                        ),
                        file = FileCardState(
                            documentsSize = DocumentRules.sizeLabel(documentsBytes), nightlyOn = fileBackupEnabled,
                            nightlyToDrive = driveOn, fileName = autoBackup.locationName,
                            lastSaved = listOfNotNull(autoBackup.lastSuccess.takeIf { autoBackup.target == BackupTarget.FILE }, autoBackup.lastManual).maxOrNull(),
                            busy = driveState.busy || localRestore.busy, restoring = localRestore.busy,
                        ),
                        onConnect = { driveVm.connect() },
                        onChangeAccount = { driveVm.connect(chooseAccount = true) },
                        onDriveNightly = { on ->
                            if (on) {
                                val wasFile = fileBackupEnabled
                                autoBackupPrefs.useDrive()
                                AutoBackupWorker.sync(context, true)
                                viewModel.showMessage(if (wasFile) "Nightly backup now goes to Google Drive instead of a file" else "Nightly backup to Google Drive is on")
                            } else {
                                autoBackupPrefs.setEnabled(false)
                                AutoBackupWorker.sync(context, false)
                                viewModel.showMessage("Nightly backup is off")
                            }
                        },
                        onBackUpNow = driveVm::backUpNow,
                        onOpenBackups = { showDriveBackups = true; driveVm.check() },
                        onSaveFile = { exportLauncher.launch(BackupFormat.fileName(LocalDate.now())) },
                        onFileNightly = { on ->
                            if (on) {
                                // A file is chosen each time this is turned on, so the owner always knows where it goes.
                                autoDestinationLauncher.launch(BackupFormat.AUTO_FILE_NAME)
                            } else {
                                autoBackupPrefs.setEnabled(false)
                                AutoBackupWorker.sync(context, false)
                                viewModel.showMessage("Nightly backup file is off")
                            }
                        },
                        onRestoreFile = localRestore.openPicker,
                        modifier = Modifier.bringIntoViewRequester(backupRequester),
                        showBackgroundNotice = nightly != BackupSummary.Nightly.OFF || reminderSettings.notifyOverdue,
                    )
                }

                if (visible(SettingsSearch.Entry.SECURITY)) Group("Security") {
                    // Both switches need the owner's fingerprint, face or screen lock to change either way.
                    val changeLock: (Boolean) -> Unit = { on ->
                        ConfirmIdentity.ask(
                            context, if (on) "Turn on App lock" else "Turn off App lock",
                            onConfirmed = { viewModel.setBiometricLock(on) },
                            onUnavailable = { viewModel.showMessage("Set up a fingerprint or screen lock on this phone first") },
                        )
                    }
                    val changeScreenshots: (Boolean) -> Unit = { on ->
                        ConfirmIdentity.ask(
                            context, if (on) "Block screenshots" else "Allow screenshots",
                            onConfirmed = { securityPrefs.setBlockScreenshots(on) },
                            onUnavailable = { viewModel.showMessage("Set up a fingerprint or screen lock on this phone first") },
                        )
                    }
                    SettingsRow(
                        Icons.Filled.Lock, "App lock", "Fingerprint, face or screen lock when opening the app",
                        onClick = { changeLock(!s.biometricLock) },
                        trailing = {
                            AppSwitch(s.biometricLock, changeLock, "App lock", Modifier.testTag("lock_switch"))
                        },
                    )
                    RowDivider()
                    SettingsRow(
                        AppIcons.NoScreenshot, "Block screenshots",
                        "Stops screenshots and screen recording, and hides the app's preview in Recent apps",
                        onClick = { changeScreenshots(!blockScreenshots) },
                        trailing = {
                            AppSwitch(blockScreenshots, changeScreenshots, "Block screenshots", Modifier.testTag("screenshot_switch"))
                        },
                        testTag = "row_block_screenshots",
                    )
                }

                if (visible(SettingsSearch.Entry.HELP)) Group("Help & about") {
                    SettingsRow(Icons.Filled.PlayArrow, "Welcome tour", "A quick look at what the app does", onClick = onViewTour, testTag = "view_tour")
                    RowDivider()
                    if (state.canLoadSample) {
                        SettingsRow(
                            Icons.Filled.PlayArrow, "Explore with sample data",
                            if (state.sampleBusy) "Adding…" else "Sample tenants, papers, payments and expenses across two financial years",
                            onClick = { viewModel.loadSampleData() }, testTag = "load_sample_row",
                        )
                    } else if (!state.hasSampleData) {
                        SettingsRow(
                            Icons.Filled.Info, "Sample data", "Available only on an empty app, so it never mixes with your records",
                            trailing = {}, testTag = "sample_unavailable_row",
                        )
                    }
                    if (!state.hasSampleData) RowDivider()
                    SettingsRow(Icons.Filled.Info, "About", aboutSubtitle, onClick = onOpenAbout, testTag = "row_about")
                }

                if (visible(SettingsSearch.Entry.DATA)) {
                    if (state.hasSampleData) Group("Careful — this erases data", danger = true) {
                        SettingsRow(
                            Icons.Filled.Refresh, "Erase sample data",
                            if (state.sampleBusy) "Erasing…" else "Removes the sample properties and everything in them",
                            onClick = { confirmEraseSample = true }, iconTint = Brand.DangerText, iconBg = Brand.DangerTint, testTag = "erase_sample_row",
                        )
                    }
                }
            }
        }
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    when (sheet) {
        SettingsSheet.BUSINESS -> BusinessDetailsSheet(s, onDismiss = { sheet = null }) { viewModel.saveBusiness(it); sheet = null }
        SettingsSheet.UPI -> UpiSheet(
            s.upiId, s.businessName, onDismiss = { sheet = null },
            onSave = { viewModel.saveUpi(it); sheet = null },
            onCheckWithOneRupee = { upi ->
                val uri = Upi.payUriOrNull(upi, s.businessName, 100, "Checking my UPI ID")
                if (uri != null) try {
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(uri)))
                } catch (e: android.content.ActivityNotFoundException) {
                    viewModel.showMessage("No UPI app found on this phone")
                }
            },
        )
        SettingsSheet.PREFIX -> ReceiptPrefixSheet(s, onDismiss = { sheet = null }) { viewModel.savePrefix(it); sheet = null }
        SettingsSheet.LATE_FEE -> LateFeeSheet(s, state.lateFeeType, onDismiss = { sheet = null }) { enabled, grace, type, value ->
            viewModel.saveLateFee(enabled, grace, type, value); sheet = null
        }
        SettingsSheet.METER -> MeterRatesSheet(s, onDismiss = { sheet = null }) { e, w -> viewModel.saveMeterRates(e, w); sheet = null }
        null -> Unit
    }

    if (showDriveBackups) {
        DriveBackupsSheet(
            account = driveState.account, backups = driveState.backups, loading = driveState.phase == DrivePhase.CHECKING,
            busy = driveState.busy, onRestore = { showDriveBackups = false; driveVm.restore(it) }, onDismiss = { showDriveBackups = false },
        )
    }
    DriveConsentHandler(driveState, driveVm::onConsentResult)
    LaunchedEffect(driveState.restored) { if (driveState.restored) onRestartRequired() }

    if (confirmEraseSample) {
        ConfirmDialog(
            title = "Erase sample data?",
            message = "Removes the sample properties and everything in them: tenants, payments, receipts, expenses, and anything you added to sample units. Your own properties stay.",
            confirmLabel = "Erase",
            onConfirm = { confirmEraseSample = false; viewModel.eraseSampleData() },
            onDismiss = { confirmEraseSample = false },
        )
    }

}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(skylineTextBackground).padding(horizontal = 8.dp, vertical = 8.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

/** A titled group of rows on one card. */
@Composable
private fun Group(
    title: String,
    danger: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = if (danger) Brand.DangerText else Brand.Muted, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (danger) Modifier.border(1.5.dp, Brand.DangerText.copy(alpha = 0.35f), RoundedCornerShape(22.dp)) else Modifier.premiumShadow(RoundedCornerShape(22.dp), 6.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(Brand.Card),
            content = content,
        )
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = Brand.Line, modifier = Modifier.padding(start = 68.dp))

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    iconTint: Color = Brand.TealLink,
    iconBg: Color = Brand.TealTint,
    testTag: String = "",
    trailing: (@Composable () -> Unit)? = null,
    badge: ValueBadge? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(iconBg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        if (badge != null) {
            ValueBadgeChip(badge, Modifier.testTag("${testTag}_badge"))
        } else if (trailing != null) trailing()
        else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Outline)
    }
}

@Composable
private fun IconTile(icon: ImageVector, tint: Color = Brand.TealLink, background: Color = Brand.TealTint) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Solid brass "Edit" pill for the profile card, so it stands out against the teal and the kolam pattern. */
@Composable
internal fun EditPill(onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Brand.Brass)
            .clickable(onClick = onClick)
            .heightIn(min = 36.dp)
            .padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp)
            .testTag("edit_business"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Edit, contentDescription = null, tint = Brand.TealDeep, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Edit", color = Brand.TealDeep, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Segmented choice where each option has a short title and a caption on a second line.
 * Every option gets the same width and height, and long names never wrap, so the row stays even.
 */
@Composable
internal fun TwoLineOptionRow(options: List<Pair<String, String>>, selected: Int, tagPrefix: String, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(14.dp)).background(Brand.Segment).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, (title, caption) ->
            val isSelected = i == selected
            val bg by animateColorAsState(if (isSelected) Brand.Card else Brand.Segment, label = "option2")
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 6.dp, vertical = 7.dp)
                    .testTag("${tagPrefix}_$i"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    title, style = MaterialTheme.typography.labelLarge, color = if (isSelected) Brand.TealLink else Brand.Ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    caption, style = MaterialTheme.typography.labelSmall, color = if (isSelected) Brand.TealLink.copy(alpha = 0.8f) else Brand.Muted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Everything about reminders in one place: how messages are worded (with a live preview of the real text),
 * whether the UPI ID is added, the daily overdue alert, and — only when both are installed — which WhatsApp opens.
 */
@Composable
internal fun ReminderSettingsSection(
    settings: ReminderSettings,
    onChange: (ReminderSettings) -> Unit,
    businessName: String,
    upiId: String,
    installed: List<WhatsAppApp>,
    app: WhatsAppApp,
    onApp: (WhatsAppApp) -> Unit,
) {
    Column(Modifier.padding(14.dp).testTag("reminder_settings")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.AutoMirrored.Filled.Send, Brand.SuccessText, Brand.SuccessTint)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Message style", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text("Used for every WhatsApp reminder, including Remind all", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        Spacer(Modifier.height(12.dp))
        TwoLineOptionRow(ReminderStyle.entries.map { it.label to it.caption }, ReminderStyle.entries.indexOf(settings.style), "style") {
            onChange(settings.copy(style = ReminderStyle.entries[it]))
        }
        Spacer(Modifier.height(12.dp))
        // Live preview: exactly what the tenant will receive.
        val name = businessName.ifBlank { "Your business" }
        val samples = if (settings.style == ReminderStyle.AUTO) {
            listOf("Up to ${ReminderSettings.AUTO_FIRM_AFTER_DAYS} days late" to 6, "After ${ReminderSettings.AUTO_FIRM_AFTER_DAYS} days" to 24)
        } else listOf(null to 6)
        samples.forEach { (caption, days) ->
            if (caption != null) Text(caption, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.ChatBackground).padding(10.dp),
            ) {
                WhatsAppPreviewText(
                    settings.message("Ramesh Kumar", "A-203", Money.rupees(18_500), java.time.YearMonth.now(), days, name, upiId),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Ink,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.ChatBubble).padding(12.dp).testTag("reminder_preview_$days"),
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    RowDivider()
    SettingsRow(
        AppIcons.Qr, "Add my UPI ID",
        if (upiId.isBlank()) "Set your UPI ID under Business & receipts first" else "Tenants can pay straight from the message ($upiId)",
        onClick = { onChange(settings.copy(includeUpi = !settings.includeUpi)) },
        trailing = { AppSwitch(settings.includeUpi && upiId.isNotBlank(), { onChange(settings.copy(includeUpi = it)) }, "Add my UPI ID", Modifier.testTag("include_upi_switch")) },
    )
    RowDivider()
    SettingsRow(
        Icons.Filled.Warning, "Daily overdue alert", "A notification each morning when any rent is overdue",
        onClick = { onChange(settings.copy(notifyOverdue = !settings.notifyOverdue)) },
        trailing = { AppSwitch(settings.notifyOverdue, { onChange(settings.copy(notifyOverdue = it)) }, "Daily overdue alert", Modifier.testTag("notify_overdue_switch")) },
    )
    RowDivider()
    if (installed.size >= 2) {
        Column(Modifier.padding(14.dp)) {
            Text("Open reminders in", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
            Text("Both WhatsApp apps are installed. Pick one so it opens directly.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            Spacer(Modifier.height(12.dp))
            val options = listOf(WhatsAppApp.ASK) + installed
            TwoLineOptionRow(options.map { it.title to it.caption }, options.indexOf(app).coerceAtLeast(0), "wa") { onApp(options[it]) }
        }
    } else {
        SettingsRow(
            Icons.AutoMirrored.Filled.Send, "Reminders open in",
            installed.singleOrNull()?.label ?: "WhatsApp isn't installed — install it to send reminders",
            iconTint = if (installed.isEmpty()) Brand.DangerText else Brand.SuccessText,
            iconBg = if (installed.isEmpty()) Brand.DangerTint else Brand.SuccessTint,
            trailing = {}, testTag = "wa_status",
        )
    }
}

// ====================================================================== v3.6 pieces

enum class BadgeTone { GOOD, WARN, NEUTRAL, CODE }

/** A short value shown at the end of a row instead of the arrow: "Not set", "On", "RCPT/2026/0043". */
data class ValueBadge(val text: String, val tone: BadgeTone)

@Composable
internal fun ValueBadgeChip(badge: ValueBadge, modifier: Modifier = Modifier) {
    val (bg, fg) = when (badge.tone) {
        BadgeTone.GOOD -> Brand.SuccessTint to Brand.SuccessText
        BadgeTone.WARN -> Brand.BrassTint to Brand.BrassText
        BadgeTone.NEUTRAL -> Brand.Segment to Brand.Muted
        BadgeTone.CODE -> Brand.TealTint to Brand.TealLink
    }
    Text(
        badge.text,
        style = if (badge.tone == BadgeTone.CODE) MaterialTheme.typography.labelMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        else MaterialTheme.typography.labelMedium,
        color = fg, maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** "Receipt profile · 3 of 4" with a brass bar, ticks for what's done and a button for each missing item. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ProfileMeter(profile: BusinessProfile.Completeness, onAdd: (BusinessProfile.Item) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(skylineTextBackground).padding(12.dp).testTag("profile_meter")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Receipt profile · ${profile.done.size} of ${profile.total}", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text("${profile.percent}%", color = Brand.Brass, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth(profile.percent / 100f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Brass))
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            profile.done.forEach { item ->
                Text("✓ " + item.label, color = Color.White, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 6.dp))
            }
            profile.missing.forEach { item ->
                Text("+ Add " + (if (item == BusinessProfile.Item.UPI) "UPI ID" else item.label.lowercase()), color = Brand.TealDeep, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Brand.Brass).clickable { onAdd(item) }
                        .heightIn(min = 32.dp).padding(horizontal = 12.dp, vertical = 7.dp).testTag("profile_add_${item.name}"))
            }
        }
    }
}


/** System / Light / Dark as small pictures of the app, so the choice is obvious before tapping. */
@Composable
internal fun ThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEachIndexed { i, mode ->
            val on = mode == selected
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .border(2.dp, if (on) Brand.TealLink else Brand.Segment, RoundedCornerShape(14.dp))
                    .clickable { onSelect(mode) }.padding(6.dp).testTag("theme_$i"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(9.dp))) {
                    if (mode != ThemeMode.DARK) MiniScreen(LightPalette, Modifier.weight(1f))
                    if (mode != ThemeMode.LIGHT) MiniScreen(DarkPalette, Modifier.weight(1f))
                }
                Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (on) Brand.TealLink else Brand.Muted, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun MiniScreen(p: com.tenura.app.ui.theme.Palette, modifier: Modifier) {
    Column(modifier.fillMaxHeight().background(p.background).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(3.dp)).background(p.teal))
        Box(Modifier.fillMaxWidth(0.7f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.outline))
        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(4.dp)).background(p.card))
    }
}

/** Display size as "Aa" at each size. */
@Composable
internal fun DisplaySizePicker(selected: DisplaySize, onSelect: (DisplaySize) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Segment).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DisplaySize.entries.forEachIndexed { i, size ->
            val on = size == selected
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(11.dp)).background(if (on) Brand.Card else Color.Transparent)
                    .clickable { onSelect(size) }.padding(vertical = 4.dp).testTag("size_$i")
                    .semantics { contentDescription = "Display size " + size.label },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Aa", fontSize = (19 * size.scale).sp, fontWeight = FontWeight.Bold, color = if (on) Brand.TealLink else Brand.Muted)
                Text(size.label, style = MaterialTheme.typography.labelSmall, color = if (on) Brand.TealLink else Brand.Muted)
            }
        }
    }
}

