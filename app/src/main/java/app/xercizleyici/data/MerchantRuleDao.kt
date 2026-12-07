package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface MerchantRuleDao {
    @Upsert
    suspend fun upsert(rule: MerchantRule)

    @Query("SELECT * FROM merchant_rule WHERE merchantKey = :key")
    suspend fun get(key: String): MerchantRule?

    @Query("DELETE FROM merchant_rule WHERE merchantKey = :key")
    suspend fun delete(key: String)
}
