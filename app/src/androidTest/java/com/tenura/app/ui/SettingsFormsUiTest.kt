package com.tenura.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.data.SettingsEntity
import com.tenura.app.domain.BusinessProfile
import com.tenura.app.domain.LateFeeType
import com.tenura.app.domain.ThemeMode
import com.tenura.app.ui.settings.BusinessDetailsSheet
import com.tenura.app.ui.settings.LateFeeSheet
import com.tenura.app.ui.settings.MeterRatesSheet
import com.tenura.app.ui.settings.ProfileMeter
import com.tenura.app.ui.settings.ThemePicker
import com.tenura.app.ui.settings.UpiSheet
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** v3.6: the redesigned Settings sheets and the shared form kit (save bar, discard check, live previews). */
@RunWith(AndroidJUnit4::class)
class SettingsFormsUiTest {
    @get:Rule val compose = createComposeRule()

    private val saved = SettingsEntity(businessName = "Lakeview Rentals", address = "12, 9th Main, Jayanagar", phone = "9845012345")

    @Test fun businessSheetSavesOnlyAfterAChange() {
        var draft: BusinessProfile.Draft? = null
        compose.setContent { TenuraTheme(sceneMotion = false) { BusinessDetailsSheet(saved, {}) { draft = it } } }
        compose.onNodeWithTag("save_bar_status").assertTextContains("No changes yet")
        compose.onNodeWithTag("sheet_primary").assertIsNotEnabled()

        compose.onNodeWithTag("business_pin").performTextInput("560011")
        compose.onNodeWithTag("business_city").assertTextContains("Bengaluru")          // filled from the PIN
        compose.onNodeWithTag("preview_contact").assertTextContains("Bengaluru, Pin: 560011", substring = true)
        compose.onNodeWithTag("save_bar_status").assertTextContains("2 changes")
        compose.onNodeWithTag("sheet_primary").assertIsEnabled().performClick()
        assertEquals("Bengaluru", draft?.city)
        assertEquals("560011", draft?.pin)
    }

    @Test fun businessSheetOffersEmailFixAndBlocksSaveUntilFixed() {
        var draft: BusinessProfile.Draft? = null
        compose.setContent { TenuraTheme(sceneMotion = false) { BusinessDetailsSheet(saved, {}) { draft = it } } }
        compose.onNodeWithTag("business_email").performTextInput("ram@gmail")
        compose.onNodeWithTag("save_bar_status").assertTextContains("Fix 1 field to save")
        compose.onNodeWithTag("sheet_primary").assertIsNotEnabled()
        compose.onNodeWithTag("email_suggestion").performScrollTo().performClick()
        compose.onNodeWithTag("business_email").assertTextContains("ram@gmail.com")
        compose.onNodeWithTag("sheet_primary").assertIsEnabled().performClick()
        assertEquals("ram@gmail.com", draft?.email)
    }

    @Test fun closingWithUnsavedChangesAsksFirst() {
        var closed = false
        compose.setContent { TenuraTheme(sceneMotion = false) { BusinessDetailsSheet(saved, { closed = true }) {} } }
        compose.onNodeWithTag("business_name").performTextClearance()
        compose.onNodeWithTag("business_name").performTextInput("Shree Residency")
        compose.onNodeWithTag("save_bar_discard").performClick()
        compose.onNodeWithTag("discard_dialog").assertIsDisplayed()
        compose.onNodeWithTag("discard_keep").performClick()
        compose.waitForIdle()
        assertTrue("still open", !closed)
        compose.onNodeWithTag("business_name").assertTextContains("Shree Residency")
    }

    @Test fun upiHandleChipFinishesTheIdAndShowsTheQr() {
        var savedUpi: String? = null
        compose.setContent { TenuraTheme(sceneMotion = false) { UpiSheet("", "Lakeview Rentals", {}, { savedUpi = it }, {}) } }
        compose.onNodeWithTag("upi_input").performTextInput("ramkumar")
        compose.onNodeWithText("Add the part after @", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("handle_0").performClick()
        compose.onNodeWithTag("upi_input").assertTextContains("ramkumar@okhdfcbank")
        compose.onNodeWithText("Looks right · HDFC Bank via Google Pay").assertIsDisplayed()
        compose.onNodeWithTag("upi_qr_preview").assertIsDisplayed()
        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals("ramkumar@okhdfcbank", savedUpi)
    }

    @Test fun anUnknownUpiHandleWarnsButCanStillBeSaved() {
        var savedUpi: String? = null
        compose.setContent { TenuraTheme(sceneMotion = false) { UpiSheet("", "Lakeview Rentals", {}, { savedUpi = it }, {}) } }
        compose.onNodeWithTag("upi_input").performTextInput("ram@ok")
        compose.onNodeWithTag("upi_warning").assertTextContains("Did you mean @okhdfcbank", substring = true)
        compose.onNodeWithTag("upi_input_ok", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals("ram@ok", savedUpi)
        compose.onNodeWithTag("handle_0").performClick()
        compose.onNodeWithTag("upi_warning").assertDoesNotExist()
    }

    @Test fun lateFeeSheetShowsAWorkedExampleAndSteppers() {
        var result: List<Any>? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                LateFeeSheet(SettingsEntity(lateFeeEnabled = false), LateFeeType.FIXED, {}) { on, grace, type, value -> result = listOf(on, grace, type, value) }
            }
        }
        compose.onNodeWithTag("late_fee_switch").performClick()
        compose.onNodeWithTag("late_fee_example").assertIsDisplayed()
        compose.onNodeWithTag("grace_plus").performClick()
        compose.onNodeWithTag("grace_value").assertTextContains("6", substring = true)
        compose.onNodeWithTag("fee_quick_2").performClick()                            // ₹1,000
        compose.onNodeWithText("+₹1,000 if unpaid").assertIsDisplayed()
        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals(listOf(true, 6, LateFeeType.FIXED, "1000"), result)
    }

    @Test fun meterSheetShowsAnExampleBill() {
        compose.setContent { TenuraTheme(sceneMotion = false) { MeterRatesSheet(SettingsEntity(electricityRatePaise = 800), {}) { _, _ -> } } }
        compose.onNodeWithText("Example: 120 units × ₹8.00 = ₹960").assertExists()
    }

    @Test fun profileMeterCountsAndOpensTheMissingItem() {
        var opened: BusinessProfile.Item? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                ProfileMeter(BusinessProfile.completeness("Lakeview Rentals", "Jayanagar", "9845012345", "")) { opened = it }
            }
        }
        compose.onNodeWithText("Receipt profile · 3 of 4").assertIsDisplayed()
        compose.onNodeWithTag("profile_add_UPI").performClick()
        assertEquals(BusinessProfile.Item.UPI, opened)
    }

    @Test fun themePickerSelects() {
        var mode by mutableStateOf(ThemeMode.SYSTEM)
        compose.setContent { TenuraTheme(sceneMotion = false) { ThemePicker(mode) { mode = it } } }
        compose.onNodeWithTag("theme_2").performClick()
        assertEquals(ThemeMode.DARK, mode)
    }
}
