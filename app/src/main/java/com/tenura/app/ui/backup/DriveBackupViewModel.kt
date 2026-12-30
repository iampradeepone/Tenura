package com.tenura.app.ui.backup

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.TenuraApp
import com.tenura.app.data.RentException
import com.tenura.app.data.drive.DriveAuth
import com.tenura.app.data.drive.DriveException
import com.tenura.app.domain.RemoteBackup
import com.tenura.app.work.AutoBackupWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the Drive backup screens are doing right now. */
enum class DrivePhase { IDLE, CONNECTING, CHECKING, BACKING_UP, RESTORING }

data class DriveUiState(
    /** Google account the backups go to (also known on a new phone, thanks to Android's own backup). */
    val account: String? = null,
    val phase: DrivePhase = DrivePhase.IDLE,
    /** Backups found on Drive; null until checked. */
    val backups: List<RemoteBackup>? = null,
    val message: String? = null,
    /** Google's account picker / consent screen to show (the UI launches it and hands the result back). */
    val consent: PendingIntent? = null,
    /** Set after a successful restore: the app must restart to open the restored data. */
    val restored: Boolean = false,
    /** This build's package and signing SHA-1, shown when Google rejects the sign-in setup so it can be fixed. */
    val setupHelp: String? = null,
) {
    val busy: Boolean get() = phase != DrivePhase.IDLE
}

/**
 * Shared by Settings › Automatic backup and the "Restore from Google Drive" card on a fresh install.
 * Each action first gets permission for the app's Drive folder: silently when already granted, otherwise through
 * Google's own consent screen ([DriveUiState.consent]), after which the action carries on by itself.
 */
class DriveBackupViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as TenuraApp).container
    private val _state = MutableStateFlow(DriveUiState(account = container.driveLink.account.value))
    val state: StateFlow<DriveUiState> = _state.asStateFlow()

    private sealed interface Action {
        data object Connect : Action
        data object Check : Action
        data object BackUp : Action
        data class Restore(val backup: RemoteBackup) : Action
    }
    private var pending: Action? = null

    /** Link a Google account and turn on nightly verified backups (first backup runs right away). */
    fun connect(chooseAccount: Boolean = false) = run(Action.Connect, if (chooseAccount) null else _state.value.account)
    fun check() = run(Action.Check)
    fun backUpNow() = run(Action.BackUp)
    fun restore(backup: RemoteBackup) = run(Action.Restore(backup))

    /** Looks for backups without showing any Google screen; does nothing if permission is needed first. */
    fun checkQuietly() {
        val account = _state.value.account ?: return
        viewModelScope.launch {
            val token = runCatching { DriveAuth.authorize(getApplication(), account) }.getOrNull()
                ?.takeIf { !it.hasResolution() }?.accessToken ?: return@launch
            perform(Action.Check, token)
        }
    }

    /** Result of Google's consent screen. */
    fun onConsentResult(resultCode: Int, data: Intent?) {
        _state.update { it.copy(consent = null) }
        val action = pending ?: return
        pending = null
        viewModelScope.launch {
            val read = runCatching { DriveAuth.fromIntent(getApplication(), data) }
            val token = read.getOrNull()?.accessToken
            if (token == null) {
                val error = read.exceptionOrNull()
                android.util.Log.w("TenuraDrive", "Consent result $resultCode, status ${DriveAuth.statusCode(error)}", error)
                fail(DriveAuth.failureMessage(resultCode, error), DriveAuth.isSetupProblem(resultCode, error))
                return@launch
            }
            perform(action, token)
        }
    }

    private fun fail(message: String, setupProblem: Boolean) = _state.update {
        it.copy(
            phase = DrivePhase.IDLE, message = message,
            setupHelp = if (setupProblem) DriveAuth.setupDetails(getApplication()) else null,
        )
    }

    fun clearMessage() = _state.update { it.copy(message = null, setupHelp = null) }

    private fun run(action: Action, account: String? = _state.value.account) {
        if (_state.value.busy) return
        _state.update { it.copy(phase = DrivePhase.CONNECTING, message = null, setupHelp = null) }
        viewModelScope.launch {
            try {
                val result = DriveAuth.authorize(getApplication(), account)
                val token = result.accessToken
                if (result.hasResolution() || token == null) {
                    pending = action
                    _state.update { it.copy(consent = result.pendingIntent) }
                    if (result.pendingIntent == null) _state.update { it.copy(phase = DrivePhase.IDLE, message = "Google sign-in isn't available on this phone") }
                    return@launch
                }
                perform(action, token)
            } catch (e: Exception) {
                android.util.Log.w("TenuraDrive", "Authorize failed, status ${DriveAuth.statusCode(e)}", e)
                if (DriveAuth.statusCode(e) != null) fail(DriveAuth.failureMessage(android.app.Activity.RESULT_OK, e), DriveAuth.isSetupProblem(android.app.Activity.RESULT_OK, e))
                else fail("Couldn't reach Google: " + (e.message ?: e.javaClass.simpleName), false)
            }
        }
    }

    private suspend fun perform(action: Action, token: String) {
        val drive = container.driveBackup
        val prefs = container.autoBackup
        try {
            container.driveLink.markConnected()
            com.tenura.app.work.Notifier.clearBackupProblem(getApplication())
            // Remember which account holds the backups (and carry it to a new phone).
            if (_state.value.account == null || action == Action.Connect) {
                val email = drive.accountEmail(token)
                container.driveLink.setAccount(email)
                _state.update { it.copy(account = email) }
            }
            when (action) {
                Action.Connect -> {
                    prefs.useDrive()
                    AutoBackupWorker.sync(getApplication(), true)
                    _state.update { it.copy(phase = DrivePhase.BACKING_UP) }
                    val stored = drive.backUp(token)
                    prefs.recordVerified(stored.sizeBytes)
                    _state.update { it.copy(phase = DrivePhase.IDLE, backups = drive.list(token), message = "Backed up to Google Drive and verified") }
                }
                Action.Check -> {
                    _state.update { it.copy(phase = DrivePhase.CHECKING) }
                    val list = drive.list(token)
                    _state.update { it.copy(phase = DrivePhase.IDLE, backups = list) }
                }
                Action.BackUp -> {
                    _state.update { it.copy(phase = DrivePhase.BACKING_UP) }
                    val stored = drive.backUp(token)
                    prefs.recordVerified(stored.sizeBytes)
                    _state.update { it.copy(phase = DrivePhase.IDLE, backups = drive.list(token), message = "Backed up and verified on Google Drive") }
                }
                is Action.Restore -> {
                    _state.update { it.copy(phase = DrivePhase.RESTORING) }
                    drive.restore(token, action.backup)
                    // Keep backing up to the same account on this phone.
                    prefs.useDrive()
                    AutoBackupWorker.sync(getApplication(), true)
                    _state.update { it.copy(phase = DrivePhase.IDLE, restored = true) }
                }
            }
        } catch (e: Exception) {
            val msg = (e as? DriveException)?.message ?: (e as? RentException)?.message ?: "Something went wrong (${e.javaClass.simpleName})"
            if (action == Action.BackUp || action == Action.Connect) prefs.recordFailure(msg)
            _state.update { it.copy(phase = DrivePhase.IDLE, message = msg) }
        }
    }
}
