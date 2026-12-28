package app.vidrio.ui

import kotlinx.coroutines.delay
import com.music.bitchord.ui.player.MESH_REFRESH_MS
import com.music.bitchord.ui.player.artworkMeshOf
import com.music.bitchord.ui.player.ArtworkMesh
import app.vidrio.data.PlayerStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.animation.Crossfade
import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.vidrio.data.Prefs
import app.vidrio.music.CoverVideo
import app.vidrio.music.MusicState
import java.io.File
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fondo de la música: el video si existe, si no la carátula. Sin ninguno de los dos se ve el fondo de pantalla. */
@Composable
fun CoverStage(scene: Scene, art: ImageBitmap?, video: String?, moving: Boolean, clean: () -> Float) {
    var videoShown by remember(video) { mutableStateOf(false) }
    val veil by produceState<Bitmap?>(null, art, videoShown) {
        value = art?.let { a -> withContext(Dispatchers.Default) { runCatching { Wallpaper.veil(a.asAndroidBitmap().software(), videoShown) }.getOrNull() } }
    }
    DisposableEffect(veil) { scene.glow = art?.let { a -> veil?.let { runCatching { Wallpaper.melt(a.asAndroidBitmap().software()).asImageBitmap() }.getOrNull() } }; onDispose { scene.glow = null } }
    val gone by animateFloatAsState(if (videoShown) 1f else 0f, Motion.swap(Motion.SLOW), label = "video")
    // Al pausar, la imagen se acerca un poco; al sonar respira despacio.
    val beat by animateFloatAsState(if (moving || !MusicState.playing) (if (MusicState.playing) 0f else 1f) else 0f, Motion.move(Motion.SLOW), label = "pausa")
    if (moving && !videoShown && Prefs.livingCover && !Motion.off) LaunchedEffect(Unit) {
        val start = scene.coverZoom
        val from = withFrameMillis { it }
        while (true) withFrameMillis { t ->
            val x = (t - from) / 9000f * Prefs.moves.speed
            scene.coverZoom = (.5f - .5f * cos(x * PI.toFloat() + acos(1f - 2f * start.coerceIn(0f, 1f))))
        }
    }
    // Con la carátula enmarcada, el disco o la letra, el fondo son sus colores; el video va adentro o queda tenue.
    if (Prefs.player != PlayerStyle.Full) {
        Box(Modifier.fillMaxSize().clipToBounds().background(Color(0xFF101012))) {
            Crossfade(scene.glow, animationSpec = Motion.swap(Motion.VERY_SLOW), label = "colores") { g ->
                if (g != null) Image(g, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
            }
            if (Prefs.player == PlayerStyle.Lyrics && video != null) Box(Modifier.fillMaxSize().graphicsLayer { alpha = gone }) { LoopVideo(video, moving) { videoShown = true } }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(if (Prefs.player == PlayerStyle.Lyrics) .5f else .34f)))
        }
        return
    }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        if (video != null) LoopVideo(video, moving) { videoShown = true }
        if (art != null) AnimatedContent(
            art, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - gone },
            transitionSpec = { (fadeIn(Motion.swap(Motion.SLOW)) + scaleIn(Motion.move(Motion.SLOW), 1f + .08f * Motion.amount)) togetherWith fadeOut(Motion.swap(Motion.SLOW)) }, label = "carátula",
        ) { a ->
            Box(Modifier.fillMaxSize()) {
                Image(
                    a, null, Modifier.fillMaxWidth().fillMaxHeight(if (video != null) 1f else .7f).clipToBounds().graphicsLayer {
                        val s = 1f + (.09f * scene.coverZoom + .03f * beat) * Motion.amount
                        scaleX = s; scaleY = s
                    }, BiasAlignment(0f, -.4f), ContentScale.Crop, filterQuality = FilterQuality.Medium,
                )
            }
        }
        veil?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = if (videoShown) 1f - clean() else 1f }, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
        }
    }
}

/** Un cuadro casi negro suele ser el de antes de que el video empiece. */
private fun dark(b: Bitmap): Boolean = (0 until 64 step 8).all { i -> (0 until 64 step 8).all { j -> b.getPixel(i, j).let { (it shr 16 and 255) + (it shr 8 and 255) + (it and 255) } < 36 } }

/** Las carátulas pueden venir en memoria de la tarjeta gráfica, donde no se pueden leer los colores. */
fun Bitmap.software(): Bitmap = if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this

@OptIn(UnstableApi::class)
@Composable
fun LoopVideo(url: String, playing: Boolean, onFrame: ((ArtworkMesh?) -> Unit)? = null, onShown: () -> Unit) {
    val context = LocalContext.current
    var aspect by remember(url) { mutableFloatStateOf(0.75f) }
    val player = remember(url) {
        val source = DefaultMediaSourceFactory(VideoCache.source(context)).createMediaSource(MediaItem.fromUri(url))
        ExoPlayer.Builder(context).build().apply {
            // Mudo y sin pedir el audio: nunca interrumpe al reproductor de verdad.
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).setMaxVideoSize(1080, 1440)
                // Sin esto arranca con la versión más liviana, que se ve borrosa, y como el video es corto se queda en ella.
                .setForceHighestSupportedBitrate(true).build()
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaSource(source)
            prepare()
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onVideoSizeChanged(v: VideoSize) { if (v.width > 0 && v.height > 0) aspect = v.width.toFloat() / v.height }
            override fun onRenderedFirstFrame() { CoverVideo.status = CoverVideo.WATCHING; onShown() }
            override fun onPlayerError(e: PlaybackException) { CoverVideo.status = "No se pudo reproducir (${e.errorCodeName})" }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    LaunchedEffect(player, playing) { player.playWhenReady = playing }
    val picture = remember(url) { arrayOfNulls<TextureView>(1) }
    // Los colores del fondo siguen al video, mirando un cuadro muy pequeño cada tres segundos.
    if (onFrame != null) LaunchedEffect(player, playing) {
        while (playing) {
            delay(MESH_REFRESH_MS)
            val frame = picture[0]?.takeIf { it.isAvailable }?.getBitmap(64, 64) ?: continue
            onFrame(withContext(Dispatchers.Default) { if (dark(frame)) null else artworkMeshOf(frame.asImageBitmap(), url.hashCode()) })
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val wide = aspect > maxWidth / maxHeight
        AndroidView(
            factory = { c ->
                TextureView(c).apply {
                    picture[0] = this
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var surface: Surface? = null
                        override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) { surface = Surface(t).also(player::setVideoSurface) }
                        override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureUpdated(t: SurfaceTexture) = Unit
                        override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean {
                            player.clearVideoSurface()
                            surface?.release(); surface = null
                            return true
                        }
                    }
                }
            },
            modifier = Modifier.requiredSize(if (wide) maxHeight * aspect else maxWidth, if (wide) maxHeight else maxWidth / aspect),
        )
    }
}

@OptIn(UnstableApi::class)
private object VideoCache {
    private const val MAX_BYTES = 150L * 1024 * 1024
    private var cache: SimpleCache? = null

    /** Guarda el video en el celular para que cada vuelta no gaste internet. */
    @Synchronized
    fun source(context: Context): CacheDataSource.Factory {
        val app = context.applicationContext
        val c = cache ?: SimpleCache(File(app.cacheDir, "covers"), LeastRecentlyUsedCacheEvictor(MAX_BYTES), StandaloneDatabaseProvider(app)).also { cache = it }
        return CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(DefaultHttpDataSource.Factory()).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
}
