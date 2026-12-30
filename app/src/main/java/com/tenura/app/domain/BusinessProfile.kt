package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * Everything printed at the top of receipts and statements, and the checks behind the Business details sheet.
 * Pure Kotlin so every rule is unit tested.
 */
object BusinessProfile {

    /** Receipt numbers on a fresh install look like RCPT/2026/0001 until the owner sets their own prefix. */
    const val DEFAULT_RECEIPT_PREFIX = "RCPT"

    /** Shown on documents while no business name has been entered, so it's obvious what to fill in. */
    const val NAME_PLACEHOLDER = "Your business name"

    fun documentName(name: String): String = name.trim().ifEmpty { NAME_PLACEHOLDER }

    /** "12, 9th Main, Jayanagar, Bengaluru 560011" — street, then city and PIN; blanks are skipped. */
    fun fullAddress(street: String, city: String, pin: String): String {
        val place = listOf(city.trim(), pin.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val s = street.trim().trimEnd(',')
        return listOf(s, place).filter { it.isNotEmpty() }.joinToString(", ")
    }

    /** Keep address lines separate on the profile and receipt letterhead. */
    fun addressLines(street: String, city: String, pin: String): List<String> =
        street.lineSequence().map { it.trim().trimEnd(',') }.filter { it.isNotBlank() }.toList() +
            listOf(listOf(city.trim(), pin.trim()).filter { it.isNotEmpty() }.joinToString(" ")).filter { it.isNotEmpty() }

    /**
     * The address as printed on receipts and statements: the street lines, then the city with a labelled PIN
     * ("Bengaluru, Pin: 560011"), one per line.
     */
    fun letterheadAddress(street: String, city: String, pin: String): String {
        val streetLines = street.lineSequence().map { it.trim().trimEnd(',') }.filter { it.isNotBlank() }.toList()
        val place = listOf(city.trim(), pin.trim().takeIf { it.isNotEmpty() }?.let { "Pin: $it" }.orEmpty())
            .filter { it.isNotEmpty() }.joinToString(", ")
        return (streetLines + place).filter { it.isNotEmpty() }.joinToString("\n")
    }

    /** Letterhead lines: the address as given, then "Ph: …" and "Email: …" when they're filled in. */
    fun receiptContactLines(address: String, phone: String, email: String = ""): List<String> =
        address.lines().map(String::trim).filter(String::isNotEmpty) +
            listOfNotNull(
                phoneLabel(phone).takeIf { it.isNotEmpty() }?.let { "Ph: $it" },
                email.trim().takeIf { it.isNotEmpty() }?.let { "Email: $it" },
            )

    /** "+91 98450 12345" when it's a valid Indian mobile, otherwise exactly what was typed. */
    fun phoneLabel(phone: String): String = Phone.normalize(phone)?.let { Phone.display(it) } ?: phone.trim()

    /**
     * The one line under the business name in the Settings hero: the locality and city ("Jayanagar, Bengaluru"),
     * else the phone, else a nudge to add them. The full address stays in Business details.
     */
    fun heroLine(street: String, city: String, phone: String): String {
        val lastLine = street.lineSequence().map { it.trim().trimEnd(',') }.lastOrNull { it.isNotBlank() }.orEmpty()
        val locality = lastLine.split(',').map { it.trim() }.lastOrNull { it.isNotEmpty() && !it.all { c -> c.isDigit() || c == ' ' } }.orEmpty()
        val area = listOf(locality, city.trim()).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.joinToString(", ")
        return when {
            area.isNotEmpty() -> area
            phone.isNotBlank() -> phoneLabel(phone)
            else -> "Add address and phone for receipts"
        }
    }

    /** One line under the business name: address · phone · email. */
    fun contactLine(address: String, phone: String, email: String = ""): String =
        listOf(address.trim(), phoneLabel(phone), email.trim()).filter { it.isNotEmpty() }.joinToString(" · ")

    enum class Item(val label: String) { NAME("Name"), ADDRESS("Address"), PHONE("Phone"), UPI("UPI ID") }

    data class Completeness(val done: List<Item>, val missing: List<Item>) {
        val total: Int get() = Item.entries.size
        val percent: Int get() = done.size * 100 / total
        val complete: Boolean get() = missing.isEmpty()
    }

    /** The four things a good receipt needs. A fresh install has no business name, so Name starts missing. */
    fun completeness(name: String, street: String, phone: String, upi: String): Completeness {
        val ok = mapOf(
            Item.NAME to name.isNotBlank(),
            Item.ADDRESS to street.isNotBlank(),
            Item.PHONE to (Phone.normalize(phone) != null),
            Item.UPI to Upi.isValidId(upi),
        )
        return Completeness(Item.entries.filter { ok.getValue(it) }, Item.entries.filterNot { ok.getValue(it) })
    }

    // ---------------------------------------------------------------- form checks

    data class Draft(
        val name: String = "", val street: String = "", val pin: String = "", val city: String = "",
        val phone: String = "", val email: String = "", val pan: String = "",
    )

    enum class Field { NAME, PIN, PHONE, EMAIL, PAN }

    /** Field → message. Empty map: ready to save. Optional fields only complain when something is typed. */
    fun errors(d: Draft): Map<Field, String> = buildMap {
        if (d.name.isBlank()) put(Field.NAME, "Enter the name tenants know you by")
        PinCode.problem(d.pin)?.let { put(Field.PIN, it) }
        if (d.phone.isNotBlank() && Phone.normalize(d.phone) == null) put(Field.PHONE, "Enter a 10-digit mobile number")
        Email.check(d.email).let { if (it is Email.Result.Invalid) put(Field.EMAIL, it.message) }
        if (d.pan.isNotBlank() && !Pan.isValid(d.pan)) put(Field.PAN, "PAN looks like ABCDE1234F — 5 letters, 4 digits, 1 letter")
    }

    const val NAME_MAX = 40
    const val STREET_MAX = 80
}

object PinCode {
    private val SIX = Regex("^[1-9][0-9]{5}$")

    fun isValid(pin: String): Boolean = SIX.matches(pin.trim())

    /** Null when fine or blank (PIN is optional); otherwise a short, fixable message. */
    fun problem(pin: String): String? {
        val p = pin.trim()
        return when {
            p.isEmpty() -> null
            p.any { !it.isDigit() } -> "Only digits"
            p.length < 6 -> if (p.length == 5) "PIN codes have 6 digits — one is missing" else "PIN codes have 6 digits — ${6 - p.length} are missing"
            p.length > 6 -> "PIN codes have 6 digits"
            p.first() == '0' -> "PIN codes don't start with 0"
            else -> null
        }
    }

    /**
     * City for well-known PIN areas, so the owner doesn't have to type it. Only the main city areas are listed;
     * anywhere else returns null and the City field stays as typed. Always editable.
     */
    fun city(pin: String): String? {
        if (!isValid(pin)) return null
        return CITIES[pin.trim().take(3)]
    }

    private val CITIES = mapOf(
        "110" to "New Delhi", "122" to "Gurugram", "160" to "Chandigarh", "226" to "Lucknow", "302" to "Jaipur",
        "380" to "Ahmedabad", "390" to "Vadodara", "395" to "Surat", "400" to "Mumbai", "411" to "Pune",
        "440" to "Nagpur", "452" to "Indore", "462" to "Bhopal", "500" to "Hyderabad", "520" to "Vijayawada",
        "530" to "Visakhapatnam", "560" to "Bengaluru", "570" to "Mysuru", "575" to "Mangaluru", "590" to "Belagavi",
        "600" to "Chennai", "625" to "Madurai", "641" to "Coimbatore", "682" to "Kochi", "695" to "Thiruvananthapuram",
        "700" to "Kolkata", "751" to "Bhubaneswar", "781" to "Guwahati", "800" to "Patna",
    )
}

/** UPI handles (the part after @) owners usually have, with who issues them. */
object UpiHandles {
    data class Handle(val handle: String, val label: String)

    val COMMON = listOf(
        Handle("okhdfcbank", "HDFC Bank via Google Pay"),
        Handle("okaxis", "Axis Bank via Google Pay"),
        Handle("okicici", "ICICI Bank via Google Pay"),
        Handle("oksbi", "SBI via Google Pay"),
        Handle("ybl", "PhonePe"),
        Handle("ibl", "PhonePe"),
        Handle("axl", "PhonePe"),
        Handle("paytm", "Paytm"),
    )

    /** "ramkumar@okhdfcbank" → ("ramkumar", "okhdfcbank"); no @ → (text, ""). */
    fun split(id: String): Pair<String, String> {
        val t = id.trim()
        return if ('@' in t) t.substringBeforeLast('@') to t.substringAfterLast('@') else t to ""
    }

    /** Tapping a handle chip: keeps what's before the @ and swaps the handle. */
    fun withHandle(id: String, handle: String): String = split(id).first.trim() + "@" + handle

    fun label(id: String): String? {
        val h = split(id).second.lowercase()
        return COMMON.firstOrNull { it.handle == h }?.label
    }

    /**
     * Correctly formed, but the part after @ isn't one this app knows. It can still be saved: banks and payment apps
     * add new handles, so only a real payment proves an ID.
     */
    fun needsCheck(id: String): Boolean = Upi.isValidId(id) && label(id) == null

    /** "@ok" → @okhdfcbank, @okaxis, @okicici, @oksbi: known handles that begin with what was typed. */
    private fun completions(id: String): List<String> {
        val h = split(id).second.lowercase()
        return COMMON.map { it.handle }.filter { it != h && it.startsWith(h) }
    }

    private fun checkFirst(id: String): String {
        val meant = completions(id).map { "@$it" }
        if (meant.isEmpty()) return "We don't recognise @${split(id).second}. Check it with ₹1 before sharing."
        val list = if (meant.size == 1) meant[0] else meant.dropLast(1).joinToString(", ") + " or " + meant.last()
        return "This looks incomplete. Did you mean $list?"
    }

    /** Line under the field: what's wrong, or who the ID belongs to. */
    fun hint(id: String): String = when {
        id.isBlank() -> "Find it in Google Pay, PhonePe or Paytm under your profile"
        '@' !in id -> "Add the part after @ — tap your bank or app below"
        !Upi.isValidId(id) -> "That doesn't look like a UPI ID yet"
        else -> label(id)?.let { "Looks right · $it" } ?: checkFirst(id)
    }
}

/** What the late-fee sheet shows as a worked example for the current settings. */
data class LateFeeExample(val dueDate: LocalDate, val graceEnd: LocalDate, val feeDate: LocalDate, val fee: Long) {
    companion object {
        /** A fee is added once the bill is more than [graceDays] days past due (same rule as [LateFees.plan]). */
        fun of(month: YearMonth, dueDay: Int, graceDays: Int, type: LateFeeType, value: Long, rent: Long): LateFeeExample {
            val due = month.atDay(dueDay.coerceIn(1, month.lengthOfMonth()))
            val policy = LateFeePolicy(true, graceDays, type, value, month)
            return LateFeeExample(due, due.plusDays(graceDays.toLong()), due.plusDays(graceDays + 1L), LateFees.feeFor(policy, rent))
        }

        const val MIN_GRACE = 0
        const val MAX_GRACE = 15
    }
}

/** "Example: 120 units × ₹8.00 = ₹960" for the meter-rates sheet. */
object MeterExample {
    const val UNITS = 120
    fun line(ratePaise: Long, units: Int = UNITS, unitName: String = "units"): String? =
        if (ratePaise <= 0) null else "$units $unitName × ${rate(ratePaise)} = ${Money.format(ratePaise * units)}"

    /** Rates always show paise: ₹8.00, ₹55.50. */
    fun rate(paise: Long): String = "₹" + Money.groupIndian(paise / 100) + "." + (paise % 100).toString().padStart(2, '0')
}

/** "One lakh eighty-five thousand rupees" under money fields, so a missing zero is obvious. */
object MoneyWords {
    fun hint(text: String): String? {
        val paise = Money.parseRupees(text) ?: return null
        if (paise < 100) return null
        val words = AmountInWords.words(paise / 100).lowercase().replaceFirstChar { it.uppercase() }
        return "$words rupees"
    }
}

/** Search on the Settings page: each row with the words people might type for it. */
object SettingsSearch {
    enum class Entry(val title: String, val keywords: String) {
        BACKUP("Backup", "google drive restore file copy cloud verified"),
        BUSINESS("Business details", "name address phone email pan receipt header pin city"),
        UPI("UPI ID", "qr payment gpay phonepe paytm bank"),
        RECEIPT("Receipt numbering", "prefix number series ssh"),
        LATE_FEE("Late fee", "penalty fine grace overdue"),
        METER("Meter rates", "electricity water kwh unit bescom bill"),
        PROPERTIES("Properties & units", "building house flat floor"),
        REMINDERS("Reminders", "whatsapp message gentle firm alert notification overdue upi"),
        APPEARANCE("Appearance", "theme dark light display size font text"),
        SECURITY("Security", "app lock fingerprint face biometric pin screenshot screen recording privacy recent"),
        HELP("Help & about", "tour sample data version about"),
        DATA("Backup files", "save restore file zip export import"),
    }

    fun matches(query: String): Set<Entry> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return Entry.entries.toSet()
        return Entry.entries.filter { e ->
            val hay = (e.title + " " + e.keywords).lowercase()
            words.all { w -> hay.split(Regex("[^a-z0-9]+")).any { it.startsWith(w) } }
        }.toSet()
    }
}
