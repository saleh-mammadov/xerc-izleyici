package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "debt")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String,
    val amountMinor: Long,
    val direction: String,
    val occurredAt: Long,
    val note: String?,
    val settledAt: Long? = null,
)

data class DirectionTotal(val direction: String, val totalMinor: Long)
