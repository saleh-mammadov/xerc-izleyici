package app.xercizleyici.data.repo

import androidx.room.withTransaction
import app.xercizleyici.capture.CapturedPackages
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.ReviewItem
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.domain.MerchantKey
import app.xercizleyici.domain.WalletParser
import java.time.ZoneId

/** Subscription price changed (spec 7.12e.3): "Spotify 9,99 → 11,99 ₼. Yenilənsin?". */
data class PriceChange(val subscriptionId: Long, val name: String, val oldMinor: Long, val newMinor: Long)

sealed interface WalletOutcome {
    /** An expense was written (or a scheduled subscription expense was converted). */
    data class Recorded(
        val expenseId: Long,
        val categoryId: Long,
        val merchant: String?,
        val amountMinor: Long,
        val currency: String,
        /** True when a merchant rule or a matching subscription chose the category. */
        val knownMerchant: Boolean,
        val priceChange: PriceChange?,
    ) : WalletOutcome

    /** Stored for the review list (unparsed, refund, possible duplicate, foreign currency). */
    data class NeedsReview(val reviewId: Long) : WalletOutcome

    /** Written but not counted as an expense: own transfer, cash withdrawal, incoming money. */
    data class Excluded(val expenseId: Long, val kind: String) : WalletOutcome

    /** A bank notification of a payment another app already recorded: nothing to show, the row was updated. */
    data class Merged(val expenseId: Long) : WalletOutcome

    /** Nothing to record (a non-payment Play services notification). */
    data object NotPayment : WalletOutcome
}

/** Turns a stored raw Wallet notification into an expense or a review item (spec 7.2, 7.5, 7.12e.3). */
internal class WalletIngest(
    private val db: AppDatabase,
    private val now: () -> Long,
    private val zone: ZoneId,
) {
    private val expenses get() = db.expenseDao()
    private val reviews get() = db.reviewItemDao()
    private val subscriptions = SubscriptionLinker(db, now, zone)

    suspend fun ingest(rawId: Long, raw: RawNotification): WalletOutcome = db.withTransaction {
        val parsed = WalletParser.parse(raw)
        if (parsed == null) {
            val isWallet = raw.packageName == CapturedPackages.WALLET
            return@withTransaction when {
                WalletParser.isRefund(raw) &&
                    (isWallet || WalletParser.parseIgnoringRefund(raw) != null) ->
                    review(rawId, null, ReviewReason.REFUND)
                isWallet -> review(rawId, null, ReviewReason.UNPARSED)
                else -> WalletOutcome.NotPayment
            }
        }
        val at = raw.postTime
        val merchant = parsed.merchant
        val key = merchant?.let(MerchantKey::normalize).orEmpty()
        val isAzn = parsed.currency == "AZN"

        val twin = db.crossPackageTwin(raw.packageName, parsed.amountMinor, parsed.currency, at)
        if (twin != null) return@withTransaction enrich(twin, merchant, key)

        if (isDuplicate(parsed.amountMinor, parsed.currency, key, at)) {
            val id = expenses.insert(
                newExpense(parsed.amountMinor, parsed.currency, CategoryIds.KATEQORIYASIZ, merchant, at, rawId)
                    .copy(status = ExpenseStatus.POSSIBLE_DUPLICATE),
            )
            return@withTransaction review(rawId, id, ReviewReason.POSSIBLE_DUPLICATE)
        }

        val sub = subscriptions.match(merchant, at)

        if (!isAzn) {
            val id = if (sub != null) {
                subscriptions.apply(
                    sub.first, sub.second, parsed.amountMinor, parsed.currency, ExpenseStatus.NEEDS_AZN,
                    merchant, at, rawId, ExpenseSource.WALLET,
                ).first
            } else {
                expenses.insert(
                    newExpense(parsed.amountMinor, parsed.currency, categoryFor(key).first, merchant, at, rawId)
                        .copy(status = ExpenseStatus.NEEDS_AZN),
                )
            }
            return@withTransaction review(rawId, id, ReviewReason.NEEDS_AZN)
        }

        if (sub != null) return@withTransaction subscriptions.recordAzn(
            sub.first, sub.second, parsed.amountMinor, merchant, at, rawId, ExpenseSource.WALLET,
        )

        val (categoryId, known) = categoryFor(key)
        val id = expenses.insert(newExpense(parsed.amountMinor, "AZN", categoryId, merchant, at, rawId))
        WalletOutcome.Recorded(id, categoryId, merchant, parsed.amountMinor, "AZN", known, null)
    }

    /** The same payment already came from another app: keep that row, take this app's merchant name. */
    private suspend fun enrich(twin: Expense, merchant: String?, key: String): WalletOutcome.Recorded {
        val mine = merchant?.takeIf { it.isNotBlank() }
        val merged = mine ?: twin.merchant
        val (ruleCategory, known) = if (twin.categoryId == CategoryIds.KATEQORIYASIZ) {
            categoryFor(merged?.let(MerchantKey::normalize).orEmpty().ifEmpty { key })
        } else twin.categoryId to true
        val updated = twin.copy(merchant = merged, categoryId = ruleCategory)
        if (updated != twin) expenses.update(updated)
        // Wallet corroborates a bank-app payment: its "is this right?" question is answered.
        reviews.openForExpense(twin.id).filter { it.reason == ReviewReason.UNCONFIRMED_BANK }
            .forEach { reviews.update(it.copy(resolved = true)) }
        return WalletOutcome.Recorded(
            twin.id, updated.categoryId, updated.merchant, twin.amountMinor, twin.currency, known, null,
        )
    }

    private suspend fun review(rawId: Long, expenseId: Long?, reason: String): WalletOutcome.NeedsReview {
        val id = reviews.insert(
            ReviewItem(rawNotificationId = rawId, expenseId = expenseId, reason = reason, createdAt = now()),
        )
        return WalletOutcome.NeedsReview(id)
    }

    private fun newExpense(
        amountMinor: Long,
        currency: String,
        categoryId: Long,
        merchant: String?,
        at: Long,
        rawId: Long,
    ) = Expense(
        amountMinor = amountMinor,
        currency = currency,
        categoryId = categoryId,
        merchant = merchant,
        note = null,
        occurredAt = at,
        source = ExpenseSource.WALLET,
        rawNotificationId = rawId,
        createdAt = now(),
    )

    /** (category, known) from the learned merchant rule, else uncategorised. */
    private suspend fun categoryFor(key: String): Pair<Long, Boolean> = db.categoryForMerchant(key)

    private suspend fun isDuplicate(amountMinor: Long, currency: String, key: String, at: Long): Boolean =
        expenses.autoBetween(at - DUPLICATE_MS, at + DUPLICATE_MS + 1).any {
            it.kind == ExpenseKind.EXPENSE && it.amountMinor == amountMinor && it.currency == currency &&
                MerchantKey.normalize(it.merchant.orEmpty()) == key
        }

    private companion object {
        const val DUPLICATE_MS = 120_000L
    }
}
