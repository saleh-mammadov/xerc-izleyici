package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "raw_notification",
    indices = [Index(value = ["packageName", "notificationKey", "postTime"], unique = true)],
)
data class RawNotification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val notificationKey: String,
    val postTime: Long,
    val channelId: String?,
    val category: String?,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val tickerText: String?,
    val titleBig: String? = null,
    val summaryText: String? = null,
    val infoText: String? = null,
    val textLines: String? = null,
    val capturedAt: Long,
)
