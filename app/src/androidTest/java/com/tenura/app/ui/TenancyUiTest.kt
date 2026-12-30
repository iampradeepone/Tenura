package com.tenura.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.data.WhatsAppApp
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.ReminderSettings
import com.tenura.app.domain.ReminderStyle
import com.tenura.app.domain.TenancyType
import com.tenura.app.ui.lease.AddLeaseForm
import com.tenura.app.ui.lease.AddLeaseUiState
import com.tenura.app.ui.lease.EditTenancyForm
import com.tenura.app.ui.lease.EditTenancyUiState
import com.tenura.app.ui.lease.EditTenancyViewModel
import com.tenura.app.ui.settings.ReminderSettingsSection
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/** Rental vs lease on "Add tenant", the full "Edit tenant" screen, and Settings › Reminders. */
@RunWith(AndroidJUnit4::class)
class TenancyUiTest {
    @get:Rule val compose = createComposeRule()
    private val portfolio = TestFixtures.portfolio()

    @Test fun leaseHidesRentAndAsksForTheLeaseAmount() {
        var form = LeaseForm(unitId = 12, startDate = TestFixtures.today)
        var picked: TenancyType? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                AddLeaseForm(
                    AddLeaseUiState(loading = false, form = form.copy(type = TenancyType.LEASE), vacantUnits = portfolio.units.filter { it.lease == null }, hasAnyUnits = true),
                    {}, {}, onChange = { c -> form = c(form) }, onStartDate = {}, onSave = {}, onType = { picked = it },
                )
            }
        }
        compose.onNodeWithTag("type_explainer").assertTextContains("refunded in full", substring = true)
        compose.onNodeWithTag("lease_amount").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("rent_input").assertDoesNotExist()
        compose.onNodeWithTag("escalation_500").assertDoesNotExist()
        compose.onNodeWithTag("type_RENTAL").performScrollTo().performClick()
        assertEquals(TenancyType.RENTAL, picked)
    }

    @Test fun parkingAndMoreDetailsOpenOnDemand() {
        var form = LeaseForm(unitId = 12, startDate = TestFixtures.today)
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                AddLeaseForm(
                    AddLeaseUiState(loading = false, form = form, vacantUnits = portfolio.units.filter { it.lease == null }, hasAnyUnits = true),
                    {}, {}, onChange = { c -> form = c(form) }, onStartDate = {}, onSave = {},
                )
            }
        }
        compose.onNodeWithTag("parking_charge").assertDoesNotExist()
        compose.onNodeWithTag("parking_switch").performScrollTo().performClick()
        compose.onNodeWithTag("add_vehicle").performScrollTo().performClick()
        assertEquals(1, form.vehicles.size)
        compose.onNodeWithTag("more_details_switch").performScrollTo().performClick()
        compose.onNodeWithTag("emergency_name").performScrollTo().assertIsDisplayed()
    }

    private fun editState(): EditTenancyUiState {
        val lease = portfolio.leases.getValue(1)
        val month = YearMonth.from(TestFixtures.today)
        return EditTenancyUiState(loading = false, lease = lease, form = EditTenancyViewModel.formFrom(lease, month),
            billedRentNow = lease.lease.rentFor(month), thisMonth = month)
    }

    @Test fun editScreenShowsEverythingAndExplainsWhenRentChanges() {
        var state = editState()
        var saved = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                EditTenancyForm(state, {}, onChange = { c -> state = state.copy(form = c(state.form)) }, onSave = { saved = true })
            }
        }
        compose.onNodeWithTag("edit_name").assertTextContains("Ramesh Kumar")
        compose.onNodeWithTag("edit_deposit").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("edit_rent").performScrollTo().performTextReplacement("99999")
        assertEquals("99999", state.form.rent)
        compose.onNodeWithTag("save_tenancy").performClick()
        assertTrue(saved)
    }

    @Test fun reminderSettingsPreviewTheRealMessage() {
        var settings by mutableStateOf(ReminderSettings(style = ReminderStyle.FIRM))
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                Column {
                    ReminderSettingsSection(settings, { settings = it }, "Lakeview Rentals", "owner@upi",
                        installed = listOf(WhatsAppApp.WHATSAPP), app = WhatsAppApp.ASK, onApp = {})
                }
            }
        }
        compose.onNodeWithTag("reminder_preview_6").assertTextContains("days overdue", substring = true)
        compose.onNodeWithText("WhatsApp").assertExists()
        compose.onNodeWithTag("style_0").performClick()
        assertEquals(ReminderStyle.AUTO, settings.style)
        compose.onNodeWithTag("include_upi_switch").performClick()
        assertEquals(false, settings.includeUpi)
    }

    @Test fun reminderAppChoiceOnlyWhenBothAreInstalled() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                Column {
                    ReminderSettingsSection(ReminderSettings(style = ReminderStyle.AUTO), {}, "S", "", installed = listOf(WhatsAppApp.WHATSAPP, WhatsAppApp.BUSINESS),
                        app = WhatsAppApp.ASK, onApp = {})
                }
            }
        }
        compose.onNodeWithTag("wa_2").assertExists()
        compose.onNodeWithTag("wa_status").assertDoesNotExist()
        compose.onNodeWithText("Up to 15 days late").assertExists()      // Auto shows both wordings
    }
}
