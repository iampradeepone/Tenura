package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * The two ways a home is let out in India.
 *
 * - [RENTAL]: a rental (leave-and-licence) agreement, usually 11 months. The tenant pays rent every month and a
 *   refundable security deposit (typically 2–10 months' rent) up front.
 * - [LEASE]: a lease (the "bhogya" / lump-sum lease common in Karnataka, Tamil Nadu and Kerala). The tenant pays one
 *   large lease amount up front, pays no monthly rent, and gets the whole amount back when they leave. Usually 2–3
 *   years. Maintenance and parking can still be billed monthly.
 */
enum class TenancyType(val label: String, val short: String, val explainer: String) {
    RENTAL("Rental", "Monthly rent", "Rent every month, plus a refundable security deposit."),
    LEASE("Lease", "Lease", "One-time lease amount, refunded in full when the tenant leaves. No monthly rent.");

    /** What the refundable amount is called. */
    val depositLabel: String get() = if (this == LEASE) "Lease amount" else "Security deposit"

    /** Usual agreement length in months: 11 for a rental agreement, 36 for a lease. */
    val defaultMonths: Int get() = if (this == LEASE) 36 else 11

    companion object {
        fun fromName(name: String?): TenancyType = entries.firstOrNull { it.name == name } ?: RENTAL
    }
}

enum class OccupationType(val label: String) {
    EMPLOYED("Salaried"), SELF_EMPLOYED("Business / self-employed"), STUDENT("Student"), OTHER("Other");

    companion object {
        fun fromName(name: String?): OccupationType? = entries.firstOrNull { it.name == name }
    }
}

/** Everything about a tenant beyond name and phone. All optional. */
data class TenantDetails(
    val email: String = "",
    val alternatePhone: String = "",
    val pan: String = "",
    val occupation: OccupationType? = null,
    /** Employer, business or college name. */
    val occupationDetail: String = "",
    val permanentAddress: String = "",
    val emergencyName: String = "",
    val emergencyRelation: String = "",
    val emergencyPhone: String = "",
) {
    val hasEmergencyContact: Boolean get() = emergencyName.isNotBlank() && emergencyPhone.isNotBlank()
    val hasContactDetails: Boolean get() = permanentAddress.isNotBlank() && (email.isNotBlank() || alternatePhone.isNotBlank())

    companion object {
        /** One-tap choices for the emergency contact's relation. */
        val relations = listOf("Father", "Mother", "Spouse", "Brother", "Sister", "Friend", "Employer")
    }
}

// ------------------------------------------------------------------ identity numbers

object Pan {
    private val pattern = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")

    /** Upper-case, no spaces: "abcde 1234 f" → "ABCDE1234F". */
    fun clean(input: String): String = input.uppercase().filter { it.isLetterOrDigit() }.take(10)

    fun isValid(input: String): Boolean = pattern.matches(clean(input))
}

object Email {
    private val pattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    fun isValid(input: String): Boolean = pattern.matches(input.trim())

    sealed interface Result {
        data object Empty : Result
        data object Valid : Result
        data class Invalid(val message: String, val suggestion: String? = null) : Result
    }

    private val COM_DOMAINS = setOf("gmail", "yahoo", "outlook", "hotmail", "rediffmail", "icloud")
    private val TYPOS = mapOf("gmial" to "gmail", "gamil" to "gmail", "gmai" to "gmail", "gnail" to "gmail", "yaho" to "yahoo", "hotmial" to "hotmail", "outlok" to "outlook")

    fun check(input: String): Result {
        val e = input.trim()
        if (e.isEmpty()) return Result.Empty
        if ('@' !in e) return Result.Invalid("An email needs an @")
        val (user, domain) = e.substringBeforeLast('@') to e.substringAfterLast('@').lowercase()
        val base = domain.substringBefore('.')
        val fixedBase = TYPOS[base] ?: base
        val suggestion = when {
            '.' !in domain && fixedBase in COM_DOMAINS -> "$user@$fixedBase.com"
            fixedBase != base -> "$user@" + domain.replaceFirst(base, fixedBase)
            domain.endsWith(".con") || domain.endsWith(".cmo") -> "$user@" + domain.dropLast(4) + ".com"
            else -> null
        }
        if (suggestion != null) return Result.Invalid((if ('.' !in domain) "Looks incomplete — did" else "Did") + " you mean $suggestion?", suggestion)
        return if (isValid(e)) Result.Valid else Result.Invalid("Check the email address")
    }
}

// ------------------------------------------------------------------ vehicles & parking

enum class VehicleType(val label: String, val short: String) {
    TWO_WHEELER("Two-wheeler", "2W"), FOUR_WHEELER("Four-wheeler", "4W"), OTHER("Other", "Other");

    companion object {
        fun fromName(name: String?): VehicleType = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

data class Vehicle(val id: Long, val leaseId: Long, val type: VehicleType, val number: String, val slot: String = "")

/** A vehicle being typed in a form. */
data class VehicleDraft(val type: VehicleType = VehicleType.TWO_WHEELER, val number: String = "", val slot: String = "")

/** Indian registration numbers. */
object VehicleNumber {
    private val standard = Regex("^([A-Z]{2})([0-9]{1,2})([A-Z]{0,3})([0-9]{1,4})$")
    private val bharat = Regex("^([0-9]{2})BH([0-9]{4})([A-Z]{1,2})$")

    /**
     * Formats while keeping what was typed: "ka01ab1234" → "KA 01 AB 1234", "ka5mx99" → "KA 05 MX 0099",
     * "22bh1234aa" → "22 BH 1234 AA". Anything that isn't a recognisable number is just upper-cased.
     */
    fun format(input: String): String {
        val raw = input.uppercase().filter { it.isLetterOrDigit() }
        standard.matchEntire(raw)?.let { m ->
            val (state, rto, series, num) = m.destructured
            return listOf(state, rto.padStart(2, '0'), series, num.padStart(4, '0')).filter { it.isNotEmpty() }.joinToString(" ")
        }
        bharat.matchEntire(raw)?.let { m ->
            val (year, num, letters) = m.destructured
            return "$year BH $num $letters"
        }
        return input.trim().uppercase()
    }

    fun isValid(input: String): Boolean {
        val raw = input.uppercase().filter { it.isLetterOrDigit() }
        return standard.matches(raw) || bharat.matches(raw)
    }
}

/**
 * Monthly parking charges, billed as their own line ("Parking · KA 01 AB 1234") so they show separately on the
 * statement and can be waived. Rules:
 * - billed for every month the tenant lives there, from [ParkingTerms.from] (the month parking was taken);
 * - due the same day as rent; months already billed keep their amount;
 * - never added twice for a month.
 */
object ParkingBilling {
    data class ParkingTerms(val leaseId: Long, val terms: LeaseTerms, val amount: Long, val from: YearMonth, val detail: String)

    fun plan(leases: List<ParkingTerms>, existingKeys: Set<Pair<Long, String?>>, upTo: YearMonth, today: LocalDate): List<PlannedExtra> {
        val result = mutableListOf<PlannedExtra>()
        for (p in leases) {
            if (p.amount <= 0) continue
            val first = maxOf(BillingEngine.firstBillableMonth(p.terms), p.from)
            val last = BillingEngine.lastBillableMonth(p.terms, upTo)
            var month = first
            while (!month.isAfter(last)) {
                val key = ExtraKeys.key(ExtraKind.PARKING, month)
                if ((p.leaseId to key) !in existingKeys) {
                    val chargedOn = minOf(month.atDay(1), today)
                    result += PlannedExtra(
                        leaseId = p.leaseId, kind = ExtraKind.PARKING, period = month, amount = p.amount,
                        chargedOn = chargedOn, dueDate = BillingEngine.dueDate(month, p.terms.dueDay, p.terms.startDate),
                        title = "Parking · " + Periods.shortLabel(month), detail = p.detail,
                    )
                }
                month = month.plusMonths(1)
            }
        }
        return result
    }

    /** "KA 01 AB 1234, KA 05 MX 0099" */
    fun detail(vehicles: List<Vehicle>): String = when {
        vehicles.isEmpty() -> ""
        else -> vehicles.joinToString(", ") { it.number }
    }
}

// ------------------------------------------------------------------ editing an existing tenancy

enum class TenancyField { NAME, PHONE, ALT_PHONE, EMAIL, PAN, EMERGENCY_PHONE, RENT, MAINTENANCE, DEPOSIT, DUE_DAY, END, PARKING, VEHICLE }

/** Raw text from the "Edit tenant" screen. */
data class TenancyEditForm(
    val type: TenancyType = TenancyType.RENTAL,
    val name: String = "",
    val phone: String = "",
    val idProof: String = "",
    val details: TenantDetails = TenantDetails(),
    val rent: String = "",
    val maintenance: String = "",
    val deposit: String = "",
    val dueDay: String = "",
    val endDate: LocalDate? = null,
    val parking: String = "",
    val vehicles: List<VehicleDraft> = emptyList(),
)

data class ValidTenancyEdit(
    val name: String,
    val phone: String,
    val idProof: String,
    val details: TenantDetails,
    val rent: Long,
    val maintenance: Long,
    val deposit: Long,
    val dueDay: Int,
    val endDate: LocalDate?,
    val parking: Long,
    val vehicles: List<VehicleDraft>,
)

object TenancyValidator {
    sealed interface Result {
        data class Ok(val value: ValidTenancyEdit) : Result
        data class Invalid(val errors: Map<TenancyField, String>) : Result
    }

    /** Validates the optional details; shared by "Add tenant" and "Edit tenant". Returns cleaned details. */
    fun details(d: TenantDetails, errors: MutableMap<TenancyField, String>): TenantDetails {
        val alt = if (d.alternatePhone.isBlank()) "" else Phone.normalize(d.alternatePhone)
        if (alt == null) errors[TenancyField.ALT_PHONE] = "Enter a valid 10-digit mobile number or leave empty"
        if (d.email.isNotBlank() && !Email.isValid(d.email)) errors[TenancyField.EMAIL] = "Enter a valid email or leave empty"
        if (d.pan.isNotBlank() && !Pan.isValid(d.pan)) errors[TenancyField.PAN] = "PAN looks like ABCDE1234F"
        val emergency = if (d.emergencyPhone.isBlank()) "" else Phone.normalize(d.emergencyPhone)
        if (emergency == null) errors[TenancyField.EMERGENCY_PHONE] = "Enter a valid 10-digit mobile number or leave empty"
        return d.copy(
            email = d.email.trim(),
            alternatePhone = alt.orEmpty(),
            pan = if (d.pan.isBlank()) "" else Pan.clean(d.pan),
            occupationDetail = d.occupationDetail.trim(),
            permanentAddress = d.permanentAddress.trim(),
            emergencyName = SmartSuggest.tidyName(d.emergencyName),
            emergencyRelation = d.emergencyRelation.trim(),
            emergencyPhone = emergency.orEmpty(),
        )
    }

    /** Validates vehicles: blank rows are dropped, numbers are formatted. */
    fun vehicles(list: List<VehicleDraft>, errors: MutableMap<TenancyField, String>): List<VehicleDraft> {
        val kept = list.filter { it.number.isNotBlank() }
        if (kept.any { !VehicleNumber.isValid(it.number) }) errors[TenancyField.VEHICLE] = "Vehicle numbers look like KA 01 AB 1234"
        return kept.map { it.copy(number = VehicleNumber.format(it.number), slot = it.slot.trim()) }
    }

    fun validate(form: TenancyEditForm, startDate: LocalDate): Result {
        val errors = linkedMapOf<TenancyField, String>()
        val name = SmartSuggest.tidyName(form.name)
        if (name.length < 2) errors[TenancyField.NAME] = "Enter the tenant's name"
        val phone = Phone.normalize(form.phone)
        if (phone == null) errors[TenancyField.PHONE] = "Enter a valid 10-digit mobile number"
        val details = details(form.details, errors)

        val rent = if (form.type == TenancyType.LEASE) 0L else Money.parseRupees(form.rent)
        if (form.type == TenancyType.RENTAL && (rent == null || rent <= 0)) errors[TenancyField.RENT] = "Enter the monthly rent"
        val maintenance = if (form.maintenance.isBlank()) 0L else Money.parseRupees(form.maintenance)
        if (maintenance == null) errors[TenancyField.MAINTENANCE] = "Enter a valid amount or leave empty"
        val deposit = if (form.deposit.isBlank()) 0L else Money.parseRupees(form.deposit)
        if (deposit == null) errors[TenancyField.DEPOSIT] = "Enter a valid amount or leave empty"
        else if (form.type == TenancyType.LEASE && deposit <= 0) errors[TenancyField.DEPOSIT] = "Enter the lease amount"
        val dueDay = form.dueDay.trim().toIntOrNull()
        if (dueDay == null || dueDay !in 1..31) errors[TenancyField.DUE_DAY] = "Due day must be between 1 and 31"
        if (form.endDate != null && !form.endDate.isAfter(startDate)) errors[TenancyField.END] = "End date must be after the move-in date"
        val parking = if (form.parking.isBlank()) 0L else Money.parseRupees(form.parking)
        if (parking == null) errors[TenancyField.PARKING] = "Enter a valid amount or leave empty"
        val vehicles = vehicles(form.vehicles, errors)

        if (errors.isNotEmpty()) return Result.Invalid(errors)
        return Result.Ok(
            ValidTenancyEdit(name, phone!!, form.idProof.trim(), details, rent!!, maintenance!!, deposit!!, dueDay!!, form.endDate, parking!!, vehicles)
        )
    }
}
