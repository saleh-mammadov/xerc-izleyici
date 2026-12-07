package app.xercizleyici.ui.category

import app.xercizleyici.domain.DateRange
import java.time.LocalDate

/** Optional `?start=&end=` (epoch days, end exclusive) of the category route; -1 = current period. */
object CategoryRanges {
    const val NONE = -1L

    fun fromArgs(startEpochDay: Long, endEpochDayExclusive: Long): DateRange? =
        if (startEpochDay < 0 || endEpochDayExclusive <= startEpochDay) null
        else DateRange(LocalDate.ofEpochDay(startEpochDay), LocalDate.ofEpochDay(endEpochDayExclusive))
}
