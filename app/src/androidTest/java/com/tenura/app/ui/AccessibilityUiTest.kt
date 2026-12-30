package com.tenura.app.ui

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.FinancialYear
import com.tenura.app.receipt.PdfBusiness
import com.tenura.app.ui.finance.FinanceActions
import com.tenura.app.ui.finance.FinanceContent
import com.tenura.app.ui.finance.FinanceTab
import com.tenura.app.ui.finance.FinanceViewModel
import com.tenura.app.ui.components.SaveBar
import com.tenura.app.ui.components.SaveBarState
import com.tenura.app.ui.dashboard.DashboardContent
import com.tenura.app.ui.dashboard.DashboardViewModel
import com.tenura.app.ui.tenants.TenantList
import com.tenura.app.ui.tenants.TenantsUiState
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/** v3.9: status shapes, screen-reader sentences, and layouts that hold up at the largest system font (200%). */
@RunWith(AndroidJUnit4::class)
class AccessibilityUiTest {
    @get:Rule val compose = createComposeRule()

    private val portfolio = TestFixtures.portfolio()
    private val home = DashboardViewModel.toState(portfolio, "Lakeview Rentals", "", YearMonth.of(2026, 11))

    private fun descriptionContains(text: String) = SemanticsMatcher("contentDescription contains $text") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.contains(text) } == true
    }

    @Test fun overdueHasItsOwnShapeAndASpokenSentence() {
        compose.setContent { TenuraTheme(sceneMotion = false) { DashboardContent(home, {}, {}, {}, {}, {}, {}, {}, animateScene = false) } }
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("got_paid_1"))
        compose.onAllNodesWithTag("glyph_OVERDUE", useUnmergedTree = true).onFirst().assertIsDisplayed()
        compose.onNodeWithTag("dashboard_list").performScrollToNode(descriptionContains("Overdue by 12 days"))
    }

    @Test fun chartsAreDescribed() {
        compose.setContent { TenuraTheme(sceneMotion = false) { DashboardContent(home, {}, {}, {}, {}, {}, {}, {}, animateScene = false) } }
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("trend_chart"))
        compose.onNode(descriptionContains("Collection, last 6 months")).assertIsDisplayed()
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("status_bar"))
        compose.onNode(descriptionContains("3 units:")).assertIsDisplayed()
        compose.onNode(descriptionContains("percent collected")).assertExists()
    }

    @Test fun tenantRowReadsAsOneSentence() {
        val active = portfolio.activeLeases.sortedBy { it.tenant.name }
        compose.setContent { TenuraTheme(sceneMotion = false) { TenantList(TenantsUiState(loading = false, tenants = active, total = active.size), {}, {}, {}) } }
        compose.onNode(descriptionContains("Ramesh Kumar, A-203, Residency A. Overdue by 12 days")).assertExists()
    }

    @Test fun homeHoldsUpAtTheLargestFont() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TenuraTheme(sceneMotion = false) { DashboardContent(home, {}, {}, {}, {}, {}, {}, {}, animateScene = false) }
            }
        }
        // Today tiles stack one per line, so each is (nearly) the card's full width.
        val card = compose.onNodeWithTag("today_card").fetchSemanticsNode().size.width
        val tile = compose.onNodeWithTag("today_overdue").fetchSemanticsNode().size.width
        assertTrue("tile $tile vs card $card", tile > card * 0.8f)
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("got_paid_1"))
        compose.onNodeWithTag("got_paid_1").assertIsDisplayed()
    }

    @Test fun moneyStacksItsYearControlAtTheLargestFont() {
        val money = FinanceViewModel.build(
            portfolio, emptyList(), FinancialYear(2026), YearMonth.of(2026, 11),
            PdfBusiness("Lakeview Rentals", "", ""), today = TestFixtures.today,
        )
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TenuraTheme(sceneMotion = false) { FinanceContent(money, FinanceTab.OVERVIEW, {}, FinanceActions()) }
            }
        }
        val title = compose.onNodeWithText("Money").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val year = compose.onNodeWithTag("year_label").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("The year control belongs on its own row below the title", year.top >= title.bottom)
        compose.onNodeWithTag("net_income").assertIsDisplayed()
        val hero = compose.onNodeWithTag("money_hero").fetchSemanticsNode().size.width
        val received = compose.onNodeWithTag("received_total").assertIsDisplayed().fetchSemanticsNode().size.width
        assertTrue("The received amount gets a full row at large text sizes", received >= hero * 0.8f)
        compose.onNodeWithTag("finance_list").performScrollToNode(hasTestTag("open_payment_history"))
        compose.onNodeWithTag("open_payment_history").assertIsDisplayed()
    }

    @Test fun saveBarStacksAtTheLargestFont() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TenuraTheme(sceneMotion = false) { SaveBar(SaveBarState(2, 0), {}, {}) }
            }
        }
        val status = compose.onNodeWithTag("save_bar_status").fetchSemanticsNode().boundsInRoot
        val save = compose.onNodeWithTag("sheet_primary").fetchSemanticsNode().boundsInRoot
        assertTrue("buttons sit below the status line", save.top >= status.bottom)
    }
}
