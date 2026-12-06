package app.xercizleyici.ui.subscriptions

/**
 * Azerbaijani possessive suffix after a day number, as in "Hər ayın 5-i", "12-si", "19-u", "30-u".
 * It follows vowel harmony of the number's last spoken word.
 */
object DaySuffix {
    private val ones = arrayOf("", "i", "si", "ü", "ü", "i", "sı", "si", "i", "u")

    fun of(day: Int): String {
        require(day in 1..31) { "day $day" }
        if (day % 10 != 0) return ones[day % 10]
        return when (day) {
            10 -> "u" // on
            20 -> "si" // iyirmi
            else -> "u" // otuz
        }
    }
}
