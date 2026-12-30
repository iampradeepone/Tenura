package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BusinessProfileTest {

    @Test fun addressJoinsStreetCityAndPin() {
        assertEquals("12, 9th Main, Jayanagar, Bengaluru 560011", BusinessProfile.fullAddress("12, 9th Main, Jayanagar,", "Bengaluru", "560011"))
        assertEquals("Jayanagar", BusinessProfile.fullAddress(" Jayanagar ", "", ""))
        assertEquals("Mysuru 570001", BusinessProfile.fullAddress("", "Mysuru", "570001"))
        assertEquals("", BusinessProfile.fullAddress("", "", ""))
    }

    @Test fun contactLineFormatsPhoneAndSkipsBlanks() {
        assertEquals("Jayanagar · +91 98450 12345 · ram@gmail.com", BusinessProfile.contactLine("Jayanagar", "9845012345", "ram@gmail.com"))
        assertEquals("2663 1234", BusinessProfile.contactLine("", "2663 1234"))   // landline kept as typed
    }

    @Test fun letterheadKeepsStreetLocalityAndContactOnSeparateLines() {
        val address = BusinessProfile.addressLines(" 12th Cross,\n Jayanagar ", " Bengaluru ", "560011")
        assertEquals(listOf("12th Cross", "Jayanagar", "Bengaluru 560011"), address)
        assertEquals(address + listOf("Ph: +91 98450 12345", "Email: ram@gmail.com"),
            BusinessProfile.receiptContactLines(address.joinToString("\n"), "9845012345", " ram@gmail.com "))
        assertTrue(BusinessProfile.receiptContactLines("", "", "").isEmpty())
        assertEquals(listOf("Ph: 2663 1234"), BusinessProfile.receiptContactLines("", "2663 1234"))   // landline kept as typed
    }

    @Test fun letterheadAddressLabelsThePin() {
        assertEquals("12th Cross\nJayanagar\nBengaluru, Pin: 560011",
            BusinessProfile.letterheadAddress(" 12th Cross,\n Jayanagar ", " Bengaluru ", " 560011 "))
        assertEquals("Pin: 570001", BusinessProfile.letterheadAddress("", "", "570001"))
        assertEquals("Old Street\nMysuru", BusinessProfile.letterheadAddress("Old Street", "Mysuru", ""))
        assertEquals("", BusinessProfile.letterheadAddress("", "", ""))
    }

    @Test fun completenessCountsTheFourReceiptItems() {
        val fresh = BusinessProfile.completeness("Lakeview Rentals", "", "", "")
        assertEquals(listOf(BusinessProfile.Item.NAME), fresh.done)
        assertEquals(25, fresh.percent)
        val three = BusinessProfile.completeness("Lakeview Rentals", "Jayanagar", "98450 12345", "ramkumar")
        assertEquals(listOf(BusinessProfile.Item.UPI), three.missing)
        assertEquals(75, three.percent)
        assertTrue(BusinessProfile.completeness("S", "J", "9845012345", "ram@okhdfcbank").complete)
    }

    @Test fun aFreshInstallHasNoBusinessNameYet() {
        assertEquals(BusinessProfile.Item.entries, BusinessProfile.completeness("", "", "", "").missing)
        assertEquals("Your business name", BusinessProfile.documentName("  "))
        assertEquals("Lakeview Rentals", BusinessProfile.documentName(" Lakeview Rentals "))
        assertEquals("RCPT", BusinessProfile.DEFAULT_RECEIPT_PREFIX)
    }

    @Test fun formErrorsOnlyForWhatIsWrong() {
        val ok = BusinessProfile.Draft(name = "Lakeview Rentals", pin = "560011", phone = "98450 12345", email = "ram@gmail.com", pan = "abcpk1234f")
        assertTrue(BusinessProfile.errors(ok).isEmpty())
        assertTrue("optional fields may be blank", BusinessProfile.errors(BusinessProfile.Draft(name = "X")).isEmpty())
        val bad = BusinessProfile.errors(BusinessProfile.Draft(name = " ", pin = "56001", phone = "12345", email = "ram@gmail", pan = "ABC123"))
        assertEquals(BusinessProfile.Field.entries.toSet(), bad.keys)
    }

    @Test fun pinCodeChecksAndCity() {
        assertNull(PinCode.problem(""))
        assertEquals("PIN codes have 6 digits — one is missing", PinCode.problem("56001"))
        assertEquals("PIN codes have 6 digits — 3 are missing", PinCode.problem("560"))
        assertEquals("PIN codes don't start with 0", PinCode.problem("060011"))
        assertEquals("Only digits", PinCode.problem("56o011"))
        assertEquals("Bengaluru", PinCode.city("560011"))
        assertEquals("Chennai", PinCode.city("600028"))
        assertNull("unknown area", PinCode.city("571401"))
        assertNull("incomplete", PinCode.city("5600"))
    }

    @Test fun panFormat() {
        assertTrue(Pan.isValid("ABCPK1234F"))
        assertTrue(Pan.isValid("abcpk1234f"))
        assertFalse(Pan.isValid("ABCP1234F"))
        assertEquals("ABCPK1234F", Pan.clean("abc pk-1234f"))
    }

    @Test fun emailSuggestsFixes() {
        assertEquals(Email.Result.Empty, Email.check(" "))
        assertEquals(Email.Result.Valid, Email.check("ram.k@gmail.com"))
        assertEquals(Email.Result.Valid, Email.check("owner@lakeview.co.in"))
        assertEquals("ram.k@gmail.com", (Email.check("ram.k@gmail") as Email.Result.Invalid).suggestion)
        assertEquals("ram@gmail.com", (Email.check("ram@gmial.com") as Email.Result.Invalid).suggestion)
        assertEquals("ram@yahoo.com", (Email.check("ram@yahoo.con") as Email.Result.Invalid).suggestion)
        assertEquals("An email needs an @", (Email.check("ram.gmail.com") as Email.Result.Invalid).message)
    }

    @Test fun upiHandles() {
        assertEquals("ramkumar@ybl", UpiHandles.withHandle("ramkumar@okhdfcbank", "ybl"))
        assertEquals("ramkumar@paytm", UpiHandles.withHandle("ramkumar", "paytm"))
        assertEquals("Looks right · HDFC Bank via Google Pay", UpiHandles.hint("ramkumar@okhdfcbank"))
        assertEquals("We don't recognise @hdfcbank. Check it with ₹1 before sharing.", UpiHandles.hint("ram@hdfcbank"))
        assertEquals("This looks incomplete. Did you mean @okhdfcbank, @okaxis, @okicici or @oksbi?", UpiHandles.hint("ram@ok"))
        assertEquals("This looks incomplete. Did you mean @paytm?", UpiHandles.hint("ram@pay"))
        assertTrue(UpiHandles.needsCheck("ram@ok") && UpiHandles.needsCheck("ram@hdfcbank"))
        assertTrue(!UpiHandles.needsCheck("ram@OKSBI") && !UpiHandles.needsCheck("ram"))
        assertTrue(UpiHandles.hint("ramkumar").startsWith("Add the part after @"))
    }

    @Test fun lateFeeExampleMatchesTheRule() {
        val e = LateFeeExample.of(YearMonth.of(2026, 12), 5, 5, LateFeeType.FIXED, Money.rupees(500), Money.rupees(18_500))
        assertEquals(LocalDate.of(2026, 12, 5), e.dueDate)
        assertEquals(LocalDate.of(2026, 12, 10), e.graceEnd)
        assertEquals(LocalDate.of(2026, 12, 11), e.feeDate)
        assertEquals(Money.rupees(500), e.fee)
        val pct = LateFeeExample.of(YearMonth.of(2027, 2), 31, 0, LateFeeType.PERCENT, 200, Money.rupees(18_500))
        assertEquals(LocalDate.of(2027, 2, 28), pct.dueDate)        // short month
        assertEquals(LocalDate.of(2027, 3, 1), pct.feeDate)
        assertEquals(Money.rupees(370), pct.fee)
    }

    @Test fun meterExampleAndMoneyWords() {
        assertEquals("120 units × ₹8.00 = ₹960", MeterExample.line(800))
        assertEquals("₹55.50", MeterExample.rate(5550))
        assertNull(MeterExample.line(0))
        assertEquals("One lakh eighty five thousand rupees", MoneyWords.hint("1,85,000"))
        assertNull(MoneyWords.hint("abc"))
    }

    @Test fun settingsSearchFindsByEverydayWords() {
        assertEquals(setOf(SettingsSearch.Entry.LATE_FEE), SettingsSearch.matches("penalty"))
        assertTrue(SettingsSearch.Entry.UPI in SettingsSearch.matches("gpay"))
        assertTrue(SettingsSearch.Entry.BACKUP in SettingsSearch.matches("drive"))
        assertEquals(SettingsSearch.Entry.entries.toSet(), SettingsSearch.matches("  "))
        assertTrue(SettingsSearch.matches("zzz").isEmpty())
        assertEquals(setOf(SettingsSearch.Entry.APPEARANCE), SettingsSearch.matches("dark theme"))
    }

    @Test fun heroLineShowsLocalityAndCityThenPhoneThenANudge() {
        assertEquals("Jayanagar, Bengaluru", BusinessProfile.heroLine("#12, 4th Cross,\nJayanagar", "Bengaluru", "9845012345"))
        assertEquals("Jayanagar", BusinessProfile.heroLine("#12, 4th Cross, Jayanagar", "", ""))
        assertEquals("Bengaluru", BusinessProfile.heroLine("", "Bengaluru", "9845012345"))
        assertEquals("Bengaluru", BusinessProfile.heroLine("Bengaluru", "bengaluru", ""))
        assertEquals("+91 98450 12345", BusinessProfile.heroLine("", "", "9845012345"))
        assertEquals("Add address and phone for receipts", BusinessProfile.heroLine(" ", "", ""))
    }
}
