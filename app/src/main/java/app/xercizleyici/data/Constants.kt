package app.xercizleyici.data

object CategoryIds {
    const val ERZAQ = 1L
    const val KAFE = 2L
    const val NEQLIYYAT = 3L
    const val ABUNELIK = 4L
    const val EYLENCE = 5L
    const val SAGLAMLIQ = 6L
    const val GEYIM = 7L
    const val DIGER = 8L
    const val KATEQORIYASIZ = 9L
}

object ExpenseSource {
    const val WALLET = "WALLET"
    const val BANK = "BANK"
    const val CASH = "CASH"
    const val SUBSCRIPTION = "SUBSCRIPTION"
}

object ExpenseStatus {
    const val OK = "OK"
    const val NEEDS_AZN = "NEEDS_AZN"
    const val POSSIBLE_DUPLICATE = "POSSIBLE_DUPLICATE"
}

object ReviewReason {
    const val UNPARSED = "UNPARSED"
    const val POSSIBLE_DUPLICATE = "POSSIBLE_DUPLICATE"
    const val NEEDS_AZN = "NEEDS_AZN"
    const val REFUND = "REFUND"
    const val UNCONFIRMED_BANK = "UNCONFIRMED_BANK"
    const val OTHER_TRANSFER = "OTHER_TRANSFER"
}

object ExpenseKind {
    const val EXPENSE = "EXPENSE"
    const val OWN_TRANSFER = "OWN_TRANSFER"
    const val CASH_WITHDRAWAL = "CASH_WITHDRAWAL"
    const val OTHER_TRANSFER = "OTHER_TRANSFER"
    const val NOT_EXPENSE = "NOT_EXPENSE"
    const val INCOMING = "INCOMING"
}

object SourceState {
    const val ALLOWED = "ALLOWED"
    const val DENIED = "DENIED"
}

/** Initially allowed notification sources: package name to label. */
val SourceAppSeeds: List<Pair<String, String>> = listOf(
    "az.kapitalbank.mbanking" to "Birbank",
    "com.ftfarm.leo" to "Leobank",
    "com.m10" to "m10",
    "com.google.android.apps.walletnfcrel" to "Google Wallet",
    "com.google.android.gms" to "Google Play xidmətləri",
)

/**
 * Initially known own cards: none. Cards are learned from bank notifications (the card a payment
 * was made with) or added in Settings → Bank tətbiqləri.
 */
val OwnCardSeeds: List<Pair<String, String>> = emptyList()

object DebtDirection {
    const val LENT = "LENT"
    const val BORROWED = "BORROWED"
}

/** The 9 fixed categories (spec: fixed ids, fixed colors, sortOrder = id). */
val CategorySeeds: List<Category> = listOf(
    Category(CategoryIds.ERZAQ, "Ərzaq", 0xFF338CED, 1),
    Category(CategoryIds.KAFE, "Kafe və restoran", 0xFFE76624, 2),
    Category(CategoryIds.NEQLIYYAT, "Nəqliyyat", 0xFF00A888, 3),
    Category(CategoryIds.ABUNELIK, "Abunəliklər", 0xFFD28E05, 4),
    Category(CategoryIds.EYLENCE, "Əyləncə", 0xFFE24D8B, 5),
    Category(CategoryIds.SAGLAMLIQ, "Sağlamlıq", 0xFF0AAC23, 6),
    Category(CategoryIds.GEYIM, "Geyim", 0xFF9887EF, 7),
    Category(CategoryIds.DIGER, "Digər", 0xFFEB6263, 8),
    Category(CategoryIds.KATEQORIYASIZ, "Kateqoriyasız", 0xFF8A8A8A, 9),
)
