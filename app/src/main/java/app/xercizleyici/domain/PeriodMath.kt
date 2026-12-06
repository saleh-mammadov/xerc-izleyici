package app.xercizleyici.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DateRange(val start: LocalDate, val endExclusive: LocalDate) {
    operator fun contains(d: LocalDate): Boolean = !d.isBefore(start) && d.isBefore(endExclusive)
}

/** Monthly budget periods that start on [startDay] (coerced to 1..28). */
object PeriodMath {
    fun periodContaining(date: LocalDate, startDay: Int): DateRange {
        val day = startDay.coerceIn(1, 28)
        val start = if (date.dayOfMonth >= day) date.withDayOfMonth(day)
        else date.minusMonths(1).withDayOfMonth(day)
        return DateRange(start, start.plusMonths(1))
    }

    /** Starts where [r] ends and ends at the next boundary for [startDay] (shorter when the start day changed). */
    fun next(r: DateRange, startDay: Int): DateRange =
        DateRange(r.endExclusive, periodContaining(r.endExclusive, startDay).endExclusive)

    /** Ends where [r] starts and starts at the previous boundary for [startDay]. */
    fun previous(r: DateRange, startDay: Int): DateRange =
        DateRange(periodContaining(r.start.minusDays(1), startDay).start, r.start)

    /** Days from [today] (inclusive) to the end of [r]; 0 after the period, full length before it. */
    fun daysLeft(r: DateRange, today: LocalDate): Int {
        val from = if (today.isBefore(r.start)) r.start else today
        return ChronoUnit.DAYS.between(from, r.endExclusive).coerceAtLeast(0).toInt()
    }
}
