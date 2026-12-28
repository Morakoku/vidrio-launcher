package app.vidrio.ui

import app.vidrio.data.Play
import app.vidrio.data.Moving
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import app.vidrio.data.timeInWords
import app.vidrio.data.LockSkin
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import app.vidrio.data.LockTint
import app.vidrio.data.LockLook
import app.vidrio.data.LockFace
import app.vidrio.data.LockBack
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.offset
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.Badges
import app.vidrio.data.LockPart
import app.vidrio.data.Prefs
import app.vidrio.data.piecesOf
import app.vidrio.data.Weather
import app.vidrio.music.LyricLine
import app.vidrio.music.Lyrics
import app.vidrio.music.MusicState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo que la pantalla de bloqueo le pide al celular. */
class LockActions(val unlock: () -> Unit, val camera: () -> Unit, val torch: () -> Unit, val access: () -> Unit, val open: (AppInfo) -> Unit = {}, val wake: () -> Unit = {}, /** Hace algo después de la huella. */ val after: (() -> Unit) -> Unit = { it() })

/**
 * Va encima de la seguridad de Android, no en su lugar: la huella y la clave las sigue pidiendo el celular.
 * [back] sube cuando la persona canceló la clave, para que todo vuelva a su puesto. [torch] es nulo si no hay linterna.
 * [secure]: hay que poner la huella o la clave. [dim]: pantalla siempre encendida, solo con la hora.
 */
@Composable
fun LockScreen(scene: Scene, installed: List<AppInfo>, active: Boolean, back: Int, torch: Boolean?, act: LockActions, sampleLyrics: List<LyricLine>? = null, secure: Boolean = false, dim: Boolean = false) {
    // Las ocultas con protección no se asoman aquí: esto lo ve cualquiera.
    val apps = remember(installed, Prefs.hidden, Prefs.hideLock) { if (Prefs.hideLock) installed.filter { it.key !in Prefs.hidden } else installed }
    if (dim) return AlwaysOn(apps, act.wake)
    val look = Prefs.lock
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val up = remember { Animatable(0f) }
    LaunchedEffect(back) { up.animateTo(0f, Motion.move(Motion.FAST)) }
    // Solo si hay fotos que se turnan: si no, cada apagado rehacía el mismo fondo.
    val turn = if (look.back == LockBack.Several && look.many > 0) Wallpaper.turn % look.many else 0
    val cover = MusicState.art.takeIf { look.back == LockBack.Cover }
    LaunchedEffect(scene.size, Prefs.wallpaper, skin.melts, skin.gray, skin.veil, look.back, look.photoAt, look.manyAt, turn, cover) {
        if (scene.size.width > 0) scene.walls = withContext(Dispatchers.Default) {
            val w = scene.size.width; val h = scene.size.height
            when {
                look.back == LockBack.Several && look.many > 0 && Wallpaper.has(context, Wallpaper.several(turn)) -> Wallpaper.load(context, w, h, density.density, false, Wallpaper.several(turn))
                look.back == LockBack.Photo && Wallpaper.has(context, Wallpaper.LOCK) -> Wallpaper.load(context, w, h, density.density, false, Wallpaper.LOCK)
                cover != null -> Wallpaper.load(context, w, h, density.density, true, photo = cover.asAndroidBitmap().software())
                else -> Wallpaper.load(context, w, h, density.density, skin.melts, gray = skin.gray, veil = skin.veil)
            }
        }
    }
    val tint by produceState(Color.White, scene.walls, look.tint, MusicState.art) {
        val from = when (look.tint) { LockTint.White -> null; LockTint.Photo -> scene.walls?.sharp; LockTint.Music -> MusicState.art?.asAndroidBitmap() }
        value = if (from == null) Color.White else withContext(Dispatchers.Default) { runCatching { tintOf(from.software()) }.getOrDefault(Color.White) }
    }
    val title = MusicState.title
    val artist = MusicState.artist
    val lyrics = rememberLyrics(sampleLyrics, Prefs.lockMusic)
    // Al encender, cada pieza llega detrás de la otra.
    val come = remember(active) { Animatable(if (active && !Motion.off && Prefs.play(Moving.Lock) != Play.None) 0f else ENTRY_MS) }
    LaunchedEffect(come) { come.animateTo(ENTRY_MS, tween(Motion.ms(ENTRY_MS.toInt()), easing = LinearEasing)) }
    fun Modifier.come(i: Int) = graphicsLayer { val k = Prefs.play(Moving.Lock); play(k, arrive(come.value, i, k), 40f) }
    fun open() { scope.launch { up.animateTo(-scene.size.height * .35f, Motion.move(Motion.QUICK)) }; act.unlock() }
    val far = with(density) { 110.dp.toPx() }
    val bottom = maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), 14.dp)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        Modifier.fillMaxSize().background(Color.Black).onSizeChanged { scene.size = it }.draggable(
            rememberDraggableState { d -> scope.launch { up.snapTo((up.value + d).coerceAtMost(0f)) } }, Orientation.Vertical,
            onDragStopped = { v -> if (up.value < -far || v < -1400f && up.value < 0f) open() else scope.launch { up.animateTo(0f, Motion.move(Motion.FAST)) } },
        ),
    ) {
        scene.walls?.let { w ->
            Image(w.sharp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Image(w.soft.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = maxOf(look.blur, (-up.value / (size.height * .35f)).coerceIn(0f, 1f)) }, contentScale = ContentScale.FillBounds)
        }
        if (look.shade > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(look.shade)))
        // La hora se lee sobre cualquier foto.
        val note = look.phrase(java.time.LocalDate.now())
        val parts = piecesOf(Prefs.lockParts, LockPart.entries).any { it.second }
        val low = look.face == LockFace.Low
        Box(Modifier.align(if (low) Alignment.BottomCenter else Alignment.TopCenter).fillMaxWidth().height(if (low) 520.dp else 320.dp).background(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent).let { if (low) it.reversed() else it })))
        Column(
            Modifier.fillMaxSize().graphicsLayer { val q = (-up.value / (size.height * .35f)).coerceIn(0f, 1f); alpha = 1f - q
                when (Prefs.play(Moving.Unlock)) { Play.Zoom -> { scaleX = 1f + .35f * q * Motion.amount; scaleY = scaleX }; Play.Fade -> Unit; else -> translationY = up.value } }.padding(start = 20.dp, end = 20.dp, top = top + 44.dp, bottom = bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (low) { if (parts) LockParts(scene, apps, active, torch, act, Modifier.weight(1f).come(3)) else Spacer(Modifier.weight(1f)) }
            Column(Modifier.fillMaxWidth().come(0), horizontalAlignment = Alignment.CenterHorizontally) { LockClock(active, look, tint) }
            if (note.isNotEmpty()) Label(note, 17.sp, Modifier.come(1).padding(top = 6.dp).then(if (look.face.left) Modifier.fillMaxWidth() else Modifier), align = if (look.face.left) TextAlign.Start else TextAlign.Center, lines = 2, lineHeight = 22.sp, shadow = true)
            if (Prefs.lockNotes) Notes(scene, apps, (if (look.face.left) Modifier.align(Alignment.Start) else Modifier).come(2))
            if (look.face == LockFace.Low) Spacer(Modifier.height(22.dp)) else if (parts) LockParts(scene, apps, active, torch, act, Modifier.padding(top = 14.dp, bottom = 10.dp).weight(1f).come(3)) else Spacer(Modifier.weight(1f))
            if (Prefs.lockMusic && MusicState.hasAccess && title != null)
                MusicCard(scene, lyrics, active, Modifier.come(5).fillMaxWidth().height(if (lyrics.isEmpty()) 170.dp else 250.dp).padding(bottom = 18.dp), { open() }, {}, act.access)
            Row(Modifier.fillMaxWidth().come(7), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Side(scene, look.left, apps, torch, act)
                Box(Modifier.weight(1f).height(Touch).clickable(null, null, onClickLabel = "Desbloquear") { open() }, Alignment.Center) { Label(if (secure) "Huella o clave" else "Desliza hacia arriba", 15.sp, shadow = true) }
                Side(scene, look.right, apps, torch, act)
            }
        }
    }
}

/** Botón de una esquina. Lo que ya no está instalado deja su hueco. */
@Composable
private fun Side(scene: Scene, what: String, apps: List<AppInfo>, torch: Boolean?, act: LockActions) {
    val app = if (what.isEmpty()) null else apps.firstOrNull { it.key == what }
    when {
        what == LockLook.TORCH && torch != null -> Round(scene, R.drawable.u_torch, "Linterna", torch, act.torch)
        what == LockLook.CAMERA -> Round(scene, R.drawable.g_cam, "Cámara", null, act.camera)
        app != null -> Box(Modifier.semantics { contentDescription = app.label }.size(54.dp).clickable(null, null) { act.open(app) }, Alignment.Center) { AppTile(app, 50.dp) }
        else -> Spacer(Modifier.size(54.dp))
    }
}

/**
 * Hora a la vista con todo lo demás en negro, que en una pantalla AMOLED queda apagado.
 * Cada minuto se corre un poco para no marcar la pantalla, y nada más se mueve.
 */
@Composable
private fun AlwaysOn(apps: List<AppInfo>, onWake: () -> Unit) {
    val context = LocalContext.current
    var minute by remember { mutableIntStateOf(0) }
    val charge by produceState(0, minute) { value = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) }
    LaunchedEffect(Unit) { while (true) { delay(60_000L - System.currentTimeMillis() % 60_000L + 20); minute++ } }
    Box(Modifier.fillMaxSize().background(Color.Black).semantics { contentDescription = "Hora a la vista. Toca para encender" }.clickable(null, null, onClick = onWake)) {
        val at = DRIFT[minute % DRIFT.size]
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 170.dp).offset(at.first.dp, at.second.dp).graphicsLayer { alpha = .72f }, horizontalAlignment = Alignment.CenterHorizontally) {
            LockClock(false, Prefs.lock.copy(size = Prefs.lock.size * .86f), Color.White, still = true)
            if (Prefs.lockNotes) Counts(apps, Modifier.padding(top = 18.dp))
            if (Prefs.lockMusic && MusicState.playing) MusicState.title?.let { Label("$it · ${MusicState.artist.orEmpty()}", 15.sp, Modifier.padding(top = 18.dp), color = Dim, align = TextAlign.Center, lines = 2, lineHeight = 20.sp) }
            if (charge in 1..100) Label("$charge %", 14.sp, Modifier.padding(top = 18.dp), color = Dim)
        }
    }
}
private val DRIFT = listOf(0 to 0, 9 to 14, -8 to 28, 12 to 42, -12 to 56, 4 to 70, -4 to 48, 10 to 32, -10 to 16)

@Composable
private fun LockClock(active: Boolean, look: LockLook, tint: Color, still: Boolean = false) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(active) { while (true) { now = LocalDateTime.now(); delay(60_000L - System.currentTimeMillis() % 60_000L + 20) } }
    LaunchedEffect(Prefs.city, now.hour, now.minute / 30) { Weather.refresh(Prefs.city) }
    val sky = Weather.now?.takeIf { Prefs.city.isNotEmpty() }
    LockTime(now, if (sky != null) "  ${sky.degrees}°" else "", look, tint, still)
}

/** Hora y fecha con el diseño elegido. [still] no se anima ni lleva sombra; [k] la achica entera para las muestras. */
@Composable
internal fun LockTime(now: LocalDateTime, sky: String, look: LockLook, tint: Color, still: Boolean, k: Float = 1f) {
    val face = look.face
    val context = LocalContext.current
    val spanish = remember { Locale.forLanguageTag("es") }
    val scale = if (k == 1f) 1f else k / LocalDensity.current.fontScale
    val date: @Composable () -> Unit = { Label(now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", spanish)).replaceFirstChar(Char::uppercase) + sky, ((if (face == LockFace.Small) 17 else 20) * scale).sp, shadow = !still) }
    val time = now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm"))
    val rows = when (face) { LockFace.Stacked -> time.split(':').map { it.padStart(2, '0') }; LockFace.Words -> timeInWords(now.hour, now.minute); else -> listOf(time) }
    // No sigue el tamaño de letra del celular: con el máximo se saldría de la pantalla. Para eso está su propio ajuste.
    val want = when (face) { LockFace.Small -> 58; LockFace.Stacked -> 128; LockFace.Side, LockFace.Low -> 84; LockFace.Tall -> 158; LockFace.Serif -> 112; LockFace.Words -> 54; else -> 104 } * look.size * k / LocalDensity.current.fontScale
    val close = face == LockFace.Stacked
    val stroke = with(LocalDensity.current) { (2.4f * k.coerceAtLeast(.45f)).dp.toPx() }
    fun style(size: Float) = TextStyle(tint, size.sp, when (face) { LockFace.Thin -> FontWeight.Light; LockFace.Serif -> FontWeight.Normal; LockFace.Tall, LockFace.Outline -> FontWeight.Bold; else -> FontWeight.SemiBold },
        fontFamily = when (face) { LockFace.Serif -> FontFamily.Serif; LockFace.Tall -> Tall; else -> null }, drawStyle = if (face == LockFace.Outline) Stroke(stroke, join = StrokeJoin.Round) else null,
        shadow = if (still || face == LockFace.Outline) null else Shadow(Color(0x4D000000), blurRadius = 18f), letterSpacing = (if (face == LockFace.Outline) 0.0 else -.04).em, lineHeight = (size * if (close) .86f else if (face == LockFace.Words) 1.12f else 1.04f).sp, fontFeatureSettings = "tnum",
        // Sin esto las dos filas quedan muy separadas.
        lineHeightStyle = if (close) LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None) else null)
    val side = if (face.left) Alignment.Start else Alignment.CenterHorizontally
    val below = face.left || face == LockFace.Hands
    Column(Modifier.fillMaxWidth(), horizontalAlignment = side) {
        if (!below) date()
        if (face == LockFace.Hands) Hands(now, tint, Modifier.padding(bottom = 14.dp * k).size(208.dp * look.size * k).clearAndSetSemantics { contentDescription = time })
        else BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = time }, if (face.left) Alignment.CenterStart else Alignment.Center) {
            // Si no cabe a lo ancho, se achica en vez de cortarse.
            val ruler = rememberTextMeasurer()
            val room = constraints.maxWidth
            val size = remember(rows, want, room, face) { val wide = rows.maxOf { ruler.measure(it, style(want), softWrap = false).size.width }; want * (room * (if (face == LockFace.Tall) .92f else .98f) / wide).coerceAtMost(1f) }
            val look1 = style(size)
            Column(horizontalAlignment = side) {
                rows.forEachIndexed { r, s ->
                    if (still || face == LockFace.Words) BasicText(s, style = if (face == LockFace.Words && r == 0) look1.copy(tint.copy(alpha = .75f), fontWeight = FontWeight.Normal) else look1, maxLines = 1, softWrap = false)
                    else Row { s.forEachIndexed { i, c -> androidx.compose.runtime.key(s.length - i) { Swap(c, dy = 14, base = Motion.VERY_SLOW) { BasicText(it.toString(), style = look1, maxLines = 1, softWrap = false) } } } }
                }
            }
        }
        if (below) { if (face == LockFace.Words) Spacer(Modifier.height(5.dp * k)); date() }
    }
}

/** Reloj de agujas, sin segundero: así solo se dibuja una vez por minuto. */
@Composable
private fun Hands(now: LocalDateTime, tint: Color, modifier: Modifier) = Canvas(modifier) {
    val r = size.minDimension / 2
    fun at(turn: Float, far: Float) = center + Offset(kotlin.math.sin(turn * 2 * Math.PI).toFloat(), -kotlin.math.cos(turn * 2 * Math.PI).toFloat()) * (r * far)
    for (i in 0 until 60) { val hour = i % 5 == 0; drawLine(tint.copy(if (hour) .95f else .4f), at(i / 60f, if (hour) .88f else .94f), at(i / 60f, .985f), r * if (hour) .026f else .012f, StrokeCap.Round) }
    drawLine(tint, at((now.hour % 12 + now.minute / 60f) / 12f + .5f, .1f), at((now.hour % 12 + now.minute / 60f) / 12f, .52f), r * .075f, StrokeCap.Round)
    drawLine(tint, at(now.minute / 60f + .5f, .12f), at(now.minute / 60f, .78f), r * .045f, StrokeCap.Round)
    drawCircle(tint, r * .06f)
}

/** Muestras de los estilos de bloqueo sobre tu propia foto. */
@Composable
internal fun LockSkins(scene: Scene) {
    val now = remember { LocalDateTime.now() }
    val look = Prefs.lock
    val picked = LockSkin.all.indexOfFirst { it.dress(look) == look }
    val wide = with(LocalDensity.current) { 122.dp.roundToPx() }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState((picked - 1).coerceAtLeast(0) * wide)), Arrangement.spacedBy(10.dp)) {
        LockSkin.all.forEachIndexed { i, s ->
            val p by animateFloatAsState(if (i == picked) 1f else 0f, Motion.swap(Motion.FAST), label = "bloqueo")
            val shape = RoundedCornerShape(20.dp)
            Column(Modifier.width(112.dp).semantics(mergeDescendants = true) { selected = i == picked }.clickable(null, null) { Prefs.saveLock(s.dress(Prefs.lock)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(190.dp).clip(shape).background(Color(0xFF1B1B1D)).border(2.dp, lerp(Line, Color.White, p), shape).clearAndSetSemantics { }) {
                    val art = MusicState.art.takeIf { s.cover }
                    if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else scene.walls?.let { w ->
                        Image(w.sharp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (s.blur > 0f) Image(w.soft.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = s.blur }, contentScale = ContentScale.Crop)
                    }
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(.12f + s.shade)))
                    Box(Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 16.dp), if (s.face == LockFace.Low) Alignment.BottomCenter else Alignment.TopCenter) {
                        LockTime(now, "", look.copy(face = s.face, size = s.size), if (s.tint == LockTint.Photo) wallTint else Color.White, still = true, k = .3f)
                    }
                }
                Label(s.title, 14.sp, Modifier.padding(vertical = 7.dp))
            }
        }
    }
}

/** Qué aplicaciones avisaron y cuántas veces. Nunca lo que dice el mensaje: esto lo ve cualquiera que tenga el celular en la mano. */
@Composable
private fun Notes(scene: Scene, apps: List<AppInfo>, modifier: Modifier) { if (Badges.counts.any { it.value > 0 }) Counts(apps, modifier.padding(top = 14.dp).frost(scene, CircleShape, skin.smoke).padding(horizontal = 14.dp, vertical = 9.dp)) }

@Composable
private fun Counts(apps: List<AppInfo>, modifier: Modifier) {
    val list = remember(apps, Badges.counts) { val by = apps.groupBy { it.badge }; Badges.counts.entries.filter { it.value > 0 }.mapNotNull { (p, n) -> by[p]?.firstOrNull()?.let { it to n } }.sortedByDescending { it.second }.take(5) }
    if (list.isEmpty()) return
    Row(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        list.forEach { (a, n) ->
            Row(Modifier.clearAndSetSemantics { contentDescription = "${a.label}: $n" }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { AppTile(a, 26.dp); Label(if (n > 99) "99+" else n.toString(), 15.sp, weight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun Round(scene: Scene, res: Int, name: String, on: Boolean?, onClick: () -> Unit) = Box(
    Modifier.semantics { contentDescription = name; if (on != null) stateDescription = if (on) "Encendida" else "Apagada" }
        .size(54.dp).frost(scene, CircleShape, if (on == true) Color(0xE6FFFFFF) else skin.smoke).clickable(null, null, onClick = onClick), Alignment.Center,
) { Icon(res, 26.dp, tint = if (on == true) Color.Black else Color.White) }
