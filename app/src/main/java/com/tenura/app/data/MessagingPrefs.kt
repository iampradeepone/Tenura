package com.tenura.app.data

import android.content.Context
import com.tenura.app.domain.ReminderSettings
import com.tenura.app.domain.ReminderStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which WhatsApp opens for reminders. With both installed, picking one skips the "Open with" question on every tenant.
 * [title] and [caption] are the two short lines on the Settings choice, so every choice is the same size.
 */
enum class WhatsAppApp(val label: String, val packageName: String?, val title: String, val caption: String) {
    ASK("Ask each time", null, "Ask", "each time"),
    WHATSAPP("WhatsApp", "com.whatsapp", "WhatsApp", "personal"),
    BUSINESS("WhatsApp Business", "com.whatsapp.w4b", "WhatsApp", "Business"),
}

class MessagingPrefs(private val context: Context) {
    private val prefs = context.getSharedPreferences("messaging", Context.MODE_PRIVATE)
    // This tracks a permission decision on this installation, so it should stay off device backups.
    private val permissionPrefs = context.getSharedPreferences("notification_permission", Context.MODE_PRIVATE)
    private val _app = MutableStateFlow(WhatsAppApp.entries.firstOrNull { it.name == prefs.getString("app", null) } ?: WhatsAppApp.ASK)
    val app: StateFlow<WhatsAppApp> = _app.asStateFlow()

    private val _reminders = MutableStateFlow(
        ReminderSettings(
            style = ReminderStyle.fromName(prefs.getString("style", null)),
            includeUpi = prefs.getBoolean("include_upi", true),
            notifyOverdue = prefs.getBoolean("notify_overdue", true),
        )
    )
    /** Message style, UPI line and the daily overdue alert. */
    val reminders: StateFlow<ReminderSettings> = _reminders.asStateFlow()

    fun markNotificationPermissionAsked(): Boolean {
        val key = "asked"
        if (permissionPrefs.getBoolean(key, false)) return false
        permissionPrefs.edit().putBoolean(key, true).apply()
        return true
    }

    fun setReminders(value: ReminderSettings) {
        prefs.edit()
            .putString("style", value.style.name)
            .putBoolean("include_upi", value.includeUpi)
            .putBoolean("notify_overdue", value.notifyOverdue)
            .apply()
        _reminders.value = value
    }

    fun setApp(app: WhatsAppApp) {
        prefs.edit().putString("app", app.name).apply()
        _app.value = app
    }

    /** WhatsApp apps installed on this phone. */
    fun installed(): List<WhatsAppApp> = WhatsAppApp.entries.filter { it.packageName != null && isInstalled(it.packageName) }

    /** Package to open, or null to let Android ask (or if the chosen app was uninstalled). */
    fun packageToUse(): String? = _app.value.packageName?.takeIf { isInstalled(it) }

    private fun isInstalled(pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, 0); true
    }.getOrDefault(false)
}
