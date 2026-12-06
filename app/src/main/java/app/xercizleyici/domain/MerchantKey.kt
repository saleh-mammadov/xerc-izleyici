package app.xercizleyici.domain

import java.util.Locale

object MerchantKey {
    fun normalize(name: String): String =
        name.lowercase(Locale.ROOT)
            .replace("i\u0307", "i")
            .filter { it.isLetterOrDigit() }
}
