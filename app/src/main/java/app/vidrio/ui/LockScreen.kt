package app.vidrio.ui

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
import app.vidrio.data.Prefs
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
class LockActions(val unlock: () -> Unit, val camera: () -> Unit, val torch: () -> Unit, val access: () -> Unit)

/**
 * Va encima de la seguridad de Android, no en su lugar: la huella y la clave las sigue pidiendo el celular.
 * [back] sube cuando la persona canceló la clave, para que todo vuelva a su puesto. [torch] es nulo si no hay linterna.
 */
@Composable
fun LockScreen(scene: Scene, apps: List<AppInfo>, active: Boolean, back: Int, torch: Boolean?, act: LockActions, sampleLyrics: List<LyricLine>? = null) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val up = remember { Animatable(0f) }
    LaunchedEffect(back) { up.animateTo(0f, Motion.move(Motion.FAST)) }
    LaunchedEffect(scene.size, Prefs.wallpaper, skin.melts) {
        if (scene.size.width > 0) scene.walls = withContext(Dispatchers.Default) { Wallpaper.load(context, scene.size.width, scene.size.height, density.density, skin.melts) }
    }
    val title = MusicState.title
    val artist = MusicState.artist
    val lyrics by produceState(sampleLyrics.orEmpty(), title, artist, MusicState.durationMs, Prefs.lockMusic) {
        if (sampleLyrics != null) return@produceState
        value = emptyList()
        if (Prefs.lockMusic && title != null && artist != null) value = Lyrics.find(context, title, artist, MusicState.durationMs)
    }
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
            Image(w.soft.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = (-up.value / (size.height * .35f)).coerceIn(0f, 1f) }, contentScale = ContentScale.FillBounds)
        }
        // La hora se lee sobre cualquier foto.
        Box(Modifier.fillMaxWidth().height(320.dp).background(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent))))
        Column(
            Modifier.fillMaxSize().graphicsLayer { translationY = up.value; alpha = 1f - (-up.value / (size.height * .35f)).coerceIn(0f, 1f) }.padding(start = 20.dp, end = 20.dp, top = top + 44.dp, bottom = bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LockClock(active)
            if (Prefs.lockNotes) Notes(scene, apps)
            Spacer(Modifier.weight(1f))
            if (Prefs.lockMusic && MusicState.hasAccess && title != null)
                MusicCard(scene, lyrics, active, Modifier.fillMaxWidth().height(if (lyrics.isEmpty()) 170.dp else 250.dp).padding(bottom = 18.dp), { open() }, {}, act.access)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val tools = Prefs.lockTools
                if (tools && torch != null) Round(scene, R.drawable.u_torch, "Linterna", torch, act.torch) else Spacer(Modifier.size(54.dp))
                Box(Modifier.weight(1f).height(Touch).clickable(null, null, onClickLabel = "Desbloquear") { open() }, Alignment.Center) { Label("Desliza hacia arriba", 15.sp, shadow = true) }
                if (tools) Round(scene, R.drawable.g_cam, "Cámara", null, act.camera) else Spacer(Modifier.size(54.dp))
            }
        }
    }
}

@Composable
private fun LockClock(active: Boolean) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(active) { while (true) { now = LocalDateTime.now(); delay(60_000L - System.currentTimeMillis() % 60_000L + 20) } }
    LaunchedEffect(Prefs.city, now.hour, now.minute / 30) { Weather.refresh(Prefs.city) }
    val spanish = remember { Locale.forLanguageTag("es") }
    val sky = Weather.now?.takeIf { Prefs.city.isNotEmpty() }
    Label(now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", spanish)).replaceFirstChar(Char::uppercase) + if (sky != null) "  ${sky.degrees}°" else "", 20.sp, shadow = true)
    val time = now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm"))
    val style = TextStyle(Color.White, 104.sp, FontWeight.SemiBold, shadow = Shadow(Color(0x4D000000), blurRadius = 18f), letterSpacing = (-.04).em, lineHeight = 108.sp, fontFeatureSettings = "tnum")
    Row(Modifier.clearAndSetSemantics { contentDescription = time }) {
        time.forEachIndexed { i, c -> androidx.compose.runtime.key(time.length - i) { Swap(c, dy = 14, base = Motion.VERY_SLOW) { BasicText(it.toString(), style = style, maxLines = 1, softWrap = false) } } }
    }
}

/** Qué aplicaciones avisaron y cuántas veces. Nunca lo que dice el mensaje: esto lo ve cualquiera que tenga el celular en la mano. */
@Composable
private fun Notes(scene: Scene, apps: List<AppInfo>) {
    val list = remember(apps, Badges.counts) { val by = apps.groupBy { it.component.packageName }; Badges.counts.entries.filter { it.value > 0 }.mapNotNull { (p, n) -> by[p]?.firstOrNull()?.let { it to n } }.sortedByDescending { it.second }.take(5) }
    if (list.isEmpty()) return
    Row(Modifier.padding(top = 14.dp).frost(scene, CircleShape, skin.smoke).padding(horizontal = 14.dp, vertical = 9.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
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
