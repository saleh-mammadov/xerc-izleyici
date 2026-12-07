package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RawNotificationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(n: RawNotification): Long

    @Query("SELECT * FROM raw_notification ORDER BY postTime DESC")
    fun observeAll(): Flow<List<RawNotification>>

    @Query("SELECT * FROM raw_notification WHERE id = :id")
    suspend fun getById(id: Long): RawNotification?

    @Query("SELECT COUNT(*) FROM raw_notification")
    suspend fun count(): Int

    @Query("SELECT MAX(postTime) FROM raw_notification")
    fun observeLastPostTime(): Flow<Long?>
}
