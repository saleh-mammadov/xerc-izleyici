package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.CategorySeeds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoryTagRepositoryTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun ensureSeeded_isIdempotent_andKeepsRenames() = runTest {
        val repo = CategoryRepository(db)
        repo.ensureSeeded()
        repo.rename(CategoryIds.ERZAQ, "  Market  ")
        repo.rename(CategoryIds.KAFE, "   ")
        repo.ensureSeeded()

        val all = repo.observeAll().first()
        assertEquals(CategorySeeds.map { it.id }, all.map { it.id })
        assertEquals("Market", all.first { it.id == CategoryIds.ERZAQ }.name)
        assertEquals("Kafe və restoran", all.first { it.id == CategoryIds.KAFE }.name)
    }

    @Test
    fun tagNames_normalized() = runTest {
        assertEquals("səyahət", TagRepository.normalize("  #Səyahət "))
        assertEquals("istanbul", TagRepository.normalize("#ISTANBUL"))
        assertEquals(listOf("a", "b"), TagRepository.normalizeAll(listOf("#A", " b", "a", "#", "  ")))
    }
}
