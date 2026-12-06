package app.xercizleyici.data.repo

import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.Expense
import app.xercizleyici.data.Tag
import kotlinx.coroutines.flow.Flow
import java.util.Locale

class TagRepository(private val db: AppDatabase) {
    fun observeAll(): Flow<List<Tag>> = db.tagDao().observeAll()

    fun observeExpensesForTag(name: String): Flow<List<Expense>> =
        db.tagDao().observeExpensesForTag(normalize(name))

    companion object {
        /** Trim, drop leading '#', lowercase with [Locale.ROOT]; may return "" for a blank tag. */
        fun normalize(name: String): String =
            name.trim().trimStart('#').trim().lowercase(Locale.ROOT)

        /** Normalized, non-blank, distinct (first occurrence order). */
        fun normalizeAll(names: List<String>): List<String> =
            names.map(::normalize).filter { it.isNotEmpty() }.distinct()
    }
}
