package app.vidrio.ui

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import app.vidrio.music.LyricLine
import app.vidrio.data.PlayerStyle
import androidx.compose.foundation.border
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.Prefs
import app.vidrio.music.MusicState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicPage(
    scene: Scene, lyrics: List<LyricLine>, video: String?, tube: String?, active: Boolean, clean: Boolean, top: Dp, bottom: Dp, height: Dp,
    onClean: () -> Unit, onPlayers: () -> Unit, onEq: () -> Unit, onPickEq: () -> Unit, onAccess: () -> Unit, onOpenPlayer: () -> Unit, onStyle: () -> Unit,
) {
    val context = LocalContext.current
    val hidden by animateFloatAsState(if (clean) 1f else 0f, Motion.move(if (clean) Motion.QUICK else Motion.FAST), label = "limpio")
    val title = MusicState.title
    if ((!MusicState.hasAccess && MusicState.shared == null) || title == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = 36.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Label(if (MusicState.hasAccess) "No hay nada sonando" else "Conecta tu música", 28.sp, weight = FontWeight.Bold, align = TextAlign.Center, spacing = -.02f, lines = 2, lineHeight = 34.sp)
            Label(
                if (MusicState.hasAccess) "Pon una canción en cualquier reproductor y aparece aquí."
                else "Android pide un permiso de notificaciones para ver y controlar tus reproductores. Aquí no se lee ningún mensaje.",
                16.sp, Modifier.padding(top = 10.dp, bottom = 22.dp), FontWeight.Normal, Color(0xD9FFFFFF), TextAlign.Center, lines = 5, lineHeight = 22.sp,
            )
            Box(
                Modifier.height(48.dp).clip(CircleShape).background(Color.White).clickable(onClick = if (MusicState.hasAccess) onOpenPlayer else onAccess).padding(horizontal = 26.dp),
                contentAlignment = Alignment.Center,
            ) { Label(if (MusicState.hasAccess) "Abrir mi reproductor" else "Dar permiso", 16.sp, color = Color.Black, weight = FontWeight.SemiBold) }
        }
        return
    }

    // Un video de YouTube necesita su propio sitio, a lo ancho; los demás diseños no lo tienen.
    if (Prefs.player == PlayerStyle.BitChord || Prefs.player == PlayerStyle.Card || MusicState.tube != null) {
        BitChordPage(scene, lyrics, video, tube, active, clean, top, bottom, onClean, onPlayers, onEq, onOpenPlayer, onStyle)
        return
    }

    var now by remember { mutableLongStateOf(MusicState.positionMs()) }
    LaunchedEffect(active, MusicState.playing, title) {
        do { now = MusicState.positionMs(); delay(250) } while (active && MusicState.playing)
    }
    LaunchedEffect(active) { if (active) MusicState.readVolume(context) }
    val total = MusicState.durationMs
    var way by remember { mutableIntStateOf(1) }
    val toggle by rememberUpdatedState(onClean)
    val hold by rememberUpdatedState(onStyle)

    Box(Modifier.fillMaxSize()
        // Sin declararlo botón: si no, un lector de pantalla vería toda la página como uno solo.
        .pointerInput(Unit) { detectTapGestures(onLongPress = { hold() }) { toggle() } }) {
        val fade = Modifier.graphicsLayer { alpha = 1f - hidden; translationY = 22.dp.toPx() * hidden }
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = top + 3.dp).graphicsLayer { alpha = 1f - hidden }.clickable(null, null, enabled = !clean, onClick = onPlayers).padding(horizontal = 18.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(Dim))
            Row(Modifier.padding(top = 7.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                Label("Sonando en ${MusicState.current?.label.orEmpty()}", 13.sp)
                Box(Modifier.size(9.dp, 5.dp).drawBehind {
                    val w = 1.6.dp.toPx()
                    drawLine(Color.White, Offset(0f, 0f), Offset(size.width / 2, size.height), w, StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width, 0f), Offset(size.width / 2, size.height), w, StrokeCap.Round)
                })
            }
        }
        var low by remember { mutableIntStateOf(0) }
        val room = with(LocalDensity.current) { low.toDp() }
        if (Prefs.player != PlayerStyle.Full) Box(
            // Con los controles ocultos, el centro crece y ocupa su lugar.
            Modifier.fillMaxSize().padding(top = top + 62.dp, bottom = bottom + 22.dp + (room + 14.dp) * (1f - hidden)).padding(horizontal = 32.dp), Alignment.Center,
        ) { Stage(scene, lyrics, video, active, way) }
        // Con los controles ocultos no se dibujan: así un toque invisible no cambia la canción.
        if (hidden < .99f) Column(Modifier.align(Alignment.BottomCenter).then(fade).padding(start = 32.dp, end = 32.dp, bottom = bottom + 22.dp).onSizeChanged { low = it.height }) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable(null, null, onClickLabel = "Abrir el reproductor", onClick = onOpenPlayer)) {
                    // Entra desde el lado hacia donde se cambió la canción.
                    Swap(title to MusicState.artist.orEmpty(), dx = 12 * way, align = Alignment.CenterStart, base = Motion.MEDIUM) { (t, a) ->
                        Column(Modifier.fillMaxWidth()) {
                            Label(t, 20.sp, weight = FontWeight.SemiBold, spacing = -.012f, lineHeight = 25.sp)
                            Label(a, 20.sp, weight = FontWeight.Normal, color = Dim, spacing = -.012f, lineHeight = 25.sp)
                        }
                    }
                }
                MusicState.liked?.let { on -> Round(if (on) R.drawable.u_favon else R.drawable.u_fav, "Favorita", 38.dp, 21.dp, MusicState::toggleLike, burst = on) }
                if (Prefs.eq != Prefs.EQ_HIDDEN) Round(R.drawable.u_eq, "Abrir el ecualizador", 38.dp, 21.dp, onEq, onPickEq)
            }
            Bar({ if (total > 0) now / total.toFloat() else 0f }, "Avance", Modifier.padding(top = (height * .015f).coerceIn(4.dp, 16.dp)).fillMaxWidth(), MusicState.canSeek && total > 0, look = Prefs.bar, moving = active && MusicState.playing,
                onDone = { val t = (it * total).toLong(); now = t; MusicState.seekTo(t) }) { now = (it * total).toLong() }
            Row(Modifier.fillMaxWidth().offset(y = (-6).dp), Arrangement.SpaceBetween) {
                Label(clock(now), 12.sp, color = Dim)
                if (total > 0) Label("-" + clock(total - now), 12.sp, color = Dim)
            }
            Row(Modifier.fillMaxWidth().padding(top = (height * .020f).coerceIn(2.dp, 22.dp), bottom = (height * .018f).coerceIn(2.dp, 20.dp)), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Round(R.drawable.u_prev, "Anterior", 76.dp, 44.dp, { way = -1; MusicState.previous() }, bare = true, nudge = -1)
                Round(if (MusicState.playing) R.drawable.u_pause else R.drawable.u_play, if (MusicState.playing) "Pausa" else "Reproducir", 92.dp, 52.dp, MusicState::playPause, bare = true)
                Round(R.drawable.u_next, "Siguiente", 76.dp, 44.dp, { way = 1; MusicState.next() }, bare = true, nudge = 1)
            }
            if (Prefs.volumeBar) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Icon(R.drawable.u_vol0, 20.dp, tint = Dim)
                Bar({ MusicState.volume }, "Volumen", Modifier.weight(1f)) { MusicState.changeVolume(context, it) }
                Icon(R.drawable.u_vol1, 20.dp, tint = Dim)
            }
        }
    }
}

/** Lo que va en el centro: la carátula enmarcada, el disco o la letra. */
@Composable
private fun Stage(scene: Scene, lyrics: List<LyricLine>, video: String?, active: Boolean, way: Int) {
    val art = MusicState.art
    // Al pausar se aleja y al sonar vuelve, para que se note de un vistazo.
    val near by animateFloatAsState(if (MusicState.playing) 1f else .86f, if (Motion.off) snap() else spring(.62f, 260f), label = "cerca")
    when (Prefs.player) {
        PlayerStyle.Lyrics ->
            if (lyrics.isNotEmpty()) BoxWithConstraints(Modifier.fillMaxSize()) { LyricsView(lyrics, active, big = true, lead = maxHeight * .26f) }
            else Label("Esta canción no tiene letra", 20.sp, color = Dim, weight = FontWeight.SemiBold)
        PlayerStyle.Disc -> {
            val spin = rememberSpin(active && MusicState.playing)
            Swap(art, dx = 26 * way, scale = .9f, base = Motion.SLOW) { a ->
                Box(Modifier.fillMaxWidth().aspectRatio(1f, matchHeightConstraintsFirst = false).graphicsLayer { scaleX = near; scaleY = near }.shadow(30.dp, CircleShape).clip(CircleShape).background(Color(0xFF1B1B1D)), Alignment.Center) {
                    if (a != null) Image(a, null, Modifier.fillMaxSize().graphicsLayer { rotationZ = spin() }, contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
                    // Centro de disco compacto: aro transparente y agujero.
                    Box(Modifier.fillMaxSize(.26f).clip(CircleShape).background(Color(0x66FFFFFF)).border(.8.dp, Color(0x80FFFFFF), CircleShape), Alignment.Center) {
                        Box(Modifier.fillMaxSize(.46f).clip(CircleShape).background(Color(0xFF0C0C0E)))
                    }
                }
            }
        }
        else -> {
            val shape = RoundedCornerShape(24.dp)
            Box(Modifier.fillMaxWidth().aspectRatio(1f, matchHeightConstraintsFirst = false).graphicsLayer { scaleX = near; scaleY = near }) {
                Swap(art, dx = 26 * way, scale = .92f, base = Motion.SLOW) { a ->
                    Box(Modifier.fillMaxSize().shadow(28.dp, shape).clip(shape).background(Color(0xFF1B1B1D))) { if (a != null) Image(a, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High) }
                }
                if (video != null) {
                    var shown by remember(video) { mutableStateOf(false) }
                    val seen by animateFloatAsState(if (shown) 1f else 0f, Motion.swap(Motion.SLOW), label = "video")
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = seen }.clip(shape)) { LoopVideo(video, active && MusicState.playing) { shown = true } }
                }
            }
        }
    }
}

private fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Round(icon: Int, name: String, size: Dp, iconSize: Dp, onClick: () -> Unit, onLong: (() -> Unit)? = null, bare: Boolean = false, nudge: Int = 0, burst: Boolean = false) {
    val scope = rememberCoroutineScope()
    val push = remember { Animatable(0f) }
    val ring = remember { Animatable(1f) }
    var was by remember { mutableStateOf(burst) }
    // Un anillo de luz al marcar favorita, nunca al quitarla.
    LaunchedEffect(burst) { if (burst && !was && !Motion.off) { ring.snapTo(0f); ring.animateTo(1f, Motion.move(Motion.VERY_SLOW)) }; was = burst }
    val source = remember { MutableInteractionSource() }
    val press = pressAmount(source)
    // Los controles grandes van sueltos; los pequeños, sobre un círculo suave.
    val back = Modifier.graphicsLayer { val s = 1f - press.value * .14f * Motion.amount.coerceAtMost(1.6f); scaleX = s; scaleY = s }.then(if (bare) Modifier else Modifier.clip(CircleShape).background(Frosted).border(.8.dp, Line, CircleShape))
    Box(
        Modifier.size(maxOf(size, Touch)).semantics { contentDescription = name }.combinedClickable(source, null, onLongClick = onLong, onClick = {
            onClick()
            if (nudge != 0 && !Motion.off) scope.launch { push.animateTo(1f, Motion.move(Motion.QUICK)); push.animateTo(0f, Motion.release()) }
        }),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size).drawBehind {
            val r = ring.value
            if (r < 1f) drawCircle(Color.White.copy((1f - r) * .8f), this.size.minDimension / 2 * (1f + r * 1.1f * Motion.amount), style = Stroke(3.dp.toPx() * (1f - r)))
        }.then(back), contentAlignment = Alignment.Center) { Box(Modifier.graphicsLayer { translationX = nudge * 8.dp.toPx() * push.value * Motion.amount }) { Swap(icon, scale = .5f) { Icon(it, iconSize) } } }
    }
}
