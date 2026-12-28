package app.vidrio.data

import java.net.URLEncoder

private val ADDRESS = Regex("""(https?://)?([\p{L}\p{N}-]+\.)+\p{L}{2,}(:\d+)?([/?#]\S*)?""", RegexOption.IGNORE_CASE)

/** Una dirección se abre directo; cualquier otro texto se busca. */
fun webAddress(text: String): String {
    val t = text.trim()
    return when {
        !ADDRESS.matches(t) -> "https://www.google.com/search?q=" + URLEncoder.encode(t, "UTF-8")
        t.startsWith("http", ignoreCase = true) && "://" in t -> t
        else -> "https://$t"
    }
}
