package app.xercizleyici.ui.settings

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal enum class DayKind { TODAY, YESTERDAY, OTHER }

internal data class WhenParts(val kind: DayKind, val text: String)

private val HOUR_MIN = DateTimeFormatter.ofPattern("HH:mm")
private val FULL = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")

/** "18:40" with TODAY/YESTERDAY, or a full "06.12.2026, 18:40" for older moments. */
internal fun whenParts(epochMillis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): WhenParts {
    val at = Instant.ofEpochMilli(epochMillis).atZone(zone)
    val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
    return when (at.toLocalDate()) {
        today -> WhenParts(DayKind.TODAY, HOUR_MIN.format(at))
        today.minusDays(1) -> WhenParts(DayKind.YESTERDAY, HOUR_MIN.format(at))
        else -> WhenParts(DayKind.OTHER, FULL.format(at))
    }
}

internal fun minutesLabel(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
