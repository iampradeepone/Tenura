package com.tenura.app.domain

/** Converts amounts to Indian-style words for receipts, e.g. "Rupees Eighteen Thousand Five Hundred Only". */
object AmountInWords {

    private val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
        "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
    )
    private val tens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    fun rupees(paise: Long): String {
        require(paise >= 0) { "Amount cannot be negative" }
        val rupees = paise / 100
        val remainder = paise % 100
        val builder = StringBuilder("Rupees ")
        builder.append(if (rupees == 0L) "Zero" else words(rupees))
        if (remainder > 0) builder.append(" and ").append(words(remainder)).append(" Paise")
        builder.append(" Only")
        return builder.toString()
    }

    /** Words for a positive whole number using crore / lakh / thousand / hundred. */
    fun words(number: Long): String {
        require(number > 0) { "number must be positive" }
        var n = number
        val crore = n / 10_000_000; n %= 10_000_000
        val lakh = n / 100_000; n %= 100_000
        val thousand = n / 1_000; n %= 1_000
        val hundred = n / 100; n %= 100

        val parts = mutableListOf<String>()
        if (crore > 0) parts += words(crore) + " Crore"
        if (lakh > 0) parts += twoDigits(lakh.toInt()) + " Lakh"
        if (thousand > 0) parts += twoDigits(thousand.toInt()) + " Thousand"
        if (hundred > 0) parts += ones[hundred.toInt()] + " Hundred"
        if (n > 0) parts += twoDigits(n.toInt())
        return parts.joinToString(" ")
    }

    private fun twoDigits(n: Int): String =
        if (n < 20) ones[n] else tens[n / 10] + if (n % 10 != 0) " " + ones[n % 10] else ""
}
