package com.tenura.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.FinancialYear
import com.tenura.app.receipt.PdfBusiness
import com.tenura.app.ui.finance.FinanceActions
import com.tenura.app.ui.finance.FinanceContent
import com.tenura.app.ui.finance.FinanceTab
import com.tenura.app.ui.finance.FinanceViewModel
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/** v3.10: tap a month bar for its payments and expenses; this year vs last. */
@RunWith(AndroidJUnit4::class)
class MoneyChartUiTest {
    @get:Rule val compose = createComposeRule()

    private val state = FinanceViewModel.build(
        TestFixtures.portfolio(), emptyList(), FinancialYear(2026), YearMonth.of(2026, 11),
        PdfBusiness("Lakeview Rentals", "", ""), today = TestFixtures.today,
    )

    @Test fun tappingAMonthOpensItsPayments() {
        compose.setContent { TenuraTheme(sceneMotion = false) { FinanceContent(state, FinanceTab.OVERVIEW, {}, FinanceActions()) } }
        val moneyList = compose.onNodeWithTag("finance_list")
        moneyList.performScrollToNode(hasTestTag("month_bars"))
        compose.onNodeWithTag("month_hint").assertIsDisplayed()
        compose.onNodeWithTag("month_bar_7").performClick()                       // Apr = 0 … Nov = 7
        compose.onNodeWithTag("month_detail_title").assertTextContains("November 2026")
        moneyList.performScrollToNode(hasText("Priya Sharma · A-101", substring = true))
        compose.onNodeWithText("Priya Sharma · A-101", substring = true).assertIsDisplayed()
        moneyList.performScrollToNode(hasTestTag("month_bar_7"))
        compose.onNodeWithTag("month_bar_7").performClick()                       // tap again closes
        moneyList.performScrollToNode(hasTestTag("month_hint"))
        compose.onNodeWithTag("month_hint").assertIsDisplayed()
    }

    @Test fun yearComparisonHeadline() {
        assertTrue(state.comparison.first().second.toDate)
        compose.setContent { TenuraTheme(sceneMotion = false) { FinanceContent(state, FinanceTab.OVERVIEW, {}, FinanceActions()) } }
        compose.onNodeWithTag("year_comparison").assertIsDisplayed()
        compose.onNodeWithTag("yoy_sentence").assertTextContains("Collected ₹12k this year — nothing to compare with this time last year")
    }
}
