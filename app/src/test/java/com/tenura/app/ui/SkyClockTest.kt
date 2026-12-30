package com.tenura.app.ui

import androidx.compose.ui.graphics.luminance
import com.tenura.app.ui.components.heroSkyColors
import com.tenura.app.ui.components.heroSkyForPhase
import com.tenura.app.ui.components.heroStatusBarColor
import com.tenura.app.ui.dashboard.SkyClock
import com.tenura.app.ui.theme.DarkPalette
import com.tenura.app.ui.theme.LightPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** Timing of the Home skyline loop (no device needed). */
class SkyClockTest {

    @Test fun loopStartsAtTheRealTimeOfDay() {
        assertEquals(0f, SkyClock.phaseFromClock(LocalTime.of(6, 0)), 0.001f)
        assertEquals(SkyClock.SUNSET / 2, SkyClock.phaseFromClock(LocalTime.of(12, 0)), 0.001f)
        assertEquals(SkyClock.SUNSET, SkyClock.phaseFromClock(LocalTime.of(18, 0)), 0.001f)
        val midnight = SkyClock.phaseFromClock(LocalTime.MIDNIGHT)
        assertEquals(SkyClock.SUNSET + (1 - SkyClock.SUNSET) / 2, midnight, 0.001f)
        assertTrue(SkyClock.phaseFromClock(LocalTime.of(5, 59)) < 1f)
    }

    @Test fun sunIsUpByDayAndDownAtNight() {
        assertEquals(1f, SkyClock.sunElevation(SkyClock.SUNSET / 2), 0.001f)
        assertTrue(SkyClock.sunElevation(0.8f) < 0f)
        assertTrue(SkyClock.nightness(SkyClock.SUNSET / 2) < 0.01f)
        assertTrue(SkyClock.nightness(0.8f) > 0.99f)
        assertTrue(SkyClock.golden(0.01f) > 0.8f)       // sunrise glow
        assertEquals(0f, SkyClock.golden(0.27f), 0.001f) // none at noon
    }

    @Test fun skyColoursJoinUpSeamlessly() {
        assertEquals(SkyClock.sky(0f), SkyClock.sky(1f))
        assertEquals(SkyClock.sky(0.2f), SkyClock.sky(1.2f))
    }

    @Test fun homeAndMoneyStatusSkiesKeepWhiteIconsReadableThroughoutTheDay() {
        for (minute in 0 until 24 * 60) {
            val time = LocalTime.of(minute / 60, minute % 60)
            val phase = SkyClock.phaseFromClock(time)
            val homeSky = SkyClock.sky(phase).first
            assertTrue("Home sky contrast at $time", 1.05 / (homeSky.luminance() + 0.05) >= 4.5)
            val skyTops = listOf(
                homeSky,
                heroSkyForPhase(phase, LightPalette.teal, LightPalette.tealDeep).top,
                heroSkyForPhase(phase, DarkPalette.teal, DarkPalette.tealDeep).top,
            )
            skyTops.forEach { skyTop ->
                val contrast = 1.05 / (heroStatusBarColor(skyTop).luminance() + 0.05)
                assertTrue("Status-bar contrast at $time was $contrast", contrast >= 4.5)
            }
        }
    }

    @Test fun darkThemeSkyIsCalmerAndKeepsWhiteTextReadable() {
        for (hour in 0 until 24) {
            val phase = SkyClock.phaseFromClock(LocalTime.of(hour, 0))
            val (lightTop, lightBottom) = heroSkyColors(phase, dark = false)
            val (darkTop, darkBottom) = heroSkyColors(phase, dark = true)
            assertEquals(SkyClock.sky(phase), lightTop to lightBottom)
            assertTrue("Dark sky top at $hour:00 is dimmer", darkTop.luminance() <= lightTop.luminance())
            assertTrue("Dark horizon at $hour:00 is dimmer", darkBottom.luminance() <= lightBottom.luminance())
            assertTrue("White on the dark sky at $hour:00", 1.05 / (heroStatusBarColor(darkTop).luminance() + 0.05) >= 4.5)
        }
    }
}
