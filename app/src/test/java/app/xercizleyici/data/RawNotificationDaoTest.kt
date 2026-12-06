package app.xercizleyici.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RawNotificationDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: RawNotificationDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.rawNotificationDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun n(key: String = "k1", postTime: Long = 1000, text: String? = "t") = RawNotification(
        packageName = "com.google.android.apps.walletnfcrel",
        notificationKey = key,
        postTime = postTime,
        channelId = null,
        category = null,
        title = "Title",
        text = text,
        bigText = null,
        subText = null,
        tickerText = null,
        capturedAt = 5000,
    )

    @Test
    fun insert_sameKeyAndTime_ignored() = runTest {
        val first = dao.insert(n())
        val second = dao.insert(n())
        assertTrue(first > 0)
        assertEquals(-1L, second)
        assertEquals(1, dao.count())
    }

    @Test
    fun insert_sameKeyNewTime_kept() = runTest {
        dao.insert(n(postTime = 1000))
        dao.insert(n(postTime = 2000))
        assertEquals(2, dao.count())
    }

    @Test
    fun observeAll_newestFirst() = runTest {
        dao.insert(n(postTime = 1000))
        dao.insert(n(postTime = 3000))
        dao.insert(n(postTime = 2000))
        assertEquals(listOf(3000L, 2000L, 1000L), dao.observeAll().first().map { it.postTime })
    }

    @Test
    fun roundTrip_keepsUnicode() = runTest {
        val s = "Bravo-da 23,40 ₼ ödədiniz. Şəkər, çörək, ğıöü"
        dao.insert(n(text = s))
        assertEquals(s, dao.observeAll().first().single().text)
    }

    @Test
    fun observeLastPostTime_nullThenMax() = runTest {
        assertNull(dao.observeLastPostTime().first())
        dao.insert(n(postTime = 1000))
        dao.insert(n(postTime = 3000))
        dao.insert(n(postTime = 2000))
        assertEquals(3000L, dao.observeLastPostTime().first())
    }

    @Test
    fun roundTrip_keepsExtraTextColumns() = runTest {
        dao.insert(
            n().copy(titleBig = "TB", summaryText = "S", infoText = "I", textLines = "a\nb"),
        )
        val row = dao.observeAll().first().single()
        assertEquals("TB", row.titleBig)
        assertEquals("S", row.summaryText)
        assertEquals("I", row.infoText)
        assertEquals("a\nb", row.textLines)
    }
}
