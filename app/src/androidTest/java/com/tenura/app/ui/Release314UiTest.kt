package com.tenura.app.ui

import androidx.compose.ui.test.assertTextContains
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.data.PaymentEntity
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Reports
import com.tenura.app.ui.backup.DriveRestoreCard
import com.tenura.app.ui.backup.DriveUiState
import com.tenura.app.ui.components.SheetHostLayer
import com.tenura.app.ui.finance.PaymentHistoryContent
import com.tenura.app.ui.ledger.TenantTilesGrid
import com.tenura.app.ui.payment.PaymentWarning
import com.tenura.app.ui.payment.QuickPaySheet
import com.tenura.app.ui.payment.QuickPayTarget
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Release314UiTest {
    @get:Rule val compose = createComposeRule()
    private val portfolio = TestFixtures.portfolio()

    @Test fun paymentHistorySearchFiltersAndOpensTheMatchingReceipt() {
        val first = Reports.payments(portfolio).single().copy(reference = "BANK123")
        val second = first.copy(paymentId = 2, receiptNo = "RCPT/2026/0002", tenant = "Asha", reference = "UPI456", reversed = true)
        var opened: Long? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                SheetHostLayer { PaymentHistoryContent(listOf(first, second), portfolio.properties, {}, { opened = it }) }
            }
        }
        compose.onNodeWithTag("payment_history_search").performTextInput("bank123")
        compose.onNodeWithTag("history_payment_2").assertDoesNotExist()
        compose.onNodeWithTag("history_payment_1").performClick()
        assertEquals(1L, opened)
        compose.onNodeWithTag("payment_history_search_clear").performClick()
        compose.onNodeWithTag("payment_history_filters").performClick()
        compose.onNodeWithTag("filter_status_reversed").performClick()
        compose.onNodeWithTag("sheet_primary").assertTextContains("Show 1 payment").performClick()
        compose.onNodeWithTag("filter_chip_status").assertIsDisplayed()      // the active filter shows as a removable chip
        compose.onNodeWithTag("history_payment_1").assertDoesNotExist()
        compose.onNodeWithTag("history_payment_2").assertIsDisplayed()
        compose.onNodeWithTag("history_payment_2").performClick()
        assertEquals(2L, opened)
    }

    @Test fun duplicateWarningShowsReceiptAndReturnsToQuickPayOnCancel() {
        val original = PaymentEntity(99, 1, 1850000, TestFixtures.today.toEpochDay(), PaymentMode.UPI.name,
            reference = "UTR123", forPeriod = null, receiptNo = "RCPT/2026/0099")
        val target = checkNotNull(QuickPayTarget.of(portfolio.leases.getValue(1), TestFixtures.today))
        var confirmed = 0
        var warning by mutableStateOf<PaymentWarning?>(null)
        fun ask() {
            warning = PaymentWarning(original) { confirmed++; warning = null }
        }
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                SheetHostLayer {
                    QuickPaySheet(target, false, null, {}, {}, warning, { warning = null }) { _, _, _, _ -> ask() }
                }
            }
        }
        compose.runOnIdle { ask() }
        compose.onNodeWithText("Receipt RCPT/2026/0099", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Go back").performClick()
        compose.onNodeWithTag("quick_amount").assertIsDisplayed()
        assertEquals(0, confirmed)
        compose.runOnIdle { ask() }
        compose.onNodeWithText("Record anyway").performClick()
        assertEquals(1, confirmed)
    }

    @Test fun tenantTilesExposePaymentAndRenewalActions() {
        val existing = portfolio.leases.getValue(1)
        val ending = existing.copy(lease = existing.lease.copy(endDate = TestFixtures.today.plusDays(7)))
        var paid = false
        var renewed = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                TenantTilesGrid(ending, ending.lease.monthlyTotal, false, {}, { paid = true }, { renewed = true },
                    lastReminded = null, today = TestFixtures.today)
            }
        }
        compose.onNodeWithTag("ledger_record_payment").performClick()
        compose.onNodeWithTag("agreement_renew").performClick()
        assertTrue(paid)
        assertTrue(renewed)
    }

    @Test fun firstRunOffersDriveAndLocalRecovery() {
        var local = false
        var drive = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DriveRestoreCard(DriveUiState(), { drive = true }, {}, onRestoreFile = { local = true })
            }
        }
        compose.onNodeWithTag("restore_local_file").performClick()
        compose.onNodeWithTag("find_backup").performClick()
        assertTrue(local)
        assertTrue(drive)
    }
}
