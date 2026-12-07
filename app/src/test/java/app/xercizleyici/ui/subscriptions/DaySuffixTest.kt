package app.xercizleyici.ui.subscriptions

import org.junit.Assert.assertEquals
import org.junit.Test

class DaySuffixTest {
    @Test
    fun suffixes_followVowelHarmony() {
        val expected = mapOf(
            1 to "i", 2 to "si", 3 to "ü", 4 to "ü", 5 to "i", 6 to "sı", 7 to "si", 8 to "i", 9 to "u",
            10 to "u", 12 to "si", 19 to "u", 20 to "si", 25 to "i", 26 to "sı", 30 to "u", 31 to "i",
        )
        expected.forEach { (day, suffix) -> assertEquals("day $day", suffix, DaySuffix.of(day)) }
    }
}
