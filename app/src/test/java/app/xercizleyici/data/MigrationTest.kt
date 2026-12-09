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

    @Test
    fun migrate2to3_keepsExpensesAsExpense() {
        helper.createDatabase(2).use { c ->
            c.execSQL(
                "INSERT INTO category (id, name, colorArgb, sortOrder) VALUES (1, 'Ərzaq', 0, 1)",
            )
            c.execSQL(
                "INSERT INTO expense (amountMinor, currency, categoryId, merchant, note, occurredAt, " +
                    "source, status, rawNotificationId, subscriptionId, createdAt) VALUES " +
                    "(2340, 'AZN', 1, 'Bravo', NULL, 1000, 'WALLET', 'OK', NULL, NULL, 1000)",
            )
        }

        helper.runMigrationsAndValidate(3).use { db ->
            db.prepare("SELECT kind, myShareMinor, fromAccount, toAccount FROM expense").use { st ->
                assertEquals(true, st.step())
                assertEquals("EXPENSE", st.getText(0))
                assertEquals(true, st.isNull(1))
                assertEquals(true, st.isNull(2))
                assertEquals(true, st.isNull(3))
            }
            assertEquals(5L, db.count("SELECT COUNT(*) FROM source_app WHERE state = 'ALLOWED'"))
            // No cards are seeded: they are learned from bank notifications or added in Settings.
            assertEquals(0L, db.count("SELECT COUNT(*) FROM own_card"))
        }
    }

    @Test
    fun migrate3to4_ownCardsAreNotRemoved() {
        helper.createDatabase(3).use { c ->
            c.execSQL("INSERT INTO own_card (last4, bankLabel, auto, addedAt) VALUES ('1111', NULL, 1, 5)")
        }
        helper.runMigrationsAndValidate(4).use { db ->
            assertEquals(1L, db.count("SELECT COUNT(*) FROM own_card WHERE last4 = '1111' AND removed = 0"))
        }
    }
}
