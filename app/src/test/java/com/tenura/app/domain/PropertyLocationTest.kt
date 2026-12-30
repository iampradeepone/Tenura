package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PropertyLocationTest {
    @Test fun pinProvidesDirectionsWithNoFixedOrigin() {
        val pin = requireNotNull(PropertyLocation.parse(" 12.9716, 77.5946 "))
        assertEquals("12.971600, 77.594600", pin.coordinates)
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=12.971600%2C77.594600", pin.directionsUrl)
        val property = PropertyInfo(1, "Sample residency", PropertyKind.BUILDING, "12th Cross, Bengaluru", pin)
        assertEquals(listOf("12th Cross", "Bengaluru"), property.addressLines)
        assertEquals("📍 *Sample residency*\n12th Cross\nBengaluru\n\n🧭 Directions: ${pin.directionsUrl}", property.directionsMessage())
        // The address can be shared without a pin; with neither there's nothing to share.
        assertEquals("📍 *Sample residency*\n12th Cross\nBengaluru", property.copy(location = null).directionsMessage())
        assertNull(property.copy(address = "", location = null).directionsMessage())
    }

    @Test fun rejectsMissingAndOutOfRangeCoordinates() {
        listOf("", "12.97", "NaN, 77", "91, 77", "12, 181", "12, 77, 1").forEach {
            assertNull(it, PropertyLocation.parse(it))
        }
        assertNull(PropertyLocation.fromCoordinates(null, 77.0))
        assertEquals("0.000000, -180.000000", PropertyLocation.parse("0, -180")?.coordinates)
    }
}
