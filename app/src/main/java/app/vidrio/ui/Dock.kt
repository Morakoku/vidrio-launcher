package app.vidrio.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.Prefs
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

val dockHeight: Dp get() = Unit1 + skin.dockPad * 2 + if (Prefs.dockNames) 20.dp else 0.dp

/** Barra esmerilada con cuatro iconos y el buscador, que se estira hasta ocupar toda la fila. */
@Composable
fun Dock(
    scene: Scene, apps: List<AppInfo>, drag: Drag, grip: Grip, swipe: (AppInfo) -> (() -> Unit)?, open: () -> Float, searching: Boolean, query: String, hint: String, onQuery: (String) -> Unit,
    onApp: (AppInfo, Rect?) -> Unit, onSearch: () -> Unit, onVoice: () -> Unit, onGo: () -> Unit, onHold: (Int) -> Unit, modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    var at by remember { mutableIntStateOf(-1) }
    val keyboard = LocalSoftwareKeyboardController.current
    BoxWithConstraints(modifier.fillMaxWidth().height(dockHeight).frost(scene, RoundedCornerShape(skin.dockRadius), skin.dockTint).padding(if (skin.dockBare) 4.dp else 10.dp, skin.dockPad).onGloballyPositioned { drag.barAt = it }.pointerInput(apps.size) {
        awaitEachGesture {
            // Solo mira, desde la barra entera: el toque sigue su camino hasta el icono.
            val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            at = (d.position.x / size.width * (apps.size + 1)).toInt().coerceIn(0, apps.size)
            try { do { val e = awaitPointerEvent(PointerEventPass.Final) } while (e.changes.any { it.pressed }) } finally { at = -1 }
        }
    }) {
        val n = apps.size
        val slot = maxWidth / (n + 1)
        val unit = minOf(Unit1, slot - 3.dp)
        val drop = (Unit1 - unit) / 2
        // El indicador de la barra de BitChord: descansa en la lupa y viaja al icono que se toca, estirándose en el camino.
        if (skin.dockBare) {
            val goal = if (at in 0 until n) at.toFloat() else n.toFloat()
            val x by animateFloatAsState(goal, if (Motion.off) snap() else spring(dampingRatio = 1f - .56f * Motion.bounce.coerceIn(.1f, 1f), stiffness = 320f * Prefs.moves.speed), label = "indicador")
            Box(Modifier.matchParentSize().drawBehind {
                val lag = abs(goal - x).coerceAtMost(1f) * Motion.amount.coerceAtMost(1.5f)
                val s = size.width / (n + 1)
                val w = (s - 4.dp.toPx()) * (1f + lag * .16f); val h = size.height * (1f - lag * .08f)
                drawRoundRect(Color.White.copy(.14f * (1f - open()).coerceIn(0f, 1f)), Offset(s * (x + .5f) - w / 2, (size.height - h) / 2), Size(w, h), CornerRadius(h / 2))
            })
        }
        apps.forEachIndexed { i, app -> key(app.key) {
            val x by animateDpAsState(slot * i, if (drag.active) Motion.move(Motion.FAST) else snap(), label = "puesto")
            AppCell(
                app, Modifier.offset(x, drop - Head).wrapContentHeight(Alignment.Top, unbounded = true).width(slot).appear(scene, 8 + i, 18f, .3f).graphicsLayer {
                    // Se van uno detrás de otro, empezando por el que está junto a la lupa.
                    val o = if (Motion.off) open() else (open() * 1.3f - (n - 1 - i) * .1f).coerceIn(0f, 1f)
                    alpha = (1f - o * 1.8f).coerceIn(0f, 1f)
                    translationX = -22.dp.toPx() * o
                }, w = unit, name = Prefs.dockNames, bare = skin.dockBare, onLong = { if (!searching) onHold(i) }, grip = grip.takeIf { !searching }, swipe = swipe(app).takeIf { !searching }, onOpen = { a, r -> if (!searching) onApp(a, r) },
            )
        } }
        if (Prefs.dockNames) Label("Buscar", 12.sp, Modifier.offset(slot * n, unit + drop + 6.dp).width(slot).graphicsLayer { alpha = 1f - open() }, align = TextAlign.Center, shadow = true)

        val source = remember { MutableInteractionSource() }
        val press = pressAmount(source)
        Box(
            Modifier.appear(scene, 12, 18f, .3f).layout { m, c ->
                val u = lerp(unit, Unit1, open().coerceIn(0f, 1f)).roundToPx()
                val left = ((slot * n).toPx() + (slot.toPx() - u) / 2) * (1f - open())
                val right = c.maxWidth - (slot.toPx() - u) / 2 * (1f - open())
                val p = m.measure(Constraints.fixed((right - left).roundToInt().coerceAtLeast(u), u))
                layout(c.maxWidth, Unit1.roundToPx()) { p.place(left.roundToInt(), (Unit1.roundToPx() - u) / 2) }
            }.graphicsLayer { val s = 1f - .1f * press.value * (1f - open()); scaleX = s; scaleY = s }.drawBehind {
                val r = size.height * (rounding + (.5f - rounding) * open().coerceIn(0f, 1f))
                val seen = if (skin.dockBare) open().coerceIn(0f, 1f) else 1f
                drawRoundRect(Frosted, alpha = seen, cornerRadius = CornerRadius(r))
                val w = .8.dp.toPx()
                drawRoundRect(Line, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r), Stroke(w), seen)
            },
        ) {
            if (searching || open() > .01f) Row(
                Modifier.fillMaxHeight().fillMaxWidth().padding(end = Unit1).graphicsLayer { alpha = ((open() - .4f) / .6f).coerceIn(0f, 1f) }, Arrangement.Start, Alignment.CenterVertically,
            ) {
                Box(Modifier.size(Unit1).clickable(null, null, onClickLabel = "Buscar con la voz", onClick = onVoice), Alignment.Center) { Icon(R.drawable.u_mic, 23.dp) }
                BasicTextField(
                    query, onQuery, Modifier.weight(1f).focusRequester(focus), singleLine = true, textStyle = TextStyle(Color.White, 18.sp), cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onGo() }),
                    decorationBox = { inner -> Box(Modifier.heightIn(min = Touch), Alignment.CenterStart) { if (query.isEmpty()) Label(hint, 17.sp, color = Color(0xD9FFFFFF), weight = FontWeight.Normal); inner() } },
                )
                // Junto al campo, para que ya exista cuando se le pide el teclado.
                LaunchedEffect(searching) { if (searching) { focus.requestFocus(); keyboard?.show() } else keyboard?.hide() }
            }
            Box(
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().aspectRatio(1f).semantics { contentDescription = "Buscar" }
                    .combinedClickable(source, null, onLongClick = { if (!searching) onHold(-1) }) { if (searching) onGo() else onSearch() },
                Alignment.Center,
            ) {
                Icon(R.drawable.u_buscar, 28.dp, Modifier.graphicsLayer { rotationZ = -sin(open() * PI.toFloat()) * 26f * Motion.amount })
            }
        }
    }
}

/** En qué página estás. */
@Composable
fun PageDots(scene: Scene, first: Int, modifier: Modifier = Modifier) = Row(modifier, Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
    for (i in first..Prefs.boards.size + 1) {
        Box(Modifier.size(6.dp).graphicsLayer { alpha = 1f - .6f * abs(scene.raw() - i).coerceAtMost(1f) }.clip(CircleShape).background(Color.White))
    }
}
