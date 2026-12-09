package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewItemDao {
    @Insert
    suspend fun insert(item: ReviewItem): Long

    @Update
    suspend fun update(item: ReviewItem)

    @Query("SELECT * FROM review_item WHERE resolved = 0 ORDER BY createdAt DESC")
    fun observeOpen(): Flow<List<ReviewItem>>

    @Query("SELECT COUNT(*) FROM review_item WHERE resolved = 0")
    fun observeOpenCount(): Flow<Int>

    @Query("SELECT * FROM review_item WHERE expenseId = :expenseId AND resolved = 0")
    suspend fun openForExpense(expenseId: Long): List<ReviewItem>

    @Query("SELECT * FROM review_item WHERE id = :id")
    suspend fun getById(id: Long): ReviewItem?
}
