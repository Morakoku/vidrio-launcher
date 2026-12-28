// Adaptado de NowPlayingScreen.kt y MiniPlayer.kt de BitChord (https://github.com/TeamBitChord/BitChord), licencia GPL-3.0.
package app.vidrio.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.PlayerStyle
import app.vidrio.data.Prefs
import app.vidrio.music.LyricLine
import app.vidrio.music.MusicState
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.components.ART_CORNER
import com.music.bitchord.ui.components.GLYPH_SIZE
import com.music.bitchord.ui.components.MiniPlayerNextGlyph
import com.music.bitchord.ui.components.MiniPlayerPull
import com.music.bitchord.ui.components.ROW_PADDING_HORIZONTAL
import com.music.bitchord.ui.components.ROW_PADDING_VERTICAL
import com.music.bitchord.ui.components.TRANSPORT_GAP
import com.music.bitchord.ui.components.miniPlayerGestures
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.player.ART_BOX_TOP_PAD
import com.music.bitchord.ui.player.ART_TITLE_GAP
import com.music.bitchord.ui.player.ArtworkMesh
import com.music.bitchord.ui.player.ArtworkMeshBackdrop
import com.music.bitchord.ui.player.ArtworkScaleEasing
import com.music.bitchord.ui.player.BottomGlyph
import com.music.bitchord.ui.player.CONTROL_GAP_SPREAD_MAX
import com.music.bitchord.ui.player.CircleGlyph
import com.music.bitchord.ui.player.CurrentLyricStrip
import com.music.bitchord.ui.player.FullArtworkBlurBackdrop
import com.music.bitchord.ui.player.HEADER_HEIGHT
import com.music.bitchord.ui.player.HERO_FADE_FRACTION
import com.music.bitchord.ui.player.LYRICS_CONTROLS_IDLE_MS
import com.music.bitchord.ui.player.LocalChromeSoftened
import com.music.bitchord.ui.player.LocalPlayerChrome
import com.music.bitchord.ui.player.LyricsPanel
import com.music.bitchord.ui.player.MARQUEE_ARTIST_STAGGER_MS
import com.music.bitchord.ui.player.MESH_REFRESH_MS
import com.music.bitchord.ui.player.MarqueeText
import com.music.bitchord.ui.player.PLAYER_GUTTER
import com.music.bitchord.ui.player.PORTRAIT_COVER_HEIGHT_RATIO
import com.music.bitchord.ui.player.PlaybackOriginCaption
import com.music.bitchord.ui.player.PlayerPlayPauseGlyph
import com.music.bitchord.ui.player.PlayerScrubber
import com.music.bitchord.ui.player.PortraitClipScrim
import com.music.bitchord.ui.player.THUMB_SIZE
import com.music.bitchord.ui.player.TransportRow
import com.music.bitchord.ui.player.VolumeRow
import com.music.bitchord.ui.player.additiveChrome
import com.music.bitchord.ui.player.artworkBottomFade
import com.music.bitchord.ui.player.artworkMeshOf
import com.music.bitchord.ui.player.blurredArtwork
import com.music.bitchord.ui.player.chromeWhite
import com.music.bitchord.ui.player.rememberLyricPlayhead
import com.music.bitchord.ui.player.rememberPlayerPlayPauseMotion
import com.music.bitchord.ui.player.rememberPlayerSkipMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Colores y letras de BitChord, con la letra del celular en vez de la de Apple, que no se puede repartir. */
@Composable
fun BitChordTheme(lyrics: Float = 1f, content: @Composable () -> Unit) = MaterialTheme(
    darkColorScheme(
        primary = Color.White, onPrimary = Color.Black, background = Color.Black, onBackground = Color.White, surface = Color(0xFF0D0D0F), onSurface = Color.White,
        surfaceVariant = Color(0xFF1C1C1E), onSurfaceVariant = Color(0xFF8E8E93), outline = Color(0xFF2C2C2E),
    ),
    typography = Typography(
        headlineLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 30.sp * lyrics, letterSpacing = (-0.4).sp),
        headlineMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 22.sp * lyrics, letterSpacing = (-0.25).sp),
        titleLarge = TextStyle(fontWeight = FontWeight.W600, fontSize = 20.sp, letterSpacing = (-0.2).sp),
        titleMedium = TextStyle(fontWeight = FontWeight.W500, fontSize = 16.sp, letterSpacing = 0.05.sp),
        bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, letterSpacing = 0.2.sp),
        bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, letterSpacing = 0.3.sp),
        labelMedium = TextStyle(fontWeight = FontWeight.W500, fontSize = 12.sp, letterSpacing = 0.25.sp),
        labelSmall = TextStyle(fontWeight = FontWeight.W500, fontSize = 11.sp, letterSpacing = 0.3.sp),
    ),
    content = content,
)

/** La posición del reproductor de afuera, con la hora en que se leyó: así la letra corre sola entre una lectura y otra. */
@Composable
fun rememberPosition(active: Boolean): PlaybackPosition {
    val p = remember { PlaybackPosition() }
    LaunchedEffect(active, MusicState.playing, MusicState.title) {
        do {
            val now = MusicState.positionMs()
            val at = System.nanoTime()
            val expected = p.positionMs + if (p.isPlaying == true) (at - p.sampledAtNanos) / 1_000_000 else 0
            // Un salto que no se hizo desde aquí: adelantaron la canción en su propia aplicación.
            if (abs(now - expected) > 1200) p.seeks++
            p.report(now, at, MusicState.playing)
            delay(500)
        } while (active && MusicState.playing)
    }
    return p
}

private fun PlaybackPosition.jump(ms: Long) { seeks++; report(ms, isPlaying = MusicState.playing); MusicState.seekTo(ms) }

private class Backdrop(val mesh: ArtworkMesh?, val blur: ImageBitmap)

/** Página de música de BitChord: carátula a lo ancho que se funde con sus colores, controles, y la letra al tocar las comillas. */
@Composable
fun BitChordPage(
    scene: Scene, lyrics: List<LyricLine>, video: String?, tube: String?, active: Boolean, clean: Boolean, top: Dp, bottom: Dp,
    onClean: () -> Unit, onPlayers: () -> Unit, onEq: () -> Unit, onOpenPlayer: () -> Unit, onStyle: () -> Unit,
) = BitChordTheme(Prefs.lyricSize) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val art = MusicState.art
    val title = MusicState.title.orEmpty()
    val track = title + MusicState.artist.orEmpty()
    val position = rememberPosition(active)
    val playhead = rememberLyricPlayhead(position)
    val card = Prefs.player == PlayerStyle.Card
    LaunchedEffect(active) { if (active) MusicState.readVolume(context) }

    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    var controlsOpen by remember { mutableStateOf(true) }
    var touches by remember { mutableIntStateOf(0) }
    LaunchedEffect(lyricsOpen) { controlsOpen = true }
    // Con la letra abierta y sin tocar nada, los controles se apartan y le dejan el espacio.
    LaunchedEffect(lyricsOpen, controlsOpen, touches, MusicState.playing) { if (lyricsOpen && controlsOpen && lyrics.isNotEmpty() && MusicState.playing) { delay(LYRICS_CONTROLS_IDLE_MS); controlsOpen = false } }
    BackHandler(active && lyricsOpen) { lyricsOpen = false }
    val collapse = animateFloatAsState(if (lyricsOpen) 1f else 0f, if (Motion.off) snap() else tween(500, easing = ArtworkScaleEasing), label = "artworkCollapse")
    val p = { collapse.value }
    val hidden = animateFloatAsState(if (clean || lyricsOpen && !controlsOpen) 1f else 0f, if (Motion.off) snap() else tween(360, easing = FastOutSlowInEasing), label = "controls")

    // Colores del fondo: salen de la carátula y, si hay video, de lo que se va viendo.
    val still by produceState<Backdrop?>(null, art) {
        value = art?.let { a -> withContext(Dispatchers.Default) { runCatching {
            val soft = a.asAndroidBitmap().software()
            Backdrop(artworkMeshOf(Bitmap.createScaledBitmap(soft, 120, 120, true).asImageBitmap(), track.hashCode()), blurredArtwork(Bitmap.createScaledBitmap(soft, 128, 128, true).asImageBitmap()))
        }.getOrNull() } }
    }
    var clipMesh by remember(video) { mutableStateOf<ArtworkMesh?>(null) }
    var clipShown by remember(video) { mutableStateOf(false) }
    val clip = animateFloatAsState(if (clipShown) 1f else 0f, tween(320), label = "clip")
    val blur = still?.blur
    // Las hojas que se abren encima toman estos mismos colores.
    DisposableEffect(blur) { scene.glow = blur; onDispose { scene.glow = null } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        var low by remember { mutableIntStateOf(0) }
        var spread by remember { mutableStateOf(0.dp) }
        val controls = with(density) { low.toDp() }
        val boxTop = top + 32.dp + ART_BOX_TOP_PAD
        val foot = maxOf(bottom, 10.dp)
        val room = maxHeight - boxTop - 18.dp - foot - (controls - spread * 2)
        val wantArt = minOf(width - PLAYER_GUTTER * 2, room - ART_TITLE_GAP - HEADER_HEIGHT).coerceAtLeast(THUMB_SIZE)
        val slack = (room - wantArt - ART_TITLE_GAP - HEADER_HEIGHT).coerceAtLeast(0.dp)
        val grant = (slack / 2).coerceAtMost(CONTROL_GAP_SPREAD_MAX)
        LaunchedEffect(grant, low) { if (low > 0) spread = grant }
        val groupTop = (slack - grant * 2).coerceAtLeast(0.dp) / 2
        val artBottom = boxTop + groupTop + wantArt
        val hero = artBottom + ART_TITLE_GAP / 2
        val clipBottom = (width * PORTRAIT_COVER_HEIGHT_RATIO).coerceAtMost(maxHeight)
        val seam by animateDpAsState(if (card || tube != null) 0.dp else if (clipShown) clipBottom else hero, if (Motion.off) snap() else tween(320, easing = FastOutSlowInEasing), label = "meshSeam")
        val blurAlpha by animateFloatAsState(if (lyricsOpen) 1f else 0f, tween(360, easing = FastOutSlowInEasing), label = "fullArtworkBackdropCrossfade")

        ArtworkMeshBackdrop(clipMesh ?: still?.mesh, seam = { seam })
        if (blurAlpha > 0f) FullArtworkBlurBackdrop(blur, Modifier.graphicsLayer { alpha = blurAlpha })

        // ---- Carátula: a lo ancho, en tarjeta o en miniatura junto al título ----
        val idle by animateFloatAsState(if (MusicState.playing) 1f else .86f, if (Motion.off) snap() else spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow), label = "artScale")
        val shape = RoundedCornerShape(8.dp)
        val sleeve: @Composable (Modifier) -> Unit = { m ->
            Crossfade(art, m, tween(if (Motion.off) 0 else 320), label = "carátula") { a ->
                if (a != null) Image(a, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
                else Box(Modifier.fillMaxSize().background(Color(0x1FFFFFFF)), Alignment.Center) { Icon(R.drawable.g_mus, if (lyricsOpen) 24.dp else 72.dp, tint = Dim) }
            }
        }
        // La medida cambia en la disposición y no al componer: así el movimiento va parejo.
        Box(Modifier.offset(lerp(if (card) (width - wantArt) / 2 else 0.dp, PLAYER_GUTTER, p()), lerp(if (card) boxTop + groupTop else 0.dp, boxTop, p()))
            .size(lerp(if (card) wantArt else width, THUMB_SIZE, p()), lerp(if (card) wantArt else hero, THUMB_SIZE, p()))
            .graphicsLayer {
                val s = if (card) idle + (1f - idle) * p() else 1f
                scaleX = s; scaleY = s
                // Con un video de YouTube la carátula solo sale en miniatura, junto al título de la letra.
                alpha = if (tube != null) p() else 1f - if (card) 0f else clip.value * (1f - p())
            }
            .then(if (card || p() > .98f) Modifier.shadow(10.dp, shape) else Modifier.clip(RoundedCornerShape(8.dp * p())))
            .graphicsLayer { compositingStrategy = if (!card && p() < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
            .artworkBottomFade({ if (card) 0f else 1f - p() }, { HERO_FADE_FRACTION })) {
            sleeve(Modifier.fillMaxSize())
            if (card && video != null) Box(Modifier.fillMaxSize().graphicsLayer { alpha = clip.value }) { LoopVideo(video, active && MusicState.playing, onFrame = { clipMesh = it ?: clipMesh }) { clipShown = true } }
        }
        if (!card && video != null) Box(
            Modifier.fillMaxWidth().height(clipBottom)
                .graphicsLayer { alpha = clip.value * (1f - p() * 2f).coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.Offscreen }
                .artworkBottomFade({ 1f }, { hero * HERO_FADE_FRACTION / clipBottom }),
        ) {
            LoopVideo(video, active && MusicState.playing && !lyricsOpen, onFrame = { clipMesh = it ?: clipMesh }) { clipShown = true }
            Box(Modifier.fillMaxSize().background(PortraitClipScrim))
        }
        // Para que la hora y el aviso de arriba se lean sobre una carátula clara.
        Box(Modifier.fillMaxWidth().height(top + 62.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(.36f), Color.Transparent))))

        // Tocar la carátula oculta o muestra los controles; dejarla presionada abre los estilos.
        val toggle by rememberUpdatedState(onClean)
        val hold by rememberUpdatedState(onStyle)
        val back by rememberUpdatedState { lyricsOpen = false }
        val opened by rememberUpdatedState(lyricsOpen)
        Box(Modifier.fillMaxWidth().height(if (lyricsOpen) boxTop + HEADER_HEIGHT else if (clean) maxHeight else hero).pointerInput(Unit) { detectTapGestures(onLongPress = { hold() }) { if (opened) back() else toggle() } })

        // ---- Video de YouTube: siempre a la vista; con la letra abierta sube y la letra va debajo ----
        val tubeTall = width * 9 / 16
        // El video no vive en esta página sino encima de todas, para que no se corte al cambiar; aquí solo se le dice su sitio.
        if (tube != null) SideEffect { TubeSpot.top = { with(density) { lerp((boxTop + groupTop + (wantArt - tubeTall) / 2).coerceAtLeast(boxTop), boxTop + HEADER_HEIGHT + 6.dp, p()).toPx() } } }
        else if (MusicState.tube != null && !lyricsOpen && !clean) Box(Modifier.fillMaxWidth().height(hero), Alignment.Center) {
            Box(Modifier.height(Touch).clip(CircleShape).background(Color.White).clickable(onClick = onOpenPlayer).padding(horizontal = 22.dp), Alignment.Center) { Label("Ver en YouTube", 16.sp, color = Color.Black, weight = FontWeight.SemiBold) }
        }

        CompositionLocalProvider(LocalPlayerChrome provides true, LocalChromeSoftened provides !lyricsOpen) {
            val fade = 1f - hidden.value
            if (low == 0 || hidden.value < 1f || lyricsOpen) Column(Modifier.align(Alignment.TopCenter).padding(top = top + 9.dp).graphicsLayer { alpha = if (lyricsOpen) 1f else fade }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(36.dp, 5.dp).clip(CircleShape).background(Color.White.copy(.5f)))
                PlaybackOriginCaption("Sonando en ${MusicState.current?.label.orEmpty()}", { if (!clean) onPlayers() }, TextAlign.Center, PaddingValues(horizontal = 16.dp, vertical = 5.dp))
            }

            // ---- Título, artista, favorita y más ----
            var way by remember { mutableIntStateOf(1) }
            if (lyricsOpen || hidden.value < 1f) Row(
                Modifier.fillMaxWidth().padding(horizontal = PLAYER_GUTTER).offset(y = lerp(boxTop + groupTop + wantArt + ART_TITLE_GAP, boxTop, p())).padding(start = (THUMB_SIZE + 12.dp) * p()).height(HEADER_HEIGHT).graphicsLayer { alpha = if (lyricsOpen) 1f else fade },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    title to MusicState.artist.orEmpty(), Modifier.weight(1f).graphicsLayer { val s = 1f - .2f * p(); scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, .5f) },
                    transitionSpec = { if (Motion.off) fadeIn(snap()) togetherWith fadeOut(snap()) else (fadeIn(tween(280)) + slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it / 5 * way }) togetherWith (fadeOut(tween(180)) + slideOutHorizontally(tween(420, easing = FastOutSlowInEasing)) { -it / 5 * way }) }, label = "songInfo",
                ) { (t, a) ->
                    var crawling by remember { mutableStateOf(false) }
                    Column(Modifier.fillMaxWidth().combinedClickable(null, null, onClickLabel = "Abrir el reproductor", onLongClick = onStyle, onClick = onOpenPlayer).additiveChrome(true)) {
                        MarqueeText(t, MaterialTheme.typography.titleLarge, Color.White, enabled = active && !lyricsOpen, onOverflowChange = { crawling = it })
                        MarqueeText(a, MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.W400), chromeWhite(.55f), enabled = active && !lyricsOpen, startDelayMillis = if (crawling) MARQUEE_ARTIST_STAGGER_MS else 0L)
                    }
                }
                Spacer(Modifier.width(10.dp))
                MusicState.liked?.let { on ->
                    CircleGlyph(if (on) BitChordIcons.StarFilled else BitChordIcons.Star, if (on) "Quitar de favoritas" else "Favorita", MusicState::toggleLike, on, if (on) Haptic.ToggleOff else Haptic.ToggleOn, showDisc = false, iconSize = 25.dp)
                    Spacer(Modifier.width(8.dp))
                }
                CircleGlyph(ImageVector.vectorResource(R.drawable.bc_more), "Cambiar el reproductor", onStyle, showDisc = false, iconSize = 25.dp)
            }

            // ---- Letra completa ----
            val panel by animateFloatAsState(if (lyricsOpen && p() > .98f) 1f else 0f, tween(if (lyricsOpen) 260 else 90), label = "panelFade")
            if (lyricsOpen || panel > 0f) Box(
                Modifier.fillMaxSize().padding(start = PLAYER_GUTTER, end = PLAYER_GUTTER, top = boxTop + HEADER_HEIGHT + if (tube != null) tubeTall + 6.dp else 0.dp, bottom = foot + (controls + 18.dp) * (1f - hidden.value)).graphicsLayer { alpha = panel },
            ) {
                LyricsPanel(
                    lines = lyrics, trackKey = track, playhead = playhead, looking = false, isPlaying = MusicState.playing, active = active && lyricsOpen, onSeekToLine = { if (MusicState.canSeek) position.jump(it) },
                    controlsOpen = controlsOpen, onRevealControls = { controlsOpen = true; touches++ }, onHideControls = { controlsOpen = false }, modifier = Modifier.fillMaxSize(),
                )
            }

            // ---- Controles ----
            if (low == 0 || hidden.value < 1f) Column(
                Modifier.align(Alignment.BottomCenter).padding(start = PLAYER_GUTTER, end = PLAYER_GUTTER, bottom = foot).graphicsLayer { alpha = if (low == 0) 0f else fade; translationY = 22.dp.toPx() * hidden.value }.onSizeChanged { low = it.height },
            ) {
                Box(Modifier.fillMaxWidth().height(32.dp), Alignment.CenterStart) {
                    if (!lyricsOpen) CurrentLyricStrip(
                        lines = lyrics, trackKey = track, playhead = playhead, isPlaying = active && MusicState.playing, durationMs = MusicState.durationMs, lyricsUnavailable = lyrics.isEmpty(), loadingText = "", onClick = { lyricsOpen = true },
                    )
                }
                var scrub by remember { mutableStateOf<Float?>(null) }
                val total = MusicState.durationMs
                PlayerScrubber(
                    shown = { scrub ?: if (total > 0) (position.positionMs / total.toFloat()).coerceIn(0f, 1f) else 0f }, durationMs = total, loading = false, mixing = false, transitionWindow = null,
                    onScrub = { if (MusicState.canSeek && total > 0) { scrub = it; touches++ } }, onScrubFinished = { scrub?.let { position.jump((it * total).toLong()) }; scrub = null },
                )
                Spacer(Modifier.height(8.dp + spread))
                TransportRow(
                    isPlaying = MusicState.playing, isLoading = false, previousEnabled = true, nextEnabled = MusicState.shared == null, onPrevious = { way = -1; touches++; MusicState.previous() }, onPlayPause = { touches++; MusicState.playPause() }, onNext = { way = 1; touches++; MusicState.next() }, animationsActive = active,
                )
                Spacer(Modifier.height(12.dp + spread))
                if (Prefs.volumeBar) VolumeRow({ MusicState.volume }, { touches++; MusicState.changeVolume(context, it) }, {})
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    BottomGlyph(BitChordIcons.LyricsQuote, if (lyricsOpen) "Cerrar la letra" else "Abrir la letra", { lyricsOpen = !lyricsOpen }, highlighted = lyricsOpen, vibrant = true)
                    if (tube != null) BottomGlyph(ImageVector.vectorResource(R.drawable.bc_cc), if (Prefs.captions) "Quitar los subtítulos" else "Poner los subtítulos", { Prefs.saveCaptions(!Prefs.captions) }, highlighted = Prefs.captions, vibrant = true)
                    BottomGlyph(BitChordIcons.AirPlay, "Cambiar de reproductor", onPlayers, vibrant = true)
                    if (Prefs.eq != Prefs.EQ_HIDDEN) BottomGlyph(ImageVector.vectorResource(R.drawable.bc_eq), "Abrir el ecualizador", onEq, vibrant = true)
                    else BottomGlyph(ImageVector.vectorResource(R.drawable.bc_more), "Estilos", onStyle, vibrant = true)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** Letra de BitChord para el inicio: se mueve sola y deja pasar los toques al inicio. */
@Composable
fun BitChordLyrics(lines: List<LyricLine>, active: Boolean, modifier: Modifier = Modifier) = BitChordTheme(Prefs.lyricSize * .9f) {
    val position = rememberPosition(active)
    Box(modifier.fillMaxSize()) {
        LyricsPanel(
            lines = lines, trackKey = MusicState.title + MusicState.artist, playhead = rememberLyricPlayhead(position), looking = false, isPlaying = MusicState.playing, active = active, onSeekToLine = {},
            controlsOpen = true, onRevealControls = {}, onHideControls = {}, focusTop = 24.dp, modifier = Modifier.fillMaxSize(),
        )
        // Tapa la lista para que un dedo encima mueva el inicio y no la letra.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {})
    }
}

/** Mini reproductor de BitChord: deslizar a los lados cambia la canción y halarlo hacia arriba abre la página de música. */
@Composable
fun BitChordMini(scene: Scene, active: Boolean, onMusic: () -> Unit, onHold: () -> Unit, modifier: Modifier = Modifier) = BitChordTheme {
    val haptics = rememberHaptics()
    val nextMotion = rememberPlayerSkipMotion(active = active, reduceMotion = Motion.off)
    val playMotion = rememberPlayerPlayPauseMotion(MusicState.playing, active, Motion.off)
    val open by rememberUpdatedState(onMusic)
    val reach = with(LocalDensity.current) { 56.dp.toPx() }
    val pull = remember(reach) {
        object : MiniPlayerPull {
            private var moved = 0f
            override fun drag(delta: Float) { moved += delta }
            override fun release(velocity: Float) { if (moved < -reach || velocity < -reach * 12) { haptics.play(Haptic.Expand); open() }; moved = 0f }
        }
    }
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier.fillMaxWidth()
            .miniPlayerGestures(pull, { haptics.play(Haptic.SkipNext); MusicState.next() }, { haptics.play(Haptic.SkipPrevious); MusicState.previous() })
            .frost(scene, shape, skin.dockTint).clip(shape).border(.5.dp, Color.White.copy(.10f), shape).combinedClickable(onClickLabel = "Abrir la música", onLongClickLabel = "Cambiar el reproductor", onLongClick = onHold, onClick = onMusic),
    ) {
        Row(Modifier.fillMaxWidth().padding(ROW_PADDING_HORIZONTAL, ROW_PADDING_VERTICAL), verticalAlignment = Alignment.CenterVertically) {
            Crossfade(MusicState.art, Modifier.size(40.dp).clip(RoundedCornerShape(ART_CORNER)).background(MaterialTheme.colorScheme.surfaceVariant), label = "mini") { a ->
                if (a != null) Image(a, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(MusicState.title.orEmpty(), style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(MusicState.artist.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton({ haptics.play(if (MusicState.playing) Haptic.Pause else Haptic.Resume); playMotion.onTap(); MusicState.playPause() }, Modifier.size(Touch)) {
                PlayerPlayPauseGlyph(
                    playMotion, ImageVector.vectorResource(R.drawable.ic_player_play), ImageVector.vectorResource(R.drawable.ic_player_pause), painterResource(R.drawable.ic_player_play), painterResource(R.drawable.ic_player_pause),
                    stringResource(if (MusicState.playing) R.string.bc_pause else R.string.bc_play), Color.White, Modifier.size(GLYPH_SIZE),
                )
            }
            Spacer(Modifier.width(TRANSPORT_GAP))
            IconButton({ haptics.play(Haptic.SkipNext); nextMotion.onTap(); MusicState.next() }, Modifier.size(Touch)) { MiniPlayerNextGlyph(Color.White, nextMotion) }
        }
    }
}
