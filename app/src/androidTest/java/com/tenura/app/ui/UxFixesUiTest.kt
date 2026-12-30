package com.tenura.app.ui

import androidx.compose.ui.test.assertIsFocused
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.components.formFields
import com.tenura.app.ui.components.scrollWhenCramped
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.LeaseField
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.UnitPlanner
import com.tenura.app.ui.lease.AddLeaseForm
import com.tenura.app.ui.lease.AddLeaseUiState
import com.tenura.app.ui.payment.PaymentForm
import com.tenura.app.ui.payment.PaymentFormActions
import com.tenura.app.ui.payment.PaymentUiState
import com.tenura.app.ui.payment.RecordPaymentForm
import com.tenura.app.ui.properties.AddUnitsSheet
import com.tenura.app.ui.properties.PropertySheet
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fixes from the December 2026 UI/UX test: nothing typed is lost silently, and a failed save always says why. */
@RunWith(AndroidJUnit4::class)
class UxFixesUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val portfolio = TestFixtures.portfolio()
    private fun pressBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun leaseState(form: LeaseForm) = AddLeaseUiState(
        loading = false, form = form, vacantUnits = portfolio.units.filter { it.lease == null }, hasAnyUnits = true,
    )

    @Test fun backOnAHalfFilledTenantAsksFirst() {
        var left = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) { AddLeaseForm(leaseState(LeaseForm(tenantName = "Ravi")), { left = true }, {}, {}, {}, {}) }
        }
        pressBack()
        compose.onNodeWithTag("discard_dialog").assertIsDisplayed()
        compose.onNodeWithTag("discard_keep").performClick()
        assertFalse(left)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("discard_confirm").performClick()
        compose.runOnIdle { assertTrue(left) }
    }

    @Test fun failedSaveScrollsUpToTheFirstProblem() {
        var state by mutableStateOf(leaseState(LeaseForm(tenantName = "Ravi")))
        compose.setContent { TenuraTheme(sceneMotion = false) { AddLeaseForm(state, {}, {}, {}, {}, {}) } }
        compose.onNodeWithTag("already_living").performScrollTo()
        compose.runOnIdle {
            state = state.copy(
                errors = mapOf(LeaseField.RENT to "Enter the monthly rent", LeaseField.PHONE to "Enter a valid 10-digit mobile number"),
                generalError = "Fix 2 highlighted fields to save", failedSaves = 1,
            )
        }
        compose.onNodeWithTag("form_error").assertIsDisplayed().assertTextContains("Fix 2", substring = true)
        compose.onNodeWithTag("phone_input").assertIsDisplayed()
    }

    @Test fun changedPaymentAsksBeforeLeaving() {
        var left = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                RecordPaymentForm(
                    PaymentUiState(loading = false, form = PaymentForm(leaseId = 1, amountText = "5000"), lease = portfolio.activeLeases.first(), choices = portfolio.activeLeases, changed = true),
                    { left = true }, PaymentFormActions(),
                )
            }
        }
        pressBack()
        compose.onNodeWithTag("discard_dialog").assertIsDisplayed()
        compose.onNodeWithTag("discard_confirm").performClick()
        compose.runOnIdle { assertTrue(left) }
    }

    @Test fun propertySheetShowsWhyItDidNotSaveAndAsksBeforeClosing() {
        var closed = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) { PropertySheet(null, { closed = true }, { _, _, _, _ -> }, null, error = "Enter a property name") }
        }
        compose.onNodeWithText("Enter a property name", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("property_address").performTextInput("12th Cross")
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("discard_keep").performClick()
        compose.onNodeWithTag("property_address").assertTextContains("12th Cross", substring = true)
        assertFalse(closed)
    }

    @Test fun aTypedUnitIsAddedWithoutTappingPlus() {
        var saved = emptyList<UnitPlanner.Draft>()
        compose.setContent {
            TenuraTheme(sceneMotion = false) { AddUnitsSheet(PropertyInfo(1, "Lakeview", PropertyKind.BUILDING), setOf("102"), {}, { saved = it }) }
        }
        compose.onNodeWithTag("mode_manual").performClick()
        compose.onNodeWithTag("sheet_primary").assertIsNotEnabled()
        compose.onNodeWithTag("unit_label").performTextInput("101")
        compose.onNodeWithTag("sheet_primary").assertIsEnabled().assertTextContains("Add 1 unit").performClick()
        compose.runOnIdle { assertEquals(listOf("101"), saved.map { it.label }) }
    }

    @Test fun switchesAreNamedAndTheWholeRowWorksThem() {
        compose.setContent { TenuraTheme(sceneMotion = false) { AddLeaseForm(leaseState(LeaseForm()), {}, {}, {}, {}, {}) } }
        compose.onNodeWithTag("already_living").performScrollTo()
        compose.onNodeWithContentDescription("Already living here?").assertIsOff()
        compose.onNodeWithText("Already living here?").performClick()
        compose.onNodeWithContentDescription("Already living here?").assertIsOn()
        compose.onNodeWithText("Start billing from").assertExists()
    }

    /** Adding or removing a scroll container around a focused field crashed on the next Tab press. */
    @Test fun aFormThatStartsScrollingKeepsTheFieldBeingTypedIn() {
        var cramped by androidx.compose.runtime.mutableStateOf(false)
        lateinit var focus: androidx.compose.ui.focus.FocusManager
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                focus = androidx.compose.ui.platform.LocalFocusManager.current
                var a by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
                var b by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.scrollWhenCramped(cramped)) {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.formFields(cramped)) {
                        TextInput(a, { a = it }, "First", testTag = "first")
                        TextInput(b, { b = it }, "Second", testTag = "second")
                    }
                }
            }
        }
        compose.onNodeWithTag("first").performTextInput("Ra")
        compose.runOnIdle { cramped = true }
        compose.onNodeWithTag("first").performTextInput("vi")
        compose.onNodeWithTag("first").assertTextContains("Ravi")
        compose.runOnIdle { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next) }
        compose.runOnIdle { cramped = false }
        compose.runOnIdle { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Previous) }
        compose.onNodeWithTag("first").assertIsFocused()
    }

    @Test fun aReminderCountsOnlyAfterTheOwnerSaysItWasSent() {
        val owner = object : androidx.lifecycle.LifecycleOwner {
            override val lifecycle = androidx.lifecycle.LifecycleRegistry(this)
        }
        val logged = mutableListOf<Long>()
        lateinit var opened: (Long, Long, String) -> Unit
        compose.runOnUiThread { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.lifecycle.compose.LocalLifecycleOwner provides owner) {
                    opened = com.tenura.app.ui.remind.rememberSentCheck { id, _ -> logged += id }
                }
            }
        }
        fun visitWhatsApp(lease: Long) {
            compose.runOnIdle { opened(lease, 100, "Ramesh Kumar") }
            compose.onNodeWithText("Did you send it?").assertDoesNotExist()
            compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.STARTED }
            compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
            compose.onNodeWithText("Did you send it?").assertExists()
        }
        visitWhatsApp(1)
        compose.onNodeWithText("Not sent").performClick()
        compose.onNodeWithText("Did you send it?").assertDoesNotExist()
        visitWhatsApp(2)
        compose.onNodeWithText("Yes, sent").performClick()
        compose.runOnIdle { assertEquals(listOf(2L), logged) }
        compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.STARTED }
        compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
        compose.onNodeWithText("Did you send it?").assertDoesNotExist()
    }
}
