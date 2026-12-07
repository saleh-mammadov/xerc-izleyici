package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** All ranges are `from` inclusive, `to` exclusive (epoch millis). */
@Dao
interface ExpenseDao {
    @Insert
    suspend fun insert(expense: Expense): Long

    @Update
    suspend fun update(expense: Expense)

    @Delete
    suspend fun delete(expense: Expense)

    @Query("SELECT * FROM expense WHERE id = :id")
    suspend fun getById(id: Long): Expense?

    @Query("SELECT * FROM expense WHERE occurredAt >= :from AND occurredAt < :to ORDER BY occurredAt DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<Expense>>

    @Query(
        "SELECT * FROM expense WHERE categoryId = :categoryId AND occurredAt >= :from AND occurredAt < :to " +
            "ORDER BY occurredAt DESC",
    )
    fun observeByCategoryBetween(categoryId: Long, from: Long, to: Long): Flow<List<Expense>>

    @Query(
        "SELECT categoryId, SUM(amountMinor) AS totalMinor FROM expense " +
            "WHERE occurredAt >= :from AND occurredAt < :to AND currency = 'AZN' AND status != 'NEEDS_AZN' " +
            "GROUP BY categoryId",
    )
    fun observeCategoryTotals(from: Long, to: Long): Flow<List<CategoryTotal>>

    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM expense " +
            "WHERE occurredAt >= :from AND occurredAt < :to AND currency = 'AZN' AND status != 'NEEDS_AZN'",
    )
    fun observeTotal(from: Long, to: Long): Flow<Long>

    /** Timestamp of the oldest expense, or null when there is none. */
    @Query("SELECT MIN(occurredAt) FROM expense")
    suspend fun earliestOccurredAt(): Long?

    @Query("SELECT * FROM expense WHERE occurredAt >= :since ORDER BY occurredAt DESC")
    suspend fun sinceForQuickPicks(since: Long): List<Expense>

    @Query(
        "SELECT * FROM expense WHERE source = 'WALLET' AND occurredAt >= :from AND occurredAt < :to " +
            "ORDER BY occurredAt DESC",
    )
    suspend fun walletBetween(from: Long, to: Long): List<Expense>

    @Query(
        "SELECT * FROM expense WHERE subscriptionId = :subId AND occurredAt >= :from AND occurredAt < :to " +
            "ORDER BY occurredAt DESC",
    )
    suspend fun bySubscriptionBetween(subId: Long, from: Long, to: Long): List<Expense>

    @Query("SELECT COUNT(*) FROM expense WHERE source = 'CASH' AND occurredAt >= :from AND occurredAt < :to")
    suspend fun countCashBetween(from: Long, to: Long): Int
}
