package com.tenura.app.domain

/**
 * Helpers for friendly text entry: what the user types is kept "raw" (digits only),
 * while the field shows it nicely formatted (₹ 1,25,000 / 98765 43210).
 */
object InputFormat {

    /** Text shown in the field plus cursor mappings between raw and shown text. */
    data class Formatted(val text: String, val rawToShown: IntArray, val shownToRaw: IntArray)

    /** Keeps digits and one decimal point with at most 2 decimals; drops leading zeros ("007" -> "7"). */
    fun sanitizeAmount(input: String): String {
        val builder = StringBuilder()
        var seenDot = false
        var decimals = 0
        for (c in input) {
            when {
                c.isDigit() && !seenDot -> builder.append(c)
                c.isDigit() && seenDot && decimals < 2 -> { builder.append(c); decimals++ }
                c == '.' && !seenDot -> { seenDot = true; builder.append(if (builder.isEmpty()) "0." else ".") }
            }
        }
        var result = builder.toString()
        while (result.length > 1 && result[0] == '0' && result[1] != '.') result = result.drop(1)
        return result.take(15)
    }

    /** Keeps up to 10 digits; a pasted "+91 98765 43210" or "098765…" becomes "9876543210". */
    fun sanitizePhone(input: String): String {
        var digits = input.filter { it.isDigit() }
        if (digits.length > 10 && digits.startsWith("91")) digits = digits.drop(2)
        if (digits.length > 10 && digits.startsWith("0")) digits = digits.drop(1)
        return digits.take(10)
    }

    /** "125000.5" -> "1,25,000.5" with cursor mappings. */
    fun groupAmount(raw: String): Formatted {
        val integerDigits = raw.substringBefore('.').length
        val separatorsBefore = mutableSetOf<Int>()
        // Indian grouping: last 3 digits, then pairs.
        var pos = integerDigits - 3
        while (pos > 0) {
            separatorsBefore += pos
            pos -= 2
        }
        return insert(raw, separatorsBefore, ',')
    }

    /** "9876543210" -> "98765 43210" with cursor mappings. */
    fun groupPhone(raw: String): Formatted = insert(raw, if (raw.length > 5) setOf(5) else emptySet(), ' ')

    /** Inserts [separator] before each raw index in [before] and builds both cursor mappings. */
    fun insert(raw: String, before: Set<Int>, separator: Char): Formatted {
        val shown = StringBuilder()
        val rawToShown = IntArray(raw.length + 1)
        val shownToRawList = ArrayList<Int>(raw.length + before.size + 1)
        raw.forEachIndexed { i, c ->
            if (i in before) {
                shown.append(separator)
                shownToRawList += i
            }
            rawToShown[i] = shown.length
            shown.append(c)
            shownToRawList += i
        }
        rawToShown[raw.length] = shown.length
        shownToRawList += raw.length
        return Formatted(shown.toString(), rawToShown, shownToRawList.toIntArray())
    }
}
