@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.tenura.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import com.tenura.app.ui.components.CapFontScale
import com.tenura.app.ui.components.MORPH_MS
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import com.tenura.app.ui.tenants.TenantDetailActions
import com.tenura.app.ui.components.LocalNavScope
import com.tenura.app.ui.components.LocalSharedScope
import androidx.compose.animation.SharedTransitionLayout
import com.tenura.app.ui.components.isLargeText
import androidx.compose.runtime.CompositionLocalProvider
import com.tenura.app.ui.documents.PdfPreviewScreen
import com.tenura.app.receipt.LocalPdfPreview
import com.tenura.app.receipt.PdfPreview
import android.net.Uri
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import android.app.Activity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tenura.app.ui.components.AppIcons
import com.tenura.app.ui.remind.RemindAllScreen
import com.tenura.app.ui.about.AboutScreen
import com.tenura.app.ui.documents.DocumentViewerScreen
import com.tenura.app.domain.BackupFormat
import com.tenura.app.work.Notifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenura.app.ui.dashboard.DashboardScreen
import com.tenura.app.ui.finance.FinanceScreen
import com.tenura.app.ui.finance.PaymentHistoryScreen
import com.tenura.app.ui.settlement.SettlementScreen
import com.tenura.app.ui.lease.AddLeaseScreen
import com.tenura.app.ui.lease.EditTenancyScreen
import com.tenura.app.ui.ledger.LedgerScreen
import com.tenura.app.ui.onboarding.OnboardingScreen
import com.tenura.app.ui.payment.RecordPaymentScreen
import com.tenura.app.ui.properties.PropertiesScreen
import com.tenura.app.ui.receipt.ReceiptScreen
import com.tenura.app.ui.settings.SettingsScreen
import com.tenura.app.ui.tenants.TenantsScreen
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.units.UnitsScreen

object Routes {
    const val DASHBOARD = "dashboard"
    const val UNITS = "units"
    const val TENANTS = "tenants"
    const val SETTINGS = "settings"
    const val FINANCE = "finance"
    const val PAYMENT_HISTORY = "paymentHistory"
    const val SETTLE = "settle/{leaseId}"
    const val REMIND_ALL = "remindAll"
    const val ABOUT = "about"
    const val DOCUMENT = "document/{documentId}"
    fun document(id: Long) = "document/$id"
    const val PROPERTIES = "properties"
    const val WELCOME = "welcome"
    const val LEDGER = "ledger/{leaseId}"
    const val EDIT_TENANCY = "editTenancy/{leaseId}"
    const val PDF = "pdf?path={path}&title={title}&text={text}"
    fun pdf(p: PdfPreview) = "pdf?path=${Uri.encode(p.file.absolutePath)}&title=${Uri.encode(p.title)}&text=${Uri.encode(p.shareText)}"
    fun editTenancy(leaseId: Long) = "editTenancy/$leaseId"
    const val PAYMENT = "payment?leaseId={leaseId}"
    const val RECEIPT = "receipt/{paymentId}?fresh={fresh}&saved={saved}"
    const val ADD_LEASE = "addLease?unitId={unitId}"

    fun ledger(leaseId: Long) = "ledger/$leaseId"
    fun settle(leaseId: Long) = "settle/$leaseId"
    fun payment(leaseId: Long? = null) = "payment?leaseId=${leaseId ?: -1}"
    /** [saved]: just recorded — the receipt greets it with a "Payment saved" check. */
    fun receipt(paymentId: Long, fresh: Boolean = false, saved: Boolean = false) = "receipt/$paymentId?fresh=$fresh&saved=$saved"
    fun addLease(unitId: Long? = null) = "addLease?unitId=${unitId ?: -1}"

    val topLevel = setOf(DASHBOARD, UNITS, TENANTS, FINANCE, SETTINGS)
    /** Screens whose top edge is teal (header, hero or dark viewer): they need light status-bar icons. */
    val tealTop = topLevel + setOf(SETTLE, REMIND_ALL, ABOUT, DOCUMENT, LEDGER, RECEIPT, WELCOME, PDF, PAYMENT_HISTORY, PROPERTIES)
    /** Tabs that show the "Record payment" button. */
    /**
     * Only Home has the floating "Record payment" button. Units and Tenants rely on Got paid (check / swipe right),
     * so their lists are never covered.
     */
    val withPaymentButton = setOf(DASHBOARD)
}

// ---------------------------------------------------------------- transitions

private const val DURATION = 320
private fun isTab(entry: NavBackStackEntry) = entry.destination.route in Routes.topLevel

/**
 * Home / Tenants ↔ a tenant's page: the row grows into the page (shared elements), so the screens themselves
 * only cross-fade. A slide on top of the morph made the two motions fight and look jerky.
 */
private fun isTenantMorph(from: NavBackStackEntry, to: NavBackStackEntry): Boolean {
    val lists = setOf(Routes.DASHBOARD, Routes.TENANTS)
    val a = from.destination.route
    val b = to.destination.route
    return (a in lists && b == Routes.LEDGER) || (a == Routes.LEDGER && b in lists)
}
private val MorphFadeIn = fadeIn(tween(MORPH_MS - 80, delayMillis = 80, easing = LinearOutSlowInEasing))
private val MorphFadeOut = fadeOut(tween(MORPH_MS / 2, easing = FastOutLinearInEasing))

/** Tabs cross-fade; detail screens slide in from the right with a fade (and back out on return). */
private val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (isTenantMorph(initialState, targetState)) MorphFadeIn
    else if (isTab(initialState) && isTab(targetState)) fadeIn(tween(220))
    else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(DURATION, easing = FastOutSlowInEasing)) + fadeIn(tween(DURATION))
}
private val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (isTenantMorph(initialState, targetState)) MorphFadeOut
    else if (isTab(initialState) && isTab(targetState)) fadeOut(tween(160))
    else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(DURATION, easing = FastOutSlowInEasing), targetOffset = { it / 5 }) + fadeOut(tween(DURATION))
}
private val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    // Going back to Home from another tab pops the stack, but should still feel like switching tabs.
    if (isTenantMorph(initialState, targetState)) MorphFadeIn
    else if (isTab(initialState) && isTab(targetState)) fadeIn(tween(220))
    else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(DURATION, easing = FastOutSlowInEasing), initialOffset = { it / 5 }) + fadeIn(tween(DURATION))
}
private val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (isTenantMorph(initialState, targetState)) MorphFadeOut
    else if (isTab(initialState) && isTab(targetState)) fadeOut(tween(160))
    else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(DURATION, easing = FastOutSlowInEasing)) + fadeOut(tween(DURATION))
}

@Composable
fun TenuraNavHost(
    navController: NavHostController = rememberNavController(),
    onRestartRequired: () -> Unit,
    /** Screen asked for by a notification: "remind_all" or "backup". */
    openRequest: String? = null,
    onOpenHandled: () -> Unit = {},
) {
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    // Status-bar icons: light on teal tops (and always in the dark theme), dark on the light pages.
    val view = LocalView.current
    val lightIcons = Brand.isDark || route == null || route in Routes.tealTop
    SideEffect {
        (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !lightIcons }
    }
    // Keeps the bar's highlight steady while it slides away on a detail page.
    var lastTab by remember { mutableStateOf(Routes.DASHBOARD) }
    LaunchedEffect(route) { if (route != null && route in Routes.topLevel) lastTab = route }
    val context = androidx.compose.ui.platform.LocalContext.current
    val autoBackup = remember { (context.applicationContext as com.tenura.app.TenuraApp).container.autoBackup }
    val backup by autoBackup.state.collectAsStateWithLifecycle()
    var openBackupSheet by remember { mutableStateOf(false) }
    // Shrinks to a round button when the page scrolls down, widens again when it scrolls back up.
    var fabExpanded by remember { mutableStateOf(true) }
    val fabScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f) fabExpanded = false else if (available.y > 6f) fabExpanded = true
                return Offset.Zero
            }
        }
    }
    // Home's "Today" card opens Tenants with a filter already applied.
    var tenantFilterRequest by remember { mutableStateOf<com.tenura.app.ui.tenants.TenantFilter?>(null) }
    // "Record payment" appears once there's a tenant to take money from (not on a fresh install or an empty app).
    val repository = remember { (context.applicationContext as com.tenura.app.TenuraApp).container.repository }
    val hasTenants by repository.hasActiveTenants.collectAsStateWithLifecycle(initialValue = false)
    val backupWarning = if (BackupFormat.isStale(backup.enabled, backup.lastSuccess, backup.enabledAt, System.currentTimeMillis())) {
        backup.lastError ?: (BackupFormat.ageLabel(backup.lastSuccess, System.currentTimeMillis()) + ". Tap to check.")
    } else null

    LaunchedEffect(openRequest) {
        when (openRequest) {
            Notifier.OPEN_REMIND_ALL -> navController.navigate(Routes.REMIND_ALL) { launchSingleTop = true }
            Notifier.OPEN_BACKUP -> { openBackupSheet = true; navController.navigateToTab(Routes.SETTINGS) }
            else -> when (val target = com.tenura.app.domain.OpenRequest.parse(openRequest)) {
                // A tenant's overdue notification (or its Remind button) and a "Recorded ₹…" notification.
                is com.tenura.app.domain.OpenRequest.Lease -> navController.navigate(Routes.ledger(target.id)) { launchSingleTop = true }
                is com.tenura.app.domain.OpenRequest.Receipt -> navController.navigate(Routes.receipt(target.id)) { launchSingleTop = true }
                null -> Unit
            }
        }
        if (openRequest != null) onOpenHandled()
    }

    Scaffold(
        containerColor = Brand.Background,
        // "Deleted · Undo" for the whole app, above the bottom bar and the Record payment button.
        snackbarHost = { com.tenura.app.ui.components.UndoSnackbarHost() },
        bottomBar = {
            // Slides away on detail pages instead of vanishing mid-transition.
            AnimatedVisibility(
                visible = route == null || route in Routes.topLevel,
                // Height animates too, so the page above resizes smoothly instead of jumping at the end.
                enter = expandVertically(tween(DURATION), expandFrom = Alignment.Top) + slideInVertically(tween(DURATION)) { it / 2 } + fadeIn(tween(DURATION)),
                exit = shrinkVertically(tween(220), shrinkTowards = Alignment.Top) + slideOutVertically(tween(220)) { it / 2 } + fadeOut(tween(180)),
            ) {
                BottomBar(current = route?.takeIf { it in Routes.topLevel } ?: lastTab) { target -> navController.navigateToTab(target) }
            }
        },
        floatingActionButton = {
            // Full "Record payment" pill at the top of Home; a compact round button while scrolling down.
            LaunchedEffect(route) { fabExpanded = true }
            AnimatedVisibility(
                visible = route in Routes.withPaymentButton && hasTenants,
                enter = scaleIn(tween(200)) + fadeIn(tween(200)),
                exit = scaleOut(tween(150)) + fadeOut(tween(150)),
            ) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate(Routes.payment()) },
                    expanded = fabExpanded,
                    icon = { Icon(Icons.Filled.Add, contentDescription = "Record payment", tint = Brand.Brass) },
                    text = { Text("Record payment", style = MaterialTheme.typography.labelLarge) },
                    containerColor = Brand.Teal,
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp, pressedElevation = 10.dp),
                    modifier = Modifier.testTag("record_payment_fab"),
                )
            }
        },
    ) { padding ->
        // Shared elements: a tenant's row on Home or Tenants grows into their page (avatar and name fly across).
        SharedTransitionLayout {
        CompositionLocalProvider(LocalPdfPreview provides { _, p -> navController.navigate(Routes.pdf(p)) }, LocalSharedScope provides this) {
            NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD,
                // The space already left for the bottom bar isn't added again above the keyboard.
                modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(PaddingValues(bottom = padding.calculateBottomPadding())).nestedScroll(fabScroll),
                enterTransition = enter,
                exitTransition = exit,
                popEnterTransition = popEnter,
                popExitTransition = popExit,
            ) {
                composable(Routes.DASHBOARD) {
                    CompositionLocalProvider(LocalNavScope provides this) {
                    DashboardScreen(
                        onOpenLease = { navController.navigate(Routes.ledger(it)) },
                        onOpenUnits = { navController.navigateToTab(Routes.UNITS) },
                        onAddProperty = { navController.navigate(Routes.PROPERTIES) },
                        onAddTenant = { navController.navigate(Routes.addLease()) },
                        onRemindAll = { navController.navigate(Routes.REMIND_ALL) },
                        backupWarning = backupWarning,
                        onFixBackup = { openBackupSheet = true; navController.navigateToTab(Routes.SETTINGS) },
                        onOpenSettings = { navController.navigateToTab(Routes.SETTINGS) },
                        onRestartRequired = onRestartRequired,
                        onOpenTenants = { filter -> tenantFilterRequest = filter; navController.navigateToTab(Routes.TENANTS) },
                        onRecordPayment = { leaseId -> navController.navigate(Routes.payment(leaseId)) },
                        onPaymentSaved = { id, share -> navController.navigate(Routes.receipt(id, fresh = share, saved = true)) },
                    )
                    }
                }
                composable(Routes.ABOUT) {
                    AboutScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.REMIND_ALL) {
                    RemindAllScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.DOCUMENT, arguments = listOf(navArgument("documentId") { type = NavType.LongType })) {
                    DocumentViewerScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.UNITS) {
                    UnitsScreen(
                        onOpenLease = { navController.navigate(Routes.ledger(it)) },
                        onAddTenantToUnit = { navController.navigate(Routes.addLease(it)) },
                        onManageProperties = { navController.navigate(Routes.PROPERTIES) },
                    )
                }
                composable(Routes.TENANTS) {
                    CompositionLocalProvider(LocalNavScope provides this) {
                        TenantsScreen(
                            onOpenLease = { navController.navigate(Routes.ledger(it)) },
                            onAddTenant = { navController.navigate(Routes.addLease()) },
                            requestedFilter = tenantFilterRequest,
                            onFilterApplied = { tenantFilterRequest = null },
                            onRecordPayment = { leaseId -> navController.navigate(Routes.payment(leaseId)) },
                            onPaymentSaved = { id, share -> navController.navigate(Routes.receipt(id, fresh = share, saved = true)) },
                            // Tablet / unfolded phone: the tenant page opens beside the list instead.
                            detail = TenantDetailActions(
                                onOpenReceipt = { paymentId -> navController.navigate(Routes.receipt(paymentId)) },
                                onSettle = { leaseId -> navController.navigate(Routes.settle(leaseId)) },
                                onOpenDocument = { id -> navController.navigate(Routes.document(id)) },
                                onEdit = { leaseId -> navController.navigate(Routes.editTenancy(leaseId)) },
                            ),
                        )
                    }
                }
                composable(Routes.FINANCE) {
                    FinanceScreen(
                        onOpenLease = { navController.navigate(Routes.ledger(it)) },
                        onOpenHistory = { navController.navigate(Routes.PAYMENT_HISTORY) },
                    )
                }
                composable(Routes.PAYMENT_HISTORY) {
                    PaymentHistoryScreen(
                        onBack = { navController.popBackStack() },
                        onOpenReceipt = { navController.navigate(Routes.receipt(it)) },
                    )
                }
                composable(Routes.SETTLE, arguments = listOf(navArgument("leaseId") { type = NavType.LongType })) {
                    SettlementScreen(onBack = { navController.popBackStack() }, onDone = { navController.popBackStack() })
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onManageProperties = { navController.navigate(Routes.PROPERTIES) },
                        onViewTour = { navController.navigate(Routes.WELCOME) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        onRestartRequired = onRestartRequired,
                        openBackup = openBackupSheet,
                        onBackupOpened = { openBackupSheet = false },
                    )
                }
                composable(Routes.WELCOME) {
                    OnboardingScreen(onFinish = { navController.popBackStack() })
                }
                composable(Routes.PROPERTIES) {
                    PropertiesScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.LEDGER, arguments = listOf(navArgument("leaseId") { type = NavType.LongType })) {
                    CompositionLocalProvider(LocalNavScope provides this) {
                    LedgerScreen(
                        onBack = { navController.popBackStack() },
                        onRecordPayment = { leaseId -> navController.navigate(Routes.payment(leaseId)) },
                        onOpenReceipt = { paymentId -> navController.navigate(Routes.receipt(paymentId)) },
                        onSettle = { leaseId -> navController.navigate(Routes.settle(leaseId)) },
                        onOpenDocument = { id -> navController.navigate(Routes.document(id)) },
                        onEdit = { leaseId -> navController.navigate(Routes.editTenancy(leaseId)) },
                        onPaymentSaved = { id, share -> navController.navigate(Routes.receipt(id, fresh = share, saved = true)) },
                    )
                    }
                }
                composable(
                    Routes.PDF,
                    arguments = listOf(
                        navArgument("path") { type = NavType.StringType; defaultValue = "" },
                        navArgument("title") { type = NavType.StringType; defaultValue = "PDF" },
                        navArgument("text") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { entry ->
                    val args = entry.arguments
                    PdfPreviewScreen(
                        path = args?.getString("path").orEmpty(), title = args?.getString("title") ?: "PDF",
                        shareText = args?.getString("text").orEmpty(), onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.EDIT_TENANCY, arguments = listOf(navArgument("leaseId") { type = NavType.LongType })) {
                    EditTenancyScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.PAYMENT, arguments = listOf(navArgument("leaseId") { type = NavType.LongType; defaultValue = -1L })) {
                    RecordPaymentScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { paymentId, shareReceipt ->
                            navController.navigate(Routes.receipt(paymentId, fresh = shareReceipt, saved = true)) {
                                popUpTo(Routes.PAYMENT) { inclusive = true }
                            }
                        },
                        onAddTenant = { navController.navigate(Routes.addLease()) { popUpTo(Routes.PAYMENT) { inclusive = true } } },
                    )
                }
                composable(
                    Routes.RECEIPT,
                    arguments = listOf(
                        navArgument("paymentId") { type = NavType.LongType },
                        navArgument("fresh") { type = NavType.BoolType; defaultValue = false },
                        navArgument("saved") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) {
                    ReceiptScreen(onDone = { navController.popBackStack() })
                }
                composable(Routes.ADD_LEASE, arguments = listOf(navArgument("unitId") { type = NavType.LongType; defaultValue = -1L })) {
                    AddLeaseScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { leaseId ->
                            navController.navigate(Routes.ledger(leaseId)) { popUpTo(Routes.ADD_LEASE) { inclusive = true } }
                        },
                        onManageProperties = { navController.navigate(Routes.PROPERTIES) },
                    )
                }
            }
        }
        }
    }
}

/**
 * Switches to a bottom-bar tab, keeping each tab's scroll position.
 *
 * Home is the start destination, so it is reached by popping back to it. Navigating to it with restoreState
 * (as the other tabs do) could restore the stack saved when leaving the previous tab, which put the user
 * straight back on Units and made Home need several taps.
 */
internal fun NavController.navigateToTab(target: String) {
    if (target == Routes.DASHBOARD) {
        if (currentDestination?.route == Routes.DASHBOARD) return
        if (!popBackStack(Routes.DASHBOARD, inclusive = false)) {
            navigate(Routes.DASHBOARD) {
                popUpTo(graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    navigate(target) {
        popUpTo(Routes.DASHBOARD) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

/** Fixed, full-width rectangular bar with a hairline on top; the selected tab gets a soft teal indicator. */
@Composable
private fun BottomBar(current: String, onSelect: (String) -> Unit) {
    val items = listOf(
        NavItem(Routes.DASHBOARD, "Home", Icons.Filled.Home),
        NavItem(Routes.UNITS, "Units", Icons.AutoMirrored.Filled.List),
        NavItem(Routes.TENANTS, "Tenants", Icons.Filled.Person),
        NavItem(Routes.FINANCE, "Money", AppIcons.Chart),
        NavItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
    )
    // At very large text sizes five labels can't fit: only the current tab keeps its label, and every icon
    // carries its name for TalkBack.
    val largeText = isLargeText()
    Column {
        HorizontalDivider(thickness = 1.dp, color = Brand.Line)
        NavigationBar(containerColor = Brand.Card, tonalElevation = 0.dp, modifier = Modifier.testTag("bottom_bar")) {
            items.forEach { item ->
                val selected = item.route == current
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(item.route) },
                    icon = { Icon(item.icon, contentDescription = if (largeText && !selected) item.label else null) },
                    label = { CapFontScale(1.4f) { Text(item.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) } },
                    alwaysShowLabel = !largeText,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Brand.TealLink,
                        selectedTextColor = Brand.TealLink,
                        indicatorColor = Brand.TealTint,
                        unselectedIconColor = Brand.Muted,
                        unselectedTextColor = Brand.Muted,
                    ),
                    modifier = Modifier.testTag("tab_${item.route}"),
                )
            }
        }
    }
}
