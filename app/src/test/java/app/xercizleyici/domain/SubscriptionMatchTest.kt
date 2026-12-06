package app.xercizleyici.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SubscriptionMatchTest {
    @Test fun nameMatches_containment() {
        assertTrue(SubscriptionMatch.nameMatches("Netflix", "NETFLIX.COM"))
        assertTrue(SubscriptionMatch.nameMatches("Spotify Premium", "Spotify"))
    }
    @Test fun nameMatches_shortOrNull() {
        assertFalse(SubscriptionMatch.nameMatches("Netflix", null))
        assertFalse(SubscriptionMatch.nameMatches("Ab", "Abc Market"))
        assertFalse(SubscriptionMatch.nameMatches("Netflix", "Bravo"))
    }
    @Test fun dueDate_clamps() {
        assertEquals(LocalDate.parse("2027-02-28"), SubscriptionMatch.dueDate(YearMonth.of(2027, 2), 31))
        assertEquals(LocalDate.parse("2026-12-15"), SubscriptionMatch.dueDate(YearMonth.of(2026, 12), 15))
    }
    @Test fun isNear() {
        val a = LocalDate.parse("2026-12-30")
        assertTrue(SubscriptionMatch.isNear(a, LocalDate.parse("2027-01-02")))
        assertFalse(SubscriptionMatch.isNear(a, LocalDate.parse("2027-01-03")))
        assertTrue(SubscriptionMatch.isNear(a, LocalDate.parse("2026-12-27")))
        assertTrue(SubscriptionMatch.isNear(a, LocalDate.parse("2027-01-03"), days = 4))
    }
}
