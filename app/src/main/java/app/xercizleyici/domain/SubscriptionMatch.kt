package app.xercizleyici.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

object SubscriptionMatch {
    fun nameMatches(subName: String, merchant: String?): Boolean {
        if (merchant == null) return false
        val a = MerchantKey.normalize(subName)
        val b = MerchantKey.normalize(merchant)
        if (a.length < 3 || b.length < 3) return false
        return a.contains(b) || b.contains(a)
    }

    fun dueDate(month: YearMonth, dayOfMonth: Int): LocalDate =
        month.atDay(dayOfMonth.coerceIn(1, month.lengthOfMonth()))

    fun isNear(a: LocalDate, b: LocalDate, days: Int = 3): Boolean =
        abs(ChronoUnit.DAYS.between(a, b)) <= days
}
