package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeStoryTest {
    private val s = WelcomeStory

    @Test fun stagesClampAndScale() {
        assertEquals(0f, s.stage(0.1f, 0.2f, 0.4f), 0f)
        assertEquals(0.5f, s.stage(0.3f, 0.2f, 0.4f), 1e-5f)
        assertEquals(1f, s.stage(0.9f, 0.2f, 0.4f), 0f)
    }

    @Test fun easingsStartAtZeroAndEndAtOne() {
        assertEquals(0f, s.easeOut(0f), 1e-5f); assertEquals(1f, s.easeOut(1f), 1e-5f)
        assertEquals(0f, s.easeOutBack(0f), 1e-5f); assertEquals(1f, s.easeOutBack(1f), 1e-5f)
        assertTrue("pops past 1 before settling", (1..9).any { s.easeOutBack(it / 10f) > 1f })
    }

    @Test fun wordsRiseOneAfterAnotherAndAllFinish() {
        assertTrue(s.word(0.2f, 0, 5) > s.word(0.2f, 4, 5))
        (0 until 5).forEach { assertEquals(1f, s.word(1f, it, 5), 0f) }
        assertEquals(0f, s.word(0f, 0, 5), 0f)
        assertEquals(1f, s.word(1f, 0, 1), 0f)
    }

    @Test fun countUpLandsExactlyAndNeverOvershoots() {
        assertEquals(0L, s.countUp(378_500, 0f, 500))
        assertEquals(378_500L, s.countUp(378_500, 1f, 500))
        (0..20).forEach { val v = s.countUp(378_500, it / 20f, 500); assertTrue(v in 0..378_500); if (it < 20) assertEquals(0L, v % 500) }
    }

    @Test fun pulsesAreStillOutsideTheirWindow() {
        assertEquals(0f, s.pulse(0f), 0f); assertEquals(0f, s.pulse(1f), 0f)
        assertEquals(1f, s.pulse(0.25f, 2), 1e-4f)
        assertEquals(1f, s.pulse(0.75f, 2), 1e-4f)
    }
}
