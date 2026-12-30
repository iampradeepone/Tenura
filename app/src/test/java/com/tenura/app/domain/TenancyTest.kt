package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Rental vs lease, tenant details, vehicles & parking, editing a tenancy, and reminder settings. */
class TenancyTest {
    private val today = LocalDate.of(2026, 11, 30)

    // ------------------------------------------------------------ rental vs lease

    @Test fun typesCarryTheirIndianDefaults() {
        assertEquals("Security deposit", TenancyType.RENTAL.depositLabel)
        assertEquals("Lease amount", TenancyType.LEASE.depositLabel)
        assertEquals(LocalDate.of(2027, 10, 31), LeaseValidator.defaultEndDate(LocalDate.of(2026, 12, 1)))
        assertEquals(LocalDate.of(2029, 11, 30), LeaseValidator.defaultEndDate(LocalDate.of(2026, 12, 1), TenancyType.LEASE))
        assertEquals(TenancyType.RENTAL, TenancyType.fromName(null))
        assertEquals(TenancyType.LEASE, TenancyType.fromName("LEASE"))
    }

    private fun form(type: TenancyType, rent: String = "", deposit: String = "") = LeaseForm(
        unitId = 1, tenantName = "Arjun Shetty", phone = "9845012311", startDate = today, endDate = null,
        rent = rent, deposit = deposit, dueDay = "5", billingStart = YearMonth.from(today), type = type, escalationBp = 500,
    )

    @Test fun aLeaseNeedsALeaseAmountButNoRent() {
        val missing = LeaseValidator.validate(form(TenancyType.LEASE)) as ValidationResult.Invalid
        assertEquals("Enter the lease amount", missing.errors[LeaseField.DEPOSIT])
        assertFalse(missing.errors.containsKey(LeaseField.RENT))
        val ok = (LeaseValidator.validate(form(TenancyType.LEASE, rent = "18000", deposit = "800000")) as ValidationResult.Valid).value
        assertEquals(0L, ok.rent)                 // any rent typed before switching is ignored
        assertEquals(Money.rupees(8_00_000), ok.deposit)
        assertEquals(0, ok.escalationBp)          // no rent, so no rent increase
        assertEquals(TenancyType.LEASE, ok.type)
    }

    @Test fun aRentalStillNeedsRent() {
        val r = LeaseValidator.validate(form(TenancyType.RENTAL, deposit = "50000")) as ValidationResult.Invalid
        assertEquals("Enter the monthly rent", r.errors[LeaseField.RENT])
    }

    @Test fun nothingIsBilledForALeaseWithoutMaintenance() {
        val lease = LeaseTerms(1, LocalDate.of(2026, 9, 1), YearMonth.of(2026, 9), null, 0, 0, 5)
        assertTrue(BillingEngine.plan(listOf(lease), emptySet(), YearMonth.of(2026, 11)).isEmpty())
        val withMaintenance = lease.copy(maintenance = Money.rupees(1_000))
        assertEquals(3, BillingEngine.plan(listOf(withMaintenance), emptySet(), YearMonth.of(2026, 11)).size)
    }

    @Test fun monthlyTotalIncludesParking() {
        val l = LeaseInfo(1, 1, 1, today, null, null, YearMonth.from(today), Money.rupees(18_000), Money.rupees(1_500), 0, 5, 0, parking = Money.rupees(1_000))
        assertEquals(Money.rupees(20_500), l.monthlyTotal)
        assertFalse(l.isLease)
    }

    // ------------------------------------------------------------ identity numbers

    @Test fun panIsCleanedAndChecked() {
        assertEquals("ABCDE1234F", Pan.clean("abcde 1234 f"))
        assertTrue(Pan.isValid("abcde1234f"))
        assertFalse(Pan.isValid("ABCD1234F"))
        assertFalse(Pan.isValid("12345ABCDE"))
    }

    @Test fun emailIsChecked() {
        assertTrue(Email.isValid(" ramesh.k@example.com "))
        assertFalse(Email.isValid("ramesh@"))
        assertFalse(Email.isValid("ramesh example.com"))
    }

    // ------------------------------------------------------------ vehicles

    @Test fun vehicleNumbersAreFormattedTheIndianWay() {
        assertEquals("KA 01 AB 1234", VehicleNumber.format("ka01ab1234"))
        assertEquals("KA 05 MX 0099", VehicleNumber.format("ka-5-mx-99"))
        assertEquals("DL 03 C 0042", VehicleNumber.format("DL3C42"))
        assertEquals("22 BH 1234 AA", VehicleNumber.format("22bh1234aa"))
        assertEquals("TEMP 123", VehicleNumber.format(" temp 123 "))
        assertTrue(VehicleNumber.isValid("KA 01 AB 1234"))
        assertFalse(VehicleNumber.isValid("TEMP 123"))
    }

    // ------------------------------------------------------------ parking billing

    private val terms = LeaseTerms(7, LocalDate.of(2026, 8, 10), YearMonth.of(2026, 8), null, Money.rupees(20_000), 0, 5)

    @Test fun parkingIsBilledMonthlyFromWhenItWasTaken() {
        val p = ParkingBilling.ParkingTerms(7, terms, Money.rupees(1_000), YearMonth.of(2026, 10), "KA 01 AB 1234")
        val planned = ParkingBilling.plan(listOf(p), emptySet(), YearMonth.of(2026, 11), today)
        assertEquals(listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11)), planned.map { it.period })
        assertTrue(planned.all { it.kind == ExtraKind.PARKING && it.amount == Money.rupees(1_000) })
        assertEquals(LocalDate.of(2026, 11, 5), planned.last().dueDate)        // due with the rent
        assertEquals("Parking · Nov 2026", planned.last().title)
        assertEquals("KA 01 AB 1234", planned.last().detail)
    }

    @Test fun parkingIsNeverBilledTwiceNorAfterMoveOutNorWhenZero() {
        val p = ParkingBilling.ParkingTerms(7, terms, Money.rupees(1_000), YearMonth.of(2026, 8), "")
        val existing = setOf(7L to ExtraKeys.key(ExtraKind.PARKING, YearMonth.of(2026, 8)))
        assertEquals(3, ParkingBilling.plan(listOf(p), existing, YearMonth.of(2026, 11), today).size)
        val movedOut = p.copy(terms = terms.copy(endedOn = LocalDate.of(2026, 9, 20)))
        assertEquals(listOf(YearMonth.of(2026, 8), YearMonth.of(2026, 9)), ParkingBilling.plan(listOf(movedOut), emptySet(), YearMonth.of(2026, 11), today).map { it.period })
        assertTrue(ParkingBilling.plan(listOf(p.copy(amount = 0)), emptySet(), YearMonth.of(2026, 11), today).isEmpty())
        assertTrue(ExtraKind.PARKING.waivable)
    }

    // ------------------------------------------------------------ editing a tenancy

    private val edit = TenancyEditForm(
        type = TenancyType.RENTAL, name = "ramesh  KUMAR", phone = "+91 98450 12301", rent = "19000", maintenance = "1000",
        deposit = "36000", dueDay = "5", endDate = LocalDate.of(2027, 6, 30), parking = "500",
        vehicles = listOf(VehicleDraft(VehicleType.TWO_WHEELER, "ka05jq7781", " s-12 "), VehicleDraft(number = "  ")),
        details = TenantDetails(email = "r@example.com", pan = "abcps1234k", emergencyName = "suresh kumar", emergencyPhone = "09845099001"),
    )

    @Test fun editIsCleanedAndValidated() {
        val ok = (TenancyValidator.validate(edit, LocalDate.of(2026, 1, 1)) as TenancyValidator.Result.Ok).value
        assertEquals("Ramesh Kumar", ok.name)
        assertEquals("9845012301", ok.phone)
        assertEquals(Money.rupees(19_000), ok.rent)
        assertEquals(Money.rupees(500), ok.parking)
        assertEquals(listOf(VehicleDraft(VehicleType.TWO_WHEELER, "KA 05 JQ 7781", "s-12")), ok.vehicles)   // blank row dropped
        assertEquals("ABCPS1234K", ok.details.pan)
        assertEquals("Suresh Kumar", ok.details.emergencyName)
        assertEquals("9845099001", ok.details.emergencyPhone)
    }

    @Test fun editReportsEveryBadField() {
        val bad = edit.copy(
            name = "R", phone = "123", rent = "", dueDay = "40", endDate = LocalDate.of(2025, 1, 1), parking = "abc",
            vehicles = listOf(VehicleDraft(number = "XYZ")),
            details = TenantDetails(email = "nope", pan = "123", alternatePhone = "55", emergencyPhone = "11"),
        )
        val errors = (TenancyValidator.validate(bad, LocalDate.of(2026, 1, 1)) as TenancyValidator.Result.Invalid).errors
        assertEquals(
            setOf(TenancyField.NAME, TenancyField.PHONE, TenancyField.RENT, TenancyField.DUE_DAY, TenancyField.END, TenancyField.PARKING,
                TenancyField.VEHICLE, TenancyField.EMAIL, TenancyField.PAN, TenancyField.ALT_PHONE, TenancyField.EMERGENCY_PHONE),
            errors.keys,
        )
    }

    @Test fun leaseEditNeedsLeaseAmountAndNoRent() {
        val lease = edit.copy(type = TenancyType.LEASE, rent = "", deposit = "")
        val errors = (TenancyValidator.validate(lease, LocalDate.of(2026, 1, 1)) as TenancyValidator.Result.Invalid).errors
        assertEquals(setOf(TenancyField.DEPOSIT), errors.keys)
        val ok = (TenancyValidator.validate(lease.copy(deposit = "800000", rent = "5"), LocalDate.of(2026, 1, 1)) as TenancyValidator.Result.Ok).value
        assertEquals(0L, ok.rent)
    }

    @Test fun detailsChecklistFlags() {
        assertFalse(TenantDetails().hasEmergencyContact)
        assertTrue(TenantDetails(emergencyName = "A", emergencyPhone = "9845099001").hasEmergencyContact)
        assertFalse(TenantDetails(permanentAddress = "Mysuru").hasContactDetails)
        assertTrue(TenantDetails(permanentAddress = "Mysuru", email = "a@b.co").hasContactDetails)
    }

    // ------------------------------------------------------------ reminders

    @Test fun reminderStyleDefaultsToGentleAndRespectsSavedChoices() {
        assertEquals(ReminderStyle.GENTLE, ReminderSettings().style)
        assertEquals(ReminderTone.GENTLE, ReminderSettings().toneFor(90))
        assertEquals(ReminderStyle.GENTLE, ReminderStyle.fromName(null))
        assertEquals(ReminderStyle.GENTLE, ReminderStyle.fromName("unrecognised"))
        ReminderStyle.entries.forEach { style -> assertEquals(style, ReminderStyle.fromName(style.name)) }
    }

    @Test fun reminderStyleDecidesTheWording() {
        val auto = ReminderSettings(style = ReminderStyle.AUTO)
        assertEquals(ReminderTone.GENTLE, auto.toneFor(15))
        assertEquals(ReminderTone.FIRM, auto.toneFor(16))
        assertEquals(ReminderTone.FIRM, ReminderSettings(style = ReminderStyle.FIRM).toneFor(1))
        assertEquals(ReminderTone.GENTLE, ReminderSettings(style = ReminderStyle.GENTLE).toneFor(90))
        val gentle = auto.message("Ramesh Kumar", "A-203", Money.rupees(18_500), YearMonth.of(2026, 11), 4, "Lakeview Rentals", "owner@upi")
        assertTrue(gentle.startsWith("Hi Ramesh"))
        assertTrue(gentle.contains("UPI ID: ```owner@upi```"))
        val firm = auto.message("Ramesh Kumar", "A-203", Money.rupees(18_500), null, 20, "Lakeview Rentals", "owner@upi")
        assertTrue(firm.contains("20 days overdue"))
        val noUpi = auto.copy(includeUpi = false).message("Ramesh Kumar", "A-203", 1, null, 1, "S", "owner@upi")
        assertFalse(noUpi.contains("UPI"))
    }

    // ------------------------------------------------------------ documents

    @Test fun photoIsRequiredAndNewPapersAreRecommended() {
        assertEquals(listOf(DocumentKind.AGREEMENT, DocumentKind.ID_PROOF, DocumentKind.PHOTO, DocumentKind.POLICE_VERIFICATION), DocumentKind.requiredKinds)
        assertTrue(DocumentKind.PAN.recommended && DocumentKind.ADDRESS_PROOF.recommended && DocumentKind.OCCUPATION_PROOF.recommended)
        assertEquals(DocumentKind.PAN, DocumentKind.fromName("PAN"))
    }
}
