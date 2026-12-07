package app.xercizleyici.ui.home

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * One-shot request to show a given budget period on Home (month summary notification tap).
 * [MainActivity][app.xercizleyici.MainActivity] sets the period start (epoch day); Home consumes it.
 */
object HomePeriodRequest {
    val periodStartEpochDay = MutableStateFlow<Long?>(null)
}
