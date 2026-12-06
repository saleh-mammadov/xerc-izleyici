package app.xercizleyici.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {
    @Test fun zero() = assertEquals("0,00 ₼", MoneyFormat.format(0))
    @Test fun thousands() = assertEquals("1 234,56 ₼", MoneyFormat.format(123456))
    @Test fun negative() = assertEquals("-12,00 ₼", MoneyFormat.format(-1200))
    @Test fun million() = assertEquals("1 000 000,00 ₼", MoneyFormat.format(100000000))
    @Test fun smallAmounts() {
        assertEquals("0,05 ₼", MoneyFormat.format(5))
        assertEquals("-0,05 ₼", MoneyFormat.format(-5))
        assertEquals("999,99 ₼", MoneyFormat.format(99999))
    }
    @Test fun plain() {
        assertEquals("1 234,56", MoneyFormat.formatPlain(123456))
        assertEquals("-12,00", MoneyFormat.formatPlain(-1200))
    }
    @Test fun extremes_doNotCrash() {
        assertEquals("-92 233 720 368 547 758,08 ₼", MoneyFormat.format(Long.MIN_VALUE))
        assertEquals("92 233 720 368 547 758,07 ₼", MoneyFormat.format(Long.MAX_VALUE))
    }
}
