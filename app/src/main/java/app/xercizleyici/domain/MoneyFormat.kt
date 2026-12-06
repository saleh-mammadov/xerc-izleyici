package app.xercizleyici.domain

/** Formats minor units (qəpik) as `1 234,56 ₼`. */
object MoneyFormat {
    fun format(minor: Long): String = formatPlain(minor) + " ₼"

    fun formatPlain(minor: Long): String {
        // String-based so Long.MIN_VALUE does not overflow on negation.
        val digits = minor.toString().removePrefix("-").padStart(3, '0')
        val whole = digits.dropLast(2)
        val fraction = digits.takeLast(2)
        val grouped = whole.reversed().chunked(3).joinToString(" ").reversed()
        return (if (minor < 0) "-" else "") + grouped + "," + fraction
    }
}
