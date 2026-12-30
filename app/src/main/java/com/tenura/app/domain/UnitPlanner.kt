package com.tenura.app.domain

/**
 * Generates unit numbers so owners don't have to type them one by one.
 *
 * Floor plan: floors 1–4 with 3 units each -> 101, 102, 103, 201 … 403.
 * Ground floor (0) -> G01, G02 … (or 001 style with [groundAsG] = false).
 */
object UnitPlanner {

    data class Draft(val label: String, val floor: String, val type: UnitType)

    enum class Scheme(val example: String) {
        /** 101, 102, 201 … */
        FLOOR_HUNDREDS("101, 102 …"),
        /** 1A, 1B, 2A … */
        FLOOR_LETTER("1A, 1B …"),
        /** 1, 2, 3 … running across the building */
        RUNNING("1, 2, 3 …"),
    }

    fun floorName(floor: Int): String = when (floor) {
        0 -> "Ground"
        1 -> "1st"
        2 -> "2nd"
        3 -> "3rd"
        else -> "${floor}th"
    }

    fun generate(
        prefix: String,
        fromFloor: Int,
        toFloor: Int,
        perFloor: Int,
        scheme: Scheme,
        type: UnitType,
    ): List<Draft> {
        require(perFloor in 1..26) { "Units per floor must be 1–26" }
        val lo = minOf(fromFloor, toFloor).coerceAtLeast(0)
        val hi = maxOf(fromFloor, toFloor).coerceAtMost(99)
        val cleanPrefix = prefix.trim()
        var running = 0
        val result = mutableListOf<Draft>()
        for (floor in lo..hi) {
            for (n in 1..perFloor) {
                running++
                val core = when (scheme) {
                    Scheme.FLOOR_HUNDREDS -> if (floor == 0) "G" + n.toString().padStart(2, '0') else (floor * 100 + n).toString()
                    Scheme.FLOOR_LETTER -> (if (floor == 0) "G" else floor.toString()) + ('A' + (n - 1))
                    Scheme.RUNNING -> running.toString()
                }
                result += Draft(cleanPrefix + core, floorName(floor), type)
            }
        }
        return result
    }

    /** Suggests the next label after [last]: "A-101" -> "A-102", "G09" -> "G10", "1B" -> "1C". Blank when there's no pattern. */
    fun nextLabel(last: String): String {
        val trimmed = last.trim()
        if (trimmed.isEmpty()) return ""
        val number = Regex("(\\d+)$").find(trimmed)
        if (number != null) {
            val digits = number.value
            val next = (digits.toLong() + 1).toString().padStart(digits.length, '0')
            return trimmed.substring(0, number.range.first) + next
        }
        val lastChar = trimmed.last()
        if (lastChar in 'A'..'Y' || lastChar in 'a'..'y') return trimmed.dropLast(1) + (lastChar + 1)
        return ""
    }

    /** Ready-made names for standalone houses. */
    val houseSuggestions = listOf("Ground floor", "First floor", "Second floor", "Third floor", "Penthouse", "Full house", "Outhouse")
}
