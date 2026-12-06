package app.xercizleyici.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MerchantKeyTest {
    @Test fun punctuationRemoved() = assertEquals("bravomarket12", MerchantKey.normalize("Bravo-Market  #12"))
    @Test fun upper() = assertEquals("araz", MerchantKey.normalize("ARAZ"))
    @Test fun azerbaijaniLetters() = assertEquals("şəkiçay", MerchantKey.normalize("Şəki Çay"))
    @Test fun blank() = assertEquals("", MerchantKey.normalize("  "))
    @Test fun dottedCapitalI() = assertEquals("istanbul", MerchantKey.normalize("İSTANBUL"))
}
