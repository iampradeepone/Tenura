package com.tenura.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.ui.components.AnimatedMoney
import com.tenura.app.ui.components.CollectionRing
import com.tenura.app.ui.components.EmptyArt
import com.tenura.app.ui.components.EmptyState
import com.tenura.app.ui.components.SavedCheck
import com.tenura.app.ui.dashboard.DashboardContent
import com.tenura.app.ui.dashboard.DashboardUiState
import com.tenura.app.ui.dashboard.DashboardViewModel
import com.tenura.app.ui.theme.TenuraTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/** v3.8: moving numbers, the progress ring, celebration, skeletons and empty-state art. */
@RunWith(AndroidJUnit4::class)
class FeelUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun homeShowsASkeletonWhileLoading() {
        compose.setContent { TenuraTheme(sceneMotion = false) { DashboardContent(DashboardUiState(loading = true), {}, {}, {}, {}, {}, {}, {}) } }
        compose.onNodeWithTag("skeleton_home").assertIsDisplayed()
    }

    @Test fun amountsSettleOnTheNewValue() {
        var paise by mutableLongStateOf(1_850_000L)
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                AnimatedMoney(paise, MaterialTheme.typography.titleSmall, Color.Black, Modifier.testTag("amount"), countFromZero = false)
            }
        }
        compose.onNodeWithTag("amount").assertTextContains("₹18,500")
        paise = 850_000L
        compose.waitForIdle()
        compose.onNodeWithTag("amount").assertTextContains("₹8,500")
    }

    @Test fun ringShowsThePercent() {
        compose.setContent { TenuraTheme(sceneMotion = false) { CollectionRing(64) } }
        compose.onNodeWithTag("collection_ring").assertIsDisplayed()
        compose.onNodeWithText("64%").assertIsDisplayed()
    }

    @Test fun fullyCollectedMonthIsCelebratedOnce() {
        val state = DashboardViewModel.toState(TestFixtures.portfolio(), "Lakeview Rentals", "", YearMonth.of(2026, 11))
        var dismissed = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DashboardContent(
                    state, {}, {}, {}, {}, {}, {}, {}, animateScene = false,
                    celebration = "All rent collected for November", onCelebrated = { dismissed = true },
                )
            }
        }
        compose.onNodeWithTag("celebration").assertIsDisplayed()
        compose.onNodeWithText("All rent collected for November").assertIsDisplayed()
        compose.onNodeWithTag("celebration_ok").performClick()
        assertTrue(dismissed)
    }

    @Test fun receiptGreetsANewPayment() {
        compose.setContent { TenuraTheme(sceneMotion = false) { SavedCheck(visible = true) } }
        compose.onNodeWithTag("saved_check").assertIsDisplayed()
        compose.onNodeWithText("Payment saved").assertIsDisplayed()
    }

    @Test fun emptyStatesHaveTheirOwnDrawing() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) { EmptyState("No tenants yet", "Add a tenant.", "Add tenant", {}, art = EmptyArt.TENANTS) }
        }
        compose.onNodeWithTag("empty_art_TENANTS").assertIsDisplayed()
    }
}
