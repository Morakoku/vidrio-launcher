package app.vidrio.ui

import app.vidrio.music.shown
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.vidrio.data.LyricAlign
import app.vidrio.data.LyricStyle
import app.vidrio.data.Prefs
import app.vidrio.music.LyricLine
import app.vidrio.music.MusicState

/** Texto de la letra: tamaño, alineación y sombra elegidos. */
fun lyricText(big: Boolean, k: Float = 1f): TextStyle {
    val s = (if (big) 27f else 19f) * Prefs.lyricSize * k
    return TextStyle(
        lyricColor, s.sp, if (big) FontWeight.Bold else FontWeight.SemiBold, letterSpacing = (-.02).em, lineHeight = (s * 1.2f).sp,
        textAlign = if (Prefs.lyricAlign == LyricAlign.Center) TextAlign.Center else TextAlign.Start, shadow = Shadow(Color(0x59000000), Offset(0f, 2f), 10f),
    )
}

val lyricColor: Color get() = if (Prefs.lyricTint) MusicState.tint else Color.White

/** Karaoke, palabra por palabra y una línea: solo se ve lo que se canta en ese momento. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowLyrics(lines: List<LyricLine>, index: Int, sung: Int, modifier: Modifier, big: Boolean) {
    val center = Prefs.lyricAlign == LyricAlign.Center
    val style = Prefs.lyricStyle
    Box(modifier.fillMaxSize().clipToBounds(), if (center) Alignment.Center else Alignment.CenterStart) {
        Swap(index.coerceIn(lines.indices), Modifier.fillMaxWidth(), dy = 9, scale = .94f, base = Motion.MEDIUM, align = if (center) Alignment.Center else Alignment.CenterStart) { i ->
            val line = lines.getOrNull(i) ?: return@Swap
            val done = if (i == index) sung else line.shown.length
            val text = lyricText(big, 1.12f)
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(if (big) 12.dp else 6.dp)) {
                when (style) {
                    LyricStyle.Words -> FlowRow(
                        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = line.shown },
                        if (center) Arrangement.spacedBy((text.fontSize.value * .26f).dp, Alignment.CenterHorizontally) else Arrangement.spacedBy((text.fontSize.value * .26f).dp),
                    ) {
                        var at = 0
                        line.shown.split(' ').forEach { w ->
                            val start = at; at += w.length + 1
                            // La primera entra con la línea; las demás, cuando se cantan.
                            val on by animateFloatAsState(if (start == 0 || done > start) 1f else 0f, Motion.pop(Motion.SLOW), label = "palabra")
                            BasicText(w, Modifier.graphicsLayer {
                                alpha = (.16f + .84f * on).coerceIn(0f, 1f)
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (center) .5f else 0f, .5f)
                                translationY = (1f - on) * 9.dp.toPx() * Motion.amount
                                val s = 1f - .1f * (1f - on) * Motion.amount; scaleX = s; scaleY = s
                            }, style = text)
                        }
                    }
                    LyricStyle.Line -> BasicText(line.shown, Modifier.fillMaxWidth(), style = text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    else -> {
                        BasicText(buildAnnotatedString {
                            append(line.shown.take(done))
                            withStyle(SpanStyle(Color.White.copy(.36f))) { append(line.shown.drop(done)) }
                        }, Modifier.fillMaxWidth(), style = text, maxLines = 3)
                        lines.getOrNull(i + 1)?.let { BasicText(it.shown, Modifier.fillMaxWidth(), style = lyricText(big, .74f).copy(color = Color.White.copy(.5f)), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}

/** El color más vivo de la carátula, aclarado para que se lea. */
fun tintOf(src: Bitmap): Color {
    val b = Bitmap.createScaledBitmap(src, 14, 14, true)
    val hsv = FloatArray(3); val best = floatArrayOf(0f, 0f, 0f)
    for (y in 0 until 14) for (x in 0 until 14) {
        android.graphics.Color.colorToHSV(b.getPixel(x, y), hsv)
        if (hsv[1] * hsv[2] > best[1] * best[2]) hsv.copyInto(best)
    }
    // Una carátula en blanco y negro no tiene color que sacar.
    if (best[1] * best[2] < .12f) return Color.White
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(best[0], best[1].coerceIn(.25f, .5f), 1f)))
}

/** Suma al giro mientras suena; al pausar frena de a poco, como un plato de verdad. */
@Composable
fun rememberSpin(playing: Boolean): () -> Float {
    val angle = remember { mutableStateOf(0f) }
    var speed by remember { mutableStateOf(0f) }
    if (!Motion.off) LaunchedEffect(playing) {
        var last = 0L
        while (playing || speed > .002f) androidx.compose.runtime.withFrameMillis { t ->
            val dt = if (last == 0L) 0f else (t - last).coerceAtMost(50).toFloat()
            last = t
            speed += ((if (playing) .022f else 0f) - speed) * (dt / 450f)
            angle.value = (angle.value + speed * dt * Prefs.moves.speed) % 360f
        }
    }
    return { angle.value }
}
