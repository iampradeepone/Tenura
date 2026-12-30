package com.tenura.app.domain

import java.net.URLEncoder

/**
 * A tappable https link for WhatsApp messages. WhatsApp never makes "upi://" links tappable, so reminders point to a
 * tiny static page (see `paylink/index.html` in the project) that hands the payment to the tenant's UPI app with the
 * payee, amount and note filled in. Set the page's address once in `gradle.properties` (`tenura.payLinkBase`);
 * while it's blank, reminders simply show the UPI ID.
 */
object PayLink {
    /** The hosted page, e.g. "https://pay.tenura.app/". Set at app start from the build; blank turns links off. */
    @Volatile var base: String = ""

    fun enabled(): Boolean = base.startsWith("https://")

    /** "https://…/?pa=ram%40ybl&pn=Lakeview&am=18500.00&tn=Rent%20Nov%202026%20A-203", or null when off or invalid. */
    fun url(upiId: String, payee: String, amountPaise: Long?, note: String): String? {
        if (!enabled() || !Upi.isValidId(upiId)) return null
        val params = buildList {
            add("pa=" + enc(upiId.trim()))
            payee.trim().takeIf { it.isNotEmpty() }?.let { add("pn=" + enc(it.take(50))) }
            amountPaise?.takeIf { it > 0 }?.let { add("am=" + Upi.amountText(it)) }
            note.trim().takeIf { it.isNotEmpty() }?.let { add("tn=" + enc(it.take(50))) }
        }
        val sep = if (base.contains('?')) "&" else "?"
        return base + sep + params.joinToString("&")
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}
