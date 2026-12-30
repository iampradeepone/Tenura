package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ValidationAndReceiptsTest {

    // ---- phone ----

    @Test fun normalisesIndianMobiles() {
        assertEquals("9876543210", Phone.normalize("9876543210"))
        assertEquals("9876543210", Phone.normalize("98765 43210"))
        assertEquals("9876543210", Phone.normalize("+91 98765-43210"))
        assertEquals("9876543210", Phone.normalize("919876543210"))
        assertEquals("9876543210", Phone.normalize("09876543210"))
    }

    @Test fun rejectsInvalidPhones() {
        assertNull(Phone.normalize(""))
        assertNull(Phone.normalize("12345"))
        assertNull(Phone.normalize("5876543210"))
        assertNull(Phone.normalize("98765432101234"))
    }

    @Test fun displaysPhone() {
        assertEquals("+91 98765 43210", Phone.display("9876543210"))
    }

    // ---- lease form ----

    private val validForm = LeaseForm(
        unitId = 7, tenantName = "  Ramesh   Kumar ", phone = "98765 43210", idProof = "Aadhaar XXXX 1234",
        startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2027, 3, 31),
        rent = "17,000", maintenance = "1500", deposit = "55000", dueDay = "18",
        billingStart = YearMonth.of(2026, 11), openingBalance = "",
    )

    @Test fun validFormProducesTypedLease() {
        val result = LeaseValidator.validate(validForm)
        assertTrue(result is ValidationResult.Valid)
        val lease = (result as ValidationResult.Valid).value
        assertEquals("Ramesh Kumar", lease.tenantName)
        assertEquals("9876543210", lease.phone)
        assertEquals(Money.rupees(17_000), lease.rent)
        assertEquals(Money.rupees(1_500), lease.maintenance)
        assertEquals(Money.rupees(55_000), lease.deposit)
        assertEquals(18, lease.dueDay)
        assertEquals(0L, lease.openingBalance)
        assertEquals(YearMonth.of(2026, 11), lease.billingStart)
    }

    @Test fun optionalAmountsDefaultToZeroAndBillingStartDefaultsToStartMonth() {
        val lease = (LeaseValidator.validate(validForm.copy(maintenance = "", deposit = "", billingStart = null)) as ValidationResult.Valid).value
        assertEquals(0L, lease.maintenance)
        assertEquals(0L, lease.deposit)
        assertEquals(YearMonth.of(2026, 5), lease.billingStart)
    }

    @Test fun reportsEveryProblem() {
        val result = LeaseValidator.validate(LeaseForm(dueDay = "40", rent = "0", maintenance = "x"))
        val errors = (result as ValidationResult.Invalid).errors
        assertEquals(
            setOf(LeaseField.UNIT, LeaseField.NAME, LeaseField.PHONE, LeaseField.START, LeaseField.RENT, LeaseField.MAINTENANCE, LeaseField.DUE_DAY),
            errors.keys,
        )
    }

    @Test fun endDateMustBeAfterStart() {
        val result = LeaseValidator.validate(validForm.copy(endDate = LocalDate.of(2026, 5, 1)))
        assertEquals(setOf(LeaseField.END), (result as ValidationResult.Invalid).errors.keys)
    }

    @Test fun billingCannotStartBeforeLease() {
        val result = LeaseValidator.validate(validForm.copy(billingStart = YearMonth.of(2026, 1)))
        assertEquals(setOf(LeaseField.BILLING_START), (result as ValidationResult.Invalid).errors.keys)
    }

    @Test fun defaultAgreementIsElevenMonths() {
        assertEquals(LocalDate.of(2027, 3, 31), LeaseValidator.defaultEndDate(LocalDate.of(2026, 5, 1)))
    }

    // ---- payment form ----

    private val today = LocalDate.of(2026, 11, 30)

    @Test fun validPayment() {
        val r = PaymentValidator.validate("18,500", PaymentMode.UPI, "4302", today, today)
        assertEquals(PaymentValidator.Result.Ok(Money.rupees(18_500)), r)
    }

    @Test fun paymentErrors() {
        assertTrue(PaymentValidator.validate("", PaymentMode.CASH, "", today, today) is PaymentValidator.Result.Error)
        assertTrue(PaymentValidator.validate("0", PaymentMode.CASH, "", today, today) is PaymentValidator.Result.Error)
        assertTrue(PaymentValidator.validate("500", PaymentMode.CASH, "", null, today) is PaymentValidator.Result.Error)
        assertTrue(PaymentValidator.validate("500", PaymentMode.CASH, "", today.plusDays(1), today) is PaymentValidator.Result.Error)
        assertEquals(
            PaymentValidator.Result.Error("Enter the cheque number"),
            PaymentValidator.validate("500", PaymentMode.CHEQUE, " ", today, today),
        )
        // UPI reference is recommended but optional; cash needs none.
        assertTrue(PaymentValidator.validate("500", PaymentMode.UPI, "", today, today) is PaymentValidator.Result.Ok)
        assertTrue(PaymentValidator.validate("500", PaymentMode.CASH, "", today, today) is PaymentValidator.Result.Ok)
    }

    // ---- receipts ----

    @Test fun receiptNumberKeepsAdvancingAfterClockMovesBackIntoLastYear() {
        assertEquals(2027 to 8, ReceiptNumbers.next(2027, 7, 2026))
    }

    @Test fun receiptNumbersIncrementAndResetEachYear() {
        assertEquals(2026 to 1, ReceiptNumbers.next(0, 0, 2026))
        assertEquals(2026 to 43, ReceiptNumbers.next(2026, 42, 2026))
        assertEquals(2027 to 1, ReceiptNumbers.next(2026, 187, 2027))
    }

    @Test fun receiptNumberFormat() {
        assertEquals("LR/2026/0042", ReceiptNumbers.format("lr", 2026, 42))
        assertEquals("LR/2026/12345", ReceiptNumbers.format("LR", 2026, 12345))
        assertEquals("RCPT/2026/0001", ReceiptNumbers.format("  ", 2026, 1))
    }

    @Test fun sealInitialsUseUpToThreeWords() {
        assertEquals("LR", ReceiptSeal.initials("Lakeview Rentals"))
        assertEquals("LRH", ReceiptSeal.initials("  lakeview   rentals homes & co "))
        assertEquals("R", ReceiptSeal.initials("Ramesh"))
        assertEquals("RCPT", ReceiptSeal.initials("   "))
    }

    @Test fun sealDateIsZeroPadded() {
        assertEquals("05·03·2026", ReceiptSeal.dateStamp(5, 3, 2026))
        assertEquals("30·11·2026", ReceiptSeal.dateStamp(30, 11, 2026))
    }

    // ---- reminders ----

    @Test fun reminderMessageUsesFirstNameAmountAndMonth() {
        val msg = Reminder.message("Ramesh Kumar", "A-203", Money.rupees(18_500), YearMonth.of(2026, 11), "Lakeview Rentals", upiId = "lakeview@upi")
        assertTrue(msg.startsWith("Hi Ramesh 🙏\n\n"))
        // Month, house number and amount each on their own labelled, bold line — no brackets after the month.
        assertTrue(msg.contains("📅 Month: *November 2026*\n🏠 House no.: *A-203*\n💰 Amount due: *₹18,500*"))
        assertFalse(msg.contains("(A-203)"))
        assertTrue(msg.contains("UPI ID: ```lakeview@upi```"))
        assertFalse(msg.contains("upi://"))
        assertTrue(msg.endsWith("Thank you,\n*Lakeview Rentals*"))
    }

    @Test fun reminderPaymentDetailsShowTheUpiIdOnceWithTheNoteToAdd() {
        val details = Reminder.paymentDetails("owner_1@upi", "A-203", YearMonth.of(2026, 11))
        assertEquals(
            "💳 *Pay by UPI*\nPay with GPay, PhonePe, Paytm or any UPI app to:\nUPI ID: ```owner_1@upi```\nPayment note: _Rent Nov 2026 A-203_",
            details,
        )
        assertTrue(Reminder.paymentDetails("owner@upi", qrAttached = true).contains("Scan the QR code above"))
        assertEquals("", Reminder.paymentDetails("invalid", "A-203"))
    }

    @Test fun whatsAppStylingIsSafeAndReadableInThePreview() {
        assertEquals("*Ramesh Kumar*", WhatsAppText.bold(" Ramesh *Kumar "))
        assertEquals("", WhatsAppText.bold("  "))
        assertEquals("a\n\nb", WhatsAppText.paragraphs("a", "", null, " b "))
        val runs = WhatsAppText.runs("Due *₹500* for _Nov_ to ```a_b@upi``` 5*3")
        assertEquals(
            listOf(
                WhatsAppText.Run("Due ", WhatsAppText.Style.PLAIN), WhatsAppText.Run("₹500", WhatsAppText.Style.BOLD),
                WhatsAppText.Run(" for ", WhatsAppText.Style.PLAIN), WhatsAppText.Run("Nov", WhatsAppText.Style.ITALIC),
                WhatsAppText.Run(" to ", WhatsAppText.Style.PLAIN), WhatsAppText.Run("a_b@upi", WhatsAppText.Style.MONO),
                WhatsAppText.Run(" 5*3", WhatsAppText.Style.PLAIN),
            ),
            runs,
        )
    }

    @Test fun receiptCaptionListsTheFactsOnLabelledLines() {
        val text = ShareMessages.receipt("RCPT/2026/0042", Money.rupees(12_000), "Ramesh Kumar", "A-101", "Nov 2026", "Lakeview Rentals")
        assertTrue(text.startsWith("✅ *Rent received, thank you!*"))
        assertTrue(text.contains("🧾 Receipt no.: *RCPT/2026/0042*\n💰 Amount: *₹12,000*\n📅 For: *Nov 2026*\n🏠 House no.: *A-101*"))
        assertTrue(text.endsWith("*Lakeview Rentals*"))
    }

    @Test fun existingAndNewUnitTypesUseStableStoredNames() {
        assertEquals(UnitType.BHK4, UnitType.fromName("BHK4"))
        assertEquals(UnitType.OTHER, UnitType.fromName("OTHER"))
        assertEquals(UnitType.OTHER, UnitType.fromName("unrecognised"))
        listOf(UnitType.STUDIO, UnitType.DUPLEX, UnitType.PENTHOUSE, UnitType.VILLA, UnitType.ROW_HOUSE).forEach {
            assertEquals(it, UnitType.fromName(it.name))
        }
    }

    @Test fun whatsAppLinkIsEncoded() {
        val url = Reminder.whatsAppUrl("9876543210", "Rent ₹18,500 due & pending")
        assertTrue(url.startsWith("https://wa.me/919876543210?text="))
        assertTrue(!url.contains(" "))
        assertTrue(url.contains("%26"))
        assertTrue(url.contains("%20"))
    }

    // ---- lease alerts ----

    @Test fun leaseAlertsWithinWindowAndExpired() {
        val alerts = LeaseAlerts.compute(
            listOf(
                1L to LocalDate.of(2026, 12, 15),  // 15 days
                2L to LocalDate.of(2027, 3, 31),   // far away
                3L to LocalDate.of(2026, 11, 20),  // expired 10 days ago
                4L to null,
                5L to today,                        // today
            ), today,
        )
        assertEquals(listOf(3L, 5L, 1L), alerts.map { it.leaseId })
        assertEquals(LeaseAlertKind.EXPIRED, alerts[0].kind)
        assertEquals("Agreement expired 10 days ago — renew it", alerts[0].message)
        assertEquals("Agreement ends today", alerts[1].message)
        assertEquals("Agreement ends in 15 days", alerts[2].message)
    }

    @Test fun periodLabels() {
        assertEquals("November 2026", Periods.label(YearMonth.of(2026, 11)))
        assertEquals("Nov 2026", Periods.shortLabel(YearMonth.of(2026, 11)))
        assertEquals(202611, Periods.toInt(YearMonth.of(2026, 11)))
        assertEquals(YearMonth.of(2026, 1), Periods.fromInt(202601))
        assertEquals("18 Nov 2026", Periods.dateLabel(LocalDate.of(2026, 11, 18)))
    }
}
