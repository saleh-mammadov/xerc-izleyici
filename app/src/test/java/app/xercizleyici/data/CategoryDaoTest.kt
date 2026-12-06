package app.xercizleyici.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoryDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: CategoryDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback)
            .allowMainThreadQueries()
            .build()
        dao = db.categoryDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun freshDatabase_seedsCategories_renameSurvivesReseed() = runTest {
        assertEquals(CategorySeeds, dao.observeAll().first())
        dao.rename(CategoryIds.KAFE, "Restoran")
        dao.insertAllIgnore(CategorySeeds)
        val all = dao.getAll()
        assertEquals(9, all.size)
        assertEquals("Restoran", all.single { it.id == CategoryIds.KAFE }.name)
    }
}
