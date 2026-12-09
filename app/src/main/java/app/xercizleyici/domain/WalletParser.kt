package app.xercizleyici.domain

import app.xercizleyici.data.RawNotification

data class ParsedPayment(val amountMinor: Long, val currency: String, val merchant: String?)

/** Extracts a payment (amount, currency, merchant) from a captured Google Wallet notification. */
object WalletParser {
    private val refundKeywords = listOf("refund", "geri qaytar", "qaytarıldı", "возврат", "iade")

    // Keywords match from a word start (suffixes such as "refunded"/"iadesi" are fine), never inside a word.
    private val refundRegex = Regex(
        refundKeywords.joinToString("|", prefix = """(?<!\p{L})(?:""", postfix = ")") { Regex.escape(it) },
        RegexOption.IGNORE_CASE,
    )
    private val walletNames = setOf("google wallet", "google pay", "wallet")

    private const val L = """(?<!\p{L})""" // no letter before a word token
    private const val R = """(?!\p{L})"""  // no letter after a word token
    private const val CURRENCY =
        """₼|${L}(?:AZN|manat|man)$R|\$|${L}USD$R|€|${L}EUR$R|₺|${L}(?:TRY|TL)$R|₽|${L}RUB$R|£|${L}GBP$R"""
    // Thousands groups (space, NBSP, narrow NBSP, '.' or ',') and an optional 1–2 digit decimal part.
    private const val NUMBER =
        """(?<![+\d.,/])(?<!\d[ \u00A0\u202F/\-])(?:\d{1,3}(?:[ \u00A0\u202F.,]\d{3})+|\d+)(?:[.,]\d{1,2})?(?!\d)(?![.,]\d)"""
    private const val WS = """[\s\u00A0\u202F]*"""

    private val amountRegex = Regex(
        "(?:(?<c1>$CURRENCY)$WS(?<n1>$NUMBER))|(?:(?<n2>$NUMBER)$WS(?<c2>$CURRENCY))",
        RegexOption.IGNORE_CASE,
    )
    private val labelPrefix = Regex("""^\p{L}+\s*:\s*""")
    private val leadingJunk = Regex("""^(?:at\s+|[·\-–:,;]\s*)+""", RegexOption.IGNORE_CASE)
    private val trailingJunk = Regex("""[\s·\-–:,;]+$""")

    fun isRefund(raw: RawNotification): Boolean =
        fields(raw).any { refundRegex.containsMatchIn(it) }

    fun parse(raw: RawNotification): ParsedPayment? =
        if (isRefund(raw)) null else parseIgnoringRefund(raw)

    /** Amount extraction without the refund check (review screen: refund notification kept as an expense). */
    fun parseIgnoringRefund(raw: RawNotification): ParsedPayment? {
        for (original in fields(raw)) {
            val field = stripBalanceLines(original)
            val match = amountRegex.find(field) ?: continue
            val number = (match.groups["n1"] ?: match.groups["n2"])!!.value
            val currencyToken = (match.groups["c1"] ?: match.groups["c2"])!!.value
            val amount = toMinor(number)?.takeIf { it > 0 } ?: continue
            val currency = currencyCode(currencyToken) ?: continue
            return ParsedPayment(amount, currency, merchant(raw, field, match))
        }
        return null
    }

    /** Best-effort merchant for a notification without a readable amount (title/text that is not the app name). */
    fun merchantGuess(raw: RawNotification): String? {
        val candidate = listOf(raw.title, raw.text).firstOrNull { !it.isNullOrBlank() && !isWalletName(it) }
            ?: return null
        val trimmed = candidate.trim()
        return trimmed.replace(labelPrefix, "").trim().ifBlank { trimmed }
    }

    private fun fields(raw: RawNotification): List<String> =
        listOf(
            raw.title, raw.titleBig, raw.text, raw.bigText, raw.subText,
            raw.summaryText, raw.infoText, raw.textLines,
        ).filterNot { it.isNullOrBlank() }.map { BankText.clean(it!!) }

    private val balanceLine = Regex("""^(?:Balans|Balance|Qalıq|Bakiye)(?!\p{L})""", RegexOption.IGNORE_CASE)

    /** True when the line (after cleaning/trimming) starts with a balance keyword. */
    internal fun isBalanceLine(line: String): Boolean = balanceLine.containsMatchIn(BankText.clean(line).trim())

    /** Drops balance lines: their amounts are never the transaction amount. */
    internal fun stripBalanceLines(text: String): String =
        text.lines().filterNot { isBalanceLine(it) }.joinToString("\n")

    /** First non-balance amount in [text] as (minor units, ISO currency), or null. */
    internal fun findAmount(text: String): Pair<Long, String>? {
        val match = amountRegex.find(stripBalanceLines(BankText.clean(text))) ?: return null
        val number = (match.groups["n1"] ?: match.groups["n2"])!!.value
        val token = (match.groups["c1"] ?: match.groups["c2"])!!.value
        val amount = toMinor(number)?.takeIf { it > 0 } ?: return null
        val currency = currencyCode(token) ?: return null
        return amount to currency
    }

    private fun merchant(raw: RawNotification, amountField: String, match: MatchResult): String? {
        val candidate = listOf(raw.title, raw.text).firstOrNull { f ->
            !f.isNullOrBlank() &&
                !amountRegex.containsMatchIn(f) &&
                !isWalletName(f)
        }
        if (candidate != null) {
            val trimmed = candidate.trim()
            return trimmed.replace(labelPrefix, "").trim().ifBlank { trimmed }
        }
        val rest = amountField.removeRange(match.range)
            .trim()
            .replace(labelPrefix, "")
            .replace(leadingJunk, "")
            .replace(trailingJunk, "")
            .trim()
        return rest.ifBlank { null }
    }

    /** "Google Wallet", "Wallet · Ödəniş" etc.: the title starts with the app name. */
    private fun isWalletName(field: String): Boolean {
        val f = field.trim().lowercase()
        return walletNames.any { name ->
            f.startsWith(name) && (f.length == name.length || !f[name.length].isLetter())
        }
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
