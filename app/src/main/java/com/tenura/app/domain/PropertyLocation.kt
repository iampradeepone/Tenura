package com.tenura.app.domain

import java.util.Locale

data class PropertyLocation(val latitude: Double, val longitude: Double) {
    init {
        require(valid(latitude, longitude))
    }

    val coordinates: String
        get() = String.format(Locale.ROOT, "%.6f, %.6f", latitude, longitude)

    /** Omit the origin so the recipient can start from their own location. */
    val directionsUrl: String
        get() = "https://www.google.com/maps/dir/?api=1&destination=" + coordinates.replace(", ", "%2C")

    companion object {
        private fun valid(latitude: Double, longitude: Double): Boolean =
            latitude in -90.0..90.0 && longitude in -180.0..180.0

        fun fromCoordinates(latitude: Double?, longitude: Double?): PropertyLocation? =
            if (latitude != null && longitude != null && valid(latitude, longitude)) {
                PropertyLocation(latitude, longitude)
            } else null

        fun parse(text: String): PropertyLocation? {
            val (latitude, longitude) = text.trim().split(',', limit = 2).takeIf { it.size == 2 } ?: return null
            return fromCoordinates(latitude.trim().toDoubleOrNull(), longitude.trim().toDoubleOrNull())
        }
    }
}
