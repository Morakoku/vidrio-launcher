package app.vidrio.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.vidrio.data.Fix
import app.vidrio.data.Prefs
import app.vidrio.music.CoverVideo
import app.vidrio.music.LyricLine
import app.vidrio.music.Lyrics
import app.vidrio.music.MusicState
import app.vidrio.music.YouTube
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Lo corregido de lo que suena ahora. */
val songFix: Fix get() = MusicState.title?.let { Prefs.fixes[Fix.key(it, MusicState.artist)] } ?: Fix()

/** La letra de lo que suena, con lo que la persona haya corregido. */
@Composable
fun rememberLyrics(sample: List<LyricLine>?, on: Boolean = true): List<LyricLine> {
    val context = LocalContext.current
    val title = MusicState.title; val artist = MusicState.artist; val fix = songFix
    val found by produceState(sample.orEmpty(), title, artist, MusicState.durationMs, on, fix.title, fix.artist, fix.lyric) {
        if (sample != null) return@produceState
        value = emptyList()
        if (on && title != null && (artist != null || fix.title.isNotEmpty() || fix.lyric.isNotEmpty())) value = Lyrics.find(context, title, artist.orEmpty(), MusicState.durationMs, fix)
    }
    // Aparte: moverla no la vuelve a buscar.
    return remember(found, fix.shiftMs) { if (fix.shiftMs == 0L) found else found.map { Lyrics.shift(it, fix.shiftMs) } }
}

private const val STEP = 250L
private fun seconds(ms: Long) = if (ms == 0L) "0 s" else (if (ms > 0) "+" else "−") + "%.2f".format(java.util.Locale.ROOT, abs(ms) / 1000f).trimEnd('0').trimEnd('.').replace('.', ',') + " s"
private fun clock(s: Long) = if (s <= 0) "" else " · ${s / 60}:${(s % 60).toString().padStart(2, '0')}"

/** Corregir la canción que suena: con qué nombre se busca, qué letra lleva, si va corrida y qué video sale. */
@Composable
internal fun ColumnScope.SongSettings() = Scroll {
    // La que sonaba al abrir: si cambia mientras tanto, se sigue corrigiendo esa.
    val song = remember { MusicState.title?.let { it to MusicState.artist.orEmpty() } }
    if (song == null) { Foot("No hay nada sonando."); return@Scroll }
    val key = remember { Fix.key(song.first, song.second) }
    val tube = remember { MusicState.shared == null && Prefs.youtube && YouTube.isApp(MusicState.current?.pkg) }
    val fix = Prefs.fixes[key] ?: Fix()
    fun save(f: Fix) = Prefs.saveFix(key, f)
    val guess = remember { CoverVideo.songs(song.first, song.second).firstOrNull() ?: song }
    var name by remember { mutableStateOf(fix.title.ifEmpty { CoverVideo.cleanTitle(guess.first) }) }
    var by by remember { mutableStateOf(fix.artist.ifEmpty { CoverVideo.mainArtist(guess.second) }) }
    Head("Canción y artista")
    Field(name, "Canción") { name = it }
    Spacer(8.dp)
    Field(by, "Artista") { by = it }
    Spacer(12.dp)
    Group(Modifier, buildList {
        add { Option("Buscar con estos datos", "") { if (name.isNotBlank()) save(fix.copy(title = name.trim(), artist = by.trim(), lyric = "", tube = "")) } }
        add { Stepper("Mover la letra", (fix.shiftMs / STEP).toInt(), -60..60, { seconds(it * STEP) }) { save(fix.copy(shiftMs = it * STEP)) } }
        if (!tube) add { Switch("Mostrar su video", fix.video) { save(fix.copy(video = it)) } }
        if (fix != Fix()) add { Option("Volver a lo automático", "") { save(Fix()); name = CoverVideo.cleanTitle(guess.first); by = CoverVideo.mainArtist(guess.second) } }
    })
    Foot("Con más, la letra sale después; con menos, antes. Vidrio lo recuerda para esta canción.")

    val letters by produceState<List<Lyrics.Found>?>(null, name, by) { value = null; delay(700); value = quiet { Lyrics.options(name.trim(), by.trim()) } }
    Head("Elegir la letra")
    Group(Modifier, buildList {
        add { Pick("Automática", fix.lyric.isEmpty()) { save(fix.copy(lyric = "")) } }
        add { Pick("Sin letra", fix.lyric == Fix.NONE) { save(fix.copy(lyric = Fix.NONE)) } }
        letters.orEmpty().forEach { l -> add { Pick("${l.title} · ${l.artist}${clock(l.seconds)}", fix.lyric == l.id) { save(fix.copy(lyric = l.id)) } } }
    })
    Foot(if (letters == null) "Buscando…" else if (letters!!.isEmpty()) "No aparecieron más. Prueba con otro nombre o revisa tu conexión." else "Fíjate en la duración: la que más se parece suele ir a tiempo.")
    if (!tube) return@Scroll

    val videos by produceState<List<YouTube.Found>?>(null, name, by) { value = null; delay(700); value = quiet { YouTube.options("${name.trim()} ${by.trim()}") } }
    Head("Elegir el video")
    Group(Modifier, buildList {
        add { Pick("Automático", fix.tube.isEmpty()) { save(fix.copy(tube = "")) } }
        videos.orEmpty().forEach { v -> add { Pick("${v.title} · ${v.channel}${clock(v.longMs / 1000)}", fix.tube == v.id) { save(fix.copy(tube = v.id)) } } }
    })
    if (videos == null) Foot("Buscando…")
}

/** Sin conexión, una lista vacía. */
private suspend fun <T> quiet(ask: suspend () -> List<T>): List<T> = try { ask() } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
