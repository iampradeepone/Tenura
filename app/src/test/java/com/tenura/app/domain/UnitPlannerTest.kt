package com.tenura.app.domain

import com.tenura.app.domain.UnitPlanner.Scheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitPlannerTest {

    @Test fun floorHundredsScheme() {
        val units = UnitPlanner.generate("", 1, 4, 3, Scheme.FLOOR_HUNDREDS, UnitType.BHK2)
        assertEquals(12, units.size)
        assertEquals(listOf("101", "102", "103", "201"), units.take(4).map { it.label })
        assertEquals("403", units.last().label)
        assertEquals("4th", units.last().floor)
        assertTrue(units.all { it.type == UnitType.BHK2 })
    }

    @Test fun groundFloorAndPrefix() {
        val units = UnitPlanner.generate(" A-", 0, 1, 2, Scheme.FLOOR_HUNDREDS, UnitType.RK1)
        assertEquals(listOf("A-G01", "A-G02", "A-101", "A-102"), units.map { it.label })
        assertEquals("Ground", units.first().floor)
    }

    @Test fun letterAndRunningSchemes() {
        assertEquals(listOf("GA", "GB", "1A", "1B"), UnitPlanner.generate("", 0, 1, 2, Scheme.FLOOR_LETTER, UnitType.BHK1).map { it.label })
        assertEquals(listOf("F1", "F2", "F3", "F4"), UnitPlanner.generate("F", 1, 2, 2, Scheme.RUNNING, UnitType.BHK1).map { it.label })
    }

    @Test fun reversedFloorRangeIsHandled() {
        assertEquals(6, UnitPlanner.generate("", 3, 1, 2, Scheme.FLOOR_HUNDREDS, UnitType.BHK1).size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroUnitsPerFloor() {
        UnitPlanner.generate("", 1, 2, 0, Scheme.FLOOR_HUNDREDS, UnitType.BHK1)
    }

    @Test fun suggestsNextLabel() {
        assertEquals("A-102", UnitPlanner.nextLabel("A-101"))
        assertEquals("G10", UnitPlanner.nextLabel("G09"))
        assertEquals("1C", UnitPlanner.nextLabel("1B"))
        assertEquals("200", UnitPlanner.nextLabel("199"))
        assertEquals("", UnitPlanner.nextLabel("Ground floor!"))
        assertEquals("", UnitPlanner.nextLabel(""))
    }

    @Test fun floorNames() {
        assertEquals(listOf("Ground", "1st", "2nd", "3rd", "4th", "11th"), listOf(0, 1, 2, 3, 4, 11).map(UnitPlanner::floorName))
    }
}
