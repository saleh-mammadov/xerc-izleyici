package app.xercizleyici

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Test
    fun packageName_isCorrect() =
        assertEquals("app.xercizleyici", BuildConfig.APPLICATION_ID)
}
