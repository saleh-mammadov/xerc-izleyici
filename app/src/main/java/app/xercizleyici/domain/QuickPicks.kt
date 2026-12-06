package app.xercizleyici.domain

data class QuickPickSource(val label: String, val amountMinor: Long, val categoryId: Long, val occurredAt: Long)

data class QuickPick(val label: String, val amountMinor: Long, val categoryId: Long)

object QuickPicks {
    private const val WINDOW_MS = 30L * 24 * 60 * 60 * 1000

    fun top(sources: List<QuickPickSource>, now: Long, limit: Int = 4): List<QuickPick> {
        val since = now - WINDOW_MS
        return sources
            .filter { it.occurredAt >= since && it.label.isNotBlank() }
            .groupBy { Triple(it.label.trim().lowercase(), it.amountMinor, it.categoryId) }
            .values
            .map { group -> group.size to group.maxBy { it.occurredAt } }
            .sortedWith(compareByDescending<Pair<Int, QuickPickSource>> { it.first }.thenByDescending { it.second.occurredAt })
            .take(limit.coerceAtLeast(0))
            .map { (_, latest) -> QuickPick(latest.label.trim(), latest.amountMinor, latest.categoryId) }
    }
}
