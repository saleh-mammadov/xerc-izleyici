package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "merchant_rule")
data class MerchantRule(
    @PrimaryKey val merchantKey: String,
    val categoryId: Long,
)
