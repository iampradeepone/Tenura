package com.tenura.app.ui.dashboard

import com.tenura.app.ui.remind.rememberSentCheck
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.widthIn
import com.tenura.app.ui.components.CapFontScale
import com.tenura.app.ui.components.TextWithTotalsInfo
import androidx.compose.foundation.layout.statusBarsPadding
import com.tenura.app.ui.components.ButtonTone
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.HomeStreetScene
import com.tenura.app.ui.components.StreetHero
import com.tenura.app.ui.components.sharedTenantElement
import com.tenura.app.ui.components.sharedTenantBounds
import com.tenura.app.ui.components.SharedKeys
import com.tenura.app.ui.components.fontAwareHeight
import com.tenura.app.ui.components.isLargeText
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.tenura.app.domain.StatusCues
import com.tenura.app.ui.components.brassSweep
import com.tenura.app.ui.components.CelebrationBanner
import com.tenura.app.ui.components.CollectionRing
import com.tenura.app.ui.components.HomeSkeleton
import com.tenura.app.ui.components.skylineStatusBar
import com.tenura.app.ui.components.EmptyArt
import androidx.compose.ui.unit.sp
import com.tenura.app.ui.components.FitText
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import com.tenura.app.domain.TodaySummary
import com.tenura.app.ui.components.TenantSwipeRow
import com.tenura.app.ui.payment.QuickPaySheet
import com.tenura.app.ui.payment.QuickPayTarget
import com.tenura.app.ui.payment.QuickPayViewModel
import com.tenura.app.ui.tenants.TenantFilter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.tenura.app.ui.backup.DriveRestoreCard
import com.tenura.app.ui.backup.rememberBackupFileRestore
import com.tenura.app.ui.backup.DriveConsentHandler
import com.tenura.app.ui.backup.DriveBackupViewModel
import com.tenura.app.domain.SetupChecklist
import com.tenura.app.ui.components.skylineTextBackground
import com.tenura.app.domain.Words
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import com.tenura.app.ui.components.AnimatedMoney
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.tenura.app.ui.components.ConfirmDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.domain.PeriodSummary
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.Avatar
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.components.LogoMark
import com.tenura.app.ui.components.SectionTitle
import com.tenura.app.ui.components.StatusBar
import com.tenura.app.ui.components.StatusPill
import com.tenura.app.ui.theme.Brand
import java.time.LocalTime
import java.time.YearMonth

@Composable
fun DashboardScreen(
    onOpenLease: (Long) -> Unit,
    onOpenUnits: () -> Unit,
    onAddProperty: () -> Unit,
    onAddTenant: () -> Unit,
    onRemindAll: () -> Unit = {},
    backupWarning: String? = null,
    onFixBackup: () -> Unit = {},
    /** Opens Settings (for the "Getting started" steps about receipts and UPI). */
    onOpenSettings: () -> Unit = {},
    /** After a restore from Google Drive the app restarts to open the restored data. */
    onRestartRequired: () -> Unit = {},
    /** "Today" card: opens Tenants already filtered (overdue, due this week, agreements ending). */
    onOpenTenants: (TenantFilter) -> Unit = {},
    onRecordPayment: (Long) -> Unit = {},
    onPaymentSaved: (paymentId: Long, shareReceipt: Boolean) -> Unit = { _, _ -> },
    viewModel: DashboardViewModel = viewModel(factory = AppViewModelProvider.Factory),
    quickPayVm: QuickPayViewModel = viewModel(factory = AppViewModelProvider.Factory),
    driveVm: DriveBackupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sampleWork by viewModel.sampleWork.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmErase by remember { mutableStateOf(false) }
    LaunchedEffect(message) { message?.let { UndoCenter.say(it); viewModel.clearMessage() } }
    if (confirmErase) {
        ConfirmDialog(
            title = "Erase sample data?",
            message = "Removes the sample properties and everything in them: tenants, payments, receipts, expenses, and anything you added to sample units. Your own properties stay.",
            confirmLabel = "Erase",
            onConfirm = { confirmErase = false; viewModel.eraseSampleData() },
            onDismiss = { confirmErase = false },
        )
    }
    val container = remember { (context.applicationContext as com.tenura.app.TenuraApp).container }
    val messaging = container.messaging
    val askIfSent = rememberSentCheck { leaseId, amount -> viewModel.logReminder(leaseId, amount) }

    // ---- "All rent collected for December": once per month, the first time Home sees it
    val celebrationPrefs = remember { context.getSharedPreferences("celebrations", android.content.Context.MODE_PRIVATE) }
    val thisMonthKey = java.time.YearMonth.now().let { it.year * 100 + it.monthValue }
    var celebratedMonth by remember { mutableStateOf(celebrationPrefs.getInt("celebrated", 0)) }
    val celebration = state.summary.takeIf {
        !state.loading && state.month == java.time.YearMonth.now() && it.expected > 0 && it.pending == 0L && celebratedMonth != thisMonthKey
    }?.let { "All rent collected for " + state.month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) }

    // ---- one-tap "Got paid"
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

    // ---- fresh install: offer to bring records back from Google Drive (looked up silently if already allowed)
    val drive by driveVm.state.collectAsStateWithLifecycle()
    val localRestore = rememberBackupFileRestore(container.backupManager, onRestartRequired) {
        UndoCenter.say(it)
    }
    LaunchedEffect(state.isEmpty, state.loading) { if (!state.loading && state.isEmpty) driveVm.checkQuietly() }
    DriveConsentHandler(drive, driveVm::onConsentResult)
    LaunchedEffect(drive.restored) { if (drive.restored) onRestartRequired() }

    // ---- getting started
    val auto by container.autoBackup.state.collectAsStateWithLifecycle()
    val account by container.driveLink.account.collectAsStateWithLifecycle()
    val setupPrefs = remember { context.getSharedPreferences("setup", android.content.Context.MODE_PRIVATE) }
    var setupDismissed by remember { mutableStateOf(setupPrefs.getBoolean("dismissed", false)) }
    val setupInput = SetupChecklist.Input(
        hasProperty = !state.isEmpty, hasTenant = state.hasTenants, hasDetails = state.businessName.isNotBlank() && state.businessPhone.isNotBlank(),
        hasUpi = state.upiId.isNotBlank(), backupOn = auto.enabled && auto.configured(account),
    )

    DashboardContent(
        state = state,
        onPrevMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onOpenLease = onOpenLease,
        onOpenUnits = onOpenUnits,
        onAddProperty = onAddProperty,
        onAddTenant = onAddTenant,
        onRemind = {
            if (Sharing.openWhatsApp(context, it.reminderUrl, messaging.packageToUse())) askIfSent(it.leaseId, it.amount, it.tenantName)
        },
        onRemindAll = onRemindAll,
        onOpenTenants = onOpenTenants,
        onGotPaid = { item -> item.quickPay?.let { quickPayVm.clearError(); paying = it } },
        celebration = celebration,
        onCelebrated = { celebratedMonth = thisMonthKey; celebrationPrefs.edit().putInt("celebrated", thisMonthKey).apply() },
        backupWarning = backupWarning,
        onFixBackup = onFixBackup,
        sampleWork = sampleWork,
        onLoadSample = viewModel::loadSampleData,
        onEraseSample = { confirmErase = true },
        setup = if (setupDismissed || state.hasSampleData) null else setupInput,
        onSetupStep = { step ->
            when (step) {
                SetupChecklist.Step.PROPERTY -> onAddProperty()
                SetupChecklist.Step.TENANT -> onAddTenant()
                SetupChecklist.Step.BACKUP -> onFixBackup()
                SetupChecklist.Step.DETAILS, SetupChecklist.Step.UPI -> onOpenSettings()
            }
        },
        onDismissSetup = { setupDismissed = true; setupPrefs.edit().putBoolean("dismissed", true).apply() },
        restore = if (state.isEmpty) ({
            DriveRestoreCard(
                drive, onFind = { choose -> if (choose) driveVm.connect(chooseAccount = true) else driveVm.check() },
                onRestore = driveVm::restore, onRestoreFile = localRestore.openPicker, restoringFile = localRestore.busy,
            )
        }) else null,
    )
}

/** Stateless so it can be previewed and UI-tested without a database. */
@Composable
fun DashboardContent(
    state: DashboardUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenLease: (Long) -> Unit,
    onOpenUnits: () -> Unit,
    onAddProperty: () -> Unit,
    onAddTenant: () -> Unit,
    onRemind: (AttentionItem) -> Unit,
    /** The skyline loops forever; UI tests turn it off so the screen can settle. */
    animateScene: Boolean = true,
    onRemindAll: () -> Unit = {},
    /** Shown when automatic backup is on but hasn't worked for days. */
    backupWarning: String? = null,
    onFixBackup: () -> Unit = {},
    sampleWork: SampleWork? = null,
    onLoadSample: () -> Unit = {},
    onEraseSample: () -> Unit = {},
    /** "Getting started" progress; null hides the card. */
    setup: SetupChecklist.Input? = null,
    onSetupStep: (SetupChecklist.Step) -> Unit = {},
    onDismissSetup: () -> Unit = {},
    /** Shown on a brand-new install: restore from Google Drive. */
    restore: (@Composable () -> Unit)? = null,
    onOpenTenants: (TenantFilter) -> Unit = {},
    onGotPaid: (AttentionItem) -> Unit = {},
    /** "All rent collected for December": shown once when the month is fully collected. */
    celebration: String? = null,
    onCelebrated: () -> Unit = {},
) {
    val clockPhase = rememberSkylinePhase()
    val density = LocalDensity.current
    val statusInset = WindowInsets.safeDrawing.getTop(density).toFloat()
    val viewport = Modifier.fillMaxSize().background(Brand.Background).skylineStatusBar(clockPhase)
    if (state.loading) {
        HomeSkeleton(viewport)
        return
    }
    if (state.isEmpty || !state.hasTenants) {
        Column(
            viewport.verticalScroll(rememberScrollState())
                .statusBarsPadding().padding(top = 24.dp, bottom = 96.dp),
        ) {
            EmptyState(
                title = if (state.isEmpty) "Welcome to Tenura" else "Add your first tenant",
                message = if (state.isEmpty) "Start by adding your buildings and houses, and the units inside them."
                else "Your units are ready. Add a tenant and their rent to start tracking collections.",
                actionLabel = if (state.isEmpty) "Add property & units" else "Add tenant",
                onAction = if (state.isEmpty) onAddProperty else onAddTenant,
                modifier = Modifier.testTag("dashboard_empty"),
                // Only on a completely empty app, so sample records never mix with real ones.
                secondaryLabel = when {
                    !state.isEmpty -> null
                    sampleWork == SampleWork.LOADING -> "Adding sample data…"
                    else -> "Explore with sample data"
                },
                onSecondary = onLoadSample,
                art = if (state.isEmpty) EmptyArt.WELCOME else EmptyArt.TENANTS,
            )
            // Below the first step: most people opening an empty app are new, not moving phones.
            if (restore != null) Box(Modifier.padding(horizontal = 16.dp)) { restore() }
            // Once there's something in the app (or nothing yet but no backup to restore), guide the next steps.
            if (setup != null && !state.isEmpty && SetupChecklist.pending(setup).isNotEmpty()) {
                SetupCard(setup, onSetupStep, onDismissSetup, Modifier.padding(horizontal = 16.dp))
            }
        }
        return
    }

    LazyColumn(viewport.testTag("dashboard_list")) {
        item { Header(state, onPrevMonth, onNextMonth, clockPhase, statusInset, animateScene, celebrate = if (celebration != null) 1 else 0) }
        item { TodayCard(state.today, onOpenTenants, Modifier.padding(horizontal = 16.dp).pullUp(TrendCardOverlap)) }
        item {
            CelebrationBanner(
                visible = celebration != null, message = celebration ?: "", onDismiss = onCelebrated,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item {
            AppCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Collection trend", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text("Last 6 months", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Spacer(Modifier.height(14.dp))
                TrendBars(state.trend, highlight = state.month)
            }
        }
        item {
            AppCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${Words.plural(state.counts.total, "unit")} at a glance", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    LinkButton("View all", onOpenUnits)
                }
                StatusBar(state.counts)
            }
        }
        if (state.hasSampleData) {
            item { SampleBanner(sampleWork == SampleWork.ERASING, onEraseSample) }
        }
        if (setup != null && SetupChecklist.pending(setup).isNotEmpty()) {
            item { SetupCard(setup, onSetupStep, onDismissSetup, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
        }
        if (backupWarning != null) {
            item {
                AppCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().testTag("backup_warning"), padding = 14.dp, onClick = onFixBackup) {
                    Text("Backup needs attention", style = MaterialTheme.typography.titleSmall, color = Brand.DangerText)
                    Text(backupWarning, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
        }
        if (state.alerts.isNotEmpty()) {
            item {
                Column {
                    Spacer(Modifier.height(12.dp))
                    SectionTitle("Agreements", Modifier.padding(horizontal = 16.dp))
                }
            }
            items(state.alerts, key = { "alert_${it.leaseId}" }) { alert ->
                AlertRow(alert, onClick = { onOpenLease(alert.leaseId) }, modifier = Modifier.animateItem())
            }
        }
        item {
            Column {
                Spacer(Modifier.height(16.dp))
                val overdue = state.attention.count { it.status.status == com.tenura.app.domain.RentStatus.OVERDUE }
                SectionTitle("Needs attention", Modifier.padding(horizontal = 16.dp)) {
                    if (overdue > 1) {
                        TextButton(onClick = onRemindAll, modifier = Modifier.testTag("remind_all")) {
                            Text("Remind all $overdue", color = Brand.SuccessText)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        if (state.attention.isEmpty()) {
            item {
                AppCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    Text("All clear — every tenant is paid up.", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                }
            }
        }
        items(state.attention, key = { it.leaseId }) { item ->
            TenantSwipeRow(
                onGotPaid = if (item.quickPay != null) ({ onGotPaid(item) }) else null,
                onRemind = { onRemind(item) },
                modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp),
            ) {
                AttentionRow(item, onClick = { onOpenLease(item.leaseId) }, onRemind = { onRemind(item) }, onGotPaid = { onGotPaid(item) })
            }
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun Header(state: DashboardUiState, onPrev: () -> Unit, onNext: () -> Unit, clockPhase: Float, @Suppress("UNUSED_PARAMETER") statusInset: Float, animateScene: Boolean, celebrate: Int = 0) {
    StreetHero(
        clockPhase,
        Modifier.testTag("home_hero"),
        coveredBottom = TrendCardOverlap,
        // The street stands just above the trend card that overlaps the bottom of the hero.
        scene = { HomeStreetScene(clockPhase, groundInset = TrendCardOverlap - 12.dp, animate = animateScene) },
        top = {
            HeroHeading {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    LogoMark(Modifier.size(24.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(greeting(), color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall)
                    Text(state.businessName.ifBlank { "Tenura" }, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(12.dp))
                // Top right, where it never sits on the street below.
                CollectionRing(state.summary.percent, Modifier.brassSweep(celebrate), size = fontAwareHeight(52.dp), stroke = 5.dp)
            }
            Spacer(Modifier.height(4.dp))
            Row { MonthSwitcher(state.month, state.canGoForward, onPrev, onNext) }
        },
        bottom = {
            // Left two-thirds only: the street keeps the right.
            Column(Modifier.fillMaxWidth(if (isLargeText()) 1f else 0.66f)) {
                // The ⓘ flows with the words, so it follows the last line when the text wraps.
                TextWithTotalsInfo(
                    "Collected toward ${state.month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)} bills",
                    Color.White.copy(alpha = 0.85f), MaterialTheme.typography.bodyMedium,
                )
                AnimatedMoney(state.summary.collected, MaterialTheme.typography.displaySmall, Color.White, Modifier.testTag("collected_amount"))
                // One text, so on a narrow phone or with big amounts it wraps instead of being cut off.
                val brass = Brand.Brass
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.85f))) { append("of ${Money.format(state.summary.expected)} · ") }
                        if (state.summary.pending > 0) withStyle(SpanStyle(color = brass, fontWeight = FontWeight.Bold)) { append("${Money.format(state.summary.pending)} to collect") }
                        else withStyle(SpanStyle(color = brass, fontWeight = FontWeight.Bold)) { append("all collected") }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    // The street and its lit windows are behind this line: it needs its own dark backing to be readable.
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(skylineTextBackground)
                        .padding(horizontal = 10.dp, vertical = 2.dp).testTag("pending_line"),
                )
            }
        },
    )
}

@Composable
private fun MonthSwitcher(month: YearMonth, canGoForward: Boolean, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.1f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 42 dp keeps the header at the shared height; the touch area still reaches 48.
        IconButton(onClick = onPrev, modifier = Modifier.size(42.dp).testTag("prev_month")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = Color.White)
        }
        AnimatedContent(
            targetState = month,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "month",
        ) { selected ->
            Text(
                Periods.label(selected), color = Color.White, style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 120.dp).testTag("month_label"),
            )
        }
        IconButton(onClick = onNext, enabled = canGoForward, modifier = Modifier.size(42.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month",
                tint = if (canGoForward) Color.White else Color.White.copy(alpha = 0.3f))
        }
    }
}

@Composable
private fun TrendBars(trend: List<PeriodSummary>, highlight: YearMonth) = CapFontScale(1.5f) {
    val maxHeight = 64.dp
    var grown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { grown = true }
    // TalkBack reads the whole chart as one sentence, month by month.
    Row(
        Modifier.fillMaxWidth().height(maxHeight + fontAwareHeight(40.dp))
            .testTag("trend_chart").clearAndSetSemantics { contentDescription = StatusCues.trend(trend) },
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom,
    ) {
        trend.forEach { s ->
            val selected = s.period == highlight
            val hasData = s.expected > 0
            val target = if (hasData && grown) maxHeight * (s.percent / 100f).coerceAtLeast(0.06f) else 4.dp
            val barHeight by animateDpAsState(target, tween(700, easing = FastOutSlowInEasing), label = "bar")
            val barColor by animateColorAsState(if (selected) Brand.TealLink else Brand.TealTint, label = "barColor")
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (hasData) "${s.percent}%" else "–", style = MaterialTheme.typography.labelSmall, color = if (selected) Brand.TealLink else Brand.Muted)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth()
                        .height(barHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(barColor)
                )
                Spacer(Modifier.height(4.dp))
                Text(s.period.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            }
        }
    }
}

@Composable
private fun AttentionRow(item: AttentionItem, onClick: () -> Unit, onRemind: () -> Unit, onGotPaid: () -> Unit, modifier: Modifier = Modifier) {
    val large = isLargeText()
    AppCard(
        modifier.fillMaxWidth().sharedTenantBounds(SharedKeys.card(item.leaseId))
            .semantics { contentDescription = item.tenantName + ", " + item.unitLabel + ". " + StatusCues.spoken(item.status) + "." },
        padding = 14.dp, onClick = onClick,
    ) {
        // Named buttons on their own line: the icons alone weren't clear, and they cut long tenant names short.
        val buttons: @Composable () -> Unit = {
            if (item.quickPay != null) {
                RowAction(
                    Icons.Filled.Check, "Got paid", "Got paid: record ${Money.format(item.quickPay.amount)} from ${item.tenantName}",
                    Brand.TealTint, Brand.TealLink, onGotPaid, Modifier.testTag("got_paid_${item.leaseId}"),
                )
                Spacer(Modifier.width(8.dp))
            }
            RowAction(Icons.AutoMirrored.Filled.Send, "Remind", "Send WhatsApp reminder to ${item.tenantName}", Brand.SuccessTint, Brand.SuccessText, onRemind)
        }
        if (large) {
            // Big text: name on its own lines, then amount and status, then the two buttons — nothing squeezed.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(item.tenantName, Modifier.sharedTenantElement(SharedKeys.avatar(item.leaseId)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.tenantName, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(item.unitLabel, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(8.dp))
            AnimatedMoney(item.amount, MaterialTheme.typography.titleSmall, Brand.Ink, countFromZero = false, minFontSize = 11.sp)
            StatusPill(item.status)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { buttons() }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(item.tenantName, Modifier.sharedTenantElement(SharedKeys.avatar(item.leaseId)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.tenantName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.unitLabel, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    AnimatedMoney(item.amount, MaterialTheme.typography.titleSmall, Brand.Ink, countFromZero = false, minFontSize = 11.sp)
                    StatusPill(item.status)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { Spacer(Modifier.width(52.dp)); buttons() }
        }
    }
}

/** A small named button in a list row; [spoken] says who it is for. */
@Composable
private fun RowAction(icon: ImageVector, label: String, spoken: String, background: Color, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(background).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick { onClick(); true } }
            .heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

@Composable
private fun AlertRow(alert: AlertItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth(), padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Brand.BrassTint), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Brand.BrassText, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(alert.title, style = MaterialTheme.typography.titleSmall)
                Text(alert.message, style = MaterialTheme.typography.bodySmall, color = if (alert.expired) Brand.DangerText else Brand.Muted)
            }
        }
    }
}

/** How far the trend card overlaps the header; the skyline keeps its buildings above this. */
private val TrendCardOverlap = 56.dp

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/** Moves an element up over the previous one (the card overlapping the teal header) without leaving a gap. */
private fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = by.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}

/** Reminds the owner they're looking at made-up records, with a one-tap way out. */
@Composable
private fun SampleBanner(erasing: Boolean, onErase: () -> Unit) {
    AppCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().testTag("sample_banner"), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("You're exploring sample data", style = MaterialTheme.typography.titleSmall, color = Brand.BrassText)
                Text("Fictional tenants, payments, papers and expenses. Erase them before adding your own.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            LinkButton(if (erasing) "Erasing…" else "Erase", onErase, Modifier.testTag("erase_sample"), enabled = !erasing, tone = ButtonTone.Danger)
        }
    }
}

/**
 * "Getting started": the few things a new owner should do, each one tap away, with a progress bar.
 * Disappears when everything is done or the owner dismisses it.
 */
@Composable
fun SetupCard(input: SetupChecklist.Input, onStep: (SetupChecklist.Step) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val progress = SetupChecklist.progress(input)
    AppCard(modifier.fillMaxWidth().testTag("setup_card"), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Getting started", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text("${SetupChecklist.Step.entries.size - SetupChecklist.pending(input).size} of ${SetupChecklist.Step.entries.size} done",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            LinkButton("Hide", onDismiss, Modifier.testTag("setup_dismiss"), tone = ButtonTone.Neutral)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Segment)) {
            val animated by animateFloatAsState(progress, tween(600), label = "setup")
            Box(Modifier.fillMaxWidth(animated).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Brass))
        }
        Spacer(Modifier.height(8.dp))
        SetupChecklist.Step.entries.forEach { step ->
            val done = SetupChecklist.done(step, input)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .then(if (!done) Modifier.clickable { onStep(step) } else Modifier)
                    .padding(vertical = 8.dp).testTag("setup_${step.name}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(if (done) Brand.SuccessTint else Brand.TealTint), contentAlignment = Alignment.Center) {
                    if (done) Icon(Icons.Filled.Check, contentDescription = "Done", tint = Brand.SuccessText, modifier = Modifier.size(15.dp))
                    else Text("${step.ordinal + 1}", style = MaterialTheme.typography.labelMedium, color = Brand.TealLink)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(step.title, style = MaterialTheme.typography.bodyMedium, color = if (done) Brand.Muted else Brand.Ink,
                        textDecoration = if (done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                    if (!done) Text(step.hint, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                if (!done) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Outline)
            }
        }
    }
}

/**
 * "Today": what needs doing now, in three taps. Each number opens Tenants already filtered to exactly those people.
 * Sits where the eye lands first, overlapping the header.
 */
@Composable
internal fun TodayCard(today: TodaySummary, onOpen: (TenantFilter) -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth().testTag("today_card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Today", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text(
                    today.headline, style = MaterialTheme.typography.bodySmall,
                    color = if (today.allClear) Brand.SuccessText else Brand.Muted, modifier = Modifier.testTag("today_headline"),
                )
                if (today.owedInAll > 0) {
                    Text("${Money.format(today.owedInAll)} owed to you in all", style = MaterialTheme.typography.labelMedium, color = Brand.Ink,
                        modifier = Modifier.padding(top = 2.dp).testTag("owed_in_all"))
                }
            }
            if (today.allClear) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(Brand.SuccessTint), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Brand.SuccessText, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (!today.allClear) {
            Spacer(Modifier.height(12.dp))
            val large = isLargeText()
            val overdue: @Composable (Modifier) -> Unit = { m ->
                TodayTile(
                    today.overdue, "overdue", if (today.overdueAmount > 0) Money.format(today.overdueAmount) else "None",
                    Brand.DangerText, Brand.DangerTint, m.testTag("today_overdue"),
                ) { onOpen(TenantFilter.OVERDUE) }
            }
            val week: @Composable (Modifier) -> Unit = { m ->
                TodayTile(
                    today.dueThisWeek, "due this week", if (today.dueThisWeekAmount > 0) Money.format(today.dueThisWeekAmount) else "None",
                    Brand.BrassText, Brand.BrassTint, m.testTag("today_week"),
                ) { onOpen(TenantFilter.WEEK) }
            }
            val ending: @Composable (Modifier) -> Unit = { m ->
                TodayTile(
                    today.agreementsEnding, if (today.agreementsEnding == 1) "agreement ending" else "agreements ending", "Renew or plan",
                    Brand.TealLink, Brand.TealTint, m.testTag("today_ending"),
                ) { onOpen(TenantFilter.ENDING) }
            }
            if (large) {
                // Large text: one tile per line so the words fit.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    overdue(Modifier.fillMaxWidth()); week(Modifier.fillMaxWidth()); ending(Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    overdue(Modifier.weight(1f).fillMaxHeight()); week(Modifier.weight(1f).fillMaxHeight()); ending(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun TodayTile(count: Int, label: String, sub: String, fg: Color, bg: Color, modifier: Modifier, onClick: () -> Unit) {
    val active = count > 0
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(if (active) bg else Brand.Background)
            .clickable(enabled = active, onClickLabel = "Show $label", role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$count $label" + if (active) ", $sub" else "" }
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text("$count", style = MaterialTheme.typography.headlineSmall, color = if (active) fg else Brand.Muted)
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) fg else Brand.Muted, maxLines = 2)
        if (active) FitText(sub, MaterialTheme.typography.labelSmall, Brand.Muted, minFontSize = 9.sp)
    }
}

