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
}
