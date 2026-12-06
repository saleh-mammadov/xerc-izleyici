package app.xercizleyici.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BudgetPeriodDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: BudgetPeriodDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.budgetPeriodDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun budgetPeriod_containing() = runTest {
        assertNull(dao.containing(100))
        assertNull(dao.latest())
        dao.insert(BudgetPeriod(startEpochDay = 100, endEpochDayExclusive = 130, budgetMinor = 50_000))
        dao.insert(BudgetPeriod(startEpochDay = 130, endEpochDayExclusive = 161, budgetMinor = 60_000))

        assertNull(dao.containing(99))
        assertEquals(50_000L, dao.containing(100)!!.budgetMinor)
        assertEquals(50_000L, dao.containing(129)!!.budgetMinor)
        assertEquals(60_000L, dao.containing(130)!!.budgetMinor)
        assertEquals(60_000L, dao.observeContaining(160).first()!!.budgetMinor)
        assertNull(dao.containing(161))
        assertNull(dao.observeContaining(161).first())

        assertEquals(130L, dao.latest()!!.startEpochDay)
        assertEquals(100L, dao.before(130)!!.startEpochDay)
        assertNull(dao.before(100))
        assertEquals(130L, dao.after(100)!!.startEpochDay)
        assertNull(dao.after(130))
    }
}
