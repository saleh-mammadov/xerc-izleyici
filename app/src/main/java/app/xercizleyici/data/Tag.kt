package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** [name] is stored lowercase without the leading '#'. */
@Entity(
    tableName = "tag",
    indices = [Index(value = ["name"], unique = true)],
)
data class Tag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

data class ExpenseTagName(val expenseId: Long, val name: String)
