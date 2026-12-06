package app.xercizleyici.domain

import app.xercizleyici.data.RawNotification

data class ParsedPayment(val amountMinor: Long, val currency: String, val merchant: String?)

/** Extracts a payment (amount, currency, merchant) from a captured Google Wallet notification. */
object WalletParser {
    private val refundKeywords = listOf("refund", "geri qaytar", "qaytarıldı", "возврат", "iade")
    private val walletNames = setOf("google wallet", "google pay", "wallet")

    private const val L = """(?<!\p{L})""" // no letter before a word token
    private const val R = """(?!\p{L})"""  // no letter after a word token
    private const val CURRENCY =
        """₼|${L}(?:AZN|manat|man)$R|\$|${L}USD$R|€|${L}EUR$R|₺|${L}(?:TRY|TL)$R|₽|${L}RUB$R|£|${L}GBP$R"""
    // Thousands groups (space, NBSP, narrow NBSP, '.' or ',') and an optional 1–2 digit decimal part.
    private const val NUMBER =
        """(?<![\d.,])(?:\d{1,3}(?:[ \u00A0\u202F.,]\d{3})+|\d+)(?:[.,]\d{1,2})?(?!\d)(?![.,]\d)"""
    private const val WS = """[\s\u00A0\u202F]*"""

    private val amountRegex = Regex(
        "(?:(?<c1>$CURRENCY)$WS(?<n1>$NUMBER))|(?:(?<n2>$NUMBER)$WS(?<c2>$CURRENCY))",
        RegexOption.IGNORE_CASE,
    )
    private val leadingJunk = Regex("""^(?:at\s+|[·\-–:,;]\s*)+""", RegexOption.IGNORE_CASE)
    private val trailingJunk = Regex("""[\s·\-–:,;]+$""")

    fun isRefund(raw: RawNotification): Boolean =
        fields(raw).any { f -> refundKeywords.any { f.contains(it, ignoreCase = true) } }

    fun parse(raw: RawNotification): ParsedPayment? {
        if (isRefund(raw)) return null
        for (field in fields(raw)) {
            val match = amountRegex.find(field) ?: continue
            val number = (match.groups["n1"] ?: match.groups["n2"])!!.value
            val currencyToken = (match.groups["c1"] ?: match.groups["c2"])!!.value
            val amount = toMinor(number) ?: continue
            val currency = currencyCode(currencyToken) ?: continue
            return ParsedPayment(amount, currency, merchant(raw, field, match))
        }
        return null
    }

    private fun fields(raw: RawNotification): List<String> =
        listOf(
            raw.title, raw.titleBig, raw.text, raw.bigText, raw.subText,
            raw.summaryText, raw.infoText, raw.textLines,
        ).filterNot { it.isNullOrBlank() }.map { it!! }

    private fun merchant(raw: RawNotification, amountField: String, match: MatchResult): String? {
        val candidate = listOf(raw.title, raw.text).firstOrNull { f ->
            !f.isNullOrBlank() &&
                !amountRegex.containsMatchIn(f) &&
                f.trim().lowercase() !in walletNames
        }
        if (candidate != null) return candidate.trim()
        val rest = amountField.removeRange(match.range)
            .trim()
            .replace(leadingJunk, "")
            .replace(trailingJunk, "")
            .trim()
        return rest.ifBlank { null }
    }

    private fun toMinor(number: String): Long? {
        val lastSep = number.indexOfLast { it == '.' || it == ',' }
        val hasDecimal = lastSep >= 0 && number.length - lastSep - 1 in 1..2
        val wholePart = if (hasDecimal) number.substring(0, lastSep) else number
        val fracPart = if (hasDecimal) number.substring(lastSep + 1) else ""
        val whole = wholePart.filter { it.isDigit() }.toLongOrNull() ?: return null
        val frac = fracPart.padEnd(2, '0').toLong()
        return try {
            Math.addExact(Math.multiplyExact(whole, 100L), frac)
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun currencyCode(token: String): String? = when (token.uppercase()) {
        "₼", "AZN", "MAN", "MANAT" -> "AZN"
        "$", "USD" -> "USD"
        "€", "EUR" -> "EUR"
        "₺", "TL", "TRY" -> "TRY"
        "₽", "RUB" -> "RUB"
        "£", "GBP" -> "GBP"
        else -> null
    }
}
