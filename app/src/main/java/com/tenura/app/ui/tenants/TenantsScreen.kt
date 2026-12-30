package com.tenura.app.ui.tenants

import com.tenura.app.ui.remind.rememberSentCheck
import com.tenura.app.ui.components.yieldsStatusInsetToStickyBar
import com.tenura.app.ui.components.StickyBarInset
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.domain.Words
import com.tenura.app.ui.components.TenantsStreetScene
import com.tenura.app.ui.components.StreetHero
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.core.os.bundleOf
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.tenura.app.ui.ledger.LedgerViewModel
import com.tenura.app.ui.ledger.LedgerScreen
import com.tenura.app.ui.components.sharedTenantElement
import com.tenura.app.ui.components.sharedTenantBounds
import com.tenura.app.ui.components.SharedKeys
import com.tenura.app.ui.components.LocalNavScope
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.key
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import com.tenura.app.ui.components.isLargeText
import androidx.compose.ui.text.font.FontWeight
import com.tenura.app.ui.components.StatusGlyph
import com.tenura.app.domain.StatusCues
import androidx.compose.ui.unit.sp
import com.tenura.app.ui.components.AnimatedMoney
import com.tenura.app.ui.components.ListSkeleton
import com.tenura.app.ui.components.EmptyArtwork
import com.tenura.app.ui.components.EmptyArt
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import com.tenura.app.receipt.Sharing
import com.tenura.app.domain.Reminder
import com.tenura.app.ui.components.TenantSwipeRow
import com.tenura.app.ui.payment.QuickPaySheet
import com.tenura.app.ui.payment.QuickPayTarget
import com.tenura.app.ui.payment.QuickPayViewModel
import com.tenura.app.domain.TodayRules
import com.tenura.app.domain.RentStatus
import com.tenura.app.ui.theme.statusColors
import com.tenura.app.ui.components.Chip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import com.tenura.app.ui.components.SearchField
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.DocumentRules
import com.tenura.app.ui.components.HeroHeading
import com.tenura.app.ui.components.skylineStatusBar
import com.tenura.app.ui.components.skylineTextBackground
import com.tenura.app.ui.dashboard.rememberSkylinePhase
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.LeaseView
import com.tenura.app.ui.AppViewModelProvider
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.Avatar
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Quick filters above the list. */
enum class TenantFilter(val label: String) {
    ALL("All"), OVERDUE("Overdue"), DUE("Due soon"), PAPERS("Papers missing"),
    /** From Home's "Today" card: due within 7 days, and agreements ending or ended. */
    WEEK("Due this week"), ENDING("Agreement ending"),
}

data class TenantsUiState(
    val loading: Boolean = true,
    val query: String = "",
    val filter: TenantFilter = TenantFilter.ALL,
    /** How many tenants each filter would show (ignores the search text). */
    val counts: Map<TenantFilter, Int> = emptyMap(),
    val tenants: List<LeaseView> = emptyList(),
    val total: Int = 0,
    /** Required papers (agreement, ID proof, police verification) not yet on file, per lease. */
    val missingDocuments: Map<Long, List<DocumentKind>> = emptyMap(),
    /** Active tenants whose rent is overdue (whole list, not just search results). */
    val overdue: Int = 0,
    /** Properties with at least one active tenant. */
    val properties: Int = 0,
    /** Active tenants fully paid for this month. */
    val paidUp: Int = 0,
    val businessName: String = "",
    val upiId: String = "",
)

class TenantsViewModel(private val repo: RentRepository) : ViewModel() {
    private val repository = repo
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(TenantFilter.ALL)

    val state: StateFlow<TenantsUiState> = combine(repository.portfolio, query, repository.documents, filter, repository.settings) { portfolio, q, documents, f, settings ->
        val active = portfolio.activeLeases.sortedBy { it.tenant.name.lowercase() }
        val needle = q.trim().lowercase()
        val digits = q.filter { it.isDigit() }
        val missing = DocumentRules.missingByLease(active.map { it.lease.id }, documents)
        val ending = TodayRules.endingLeaseIds(portfolio.alerts)
        fun matches(filter: TenantFilter, l: LeaseView) = when (filter) {
            TenantFilter.ALL -> true
            TenantFilter.OVERDUE -> l.status.status == RentStatus.OVERDUE
            TenantFilter.DUE -> l.status.status == RentStatus.DUE_SOON || l.status.status == RentStatus.PART_PAID
            TenantFilter.PAPERS -> l.lease.id in missing
            TenantFilter.WEEK -> TodayRules.dueThisWeek(l.status, portfolio.today)
            TenantFilter.ENDING -> l.lease.id in ending
        }
        TenantsUiState(
            loading = false,
            query = q,
            filter = f,
            counts = TenantFilter.entries.associateWith { tf -> active.count { matches(tf, it) } },
            total = active.size,
            overdue = active.count { it.status.status == RentStatus.OVERDUE },
            properties = active.map { it.property.id }.distinct().size,
            paidUp = active.count { it.status.status == RentStatus.PAID },
            missingDocuments = missing,
            businessName = settings.businessName,
            upiId = settings.upiId,
            tenants = active.filter { matches(f, it) }.filter { if (needle.isEmpty()) true else
                it.tenant.name.lowercase().contains(needle) ||
                    it.unit.label.lowercase().contains(needle) ||
                    it.property.name.lowercase().contains(needle) ||
                    (digits.length >= 3 && it.tenant.phone.contains(digits)) ||
                    // "4521" or "ka03" finds the car's owner
                    (needle.length >= 3 && it.vehicles.any { v -> v.number.replace(" ", "").lowercase().contains(needle.replace(" ", "")) })
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TenantsUiState())

    fun setQuery(value: String) { query.value = value }
    fun setFilter(value: TenantFilter) { filter.value = value }

    fun logReminder(leaseId: Long, amount: Long) {
        viewModelScope.launch { repo.logReminder(leaseId, amount) }
    }
}

@Composable
fun TenantsScreen(
    onOpenLease: (Long) -> Unit,
    onAddTenant: () -> Unit,
    /** Set when Home's "Today" card sends the owner here; applied once, then cleared. */
    requestedFilter: TenantFilter? = null,
    onFilterApplied: () -> Unit = {},
    onRecordPayment: (Long) -> Unit = {},
    onPaymentSaved: (paymentId: Long, shareReceipt: Boolean) -> Unit = { _, _ -> },
    /** Set on wide screens (tablet, unfolded phone): the tenant page opens beside the list. */
    detail: TenantDetailActions? = null,
    viewModel: TenantsViewModel = viewModel(factory = AppViewModelProvider.Factory),
    quickPayVm: QuickPayViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(requestedFilter) {
        if (requestedFilter != null) { viewModel.setQuery(""); viewModel.setFilter(requestedFilter); onFilterApplied() }
    }
    val context = LocalContext.current
    val container = remember { (context.applicationContext as com.tenura.app.TenuraApp).container }
    val reminders by container.messaging.reminders.collectAsStateWithLifecycle()
    var paying by remember { mutableStateOf<QuickPayTarget?>(null) }
    val busy by quickPayVm.busy.collectAsStateWithLifecycle()
    val payError by quickPayVm.error.collectAsStateWithLifecycle()
    val payWarning by quickPayVm.warning.collectAsStateWithLifecycle()
    val askIfSent = rememberSentCheck { leaseId, amount -> viewModel.logReminder(leaseId, amount) }
    val actions = TenantRowActions(
        onGotPaid = { lease -> QuickPayTarget.of(lease)?.let { quickPayVm.clearError(); paying = it } },
        onRemind = { lease ->
            if (lease.status.outstanding > 0) {
                val url = Reminder.whatsAppUrl(
                    lease.tenant.phone,
                    reminders.message(lease.tenant.name, lease.unit.label, lease.status.outstanding, lease.oldestUnpaidPeriod, lease.status.daysLate, state.businessName, state.upiId, until = lease.latestUnpaidPeriod),
                )
                if (Sharing.openWhatsApp(context, url, container.messaging.packageToUse())) askIfSent(lease.lease.id, lease.status.outstanding, lease.tenant.name)
            } else {
                UndoCenter.say("${lease.tenant.name.substringBefore(' ')} is paid up — nothing to remind")
            }
        },
    )
    paying?.let { target ->
        QuickPaySheet(
            target, busy, payError,
            duplicateWarning = payWarning, onDismissWarning = quickPayVm::dismissWarning,
            onDismiss = { paying = null },
            onFullForm = { paying = null; onRecordPayment(target.leaseId) },
            onConfirm = { amount, mode, ref, share ->
                quickPayVm.record(target, amount, mode, ref) { id -> paying = null; onPaymentSaved(id, share) }
            },
        )
    }
    // Two panes from 600 dp wide (tablets, unfolded foldables, landscape on big phones): list left, tenant right.
    val clockPhase = rememberSkylinePhase()
    val listState = rememberLazyListState()
    val viewport = Modifier.fillMaxSize().background(Brand.Background)
        .skylineStatusBar(clockPhase, listState.takeIf { !state.loading && state.total > 0 })
    val isWide = LocalConfiguration.current.screenWidthDp >= TWO_PANE_MIN_WIDTH
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    if (isWide && detail != null) {
        Row(viewport.testTag("tenants_two_pane")) {
            Box(Modifier.weight(TENANTS_LIST_WIDTH_FRACTION).fillMaxHeight()) {
                TenantsListPane(state, viewModel, onAddTenant, { selectedId = it }, actions, selectedId, clockPhase, listState, paneWidthFraction = TENANTS_LIST_WIDTH_FRACTION)
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Brand.Line))
            Box(Modifier.weight(0.58f).fillMaxHeight().testTag("tenant_detail_pane")) {
                val id = selectedId ?: state.tenants.firstOrNull()?.lease?.id
                if (id == null) {
                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyArtwork(EmptyArt.TENANTS)
                        Text("Pick a tenant to see their page here.", color = Brand.Muted, modifier = Modifier.padding(top = 10.dp))
                    }
                } else {
                    // No shared-element motion inside the pane: nothing is navigating.
                    CompositionLocalProvider(LocalNavScope provides null) {
                        TenantDetailPane(id, detail, onRecordPayment, onPaymentSaved, onClose = { selectedId = null })
                    }
                }
            }
        }
        return
    }
    TenantsListPane(state, viewModel, onAddTenant, onOpenLease, actions, null, clockPhase, listState, viewport)
}

/** Minimum width (dp) for list + detail side by side. */
const val TWO_PANE_MIN_WIDTH = 600
private const val TENANTS_LIST_WIDTH_FRACTION = 0.42f

/** Where the tenant page's buttons lead when it's shown beside the list. */
data class TenantDetailActions(
    val onOpenReceipt: (Long) -> Unit = {},
    val onSettle: (Long) -> Unit = {},
    val onOpenDocument: (Long) -> Unit = {},
    val onEdit: (Long) -> Unit = {},
)

/** The tenant page for [leaseId], with its own view model keyed by the tenant so switching tenants is instant. */
@Composable
private fun TenantDetailPane(
    leaseId: Long,
    actions: TenantDetailActions,
    onRecordPayment: (Long) -> Unit,
    onPaymentSaved: (Long, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val base = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
    val extras = MutableCreationExtras(base).apply { set(DEFAULT_ARGS_KEY, bundleOf("leaseId" to leaseId)) }
    val vm: LedgerViewModel = viewModel(key = "pane_ledger_$leaseId", factory = AppViewModelProvider.Factory, extras = extras)
    key(leaseId) {
        LedgerScreen(
            onBack = onClose,
            onRecordPayment = onRecordPayment,
            onOpenReceipt = actions.onOpenReceipt,
            onSettle = actions.onSettle,
            onOpenDocument = actions.onOpenDocument,
            onEdit = actions.onEdit,
            onPaymentSaved = onPaymentSaved,
            viewModel = vm,
        )
    }
}

@Composable
private fun TenantsListPane(
    state: TenantsUiState,
    viewModel: TenantsViewModel,
    onAddTenant: () -> Unit,
    onOpenLease: (Long) -> Unit,
    actions: TenantRowActions,
    selectedId: Long?,
    clockPhase: Float,
    listState: LazyListState,
    modifier: Modifier = Modifier.fillMaxSize(),
    paneWidthFraction: Float = 1f,
) {
    Column(modifier) {
        when {
            state.loading -> {
                TenantsHero(state, clockPhase = clockPhase, onAddTenant = onAddTenant, paneWidthFraction = paneWidthFraction)
                ListSkeleton(heroHeight = 0.dp)
            }
            state.total == 0 -> {
                TenantsHero(state, clockPhase = clockPhase, onAddTenant = onAddTenant, paneWidthFraction = paneWidthFraction)
                EmptyState("No tenants yet", "Add a tenant and their rent to start tracking collections.", "Add tenant", onAddTenant, art = EmptyArt.TENANTS)
            }
            else -> TenantList(state, viewModel::setQuery, viewModel::setFilter, onOpenLease, actions, selectedId, clockPhase, onAddTenant, paneWidthFraction, listState)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TenantList(
    state: TenantsUiState,
    onQuery: (String) -> Unit,
    onFilter: (TenantFilter) -> Unit,
    onOpenLease: (Long) -> Unit,
    actions: TenantRowActions = TenantRowActions(),
    /** Highlighted in two-pane mode: the tenant shown on the right. */
    selectedId: Long? = null,
    clockPhase: Float = rememberSkylinePhase(),
    onAddTenant: (() -> Unit)? = null,
    paneWidthFraction: Float = 1f,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.testTag("tenants_list")) {
        // Search and filters stick under the status bar; below the hero they overlap its clear inset.
        item {
            Box(Modifier.yieldsStatusInsetToStickyBar()) {
                TenantsHero(state, clockPhase = clockPhase, onAddTenant = onAddTenant, paneWidthFraction = paneWidthFraction)
            }
        }
        stickyHeader {
            Column(Modifier.fillMaxWidth()) {
                StickyBarInset()
                Column(Modifier.fillMaxWidth().background(Brand.Background).padding(top = 8.dp, bottom = 6.dp)) {
                    SearchField(state.query, onQuery, "Search name, unit, phone or vehicle", Modifier.padding(horizontal = 16.dp), testTag = "tenant_search")
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TenantFilter.entries.forEach { f ->
                            val n = state.counts[f] ?: 0
                            if (f == TenantFilter.ALL || n > 0 || state.filter == f) {
                                Chip("${f.label} $n", state.filter == f, { onFilter(f) }, modifier = Modifier.testTag("tenant_filter_${f.name}"))
                            }
                        }
                    }
                }
            }
        }
        if (state.tenants.any { it.status.outstanding > 0 }) {
            item {
                Text(
                    "Swipe right on a tenant for Got paid, left to send a reminder",
                    style = MaterialTheme.typography.labelSmall, color = Brand.Muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp).testTag("swipe_hint"),
                )
            }
        }
        items(state.tenants, key = { it.lease.id }) { lease ->
            TenantSwipeRow(
                onGotPaid = actions.onGotPaid?.let { f -> { f(lease) } }.takeIf { QuickPayTarget.of(lease) != null },
                onRemind = actions.onRemind?.let { f -> { f(lease) } },
                modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                TenantRow(
                    lease, papersMissing = lease.lease.id in state.missingDocuments, onClick = { onOpenLease(lease.lease.id) },
                    modifier = if (selectedId == lease.lease.id) Modifier.border(2.dp, Brand.TealLink, MaterialTheme.shapes.large) else Modifier,
                )
            }
        }
        if (state.tenants.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyArtwork(if (state.query.isNotBlank()) EmptyArt.SEARCH else EmptyArt.ALL_CLEAR)
                    Text(
                        if (state.query.isNotBlank()) "No tenant matches \"${state.query}\"." else "No tenants in this filter.",
                        color = Brand.Muted, modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    }
}

/**
 * One tenant, kept to two lines on each side: name and unit on the left; what matters about money on the right
 * (what they owe and how late, or that they're paid up). Missing papers show as a small brass dot on the avatar.
 */
@Composable
fun TenantRow(lease: LeaseView, papersMissing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val status = lease.status
    val colors = statusColors(status.status)
    AppCard(
        modifier.fillMaxWidth()
            .sharedTenantBounds(SharedKeys.card(lease.lease.id))
            .semantics { contentDescription = StatusCues.tenantRow(lease.tenant.name, lease.unit.label, lease.property.name, status, papersMissing) }
            .testTag("tenant_row_${lease.lease.id}"),
        padding = 14.dp, onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Avatar(lease.tenant.name, Modifier.sharedTenantElement(SharedKeys.avatar(lease.lease.id)), size = 46.dp)
                if (papersMissing) {
                    Box(
                        Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(13.dp).clip(CircleShape).background(Brand.Card)
                            .padding(2.dp).clip(CircleShape).background(Brand.Brass)
                            .semantics { contentDescription = "Papers missing" }.testTag("papers_dot_${lease.lease.id}"),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(lease.tenant.name, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, maxLines = if (isLargeText()) 2 else 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedTenantElement(SharedKeys.name(lease.lease.id)))
                Spacer(Modifier.height(2.dp))
                Text(
                    lease.unit.label + " · " + lease.property.name + if (lease.lease.isLease) " · Lease" else "",
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                val owes = status.outstanding > 0
                if (!owes && lease.lease.isLease && lease.lease.monthlyTotal == 0L) {
                    Text("Lease", style = MaterialTheme.typography.titleSmall, color = Brand.Ink, maxLines = 1)
                } else {
                    // Counts down when a payment comes in.
                    AnimatedMoney(
                        if (owes) status.outstanding else lease.lease.monthlyTotal, MaterialTheme.typography.titleSmall,
                        if (owes) colors.text else Brand.Ink, countFromZero = false, minFontSize = 11.sp,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusGlyph(status.status, 13.dp)
                    Spacer(Modifier.width(5.dp))
                    val late = StatusCues.lateLabel(status)
                    Text(
                        when {
                            late != null -> late
                            owes -> status.status.label
                            lease.lease.monthlyTotal > 0 -> "Paid · per month"
                            else -> "Paid up"
                        },
                        // Days late is what the owner acts on: bigger and bold.
                        style = if (late != null) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.labelSmall,
                        color = if (owes) colors.text else Brand.Muted, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Hero: how many tenants, who is overdue and whose papers are missing, beside the doorstep scene. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TenantsHero(
    state: TenantsUiState,
    modifier: Modifier = Modifier,
    clockPhase: Float = rememberSkylinePhase(),
    onAddTenant: (() -> Unit)? = null,
    paneWidthFraction: Float = 1f,
) {
    val showSummary = !state.loading && state.total > 0
    StreetHero(
        clockPhase, modifier.testTag("tenants_hero"), paneWidthFraction = paneWidthFraction,
        scene = { TenantsStreetScene(clockPhase, state.total) },
        top = {
            HeroHeading {
                Text("Tenants", color = Color.White, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (onAddTenant != null) {
                    IconButton(onClick = onAddTenant, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f)).testTag("add_tenant")) {
                        Icon(Icons.Filled.Add, contentDescription = "Add tenant", tint = Color.White)
                    }
                }
            }
            if (showSummary) {
                Text(
                    "${Words.plural(state.properties, "property", "properties")} · ${Words.plural(state.total, "active agreement")}",
                    color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        bottom = {
            if (!showSummary) return@StreetHero
            // Left side only, wrapping onto a second line on narrow phones: the doorways and diyas are on the right.
            Column(Modifier.fillMaxWidth(if (isLargeText()) 1f else 0.56f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${state.total}", color = Color.White, style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.total == 1) "tenant" else "tenants", color = Color.White.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
                }
                Text(
                    if (state.paidUp == state.total) "All paid up this month" else "${state.paidUp} paid up this month",
                    color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroPill(if (state.overdue == 0) "No one overdue" else "${state.overdue} overdue", alert = state.overdue > 0)
                    val missing = state.missingDocuments.size
                    HeroPill(if (missing == 0) "Papers complete" else if (missing == 1) "1 needs papers" else "$missing need papers", alert = missing > 0)
                }
            }
        },
    )
}

@Composable
private fun HeroPill(text: String, alert: Boolean) {
    Text(
        text,
        color = if (alert) Brand.Brass else Color.White.copy(alpha = 0.85f),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(skylineTextBackground).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** What a swipe on a tenant row does. Null turns that swipe off. */
data class TenantRowActions(
    val onGotPaid: ((LeaseView) -> Unit)? = null,
    val onRemind: ((LeaseView) -> Unit)? = null,
)
