package app.vidrio.ui

import app.vidrio.data.Play
import app.vidrio.data.Moving
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.Badges
import app.vidrio.data.BarStyle
import app.vidrio.data.Glyph
import app.vidrio.data.Prefs
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.sin

val Dim = Color(0xB3FFFFFF)
/** Lo mínimo que un dedo acierta sin mirar. */
val Touch = 44.dp
/** Lado de un icono normal. */
val Unit1: Dp get() = skin.unit * Prefs.grid.size
/** Aire arriba de cada icono, para que el globo no se corte mientras la fila aparece. */
val Head = 7.dp
/** Sombra suave para leer el texto blanco sobre cualquier foto. */
private val OnPhoto = Shadow(Color(0x73000000), Offset(0f, 1.5f), 7f)

/** Esquina de los iconos; los agrandados llevan la misma, no una más grande. */
fun corner(unit: Dp) = RoundedCornerShape(unit * rounding)

@Composable
fun Label(
    text: String, size: TextUnit, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Medium,
    color: Color = Color.White, align: TextAlign = TextAlign.Start, spacing: Float = 0f, lines: Int = 1, lineHeight: TextUnit = TextUnit.Unspecified, shadow: Boolean = false,
) = BasicText(
    text, modifier, maxLines = lines, overflow = TextOverflow.Ellipsis,
    style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = align, letterSpacing = spacing.em, lineHeight = lineHeight, shadow = if (shadow) OnPhoto else null),
)

@Composable
fun Icon(res: Int, size: Dp, modifier: Modifier = Modifier, tint: Color = Color.White) =
    Image(painterResource(res), null, modifier.size(size), colorFilter = ColorFilter.tint(tint))

/** De 0 a 1 mientras el dedo está encima: baja directo y vuelve con rebote. */
@Composable
fun pressAmount(source: MutableInteractionSource): State<Float> {
    val p = remember(source) { Animatable(0f) }
    LaunchedEffect(source) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { i ->
            if (i is PressInteraction.Press) p.animateTo(1f, Motion.move(Motion.QUICK))
            else {
                // Un toque muy rápido soltaba antes de verse: primero termina de bajar.
                if (i is PressInteraction.Release && p.value < .9f) p.animateTo(1f, Motion.move(Motion.QUICK / 2))
                p.animateTo(0f, Motion.release())
            }
        }
    }
    return p.asState()
}

/** Relleno y línea fina de todas las piezas de vidrio opaco. */
val Frosted: Color get() = skin.fill
val Line: Color get() = skin.line
/** Plateado de los dibujos: blanco arriba, gris claro abajo. */
private val Silver = Brush.verticalGradient(listOf(Color.White, Color(0xFFC9C9C9)))

private fun Modifier.silver() = if (!skin.silver) this else graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent { drawContent(); drawRect(Silver, blendMode = BlendMode.SrcAtop) }

/** Dibuja el fondo borroso recortado a la pieza, con un tinte encima. Lee [moves] para seguirla cuando se desliza. */
@Composable
fun Modifier.frost(scene: Scene, shape: Shape, tint: Color, moves: () -> Unit = {}): Modifier {
    var at by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    return onGloballyPositioned { at = it }.clip(shape).drawBehind {
        moves(); scene.pos()
        val o = at?.takeIf { it.isAttached }?.positionInRoot() ?: Offset.Zero
        val glow = scene.glow?.takeIf { scene.pos() < .5f } ?: scene.walls?.soft?.asImageBitmap()
        glow?.let { translate(-o.x, -o.y) { drawImage(it, dstSize = scene.size, filterQuality = FilterQuality.High) } }
        drawRect(tint)
    }.border(.8.dp, Line, shape)
}

/** Vidrio opaco con dibujo plateado, o el icono de la aplicación en un marco blanco. Agrandado, se estira el fondo y el dibujo queda al centro. */
@Composable
fun AppTile(app: AppInfo, w: Dp, h: Dp = w, unit: Dp = minOf(w, h), glyph: Glyph = app.glyph, bare: Boolean = false) {
    val mark = minOf(w, h)
    val shape = corner(unit)
    if (glyph is Glyph.Folder) Box(Modifier.size(w, h).clip(shape).background(Frosted).border(.8.dp, Line, shape), Alignment.Center) {
        val small = mark * if (rounding > .4f) .2f else .235f
        Column(verticalArrangement = Arrangement.spacedBy(mark * .055f)) {
            for (r in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(mark * .055f)) {
                for (c in 0..2) Box(Modifier.size(small)) { glyph.apps.getOrNull(r * 3 + c)?.let { AppTile(it, small) } }
            }
        }
    }
    else if (glyph is Glyph.Art) Box(Modifier.size(w, h), Alignment.Center) { Image(glyph.image, null, Modifier.size(mark), colorFilter = ash) }
    else if (glyph is Glyph.Full && !skin.framed) Box(Modifier.size(w, h).clip(shape).background(ashen(glyph.color)), Alignment.Center) {
        glyph.back?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = ash) }
        // Los iconos viejos son cuadrados: más pequeños, para que el círculo no les corte las puntas.
        Image(glyph.front, null, Modifier.requiredSize(mark * Glyph.SPREAD * if (glyph.old) .74f else 1f), colorFilter = ash)
    } else if (glyph is Glyph.Full) Box(Modifier.size(w, h).clip(shape).background(Color.White), Alignment.Center) {
        val edge = unit * .1f
        Box(Modifier.size(w - edge * 2, h - edge * 2).clip(RoundedCornerShape(unit * .2f)).background(ashen(glyph.color)), Alignment.Center) {
            glyph.back?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = ash) }
            Image(glyph.front, null, Modifier.requiredSize((mark - edge * 2) * Glyph.SPREAD), colorFilter = ash)
        }
    } else Box(if (bare) Modifier.size(w, h) else Modifier.size(w, h).clip(shape).background(Frosted).border(.8.dp, Line, shape), Alignment.Center) {
        if (glyph is Glyph.Own) {
            Icon(glyph.res, mark * skin.mark, Modifier.silver(), skin.pen)
            if (glyph.res == R.drawable.g_cal) Label(LocalDate.now().dayOfMonth.toString(), (mark.value * skin.mark * .45f).sp, Modifier.padding(top = 1.dp), FontWeight.Bold, Color(0xFF6A6A6A))
        } else if (glyph is Glyph.Mono) Image(glyph.image, null, Modifier.requiredSize(mark * Glyph.SPREAD * skin.mark * 1.33f).silver(), colorFilter = ColorFilter.tint(skin.pen))
    }
}

/** Icono con su nombre debajo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCell(
    app: AppInfo, modifier: Modifier = Modifier, w: Dp = Unit1, h: Dp = w, name: Boolean = true, big: Glyph? = null, bare: Boolean = false,
    onLong: (() -> Unit)? = null, grip: Grip? = null, swipe: (() -> Unit)? = null, onOpen: (AppInfo, Rect?) -> Unit,
) {
    val lifted by animateFloatAsState(if (grip != null && grip.drag.app?.key == app.key && !grip.drag.moved) 1f else 0f, Motion.move(Motion.QUICK), label = "levantar")
    val source = remember { MutableInteractionSource() }
    val press = pressAmount(source)
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val count = (app.glyph as? Glyph.Folder)?.apps?.map { it.badge }?.distinct()?.sumOf { Badges.counts[it] ?: 0 } ?: Badges.counts[app.badge] ?: 0
    Column(
        modifier.semantics(mergeDescendants = true) {
            if (!name) contentDescription = app.label
            val said = listOfNotNull("Copia".takeIf { app.profile != 0L }, if (count > 1) "$count notificaciones" else if (count == 1) "1 notificación" else null)
            if (said.isNotEmpty()) stateDescription = said.joinToString(", ")
        }
            .then(if (grip != null && onLong != null) Modifier.semantics { onLongClick("Opciones") { onLong(); true } } else Modifier).grip(app, grip)
            .graphicsLayer { if (grip != null && grip.drag.hidden == app.key) alpha = 0f }
            .then(if (swipe != null) Modifier.upward(swipe) else Modifier)
            // Con [grip], el toque largo lo atiende él.
            .combinedClickable(source, null, onLongClick = onLong.takeIf { grip == null }) { onOpen(app, at[0]?.takeIf { it.isAttached }?.boundsInRoot()) }.padding(top = Head),
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.onGloballyPositioned { at[0] = it }.graphicsLayer {
            pressed(press.value * (1f - lifted))
            scaleX += .1f * lifted; scaleY += .1f * lifted
        }) { Swap(app, scale = .4f, base = Motion.VERY_SLOW) { AppTile(it, w, h, minOf(w, h, Unit1), if (it == app && big != null) big else it.glyph, bare) }
            Twin(app)
            Badge(count, Modifier.align(Alignment.TopEnd).offset(skin.badgeOut, -skin.badgeOut * 1.2f))
        }
        if (name) Label(app.label, 12.sp, Modifier.fillMaxWidth().padding(horizontal = 3.dp), align = TextAlign.Center, shadow = true)
    }
}

/** Marca de una aplicación clonada o del trabajo, para no confundirla con la otra. */
@Composable
internal fun BoxScope.Twin(app: AppInfo) {
    if (app.profile != 0L) Box(Modifier.align(Alignment.BottomEnd).size(18.dp).clearAndSetSemantics { }.clip(CircleShape).background(Color(0xE6202022)).border(.8.dp, Color(0x80FFFFFF), CircleShape), Alignment.Center) { Label("2", 11.sp, weight = FontWeight.Bold) }
}

/** Deslizar hacia arriba sobre el icono. Lo demás sigue de largo: hacia abajo es de la pantalla y a los lados, de las páginas. */
@Composable
private fun Modifier.upward(run: () -> Unit): Modifier {
    val now by rememberUpdatedState(run)
    return semantics { customActions = listOf(CustomAccessibilityAction("Deslizar hacia arriba") { now(); true }) }.pointerInput(Unit) {
        awaitEachGesture {
            val d = awaitFirstDown(requireUnconsumed = false)
            var total = 0f
            val s = awaitVerticalTouchSlopOrCancellation(d.id) { c, over -> if (over < 0f) { c.consume(); total = over } } ?: return@awaitEachGesture
            if (verticalDrag(s.id) { total += it.positionChange().y; it.consume() } && total < -18.dp.toPx()) now()
        }
    }
}

/** Globo rojo con las notificaciones pendientes. Entra con un salto y se va encogiéndose. */
@Composable
private fun Badge(count: Int, modifier: Modifier) {
    // Conserva el último número mientras se encoge.
    var last by remember { mutableIntStateOf(count) }
    if (count > 0) last = count
    val kind = Prefs.play(Moving.Badge)
    val p by animateFloatAsState(if (count > 0) 1f else 0f, if (count > 0) Motion.open(kind, Motion.MEDIUM) else Motion.open(kind, Motion.QUICK, false), label = "globo")
    if (p <= .01f) return
    Box(
        modifier.clearAndSetSemantics { }.graphicsLayer { if (kind == Play.Bounce) { scaleX = p; scaleY = p } else play(kind, p, 18f) }.defaultMinSize(20.dp, 20.dp).clip(CircleShape).background(Color(0xFFE8443A)).padding(horizontal = 5.dp),
        Alignment.Center,
    ) { Swap(last, dy = 6, base = Motion.MEDIUM) { Label(if (it > 99) "99+" else it.toString(), 11.sp, weight = FontWeight.SemiBold) } }
}

/** Barra deslizable. [onChange] avisa mientras se arrastra y [onDone] al soltar. Con [knob] lleva perilla. */
@Composable
fun Bar(
    value: () -> Float, name: String, modifier: Modifier = Modifier, enabled: Boolean = true, knob: Boolean = false, look: BarStyle = BarStyle.Line, moving: Boolean = false,
    onDone: ((Float) -> Unit)? = null, onChange: (Float) -> Unit = {},
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    // La onda corre mientras suena y se aplana al pausar.
    val wave = look == BarStyle.Wave
    val swing by animateFloatAsState(if (wave && moving) 1f else 0f, Motion.move(Motion.SLOW), label = "onda")
    val phase = if (wave && moving && !Motion.off) rememberInfiniteTransition(label = "onda").animateFloat(0f, 1f, infiniteRepeatable(tween(Motion.ms(1400), easing = LinearEasing)), label = "fase") else null
    val thick by animateFloatAsState(if (drag != null && !knob) 1.6f else 1f, Motion.move(Motion.QUICK), label = "grosor")
    Box(
        modifier.height(Touch)
            .semantics(mergeDescendants = true) {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(value(), 0f..1f)
                if (enabled) setProgress { v -> change(v); done?.invoke(v); true }
            }
            .then(if (!enabled) Modifier else Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown()
                    // Consumir desde el principio: si no, el gesto cambiaría de página.
                    d.consume()
                    fun set(x: Float) { val v = (x / size.width).coerceIn(0f, 1f); drag = v; change(v) }
                    set(d.position.x)
                    try {
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                            if (c.pressed) set(c.position.x) else { drag?.let { done?.invoke(it) }; c.consume(); break }
                            c.consume()
                        }
                    } finally { drag = null }
                }
            })
            .drawBehind {
                val v = (drag ?: value()).coerceIn(0f, 1f)
                val h = (if (look == BarStyle.Line) 6.dp else if (wave) 4.dp else 3.dp).toPx() * thick
                val top = (size.height - h) / 2
                val r = CornerRadius(h / 2)
                val on = Color.White
                if (wave) {
                    val x = size.width * v; val y = size.height / 2
                    val long = 34.dp.toPx(); val tall = 4.5.dp.toPx() * swing * Motion.amount.coerceAtMost(1.3f)
                    drawLine(Color(0x47FFFFFF), Offset(x, y), Offset(size.width, y), h, StrokeCap.Round)
                    val path = Path()
                    var at = 0f
                    while (at <= x) {
                        // Cerca de la punta se aplana, para llegar derecha a la perilla.
                        val soft = ((x - at) / long).coerceIn(0f, 1f)
                        val py = y + sin((at / long - (phase?.value ?: 0f)) * 2 * PI.toFloat()) * tall * soft
                        if (at == 0f) path.moveTo(0f, py) else path.lineTo(at, py)
                        at += 3f
                    }
                    drawPath(path, on, style = Stroke(h, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawRoundRect(on, Offset((x - h * .6f).coerceIn(0f, size.width - h * 1.2f), y - 9.dp.toPx()), Size(h * 1.2f, 18.dp.toPx()), CornerRadius(h))
                    return@drawBehind
                }
                drawRoundRect(Color(0x47FFFFFF), Offset(0f, top), Size(size.width, h), r)
                if (look == BarStyle.Thin && !knob) drawCircle(on, 6.dp.toPx() * thick, Offset((size.width * v).coerceIn(6.dp.toPx(), size.width - 6.dp.toPx()), size.height / 2))
                if (knob) {
                    val k = 11.dp.toPx()
                    val x = k + (size.width - 2 * k) * v
                    drawRoundRect(on, Offset(0f, top), Size(x, h), r)
                    drawCircle(on, k, Offset(x, size.height / 2))
                } else if (v > 0f) drawRoundRect(on, Offset(0f, top), Size((size.width * v).coerceAtLeast(h), h), r)
            },
    )
}

@Composable
fun Spacer(h: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(h))
