package app.xercizleyici.domain

import app.xercizleyici.data.RawNotification

enum class BankKind { PURCHASE, OWN_TRANSFER, OTHER_TRANSFER, CASH_WITHDRAWAL, INCOMING }

data class Classified(
    val kind: BankKind,
    val amountMinor: Long,
    val currency: String,
    val merchant: String?,
    val sourceCard: String?,
    val targetCard: String?,
    val targetBank: String?,
)

/** Classifies a bank app notification (purchase, transfer, cash withdrawal, incoming). Pure, no I/O. */
object BankClassifier {
    private const val L = """(?<!\p{L})"""
    private const val R = """(?!\p{L})"""
    private val incomingRegex = Regex(
        // "Köçürməni göndərən Leobank" (Birbank): money arrived from another account.
        "🤑|${L}(?:mədaxil|daxil oldu|göndərən|(?:received|credited)${R})", RegexOption.IGNORE_CASE,
    )
    // '+' directly before a number that is followed by a currency (so phone numbers do not count).
    private val plusAmount = Regex(
        """(?<![\w+])\+\s*\d[\d  .,]*?\s*(?:₼|${L}(?:AZN|manat|man|USD|EUR|TRY|TL|RUB|GBP)${R}|[$€₺₽£])""",
        RegexOption.IGNORE_CASE,
    )
    private val cashRegex = Regex(
        "${L}(?:nağdlaşdırma|nağd pul|(?:ATM|cash withdrawal)${R})", RegexOption.IGNORE_CASE,
    )
    private val transferRegex = Regex(
        "${L}(?:köçürmə|transfer${R})", RegexOption.IGNORE_CASE,
    )
    private val targetRegex = Regex("""alan\s+(\S+)[・•*\s]*(\d{4})""", RegexOption.IGNORE_CASE)
    private val sourceRegex = Regex("""(?:Kart|Card)\s*:?\s*[\d*•]*?(\d{4})(?![\d*•])""", RegexOption.IGNORE_CASE)
    private val cardMask = Regex("""[*•]{2,}\s*\d{4}""")
    private val maskedCard = Regex("""[*•]{2,}\s*(\d{4})(?!\d)""")
    private val sourceLine = Regex("""^\s*(?:Kart|Card)$R""", RegexOption.IGNORE_CASE)
    // A real transaction labels its lines ("Kart: …", "Məbləğ: …", "Balans …"); adverts write sentences.
    private val labelLine = Regex(
        """^\s*(?:Məbləğ|Balans|Balance|Qalıq|Bakiye|Kart|Card|Hesab)$R""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
    )
    // Advert wording (e.g. Birbank's "Ödənişi karta qaytaraq? … Təklif 24 saat keçərlidir").
    private val promoRegex = Regex(
        "${L}(?:təklif|keçərlidir|kampaniya|endirim|tələsin|hissələrə böl|cashback qazan)", RegexOption.IGNORE_CASE,
    )

    /** False for adverts and other sentences that merely mention an amount. */
    private fun isTransaction(text: String, incoming: Boolean): Boolean {
        val masked = cardMask.containsMatchIn(text)
        if (promoRegex.containsMatchIn(text) && !masked) return false
        return masked || incoming || labelLine.containsMatchIn(text)
    }

    fun classify(raw: RawNotification, ownCards: Set<String>): Classified? {
        val fields = listOf(
            raw.title, raw.titleBig, raw.text, raw.bigText, raw.subText,
            raw.summaryText, raw.infoText, raw.textLines,
        ).filterNot { it.isNullOrBlank() }.map { BankText.clean(it!!) }
        val all = fields.joinToString("\n")
        val plus = all.lines().filterNot { WalletParser.isBalanceLine(it) }.any { plusAmount.containsMatchIn(it) }
        // A leading '+' blocks the shared number regex, so blank it out for the amount search only.
        val (amountMinor, currency) = fields
            .firstNotNullOfOrNull { WalletParser.findAmount(it.replace('+', ' ')) } ?: return null
        val incoming = plus || incomingRegex.containsMatchIn(all)
        if (!isTransaction(all, incoming)) return null

        val source = sourceRegex.find(all)?.groupValues?.get(1)
        val target = targetRegex.find(all)
        // Leobank names the recipient card by its mask alone ("💸 30 ₼ / 411111****5503 / Şərh: Karta köçürmə").
        val targetCard = target?.groupValues?.get(2) ?: all.lines()
            .filterNot { sourceLine.containsMatchIn(it) }
            .firstNotNullOfOrNull { maskedCard.find(it)?.groupValues?.get(1) }
        val targetBank = target?.groupValues?.get(1)?.trimEnd { !it.isLetterOrDigit() }?.ifBlank { null }

        val kind = when {
            incoming -> BankKind.INCOMING
            cashRegex.containsMatchIn(all) -> BankKind.CASH_WITHDRAWAL
            transferRegex.containsMatchIn(all) ->
                if (targetCard != null && targetCard in ownCards) BankKind.OWN_TRANSFER else BankKind.OTHER_TRANSFER
            else -> BankKind.PURCHASE
        }
        val isTransfer = kind == BankKind.OWN_TRANSFER || kind == BankKind.OTHER_TRANSFER
        return Classified(
            kind = kind,
            amountMinor = amountMinor,
            currency = currency,
            merchant = if (kind == BankKind.PURCHASE) merchant(raw) else null,
            sourceCard = source,
            targetCard = if (isTransfer) targetCard else null,
            targetBank = if (isTransfer) targetBank else null,
        )
    }

    /** First body line that is not a "label: value" line, a balance line or an amount. */
    private fun merchant(raw: RawNotification): String? =
        listOf(raw.text, raw.bigText).filterNot { it.isNullOrBlank() }
            .flatMap { BankText.clean(it!!).lines() }
            .map { it.trim() }
            .firstOrNull { line ->
                line.isNotEmpty() && ':' !in line && !WalletParser.isBalanceLine(line) &&
                    WalletParser.findAmount(line) == null
            }

    fun looksLikeBankMessage(text: String): Boolean {
        val t = BankText.clean(text)
        if (WalletParser.findAmount(t.replace('+', ' ')) == null) return false
        return isTransaction(t, incoming = false)
    }

    fun account(appLabel: String, card: String?): String =
        if (card.isNullOrBlank()) appLabel else "$appLabel ••$card"
}
