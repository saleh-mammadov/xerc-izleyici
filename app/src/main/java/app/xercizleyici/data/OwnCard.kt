package app.xercizleyici.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "own_card")
data class OwnCard(
    @PrimaryKey val last4: String,
    val bankLabel: String?,
    val auto: Boolean,
    val addedAt: Long,
    /** Tombstone: the user removed this card, so it is not own and is never learned again. */
    @ColumnInfo(defaultValue = "0") val removed: Boolean = false,
)
