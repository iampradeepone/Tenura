package com.tenura.app.domain

import kotlin.math.abs

/**
 * All money in the app is stored as whole paise in a [Long] (₹1 = 100 paise).
 * Never use Float/Double for money.
 */
object Money {

    /** Largest rupee amount accepted from user input (₹99,99,99,999). */
    private const val MAX_RUPEES = 999_999_999L

    /** Formats paise with Indian digit grouping, e.g. 1850000 -> "₹18,500", 1234567 -> "₹12,345.67". */
    fun format(paise: Long, withSymbol: Boolean = true): String {
        val negative = paise < 0
        val absolute = abs(paise)
        val rupees = absolute / 100
        val remainder = absolute % 100
        val grouped = groupIndian(rupees)
        val body = if (remainder == 0L) grouped else grouped + "." + remainder.toString().padStart(2, '0')
        return (if (negative) "-" else "") + (if (withSymbol) "₹" else "") + body
    }

    /** Indian grouping: 1234567 -> "12,34,567". */
    fun groupIndian(value: Long): String {
        require(value >= 0) { "value must be non-negative" }
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        var rest = digits.dropLast(3)
        val groups = ArrayDeque<String>()
        while (rest.length > 2) {
            groups.addFirst(rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) groups.addFirst(rest)
        return groups.joinToString(",") + "," + lastThree
    }

    /**
     * Parses what a user typed ("18500", "18,500", "₹ 18,500.50") into paise.
     * Returns null for blank, malformed, negative or absurdly large input.
     */
    fun parseRupees(input: String): Long? {
        val cleaned = input.replace(",", "").replace("₹", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return null
        if (!Regex("""\d{1,12}(\.\d{1,2})?""").matches(cleaned)) return null
        val parts = cleaned.split(".")
        val rupees = parts[0].toLong()
        if (rupees > MAX_RUPEES) return null
        val paise = if (parts.size > 1) parts[1].padEnd(2, '0').toLong() else 0L
        return rupees * 100 + paise
    }

    /** Typed digits that add up to more than the app can store, e.g. two amounts run together. */
    fun isTooLarge(input: String): Boolean =
        input.filter { it.isDigit() || it == '.' }.substringBefore('.').trimStart('0').let { it.length > 9 }

    /** Convenience for whole rupees. */
    fun rupees(amount: Long): Long = amount * 100

    /** Plain editable text for a text field, e.g. 1850000 -> "18500", 1850050 -> "18500.50". */
    fun toInputText(paise: Long): String {
        if (paise <= 0) return ""
        val r = paise / 100
        val p = paise % 100
        return if (p == 0L) r.toString() else r.toString() + "." + p.toString().padStart(2, '0')
    }
}
