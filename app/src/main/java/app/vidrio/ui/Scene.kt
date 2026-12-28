package app.vidrio.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize

/** Lo que comparten las páginas. */
@Stable
class Scene {
    var walls by mutableStateOf<Walls?>(null)
    /** Colores de la carátula, para los menús que se abren sobre la música. */
    var glow by mutableStateOf<ImageBitmap?>(null)
    var size by mutableStateOf(IntSize.Zero)
    /** Página con decimales: 0 música, 1 inicio, 2 aplicaciones. */
    var pos: () -> Float = { 1f }
    /** Lo mismo contando cada página del inicio: 0 música, 1 la principal, 2 la siguiente… y al final las aplicaciones. */
    var raw: () -> Float = { pos() }
    /** 0 cerrado, 1 buscador abierto. */
    var search: () -> Float = { 0f }
    /** Milisegundos desde que apareció el inicio; al llegar a [ENTRY_MS] todo está en su puesto. */
    var entry by mutableFloatStateOf(ENTRY_MS)
    /** Dónde estaba el icono que se tocó: de ahí sale su carpeta. */
    var tapped: androidx.compose.ui.geometry.Rect? = null
    var coverZoom by mutableFloatStateOf(0f)

    /** El inicio entra pieza por pieza. */
    suspend fun playEntry() {
        if (Motion.off) { entry = ENTRY_MS; return }
        try {
            animate(0f, ENTRY_MS, animationSpec = tween(Motion.ms(ENTRY_MS.toInt()), easing = LinearEasing)) { v, _ -> entry = v }
        } finally { entry = ENTRY_MS }
    }

    /** Cuánto se ve el fondo borroso: en las aplicaciones y al buscar. */
    fun deep(): Float = maxOf((pos() - 1f).coerceIn(0f, 1f), search())
    fun wallShift(density: Float): Float = (1f - pos()) * Wallpaper.MARGIN_DP * 0.9f * density
}
