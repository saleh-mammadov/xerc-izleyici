package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetPeriodDao {
    @Insert
    suspend fun insert(period: BudgetPeriod): Long

    @Update
    suspend fun update(period: BudgetPeriod)

    @Query(
        "SELECT * FROM budget_period WHERE startEpochDay <= :epochDay AND endEpochDayExclusive > :epochDay " +
            "ORDER BY startEpochDay DESC LIMIT 1",
    )
    suspend fun containing(epochDay: Long): BudgetPeriod?

    @Query(
        "SELECT * FROM budget_period WHERE startEpochDay <= :epochDay AND endEpochDayExclusive > :epochDay " +
            "ORDER BY startEpochDay DESC LIMIT 1",
    )
    fun observeContaining(epochDay: Long): Flow<BudgetPeriod?>

    @Query("SELECT * FROM budget_period ORDER BY startEpochDay DESC LIMIT 1")
    suspend fun latest(): BudgetPeriod?

    /** Nearest period starting strictly before [startEpochDay]. */
    @Query("SELECT * FROM budget_period WHERE startEpochDay < :startEpochDay ORDER BY startEpochDay DESC LIMIT 1")
    suspend fun before(startEpochDay: Long): BudgetPeriod?

    /** Nearest period starting strictly after [startEpochDay]. */
    @Query("SELECT * FROM budget_period WHERE startEpochDay > :startEpochDay ORDER BY startEpochDay ASC LIMIT 1")
    suspend fun after(startEpochDay: Long): BudgetPeriod?
}
