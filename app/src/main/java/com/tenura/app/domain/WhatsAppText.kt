package com.tenura.app.domain

/**
 * Small helpers for text that's sent through WhatsApp, which understands *bold*, _italic_ and ```monospace```.
 * Values are cleaned so a stray * or _ in a name can never break the styling around it.
 */
object WhatsAppText {
    private fun clean(value: String): String = value.trim().replace("*", "").replace("```", "")

    /** *value* — WhatsApp shows it in bold. */
    fun bold(value: String): String = clean(value).let { if (it.isEmpty()) "" else "*$it*" }

    /** _value_ — WhatsApp shows it in italics. */
    fun italic(value: String): String = clean(value).replace("_", " ").trim().let { if (it.isEmpty()) "" else "_${it}_" }

    /** ```value``` — monospace, and nothing inside is styled (safe for UPI IDs with underscores). Easy to copy. */
    fun mono(value: String): String = clean(value).let { if (it.isEmpty()) "" else "```$it```" }

    /** Paragraphs separated by one blank line; empty ones are dropped. */
    fun paragraphs(vararg parts: String?): String =
        parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.joinToString("\n\n")

    /**
     * Splits WhatsApp-styled [text] into runs, so the app can show a preview the way WhatsApp will.
     * Supports *bold*, _italic_ and ```mono```; anything unmatched stays plain.
     */
    fun runs(text: String): List<Run> {
        val out = mutableListOf<Run>()
        val plain = StringBuilder()
        fun flush() { if (plain.isNotEmpty()) { out += Run(plain.toString(), Style.PLAIN); plain.clear() } }
        var i = 0
        while (i < text.length) {
            if (text.startsWith("```", i)) {
                val end = text.indexOf("```", i + 3)
                if (end > i + 3) { flush(); out += Run(text.substring(i + 3, end), Style.MONO); i = end + 3; continue }
            }
            val c = text[i]
            if ((c == '*' || c == '_') && (i == 0 || !text[i - 1].isLetterOrDigit())) {
                val end = text.indexOf(c, i + 1)
                val newline = text.indexOf('\n', i + 1).let { if (it < 0) Int.MAX_VALUE else it }
                if (end > i + 1 && end < newline && !text[i + 1].isWhitespace() && !text[end - 1].isWhitespace() &&
                    (end + 1 >= text.length || !text[end + 1].isLetterOrDigit())
                ) {
                    flush()
                    out += Run(text.substring(i + 1, end), if (c == '*') Style.BOLD else Style.ITALIC)
                    i = end + 1
                    continue
                }
            }
            plain.append(c)
            i++
        }
        flush()
        return out
    }

    enum class Style { PLAIN, BOLD, ITALIC, MONO }
    data class Run(val text: String, val style: Style)
}

/** Captions sent with a receipt, statement or settlement PDF, laid out for WhatsApp. */
object ShareMessages {
    private fun lines(vararg l: String?) = l.filterNotNull().filter { it.isNotBlank() }.joinToString("\n")

    fun receipt(receiptNo: String, amount: Long, tenantName: String, unitLabel: String, periodLabel: String, businessName: String, balanceDue: Long = 0): String =
        WhatsAppText.paragraphs(
            "✅ " + WhatsAppText.bold("Rent received, thank you!"),
            lines(
                "🧾 Receipt no.: " + WhatsAppText.bold(receiptNo),
                "💰 Amount: " + WhatsAppText.bold(Money.format(amount)),
                balanceDue.takeIf { it > 0 }?.let { "⏳ Balance still due: " + WhatsAppText.bold(Money.format(it)) },
                periodLabel.takeIf { it.isNotBlank() }?.let { "📅 For: " + WhatsAppText.bold(it) },
                unitLabel.takeIf { it.isNotBlank() }?.let { "🏠 House no.: " + WhatsAppText.bold(it) },
                tenantName.takeIf { it.isNotBlank() }?.let { "👤 Received from: ${it.trim()}" },
            ),
            "Your receipt is attached as a PDF.",
            WhatsAppText.bold(businessName),
        )

    /** "Account statement", "Deposit settlement" and the like, for one tenant. */
    fun document(title: String, tenantName: String, unitLabel: String, businessName: String): String =
        WhatsAppText.paragraphs(
            "📄 " + WhatsAppText.bold(title),
            lines(
                tenantName.takeIf { it.isNotBlank() }?.let { "👤 Tenant: ${it.trim()}" },
                unitLabel.takeIf { it.isNotBlank() }?.let { "🏠 House no.: " + WhatsAppText.bold(it) },
            ),
            "Attached as a PDF.",
            WhatsAppText.bold(businessName),
        )
}
