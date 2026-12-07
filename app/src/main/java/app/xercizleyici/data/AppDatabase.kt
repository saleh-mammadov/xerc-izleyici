package app.xercizleyici.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection

@Database(
    entities = [
        RawNotification::class,
        Category::class,
        Expense::class,
        MerchantRule::class,
        Subscription::class,
        BudgetPeriod::class,
        Debt::class,
        Tag::class,
        ExpenseTag::class,
        ReviewItem::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = AppDatabase.SeedCategoriesSpec::class)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rawNotificationDao(): RawNotificationDao
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun budgetPeriodDao(): BudgetPeriodDao
    abstract fun debtDao(): DebtDao
    abstract fun tagDao(): TagDao
    abstract fun reviewItemDao(): ReviewItemDao
    abstract fun backupDao(): app.xercizleyici.data.backup.BackupDao

    /** Seeds the 9 fixed categories when upgrading a Plan 1 (v1) database. */
    class SeedCategoriesSpec : AutoMigrationSpec {
        override fun onPostMigrate(connection: SQLiteConnection) = seedCategories(connection)
    }

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** INSERT OR IGNORE: never overwrites user-renamed category names. */
        fun seedCategories(connection: SQLiteConnection) {
            for (c in CategorySeeds) {
                connection.prepare(
                    "INSERT OR IGNORE INTO category (id, name, colorArgb, sortOrder) VALUES (?, ?, ?, ?)",
                ).use { st ->
                    st.bindLong(1, c.id)
                    st.bindText(2, c.name)
                    st.bindLong(3, c.colorArgb)
                    st.bindLong(4, c.sortOrder.toLong())
                    st.step()
                }
            }
        }

        /** Seeds categories on a fresh install (v2 created directly). */
        val seedCallback: Callback = object : Callback() {
            override fun onCreate(connection: SQLiteConnection) = seedCategories(connection)
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "xerc.db",
                ).addCallback(seedCallback).build().also { instance = it }
            }
    }
}
