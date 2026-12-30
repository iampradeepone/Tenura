package com.tenura.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Privacy settings that must apply from the very first frame (before the database opens), so they live in
 * SharedPreferences like the theme.
 */
class SecurityPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    private val _blockScreenshots = MutableStateFlow(prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, false))

    /**
     * When on, Android blocks screenshots and screen recording of the app and shows a blank card for it in
     * Recent apps — tenant phone numbers, ID numbers and amounts stay private.
     */
    val blockScreenshots: StateFlow<Boolean> = _blockScreenshots.asStateFlow()

    fun setBlockScreenshots(on: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, on).apply()
        _blockScreenshots.value = on
    }

    private companion object {
        const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
    }
}
