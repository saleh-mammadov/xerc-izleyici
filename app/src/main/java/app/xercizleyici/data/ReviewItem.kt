package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "review_item")
data class ReviewItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawNotificationId: Long?,
    val expenseId: Long?,
    val reason: String,
    val createdAt: Long,
    val resolved: Boolean = false,
)
