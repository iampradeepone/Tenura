package com.tenura.app.domain

import java.time.LocalDate

enum class ExpenseCategory(val label: String) {
    REPAIRS("Repairs & maintenance"),
    PROPERTY_TAX("Property tax"),
    ELECTRICITY("Electricity (common areas)"),
    WATER("Water"),
    SOCIETY("Society / association"),
    SALARIES("Salaries (watchman, cleaning)"),
    INSURANCE("Insurance"),
    LOAN_INTEREST("Home loan interest"),
    BROKERAGE("Brokerage / commission"),
    LEGAL("Legal & agreements"),
    OTHER("Other");

    companion object {
        fun fromName(name: String): ExpenseCategory = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

/** An expense already stored. [propertyId] is null for general expenses not tied to one property. */
data class ExpenseLine(
    val id: Long,
    val propertyId: Long?,
    val category: ExpenseCategory,
    val amount: Long,
    val date: LocalDate,
    val mode: PaymentMode,
    val vendor: String = "",
    val note: String = "",
)

enum class ExpenseField { CATEGORY, AMOUNT, DATE }

data class ExpenseForm(
    val id: Long = 0,
    val propertyId: Long? = null,
    val category: ExpenseCategory? = null,
    val amount: String = "",
    val date: LocalDate? = null,
    val mode: PaymentMode = PaymentMode.UPI,
    val vendor: String = "",
    val note: String = "",
)

object ExpenseValidator {
    sealed interface Result {
        data class Ok(val expense: ExpenseLine) : Result
        data class Invalid(val errors: Map<ExpenseField, String>) : Result
    }

    fun validate(form: ExpenseForm, today: LocalDate): Result {
        val errors = linkedMapOf<ExpenseField, String>()
        if (form.category == null) errors[ExpenseField.CATEGORY] = "Choose what this expense was for"
        val amount = Money.parseRupees(form.amount)
        if (amount == null || amount <= 0) errors[ExpenseField.AMOUNT] = "Enter the amount spent"
        if (form.date == null) errors[ExpenseField.DATE] = "Choose the date"
        else if (form.date.isAfter(today)) errors[ExpenseField.DATE] = "Date can't be in the future"
        if (errors.isNotEmpty()) return Result.Invalid(errors)
        return Result.Ok(
            ExpenseLine(
                id = form.id, propertyId = form.propertyId, category = form.category!!, amount = amount!!,
                date = form.date!!, mode = if (form.mode == PaymentMode.DEPOSIT) PaymentMode.CASH else form.mode,
                vendor = form.vendor.trim(), note = form.note.trim(),
            )
        )
    }
}
