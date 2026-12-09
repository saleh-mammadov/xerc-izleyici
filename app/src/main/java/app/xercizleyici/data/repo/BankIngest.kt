package app.xercizleyici.data.repo

import androidx.room.withTransaction
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.ExpenseWithPackage
import app.xercizleyici.data.OwnCard
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.ReviewItem
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.domain.BankClassifier
import app.xercizleyici.domain.BankKind
import app.xercizleyici.domain.Classified
import app.xercizleyici.domain.MerchantKey
import app.xercizleyici.domain.WalletParser
import java.time.ZoneId
import kotlin.math.abs

/**
 * Turns a stored raw bank-app notification into an expense, an excluded row (own transfer, cash,
 * incoming) or a review item. Pairs the two sides of an own transfer across apps.
 */
internal class BankIngest(
    private val db: AppDatabase,
    private val now: () -> Long,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    private val expenses get() = db.expenseDao()
    private val reviews get() = db.reviewItemDao()
    private val subscriptions = SubscriptionLinker(db, now, zone)

    suspend fun ingest(rawId: Long, raw: RawNotification): WalletOutcome = db.withTransaction {
        val ownCards = db.ownCardDao().all().map { it.last4 }.toSet()
        val c = BankClassifier.classify(raw, ownCards) ?: return@withTransaction WalletOutcome.NotPayment
        // A refund is not spending: keep it for the user to decide, like a Wallet refund.
        if (WalletParser.isRefund(raw)) return@withTransaction review(rawId, null, ReviewReason.REFUND)
        val label = labelOf(raw.packageName)
        // Only the card that paid or sent money is the user's own; never learn from incoming money, a
        // transfer to the same card number, or a card the user removed (its row stays as a tombstone).
        if (c.kind != BankKind.INCOMING && c.sourceCard != null && c.sourceCard != c.targetCard) {
            db.ownCardDao().insertIgnore(OwnCard(last4 = c.sourceCard, bankLabel = label, auto = true, addedAt = now()))
        }
        val at = raw.postTime
        val from = BankClassifier.account(label, c.sourceCard)

        when (c.kind) {
            BankKind.INCOMING -> incoming(rawId, raw, c, label, at)
            BankKind.OWN_TRANSFER -> row(rawId, c, at, ExpenseKind.OWN_TRANSFER, from, targetAccount(c))
            BankKind.CASH_WITHDRAWAL -> row(rawId, c, at, ExpenseKind.CASH_WITHDRAWAL, from, null)
            BankKind.OTHER_TRANSFER, BankKind.PURCHASE -> outgoing(rawId, raw, c, from, at)
        }
    }

    private suspend fun incoming(rawId: Long, raw: RawNotification, c: Classified, label: String, at: Long): WalletOutcome {
        val own = BankClassifier.account(label, c.sourceCard)
        val id = insert(rawId, c, at, ExpenseKind.INCOMING, null, own)
        val twin = bankRows(listOf(ExpenseKind.EXPENSE, ExpenseKind.OTHER_TRANSFER), at, PAIR_WINDOW_MS)
            .filter {
                it.packageName != raw.packageName && it.expense.amountMinor == c.amountMinor &&
                    it.expense.currency == c.currency && it.expense.myShareMinor == null
            }
            .minByOrNull { abs(it.expense.occurredAt - at) }
        if (twin != null) {
            val e = twin.expense
            expenses.update(e.copy(kind = ExpenseKind.OWN_TRANSFER, toAccount = e.toAccount ?: own))
            resolveOpen(e.id)
        }
        return WalletOutcome.Excluded(id, ExpenseKind.INCOMING)
    }

    private suspend fun outgoing(rawId: Long, raw: RawNotification, c: Classified, from: String, at: Long): WalletOutcome {
        val incoming = bankRows(listOf(ExpenseKind.INCOMING), at, PAIR_WINDOW_MS)
            .filter {
                it.packageName != raw.packageName && it.expense.amountMinor == c.amountMinor &&
                    it.expense.currency == c.currency
            }
            .minByOrNull { abs(it.expense.occurredAt - at) }
        if (incoming != null) {
            val to = incoming.expense.toAccount
                ?: incoming.packageName?.let { BankClassifier.account(labelOf(it), null) }
            return row(rawId, c, at, ExpenseKind.OWN_TRANSFER, from, targetAccount(c) ?: to)
        }
        if (c.kind == BankKind.OTHER_TRANSFER) {
            val id = insert(rawId, c, at, ExpenseKind.OTHER_TRANSFER, from, targetAccount(c))
            return review(rawId, id, ReviewReason.OTHER_TRANSFER)
        }

        val twin = db.crossPackageTwin(raw.packageName, c.amountMinor, c.currency, at)
        if (twin != null) {
            val merchant = twin.merchant?.takeIf { it.isNotBlank() } ?: c.merchant
            var updated = twin.copy(merchant = merchant)
            if (twin.categoryId == CategoryIds.KATEQORIYASIZ && !merchant.isNullOrBlank()) {
                val (rule, known) = db.categoryForMerchant(MerchantKey.normalize(merchant))
                if (known) updated = updated.copy(categoryId = rule)
            }
            if (updated != twin) expenses.update(updated)
            return WalletOutcome.Merged(twin.id)
        }

        val key = c.merchant?.let(MerchantKey::normalize).orEmpty()
        val isAzn = c.currency == "AZN"
        val sub = subscriptions.match(c.merchant, at)
        if (sub != null) {
            if (!isAzn) {
                val id = subscriptions.apply(
                    sub.first, sub.second, c.amountMinor, c.currency, ExpenseStatus.NEEDS_AZN,
                    c.merchant, at, rawId, ExpenseSource.BANK,
                ).first
                setFromAccount(id, from)
                return review(rawId, id, ReviewReason.NEEDS_AZN)
            }
            val recorded = subscriptions.recordAzn(
                sub.first, sub.second, c.amountMinor, c.merchant, at, rawId, ExpenseSource.BANK,
            )
            setFromAccount(recorded.expenseId, from)
            review(rawId, recorded.expenseId, ReviewReason.UNCONFIRMED_BANK)
            return recorded
        }
        val (categoryId, known) = db.categoryForMerchant(key)
        val id = expenses.insert(
            Expense(
                amountMinor = c.amountMinor,
                currency = c.currency,
                categoryId = categoryId,
                merchant = c.merchant,
                note = null,
                occurredAt = at,
                source = ExpenseSource.BANK,
                status = if (isAzn) ExpenseStatus.OK else ExpenseStatus.NEEDS_AZN,
                rawNotificationId = rawId,
                createdAt = now(),
                kind = ExpenseKind.EXPENSE,
                fromAccount = from,
            ),
        )
        if (!isAzn) return review(rawId, id, ReviewReason.NEEDS_AZN)
        // The bank purchase counts at once and the app notification still gets "Böl" / category buttons;
        // the review item stays so the user can confirm or reclassify it.
        review(rawId, id, ReviewReason.UNCONFIRMED_BANK)
        return WalletOutcome.Recorded(id, categoryId, c.merchant, c.amountMinor, c.currency, known, null)
    }

    private suspend fun setFromAccount(expenseId: Long, from: String) {
        expenses.getById(expenseId)?.let { expenses.update(it.copy(fromAccount = from)) }
    }

    /** "Leobank ••5504" from the notification; else the own card's bank ("Birbank ••5503"); else "••5503". */
    private suspend fun targetAccount(c: Classified): String? {
        c.targetBank?.takeIf { it.isNotBlank() }?.let { return BankClassifier.account(it, c.targetCard) }
        val card = c.targetCard ?: return null
        val bank = db.ownCardDao().all().firstOrNull { it.last4 == card }?.bankLabel
        return if (bank.isNullOrBlank()) "••$card" else BankClassifier.account(bank, card)
    }

    private suspend fun row(
        rawId: Long,
        c: Classified,
        at: Long,
        kind: String,
        from: String?,
        to: String?,
    ): WalletOutcome.Excluded = WalletOutcome.Excluded(insert(rawId, c, at, kind, from, to), kind)

    private suspend fun insert(rawId: Long, c: Classified, at: Long, kind: String, from: String?, to: String?): Long =
        expenses.insert(
            Expense(
                amountMinor = c.amountMinor,
                currency = c.currency,
                categoryId = CategoryIds.KATEQORIYASIZ,
                merchant = c.merchant,
                note = null,
                occurredAt = at,
                source = ExpenseSource.BANK,
                rawNotificationId = rawId,
                createdAt = now(),
                kind = kind,
                fromAccount = from,
                toAccount = to,
            ),
        )

    private suspend fun bankRows(kinds: List<String>, at: Long, window: Long): List<ExpenseWithPackage> =
        expenses.bankKindBetween(kinds, at - window, at + window + 1)

    private suspend fun resolveOpen(expenseId: Long) {
        reviews.openForExpense(expenseId).forEach { reviews.update(it.copy(resolved = true)) }
    }

    private suspend fun review(rawId: Long, expenseId: Long?, reason: String): WalletOutcome.NeedsReview {
        val id = reviews.insert(
            ReviewItem(rawNotificationId = rawId, expenseId = expenseId, reason = reason, createdAt = now()),
        )
        return WalletOutcome.NeedsReview(id)
    }

    private suspend fun labelOf(packageName: String): String =
        db.sourceAppDao().get(packageName)?.label?.takeIf { it.isNotBlank() } ?: packageName
}
