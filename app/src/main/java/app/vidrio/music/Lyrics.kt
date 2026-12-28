package app.vidrio.music

import com.music.bitchord.data.lyrics.withBackgroundVocals
import com.music.bitchord.data.lyrics.TtmlLyrics
import com.music.bitchord.data.lyrics.LrcLib
import com.music.bitchord.data.lyrics.KaraokeLrc
import com.music.bitchord.data.lyrics.EnhancedLrc
import android.content.Context
import app.vidrio.data.Fix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.net.URLEncoder
import kotlin.math.abs

/** La línea de BitChord: además del texto trae, si la fuente lo da, el tiempo de cada palabra. */
typealias LyricLine = com.music.bitchord.data.lyrics.LyricLine

/** Lo que se escribe en una línea; las pausas vienen vacías. */
val LyricLine.shown: String get() = text.ifEmpty { "♪" }

/** Letra sincronizada: primero la que trae el tiempo de cada palabra, como BitChord; si no hay, la de LRCLIB. */
object Lyrics {
    private const val AGENT = "Vidrio launcher"

    suspend fun find(context: Context, title: String, artist: String, durationMs: Long, fix: Fix = Fix()): List<LyricLine> = withContext(Dispatchers.IO) {
        if (fix.lyric == Fix.NONE) return@withContext emptyList()
        val dir = File(context.cacheDir, "letras").apply { mkdirs() }
        if (fix.lyric.isNotEmpty()) {
            val saved = File(dir, "elegida-${fix.lyric.filter(Char::isDigit)}.txt")
            return@withContext runCatching {
                if (!saved.exists()) saved.writeText(synced(JSONObject(CoverVideo.get("https://lrclib.net/api/get/${fix.lyric.filter(Char::isDigit)}", AGENT))))
                parse(saved.readText())
            }.getOrDefault(emptyList())
        }
        val file = File(dir, Integer.toHexString((if (fix.title.isEmpty()) "$artist|$title|${durationMs / 1000}" else "${fix.artist}|${fix.title}|${durationMs / 1000}|a mano").hashCode()) + "-3.txt")
        if (file.exists()) return@withContext parse(file.readText())
        // Lo que escribió la persona se busca tal cual.
        val songs = if (fix.title.isNotEmpty()) listOf(fix.title to fix.artist) else CoverVideo.songs(title, artist).map { (t, a) -> CoverVideo.cleanTitle(t) to CoverVideo.mainArtist(a) }
        var failed = false
        for (source in listOf(::worded, ::lookup)) for ((t, a) in songs) {
            val text = runCatching { source(t, a, durationMs / 1000) }.getOrElse { failed = true; "" }
            val lines = parse(text)
            // Una letra que sigue después de terminar la canción es de otra versión.
            if (lines.isEmpty() || durationMs > 0 && lines.last().timeMs > durationMs + 4000) continue
            // Si falló la fuente con palabras, se vuelve a intentar la próxima vez.
            if (!failed) runCatching { file.writeText(text) }
            return@withContext lines
        }
        // Un fallo de red no se guarda; una canción sin letra sí, para no volver a preguntar.
        if (!failed) runCatching { file.writeText("") }
        emptyList()
    }

    private fun e(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun ask(url: String): String = try { CoverVideo.get(url, AGENT) } catch (_: FileNotFoundException) { "" }

    /** La fuente que usa BitChord, con tiempos por palabra. */
    private fun worded(title: String, artist: String, seconds: Long): String {
        val json = ask("https://lyrics-api.boidu.dev/getLyrics?s=${e(title)}&a=${e(artist)}" + if (seconds > 0) "&d=$seconds" else "")
        return if (json.isEmpty()) "" else JSONObject(json).run { optString("ttml").ifEmpty { optString("lyrics") } }
    }

    private fun lookup(title: String, artist: String, seconds: Long): String {
        val json = ask("https://lrclib.net/api/search?track_name=${e(title)}&artist_name=${e(artist)}")
        return if (json.isEmpty()) "" else choose(json, seconds)
    }

    /** Una letra para elegir a mano. */
    data class Found(val id: String, val title: String, val artist: String, val seconds: Long)

    /** Las letras con tiempos que hay para esa canción. Si con el artista no sale ninguna, se busca solo por el nombre. */
    suspend fun options(title: String, artist: String): List<Found> = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext emptyList()
        val first = if (artist.isBlank()) emptyList() else read(ask("https://lrclib.net/api/search?track_name=${e(title)}&artist_name=${e(artist)}"))
        first.ifEmpty { read(ask("https://lrclib.net/api/search?q=${e("$title $artist".trim())}")) }
    }
    fun read(json: String): List<Found> {
        if (json.isEmpty()) return emptyList()
        val list = JSONArray(json)
        return (0 until list.length()).map { list.getJSONObject(it) }.filter { synced(it).isNotEmpty() }
            .map { Found(it.optLong("id").toString(), it.optString("trackName"), it.optString("artistName"), it.optDouble("duration", .0).toLong()) }
            .distinctBy { Triple(it.title, it.artist, it.seconds) }.take(12)
    }

    /** La misma línea, más tarde o más temprano. */
    fun shift(l: LyricLine, ms: Long): LyricLine = l.copy(
        timeMs = l.timeMs + ms, sungUntilMs = l.sungUntilMs?.plus(ms), background = l.background?.let { shift(it, ms) }, timingSource = l.timingSource?.let { shift(it, ms) },
        words = l.words.map { w -> w.copy(startMs = w.startMs + ms, endMs = w.endMs + ms, syllables = w.syllables.map { s -> s.copy(startMs = s.startMs + ms, endMs = s.endMs + ms) }) },
    )

    /** La versión con tiempos cuya duración se parece más; si dura distinto, la letra iría corrida. */
    fun choose(json: String, seconds: Long): String {
        val list = JSONArray(json)
        return (0 until list.length()).map { list.getJSONObject(it) }
            .filter { synced(it).isNotEmpty() && (seconds <= 0 || abs(it.optDouble("duration") - seconds) <= 4) }
            .minByOrNull { abs(it.optDouble("duration") - seconds) }
            ?.let(::synced).orEmpty()
    }

    private fun synced(o: JSONObject) = if (o.isNull("syncedLyrics")) "" else o.optString("syncedLyrics")

    fun parse(raw: String): List<LyricLine> = when {
        raw.isBlank() -> emptyList()
        "<tt" in raw -> TtmlLyrics.parse(raw)
        KaraokeLrc.looksLike(raw) -> KaraokeLrc.parse(raw)
        else -> EnhancedLrc.parse(raw).ifEmpty { LrcLib.parseLrc(raw) }
    }.withBackgroundVocals()

    /** Cuántas letras de la línea ya sonaron: con el tiempo de cada palabra o, si no lo hay, repartiendo el de la línea. */
    fun sung(line: LyricLine, nextMs: Long, nowMs: Long): Int {
        if (line.isWordSynced) return line.words.indexOfLast { it.startMs <= nowMs }.let { if (it < 0) 0 else line.wordSpans[it].last + 1 }
        if (nowMs < line.timeMs) return 0
        // Una pausa larga después de cantar no debe estirar las palabras.
        val span = (nextMs - line.timeMs).coerceIn(300L, 260L * line.text.length.coerceAtLeast(4)) * 0.82f
        val done = ((nowMs - line.timeMs + 120) / span * line.text.length).toInt()
        if (done >= line.text.length) return line.text.length
        val end = line.text.indexOf(' ', done)
        return if (end < 0) line.text.length else end
    }
}
