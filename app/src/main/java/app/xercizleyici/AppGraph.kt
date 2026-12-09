package app.xercizleyici

import android.content.Context
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.backup.BackupRepository
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.DebtRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.data.repo.ReviewRepository
import app.xercizleyici.data.repo.SourceRepository
import app.xercizleyici.data.repo.SubscriptionRepository
import app.xercizleyici.data.repo.TagRepository
import app.xercizleyici.notify.BudgetAlerts
import app.xercizleyici.settings.SettingsStore
import app.xercizleyici.system.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency graph, one per process (held by [XercApp]). */
class AppGraph(context: Context) {
    val appContext: Context = context.applicationContext
    private val sideEffectScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val db: AppDatabase by lazy { AppDatabase.get(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }

    val categories: CategoryRepository by lazy { CategoryRepository(db) }
    val budget: BudgetRepository by lazy { BudgetRepository(db, settings) }
    /** Fire and forget: budget alerts and the widget never delay or break a save. */
    private val dataChanged: suspend () -> Unit = {
        sideEffectScope.launch {
            BudgetAlerts.check(this@AppGraph)
            WidgetUpdater.update(appContext)
        }
        Unit
    }

    val expenses: ExpenseRepository by lazy {
        ExpenseRepository(db).also { it.onExpensesChanged = dataChanged }
    }
    val tags: TagRepository by lazy { TagRepository(db) }
    val debts: DebtRepository by lazy { DebtRepository(db) }
    val subscriptions: SubscriptionRepository by lazy { SubscriptionRepository(db) }
    val backup: BackupRepository by lazy { BackupRepository(db, settings).also { it.onImported = dataChanged } }
    val review: ReviewRepository by lazy { ReviewRepository(db, onChanged = dataChanged) }
    val sources: SourceRepository by lazy { SourceRepository(db) }
}
