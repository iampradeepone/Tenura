package com.tenura.app.ui

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.PaymentMode
import com.tenura.app.ui.dashboard.AttentionItem
import com.tenura.app.ui.dashboard.DashboardContent
import com.tenura.app.ui.dashboard.DashboardViewModel
import com.tenura.app.ui.payment.QuickPaySheet
import com.tenura.app.ui.payment.QuickPayTarget
import com.tenura.app.ui.tenants.TenantFilter
import com.tenura.app.ui.tenants.TenantList
import com.tenura.app.ui.tenants.TenantRowActions
import com.tenura.app.ui.tenants.TenantsUiState
import com.tenura.app.ui.theme.TenuraTheme
import com.tenura.app.ui.units.UnitsContent
import com.tenura.app.ui.units.UnitsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/** v3.7: Home "Today", one-tap Got paid, swipe actions, and the floor-plan Units tab. */
@RunWith(AndroidJUnit4::class)
class HomeTodayUiTest {
    @get:Rule val compose = createComposeRule()

    private val portfolio = TestFixtures.portfolio()
    private val home = DashboardViewModel.toState(portfolio, "Lakeview Rentals", "", YearMonth.of(2026, 11))

    @Test fun todayCardOpensTheFilteredList() {
        var opened: TenantFilter? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                com.tenura.app.ui.components.SheetHostLayer {
                    DashboardContent(home, {}, {}, {}, {}, {}, {}, {}, animateScene = false, onOpenTenants = { opened = it })
                }
            }
        }
        compose.onNodeWithText("Collected toward November bills", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("totals_explanation").performClick()
        compose.onNodeWithText("Home shows how much", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("today_overdue"))
        compose.onNodeWithTag("today_headline").assertTextContains("1 overdue", substring = true)
        compose.onNodeWithTag("today_overdue").performClick()
        assertEquals(TenantFilter.OVERDUE, opened)
    }

    @Test fun gotPaidButtonOnHome() {
        var paid: AttentionItem? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DashboardContent(home, {}, {}, {}, {}, {}, {}, {}, animateScene = false, onGotPaid = { paid = it })
            }
        }
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("got_paid_1"))
        compose.onNodeWithTag("got_paid_1").performClick()
        assertEquals(1L, paid?.leaseId)
        assertEquals(1_850_000L, paid?.quickPay?.amount)
    }

    @Test fun quickPaySheetIsPrefilled() {
        val target = QuickPayTarget.of(portfolio.leases.getValue(1), TestFixtures.today)!!
        var saved: List<Any>? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                QuickPaySheet(target, busy = false, error = null, onDismiss = {}, onFullForm = {}) { amount, mode, ref, share -> saved = listOf(amount, mode, ref, share) }
            }
        }
        compose.onNodeWithText("Record ₹18,500 from Ramesh?").assertIsDisplayed()
        compose.onNodeWithText("Eighteen thousand five hundred rupees", substring = true, ignoreCase = true).assertIsDisplayed()
        compose.onNodeWithText("Opens the PDF preview after saving").assertExists()
        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals(listOf("18500", PaymentMode.UPI, "", true), saved)
    }

    @Test fun tenantRowOffersGotPaidAndRemindActions() {
        val active = portfolio.activeLeases.sortedBy { it.tenant.name }
        var paid: Long? = null
        var reminded: Long? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                TenantList(
                    TenantsUiState(loading = false, tenants = active, total = active.size), {}, {}, {},
                    TenantRowActions(onGotPaid = { paid = it.lease.id }, onRemind = { reminded = it.lease.id }),
                )
            }
        }
        compose.onNodeWithTag("swipe_hint").assertIsDisplayed()
        val start: SemanticsNode = compose.onNodeWithTag("tenant_row_1", useUnmergedTree = true).fetchSemanticsNode()
        val actions: List<CustomAccessibilityAction> = generateSequence(start) { n: SemanticsNode -> n.parent }
            .firstNotNullOf { n: SemanticsNode -> n.config.getOrNull(SemanticsActions.CustomActions) }
        compose.runOnUiThread {
            actions.first { it.label == "Got paid" }.action()
            actions.first { it.label == "Send reminder" }.action()
        }
        assertEquals(1L, paid)
        assertEquals(1L, reminded)
    }

    @Test fun unitsAreLaidOutByFloor() {
        val state = UnitsViewModel.build(portfolio, null, null)
        assertTrue(state.sections.single().hasFloors)
        assertEquals(listOf(2, 1), state.sections.single().floors.map { it.floor })
        compose.setContent {
            TenuraTheme(sceneMotion = false) { UnitsContent(state, {}, {}, {}, {}, {}) }
        }
        compose.onNodeWithTag("units_grid").performScrollToNode(hasTestTag("floor_2"))
        compose.onNodeWithTag("floor_2").assertIsDisplayed()
        compose.onNodeWithTag("unit_A-203").assertTextContains("Ramesh", substring = true)
    }
}
