package app.xercizleyici.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.backup.BackupRepository
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class BackupWorkerTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var repo: BackupRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(context)
        repo = BackupRepository(db, settings, now = { 7_000L })
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun keepsNewestFour() = runTest {
        val dir = tmp.newFolder()
        listOf("2026-11-01", "2026-11-08", "2026-11-15", "2026-11-22", "2026-11-29").forEach {
            java.io.File(dir, "xerc-izleyici-$it.json").writeText("{}")
        }
        java.io.File(dir, "other.txt").writeText("keep me")

        val ok = BackupWorker.runBackup(FileBackupTarget(dir), repo, today = { LocalDate.of(2026, 12, 6) })

        assertTrue(ok)
        assertEquals(
            listOf(
                "other.txt", "xerc-izleyici-2026-11-15.json", "xerc-izleyici-2026-11-22.json",
                "xerc-izleyici-2026-11-29.json", "xerc-izleyici-2026-12-06.json",
            ),
            dir.list()!!.sorted(),
        )
        assertTrue(java.io.File(dir, "xerc-izleyici-2026-12-06.json").readText().contains("\"format\":2"))
        val s = settings.current()
        assertEquals(7_000L, s.lastBackupAt)
        assertFalse(s.lastBackupFailed)
    }

    @Test
    fun missingFolder_setsFailed() = runTest {
        val gone = java.io.File(tmp.root, "nope")
        val ok = BackupWorker.runBackup(FileBackupTarget(gone), repo, today = { LocalDate.of(2026, 12, 6) })
        assertFalse(ok)
        assertTrue(settings.current().lastBackupFailed)
    }

    @Test
    fun failedWrite_keepsOldSameDayFile() = runTest {
        val dir = tmp.newFolder()
        val old = java.io.File(dir, "xerc-izleyici-2026-12-06.json").apply { writeText("OLD") }
        val target = FileBackupTarget(dir)

        val failed = runCatching { target.write(old.name) { out -> out.write("par".toByteArray()); error("disk full") } }

        assertTrue(failed.isFailure)
        assertEquals("OLD", old.readText())
        assertEquals(listOf(old.name), dir.list()!!.toList())
    }
}
