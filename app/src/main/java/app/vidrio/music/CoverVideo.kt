package app.vidrio.music

import kotlinx.coroutines.ensureActive
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

/**
 * El video de la canción. Primero la carátula animada que Apple Music publica en la página del disco y después una lista hecha
 * por la comunidad. No pide cuenta.
 * Los reproductores no comparten su Canvas con otras apps, por eso se busca por canción y artista.
 */
object CoverVideo {
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/130 Mobile Safari/537.36"
    private const val NONE = "-"
    private const val SAVED = "cover_videos_6"
    private const val COMMUNITY = "https://vivimusicanvas.mkmdevilmi.workers.dev/canvas.json"
    private const val DAY_MS = 86_400_000L
    private val VIDEO = Regex("""https://mvod[^"\\\s]+?\.m3u8""")

    const val OFFLINE = "No se pudo buscar; revisa el internet"
    const val WATCHING = "Se está viendo"

    /** Qué pasó con el video de la canción actual, en palabras para la persona. */
    var status by mutableStateOf("")
        internal set

    suspend fun find(context: Context, title: String, artist: String, album: String?): String? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(SAVED, Context.MODE_PRIVATE)
        val key = plain(artist) + "|" + plain(title) + "|" + plain(album.orEmpty())
        prefs.getString(key, null)?.let { saved ->
            val (at, url) = saved.split(' ', limit = 2)
            val fresh = System.currentTimeMillis() - at.toLong() < if (url == NONE) 3 * DAY_MS else 30 * DAY_MS
            if (fresh) return@withContext url.takeIf { it != NONE }
        }
        // Al pasar canciones rápido no se pregunta por cada una.
        kotlinx.coroutines.delay(600)
        // Un fallo de red no se guarda: se vuelve a intentar con la próxima reproducción.
        val apple = runCatching { songs(title, artist).firstNotNullOfOrNull { (t, a) -> lookup(t, a, album) } }
        // La lista es un extra: si se cae, vale lo que dijo Apple.
        val url = apple.getOrNull() ?: runCatching { songs(title, artist).firstNotNullOfOrNull { (t, a) -> community(communityList(), t, a) } }.getOrNull()
        // Si ya suena otra canción, el aviso es de ella.
        ensureActive()
        if (url == null) status = ""
        if (url == null && apple.isFailure) { status = OFFLINE; return@withContext null }
        prefs.edit().putString(key, "${System.currentTimeMillis()} ${url ?: NONE}").apply()
        url
    }

    private var list = ""
    private var listAt = 0L
    /** La lista entera se baja de una vez: quien la publica no sabe qué canción suena. */
    @Synchronized private fun communityList(): String {
        if (list.isEmpty() || System.currentTimeMillis() - listAt > DAY_MS) { list = get(COMMUNITY); listAt = System.currentTimeMillis() }
        return list
    }

    fun community(json: String, title: String, artist: String): String? {
        val all = JSONObject(json).optJSONArray("items") ?: return null
        val t = plain(cleanTitle(title)); val a = plain(mainArtist(artist))
        return (0 until all.length()).mapNotNull { all.optJSONObject(it) }.firstOrNull {
            plain(cleanTitle(it.optString("song"))) == t && plain(mainArtist(it.optString("artist"))) == a
        }?.optString("url")?.takeIf { it.startsWith("https://") }
    }

    /**
     * Revisa todas las ediciones donde sale la canción: el sencillo casi nunca trae video y el disco completo sí.
     * Si la tienda del país no la tiene, prueba con la de Estados Unidos.
     */
    internal fun lookup(title: String, artist: String, album: String?): String? {
        val term = URLEncoder.encode("${mainArtist(artist)} ${cleanTitle(title)}", "UTF-8")
        val here = Locale.getDefault().country.takeIf { it.length == 2 } ?: "US"
        val seen = HashSet<Long>()
        // iTunes rechaza por momentos (403). No se abandona: queda la página de Apple Music. Si tampoco, no se da por «no tiene».
        var refused: IOException? = null
        fun ask(url: String): String? = try { get(url) } catch (e: IOException) { refused = e; null }
        for (country in listOf(here, "US").distinct()) {
            val found = albums(ask("https://itunes.apple.com/search?term=$term&entity=song&limit=40&country=$country") ?: break, title, artist, album)
            for (id in found.filter(seen::add).take(6)) {
                // Una edición retirada responde con error; eso no impide mirar las demás.
                val page = try { get("https://music.apple.com/${country.lowercase()}/album/$id") } catch (_: FileNotFoundException) { continue }
                pickVideo(page)?.let { return it }
            }
        }
        // La búsqueda de iTunes omite canciones muy conocidas; la página de Apple Music sí las trae.
        // Pesa unos 700 KB, por eso solo se usa cuando no apareció ningún disco.
        if (seen.isEmpty()) {
            for (id in webAlbums(get("https://music.apple.com/${here.lowercase()}/search?term=$term"), title).filter(seen::add).take(3)) {
                val page = try { get("https://music.apple.com/${here.lowercase()}/album/$id") } catch (_: FileNotFoundException) { continue }
                if (isBy(page, artist)) pickVideo(page)?.let { return it }
            }
        }
        // Última opción: el disco que dice el propio reproductor.
        if (!album.isNullOrBlank()) {
            val q = URLEncoder.encode("${mainArtist(artist)} ${cleanTitle(album)}", "UTF-8")
            val results = ask("https://itunes.apple.com/search?term=$q&entity=album&limit=10&country=$here")?.let { JSONObject(it).optJSONArray("results") } ?: org.json.JSONArray()
            (0 until results.length()).map { results.getJSONObject(it) }.filter {
                plain(cleanTitle(it.optString("collectionName"))) == plain(cleanTitle(album)) && has(it.optString("artistName"), plain(mainArtist(artist)))
            }.map { it.optLong("collectionId") }.filter(seen::add).take(3).forEach { id ->
                try { pickVideo(get("https://music.apple.com/${here.lowercase()}/album/$id"))?.let { return it } } catch (_: FileNotFoundException) { }
            }
        }
        refused?.let { throw it }
        return null
    }

    private val OTHER = Regex("""\b(live|en vivo|concierto|remix|karaoke|tribute|tributo|instrumental)\b""")

    private val WEB_SONG = Regex("""music\.apple\.com/\w\w/album/([^/"\\\s?]+)/(\d+)\?i=""")
    private val BY_ARTIST = Regex(""""byArtist":\[(.*?)]""")

    /** Discos de las canciones con ese título en la página de búsqueda. No dice el artista: hay que confirmarlo con [isBy]. */
    fun webAlbums(html: String, title: String): List<Long> {
        val want = plain(cleanTitle(title))
        if (want.isEmpty()) return emptyList()
        return WEB_SONG.findAll(html).filter { plain(URLDecoder.decode(it.groupValues[1], "UTF-8")).substringBefore(" feat ") == want }
            .map { it.groupValues[2].toLong() }.distinct().toList()
    }

    /** Si la página del disco es de ese artista. No basta con que lo nombre: hay discos de versiones con su nombre en el título. */
    fun isBy(page: String, artist: String): Boolean {
        val want = plain(mainArtist(artist))
        val names = BY_ARTIST.find(page)?.groupValues?.get(1) ?: return false
        return want.isNotEmpty() && Regex(""""name":"([^"]*)"""").findAll(names).any { names(it.groupValues[1]).contains(want) }
    }

    /**
     * Discos con la misma canción del mismo artista, del más parecido al menos. También sirve otra canción del disco
     * que dice el reproductor. Es mejor no mostrar video que mostrar otro.
     */
    fun albums(json: String, title: String, artist: String, album: String?): List<Long> {
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        val wantTitle = plain(cleanTitle(title))
        val wantArtist = plain(mainArtist(artist))
        val wantAlbum = plain(album.orEmpty())
        if (wantTitle.isEmpty() || wantArtist.isEmpty()) return emptyList()
        return (0 until results.length()).map { results.getJSONObject(it) }.filter {
            val sameAlbum = wantAlbum.isNotEmpty() && plain(it.optString("collectionName")) == wantAlbum
            (sameAlbum || plain(cleanTitle(it.optString("trackName"))) == wantTitle) && has(it.optString("artistName"), wantArtist) &&
                (it.isNull("collectionArtistName") || has(it.optString("collectionArtistName"), wantArtist))
        }.sortedBy {
            val name = plain(it.optString("collectionName"))
            when { wantAlbum.isNotEmpty() && name == wantAlbum -> 0; OTHER.containsMatchIn(name) -> 2; else -> 1 }
        }.map { it.optLong("collectionId") }.filter { it > 0 }.distinct()
    }

    /** La página trae primero la versión cuadrada y después la alta, que llena mejor el celular. */
    fun pickVideo(html: String): String? = VIDEO.findAll(html).map { it.value }.distinct().take(2).lastOrNull()

    /**
     * Título y artista como los conoce la tienda. Los reproductores que usan YouTube mandan «Artista - Canción»
     * y el canal en lugar del artista, así que se prueban las dos lecturas.
     */
    fun songs(title: String, artist: String): List<Pair<String, String>> {
        val by = artist.replace(Regex("""\s+-\s+(topic|tema)$|vevo$""", RegexOption.IGNORE_CASE), "").trim()
        val parts = title.split(Regex("""\s+[-–—]\s+"""), limit = 2)
        if (parts.size < 2) return listOf(title to by)
        fun tight(s: String) = plain(mainArtist(s)).replace(" ", "")
        val (a, b) = parts
        return when (tight(by)) {
            tight(a) -> listOf(b to a)
            tight(b) -> listOf(a to b)
            // «Canción - Remix» también lleva guion: primero se cree en lo que dice el reproductor.
            else -> listOf(title to by, b to a)
        }.filter { it.first.isNotBlank() && it.second.isNotBlank() }
    }

    fun cleanTitle(s: String): String = s
        .replace(Regex("""\s*[(\[][^)\]]*[)\]]"""), "")
        .replace(Regex("""\s+-\s+.*$|\s+\|\s.*$|\s+(?:feat|ft)\.?\s.*$""", RegexOption.IGNORE_CASE), "")
        .ifBlank { s }.trim()

    /** El nombre completo, entero como palabras: «Mau» está en «Mau y Ricky» pero no en «Maui». */
    private fun has(all: String, one: String) = " $one " in " ${plain(all)} "
    /** YouTube Music en español une a los artistas con «y»; por eso un dúo como «Mau y Ricky» cuenta por el nombre entero y por el primero. */
    private fun names(s: String) = listOf(plain(s), plain(mainArtist(s)))

    fun mainArtist(s: String): String = s.split(Regex("""\s*(?:,|&|;|•|\||\bfeat\.?|\bft\.?|\s+x\s+|\s+y\s+|\s+/\s+)\s*""", RegexOption.IGNORE_CASE)).first().ifBlank { s }.trim()

    fun plain(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("""\p{M}+"""), "").replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()

    internal fun get(url: String, agent: String = UA): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", agent)
        try {
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
