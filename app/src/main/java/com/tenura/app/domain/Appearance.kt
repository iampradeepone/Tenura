package com.tenura.app.domain

enum class ThemeMode(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark");

    /** Resolves to dark or light, following the phone when set to System. */
    fun isDark(systemIsDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemIsDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        /** Light until the owner picks something else. */
        val STARTING = LIGHT

        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: STARTING
    }
}

/** How big everything is drawn. Scales layout and text together, like Android's own "Display size". */
enum class DisplaySize(val label: String, val scale: Float, val description: String) {
    // Names are stored in settings, so they stay as they are; the labels say what each one is today.
    DEFAULT("100%", 1.0f, "Larger"),
    COMPACT("90%", 0.9f, "Default"),
    DENSE("85%", 0.85f, "Most compact");

    companion object {
        /** 90% until the owner picks something else: fits more on screen while staying easy to read. */
        val STARTING = COMPACT

        fun fromName(name: String?): DisplaySize = entries.firstOrNull { it.name == name } ?: STARTING
    }
}

data class Appearance(val theme: ThemeMode = ThemeMode.STARTING, val size: DisplaySize = DisplaySize.STARTING)
