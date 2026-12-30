package com.tenura.app.domain

import java.net.URLEncoder
import java.time.YearMonth

object ReceiptNumbers {
    /** A later year starts at 1. A clock rollback continues the last issued year's sequence. */
    fun next(lastYear: Int, lastSequence: Int, currentYear: Int): Pair<Int, Int> =
        if (currentYear <= lastYear) lastYear to lastSequence + 1 else currentYear to 1

    /** "RCPT/2026/0042" */
    fun format(prefix: String, year: Int, sequence: Int): String {
        val cleanPrefix = prefix.trim().uppercase().ifEmpty { "RCPT" }
        return cleanPrefix + "/" + year + "/" + sequence.toString().padStart(4, '0')
    }
}

object ReceiptBreakdown {
    const val GENERAL_PERIOD = "Rent & dues"

    fun rows(period: String, amount: Long, rent: Long?, maintenance: Long?): List<Pair<String, Long>> =
        if (rent != null) {
            listOfNotNull("Rent · $period" to rent, maintenance?.let { "Maintenance" to it })
        } else {
            val label = if (period == GENERAL_PERIOD) GENERAL_PERIOD else "$GENERAL_PERIOD · $period"
            listOf(label to amount)
        }
}

object ReceiptSeal {
    /** The word stamped on a receipt. "PAID" is only for payments that cleared everything owed. */
    fun status(reversed: Boolean, balanceDue: Long): String = when {
        reversed -> "REVERSED"
        balanceDue > 0 -> "RECEIVED"
        else -> "PAID"
    }

    /** Initials shown on the round receipt seal: "Lakeview Rentals" -> "LR" (max 3 letters). */
    fun initials(name: String): String =
        name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() && it.first().isLetterOrDigit() }
            .take(3).joinToString("") { it.first().uppercase() }.ifEmpty { "RCPT" }

    /** Seal date, e.g. 05·11·2026. */
    fun dateStamp(day: Int, month: Int, year: Int): String =
        day.toString().padStart(2, '0') + "·" + month.toString().padStart(2, '0') + "·" + year
}

/**
 * Reminder messages for WhatsApp. Each one is laid out in short blocks with the key facts on their own labelled
 * lines in *bold* (month, house, amount), so nothing has to be read out of brackets. The UPI ID is shown on its own
 * in ```monospace``` so it's easy to copy; the raw "upi://" link is left out because WhatsApp doesn't make it
 * tappable. (The QR image shared from the tenant page carries the payment link for scanning.)
 */
object Reminder {
    private fun firstName(tenantName: String) = tenantName.trim().substringBefore(" ").ifEmpty { tenantName.trim() }

    /** The labelled facts: month or months (when known), house number and amount. */
    fun facts(unitLabel: String, amount: Long?, period: YearMonth?, until: YearMonth? = null): String = listOfNotNull(
        period?.let { (if (until != null && until.isAfter(it)) "📅 Months: " else "📅 Month: ") + WhatsAppText.bold(Periods.rangeLabel(it, until)) },
        unitLabel.trim().takeIf { it.isNotEmpty() }?.let { "🏠 House no.: " + WhatsAppText.bold(it) },
        amount?.takeIf { it > 0 }?.let { "💰 Amount due: " + WhatsAppText.bold(Money.format(it)) },
    ).joinToString("\n")

    private fun signOff(closing: String, businessName: String) =
        WhatsAppText.bold(businessName).let { if (it.isEmpty()) closing else "$closing\n$it" }

    fun message(
        tenantName: String,
        unitLabel: String,
        amount: Long,
        period: YearMonth?,
        businessName: String,
        upiId: String = "",
        qrAttached: Boolean = false,
        /** Last unpaid month, when the amount covers more than one. */
        until: YearMonth? = null,
    ): String = WhatsAppText.paragraphs(
        "Hi ${firstName(tenantName)} 🙏",
        "This is a gentle reminder that your rent is pending.",
        facts(unitLabel, amount, period, until),
        "Kindly pay at your earliest convenience.",
        paymentDetails(upiId, unitLabel, period, qrAttached, amount, businessName, until),
        signOff("Thank you,", businessName),
    )

    /** Firmer wording for long-overdue rent: still polite, but states the delay and asks for a date. */
    fun firmMessage(
        tenantName: String,
        unitLabel: String,
        amount: Long,
        daysLate: Int,
        businessName: String,
        upiId: String = "",
        period: YearMonth? = null,
        qrAttached: Boolean = false,
        /** Last unpaid month, when the amount covers more than one. */
        until: YearMonth? = null,
    ): String = WhatsAppText.paragraphs(
        "Dear ${firstName(tenantName)},",
        "Your rent is now " + WhatsAppText.bold("${Words.plural(daysLate, "day")} overdue") + ".",
        facts(unitLabel, amount, period, until),
        "Please clear the dues within " + WhatsAppText.bold("3 days") + ", or reply with the date you will pay.",
        paymentDetails(upiId, unitLabel, period, qrAttached, amount, businessName, until),
        signOff("Regards,", businessName),
    )

    /** A request for a chosen amount (or any amount) from the tenant page's QR sheet. */
    fun paymentRequest(
        tenantName: String,
        unitLabel: String,
        amount: Long?,
        period: YearMonth?,
        businessName: String,
        upiId: String,
        qrAttached: Boolean = false,
        /** Last unpaid month, when the amount covers more than one. */
        until: YearMonth? = null,
    ): String = WhatsAppText.paragraphs(
        "Hi ${firstName(tenantName)} 🙏",
        if (amount != null && amount > 0) "Please pay the amount below for your house." else "Please pay your rent for the house below.",
        facts(unitLabel, amount?.takeIf { it > 0 }, period, until).replace("Amount due", "Amount"),
        paymentDetails(upiId, unitLabel, period, qrAttached, amount?.takeIf { it > 0 }, businessName, until),
        signOff("Thank you,", businessName),
    )

    /**
     * How to pay: the UPI ID on its own line (monospace, easy to copy), and the note to add so the owner can match
     * the payment. Empty when there's no valid UPI ID.
     */
    fun paymentDetails(
        upiId: String,
        unitLabel: String = "",
        period: YearMonth? = null,
        qrAttached: Boolean = false,
        amount: Long? = null,
        payee: String = "",
        until: YearMonth? = null,
    ): String {
        if (!Upi.isValidId(upiId)) return ""
        val note = Upi.rentNote(unitLabel.trim(), period?.let { Periods.shortRangeLabel(it, until) }).takeIf { unitLabel.isNotBlank() }
        // A tappable link (when the pay page is set up) opens the tenant's UPI app with amount and note filled in.
        val link = PayLink.url(upiId, payee, amount, note ?: "Rent")
        val how = when {
            link != null -> "Tap to pay (opens GPay, PhonePe, Paytm or any UPI app):"
            qrAttached -> "Scan the QR code above, or pay with GPay, PhonePe, Paytm or any UPI app to:"
            else -> "Pay with GPay, PhonePe, Paytm or any UPI app to:"
        }
        return listOfNotNull(
            "💳 " + WhatsAppText.bold("Pay by UPI"),
            how,
            link,
            (if (link != null) "Or pay to UPI ID: " else "UPI ID: ") + WhatsAppText.mono(upiId),
            note?.let { "Payment note: " + WhatsAppText.italic(it) },
        ).joinToString("\n")
    }

    /** Opens WhatsApp with a pre-filled message to an Indian mobile number (10 digits). */
    fun whatsAppUrl(tenDigitPhone: String, text: String): String =
        "https://wa.me/91" + tenDigitPhone + "?text=" + URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
