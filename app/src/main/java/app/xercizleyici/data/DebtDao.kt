package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {
    @Insert
    suspend fun insert(debt: Debt): Long

    @Update
    suspend fun update(debt: Debt)

    @Query("SELECT * FROM debt ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<Debt>>

    /** Sum of unsettled debts per direction. */
    @Query(
        "SELECT direction, SUM(amountMinor) AS totalMinor FROM debt WHERE settledAt IS NULL GROUP BY direction",
    )
    fun observeOpenTotals(): Flow<List<DirectionTotal>>

    @Query("UPDATE debt SET settledAt = :settledAt WHERE id = :id AND settledAt IS NULL")
    suspend fun settle(id: Long, settledAt: Long)
}
