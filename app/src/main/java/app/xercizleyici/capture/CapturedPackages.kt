package app.xercizleyici.capture

object CapturedPackages {
    const val WALLET = "com.google.android.apps.walletnfcrel"
    const val GMS = "com.google.android.gms"

    fun shouldCapture(packageName: String): Boolean =
        packageName == WALLET || packageName == GMS
}
