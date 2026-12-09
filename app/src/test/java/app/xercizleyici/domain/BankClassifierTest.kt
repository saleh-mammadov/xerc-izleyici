package app.xercizleyici.domain

import app.xercizleyici.data.RawNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankClassifierTest {
    private fun raw(title: String?, text: String?) = RawNotification(
        packageName = "az.kapitalbank.mbanking",
        notificationKey = "k",
        postTime = 1L,
        channelId = null,
        category = null,
        title = title,
        text = text,
        bigText = null,
        subText = null,
        tickerText = null,
        capturedAt = 1L,
    )

    private val transferText = "Kart: 411111******5503\nMəbləğ: 1.0 AZN\nKöçürməni alan Leobank・5504\nBalans: 150.0 AZN"

    @Test fun birbank_ownTransfer() {
        val c = BankClassifier.classify(raw("Köçürmə", transferText), setOf("5501", "5502", "5503", "5504"))
        assertNotNull(c)
        assertEquals(BankKind.OWN_TRANSFER, c!!.kind)
        assertEquals(100L, c.amountMinor)
        assertEquals("AZN", c.currency)
        assertEquals("5503", c.sourceCard)
        assertEquals("5504", c.targetCard)
        assertEquals("Leobank", c.targetBank)
    }

    @Test fun birbank_otherTransfer() {
        val c = BankClassifier.classify(raw("Köçürmə", transferText), emptySet())
        assertEquals(BankKind.OTHER_TRANSFER, c!!.kind)
    }

    @Test fun leobank_incoming() {
        val c = BankClassifier.classify(raw("\u200E🤑 1 ₼", "\u200EGoogle Pay \nBalans 50.00 ₼"), emptySet())
        assertEquals(BankKind.INCOMING, c!!.kind)
        assertEquals(100L, c.amountMinor)
        assertEquals("AZN", c.currency)
    }

    @Test fun amount_ignoresBalanceLine() {
        val c = BankClassifier.classify(raw("Alış", "Balans: 150.0 AZN\nMəbləğ: 5.0 AZN"), emptySet())
        assertEquals(500L, c!!.amountMinor)
    }

    @Test fun cash_withdrawal() {
        val c = BankClassifier.classify(raw("Nağdlaşdırma", "Kart: ****5501\nMəbləğ: 50.0 AZN"), emptySet())
        assertEquals(BankKind.CASH_WITHDRAWAL, c!!.kind)
        assertEquals(5000L, c.amountMinor)
        assertEquals("5501", c.sourceCard)
    }

    @Test fun purchase_default() {
        val c = BankClassifier.classify(raw("Alış", "Kart: ****5501\nMəbləğ: 11.51 AZN\nARAZ MARKET"), emptySet())
        assertEquals(BankKind.PURCHASE, c!!.kind)
        assertEquals(1151L, c.amountMinor)
        assertEquals("ARAZ MARKET", c.merchant)
    }

    @Test fun noAmount_null() {
        assertNull(BankClassifier.classify(raw("Xoş gəldiniz", null), emptySet()))
    }

    @Test fun looksLike_bankYes_chatNo() {
        assertTrue(BankClassifier.looksLikeBankMessage("Məbləğ: 1.0 AZN\nBalans: 5 AZN"))
        assertFalse(BankClassifier.looksLikeBankMessage("Salam necəsən"))
        assertFalse(BankClassifier.looksLikeBankMessage("50 ₼ göndər"))
    }

    @Test fun clean_removesBidi() {
        assertEquals("x", BankText.clean("\u200E\u2066x\u2069"))
    }

    @Test fun account_label() {
        assertEquals("Birbank ••5503", BankClassifier.account("Birbank", "5503"))
        assertEquals("Birbank", BankClassifier.account("Birbank", null))
    }

    @Test fun purchase_atmosferCafe_isPurchase() {
        val c = BankClassifier.classify(raw("Alış", "Kart: ****5501\nMəbləğ: 12.0 AZN\nAtmosfer Cafe"), emptySet())
        assertEquals(BankKind.PURCHASE, c!!.kind)
    }

    @Test fun purchase_transferwiseMerchant_isPurchase() {
        val c = BankClassifier.classify(raw("Alış", "Kart: ****5501\nMəbləğ: 12.0 AZN\nTransferwise"), emptySet())
        assertEquals(BankKind.PURCHASE, c!!.kind)
    }

    @Test fun purchase_phoneNumberPlus_isNotIncoming() {
        val c = BankClassifier.classify(raw("Alış", "Kart: ****5501\nMəbləğ: 12.0 AZN\n+994 50 123 45 67"), emptySet())
        assertEquals(BankKind.PURCHASE, c!!.kind)
    }

    @Test fun incoming_plusBeforeAmount() {
        val c = BankClassifier.classify(raw("+5.00 AZN", null), emptySet())
        assertEquals(BankKind.INCOMING, c!!.kind)
        assertEquals(500L, c.amountMinor)
    }

    @Test fun transfer_suffixKocurmeni_stillTransfer() {
        val c = BankClassifier.classify(raw("Bildiriş", transferText), setOf("5504"))
        assertEquals(BankKind.OWN_TRANSFER, c!!.kind)
    }
    // Real Birbank advert posted 3 s after a 79.60 own transfer (2026-12-09 22:07:03).
    private val birbankPromo = "Debet kartınızla etdiyiniz 79.60 ₼ ödənişi Birbank Taksit kartınızla 22 ayadək " +
        "hissələrə bölün. Məbləğ kartınıza geri qayıtsın, siz isə aylıq ödəyin. Təklif 24 saat keçərlidir. Tələsin ⏳"

    @Test fun birbank_promo_isNotTransaction() {
        assertNull(BankClassifier.classify(raw("Ödənişi karta qaytaraq? 🙃", birbankPromo), emptySet()))
    }

    @Test fun promoWords_withAmount_null() {
        assertNull(BankClassifier.classify(raw("Kampaniya", "Bu gün 10 AZN cashback qazanın! Təklif sabaha qədər keçərlidir"), emptySet()))
    }

    @Test fun sentenceWithAmount_noTransactionMarker_null() {
        assertNull(BankClassifier.classify(raw("Salam", "Sizə 25 AZN hədiyyə hazırladıq"), emptySet()))
    }

    @Test fun looksLike_promo_false() {
        assertFalse(BankClassifier.looksLikeBankMessage("Ödənişi karta qaytaraq?\n$birbankPromo"))
    }
    // Real Leobank -> Birbank own transfer (2026-12-09 23:05), card numbers made up.
    private val leoOut = "\u200E411111****5503 \nŞərh: Karta köçürmə \nBalans 90.00 ₼"
    private val birIn = "Kart: 411111******5503\nMəbləğ: 30.0 AZN\nKöçürməni göndərən Leobank\nBalans: 80.0 AZN\nBu günlük qalan köçürmə limiti: 2 ədəd"

    @Test fun leobank_moneyOut_toOwnCardMask_isOwnTransfer() {
        val c = BankClassifier.classify(raw("\u200E💸 30 ₼", leoOut), setOf("5503"))!!
        assertEquals(BankKind.OWN_TRANSFER, c.kind)
        assertEquals(3000L, c.amountMinor)
        assertEquals("5503", c.targetCard)
    }

    @Test fun leobank_moneyOut_toUnknownCard_isOtherTransfer() {
        val c = BankClassifier.classify(raw("\u200E💸 30 ₼", leoOut), emptySet())!!
        assertEquals(BankKind.OTHER_TRANSFER, c.kind)
    }

    @Test fun leobank_moneyOut_toPerson_isOtherTransfer() {
        val c = BankClassifier.classify(raw("\u200E💸 0.14 ₼", "\u200EElvin M. \nŞərh: Karta köçürmə \nBalans 90.00 ₼"), setOf("5503"))!!
        assertEquals(BankKind.OTHER_TRANSFER, c.kind)
        assertEquals(14L, c.amountMinor)
    }

    @Test fun birbank_transferFromSender_isIncoming() {
        val c = BankClassifier.classify(raw("Köçürmə", birIn), setOf("5503"))!!
        assertEquals(BankKind.INCOMING, c.kind)
        assertEquals(3000L, c.amountMinor)
    }
}
