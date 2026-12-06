package app.xercizleyici.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val dbFile = instrumentation.targetContext.getDatabasePath("migration-test.db")

    // Driver-based helper: the SupportSQLite variant rejects absolute paths on Windows/Robolectric.
    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = instrumentation,
        file = dbFile,
        driver = AndroidSQLiteDriver(),
        databaseClass = AppDatabase::class,
    )

    private fun SQLiteConnection.count(sql: String, vararg args: String): Long =
        prepare(sql).use { st ->
            args.forEachIndexed { i, a -> st.bindText(i + 1, a) }
            st.step()
            st.getLong(0)
        }

    @Test
    fun migration1To2_keepsRawNotifications() {
        helper.createDatabase(1).use { c ->
            c.execSQL(
                "INSERT INTO raw_notification (packageName, notificationKey, postTime, channelId, " +
                    "category, title, text, bigText, subText, tickerText, titleBig, summaryText, " +
                    "infoText, textLines, capturedAt) VALUES ('com.google.android.apps.walletnfcrel', " +
                    "'k1', 1000, NULL, NULL, 'Title', 'Bravo 23,40 ₼', NULL, NULL, NULL, NULL, NULL, " +
                    "NULL, NULL, 5000)",
            )
        }

        helper.runMigrationsAndValidate(2).use { db ->
            db.prepare("SELECT notificationKey, text FROM raw_notification").use { st ->
                assertEquals(true, st.step())
                assertEquals("k1", st.getText(0))
                assertEquals("Bravo 23,40 ₼", st.getText(1))
                assertEquals(false, st.step())
            }
            val expectedTables = listOf(
                "category", "expense", "merchant_rule", "subscription", "budget_period",
                "debt", "tag", "expense_tag", "review_item",
            )
            for (table in expectedTables) {
                assertEquals(
                    "table $table",
                    1L,
                    db.count("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name=?", table),
                )
            }
            assertEquals(9L, db.count("SELECT COUNT(*) FROM category"))
            db.prepare("SELECT name, colorArgb, sortOrder FROM category WHERE id = 1").use { st ->
                assertEquals(true, st.step())
                assertEquals("Ərzaq", st.getText(0))
                assertEquals(0xFF338CEDL, st.getLong(1))
                assertEquals(1L, st.getLong(2))
            }
        }
    }
}
