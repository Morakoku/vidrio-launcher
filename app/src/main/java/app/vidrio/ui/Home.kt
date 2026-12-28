package app.vidrio.ui

import android.text.format.DateFormat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.Apps
import app.vidrio.data.Block
import app.vidrio.data.Board
import app.vidrio.data.Gesture
import app.vidrio.data.Glyph
import app.vidrio.data.LyricAlign
import app.vidrio.data.LyricStyle
import app.vidrio.data.Prefs
import app.vidrio.data.Show
import app.vidrio.data.TileSize
import app.vidrio.data.Weather
import app.vidrio.data.blocksOf
import app.vidrio.data.pack
import app.vidrio.music.LyricLine
import app.vidrio.music.Lyrics
import app.vidrio.music.MusicState
import app.vidrio.music.shown
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePage(
    scene: Scene, index: Int, tiles: (List<String>) -> List<AppInfo>, drag: Drag, grip: Grip, plan: List<String>?, swipe: (AppInfo) -> (() -> Unit)?, widget: @Composable (AppInfo, Dp, Dp) -> Unit, lyrics: List<LyricLine>, active: Boolean, height: Dp, top: Dp, bottom: Dp,
    onApp: (AppInfo, Rect?) -> Unit, onHoldApp: (AppInfo) -> Unit, onHoldEmpty: () -> Unit, onGesture: (Gesture) -> Unit, onSearch: () -> Unit, onMusic: () -> Unit, onHoldMusic: () -> Unit, onAccess: () -> Unit,
) {
    val context = LocalContext.current
    // En las páginas sin reloj, la primera fila queda por debajo de la zona de quitar.
    val top = if (index > 0) top + 60.dp else top
    Column(
        Modifier.fillMaxSize()
            // Pasa antes que el widget, que lo vuelve a anotar si el dedo cayó en él.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); Homes.onWidget = false; Homes.onList = false } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown(requireUnconsumed = false)
                    // Una lista dentro de un widget se desliza ella, no la pantalla.
                    if (Homes.onList) return@awaitEachGesture
                    var total = 0f
                    val s = awaitVerticalTouchSlopOrCancellation(d.id) { c, over -> c.consume(); total = over } ?: return@awaitEachGesture
                    if (verticalDrag(s.id) { total += it.positionChange().y; it.consume() }) { if (total < -60.dp.toPx()) onGesture(Gesture.Up) else if (total > 60.dp.toPx()) onGesture(Gesture.Down) }
                }
            }
            .combinedClickable(null, null, onLongClick = { if (!Homes.onWidget) onHoldEmpty() }, onDoubleClick = { if (!Homes.onWidget) onGesture(Gesture.Double) }) {}
            .graphicsLayer { val o = scene.search(); alpha = 1f - o; scaleX = 1f - .035f * o; scaleY = scaleX }
            .padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
    ) {
        // La hora, la música y el buscador van en la principal; las demás páginas son solo iconos y widgets.
        val blocks = if (index > 0) listOf(Block.Icons) else blocksOf(Prefs.blocks, skin.blocks).filter { it.second }.map { it.first }
        val row = Unit1 + (if (Prefs.names) 22.dp else 0.dp) + (height * .018f).coerceIn(10.dp, 16.dp)
        val card = if (cardShow == Show.Player && MusicState.title != null) (if (skin.poster) 60.dp else 84.dp) else (height * .23f).coerceIn(150.dp, 196.dp)
        // Todo tiene que caber: las filas que sobran no se muestran, y si la persona agranda demasiado, los últimos vuelven a su tamaño.
        val free = height - top - bottom - (if (Block.Clock in blocks) 130.dp else 0.dp) - (if (Block.Music in blocks) card else 0.dp) - (if (Block.Search in blocks) 66.dp else 0.dp)
        val fit = (free / row).toInt().coerceAtLeast(1)
        if (index == 0) Homes.fitMain = fit
        Homes.fitPage = ((height - (if (index > 0) top else top + 60.dp) - bottom) / row).toInt().coerceAtLeast(1)
        Homes.cellH = row.value
        // Mientras se arrastra, se ve como quedaría.
        val shown = tiles(plan ?: Homes.base(index))
        val places = pack(shown.map { Homes.span(it.key) }, if (index == 0) minOf(fit, 6) else fit, homeColumns)
        val rows = maxOf(places.maxOfOrNull { it.row + it.size.h } ?: 0, if (index > 0) fit else if (drag.active && drag.page == 0) drag.rows else 0)
        val density = LocalDensity.current
        SideEffect { with(density) { drag.row = row.toPx(); drag.unit = Unit1.toPx() } }
        blocks.forEachIndexed { i, b -> key(b) { when (b) {
            Block.Gap -> Box(Modifier.weight(1f))
            Block.Clock -> Clock(active, Modifier.appear(scene, 0).padding(
                start = if (skin.clock == ClockAt.Left) 8.dp else 20.dp, end = 20.dp, top = if (i == 0) (height * .04f).coerceIn(14.dp, 38.dp) else 0.dp, bottom = (height * .03f).coerceIn(14.dp, 26.dp),
            ))
            Block.Search -> Row(
                Modifier.padding(bottom = 14.dp).fillMaxWidth().height(52.dp).appear(scene, 5).frost(scene, CircleShape, skin.dockTint).clickable(null, null, onClick = onSearch).padding(horizontal = 18.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) { Icon(R.drawable.u_buscar, 22.dp); Label("Buscar en internet", 17.sp, weight = FontWeight.Normal) }
            Block.Music -> {
                // Si no suena nada no se ve ni ocupa sitio: el fondo queda limpio.
                val quiet = MusicState.hasAccess && MusicState.title == null
                val tall by animateDpAsState(if (quiet) 0.dp else card + if (i < blocks.lastIndex) 18.dp else 4.dp, Motion.move(Motion.MEDIUM), label = "música")
                Box(Modifier.fillMaxWidth().height(tall)) { if (!quiet) MusicCard(scene, lyrics, active, Modifier.padding(top = 4.dp, bottom = if (i < blocks.lastIndex) 14.dp else 0.dp).fillMaxSize().appear(scene, 6), onMusic, onHoldMusic, onAccess) }
            }
            Block.Icons -> {
            val tall by animateDpAsState(row * rows, if (drag.active) Motion.move(Motion.FAST) else snap(), label = "filas")
            BoxWithConstraints(Modifier.fillMaxWidth().height(tall).onGloballyPositioned { drag.gridAt(index, it) }) {
            val col = maxWidth / homeColumns
            Homes.cellW = col.value
            val unit = minOf(Unit1, col - 5.dp)
            places.forEach { p ->
                val app = shown[p.index]
                if (Board.isGap(app.key)) return@forEach
                key(app.key) {
                    // Al cambiar de tamaño o de puesto, el icono se desliza y se estira en vez de saltar.
                    val x by animateDpAsState(col * p.col, Motion.move(Motion.MEDIUM), label = "x")
                    val y by animateDpAsState(row * p.row, Motion.move(Motion.MEDIUM), label = "y")
                    val w by animateDpAsState(col * (p.size.w - 1) + unit, Motion.pop(Motion.SLOW), label = "ancho")
                    val h by animateDpAsState(row * (p.size.h - 1) + unit, Motion.pop(Motion.SLOW), label = "alto")
                    if (Board.isWidget(app.key)) {
                        val ww by animateDpAsState(col * p.size.w - 5.dp, Motion.move(Motion.MEDIUM), label = "ancho")
                        val wh by animateDpAsState(row * p.size.h - 12.dp, Motion.move(Motion.MEDIUM), label = "alto")
                        Box(
                            Modifier.offset(x + 2.5.dp, y).size(ww, wh).wave(scene, index + 1, p.col, homeColumns).appear(scene, 1 + p.row + p.col)
                                .semantics { onLongClick("Opciones") { onHoldApp(app); true } }.grip(app, grip).graphicsLayer { alpha = if (drag.hidden == app.key) .4f else 1f }.clip(RoundedCornerShape(22.dp)),
                        ) {
                            // El mismo widget no puede estar en dos páginas a la vez: mientras se lleva a otra, allá va su silueta.
                            if (app.key in Prefs.boards.getOrElse(index) { emptyList() }) widget(app, ww, wh) else Box(Modifier.fillMaxSize().background(Color(0x59FFFFFF)))
                        }
                    } else {
                        val sharp by produceState<Glyph?>(null, app, p.size) { if (p.size == TileSize.Big.span) value = Apps.sharp(context, app) }
                        AppCell(app, Modifier.offset(x, y - Head).width(col * p.size.w).ring(drag, app.key).wave(scene, index + 1, p.col, homeColumns).appear(scene, 1 + p.row + p.col), w, h, Prefs.names, sharp, onLong = { onHoldApp(app) }, grip = grip, swipe = swipe(app), onOpen = onApp)
                    }
                }
            }
        } }
        } } }
    }
}

/** Tarjeta de lo que suena: la carátula de fondo, la letra encima y los controles abajo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MusicCard(scene: Scene, words: List<LyricLine>, active: Boolean, modifier: Modifier, onMusic: () -> Unit, onHold: () -> Unit, onAccess: () -> Unit) {
    val lyrics = if (cardShow == Show.Player) emptyList() else words
    val open = if (MusicState.hasAccess) onMusic else onAccess
    val shape = RoundedCornerShape(26.dp)
    val title = MusicState.title
    if (skin.poster && cardShow != Show.Lyrics && title != null && MusicState.hasAccess) {
        // Como en BitChord: la letra suelta y el mini reproductor debajo.
        Column(modifier) {
            if (lyrics.isNotEmpty()) Box(Modifier.weight(1f).combinedClickable(null, null, onClickLabel = "Abrir la música", onLongClickLabel = "Cambiar el reproductor", onLongClick = onHold, onClick = open).padding(start = 8.dp, bottom = 10.dp)) { LyricsView(lyrics, active, big = true) }
            else Spacer(Modifier.weight(1f))
            BitChordMini(scene, active, onMusic, onHold)
        }
        return
    }
    if (cardShow == Show.Lyrics) {
        // Sin tarjeta: la letra grande va directo sobre el fondo.
        Box(modifier.combinedClickable(null, null, onClickLabel = "Abrir la música", onLongClickLabel = "Cambiar el reproductor", onLongClick = onHold, onClick = open).padding(start = 8.dp, top = 10.dp)) {
            if (title != null && lyrics.isNotEmpty()) LyricsView(lyrics, active, big = true)
            else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Label(title?.takeIf { MusicState.hasAccess } ?: "Conecta tu música", 27.sp, weight = FontWeight.Bold, spacing = -.02f, lines = 2, lineHeight = 32.sp)
                Label(if (!MusicState.hasAccess) "Toca aquí para ver la letra" else MusicState.artist.orEmpty(), 17.sp, color = Dim, lines = 2)
            }
        }
        return
    }
    if (!MusicState.hasAccess || title == null) {
        Box(modifier, Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().clip(shape).background(Color(0x80303032)).border(.8.dp, Line, shape).combinedClickable(null, null, onLongClickLabel = "Cambiar el reproductor", onLongClick = onHold, onClick = open).padding(18.dp, 16.dp),
                Arrangement.spacedBy(3.dp),
            ) {
                Label("Conecta tu música", 17.sp)
                Label("Toca aquí para ver la carátula y la letra", 14.sp, color = Dim, weight = FontWeight.Normal, lines = 2)
            }
        }
        return
    }
    Box(modifier.clip(shape).background(Color(0xFF1B1B1D)).combinedClickable(null, null, onClickLabel = "Abrir la música", onLongClickLabel = "Cambiar el reproductor", onLongClick = onHold, onClick = onMusic)) {
        MusicState.art?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = ash) }
        // Más oscuro donde va el texto; con letra, toda la tarjeta.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(if (lyrics.isEmpty()) 0f else .5f), Color.Black.copy(if (lyrics.isEmpty()) .15f else .5f), Color.Black.copy(.78f)))))
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 8.dp, top = if (cardShow == Show.Player) 0.dp else 14.dp, bottom = if (cardShow == Show.Player) 0.dp else 8.dp), Arrangement.Center) {
            if (cardShow != Show.Player) Box(Modifier.weight(1f)) { if (lyrics.isNotEmpty()) LyricsView(lyrics, active) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(title, 16.sp)
                    Label(MusicState.artist.orEmpty(), 14.sp, Modifier.padding(top = 1.dp), FontWeight.Normal, Dim)
                }
                Control(R.drawable.u_prev, "Anterior", MusicState::previous)
                Control(if (MusicState.playing) R.drawable.u_pause else R.drawable.u_play, if (MusicState.playing) "Pausa" else "Reproducir", MusicState::playPause)
                Control(R.drawable.u_next, "Siguiente", MusicState::next)
            }
        }
    }
}

@Composable
private fun Control(icon: Int, name: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val press = pressAmount(source)
    Box(Modifier.size(46.dp).semantics { contentDescription = name }.clickable(source, null, onClick = onClick), Alignment.Center) {
        Box(Modifier.graphicsLayer { pressed(press.value) }) { Swap(icon, scale = .5f) { Icon(it, 27.dp) } }
    }
}

@Composable
private fun Clock(active: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    // Dormido el celular, la espera se detiene: al volver se mira la hora otra vez.
    LaunchedEffect(active) { while (true) { now = LocalDateTime.now(); delay(60_000L - System.currentTimeMillis() % 60_000L + 20) } }
    LaunchedEffect(Prefs.city, now.hour, now.minute / 30) { Weather.refresh(Prefs.city) }
    val spanish = remember { Locale.forLanguageTag("es") }
    val face: @Composable () -> Unit = {
        val time = now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm"))
        val style = TextStyle(skin.ink, skin.hour.sp, skin.heft, fontFamily = skin.face, shadow = Shadow(Color(0x4D000000), blurRadius = 14f), letterSpacing = (-.035).em, lineHeight = (skin.hour * if (skin.face == null) 1f else 1.1f).sp, fontFeatureSettings = "tnum")
        // Cada cifra rueda por separado: solo se mueve la que cambió.
        Row(Modifier.clearAndSetSemantics { contentDescription = time }) {
            time.forEachIndexed { i, c -> key(time.length - i) { Swap(c, dy = 12, base = Motion.VERY_SLOW) { BasicText(it.toString(), style = style) } } }
        }
        val sky = Weather.now?.takeIf { Prefs.city.isNotEmpty() }
        val long = skin.clock != ClockAt.Split
        val date: @Composable () -> Unit = { Label(now.format(DateTimeFormatter.ofPattern(if (long) "EEEE, d 'de' MMMM" else "EEE, d MMM", spanish)).replace(".", "").let { if (long) it.replaceFirstChar(Char::uppercase) else it }, if (long) 20.sp else 19.sp, Modifier, if (long) FontWeight.Medium else FontWeight.Normal, skin.ink, shadow = true) }
        if (sky == null) date()
        else if (long) { date(); Label("${sky.degrees}° ${sky.sky}", 20.sp, Modifier.padding(top = 2.dp), FontWeight.Medium, skin.ink.copy(.7f), shadow = true) }
        else Column(horizontalAlignment = Alignment.End) { Label("${sky.degrees}° ${sky.sky}", 19.sp, Modifier.padding(bottom = 2.dp), FontWeight.Normal, skin.ink, shadow = true); date() }
    }
    if (skin.clock != ClockAt.Split) Column(modifier.fillMaxWidth(), horizontalAlignment = if (skin.clock == ClockAt.Center) Alignment.CenterHorizontally else Alignment.Start) { face() } else Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { face() }
}

/** Letra grande: lo que ya se cantó en blanco y las líneas que siguen cada vez más borrosas. */
@Composable
fun LyricsView(lines: List<LyricLine>, active: Boolean, modifier: Modifier = Modifier, big: Boolean = false, lead: Dp = 0.dp) {
    if (Prefs.lyricStyle == LyricStyle.BitChord) { BitChordLyrics(lines, active, modifier); return }
    var index by remember(lines) { mutableIntStateOf(0) }
    var sung by remember(lines) { mutableIntStateOf(0) }
    val tops = remember(lines) { arrayOfNulls<Int>(lines.size) }
    var top by remember(lines) { mutableIntStateOf(0) }

    LaunchedEffect(lines, active, MusicState.playing) {
        while (true) {
            val now = MusicState.positionMs()
            val i = lines.indexOfLast { it.timeMs <= now }.coerceAtLeast(0)
            index = i
            sung = Lyrics.sung(lines[i], lines.getOrNull(i + 1)?.timeMs ?: Long.MAX_VALUE, now)
            tops[i]?.let { top = it }
            if (!active || !MusicState.playing) break
            delay(60)
        }
    }
    val style = Prefs.lyricStyle
    if (style != LyricStyle.Blur && style != LyricStyle.Plain) { NowLyrics(lines, index, sung, modifier, big); return }
    val blurred = style == LyricStyle.Blur
    val y by animateFloatAsState(top.toFloat(), Motion.move(Motion.VERY_SLOW), label = "letra")

    Box(
        modifier.fillMaxSize().clipToBounds().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
            drawContent()
            if (lead > 0.dp) drawRect(Brush.verticalGradient(0f to Color.Transparent, .12f to Color.Black), blendMode = BlendMode.DstIn)
            drawRect(Brush.verticalGradient(.82f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        },
    ) {
        Column(Modifier.offset { IntOffset(0, lead.roundToPx() - y.toInt()) }.unbounded()) {
            lines.forEachIndexed { i, line ->
                val d = i - index
                val alpha by animateFloatAsState(if (!blurred) (if (d == 0) 1f else if (d < 0 && lead == 0.dp) 0f else .45f) else when (d) { 0 -> 1f; 1 -> .42f; 2 -> .30f; 3 -> .20f; -1 -> if (lead > 0.dp) .24f else 0f; else -> if (lead > 0.dp && d in -2..6) .14f else 0f }, Motion.swap(Motion.VERY_SLOW), label = "línea")
                val grow by animateFloatAsState(if (d == 0) 0f else 1f, Motion.pop(Motion.VERY_SLOW), label = "tamaño")
                val soft = if (!blurred) 0.dp else when (d) { 1 -> .7.dp; 2 -> 1.5.dp; 3 -> 2.2.dp; else -> 0.dp }
                BasicText(
                    if (d == 0) buildAnnotatedString {
                        append(line.shown.take(sung))
                        withStyle(SpanStyle(Color.White.copy(.42f))) { append(line.shown.drop(sung)) }
                    } else buildAnnotatedString { append(line.shown) },
                    Modifier.onGloballyPositioned { val p = it.positionInParent().y.toInt(); if (tops[i] != p) { tops[i] = p; if (i == index) top = p } }
                        .graphicsLayer { this.alpha = alpha; transformOrigin = TransformOrigin(if (Prefs.lyricAlign == LyricAlign.Center) .5f else 0f, .5f); val s = 1f - .05f * grow * Motion.amount; scaleX = s; scaleY = s }.then(if (soft > 0.dp) Modifier.blur(soft, BlurredEdgeTreatment.Unbounded) else Modifier)
                        .fillMaxWidth().padding(end = 8.dp, bottom = if (big) 13.dp else 8.dp),
                    style = lyricText(big),
                )
            }
        }
    }
}

/** Deja que la letra mida todo su alto aunque solo se vea una parte. */
private fun Modifier.unbounded() = layout { m, c ->
    val p = m.measure(c.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(p.width, p.height.coerceAtMost(c.maxHeight)) { p.place(0, 0) }
}
