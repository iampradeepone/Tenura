package com.tenura.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.ui.onboarding.OnboardingScreen
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 3.12: with animations off, every welcome slide shows its finished picture straight away. */
@RunWith(AndroidJUnit4::class)
class OnboardingUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun everySlideOpensOnItsFinishedPicture() {
        var finished = 0
        compose.setContent { TenuraTheme(sceneMotion = false) { OnboardingScreen(onFinish = { finished++ }) } }
        compose.onNodeWithText("86%").assertIsDisplayed()
        compose.onNodeWithText("Houses · 12").assertIsDisplayed()
        compose.onNodeWithContentDescription("All your homes, in one calm place").assertIsDisplayed()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithText("₹3,78,500").assertIsDisplayed()
        compose.onNodeWithText("Overdue 12 days · ₹18,500").assertIsDisplayed()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithText("Sent to Ramesh on WhatsApp").assertIsDisplayed()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithText("Ends in 15 days").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_start").performClick()
        compose.onNodeWithTag("onboarding_start").performClick()   // a second tap doesn't finish twice
        assertEquals(1, finished)
    }

    @Test fun welcomeControlsStayReachableInShortLandscapeAtLargeFont() {
        var finished = 0
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                TenuraTheme(sceneMotion = false) {
                    Box(Modifier.size(400.dp, 240.dp)) { OnboardingScreen(onFinish = { finished++ }) }
                }
            }
        }
        compose.onNodeWithText("86%").assertIsDisplayed()
        repeat(3) {
            compose.onNodeWithContentDescription("Next").assertIsDisplayed().performClick()
        }
        compose.onNodeWithTag("onboarding_start").assertIsDisplayed().performClick()
        assertEquals(1, finished)
    }
}
