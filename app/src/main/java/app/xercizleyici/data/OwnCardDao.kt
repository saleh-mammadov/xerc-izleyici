package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OwnCardDao {
    @Query("SELECT * FROM own_card WHERE removed = 0 ORDER BY addedAt, last4")
    fun observeAll(): Flow<List<OwnCard>>

    @Query("SELECT * FROM own_card WHERE removed = 0 ORDER BY addedAt, last4")
    suspend fun all(): List<OwnCard>

    /** Returns the new rowid, or -1 when the card already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(card: OwnCard): Long

    /** Adds a card the user typed in, or brings a removed one back. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: OwnCard)

    @Query("DELETE FROM own_card WHERE last4 = :last4")
    suspend fun delete(last4: String)

    /** Removing keeps a tombstone row so auto-learning does not bring the card back. */
    @Query("UPDATE own_card SET removed = 1 WHERE last4 = :last4")
    suspend fun markRemoved(last4: String)
}
