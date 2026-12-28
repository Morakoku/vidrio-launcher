// Tomado de BitChord (https://github.com/TeamBitChord/BitChord), licencia GPL-3.0. Adaptado para Vidrio en diciembre de 2026.
package com.music.bitchord.ui.player

import com.music.bitchord.ui.graphics.FADE_CURVE_STOPS
import com.music.bitchord.ui.graphics.smootherStep
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp

/** The player's side margin. Scrollable panels reach back across it. */
internal val PLAYER_GUTTER = 30.dp

internal val THUMB_SIZE = 54.dp

internal val HEADER_HEIGHT = 60.dp

internal val ART_TITLE_GAP = 20.dp

/** The breathing room above the sleeve, needed twice: once to apply, once to measure past. */
internal val ART_BOX_TOP_PAD = 8.dp

/**
 * Share of the motion-artwork banner's height given over to its dissolve.
 *
 * Generous on purpose: the banner has no card edge to stop at, so anything
 * short enough to still be reading as artwork where it ends reads as a picture
 * that was cut off rather than one that ran out.
 */
internal const val HERO_FADE_FRACTION = 0.42f

/**
 * How far a tall screen is allowed to push the transport from the blocks either
 * side of it.
 *
 * The spare height has to land somewhere, and above and below the play button is
 * where it reads as room rather than as a hole. Past this it stops reading as one
 * group of controls, so the rest goes back to the artwork block.
 */
internal val CONTROL_GAP_SPREAD_MAX = 24.dp

/** Height over width of a still cover under the 3:4 cover art setting: a 3:4 animated cover's frame. */
internal const val PORTRAIT_COVER_HEIGHT_RATIO = 4f / 3f

internal val PortraitClipScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    0.40f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.70f),
)

/**
 * The curve and duration those three poses move between — an ease-out cubic
 * over 500ms rather than a spring. A spring reads wrong for a press-and-release
 * gesture specifically: it visibly lags a quick scrub and keeps settling after
 * the finger has already lifted.
 *
 * The phone layout keeps its own bouncy spring ([artScale]) — it is answering a
 * different thing there, a sleeve that also collapses into a header, and the
 * bounce is the signature.
 */
internal val ArtworkScaleEasing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)

/**
 * How often the legacy mesh re-reads the colours of a playing Canvas clip.
 *
 * Every three seconds, with the mesh's own fade easing each read into the last
 * so the backdrop arrives at its new colour rather than cutting to it. The read is
 * the expensive half — a texture readback off the GPU — and this is the number
 * that decides how many of them there are; the fade is the cheap half and is
 * over well inside the gap, which leaves the backdrop still for most of it.
 */
internal const val MESH_REFRESH_MS = 3_000L

/** How long the player stands under the lyrics untouched before standing down. */
internal const val LYRICS_CONTROLS_IDLE_MS = 5_000L

/** The same bottom feather for the sleeve and a still drawn below the hero host. */
internal fun Modifier.artworkBottomFade(shown: () -> Float, fraction: () -> Float): Modifier = drawWithContent {
    drawContent()
    val share = shown()
    if (share > 0f) {
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                    val t = i / FADE_CURVE_STOPS.toFloat()
                    t to Color.Black.copy(alpha = 1f - share * smootherStep(t))
                },
                startY = size.height * (1f - fraction()),
                endY = size.height,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
}
