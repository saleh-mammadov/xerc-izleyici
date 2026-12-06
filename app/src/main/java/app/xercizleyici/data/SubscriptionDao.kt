package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    /** Returns the new row id on insert, -1 on update. */
    @Upsert
    suspend fun upsert(subscription: Subscription): Long

    @Delete
    suspend fun delete(subscription: Subscription)

    @Query("SELECT * FROM subscription ORDER BY dayOfMonth, name")
    fun observeAll(): Flow<List<Subscription>>

    @Query("SELECT * FROM subscription WHERE active = 1 ORDER BY dayOfMonth, name")
    suspend fun activeAll(): List<Subscription>

    @Query("SELECT * FROM subscription WHERE id = :id")
    suspend fun getById(id: Long): Subscription?
}
