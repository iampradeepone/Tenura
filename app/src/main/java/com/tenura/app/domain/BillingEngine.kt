package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * Decides which monthly rent charges must exist.
 *
 * Rules (MVP):
 *  - One charge per lease per month: rent + maintenance, charged in full (no proration).
 *  - Rent includes any agreed automatic increase for that month (see [RentEscalation]).
 *  - Billing starts at the later of the lease start month and the lease's billing-start month.
 *  - Billing continues while the tenant lives there, even after the agreement end date
 *    (11-month agreements often lapse while the tenant stays). It stops after the move-out month.
 *  - The due date is the lease's due day, clamped to the month's length (31 -> 28/29/30 when needed).
 *  - A first month that starts after the due day is due on the move-in date, so a new tenant is never overdue on arrival.
 *  - Already-existing charges are never duplicated, so running this repeatedly is safe.
 *  - Months with nothing to bill (a lease with no maintenance) get no charge at all.
 */
object BillingEngine {

    fun dueDate(period: YearMonth, dueDay: Int): LocalDate =
        period.atDay(dueDay.coerceIn(1, period.lengthOfMonth()))

    /** The due date for a tenancy that began on [startDate]: never before the tenant moved in. */
    fun dueDate(period: YearMonth, dueDay: Int, startDate: LocalDate): LocalDate = maxOf(dueDate(period, dueDay), startDate)

    /** The first bill a new tenancy will get, so the form can say so before saving. */
    data class FirstBill(val period: YearMonth, val amount: Long, val dueDate: LocalDate)

    /** Null when nothing is billed monthly (a lease with no maintenance or parking). */
    fun firstBill(startDate: LocalDate, billingStart: YearMonth?, dueDay: Int, monthly: Long): FirstBill? {
        if (monthly <= 0) return null
        val period = maxOf(YearMonth.from(startDate), billingStart ?: YearMonth.from(startDate))
        return FirstBill(period, monthly, dueDate(period, dueDay, startDate))
    }

    fun firstBillableMonth(terms: LeaseTerms): YearMonth {
        val startMonth = YearMonth.from(terms.startDate)
        return if (terms.billingStart.isAfter(startMonth)) terms.billingStart else startMonth
    }

    fun lastBillableMonth(terms: LeaseTerms, upTo: YearMonth): YearMonth {
        val moveOut = terms.endedOn?.let { YearMonth.from(it) } ?: return upTo
        return if (moveOut.isBefore(upTo)) moveOut else upTo
    }

    fun plan(leases: List<LeaseTerms>, existing: Set<ChargeKey>, upTo: YearMonth): List<PlannedCharge> {
        val result = mutableListOf<PlannedCharge>()
        for (terms in leases) {
            var month = firstBillableMonth(terms)
            val last = lastBillableMonth(terms, upTo)
            while (!month.isAfter(last)) {
                // A lease (one-time lease amount) may have nothing billed monthly: no empty ₹0 bills.
                val monthly = RentEscalation.rentFor(terms.rent, terms.escalation, month) + terms.maintenance
                if (monthly > 0 && ChargeKey(terms.leaseId, month) !in existing) {
                    result += PlannedCharge(
                        leaseId = terms.leaseId,
                        period = month,
                        rent = RentEscalation.rentFor(terms.rent, terms.escalation, month),
                        maintenance = terms.maintenance,
                        dueDate = dueDate(month, terms.dueDay, terms.startDate),
                    )
                }
                month = month.plusMonths(1)
            }
        }
        return result
    }
}
