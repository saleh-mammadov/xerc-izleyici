package app.xercizleyici.ui.theme

import androidx.compose.ui.graphics.Color

object XercColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF121212)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9C9C9C)
    val Spent = Color(0xFFFF5C5C)
    val Remaining = Color(0xFF3DDC84)
    val PrimaryButton = Color(0xFF3DDC84)
    val OnPrimaryButton = Color(0xFF000000)
    val DonutRemaining = Color(0xFFFFFFFF)

    val Groceries = Color(0xFF338CED)
    val Cafe = Color(0xFFE76624)
    val Transport = Color(0xFF00A888)
    val Subscriptions = Color(0xFFD28E05)
    val Entertainment = Color(0xFFE24D8B)
    val Health = Color(0xFF0AAC23)
    val Clothing = Color(0xFF9887EF)
    val Other = Color(0xFFEB6263)
    val Uncategorized = Color(0xFF8A8A8A)

    /** Fixed color per seeded category id (never by rank); unknown ids use the uncategorised gray. */
    fun categoryColor(id: Long): Color = when (id) {
        1L -> Groceries
        2L -> Cafe
        3L -> Transport
        4L -> Subscriptions
        5L -> Entertainment
        6L -> Health
        7L -> Clothing
        8L -> Other
        else -> Uncategorized
    }
}
