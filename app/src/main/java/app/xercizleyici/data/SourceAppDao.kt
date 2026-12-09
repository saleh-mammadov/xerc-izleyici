package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceAppDao {
    @Query("SELECT * FROM source_app ORDER BY label, packageName")
    fun observeAll(): Flow<List<SourceApp>>

    @Query("SELECT * FROM source_app WHERE packageName = :pkg")
    suspend fun get(pkg: String): SourceApp?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: SourceApp)

    @Query("SELECT packageName FROM source_app WHERE state = 'ALLOWED'")
    suspend fun allowedPackages(): List<String>
}
