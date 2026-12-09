package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "source_app")
data class SourceApp(
    @PrimaryKey val packageName: String,
    val state: String,
    val label: String?,
    val decidedAt: Long,
)
