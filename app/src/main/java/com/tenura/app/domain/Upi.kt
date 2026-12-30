package com.tenura.app.domain

import java.net.URLEncoder

/** UPI payment links ("upi://pay?…") that any UPI app (GPay, PhonePe, Paytm, BHIM) opens or scans as a QR code. */
object Upi {

    private val ID = Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9.]{1,63}$")

    fun isValidId(id: String): Boolean = ID.matches(id.trim())

    /** "1250.00" — UPI expects rupees with two decimals. */
    fun amountText(paise: Long): String = (paise / 100).toString() + "." + (paise % 100).toString().padStart(2, '0')

    /**
     * @param amountPaise fixed amount, or null to let the tenant type it.
     * @param note shown to the payer and in the owner's bank statement (max 50 chars).
     */
    fun payUri(upiId: String, payeeName: String, amountPaise: Long?, note: String): String {
        require(isValidId(upiId)) { "Invalid UPI ID" }
        val parts = mutableListOf("pa=" + upiId.trim(), "pn=" + encode(payeeName.trim().ifEmpty { upiId.trim() }.take(50)))
        if (amountPaise != null && amountPaise > 0) parts += "am=" + amountText(amountPaise)
        parts += "cu=INR"
        if (note.isNotBlank()) parts += "tn=" + encode(note.trim().take(50))
        return "upi://pay?" + parts.joinToString("&")
    }

    /** Like [payUri], but null instead of failing when [upiId] isn't a valid UPI ID (safe to call while drawing). */
    fun payUriOrNull(upiId: String, payeeName: String, amountPaise: Long?, note: String): String? =
        if (isValidId(upiId)) payUri(upiId, payeeName, amountPaise, note) else null

    /** "Rent Nov 2026 A-101" */
    fun rentNote(unitLabel: String, periodLabel: String?): String =
        listOfNotNull("Rent", periodLabel, unitLabel).joinToString(" ")

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
