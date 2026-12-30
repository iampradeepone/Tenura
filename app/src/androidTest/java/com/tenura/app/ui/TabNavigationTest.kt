package com.tenura.app.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Bottom-bar tab switching. Regression: from Units, Home sometimes needed several taps because restoring
 * saved state for the start destination brought Units back.
 */
@RunWith(AndroidJUnit4::class)
class TabNavigationTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var nav: NavHostController

    @Before fun setUp() {
        compose.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = Routes.DASHBOARD) {
                listOf(Routes.DASHBOARD, Routes.UNITS, Routes.TENANTS, Routes.FINANCE, Routes.SETTINGS, Routes.ABOUT)
                    .forEach { r -> composable(r) { Text(r) } }
            }
        }
    }

    private fun go(route: String) {
        compose.runOnIdle { nav.navigateToTab(route) }
        compose.waitForIdle()
    }

    private fun current() = compose.runOnIdle { nav.currentDestination?.route }

    @Test fun homeIsOneTapAwayFromUnits() {
        go(Routes.UNITS)
        go(Routes.DASHBOARD)
        assertEquals(Routes.DASHBOARD, current())
    }

    @Test fun homeIsOneTapAwayAfterVisitingEveryTab() {
        listOf(Routes.UNITS, Routes.TENANTS, Routes.FINANCE, Routes.SETTINGS, Routes.UNITS).forEach(::go)
        go(Routes.DASHBOARD)
        assertEquals(Routes.DASHBOARD, current())
        go(Routes.UNITS)
        assertEquals(Routes.UNITS, current())
        go(Routes.DASHBOARD)
        assertEquals(Routes.DASHBOARD, current())
    }

    @Test fun repeatedHomeTapsStayOnHomeWithOneEntry() {
        go(Routes.UNITS)
        repeat(3) { go(Routes.DASHBOARD) }
        assertEquals(Routes.DASHBOARD, current())
        assertEquals("Home is the only page on the stack", null, compose.runOnIdle { nav.previousBackStackEntry })
    }

    @Test fun homeWorksFromAPageOpenedOnTopOfUnits() {
        go(Routes.UNITS)
        compose.runOnIdle { nav.navigate(Routes.ABOUT) }   // any non-tab page
        go(Routes.DASHBOARD)
        assertEquals(Routes.DASHBOARD, current())
    }

    @Test fun backFromATabReturnsHome() {
        go(Routes.TENANTS)
        go(Routes.UNITS)
        compose.runOnIdle { nav.popBackStack() }
        assertEquals(Routes.DASHBOARD, current())
    }
}
