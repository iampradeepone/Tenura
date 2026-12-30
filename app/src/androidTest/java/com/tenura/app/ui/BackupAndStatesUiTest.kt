package com.tenura.app.ui

import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.tenura.app.domain.BackupSummary
import com.tenura.app.ui.settings.BackupSection
import com.tenura.app.ui.settings.DriveCardState
import com.tenura.app.ui.settings.FileCardState
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.data.AutoBackupState
import com.tenura.app.data.BackupTarget
import com.tenura.app.domain.RemoteBackup
import com.tenura.app.domain.SetupChecklist
import com.tenura.app.ui.backup.DriveBackupPanel
import com.tenura.app.ui.backup.DrivePhase
import com.tenura.app.ui.backup.DriveRestoreCard
import com.tenura.app.ui.backup.DriveUiState
import com.tenura.app.ui.backup.backupStatus
import com.tenura.app.ui.dashboard.SetupCard
import com.tenura.app.ui.payment.PaymentFormActions
import com.tenura.app.ui.payment.PaymentUiState
import com.tenura.app.ui.payment.RecordPaymentForm
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** v3.5: verified Google Drive backup, restore on a new phone, and the fresh / empty / active states. */
@RunWith(AndroidJUnit4::class)
class BackupAndStatesUiTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_764_460_800_000L // 30 Nov 2025
    private val backup = RemoteBackup("id1", "tenura-backup-2026-11-30-0205.zip", 2_400_000, now, "abc", device = "Pixel 8", tenants = 6)

    // ------------------------------------------------------------ status labels: the honest answer

    @Test fun statusSaysVerifiedOnlyForDriveChecksums() {
        val verified = backupStatus(AutoBackupState(enabled = true, target = BackupTarget.DRIVE, lastVerified = now, enabledAt = now, lastSizeBytes = 2_400_000), "me@gmail.com", now)
        assertEquals("Backed up to Google Drive · verified", verified.title)
        assertTrue(verified.good)

        val file = backupStatus(AutoBackupState(enabled = true, target = BackupTarget.FILE, uri = "content://x", lastSuccess = now), null, now)
        assertEquals("Saved to a file · upload not confirmed", file.title)
        assertFalse(file.good)

        val failed = backupStatus(AutoBackupState(enabled = true, lastError = "Google Drive is full"), "me@gmail.com", now)
        assertEquals("Last backup failed", failed.title)

        assertEquals("Not connected", backupStatus(AutoBackupState(enabled = true), null, now).title)
        assertEquals("Automatic backup is off", backupStatus(AutoBackupState(), "me@gmail.com", now).title)
    }

    // ------------------------------------------------------------ settings panel

    @Test fun backupSectionFirstTimeOffersDriveAndAFile() {
        var connected = false
        var nightlyFile: Boolean? = null
        var saved = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) { BackupSection(
                    line = BackupSummary.line(BackupSummary.Nightly.OFF, false, false, null, null, null),
                    drive = DriveCardState(null, false, false, false, false, null, null, null, null),
                    file = FileCardState("2.0 MB", false, false, "", null, false, false),
                    onConnect = { connected = true }, onChangeAccount = {}, onDriveNightly = {}, onBackUpNow = {}, onOpenBackups = {},
                    onSaveFile = { saved = true }, onFileNightly = { nightlyFile = it }, onRestoreFile = {},
                ) }
            }
        }
        compose.onNodeWithTag("backup_status_title", useUnmergedTree = true).assertTextContains("No backup yet")
        compose.onAllNodesWithText("Connect Google Drive").assertCountEquals(1)
        compose.onNodeWithTag("drive_pill").assertTextContains("Not connected")
        val connect = compose.onNodeWithTag("backup_connect").assertIsDisplayed()
        val file = compose.onNodeWithTag("file_card")
        assertTrue(file.fetchSemanticsNode().boundsInRoot.top >= connect.fetchSemanticsNode().boundsInRoot.bottom)
        connect.performClick()
        compose.onNodeWithTag("row_save_file").performScrollTo().performClick()
        compose.onNodeWithTag("backup_to_file").performScrollTo().performClick()
        assertTrue(connected)
        assertTrue(saved)
        assertEquals(true, nightlyFile)
    }

    @Test fun pausedDriveCardOffersReconnectAndTheFileCardSaysWhereNightlyGoes() {
        var backedUp = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) { BackupSection(
                    line = BackupSummary.line(BackupSummary.Nightly.DRIVE, true, true, now, null, null),
                    drive = DriveCardState("me@gmail.com", true, false, true, false, null, 3, null, null),
                    file = FileCardState("2.0 MB", false, true, "", null, false, false),
                    onConnect = {}, onChangeAccount = {}, onDriveNightly = {}, onBackUpNow = { backedUp = true }, onOpenBackups = {},
                    onSaveFile = {}, onFileNightly = {}, onRestoreFile = {},
                ) }
            }
        }
        compose.onNodeWithTag("backup_status_title", useUnmergedTree = true).assertTextContains("paused", substring = true)
        compose.onNodeWithTag("drive_pill").assertTextContains("Paused")
        compose.onNodeWithTag("drive_account").assertTextContains("me@gmail.com")
        compose.onNodeWithTag("backup_open").assertTextContains("Backups (3)")
        compose.onNodeWithTag("backup_now").assertTextContains("Reconnect").performClick()
        assertTrue(backedUp)
        compose.onNodeWithText("Off · nightly backup goes to Google Drive").assertExists()
    }

    @Test fun panelListsBackupsOnDriveAndConfirmsRestore() {
        var restored: RemoteBackup? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DriveBackupPanel(
                    AutoBackupState(enabled = true, lastVerified = now, enabledAt = now),
                    DriveUiState(account = "me@gmail.com", backups = listOf(backup)),
                    {}, {}, {}, {}, { restored = it },
                )
            }
        }
        compose.onNodeWithTag("drive_account").assertTextContains("me@gmail.com")
        compose.onNodeWithText("Connect Google Drive").assertDoesNotExist()
        compose.onNodeWithText("On Google Drive (1)").assertIsDisplayed()
        compose.onNodeWithTag("restore_0").performClick()
        compose.onNodeWithText("Restore this backup?").assertIsDisplayed()
        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals("id1", restored?.id)
    }

    @Test fun panelShowsProgressWhileUploading() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DriveBackupPanel(AutoBackupState(enabled = true), DriveUiState(account = "me@gmail.com", phase = DrivePhase.BACKING_UP), {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Uploading and verifying…").assertIsDisplayed()
    }

    // ------------------------------------------------------------ new phone

    @Test fun restoreCardFindsThenRestoresTheLatestBackup() {
        var found = false
        compose.setContent { TenuraTheme(sceneMotion = false) { DriveRestoreCard(DriveUiState(), { found = true }, {}) } }
        compose.onNodeWithText("Moving from another phone?").assertIsDisplayed()
        compose.onNodeWithTag("find_backup").performClick()
        assertTrue(found)
    }

    @Test fun restoreCardShowsFoundBackup() {
        var restored: RemoteBackup? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) { DriveRestoreCard(DriveUiState(account = "me@gmail.com", backups = listOf(backup)), {}, { restored = it }) }
        }
        compose.onNodeWithText("Backup found").assertIsDisplayed()
        compose.onNodeWithTag("found_backup").assertTextContains("6 tenants", substring = true)
        compose.onNodeWithTag("restore_latest").performClick()
        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals("id1", restored?.id)
    }

    @Test fun restoreCardOffersAnotherAccountWhenNothingFound() {
        var choose: Boolean? = null
        compose.setContent { TenuraTheme(sceneMotion = false) { DriveRestoreCard(DriveUiState(account = "me@gmail.com", backups = emptyList()), { choose = it }, {}) } }
        compose.onNodeWithTag("try_other_account").performClick()
        assertEquals(true, choose)
    }

    // ------------------------------------------------------------ fresh / empty states

    @Test fun setupCardTicksDoneStepsAndOpensPendingOnes() {
        var opened: SetupChecklist.Step? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                SetupCard(SetupChecklist.Input(hasProperty = true, hasTenant = true, hasDetails = false, hasUpi = false, backupOn = false), { opened = it }, {})
            }
        }
        compose.onNodeWithText("2 of 5 done").assertIsDisplayed()
        compose.onNodeWithTag("setup_BACKUP").performClick()
        assertEquals(SetupChecklist.Step.BACKUP, opened)
    }

    @Test fun recordPaymentWithNoTenantsPointsToAddTenant() {
        var add = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) { RecordPaymentForm(PaymentUiState(loading = false), onBack = {}, actions = PaymentFormActions(), onAddTenant = { add = true }) }
        }
        compose.onNodeWithTag("payment_empty").assertIsDisplayed()
        compose.onNodeWithText("Add tenant").performClick()
        assertTrue(add)
    }
}
