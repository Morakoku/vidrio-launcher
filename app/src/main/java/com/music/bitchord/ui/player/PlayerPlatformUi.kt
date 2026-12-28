// Tomado de BitChord (https://github.com/TeamBitChord/BitChord), licencia GPL-3.0. Adaptado para Vidrio en diciembre de 2026.
package com.music.bitchord.ui.player

import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate

internal fun uptimeMillis(): Long = SystemClock.uptimeMillis()

internal val renderEffectBlurSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal val supportsLyricStripMarquee: Boolean = true

internal fun DrawScope.clipShiftedDown(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    dy: Float,
    block: DrawScope.() -> Unit,
) {
    clipRect(left = left, top = top, right = right, bottom = bottom) {
        translate(top = dy) { block() }
    }
}
