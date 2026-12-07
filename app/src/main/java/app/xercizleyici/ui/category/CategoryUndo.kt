package app.xercizleyici.ui.category

import androidx.room.withTransaction
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.Expense
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.domain.MerchantKey

/**
 * What "Geri al" needs after a category change (spec 7.12d.8): the expense's previous category and the
 * merchant rule as it was before the change taught it ([previousRuleCategoryId] null = there was no rule).
 */
data class CategoryChange(
    val expenseId: Long,
    val previousCategoryId: Long,
    val merchantKey: String?,
    val previousRuleCategoryId: Long?,
)

/** Merchant rule reads and the restore needed to undo a learnt rule. */
interface MerchantRuleAccess {
    suspend fun categoryFor(key: String): Long?

    /** Sets the rule for [key] back to [categoryId], or removes it when null. */
    suspend fun restore(key: String, categoryId: Long?)
}

class RoomMerchantRuleAccess(private val db: AppDatabase) : MerchantRuleAccess {
    override suspend fun categoryFor(key: String): Long? = db.merchantRuleDao().get(key)?.categoryId

    override suspend fun restore(key: String, categoryId: Long?) {
        if (categoryId != null) {
            db.merchantRuleDao().upsert(MerchantRule(key, categoryId))
        } else {
            // MerchantRuleDao has no delete; remove the single row directly.
            db.withTransaction {
                db.openHelper.writableDatabase.delete("merchant_rule", "merchantKey = ?", arrayOf(key))
            }
        }
    }
}

/** Snapshot taken before [ExpenseRepository.setCategory] changes [expense]. */
internal suspend fun captureCategoryChange(expense: Expense, rules: MerchantRuleAccess): CategoryChange {
    val key = expense.merchant?.takeIf { it.isNotBlank() }?.let(MerchantKey::normalize)?.takeIf { it.isNotEmpty() }
    return CategoryChange(expense.id, expense.categoryId, key, key?.let { rules.categoryFor(it) })
}

/** Puts the category back, then the rule as it was (setCategory would otherwise re-teach it). */
internal suspend fun undoCategoryChange(change: CategoryChange, expenses: ExpenseRepository, rules: MerchantRuleAccess) {
    expenses.setCategory(change.expenseId, change.previousCategoryId)
    change.merchantKey?.let { rules.restore(it, change.previousRuleCategoryId) }
}
