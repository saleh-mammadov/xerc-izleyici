package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscription")
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val dayOfMonth: Int,
    val categoryId: Long = CategoryIds.ABUNELIK,
    val active: Boolean = true,
    val lastChargedEpochDay: Long? = null,
)
