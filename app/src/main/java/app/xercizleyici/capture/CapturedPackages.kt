package app.xercizleyici.capture

object CapturedPackages {
    const val WALLET = "com.google.android.apps.walletnfcrel"
    const val GMS = "com.google.android.gms"

    /**
     * Wallet notifications are always captured. Play services notifications are captured
     * unless they are ongoing (FLAG_ONGOING_EVENT: progress/backup updates that flood the table).
     */
    fun shouldCapture(packageName: String, isOngoing: Boolean): Boolean = when (packageName) {
        WALLET -> true
        GMS -> !isOngoing
        else -> false
    }
}
