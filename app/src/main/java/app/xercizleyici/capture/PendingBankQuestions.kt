package app.xercizleyici.capture

import app.xercizleyici.data.RawNotification

/** Notifications of an undecided app, held in memory only until the user answers the question. */
object PendingBankQuestions {
    const val MAX_PER_PACKAGE = 10

    private val held = mutableMapOf<String, MutableList<RawNotification>>()

    /** Returns true when this is the first held notification of [pkg]: the question must be shown. */
    @Synchronized
    fun hold(pkg: String, raw: RawNotification): Boolean {
        val list = held[pkg]
        if (list == null) {
            held[pkg] = mutableListOf(raw)
            return true
        }
        if (list.size < MAX_PER_PACKAGE) list.add(raw)
        return false
    }

    @Synchronized
    fun take(pkg: String): List<RawNotification> = held.remove(pkg).orEmpty()

    @Synchronized
    fun drop(pkg: String) {
        held.remove(pkg)
    }
}
