package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountInWordsTest {

    @Test fun typicalRents() {
        assertEquals("Rupees Eighteen Thousand Five Hundred Only", AmountInWords.rupees(Money.rupees(18_500)))
        assertEquals("Rupees Eight Thousand Only", AmountInWords.rupees(Money.rupees(8_000)))
        assertEquals("Rupees Thirty Eight Thousand Only", AmountInWords.rupees(Money.rupees(38_000)))
    }

    @Test fun lakhsAndCrores() {
        assertEquals("Rupees One Lakh Twenty Five Thousand Five Hundred Only", AmountInWords.rupees(Money.rupees(125_500)))
        assertEquals("Rupees Four Lakh Fifty Eight Thousand Five Hundred Only", AmountInWords.rupees(Money.rupees(458_500)))
        assertEquals("Rupees One Crore Two Lakh Only", AmountInWords.rupees(Money.rupees(10_200_000)))
        assertEquals("Rupees One Hundred Crore Only", AmountInWords.rupees(Money.rupees(1_000_000_000)))
    }

    @Test fun smallNumbersAndTeens() {
        assertEquals("Rupees Zero Only", AmountInWords.rupees(0))
        assertEquals("Rupees One Only", AmountInWords.rupees(100))
        assertEquals("Rupees Nineteen Only", AmountInWords.rupees(1_900))
        assertEquals("Rupees Twenty Only", AmountInWords.rupees(2_000))
        assertEquals("Rupees One Hundred One Only", AmountInWords.rupees(10_100))
        assertEquals("Rupees Nine Hundred Ninety Nine Only", AmountInWords.rupees(99_900))
    }

    @Test fun paise() {
        assertEquals("Rupees Five Hundred and Fifty Paise Only", AmountInWords.rupees(50_050))
        assertEquals("Rupees Zero and Five Paise Only", AmountInWords.rupees(5))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeAmountsAreRejected() {
        AmountInWords.rupees(-1)
    }
}
