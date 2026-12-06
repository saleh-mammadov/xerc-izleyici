package app.xercizleyici.data.repo

import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.Category
import app.xercizleyici.data.CategorySeeds
import kotlinx.coroutines.flow.Flow

/** The 9 fixed categories: names are editable, nothing is added or removed. */
class CategoryRepository(private val db: AppDatabase) {
    private val dao get() = db.categoryDao()

    /** Idempotent: inserts missing seeds only, never overwrites renamed categories. */
    suspend fun ensureSeeded() = dao.insertAllIgnore(CategorySeeds)

    fun observeAll(): Flow<List<Category>> = dao.observeAll()

    /** Trims [name]; a blank name is ignored (the category keeps its current name). */
    suspend fun rename(id: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        dao.rename(id, trimmed)
    }
}
