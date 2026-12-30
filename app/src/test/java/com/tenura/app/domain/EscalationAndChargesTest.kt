package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Rent increases, extra charges in the ledger, late fees and meter bills. */
class EscalationAndChargesTest {

    private val esc = Escalation(percentBp = 500, everyMonths = 12, firstPeriod = YearMonth.of(2027, 4))
    private val base = Money.rupees(12_000)

    // ---- escalation ----

    @Test fun noIncreaseBeforeFirstPeriod() {
        assertEquals(0, RentEscalation.steps(esc, YearMonth.of(2027, 3)))
        assertEquals(base, RentEscalation.rentFor(base, esc, YearMonth.of(2027, 3)))
        assertEquals(base, RentEscalation.rentFor(base, null, YearMonth.of(2030, 1)))
    }

    @Test fun increasesCompoundEachCycleAndRoundToTenRupees() {
        assertEquals(Money.rupees(12_600), RentEscalation.rentFor(base, esc, YearMonth.of(2027, 4)))
        assertEquals(Money.rupees(12_600), RentEscalation.rentFor(base, esc, YearMonth.of(2028, 3)))
        assertEquals(Money.rupees(13_230), RentEscalation.rentFor(base, esc, YearMonth.of(2028, 4)))
        // 13,230 × 1.05 = 13,891.5 -> ₹13,890
        assertEquals(Money.rupees(13_890), RentEscalation.rentFor(base, esc, YearMonth.of(2029, 4)))
        // 18,333 × 1.05 = 19,249.65 -> ₹19,250
        assertEquals(Money.rupees(19_250), RentEscalation.increase(Money.rupees(18_333), 500))
    }

    @Test fun nextIncreaseAndDefaultFirstPeriod() {
        assertEquals(YearMonth.of(2027, 4) to Money.rupees(12_600), RentEscalation.nextIncrease(base, esc, YearMonth.of(2026, 11)))
        assertEquals(YearMonth.of(2028, 4) to Money.rupees(13_230), RentEscalation.nextIncrease(base, esc, YearMonth.of(2027, 4)))
        assertNull(RentEscalation.nextIncrease(base, null, YearMonth.of(2026, 11)))
        assertEquals(YearMonth.of(2027, 11), RentEscalation.defaultFirstPeriod(LocalDate.of(2026, 11, 15), 12))
        assertEquals("7.5% every 11 months", Escalation(750, 11, YearMonth.of(2027, 1)).summary)
    }

    @Test fun nextAnniversarySkipsPastCycles() {
        // Lease from Jun 2024, yearly: Jun 2025 and Jun 2026 have passed, so the next is Jun 2027.
        assertEquals(YearMonth.of(2027, 6), RentEscalation.nextAnniversary(LocalDate.of(2024, 6, 10), 12, YearMonth.of(2026, 11)))
        assertEquals(YearMonth.of(2027, 11), RentEscalation.nextAnniversary(LocalDate.of(2026, 11, 1), 12, YearMonth.of(2026, 11)))
        val form = LeaseForm(unitId = 1, tenantName = "Asha", phone = "9876543210", startDate = LocalDate.of(2026, 11, 1), rent = "10000", escalationBp = 500, escalationEveryMonths = 11)
        val valid = (LeaseValidator.validate(form) as ValidationResult.Valid).value
        assertEquals(500, valid.escalationBp)
        assertEquals(11, valid.escalationEveryMonths)
    }

    @Test fun billingEngineAppliesTheIncrease() {
        val terms = LeaseTerms(1, LocalDate.of(2027, 2, 1), YearMonth.of(2027, 2), null, base, Money.rupees(500), 5, esc)
        val plan = BillingEngine.plan(listOf(terms), emptySet(), YearMonth.of(2027, 5))
        assertEquals(listOf(base, base, Money.rupees(12_600), Money.rupees(12_600)), plan.map { it.rent })
        assertTrue(plan.all { it.maintenance == Money.rupees(500) })
    }

    @Test fun percentParsingAndLabels() {
        assertEquals(500, Percent.parse("5"))
        assertEquals(250, Percent.parse("2.5 %"))
        assertNull(Percent.parse("0"))
        assertNull(Percent.parse("101"))
        assertNull(Percent.parse("abc"))
        assertEquals("12.75%", Percent.label(1275))
        assertEquals("2.5%", Percent.label(250))
    }

    // ---- extras in the ledger ----

    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val novRent = ChargeLine(1, nov, base, 0, LocalDate.of(2026, 11, 5))
    private val decRent = ChargeLine(2, dec, base, 0, LocalDate.of(2026, 12, 5))
    private val novPower = ExtraChargeLine(7, ExtraKind.ELECTRICITY, nov, Money.rupees(800), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10), "Electricity · Nov 2026")
    private fun pay(id: Long, amount: Long, on: LocalDate) = PaymentLine(id, amount, on, PaymentMode.UPI, "", "R$id", false)

    @Test fun extrasAreOwedAndAllocatedByDueDate() {
        val a = LedgerCalculator.allocate(0, LocalDate.of(2026, 11, 1), listOf(novRent, decRent), listOf(pay(1, Money.rupees(12_500), LocalDate.of(2026, 12, 6))), listOf(novPower))
        assertEquals(listOf(null, null, ExtraKind.ELECTRICITY), a.buckets.map { it.extraKind })
        assertEquals(listOf(nov, dec, nov), a.buckets.map { it.period })
        assertEquals(Money.rupees(12_000), a.buckets[0].paid)
        assertEquals(Money.rupees(500), a.buckets[1].paid)
        assertEquals(base + Money.rupees(800) - Money.rupees(500), a.outstanding)
    }

    @Test fun waivedExtrasDoNotCountButStayInTheStatement() {
        val waived = novPower.copy(waived = true)
        assertEquals(base, LedgerCalculator.balance(0, listOf(novRent), emptyList(), listOf(waived)))
        val entries = LedgerCalculator.statement(0, LocalDate.of(2026, 11, 1), listOf(novRent), emptyList(), listOf(waived))
        assertEquals(listOf(EntryKind.CHARGE, EntryKind.WAIVED), entries.map { it.kind })
        assertEquals(0L, entries[1].amount)
        assertEquals(7L, entries[1].extraId)
    }

    @Test fun monthSummaryIncludesExtrasButNotAdvanceRefunds() {
        val refund = ExtraChargeLine(8, ExtraKind.ADVANCE_REFUND, nov, Money.rupees(300), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 30), "Advance refunded")
        val a = LedgerCalculator.allocate(0, LocalDate.of(2026, 11, 1), listOf(novRent), emptyList(), listOf(novPower, refund))
        val s = PeriodSummaries.forPeriod(nov, listOf(a))
        assertEquals(base + Money.rupees(800), s.expected)
    }

    // ---- late fees ----

    private val policy = LateFeePolicy(true, graceDays = 5, type = LateFeeType.FIXED, value = Money.rupees(500), appliesFrom = nov)

    private fun allocation(vararg payments: PaymentLine, extras: List<ExtraChargeLine> = emptyList()) =
        LedgerCalculator.allocate(0, LocalDate.of(2026, 10, 1), listOf(ChargeLine(0, YearMonth.of(2026, 10), base, 0, LocalDate.of(2026, 10, 5)), novRent), payments.toList(), extras)

    @Test fun lateFeeOnlyAfterGraceAndFromStartMonth() {
        val a = allocation()
        assertTrue(LateFees.plan(policy, listOf(1L to a), emptySet(), LocalDate.of(2026, 11, 10)).isEmpty())
        val planned = LateFees.plan(policy, listOf(1L to a), emptySet(), LocalDate.of(2026, 11, 11))
        // October is before the rule was switched on, so only November gets a fee.
        assertEquals(listOf(nov), planned.map { it.period })
        assertEquals(Money.rupees(500), planned[0].amount)
        assertEquals("LATE_FEE:202611", planned[0].uniqueKey)
        assertEquals("Late fee · Nov 2026", planned[0].title)
    }

    @Test fun lateFeeNotRepeatedNorChargedWhenPaidOrDisabled() {
        val unpaid = allocation()
        val existing = setOf(1L to "LATE_FEE:202611")
        assertTrue(LateFees.plan(policy, listOf(1L to unpaid), existing, LocalDate.of(2026, 11, 20)).isEmpty())
        val paid = allocation(pay(1, base * 2, LocalDate.of(2026, 11, 2)))
        assertTrue(LateFees.plan(policy, listOf(1L to paid), emptySet(), LocalDate.of(2026, 11, 20)).isEmpty())
        assertTrue(LateFees.plan(policy.copy(enabled = false), listOf(1L to unpaid), emptySet(), LocalDate.of(2026, 11, 20)).isEmpty())
    }

    @Test fun lateFeesAreNotChargedOnOtherExtras() {
        val withPower = allocation(pay(1, base * 2, LocalDate.of(2026, 11, 2)), extras = listOf(novPower))
        assertTrue(LateFees.plan(policy, listOf(1L to withPower), emptySet(), LocalDate.of(2026, 12, 31)).isEmpty())
    }

    @Test fun percentLateFeeRoundsToRupee() {
        val pct = policy.copy(type = LateFeeType.PERCENT, value = 200)
        assertEquals(Money.rupees(240), LateFees.feeFor(pct, base))
        assertEquals(Money.rupees(370), LateFees.feeFor(pct, Money.rupees(18_499)))  // 369.98 -> 370
        assertEquals("2% of rent after 5 days grace", pct.summary)
        assertEquals("₹500 after 5 days grace", policy.summary)
    }

    // ---- meter bills ----

    @Test fun meterBillIsUnitsTimesRate() {
        val r = MeterBilling.bill("1200", "1342", 850) as MeterBilling.Result.Ok
        assertEquals(142L, r.unitsUsed)
        assertEquals(Money.rupees(1_207), r.amount) // 142 × 8.50 = 1,207.00
        assertEquals("1200 → 1342 = 142 units × ₹8.50", r.detail)
        val rounded = MeterBilling.bill("0", "3", 833) as MeterBilling.Result.Ok
        assertEquals(Money.rupees(25), rounded.amount) // 24.99 -> 25
    }

    @Test fun meterBillRejectsBadReadings() {
        assertTrue(MeterBilling.bill("", "10", 800) is MeterBilling.Result.Error)
        assertTrue(MeterBilling.bill("100", "90", 800) is MeterBilling.Result.Error)
        assertTrue(MeterBilling.bill("100", "12.5", 800) is MeterBilling.Result.Error)
        assertTrue(MeterBilling.bill("100", "120", 0) is MeterBilling.Result.Error)
        assertTrue(MeterBilling.bill("0", "50000", 800) is MeterBilling.Result.Error)
    }
}
