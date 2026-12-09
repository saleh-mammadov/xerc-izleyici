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
        SourceApp::class,
        OwnCard::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = AppDatabase.SeedCategoriesSpec::class),
        AutoMigration(from = 2, to = 3, spec = AppDatabase.SeedBanksSpec::class),
        AutoMigration(from = 3, to = 4),
    ],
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
    abstract fun sourceAppDao(): SourceAppDao
    abstract fun ownCardDao(): OwnCardDao
    abstract fun backupDao(): app.xercizleyici.data.backup.BackupDao

    /** Seeds the 9 fixed categories when upgrading a Plan 1 (v1) database. */
    class SeedCategoriesSpec : AutoMigrationSpec {
        override fun onPostMigrate(connection: SQLiteConnection) = seedCategories(connection)
    }

    /** Seeds the initial source apps and own cards when upgrading a v2 database. */
    class SeedBanksSpec : AutoMigrationSpec {
        override fun onPostMigrate(connection: SQLiteConnection) = seedBanks(connection)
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

        /** INSERT OR IGNORE: never overwrites sources or cards the user already decided on. */
        fun seedBanks(connection: SQLiteConnection) {
            val now = System.currentTimeMillis()
            for ((pkg, label) in SourceAppSeeds) {
                connection.prepare(
                    "INSERT OR IGNORE INTO source_app (packageName, state, label, decidedAt) VALUES (?, ?, ?, ?)",
                ).use { st ->
                    st.bindText(1, pkg)
                    st.bindText(2, SourceState.ALLOWED)
                    st.bindText(3, label)
                    st.bindLong(4, now)
                    st.step()
                }
            }
            for ((last4, bank) in OwnCardSeeds) {
                connection.prepare(
                    "INSERT OR IGNORE INTO own_card (last4, bankLabel, auto, addedAt) VALUES (?, ?, 0, ?)",
                ).use { st ->
                    st.bindText(1, last4)
                    st.bindText(2, bank)
                    st.bindLong(3, now)
                    st.step()
                }
            }
        }

        /** Seeds categories, sources and cards on a fresh install. */
        val seedCallback: Callback = object : Callback() {
            override fun onCreate(connection: SQLiteConnection) {
                seedCategories(connection)
                seedBanks(connection)
            }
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
