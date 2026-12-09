package app.xercizleyici.domain

object BankText {
    // U+200E, U+200F, U+202A-U+202E, U+2066-U+2069
    private val bidi = Regex("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]")

    fun clean(s: String): String = bidi.replace(s, "")
}
