package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "category")
data class Category(
    @PrimaryKey val id: Long,
    val name: String,
    val colorArgb: Long,
    val sortOrder: Int,
)
