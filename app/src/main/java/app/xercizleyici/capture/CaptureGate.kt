package app.xercizleyici.capture

import app.xercizleyici.data.SourceState

enum class Gate { CAPTURE, ASK, DROP }

/** Decides what happens to a posted notification. Pure, no I/O. */
object CaptureGate {
    fun decide(
        pkg: String,
        selfPkg: String,
        isOngoing: Boolean,
        state: String?,
        autoDetect: Boolean,
        looksLikeBank: () -> Boolean,
    ): Gate {
        if (pkg == selfPkg || pkg == "android" || pkg.startsWith("com.android.")) return Gate.DROP
        // Play services ongoing notifications (progress/backup updates) flood the table.
        if (pkg == CapturedPackages.GMS && isOngoing) return Gate.DROP
        return when (state) {
            SourceState.ALLOWED -> Gate.CAPTURE
            SourceState.DENIED -> Gate.DROP
            else -> if (autoDetect && looksLikeBank()) Gate.ASK else Gate.DROP
        }
    }
}
