package app.vidrio.ui

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.Apps
import app.vidrio.data.Copied
import app.vidrio.data.FindPart
import app.vidrio.data.Person
import app.vidrio.data.Phone
import app.vidrio.data.Prefs
import app.vidrio.data.Weather
import app.vidrio.data.Where
import app.vidrio.data.copiedKind
import app.vidrio.data.likely
import app.vidrio.data.piecesOf
import app.vidrio.data.solve
import app.vidrio.music.MusicState
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Recuadro esmerilado de una sección, en el buscador y en la pantalla de bloqueo. */
@Composable
internal fun Plate(scene: Scene, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().frost(scene, RoundedCornerShape(22.dp), skin.smoke), content = content)

/** Botón redondo con su nombre debajo. [on] nulo: no es de prender y apagar. */
@Composable
internal fun RowScope.Tool(res: Int, name: String, on: Boolean? = null, onClick: () -> Unit) = Column(
    Modifier.weight(1f).semantics(mergeDescendants = true) { if (on != null) stateDescription = if (on) "Encendida" else "Apagada" }.clickable(null, null, onClick = onClick).padding(2.dp, 10.dp),
    Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally,
) {
    Box(Modifier.size(46.dp).clip(CircleShape).background(if (on == true) Color(0xE6FFFFFF) else Color(0x29FFFFFF)), Alignment.Center) { Icon(res, 23.dp, tint = if (on == true) Color.Black else Color.White) }
    Label(name, 12.sp)
}

@Composable
private fun Button(name: String, onClick: () -> Unit) = Box(Modifier.heightIn(min = Touch).clickable(null, null, onClick = onClick), Alignment.Center) {
    Box(Modifier.heightIn(min = 36.dp).clip(CircleShape).background(Color(0x29FFFFFF)).padding(horizontal = 16.dp), Alignment.Center) { Label(name, 15.sp) }
}
@Composable
private fun Buttons(vararg all: Pair<String, () -> Unit>) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) { all.forEach { (n, f) -> Button(n, f) } }

/** La linterna y si está prendida; nulo si el celular no tiene. */
@Composable
private fun torch(): Pair<Boolean?, () -> Unit> {
    val context = LocalContext.current
    val cameras = remember { context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager }
    val id = remember { runCatching { cameras?.cameraIdList?.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull() }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(id) {
        val watch = object : CameraManager.TorchCallback() { override fun onTorchModeChanged(c: String, v: Boolean) { if (c == id) on = v } }
        if (id != null) cameras?.registerTorchCallback(watch, Handler(Looper.getMainLooper()))
        onDispose { if (id != null) cameras?.unregisterTorchCallback(watch) }
    }
    return (if (id == null) null else on) to { runCatching { cameras!!.setTorchMode(id!!, !on) } }
}

/**
 * Lo que hay sobre el teclado al buscar: sin escribir, las secciones que la persona eligió; al escribir, la cuenta y las aplicaciones.
 * [ask] busca un texto en un sitio y cierra; [done] solo cierra.
 */
@Composable
internal fun FindPanel(scene: Scene, apps: List<AppInfo>, query: String, where: Where, host: Host, onWhere: (Where) -> Unit, ask: (String, Where) -> Unit, onApp: (AppInfo, Rect?) -> Unit, done: () -> Unit, modifier: Modifier, most: Dp) {
    val context = LocalContext.current
    val parts = piecesOf(Prefs.find, FindPart.entries).filter { it.second }.map { it.first }
    fun go(ok: Boolean) { if (ok) done() else host.say("Este celular no tiene con qué abrir eso.") }
    // Al revés: lo que queda junto al teclado se ve primero.
    Column(modifier.heightIn(max = most).verticalScroll(rememberScrollState(), reverseScrolling = true), Arrangement.spacedBy(8.dp)) {
        if (query.isNotBlank()) {
            val sum = remember(query, Prefs.findMath) { if (Prefs.findMath) solve(query) else null }
            if (sum != null) Plate(scene) {
                Line({ Phone.copy(context, sum); host.say("Copiado: $sum") }) { Label("= $sum", 26.sp, Modifier.weight(1f), FontWeight.SemiBold); Label("Copiar", 15.sp, color = Dim) }
            }
            val found = remember(apps, query, Prefs.findApps) { if (Prefs.findApps) Apps.search(apps, query).take(4) else emptyList() }
            if (found.isNotEmpty()) Plate(scene) { Cells(found, onApp) }
            if (FindPart.Where in parts) Places(scene, where, onWhere)
            return@Column
        }
        parts.forEach { p -> androidx.compose.runtime.key(p) { when (p) {
            FindPart.Where -> Places(scene, where, onWhere)
            FindPart.Apps -> {
                val best = remember(apps) { val by = apps.associateBy { it.key }; likely(Prefs.uses, Prefs.hours, LocalTime.now().hour).mapNotNull(by::get).take(8) }
                if (best.isNotEmpty()) Plate(scene) { best.chunked(4).forEach { Cells(it, onApp) } }
            }
            FindPart.Recent -> if (Prefs.recents.isNotEmpty()) Plate(scene) {
                Prefs.recents.take(4).forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Line({ ask(t, where) }) { Icon(R.drawable.u_recent, 19.dp, tint = Dim); Label(t, 16.sp, Modifier.weight(1f), FontWeight.Normal) } }
                        Box(Modifier.size(Touch).semantics { contentDescription = "Borrar «$t»" }.clickable(null, null) { Prefs.saveRecents(Prefs.recents - t) }, Alignment.Center) { Icon(R.drawable.u_close, 16.dp, tint = Dim) }
                    }
                }
                Line({ Prefs.saveRecents(emptyList()) }) { Label("Borrar todas", 15.sp, color = Dim) }
            }
            FindPart.People -> People(scene, ::go)
            FindPart.Actions -> {
                val list by produceState(emptyList<Pair<AppInfo, Quick>>(), apps) {
                    val by = apps.associateBy { it.key }
                    value = withContext(Dispatchers.Default) { likely(Prefs.uses, Prefs.hours, LocalTime.now().hour).mapNotNull(by::get).take(12).mapNotNull { a -> host.shortcuts(a).firstOrNull()?.let { a to it } }.take(3) }
                }
                if (list.isNotEmpty()) Plate(scene) { list.forEach { (a, q) -> Line({ done(); q.run() }) { AppTile(a, 30.dp); Label(q.label, 16.sp, Modifier.weight(1f), FontWeight.Normal); Label(a.label, 14.sp, color = Dim) } } }
            }
            FindPart.Clip -> Clip(scene, ask, ::go)
            FindPart.Today -> Today(scene, ::go)
            FindPart.Song -> Song(scene, ask)
            FindPart.Tools -> {
                val (lit, toggle) = torch()
                Plate(scene) { Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    if (lit != null) Tool(R.drawable.u_torch, "Linterna", lit, toggle)
                    Tool(R.drawable.u_wifi, "Wifi") { go(Phone.wifi(context)) }
                    Tool(R.drawable.u_bt, "Bluetooth") { go(Phone.bluetooth(context)) }
                    Tool(R.drawable.g_aju, "Ajustes") { go(Phone.settings(context)) }
                } }
            }
        } } }
    }
}

@Composable
private fun Cells(list: List<AppInfo>, onApp: (AppInfo, Rect?) -> Unit) = Row(Modifier.fillMaxWidth().padding(8.dp, 6.dp, 8.dp, 12.dp)) {
    list.forEach { a -> androidx.compose.runtime.key(a.key) { AppCell(a, Modifier.weight(1f), onOpen = onApp) } }
    // Con menos de cuatro, no se estiran.
    repeat(4 - list.size) { Box(Modifier.weight(1f)) }
}

@Composable
private fun Places(scene: Scene, where: Where, onWhere: (Where) -> Unit) = Plate(scene) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 5.dp), Arrangement.spacedBy(8.dp)) { Where.entries.forEach { w -> Chip(w.title, w == where) { onWhere(w) } } }
}

@Composable
private fun People(scene: Scene, go: (Boolean) -> Unit) {
    val context = LocalContext.current
    val people by produceState(emptyList<Person>(), Phone.asked) { value = Phone.people(context) }
    var who by remember { mutableStateOf<Person?>(null) }
    if (people.isEmpty()) return
    Plate(scene) {
        Row(Modifier.fillMaxWidth().padding(8.dp, 0.dp)) {
            people.forEach { p ->
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }.clickable(null, null) { who = if (who == p) null else p }.padding(3.dp, 12.dp, 3.dp, 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(if (who == p) Color(0x66FFFFFF) else Color(0x29FFFFFF)), Alignment.Center) {
                        if (p.photo != null) Image(p.photo, null, Modifier.size(if (who == p) 46.dp else 52.dp).clip(CircleShape), contentScale = ContentScale.Crop) else Label(p.name.take(1).uppercase(), 21.sp)
                    }
                    Label(p.name.substringBefore(' '), 12.sp, align = TextAlign.Center)
                }
            }
            repeat(4 - people.size) { Box(Modifier.weight(1f)) }
        }
        who?.let { p -> Buttons("Llamar" to { go(Phone.dial(context, p.number)) }, "WhatsApp" to { go(Phone.chat(context, p.number)) }) }
    }
}

/** No se lee hasta que la persona lo pide: Android avisa cada vez que una aplicación mira lo copiado. */
@Composable
private fun Clip(scene: Scene, ask: (String, Where) -> Unit, go: (Boolean) -> Unit) {
    val context = LocalContext.current
    val any = remember { Phone.hasCopied(context) }
    var text by remember { mutableStateOf("") }
    if (!any) return
    Plate(scene) {
        if (text.isEmpty()) { Line({ text = Phone.copied(context) }) { Icon(R.drawable.u_clip, 20.dp); Label("Usar lo que copiaste", 16.sp, Modifier.weight(1f), FontWeight.Normal) }; return@Plate }
        Label(text.take(300), 15.sp, Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp), FontWeight.Normal, lines = 2, lineHeight = 20.sp)
        val short = text.take(300)
        when (copiedKind(text)) {
            Copied.Link -> Buttons("Abrir" to { ask(text, Where.Web) })
            Copied.Phone -> Buttons("Llamar" to { go(Phone.dial(context, text)) }, "WhatsApp" to { go(Phone.chat(context, text)) }, "Buscar" to { ask(short, Where.Web) })
            Copied.Text -> Buttons("Buscar" to { ask(short, Where.Web) }, "Ver en el mapa" to { ask(short, Where.Maps) }, "YouTube" to { ask(short, Where.Tube) })
        }
    }
}

@Composable
private fun Today(scene: Scene, go: (Boolean) -> Unit) {
    val context = LocalContext.current
    val event by produceState<app.vidrio.data.Event?>(null, Phone.asked) { value = Phone.event(context) }
    val power = remember { Phone.power(context) }
    LaunchedEffect(Prefs.city) { if (Weather.now == null || Weather.of.isNotEmpty() && Weather.of != Prefs.city) Weather.refresh(Prefs.city) }
    val sky = Weather.now?.takeIf { Prefs.city.isNotEmpty() }
    if (event == null && power == null && sky == null) return
    Plate(scene) {
        event?.let { e -> Line({ go(Phone.calendar(context, e.begin)) }) { Icon(R.drawable.u_recent, 20.dp); Label(e.title, 16.sp, Modifier.weight(1f), FontWeight.Normal); Label(Phone.moment(context, e.begin), 15.sp, color = Dim) } }
        if (sky != null || power != null) Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp), Arrangement.SpaceBetween) {
            if (sky != null) Label("${sky.degrees}°  ${sky.sky}", 16.sp, Modifier.weight(1f), FontWeight.Normal)
            power?.let { Label("Batería ${it.level} %" + if (it.charging) ", cargando" else "", 16.sp, weight = FontWeight.Normal) }
        }
    }
}

@Composable
private fun Song(scene: Scene, ask: (String, Where) -> Unit) {
    val title = MusicState.title ?: return
    if (!MusicState.hasAccess) return
    val name = listOfNotNull(title, MusicState.artist).joinToString(" ")
    Plate(scene) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, end = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            MusicState.art?.let { Image(it, null, Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop) }
            Column(Modifier.weight(1f)) { Label(title, 16.sp); MusicState.artist?.let { Label(it, 13.sp, color = Dim) } }
            Row {
                Mini(R.drawable.ic_player_previous, "Anterior") { MusicState.previous() }
                Mini(if (MusicState.playing) R.drawable.ic_player_pause else R.drawable.ic_player_play, if (MusicState.playing) "Pausar" else "Reproducir") { MusicState.playPause() }
                Mini(R.drawable.ic_player_next, "Siguiente") { MusicState.next() }
            }
        }
        Buttons("Buscar la letra" to { ask("$name letra", Where.Web) }, "Buscar el video" to { ask(name, Where.Tube) })
    }
}

@Composable
private fun Mini(res: Int, name: String, onClick: () -> Unit) = Box(Modifier.size(Touch).semantics { contentDescription = name }.clickable(null, null, onClick = onClick), Alignment.Center) { Icon(res, 22.dp) }
