package app.vidrio.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.vidrio.data.PageStyle
import app.vidrio.data.Prefs
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Todos los tiempos salen de aquí. La escala y las reglas son las de transitions.dev:
 * cerrar es más rápido que abrir, solo las entradas rebotan y nada se demora al cerrarse.
 */
object Motion {
    const val STAGGER = 40
    const val QUICK = 150
    const val FAST = 250
    const val MEDIUM = 350
    const val SLOW = 400
    const val VERY_SLOW = 500

    val SmoothOut = CubicBezierEasing(.22f, 1f, .36f, 1f)
    val InOut = CubicBezierEasing(.42f, 0f, .58f, 1f)

    /** «Quitar animaciones» de los ajustes de accesibilidad del celular. Manda sobre lo elegido aquí. */
    var reduced by mutableStateOf(false)

    val off: Boolean get() = reduced || Prefs.moves.amount < .03f
    val amount: Float get() = Prefs.moves.amount
    val bounce: Float get() = Prefs.moves.bounce

    fun ms(base: Int): Int = (base / Prefs.moves.speed).roundToInt()

    /** Abrir, cerrar, deslizar o cambiar de tamaño. */
    fun <T> move(base: Int): FiniteAnimationSpec<T> = if (off) snap() else tween(ms(base), easing = SmoothOut)

    /** Cambios de texto, de icono o de opacidad. */
    fun <T> swap(base: Int): FiniteAnimationSpec<T> = if (off) snap() else tween(ms(base), easing = InOut)

    /** Entradas con rebote ajustable. */
    fun <T> pop(base: Int): FiniteAnimationSpec<T> = if (off) snap() else tween(ms(base), easing = overshoot())

    /** Al soltar algo que se tocó: vuelve con más gracia que con la que bajó. */
    fun <T> release(): AnimationSpec<T> = if (off) snap() else spring(dampingRatio = 1f - .68f * bounce, stiffness = 420f * Prefs.moves.speed * Prefs.moves.speed)

    /** Sale rápido, se pasa un poco y regresa. Con rebote 0 es una curva suave normal. */
    fun overshoot(): Easing {
        val c = bounce * 2.4f
        return Easing { t -> val u = t - 1f; 1f + (c + 1f) * u * u * u + c * u * u }
    }
}

/** Entrada escalonada al volver al inicio: de 0 a 1 para la pieza número [i]. */
fun Scene.appear(i: Int): Float {
    val at = entry
    if (at >= ENTRY_MS || Motion.off) return 1f
    // Con tope, para que la última pieza no se sienta tarde.
    val t = ((at - (i * Motion.STAGGER).coerceAtMost(300)) / Motion.VERY_SLOW).coerceIn(0f, 1f)
    return Motion.overshoot().transform(t)
}

fun Modifier.appear(scene: Scene, i: Int, rise: Float = 12f, scale: Float = .1f): Modifier = graphicsLayer {
    val p = scene.appear(i)
    if (p == 1f) return@graphicsLayer
    alpha = (p * 1.6f).coerceIn(0f, 1f)
    translationY = (1f - p) * rise.dp.toPx() * Motion.amount
    scaleX = 1f - (1f - p) * scale * Motion.amount; scaleY = scaleX
}

/** Pieza que entra con la apertura [open] de una hoja o de una página, una detrás de otra. Se devuelve igual al cerrar. */
fun Modifier.follow(i: Int, rise: Float = 12f, open: () -> Float): Modifier = graphicsLayer {
    if (Motion.off) return@graphicsLayer
    val late = (i * .07f).coerceAtMost(.5f)
    val p = ((open() - late) / (1f - late)).coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * rise.dp.toPx() * Motion.amount
}

/** Cómo se mueve una página que está a [o] páginas del centro. */
fun GraphicsLayerScope.pageMove(o: Float) {
    val d = abs(o).coerceAtMost(1f)
    if (d == 0f || Motion.off) return
    val a = Motion.amount.coerceAtMost(1.5f)
    when (Prefs.pages) {
        PageStyle.Slide, PageStyle.Wave -> Unit
        PageStyle.Depth -> { scaleX = 1f - .14f * d * a; scaleY = scaleX; alpha = 1f - .7f * d }
        PageStyle.Cube -> {
            cameraDistance = 22f
            transformOrigin = TransformOrigin(if (o > 0) 0f else 1f, .5f)
            rotationY = 58f * o.coerceIn(-1f, 1f) * a
            alpha = 1f - .4f * d
        }
        PageStyle.Fade -> {
            translationX = -o * size.width
            scaleX = 1f - .06f * d * a; scaleY = scaleX
            alpha = (1f - 1.7f * d).coerceIn(0f, 1f)
        }
    }
}

/** Ola: al deslizar, cada columna llega un poco después que la anterior. */
fun Modifier.wave(scene: Scene, page: Int, column: Int, columns: Int = 4): Modifier = graphicsLayer {
    if (Motion.off || Prefs.pages != PageStyle.Wave) return@graphicsLayer
    val o = (page - scene.raw()).coerceIn(-1f, 1f)
    val late = if (o > 0) column else columns - 1 - column
    translationX = o * late * 26.dp.toPx() * Motion.amount
}

/**
 * Cambia un contenido por otro: el viejo se va rápido y el nuevo entra enfocándose.
 * [dx] y [dy] dicen hacia dónde se mueve, en dp.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun <T> Swap(state: T, modifier: Modifier = Modifier, dx: Int = 0, dy: Int = 0, scale: Float = 1f, base: Int = Motion.FAST, align: Alignment = Alignment.Center, content: @Composable (T) -> Unit) {
    AnimatedContent(
        state, modifier,
        transitionSpec = {
            if (Motion.off) fadeIn(snap()) togetherWith fadeOut(snap()) using SizeTransform(clip = false) { _, _ -> snap() }
            else {
                val k = 3f * Motion.amount
                val from = 1f - (1f - scale) * Motion.amount.coerceAtMost(1.4f)
                (fadeIn(Motion.swap(base)) + scaleIn(Motion.pop(base), from.coerceAtLeast(.05f)) +
                    slideInHorizontally(Motion.move(base)) { (dx * k).roundToInt() } + slideInVertically(Motion.move(base)) { (dy * k).roundToInt() }) togetherWith
                    (fadeOut(Motion.swap(Motion.QUICK)) + scaleOut(Motion.move(Motion.QUICK), from.coerceAtLeast(.05f)) +
                        slideOutHorizontally(Motion.move(Motion.QUICK)) { (-dx * k * .5f).roundToInt() } + slideOutVertically(Motion.move(Motion.QUICK)) { (-dy * k * .5f).roundToInt() }) using
                    SizeTransform(clip = false) { _, _ -> Motion.move(base) }
            }
        },
        contentAlignment = align, label = "cambio",
    ) { s ->
        val soft = transition.animateDp({ Motion.swap(base) }, label = "enfoque") { if (it == EnterExitState.Visible) 0.dp else 2.dp }
        androidx.compose.foundation.layout.Box(
            if (Build.VERSION.SDK_INT >= 31 && transition.isRunning && !Motion.off) Modifier.blur(soft.value, BlurredEdgeTreatment.Unbounded) else Modifier,
            propagateMinConstraints = true,
        ) { content(s) }
    }
}

const val ENTRY_MS = 1000f
