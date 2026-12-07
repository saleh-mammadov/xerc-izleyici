package app.xercizleyici

import android.content.Context
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.backup.BackupRepository
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.DebtRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.data.repo.SubscriptionRepository
import app.xercizleyici.data.repo.TagRepository
import app.xercizleyici.settings.SettingsStore

/** Manual dependency graph, one per process (held by [XercApp]). */
class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    val db: AppDatabase by lazy { AppDatabase.get(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }

    val categories: CategoryRepository by lazy { CategoryRepository(db) }
    val budget: BudgetRepository by lazy { BudgetRepository(db, settings) }
    val expenses: ExpenseRepository by lazy { ExpenseRepository(db) }
    val tags: TagRepository by lazy { TagRepository(db) }
    val debts: DebtRepository by lazy { DebtRepository(db) }
    val subscriptions: SubscriptionRepository by lazy { SubscriptionRepository(db) }
    val backup: BackupRepository by lazy { BackupRepository(db, settings) }
}
