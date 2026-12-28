package app.vidrio.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.vidrio.R
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.widget.FrameLayout
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import app.vidrio.data.Prefs
import app.vidrio.music.CoverVideo
import app.vidrio.music.MusicState
import app.vidrio.music.YouTube
import java.util.Locale
import kotlin.math.abs

/** El reproductor oficial de YouTube dentro de Vidrio. La página está en assets/youtube.html. */
@SuppressLint("SetJavaScriptEnabled")
internal class TubePlayer(context: Context, val id: String, startMs: Long) : MusicState.Inside {
    var ready by mutableStateOf(false); private set
    override var playing by mutableStateOf(false); private set
    override var durationMs by mutableLongStateOf(0L); private set
    private var at = startMs
    private var readAt = 0L
    private var moving = false
    private var closed = false

    val web = WebView(context).apply {
        // Sin esto Android le da a la página un alto de cero.
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.BLACK)
        settings.domStorageEnabled = true
        settings.javaScriptEnabled = true
        // Al llegar a la página el video sigue solo, sin otro toque.
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        webViewClient = object : WebViewClient() {
            /** Los enlaces del video se abren en YouTube, no aquí adentro. */
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.isForMainFrame) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, r.url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return r.isForMainFrame
            }
            /** Si a Android le falta memoria cierra el navegador interno; sin esto cerraría también el launcher. */
            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { broken(); return true }
        }
        addJavascriptInterface(Ears(), "V")
        val page = context.assets.open("youtube.html").bufferedReader().use { it.readText() }
            .replace("@ID@", this@TubePlayer.id).replace("@START@", "${startMs / 1000}").replace("@CC@", "${Prefs.captions}").replace("@LANG@", Locale.getDefault().language.ifEmpty { "es" })
        // YouTube exige saber quién muestra el video: sin este nombre lo rechaza.
        loadDataWithBaseURL("https://app.vidrio/", page, "text/html", "utf-8", null)
    }

    /** Su sitio en el launcher. El video sale de aquí a la ventana de afuera y vuelve, sin recargarse. */
    val holder = FrameLayout(context).apply { setBackgroundColor(Color.BLACK); addView(web) }
    fun move(to: ViewGroup) { (web.parent as? ViewGroup)?.removeView(web); to.addView(web, 0) }
    fun home() { if (!closed) move(holder) }

    /** Lo que avisa la página; llega fuera del hilo de la pantalla. */
    inner class Ears {
        @JavascriptInterface fun tick(state: Int, seconds: Double, total: Double) { web.post {
            if (closed) return@post
            at = (seconds * 1000).toLong(); readAt = SystemClock.elapsedRealtime(); moving = state == 1
            // 1 es sonando y 3 cargando. La duración se corrige unas décimas al empezar; basta la primera.
            playing = state == 1 || state == 3 && playing
            if (durationMs == 0L) durationMs = (total * 1000).toLong()
            web.keepScreenOn = playing
            if (playing) CoverVideo.status = CoverVideo.WATCHING
            ready = true
        } }
        @JavascriptInterface fun fail(code: Int) { web.post { if (!closed) { YouTube.failed += id to code; MusicState.wanted = false; CoverVideo.status = if (code == YouTube.NO_NETWORK) CoverVideo.OFFLINE else "YouTube no lo deja ver aquí" } } }
    }

    private fun broken() {
        if (closed) return
        playing = false; moving = false
        MusicState.wanted = false; CoverVideo.status = "El video se cerró por falta de memoria"
        // Al volver a entrar se intenta otra vez.
        YouTube.failed += id to YouTube.NO_NETWORK
    }
    private fun run(js: String) { if (!closed) web.evaluateJavascript(js, null) }
    override fun positionMs() = at + if (moving) SystemClock.elapsedRealtime() - readAt else 0
    override fun play() = run("go.play()")
    override fun pause() { at = positionMs(); moving = false; playing = false; run("go.pause()") }
    override fun seekTo(ms: Long) { at = ms; readAt = SystemClock.elapsedRealtime(); run("go.seek(${ms / 1000.0})") }
    fun captions(on: Boolean) = run("go.captions($on)")
    fun close() { closed = true; (web.parent as? ViewGroup)?.removeView(web); web.destroy() }
}

/** Dónde quedó cada video, para seguir ahí al volver: su segundo y el que tenía la aplicación de YouTube. */
private val spots = HashMap<String, Pair<Long, Long>>()

/**
 * El video en la página de música. Si la aplicación de YouTube está sonando, sigue desde el mismo segundo y a ella la pausa,
 * para que no suenen los dos. Solo arranca en la página ([active]) y sigue mientras deba oírse ([alive]).
 */
@Composable
private fun Tube(id: String, active: Boolean, alive: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val t = remember(id) {
        val app = MusicState.outsideMs()
        val spot = spots[id]
        val shared = MusicState.shared != null
        val start = if (MusicState.start > 0) MusicState.start else if (spot != null && (shared || !MusicState.outside && abs(spot.second - app) < 2000)) spot.first else if (shared) 0 else app
        MusicState.start = 0
        // Un celular sin el navegador interno de Android no puede mostrarlo.
        runCatching { TubePlayer(context, id, start) }.getOrNull()
    }
    if (t == null) { LaunchedEffect(id) { YouTube.failed += id to 0; MusicState.wanted = false }; return }
    DisposableEffect(t) { TubeSpot.player = t; onDispose {
        TubeOut.drop(t); if (TubeSpot.player === t) TubeSpot.player = null
        if (t.ready) spots[id] = t.positionMs() to MusicState.outsideMs()
        if (MusicState.inside === t) MusicState.inside = null
        t.close()
    } }
    val outside = MusicState.outside && MusicState.shared == null
    // Los controles pasan al video cuando ya puede responder; si la aplicación suena, cuando el video arranca de verdad.
    LaunchedEffect(t.ready, t.playing, outside) { if (t.ready && (t.playing || !outside)) MusicState.inside = t }
    LaunchedEffect(t.ready, outside, active) { if (t.ready && outside && active && !t.playing) { MusicState.outsideMs().let { if (abs(it - t.positionMs()) > 1500) t.seekTo(it) }; t.play() } }
    // La aplicación de YouTube se pausa sola al salir de ella: el video sigue aquí sin tocar nada.
    LaunchedEffect(t.ready, active) { if (t.ready && active && !outside && MusicState.shared == null && MusicState.leftPlaying()) t.play() }
    LaunchedEffect(t.playing, MusicState.outside) { if (t.playing && MusicState.outside) MusicState.pauseOutside() }
    LaunchedEffect(t.ready, active, MusicState.wanted) { if (t.ready && active && MusicState.wanted) { MusicState.wanted = false; t.play() } }
    LaunchedEffect(t.ready, Prefs.captions) { if (t.ready) t.captions(Prefs.captions) }
    LaunchedEffect(alive) { if (!alive) t.pause() }
    AndroidView({ t.holder }, modifier)
}

/** Dónde va el video en la página de música, en píxeles desde arriba. */
internal object TubeSpot {
    var top by mutableStateOf<() -> Float>({ 0f })
    var player: TubePlayer? = null
    /** Queda a la vista, en pequeño, fuera de la página de música. */
    var mini by mutableStateOf(false)
}

/**
 * El video por encima de las páginas. En la de música ocupa su sitio; al deslizar hacia el inicio se encoge con el dedo
 * hasta una ventana pequeña que se puede arrastrar. No cambia de medida, solo se escala: así no se corta ni se recarga.
 */
@Composable
internal fun TubeWindow(id: String, scene: Scene, pager: PagerState, onPage: Boolean, resumed: Boolean, free: Boolean, top: Dp, bottom: Dp, onOpen: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val wide = with(density) { maxWidth.toPx() }
    val tall = with(density) { maxHeight.toPx() }
    val small = with(density) { 208.dp.toPx() }.coerceAtMost(wide * .6f)
    val edge = with(density) { 10.dp.toPx() }
    val low = with(density) { top.toPx() }
    val high = (tall - with(density) { bottom.toPx() } - small * 9 / 16).coerceAtLeast(low)
    var x by rememberSaveable { mutableFloatStateOf(-1f) }
    var y by rememberSaveable { mutableFloatStateOf(0f) }
    val right = wide - small - edge
    fun left() = if (x < 0) right else x.coerceIn(edge, right)
    fun up() = y.coerceIn(low, high)

    // Sale si venía sonando; en pausa se queda hasta que la cierren o vuelvan a la página.
    val playing = MusicState.inside?.playing == true
    LaunchedEffect(playing, onPage) { if (playing) TubeSpot.mini = true else if (onPage) TubeSpot.mini = false }
    DisposableEffect(Unit) { onDispose { TubeSpot.mini = false } }
    val floats = TubeSpot.mini && Prefs.tubeMini
    val far = { scene.raw().coerceIn(0f, 1f) }

    Box(
        Modifier.fillMaxWidth().height(maxWidth * 9 / 16).graphicsLayer {
            val f = far()
            transformOrigin = TransformOrigin(0f, 0f)
            if (floats) {
                val s = 1f + (small / wide - 1f) * f
                scaleX = s; scaleY = s
                translationX = left() * f
                translationY = TubeSpot.top().let { it + (up() - it) * f }
                // La esquina se mide antes de encoger.
                shape = RoundedCornerShape(16.dp * f / s); clip = true
            } else { translationX = -f * size.width * 1.02f; translationY = TubeSpot.top() }
        // Deslizar sobre el video cambia de página, como en el resto.
        }.scrollable(pager, Orientation.Horizontal, enabled = free, reverseDirection = true, flingBehavior = PagerDefaults.flingBehavior(pager)),
    ) { Tube(id, resumed && onPage, (resumed || Prefs.tubeOut) && (onPage || floats), Modifier.fillMaxSize()) }

    if (floats && !onPage) Box(
        Modifier.graphicsLayer { translationX = left(); translationY = up(); alpha = ((far() - .8f) * 5f).coerceIn(0f, 1f) }
            .size(with(density) { small.toDp() }, with(density) { (small * 9 / 16).toDp() }).clip(RoundedCornerShape(16.dp))
            .semantics { contentDescription = "Video. Toca para agrandarlo" }
            .pointerInput(right, high) { detectDragGestures { c, d -> c.consume(); x = (left() + d.x).coerceIn(edge, right); y = (up() + d.y).coerceIn(low, high) } }
            .clickable(null, null, onClick = onOpen),
    ) {
        MiniButton(if (playing) R.drawable.u_pause else R.drawable.u_play, if (playing) "Pausar el video" else "Seguir el video", Modifier.align(Alignment.BottomStart)) { MusicState.playPause() }
        MiniButton(R.drawable.u_close, "Cerrar el video", Modifier.align(Alignment.TopEnd)) { MusicState.inside?.pause(); TubeSpot.mini = false }
    }
}

@Composable
private fun MiniButton(icon: Int, name: String, modifier: Modifier, onClick: () -> Unit) =
    Box(modifier.size(Touch).semantics { contentDescription = name }.clickable(null, null, onClick = onClick), Alignment.Center) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(0x99000000)), Alignment.Center) { Icon(icon, 15.dp) }
    }
