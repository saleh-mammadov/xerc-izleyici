package app.xercizleyici.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expense",
    indices = [Index(value = ["occurredAt"]), Index(value = ["categoryId"])],
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val currency: String = "AZN",
    val categoryId: Long,
    val merchant: String?,
    val note: String?,
    val occurredAt: Long,
    val source: String,
    val status: String = ExpenseStatus.OK,
    val rawNotificationId: Long? = null,
    val subscriptionId: Long? = null,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "EXPENSE") val kind: String = ExpenseKind.EXPENSE,
    val fromAccount: String? = null,
    val toAccount: String? = null,
    val myShareMinor: Long? = null,
)

data class CategoryTotal(val categoryId: Long, val totalMinor: Long)
