package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

object Phone {
    /**
     * Normalises an Indian mobile number to 10 digits.
     * Accepts "98765 43210", "+91 98765-43210", "09876543210". Returns null when invalid.
     */
    fun normalize(input: String): String? {
        var digits = input.filter { it.isDigit() }
        if (digits.length == 12 && digits.startsWith("91")) digits = digits.drop(2)
        if (digits.length == 11 && digits.startsWith("0")) digits = digits.drop(1)
        if (digits.length != 10) return null
        if (digits.first() !in '6'..'9') return null
        return digits
    }

    /** "+91 98765 43210" */
    fun display(tenDigits: String): String =
        if (tenDigits.length == 10) "+91 " + tenDigits.take(5) + " " + tenDigits.drop(5) else tenDigits
}

enum class LeaseField { UNIT, NAME, PHONE, START, END, RENT, MAINTENANCE, DEPOSIT, DUE_DAY, BILLING_START, OPENING, ALT_PHONE, EMAIL, PAN, EMERGENCY_PHONE, PARKING, VEHICLE }

/** Raw text from the "Add tenant & lease" form. */
data class LeaseForm(
    val unitId: Long? = null,
    val tenantName: String = "",
    val phone: String = "",
    val idProof: String = "",
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val rent: String = "",
    val maintenance: String = "",
    val deposit: String = "",
    val dueDay: String = "5",
    val billingStart: YearMonth? = null,
    val openingBalance: String = "",
    /** Automatic increase in basis points (0 = none). */
    val escalationBp: Int = 0,
    val escalationEveryMonths: Int = 12,
    /** Rental (monthly rent) or lease (one-time lease amount, kept in [deposit]). */
    val type: TenancyType = TenancyType.RENTAL,
    val details: TenantDetails = TenantDetails(),
    /** Parking charge per month (empty = none) and the tenant's vehicles. */
    val parking: String = "",
    val vehicles: List<VehicleDraft> = emptyList(),
) {
    /** The owner has typed something worth keeping. Values the app fills in by itself don't count. */
    val hasInput: Boolean
        get() = listOf(tenantName, phone, idProof, rent, maintenance, deposit, openingBalance, parking).any { it.isNotBlank() } ||
            escalationBp != 0 || details != TenantDetails() || vehicles.isNotEmpty()
}

/** Validated, typed values ready to save. */
data class ValidLease(
    val unitId: Long,
    val tenantName: String,
    val phone: String,
    val idProof: String,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val rent: Long,
    val maintenance: Long,
    val deposit: Long,
    val dueDay: Int,
    val billingStart: YearMonth,
    val openingBalance: Long,
    val escalationBp: Int = 0,
    val escalationEveryMonths: Int = 12,
    val type: TenancyType = TenancyType.RENTAL,
    val details: TenantDetails = TenantDetails(),
    val parking: Long = 0,
    val vehicles: List<VehicleDraft> = emptyList(),
)

sealed interface ValidationResult {
    data class Valid(val value: ValidLease) : ValidationResult
    data class Invalid(val errors: Map<LeaseField, String>) : ValidationResult
}

object LeaseValidator {

    fun validate(form: LeaseForm): ValidationResult {
        val errors = linkedMapOf<LeaseField, String>()

        if (form.unitId == null) errors[LeaseField.UNIT] = "Choose a unit"
        val name = form.tenantName.trim().replace(Regex("\\s+"), " ")
        if (name.length < 2) errors[LeaseField.NAME] = "Enter the tenant's name"
        val phone = Phone.normalize(form.phone)
        if (phone == null) errors[LeaseField.PHONE] = "Enter a valid 10-digit mobile number"
        if (form.startDate == null) errors[LeaseField.START] = "Choose the move-in date"
        if (form.startDate != null && form.endDate != null && !form.endDate.isAfter(form.startDate)) {
            errors[LeaseField.END] = "End date must be after the start date"
        }

        // A lease has no monthly rent: the tenant pays one lease amount (kept as the deposit) up front.
        val lease = form.type == TenancyType.LEASE
        val rent = if (lease) 0L else Money.parseRupees(form.rent)
        if (!lease && (rent == null || rent <= 0)) errors[LeaseField.RENT] = "Enter the monthly rent"
        val maintenance = if (form.maintenance.isBlank()) 0L else Money.parseRupees(form.maintenance)
        if (maintenance == null) errors[LeaseField.MAINTENANCE] = "Enter a valid amount or leave empty"
        val deposit = if (form.deposit.isBlank()) 0L else Money.parseRupees(form.deposit)
        if (deposit == null) errors[LeaseField.DEPOSIT] = "Enter a valid amount or leave empty"
        else if (lease && deposit <= 0) errors[LeaseField.DEPOSIT] = "Enter the lease amount"
        val parking = if (form.parking.isBlank()) 0L else Money.parseRupees(form.parking)
        if (parking == null) errors[LeaseField.PARKING] = "Enter a valid amount or leave empty"
        val more = linkedMapOf<TenancyField, String>()
        val details = TenancyValidator.details(form.details, more)
        val vehicles = TenancyValidator.vehicles(form.vehicles, more)
        more.forEach { (field, message) -> errors[LeaseField.valueOf(field.name)] = message }
        val opening = if (form.openingBalance.isBlank()) 0L else Money.parseRupees(form.openingBalance)
        if (opening == null) errors[LeaseField.OPENING] = "Enter a valid amount or leave empty"

        val dueDay = form.dueDay.trim().toIntOrNull()
        if (dueDay == null || dueDay !in 1..31) errors[LeaseField.DUE_DAY] = "Due day must be between 1 and 31"

        val billingStart = form.billingStart ?: form.startDate?.let { YearMonth.from(it) }
        if (billingStart != null && form.startDate != null && billingStart.isBefore(YearMonth.from(form.startDate))) {
            errors[LeaseField.BILLING_START] = "Billing cannot start before the move-in month"
        }

        if (errors.isNotEmpty()) return ValidationResult.Invalid(errors)
        return ValidationResult.Valid(
            ValidLease(
                unitId = form.unitId!!,
                tenantName = name,
                phone = phone!!,
                idProof = form.idProof.trim(),
                startDate = form.startDate!!,
                endDate = form.endDate,
                rent = rent!!,
                maintenance = maintenance!!,
                deposit = deposit!!,
                dueDay = dueDay!!,
                billingStart = billingStart!!,
                openingBalance = opening!!,
                escalationBp = if (lease) 0 else form.escalationBp.coerceIn(0, 5_000),
                escalationEveryMonths = form.escalationEveryMonths.coerceIn(1, 60),
                type = form.type,
                details = details,
                parking = parking!!,
                vehicles = vehicles,
            )
        )
    }

    /** Typical Indian agreement: 11 months for a rental, 3 years for a lease, ending the day before. */
    fun defaultEndDate(start: LocalDate, type: TenancyType = TenancyType.RENTAL): LocalDate =
        start.plusMonths(type.defaultMonths.toLong()).minusDays(1)
}

object PaymentValidator {
    const val AMOUNT_TOO_LARGE = "That amount is too large. Check the number of zeros."

    sealed interface Result {
        data class Ok(val amount: Long) : Result
        data class Error(val message: String) : Result
    }

    fun validate(amountText: String, mode: PaymentMode, reference: String, paidOn: LocalDate?, today: LocalDate): Result {
        if (Money.isTooLarge(amountText)) return Result.Error(AMOUNT_TOO_LARGE)
        val amount = Money.parseRupees(amountText) ?: return Result.Error("Enter the amount received")
        if (amount <= 0) return Result.Error("Amount must be more than ₹0")
        if (paidOn == null) return Result.Error("Choose the date received")
        if (paidOn.isAfter(today)) return Result.Error("Date received cannot be in the future")
        if (mode == PaymentMode.CHEQUE && reference.isBlank()) return Result.Error("Enter the cheque number")
        return Result.Ok(amount)
    }
}
