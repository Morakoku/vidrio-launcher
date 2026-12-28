package app.vidrio.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

/**
 * Los videos de la aplicación de YouTube. Ella solo dice título, canal y duración: con eso se busca cuál es.
 * No pide cuenta ni clave.
 */
object YouTube {
    /** Un video que alguien mandó con «Compartir». */
    data class Video(val id: String, val title: String, val author: String)

    private const val AGENT = "Mozilla/5.0"
    private val APPS = setOf("com.google.android.youtube", "app.revanced.android.youtube", "app.rvx.android.youtube", "com.vanced.android.youtube")
    private val LINK = Regex("""(?:youtu\.be/|youtube(?:-nocookie)?\.com/(?:watch\?(?:[^\s#]*&)?v=|shorts/|live/|embed/|v/))([\w-]{11})(?![\w-])""")
    private val START = Regex("""[?&#](?:t|start)=(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s?)?(?![\w])""")
    const val NO_NETWORK = -1

    /** Videos que no se pudieron ver aquí, con el motivo que da YouTube. */
    var failed by mutableStateOf(emptyMap<String, Int>())
        internal set

    fun isApp(pkg: String?) = pkg in APPS
    fun idIn(text: String): String? = LINK.find(text)?.groupValues?.get(1)
    fun startIn(text: String): Long = START.find(text)?.groupValues?.drop(1)?.map { it.toLongOrNull() ?: 0 }?.let { (h, m, s) -> (h * 3600 + m * 60 + s) * 1000 } ?: 0

    private val known = LinkedHashMap<String, String>()

    /** El video exacto o nada: hay copias con el mismo título, así que también cuentan el canal y la duración. */
    suspend fun find(title: String, channel: String, durationMs: Long): String? = withContext(Dispatchers.IO) {
        val key = "$channel|$title|${durationMs / 1000}"
        known[key]?.let { return@withContext it }
        // Al pasar videos rápido no se pregunta por cada uno.
        kotlinx.coroutines.delay(400)
        choose(search("$title $channel"), title, channel, durationMs)?.also { known[key] = it }
    }

    private fun search(words: String): String {
        val here = Locale.getDefault()
        val client = JSONObject().put("clientName", "WEB").put("clientVersion", "2.20250101.00.00").put("hl", here.language.ifEmpty { "es" }).put("gl", here.country.takeIf { it.length == 2 } ?: "US")
        val body = JSONObject().put("context", JSONObject().put("client", client)).put("query", words).toString()
        val c = URL("https://www.youtube.com/youtubei/v1/search?prettyPrint=false").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 10_000; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("User-Agent", AGENT)
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** Un resultado de la búsqueda; [longMs] es 0 si no dice cuánto dura. */
    data class Found(val id: String, val title: String, val channel: String, val longMs: Long)

    /** Los primeros resultados, para elegir a mano. */
    suspend fun options(words: String): List<Found> = withContext(Dispatchers.IO) { if (words.isBlank()) emptyList() else read(search(words)).distinctBy { it.id }.take(12) }

    private fun read(json: String): List<Found> {
        val all = ArrayList<JSONObject>()
        fun walk(o: Any?) { when (o) {
            is JSONObject -> { o.optJSONObject("videoRenderer")?.let(all::add); o.keys().forEach { walk(o.opt(it)) } }
            is JSONArray -> for (i in 0 until o.length()) walk(o.opt(i))
        } }
        walk(JSONObject(json))
        fun text(v: JSONObject, name: String): String = v.optJSONObject(name)?.let { t -> t.optJSONArray("runs")?.let { r -> (0 until r.length()).joinToString("") { r.optJSONObject(it)?.optString("text").orEmpty() } } ?: t.optString("simpleText") }.orEmpty()
        return all.map { v -> Found(v.optString("videoId"), text(v, "title"), text(v, "ownerText"), clock(text(v, "lengthText"))) }.filter { it.id.length == 11 }
    }

    fun choose(json: String, title: String, channel: String, durationMs: Long): String? {
        // Un título solo de símbolos queda vacío al limpiarlo; ese se compara tal cual.
        fun same(a: String, b: String): Boolean { val x = CoverVideo.plain(a); return if (x.isEmpty()) a.trim() == b.trim() else x == CoverVideo.plain(b) }
        return read(json).firstOrNull { v -> same(v.title, title) && same(v.channel, channel) && (durationMs <= 0 || v.longMs <= 0 || abs(v.longMs - durationMs) <= 2000) }?.id
    }

    private fun clock(s: String): Long = s.split(':').fold(0L) { t, n -> t * 60 + (n.trim().toLongOrNull() ?: return 0) } * 1000

    /** Título y canal de un video compartido. */
    suspend fun about(id: String): Video? = withContext(Dispatchers.IO) { runCatching {
        val j = JSONObject(CoverVideo.get("https://www.youtube.com/oembed?format=json&url=" + URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8"), AGENT))
        Video(id, j.getString("title"), j.optString("author_name"))
    }.getOrNull() }
}
