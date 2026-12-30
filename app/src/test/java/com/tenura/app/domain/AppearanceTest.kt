package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {

    @Test fun themeModeFollowsSystemOnlyWhenAsked() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemIsDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemIsDark = false))
        assertTrue(ThemeMode.DARK.isDark(systemIsDark = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemIsDark = true))
    }

    @Test fun displaySizesAreTheThreeRequested() {
        assertEquals(listOf("100%", "90%", "85%"), DisplaySize.entries.map { it.label })
        assertEquals(listOf(1.0f, 0.9f, 0.85f), DisplaySize.entries.map { it.scale })
    }

    @Test fun unknownOrMissingSavedValuesFallBackToDefaults() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName(null))          // light by default
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName("PURPLE"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromName("DARK"))
        assertEquals(DisplaySize.COMPACT, DisplaySize.fromName(null))    // 90% by default
        assertEquals(DisplaySize.DENSE, DisplaySize.fromName("DENSE"))
        assertEquals(Appearance(ThemeMode.LIGHT, DisplaySize.COMPACT), Appearance())
    }
}
