package com.tenura.app.data.drive

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Google account that holds the Drive backups. Stored in its own small preferences file which Android's
 * device backup carries to a new phone — so after a fresh install the app already knows where to look and can
 * offer "Restore from Google Drive" straight away, like WhatsApp.
 */
class DriveLinkPrefs(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val _account = MutableStateFlow(prefs.getString("account", null))
    val account: StateFlow<String?> = _account.asStateFlow()

    private val _needsReconnect = MutableStateFlow(prefs.getBoolean("needsReconnect", false))
    /** True once Google has withdrawn Drive permission; cleared as soon as it's granted again. */
    val needsReconnect: StateFlow<Boolean> = _needsReconnect.asStateFlow()

    private val _snoozedUntil = MutableStateFlow(prefs.getLong("reconnectSnoozedUntil", 0L))
    val snoozedUntil: StateFlow<Long> = _snoozedUntil.asStateFlow()

    val lastCheck: Long get() = prefs.getLong("lastPermissionCheck", 0L)

    /** Google needs the owner to confirm access again (found by the nightly run or the check on opening). */
    fun markNeedsReconnect() {
        if (!_needsReconnect.value) prefs.edit().putBoolean("needsReconnect", true).putLong("needsReconnectSince", System.currentTimeMillis()).apply()
        _needsReconnect.value = true
    }

    /** Permission is in place again. */
    fun markConnected() {
        prefs.edit().remove("needsReconnect").remove("needsReconnectSince").remove("reconnectSnoozedUntil").apply()
        _needsReconnect.value = false
        _snoozedUntil.value = 0L
    }

    /** "Later": don't ask again for [until]. */
    fun snoozeUntil(until: Long) {
        prefs.edit().putLong("reconnectSnoozedUntil", until).apply()
        _snoozedUntil.value = until
    }

    fun recordCheck(at: Long = System.currentTimeMillis()) = prefs.edit().putLong("lastPermissionCheck", at).apply()

    fun setAccount(email: String?) {
        prefs.edit().apply { if (email.isNullOrBlank()) remove("account") else putString("account", email) }.apply()
        _account.value = email?.takeIf { it.isNotBlank() }
    }

    companion object {
        const val FILE = "drive_link"
    }
}
