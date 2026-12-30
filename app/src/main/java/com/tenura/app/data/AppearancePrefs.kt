package com.tenura.app.data

import android.content.Context
import com.tenura.app.domain.Appearance
import com.tenura.app.domain.DisplaySize
import com.tenura.app.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Theme and display size, stored in SharedPreferences so they're available instantly at launch
 * (before the database opens) and survive backups/restores of rent data unchanged.
 */
class AppearancePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        Appearance(
            theme = ThemeMode.fromName(prefs.getString(KEY_THEME, null)),
            size = DisplaySize.fromName(prefs.getString(KEY_SIZE, null)),
        )
    )
    val state: StateFlow<Appearance> = _state.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _state.update { it.copy(theme = mode) }
    }

    fun setSize(size: DisplaySize) {
        prefs.edit().putString(KEY_SIZE, size.name).apply()
        _state.update { it.copy(size = size) }
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_SIZE = "display_size"
    }
}
