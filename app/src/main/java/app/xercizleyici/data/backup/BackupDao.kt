package app.xercizleyici.data.backup

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.Category
import app.xercizleyici.data.Debt
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseTag
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.OwnCard
import app.xercizleyici.data.ReviewItem
import app.xercizleyici.data.SourceApp
import app.xercizleyici.data.Subscription
import app.xercizleyici.data.Tag

/** Whole-table reads and replaces for backup/restore. `raw_notification` is deliberately absent. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM category ORDER BY id") suspend fun categories(): List<Category>
    @Query("SELECT * FROM expense ORDER BY id") suspend fun expenses(): List<Expense>
    @Query("SELECT * FROM merchant_rule ORDER BY merchantKey") suspend fun merchantRules(): List<MerchantRule>
    @Query("SELECT * FROM subscription ORDER BY id") suspend fun subscriptions(): List<Subscription>
    @Query("SELECT * FROM budget_period ORDER BY id") suspend fun budgetPeriods(): List<BudgetPeriod>
    @Query("SELECT * FROM debt ORDER BY id") suspend fun debts(): List<Debt>
    @Query("SELECT * FROM tag ORDER BY id") suspend fun tags(): List<Tag>
    @Query("SELECT * FROM expense_tag ORDER BY expenseId, tagId") suspend fun expenseTags(): List<ExpenseTag>
    @Query("SELECT * FROM review_item ORDER BY id") suspend fun reviewItems(): List<ReviewItem>
    @Query("SELECT * FROM source_app ORDER BY packageName") suspend fun sourceApps(): List<SourceApp>
    @Query("SELECT * FROM own_card WHERE removed = 0 ORDER BY last4") suspend fun ownCards(): List<OwnCard>

    @Query("DELETE FROM expense_tag") suspend fun clearExpenseTags()
    @Query("DELETE FROM review_item") suspend fun clearReviewItems()
    @Query("DELETE FROM expense") suspend fun clearExpenses()
    @Query("DELETE FROM tag") suspend fun clearTags()
    @Query("DELETE FROM merchant_rule") suspend fun clearMerchantRules()
    @Query("DELETE FROM subscription") suspend fun clearSubscriptions()
    @Query("DELETE FROM budget_period") suspend fun clearBudgetPeriods()
    @Query("DELETE FROM debt") suspend fun clearDebts()
    @Query("DELETE FROM category") suspend fun clearCategories()
    @Query("DELETE FROM source_app") suspend fun clearSourceApps()
    @Query("DELETE FROM own_card") suspend fun clearOwnCards()

    @Insert suspend fun insertCategories(items: List<Category>)
    @Insert suspend fun insertExpenses(items: List<Expense>)
    @Insert suspend fun insertMerchantRules(items: List<MerchantRule>)
    @Insert suspend fun insertSubscriptions(items: List<Subscription>)
    @Insert suspend fun insertBudgetPeriods(items: List<BudgetPeriod>)
    @Insert suspend fun insertDebts(items: List<Debt>)
    @Insert suspend fun insertTags(items: List<Tag>)
    @Insert suspend fun insertExpenseTags(items: List<ExpenseTag>)
    @Insert suspend fun insertReviewItems(items: List<ReviewItem>)
    @Insert suspend fun insertSourceApps(items: List<SourceApp>)
    @Insert suspend fun insertOwnCards(items: List<OwnCard>)
}
