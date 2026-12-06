package app.xercizleyici.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickPicksTest {
    private val day = 86_400_000L
    private val now = 100 * day

    private fun s(label: String, amount: Long, cat: Long, daysAgo: Long) =
        QuickPickSource(label, amount, cat, now - daysAgo * day)

    @Test fun groupsSortsAndLimits() {
        val sources = listOf(
            s("Çay", 100, 2, 1),
            s("çay ", 100, 2, 2),
            s("Çay", 100, 2, 3),
            s("Metro", 50, 3, 5),
            s("Metro", 50, 3, 6),
            s("Çörək", 80, 1, 1),
            s("Su", 60, 1, 0),
            s("Kofe", 400, 2, 4),
            s("Bilet", 1000, 5, 10),
        )
        val top = QuickPicks.top(sources, now)
        assertEquals(
            listOf(
                QuickPick("Çay", 100, 2),
                QuickPick("Metro", 50, 3),
                QuickPick("Su", 60, 1),
                QuickPick("Çörək", 80, 1),
            ),
            top,
        )
    }

    @Test fun differentAmountOrCategory_areSeparate() {
        val top = QuickPicks.top(listOf(s("Çay", 100, 2, 1), s("Çay", 120, 2, 2), s("Çay", 100, 1, 3)), now)
        assertEquals(3, top.size)
    }

    @Test fun skipsOldAndBlank() {
        val top = QuickPicks.top(listOf(s("  ", 100, 2, 1), s("Old", 100, 2, 31), s("New", 100, 2, 30)), now)
        assertEquals(listOf(QuickPick("New", 100, 2)), top)
    }

    @Test fun labelIsMostRecentSpelling() {
        val top = QuickPicks.top(listOf(s("cay", 100, 2, 3), s("Cay", 100, 2, 1), s("CAY", 100, 2, 2)), now, limit = 1)
        assertEquals(listOf(QuickPick("Cay", 100, 2)), top)
    }
}
