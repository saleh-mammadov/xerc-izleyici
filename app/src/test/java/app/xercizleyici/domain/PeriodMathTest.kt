package app.xercizleyici.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodMathTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun r(a: String, b: String) = DateRange(d(a), d(b))

    @Test fun startDay1() =
        assertEquals(r("2026-12-01", "2027-01-01"), PeriodMath.periodContaining(d("2026-12-06"), 1))
    @Test fun startDay10_beforeStart() =
        assertEquals(r("2026-11-10", "2026-12-10"), PeriodMath.periodContaining(d("2026-12-06"), 10))
    @Test fun startDay10_onStart() =
        assertEquals(r("2026-12-10", "2027-01-10"), PeriodMath.periodContaining(d("2026-12-10"), 10))
    @Test fun startDay28_feb27() =
        assertEquals(r("2027-01-28", "2027-02-28"), PeriodMath.periodContaining(d("2027-02-27"), 28))
    @Test fun startDay28_feb28() =
        assertEquals(r("2027-02-28", "2027-03-28"), PeriodMath.periodContaining(d("2027-02-28"), 28))
    @Test fun startDayCoerced() {
        assertEquals(PeriodMath.periodContaining(d("2027-03-30"), 28), PeriodMath.periodContaining(d("2027-03-30"), 31))
        assertEquals(PeriodMath.periodContaining(d("2027-03-30"), 1), PeriodMath.periodContaining(d("2027-03-30"), 0))
    }
    @Test fun nextAndPrevious_crossYear() {
        val dec = r("2026-12-01", "2027-01-01")
        assertEquals(r("2027-01-01", "2027-02-01"), PeriodMath.next(dec, 1))
        assertEquals(r("2026-11-01", "2026-12-01"), PeriodMath.previous(dec, 1))
        val p = r("2026-12-10", "2027-01-10")
        assertEquals(r("2027-01-10", "2027-02-10"), PeriodMath.next(p, 10))
        assertEquals(r("2026-11-10", "2026-12-10"), PeriodMath.previous(p, 10))
    }
    @Test fun next_withChangedStartDay_isTransitional() {
        assertEquals(r("2027-01-01", "2027-01-10"), PeriodMath.next(r("2026-12-01", "2027-01-01"), 10))
    }
    @Test fun contains() {
        val p = r("2026-12-01", "2027-01-01")
        assertTrue(d("2026-12-01") in p)
        assertTrue(d("2026-12-31") in p)
        assertFalse(d("2027-01-01") in p)
        assertFalse(d("2026-11-30") in p)
    }
    @Test fun daysLeft() {
        val p = r("2026-12-01", "2027-01-01")
        assertEquals(26, PeriodMath.daysLeft(p, d("2026-12-06")))
        assertEquals(1, PeriodMath.daysLeft(p, d("2026-12-31")))
        assertEquals(0, PeriodMath.daysLeft(p, d("2027-01-05")))
        assertEquals(31, PeriodMath.daysLeft(p, d("2026-11-20")))
    }
}
