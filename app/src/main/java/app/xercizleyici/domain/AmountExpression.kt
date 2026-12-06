package app.xercizleyici.domain

/**
 * Evaluates a simple amount expression such as `12+3,5` or `10-2.25` into minor units.
 * Returns null for anything malformed; a result ≤ 0 is returned as-is (caller validates).
 */
object AmountExpression {
    private val operand = Regex("""(\d+)(?:[.,](\d{1,2}))?""")

    fun evaluate(input: String): Long? {
        val s = input.filterNot { it.isWhitespace() || it == '\u00A0' || it == '\u202F' }
            .replace('−', '-')
        if (s.isEmpty()) return null
        var total = 0L
        var sign = 1L
        var start = 0
        try {
            for (i in 0..s.length) {
                if (i == s.length || s[i] == '+' || s[i] == '-') {
                    val value = parseOperand(s.substring(start, i)) ?: return null
                    total = Math.addExact(total, Math.multiplyExact(sign, value))
                    if (i < s.length) sign = if (s[i] == '-') -1L else 1L
                    start = i + 1
                }
            }
        } catch (_: ArithmeticException) {
            return null
        }
        return total
    }

    private fun parseOperand(token: String): Long? {
        val m = operand.matchEntire(token) ?: return null
        val whole = m.groupValues[1].toLongOrNull() ?: return null
        val frac = m.groupValues[2].padEnd(2, '0').toLong()
        return Math.addExact(Math.multiplyExact(whole, 100L), frac)
    }
}
