package com.tenura.app.ui

import com.tenura.app.domain.RentStatus
import com.tenura.app.ui.components.EntranceState
import com.tenura.app.ui.components.diyaCount
import com.tenura.app.ui.components.entranceLook
import com.tenura.app.ui.components.entranceStateFor
import com.tenura.app.ui.components.leaseProgress
import com.tenura.app.ui.components.renewalSoon
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.time.LocalDate
import com.tenura.app.ui.components.litWindows
import com.tenura.app.ui.components.windowCount
import com.tenura.app.ui.components.incomeCurve
import com.tenura.app.ui.components.cutawayGrid
import com.tenura.app.ui.components.hash01
import org.junit.Assert.assertEquals
import org.junit.Test

/** The hero scenes reflect real numbers: lit windows and diyas. */
class HeroScenesTest {

    @Test fun oneWindowPerUnitLitWhenLet() {
        assertEquals(34, windowCount(34))
        assertEquals(30, litWindows(30, 34))
        assertEquals(40, windowCount(120))                    // capped so windows stay legible
        assertEquals(30, litWindows(90, 120))                 // proportional when capped
        assertEquals(12, windowCount(0))                      // empty building before any units
        assertEquals(0, litWindows(0, 0))
    }

    @Test fun oneDiyaPerTenantWithinLimits() {
        assertEquals(1, diyaCount(0))
        assertEquals(4, diyaCount(4))
        assertEquals(7, diyaCount(30))
    }

    @Test fun frontDoorFollowsRentStatus() {
        assertEquals(EntranceState.PAID, entranceStateFor(true, RentStatus.PAID))
        assertEquals(EntranceState.DUE, entranceStateFor(true, RentStatus.DUE_SOON))
        assertEquals(EntranceState.DUE, entranceStateFor(true, RentStatus.PART_PAID))
        assertEquals(EntranceState.OVERDUE, entranceStateFor(true, RentStatus.OVERDUE))
        assertEquals(EntranceState.MOVED_OUT, entranceStateFor(false, RentStatus.OVERDUE))
        // doors open wider and the light grows as the tenant gets up to date
        val looks = listOf(EntranceState.MOVED_OUT, EntranceState.OVERDUE, EntranceState.DUE, EntranceState.PAID).map { entranceLook(it) }
        assertEquals(looks.map { it.open }, looks.map { it.open }.sorted())
        assertEquals(looks.map { it.light }, looks.map { it.light }.sorted())
        assertEquals(1f, entranceLook(EntranceState.MOVED_OUT).closed)
    }

    @Test fun leaseTimeline() {
        val start = LocalDate.of(2025, 4, 1)
        val end = LocalDate.of(2027, 3, 31)
        assertEquals(0f, leaseProgress(start, end, start), 0.001f)
        assertEquals(1f, leaseProgress(start, end, end.plusDays(10)), 0.001f)
        assertEquals(0.5f, leaseProgress(start, end, LocalDate.of(2026, 3, 31)), 0.01f)
        assertEquals(0.85f, leaseProgress(start, null, LocalDate.of(2026, 3, 31)), 0.001f)   // open-ended
        assertTrue(renewalSoon(end, LocalDate.of(2027, 2, 1)))
        assertFalse(renewalSoon(end, LocalDate.of(2026, 11, 30)))
        assertFalse(renewalSoon(null, LocalDate.of(2026, 11, 30)))
        assertTrue(renewalSoon(end, LocalDate.of(2027, 4, 5)))                               // already ended
    }

    // ---------------------------------------------------------------- street scenes (3.16)

    @Test fun incomeCurveRisesToNowAndNeverDips() {
        val c = incomeCurve(listOf(100L, 0L, 200L, 300L, 0L, 0L))
        assertEquals(0f, c[0], 0f)
        assertEquals(1f / 6, c[1], 0.0001f)
        assertEquals(1f / 6, c[2], 0.0001f)
        assertEquals(0.5f, c[3], 0.0001f)
        assertEquals(5, c.size)                                           // ends at the latest month with income
        assertEquals(1f, c.last(), 0.0001f)
        assertTrue(c.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(8, incomeCurve(emptyList()).size)                    // a gentle default rise before any income
        assertTrue(incomeCurve(listOf(-500L, 100L)).all { it in 0f..1f })   // refunds never push it below zero
    }

    @Test fun cutawayFitsTheUnitsIntoAShortBuilding() {
        assertEquals(3 to 6, cutawayGrid(17))
        assertEquals(4 to 7, cutawayGrid(28))
        assertEquals(5 to 8, cutawayGrid(40))
        assertEquals(3 to 1, cutawayGrid(1))
        (1..40).forEach { n -> val (c, r) = cutawayGrid(n); assertTrue(c * r >= n && r <= 8) }
    }

    @Test fun streetRandomnessIsStable() {
        assertEquals(hash01(7, 3), hash01(7, 3))
        assertTrue((0..500).all { hash01(it, 11) in 0f..1f })
    }
}
