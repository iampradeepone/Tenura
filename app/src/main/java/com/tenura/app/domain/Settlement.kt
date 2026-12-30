package com.tenura.app.domain

/** Something taken out of the security deposit at move-out (painting, repairs, final electricity bill …). */
data class Deduction(val label: String, val amount: Long)

/**
 * Outcome of settling a security deposit.
 *
 * In the tenant's ledger this becomes: deductions (+), an "Adjusted from deposit" payment (−[adjusted])
 * and, if the tenant had paid in advance, an "Advance refunded" entry (+[advanceReturned]),
 * leaving a final balance of exactly [stillOwed].
 */
data class SettlementResult(
    val deposit: Long,
    /** Unpaid rent and charges at move-out. */
    val dues: Long,
    /** Money the tenant had paid in advance. */
    val advance: Long,
    val deductions: Long,
    /** Taken from the deposit to clear dues and deductions. */
    val adjusted: Long,
    /** Advance given back on top of the deposit. */
    val advanceReturned: Long,
    /** Still to be collected from the tenant when the deposit didn't cover everything. */
    val stillOwed: Long,
) {
    /** Total to hand back to the tenant. */
    val refund: Long get() = deposit - adjusted + advanceReturned
}

object DepositSettlement {

    /** Quick picks offered on the settlement screen. */
    val commonDeductions = listOf("Painting", "Cleaning", "Repairs & damages", "Final electricity bill", "Keys / locks")

    /**
     * @param balance the tenant's balance at move-out: positive = owes, negative = paid in advance.
     */
    fun compute(deposit: Long, balance: Long, deductions: List<Deduction>): SettlementResult {
        require(deposit >= 0) { "deposit must not be negative" }
        val dues = balance.coerceAtLeast(0)
        val advance = (-balance).coerceAtLeast(0)
        val deducted = deductions.sumOf { it.amount }
        val netClaim = dues + deducted - advance
        return if (netClaim <= 0) {
            SettlementResult(deposit, dues, advance, deducted, adjusted = 0, advanceReturned = -netClaim, stillOwed = 0)
        } else {
            val adjusted = minOf(deposit, netClaim)
            SettlementResult(deposit, dues, advance, deducted, adjusted = adjusted, advanceReturned = 0, stillOwed = netClaim - adjusted)
        }
    }

    sealed interface Parsed {
        data class Ok(val deductions: List<Deduction>) : Parsed
        data class Error(val message: String) : Parsed
    }

    /** Turns the form rows (label, amount text) into deductions. Fully blank rows are ignored. */
    fun parse(rows: List<Pair<String, String>>): Parsed {
        val result = mutableListOf<Deduction>()
        rows.forEachIndexed { i, (label, amountText) ->
            if (label.isBlank() && amountText.isBlank()) return@forEachIndexed
            val amount = Money.parseRupees(amountText)
            if (amount == null || amount <= 0) return Parsed.Error("Enter an amount for deduction ${i + 1}")
            if (label.isBlank()) return Parsed.Error("Say what deduction ${i + 1} is for")
            result += Deduction(label.trim(), amount)
        }
        return Parsed.Ok(result)
    }
}
