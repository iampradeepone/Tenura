package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** "1 unit", "3 units", "1 property", "2 properties". */
object Words {
    fun plural(n: Int, singular: String, plural: String = defaultPlural(singular)): String = "$n " + if (n == 1) singular else plural

    private fun defaultPlural(word: String): String = when {
        word.endsWith("y") && word.length > 1 && word[word.length - 2] !in "aeiou" -> word.dropLast(1) + "ies"
        word.endsWith("s") || word.endsWith("x") || word.endsWith("ch") || word.endsWith("sh") -> word + "es"
        else -> word + "s"
    }
}

/**
 * Local, on-device suggestions that save typing. Everything here learns only from the owner's own records
 * already on the phone; nothing is sent anywhere.
 */
object SmartSuggest {

    // ------------------------------------------------------------------ names & references

    /**
     * Tidies a typed name: trims, collapses spaces, and capitalises words typed all in lower or all in upper case
     * ("ramesh KUMAR" → "Ramesh Kumar"). Mixed-case words are kept as typed ("McDonald", "DSouza"), and
     * initials stay upper case ("k.r. rao" → "K.R. Rao").
     */
    fun tidyName(raw: String): String = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { word ->
        val letters = word.filter { it.isLetter() }
        val mixed = letters.any { it.isUpperCase() } && letters.any { it.isLowerCase() }
        when {
            mixed -> word
            word.contains('.') -> word.uppercase()
            else -> word.lowercase().split('-').joinToString("-") { part -> part.replaceFirstChar { it.uppercase() } }
        }
    }

    /**
     * Finds a payment reference in copied text, e.g. a bank SMS or a UPI app's "copy transaction ID".
     * UPI: the 12-digit UTR/RRN. Bank: an IMPS/NEFT/RTGS reference of 10–22 letters and digits containing digits.
     * Returns null when nothing looks like a reference (so a random clipboard isn't offered).
     */
    fun extractReference(text: String?, mode: PaymentMode): String? {
        if (text.isNullOrBlank() || text.length > 600) return null
        val utr = Regex("(?<![A-Za-z0-9])[0-9]{12}(?![A-Za-z0-9])").find(text)?.value
        return when (mode) {
            PaymentMode.UPI -> utr
            PaymentMode.BANK -> utr ?: Regex("(?<![A-Za-z0-9])(?=[A-Za-z0-9]*[0-9])(?=[A-Za-z0-9]*[A-Za-z])[A-Za-z0-9]{10,22}(?![A-Za-z0-9])")
                .findAll(text).map { it.value }.firstOrNull { it.count(Char::isDigit) >= 4 }?.uppercase()
            else -> null
        }
    }

    // ------------------------------------------------------------------ payments

    /**
     * The way this tenant usually pays: the most common mode among their last [window] payments
     * (ties go to the most recent). Falls back to UPI, the most common mode in India.
     */
    fun usualMode(payments: List<PaymentLine>, window: Int = 6): PaymentMode {
        val recent = payments.filter { !it.reversed && it.mode in PaymentMode.selectable }.sortedByDescending { it.paidOn }.take(window)
        if (recent.isEmpty()) return PaymentMode.UPI
        val counts = recent.groupingBy { it.mode }.eachCount()
        val best = counts.values.max()
        return recent.first { counts[it.mode] == best }.mode
    }

    // ------------------------------------------------------------------ new tenant

    /** A rent figure offered as a one-tap chip, with where it came from. */
    data class RentHint(val label: String, val amount: Long)

    /** Defaults for a new tenant in [unit], learned from the owner's other leases. */
    data class LeaseDefaults(
        val rentHints: List<RentHint>,
        val maintenance: Long?,
        val dueDay: Int,
        val depositMonths: Int?,
    )

    /**
     * Suggestions for a new lease:
     * - rent: what the last tenant of this unit paid at the end, and the typical rent of the same unit type in the
     *   same property (median of active leases);
     * - maintenance: the amount most leases in the property use;
     * - due day: the day most of the owner's leases use (5th if none);
     * - deposit: the most common deposit-to-rent multiple (2, 3, 6 or 10 months).
     */
    fun leaseDefaults(unit: UnitInfo, units: List<UnitInfo>, leases: List<LeaseInfo>, today: LocalDate = LocalDate.now()): LeaseDefaults {
        val unitById = units.associateBy { it.id }
        val month = YearMonth.from(today)
        val hints = mutableListOf<RentHint>()

        leases.filter { it.unitId == unit.id && !it.isActive }.maxByOrNull { it.endedOn!! }?.let { last ->
            val lastRent = last.rentFor(YearMonth.from(last.endedOn!!))
            if (lastRent > 0) hints += RentHint("Last tenant", lastRent)
        }
        val similar = leases.filter { l ->
            l.isActive && l.unitId != unit.id && unitById[l.unitId]?.let { it.propertyId == unit.propertyId && it.type == unit.type } == true
        }.map { it.rentFor(month) }.filter { it > 0 }.sorted()
        if (similar.isNotEmpty()) {
            val median = similar[similar.size / 2]
            if (hints.none { it.amount == median }) hints += RentHint("Similar ${unit.type.label}", median)
        }

        val inProperty = leases.filter { l -> l.isActive && unitById[l.unitId]?.propertyId == unit.propertyId }
        val maintenance = inProperty.map { it.maintenance }.filter { it > 0 }.mostCommon()
        val dueDay = leases.filter { it.isActive }.map { it.dueDay }.mostCommon() ?: 5
        val depositMonths = leases.filter { it.rent > 0 && it.deposit > 0 }
            .mapNotNull { l -> listOf(2, 3, 6, 10).firstOrNull { m -> l.deposit == l.rent * m } }
            .mostCommon()
        return LeaseDefaults(hints, maintenance, dueDay, depositMonths)
    }

    // ------------------------------------------------------------------ expenses

    /** What the owner last recorded for a vendor, used to fill the rest of the form after picking it. */
    data class VendorFill(val vendor: String, val category: ExpenseCategory, val mode: PaymentMode, val amount: Long, val propertyId: Long?)

    /**
     * Vendors matching what's typed so far (start of any word, case-insensitive), most used first, then most
     * recent. With nothing typed, the most used vendors. Exact matches of the typed text are left out.
     */
    fun vendors(expenses: List<ExpenseLine>, typed: String, limit: Int = 4): List<VendorFill> {
        val q = typed.trim().lowercase()
        return expenses.filter { it.vendor.isNotBlank() }
            .groupBy { it.vendor.trim().lowercase() }
            .filterKeys { key -> q.isEmpty() || (key != q && (key.startsWith(q) || key.split(' ').any { it.startsWith(q) })) }
            .values
            .sortedWith(compareByDescending<List<ExpenseLine>> { it.size }.thenByDescending { list -> list.maxOf { it.date } })
            .take(limit)
            .map { list -> list.maxBy { it.date }.let { VendorFill(it.vendor.trim(), it.category, it.mode, it.amount, it.propertyId) } }
    }

    /**
     * Monthly expenses that are due again: the same vendor and category recorded in at least two of the last three
     * months, but not yet this month (watchman salary, society charges, cleaning). Most recent first.
     */
    fun dueAgain(expenses: List<ExpenseLine>, today: LocalDate = LocalDate.now(), limit: Int = 3): List<VendorFill> {
        val thisMonth = YearMonth.from(today)
        val lastThree = (1L..3L).map { thisMonth.minusMonths(it) }.toSet()
        return expenses.filter { it.vendor.isNotBlank() }
            .groupBy { it.vendor.trim().lowercase() to it.category }
            .values
            .filter { list ->
                val months = list.map { YearMonth.from(it.date) }.toSet()
                months.count { it in lastThree } >= 2 && thisMonth !in months
            }
            .map { list -> list.maxBy { it.date } }
            .sortedByDescending { it.date }
            .take(limit)
            .map { VendorFill(it.vendor.trim(), it.category, it.mode, it.amount, it.propertyId) }
    }

    /** The category picked most often, so it can be shown first. */
    fun categoriesByUse(expenses: List<ExpenseLine>): List<ExpenseCategory> {
        val counts = expenses.groupingBy { it.category }.eachCount()
        return ExpenseCategory.entries.sortedWith(compareByDescending<ExpenseCategory> { counts[it] ?: 0 }.thenBy { it.ordinal })
    }

    private fun <T> List<T>.mostCommon(): T? =
        if (isEmpty()) null else groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<T, Int>> { it.value }.thenBy { indexOf(it.key) }).first().key
}
