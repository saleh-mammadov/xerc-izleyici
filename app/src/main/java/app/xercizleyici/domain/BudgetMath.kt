package app.xercizleyici.domain

import java.math.BigDecimal
import java.math.RoundingMode

object BudgetMath {
    fun remaining(budget: Long, spent: Long): Long = budget - spent

    /** Percent of [budget] used, rounded half-up; 0 when budget ≤ 0. Not capped at 100. */
    fun percentUsed(budget: Long, spent: Long): Int =
        if (budget <= 0) 0 else percent(spent, budget)

    /** Change from [previous] to [current] in percent, rounded half-up (away from zero); null when previous is 0. */
    fun changePercent(current: Long, previous: Long): Int? =
        if (previous == 0L) null
        else percent(BigDecimal.valueOf(current).subtract(BigDecimal.valueOf(previous)), BigDecimal.valueOf(previous).abs())

    private fun percent(numerator: Long, denominator: Long): Int =
        percent(BigDecimal.valueOf(numerator), BigDecimal.valueOf(denominator))

    private fun percent(numerator: BigDecimal, denominator: BigDecimal): Int =
        numerator.multiply(BigDecimal.valueOf(100))
            .divide(denominator, 0, RoundingMode.HALF_UP)
            .toInt()
}
