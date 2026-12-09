package app.xercizleyici.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SourceAppDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: SourceAppDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.sourceAppDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun sourceApp_upsertAndAllowed() = runTest {
        dao.upsert(SourceApp("a.b", SourceState.ALLOWED, "A", 1))
        dao.upsert(SourceApp("c.d", SourceState.ALLOWED, "C", 1))
        assertEquals(setOf("a.b", "c.d"), dao.allowedPackages().toSet())
        dao.upsert(SourceApp("a.b", SourceState.DENIED, "A", 2))
        assertEquals(listOf("c.d"), dao.allowedPackages())
        assertEquals(SourceState.DENIED, dao.get("a.b")?.state)
        assertEquals(2, dao.observeAll().first().size)
    }

    @Test
    fun ownCard_insertIgnoreKeepsFirst() = runTest {
        val cards = db.ownCardDao()
        assertTrue(cards.insertIgnore(OwnCard("1234", "Birbank", false, 1)) > 0)
        assertEquals(-1L, cards.insertIgnore(OwnCard("1234", "Other", true, 2)))
        assertEquals("Birbank", cards.all().single().bankLabel)
        cards.delete("1234")
        assertTrue(cards.all().isEmpty())
    }
}
