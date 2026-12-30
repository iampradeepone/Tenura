package com.tenura.app.domain

import java.time.LocalDateTime
import java.time.YearMonth
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnTimeAndPayLinkTest {
    @After fun reset() { PayLink.base = "" }

    @Test fun alarmsAimForTheNextNineAndTwoOClock() {
        assertEquals(LocalDateTime.of(2026, 12, 4, 9, 0), OnTime.next(LocalDateTime.of(2026, 12, 4, 8, 59), 9))
        assertEquals(LocalDateTime.of(2026, 12, 5, 9, 0), OnTime.next(LocalDateTime.of(2026, 12, 4, 9, 0), 9))
        assertEquals(LocalDateTime.of(2026, 12, 5, 2, 0), OnTime.next(LocalDateTime.of(2026, 12, 4, 16, 30), 2))
    }

    @Test fun dailyJobsDontRunTwice() {
        val hour = 60L * 60 * 1000
        assertTrue(OnTime.backupAlreadyDone(lastSuccess = 10 * hour, now = 20 * hour))
        assertFalse(OnTime.backupAlreadyDone(lastSuccess = 10 * hour, now = 29 * hour))
        assertFalse(OnTime.backupAlreadyDone(lastSuccess = null, now = 29 * hour))
        assertTrue(OnTime.notifiedToday(20_000, 20_000))
        assertFalse(OnTime.notifiedToday(19_999, 20_000))
    }

    @Test fun payLinkIsOffUntilAPageIsSet() {
        assertNull(PayLink.url("ram@ybl", "Lakeview", 1_850_000, "Rent"))
        PayLink.base = "http://insecure.example/"
        assertNull(PayLink.url("ram@ybl", "Lakeview", 1_850_000, "Rent"))
    }

    @Test fun payLinkCarriesPayeeAmountAndNote() {
        PayLink.base = "https://me.github.io/tenura-pay/"
        assertEquals(
            "https://me.github.io/tenura-pay/?pa=ram%40ybl&pn=Lakeview%20Rentals&am=18500.00&tn=Rent%20Nov%202026%20A-203",
            PayLink.url("ram@ybl", "Lakeview Rentals", 1_850_000, "Rent Nov 2026 A-203"),
        )
        assertNull(PayLink.url("not-an-id", "x", 1, "Rent"))
        val msg = Reminder.message("Ramesh Kumar", "A-203", 1_850_000, YearMonth.of(2026, 11), "Lakeview Rentals", "ram@ybl")
        assertTrue(msg.contains("Tap to pay (opens GPay, PhonePe, Paytm or any UPI app):\nhttps://me.github.io/tenura-pay/?pa=ram%40ybl"))
        assertTrue(msg.contains("Or pay to UPI ID: ```ram@ybl```"))
    }
}
