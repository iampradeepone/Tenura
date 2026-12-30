package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FloorPlanTest {

    @Test fun floorFromLabel() {
        assertEquals(4, FloorPlan.floorOf("401"))
        assertEquals(2, FloorPlan.floorOf("A-203"))
        assertEquals(12, FloorPlan.floorOf("1203"))
        assertEquals(1, FloorPlan.floorOf("B 101"))
        assertEquals(0, FloorPlan.floorOf("G01"))
        assertEquals(0, FloorPlan.floorOf("A-G2"))
        assertNull(FloorPlan.floorOf("A-2"))
        assertNull(FloorPlan.floorOf("Shop 1"))
        assertNull(FloorPlan.floorOf("Ground"))       // a house's only portion: no floor plan needed
    }

    @Test fun typedFloorWins() {
        assertEquals(3, FloorPlan.floorOf("Flat A", "3"))
        assertEquals(0, FloorPlan.floorOf("401", "Ground"))
        assertEquals(2, FloorPlan.floorOf("x", "2nd floor"))
    }

    @Test fun labelsAndOrder() {
        assertEquals("Ground floor", FloorPlan.label(0))
        assertEquals("1st floor", FloorPlan.label(1))
        assertEquals("2nd floor", FloorPlan.label(2))
        assertEquals("3rd floor", FloorPlan.label(3))
        assertEquals("11th floor", FloorPlan.label(11))
        assertEquals("22nd floor", FloorPlan.label(22))
        assertEquals("Other units", FloorPlan.label(null))
        assertEquals("G", FloorPlan.short(0))
        val grouped = FloorPlan.group(listOf("101", "Shop", "G01", "301", "102")) { FloorPlan.floorOf(it) }
        assertEquals(listOf(3, 1, 0, null), grouped.map { it.first })
        assertEquals(listOf("101", "102"), grouped[1].second)
        assertEquals("Ramesh", FloorPlan.firstName("  Ramesh Kumar "))
        assertNull(FloorPlan.firstName(null))
    }

    @Test fun agreementTile() {
        val today = LocalDate.of(2026, 12, 1)
        assertEquals("31 Mar 2027" to "120 days left", TenantTiles.agreement(LocalDate.of(2027, 3, 31), null, today))
        assertEquals("20 Dec 2026" to "19 days left · renew soon", TenantTiles.agreement(LocalDate.of(2026, 12, 20), null, today))
        assertEquals("Ended 1 day ago", TenantTiles.agreement(LocalDate.of(2026, 11, 30), null, today).second)
        assertEquals("No end date" to "Open-ended", TenantTiles.agreement(null, null, today))
        assertEquals("Moved out", TenantTiles.agreement(null, LocalDate.of(2026, 10, 31), today).first)
    }
}
