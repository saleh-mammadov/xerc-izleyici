package app.xercizleyici.data.backup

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
import kotlinx.serialization.Serializable

/** Backup file layout (spec 7.10). Bump [FORMAT] only with a reader for the old versions. */
@Serializable
data class BackupFile(
    val format: Int = BackupFormat.FORMAT,
    val exportedAt: Long,
    val categories: List<CategoryDto> = emptyList(),
    val expenses: List<ExpenseDto> = emptyList(),
    val merchantRules: List<MerchantRuleDto> = emptyList(),
    val subscriptions: List<SubscriptionDto> = emptyList(),
    val budgetPeriods: List<BudgetPeriodDto> = emptyList(),
    val debts: List<DebtDto> = emptyList(),
    val tags: List<TagDto> = emptyList(),
    val expenseTags: List<ExpenseTagDto> = emptyList(),
    val reviewItems: List<ReviewItemDto> = emptyList(),
    val sourceApps: List<SourceAppDto> = emptyList(),
    val ownCards: List<OwnCardDto> = emptyList(),
    val bankSettings: BankSettingsDto? = null,
)

object BackupFormat {
    const val FORMAT = 2
    const val MIN_FORMAT = 1
}

@Serializable
data class CategoryDto(val id: Long, val name: String, val colorArgb: Long, val sortOrder: Int) {
    fun toEntity() = Category(id, name, colorArgb, sortOrder)
}

@Serializable
data class ExpenseDto(
    val id: Long,
    val amountMinor: Long,
    val currency: String,
    val categoryId: Long,
    val merchant: String?,
    val note: String?,
    val occurredAt: Long,
    val source: String,
    val status: String,
    val rawNotificationId: Long?,
    val subscriptionId: Long?,
    val createdAt: Long,
    val kind: String = "EXPENSE",
    val fromAccount: String? = null,
    val toAccount: String? = null,
    val myShareMinor: Long? = null,
) {
    fun toEntity() = Expense(
        id, amountMinor, currency, categoryId, merchant, note, occurredAt, source, status,
        rawNotificationId, subscriptionId, createdAt, kind, fromAccount, toAccount, myShareMinor,
    )
}

@Serializable
data class MerchantRuleDto(val merchantKey: String, val categoryId: Long) {
    fun toEntity() = MerchantRule(merchantKey, categoryId)
}

@Serializable
data class SubscriptionDto(
    val id: Long,
    val name: String,
    val amountMinor: Long,
    val dayOfMonth: Int,
    val categoryId: Long,
    val active: Boolean,
    val lastChargedEpochDay: Long?,
) {
    fun toEntity() = Subscription(id, name, amountMinor, dayOfMonth, categoryId, active, lastChargedEpochDay)
}

@Serializable
data class BudgetPeriodDto(val id: Long, val startEpochDay: Long, val endEpochDayExclusive: Long, val budgetMinor: Long) {
    fun toEntity() = BudgetPeriod(id, startEpochDay, endEpochDayExclusive, budgetMinor)
}

@Serializable
data class DebtDto(
    val id: Long,
    val person: String,
    val amountMinor: Long,
    val direction: String,
    val occurredAt: Long,
    val note: String?,
    val settledAt: Long?,
) {
    fun toEntity() = Debt(id, person, amountMinor, direction, occurredAt, note, settledAt)
}

@Serializable
data class TagDto(val id: Long, val name: String) {
    fun toEntity() = Tag(id, name)
}

@Serializable
data class ExpenseTagDto(val expenseId: Long, val tagId: Long) {
    fun toEntity() = ExpenseTag(expenseId, tagId)
}

@Serializable
data class ReviewItemDto(
    val id: Long,
    val rawNotificationId: Long?,
    val expenseId: Long?,
    val reason: String,
    val createdAt: Long,
    val resolved: Boolean,
) {
    fun toEntity() = ReviewItem(id, rawNotificationId, expenseId, reason, createdAt, resolved)
}

@Serializable
data class SourceAppDto(val packageName: String, val state: String, val label: String?, val decidedAt: Long) {
    fun toEntity() = SourceApp(packageName, state, label, decidedAt)
}

@Serializable
data class OwnCardDto(val last4: String, val bankLabel: String?, val auto: Boolean, val addedAt: Long) {
    fun toEntity() = OwnCard(last4, bankLabel, auto, addedAt)
}

@Serializable
data class BankSettingsDto(val autoDetect: Boolean, val manualPick: Boolean)
