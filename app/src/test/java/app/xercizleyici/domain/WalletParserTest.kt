package app.xercizleyici.domain

import app.xercizleyici.data.RawNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletParserTest {
    private fun raw(title: String?, text: String?, bigText: String? = null) = RawNotification(
        packageName = "com.google.android.apps.walletnfcrel",
        notificationKey = "k",
        postTime = 1L,
        channelId = null,
        category = null,
        title = title,
        text = text,
        bigText = bigText,
        subText = null,
        tickerText = null,
        capturedAt = 1L,
    )

    @Test fun manatAfter() =
        assertEquals(ParsedPayment(2340, "AZN", "Bravo"), WalletParser.parse(raw("Bravo", "23,40 ₼")))

    @Test fun currencyBefore_merchantFromText() =
        assertEquals(
            ParsedPayment(1650, "AZN", "Araz Market"),
            WalletParser.parse(raw("Google Wallet", "AZN 16.50 at Araz Market")),
        )

    @Test fun dollar() =
        assertEquals(ParsedPayment(999, "USD", "Netflix"), WalletParser.parse(raw("Netflix", "$9.99")))

    @Test fun thousands() =
        assertEquals(123456L, WalletParser.parse(raw("Bravo", "1 234,56 ₼"))?.amountMinor)

    @Test fun nbspThousands() =
        assertEquals(123456L, WalletParser.parse(raw("Bravo", "1\u00A0234,56 ₼"))?.amountMinor)

    @Test fun refund() {
        val r = raw("Refund from Bravo", "23,40 ₼")
        assertNull(WalletParser.parse(r))
        assertTrue(WalletParser.isRefund(r))
    }

    @Test fun refundAzerbaijani() =
        assertTrue(WalletParser.isRefund(raw("Bravo", "23,40 ₼ QAYTARILDI")))

    @Test fun nonPayment() {
        val r = raw("Find Hub network", "This device is now part of the network")
        assertNull(WalletParser.parse(r))
        assertFalse(WalletParser.isRefund(r))
    }

    @Test fun manatWord() {
        val p = WalletParser.parse(raw("Google Wallet", "Ödəniş: 5 manat, Metro"))
        assertNotNull(p)
        assertEquals(500L, p!!.amountMinor)
        assertEquals("AZN", p.currency)
        assertNotNull(p.merchant)
    }

    @Test fun numberWithoutCurrency_isNotAmount() =
        assertNull(WalletParser.parse(raw("Card 1234", "Order 55 ready")))

    @Test fun otherCurrencies() {
        assertEquals(ParsedPayment(1250, "EUR", "Shop"), WalletParser.parse(raw("Shop", "12,50 €")))
        assertEquals(ParsedPayment(10000, "TRY", "Shop"), WalletParser.parse(raw("Shop", "100 TL")))
        assertEquals(ParsedPayment(500, "GBP", "Shop"), WalletParser.parse(raw("Shop", "£5")))
        assertEquals(ParsedPayment(30000, "RUB", "Shop"), WalletParser.parse(raw("Shop", "300 ₽")))
    }

    @Test fun currencyWordInsideOtherWord_ignored() =
        assertNull(WalletParser.parse(raw("Amanda", "Batmanat 5 items")))

    @Test fun amountOnlyInBigText() =
        assertEquals(ParsedPayment(700, "AZN", "Bravo"), WalletParser.parse(raw("Bravo", null, "Paid 7 AZN")))

    @Test fun walletTitleAndOnlyAmount_merchantNull() =
        assertEquals(ParsedPayment(700, "AZN", null), WalletParser.parse(raw("Google Pay", "7,00 ₼")))

    @Test fun labelPrefixStripped_inAmountText() =
        assertEquals(ParsedPayment(500, "AZN", "Metro"), WalletParser.parse(raw("Google Wallet", "Ödəniş: 5 manat, Metro")))

    @Test fun labelPrefixStripped_inCandidate() =
        assertEquals("Metro", WalletParser.parse(raw("Ödəniş: Metro", "5 manat"))?.merchant)

    @Test fun titleStartingWithWallet_isNotMerchant() {
        assertEquals("Araz", WalletParser.parse(raw("Google Wallet · Ödəniş", "Araz 16,50 ₼"))?.merchant)
        assertEquals(null, WalletParser.parse(raw("Wallet · Ödəniş", "7,00 ₼"))?.merchant)
        assertEquals("Walletron", WalletParser.parse(raw("Walletron", "7,00 ₼"))?.merchant)
    }

    @Test fun refundKeyword_onWordBoundary() {
        assertFalse(WalletParser.isRefund(raw("Radiadent", "23,40 ₼")))
        assertTrue(WalletParser.isRefund(raw("Bravo", "Refunded 23,40 ₼")))
        assertTrue(WalletParser.isRefund(raw("Bravo", "Возврат 23,40 ₼")))
    }

    @Test fun zeroAmount_isNotParsed() =
        assertNull(WalletParser.parse(raw("Bravo", "0,00 ₼")))

    @Test fun phoneNumber_notAmount() {
        assertNull(WalletParser.parse(raw("Zəng", "+994 50 123 45 67 AZN")))
        assertNull(WalletParser.parse(raw("Zəng", "+994501234567 AZN")))
    }

    @Test fun dates_notAmount() {
        assertNull(WalletParser.parse(raw("Hesabat", "12.05.2026 AZN")))
        assertNull(WalletParser.parse(raw("Hesabat", "12/05/2026 AZN")))
        assertNull(WalletParser.parse(raw("Hesabat", "2026-05-12 AZN")))
    }

    @Test fun thousandsWithComma() =
        assertEquals(123400L, WalletParser.parse(raw("Bravo", "1,234 ₼"))?.amountMinor)

    @Test fun balanceLineSkipped() =
        assertEquals(500L, WalletParser.parse(raw("Alış", "Balans: 150.0 AZN\nMəbləğ: 5.0 AZN"))?.amountMinor)

    @Test fun balanceOnly_noAmount() =
        assertNull(WalletParser.parse(raw("Hesab", "Balans 50.00 ₼")))

    @Test fun bidiMarksStripped() =
        assertEquals(100L, WalletParser.parse(raw("‎1 ₼", "x"))?.amountMinor)
}
