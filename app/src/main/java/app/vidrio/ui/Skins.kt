package app.vidrio.ui

import app.vidrio.data.Show
import app.vidrio.data.Block
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.pow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.vidrio.data.Prefs

/** Todo lo que cambia entre un estilo y otro. Para sumar uno basta con agregarlo a [Skins.all]. */
data class Skin(
    val id: String,
    val title: String,
    /** Lado de un icono normal, su esquina (0,5 es un círculo) y cuánto ocupa el dibujo. */
    val unit: Dp, val round: Float, val mark: Float,
    /** Icono de color dentro de un marco blanco, y dibujos con degradado plateado. */
    val framed: Boolean, val silver: Boolean,
    val columns: Int, val rows: Int,
    /** Bloques del inicio, de arriba abajo. */
    val blocks: List<Block>,
    /** Cuánto sale el globo rojo de la esquina del icono. */
    val badgeOut: Dp,
    val fill: Color, val line: Color,
    val dockTint: Color, val dockRadius: Dp, val dockPad: Dp,
    /** Dibujos de la barra sin fondo propio. */
    val dockBare: Boolean,
    val smoke: Color, val sheetRadius: Dp, val shade: Color,
    /** Color de lo encendido, su perilla y el texto que va sobre blanco. */
    val accent: Color, val knob: Color, val onWhite: Color,
    /** La foto se derrite hacia abajo en sus propios colores. */
    val melts: Boolean,
    /** Hora y letra grandes, abajo y sin tarjeta; aplicaciones con título y fichas. */
    val poster: Boolean,
    /** Color de la hora y la fecha. */
    val ink: Color = Color.White,
    /** La hora del inicio: dónde va, su letra (nula: la del celular), su grosor y su tamaño. */
    val clock: ClockAt = if (poster) ClockAt.Left else ClockAt.Split,
    val face: FontFamily? = null, val heft: FontWeight = if (poster) FontWeight.SemiBold else FontWeight.Medium, val hour: Float = if (poster) 72f else 64f,
    /** Foto e iconos sin color, y cuánto se oscurece la foto. */
    val gray: Boolean = false, val veil: Float = 0f,
    /** Siempre toma los colores del fondo, también en los iconos. */
    val alive: Boolean = false,
    /** Color de los dibujos del launcher. */
    val pen: Color = Color.White,
) {
    /** El mismo estilo con los tonos de [t]. Lo oscuro sigue oscuro y lo claro, claro, para que todo se lea igual. */
    fun tinted(t: Color): Skin {
        // Una foto sin color deja el estilo como es.
        if (t == Color.White) return this
        val hue = FloatArray(3).also { android.graphics.Color.colorToHSV(t.toArgb(), it) }[0]
        fun mix(c: Color, soft: Float) = Color.hsv(hue, soft, (maxOf(c.red, c.green, c.blue) + .09f).coerceAtMost(1f), c.alpha)
        return copy(
            dockTint = mix(dockTint, if (poster) .5f else .25f), smoke = mix(smoke, .5f), shade = mix(shade, .6f),
            accent = Color.hsv(hue, .65f, .68f), knob = Color.White, onWhite = Color.hsv(hue, .8f, .42f), ink = t,
            fill = if (alive) Color.hsv(hue, .55f, .34f, .92f) else fill, pen = if (alive) Color.hsv(hue, .2f, 1f) else pen,
        )
    }
}

enum class ClockAt { Split, Left, Center }

/** Letras que ya trae Android; si a un celular le falta la angosta, usa la suya. */
val Tall = FontFamily(Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold))

object Skins {
    val all = listOf(
        Skin(
            "infinix", "Infinix", unit = 52.dp, round = .29f, mark = .84f, framed = true, silver = true, columns = 5, rows = 2, blocks = listOf(Block.Clock, Block.Gap, Block.Icons, Block.Music), badgeOut = 5.dp,
            fill = Color(0x24FFFFFF), line = Color(0x3DFFFFFF), dockTint = Color(0x2EFFFFFF), dockRadius = 30.dp, dockPad = 15.dp, dockBare = false,
            smoke = Color(0x8C1A1A1C), sheetRadius = 30.dp, shade = Color(0x5C000000),
            accent = Color(0xFF4A7CF0), knob = Color.White, onWhite = Color(0xFF4A7CF0), melts = false, poster = false,
        ),
        Skin(
            "bitchord", "BitChord", unit = 58.dp, round = .5f, mark = .74f, framed = false, silver = false, columns = 4, rows = 2, blocks = listOf(Block.Gap, Block.Clock, Block.Icons, Block.Music), badgeOut = (-1).dp,
            fill = Color(0x24FFFFFF), line = Color(0x1AFFFFFF), dockTint = Color(0x80101012), dockRadius = 50.dp, dockPad = 5.dp, dockBare = true,
            smoke = Color(0xB3111113), sheetRadius = 38.dp, shade = Color(0x80000000),
            accent = Color.White, knob = Color(0xFF111113), onWhite = Color(0xFF111113), melts = true, poster = true,
        ),
        // Negro de verdad: en una pantalla AMOLED esas partes quedan apagadas.
        Skin(
            "noche", "Noche", unit = 54.dp, round = .5f, mark = .7f, framed = false, silver = false, columns = 4, rows = 2, blocks = listOf(Block.Clock, Block.Gap, Block.Icons, Block.Music), badgeOut = 0.dp,
            fill = Color(0xFF131315), line = Color(0x1FFFFFFF), dockTint = Color(0xFF000000), dockRadius = 40.dp, dockPad = 12.dp, dockBare = false,
            smoke = Color(0xFA050506), sheetRadius = 32.dp, shade = Color(0xA6000000),
            accent = Color.White, knob = Color.Black, onWhite = Color.Black, melts = false, poster = false,
            clock = ClockAt.Center, heft = FontWeight.Light, hour = 84f, veil = .5f,
        ),
        Skin(
            "revista", "Revista", unit = 56.dp, round = .2f, mark = .76f, framed = false, silver = false, columns = 4, rows = 2, blocks = listOf(Block.Clock, Block.Gap, Block.Icons, Block.Music), badgeOut = 4.dp,
            fill = Color(0x40F3E9D8), line = Color(0x33F3E9D8), dockTint = Color(0x59F3E9D8), dockRadius = 24.dp, dockPad = 13.dp, dockBare = false,
            smoke = Color(0xCC241F1A), sheetRadius = 22.dp, shade = Color(0x73140F0A),
            accent = Color(0xFFF3E9D8), knob = Color(0xFF241F1A), onWhite = Color(0xFF3A3027), melts = false, poster = false,
            ink = Color(0xFFFBF5EA), clock = ClockAt.Left, face = FontFamily.Serif, heft = FontWeight.Normal, hour = 92f,
        ),
        Skin(
            "gris", "Blanco y negro", unit = 54.dp, round = .5f, mark = .74f, framed = false, silver = false, columns = 5, rows = 2, blocks = listOf(Block.Gap, Block.Clock, Block.Icons, Block.Music), badgeOut = 0.dp,
            fill = Color(0x33FFFFFF), line = Color(0x40FFFFFF), dockTint = Color(0x73000000), dockRadius = 40.dp, dockPad = 12.dp, dockBare = false,
            smoke = Color(0xCC101010), sheetRadius = 28.dp, shade = Color(0x80000000),
            accent = Color.White, knob = Color.Black, onWhite = Color.Black, melts = false, poster = false,
            clock = ClockAt.Left, heft = FontWeight.Black, hour = 80f, gray = true, veil = .12f,
        ),
        Skin(
            "colores", "Colores", unit = 58.dp, round = .5f, mark = .72f, framed = false, silver = false, columns = 4, rows = 2, blocks = listOf(Block.Clock, Block.Gap, Block.Icons, Block.Music), badgeOut = (-1).dp,
            fill = Color(0xE6303036), line = Color(0x14FFFFFF), dockTint = Color(0xCC26262B), dockRadius = 32.dp, dockPad = 13.dp, dockBare = false,
            smoke = Color(0xE61C1C20), sheetRadius = 34.dp, shade = Color(0x73000000),
            accent = Color(0xFF4A7CF0), knob = Color.White, onWhite = Color(0xFF26262B), melts = false, poster = false,
            clock = ClockAt.Left, heft = FontWeight.Normal, hour = 70f, alive = true,
        ),
        Skin(
            "compacto", "Compacto", unit = 47.dp, round = .24f, mark = .8f, framed = false, silver = false, columns = 6, rows = 3, blocks = listOf(Block.Clock, Block.Gap, Block.Icons, Block.Music), badgeOut = 4.dp,
            fill = Color(0x59000000), line = Color(0x1FFFFFFF), dockTint = Color(0x80000000), dockRadius = 20.dp, dockPad = 10.dp, dockBare = false,
            smoke = Color(0xD9141416), sheetRadius = 20.dp, shade = Color(0x73000000),
            accent = Color(0xFFE39A2D), knob = Color.White, onWhite = Color(0xFF8A5510), melts = false, poster = false,
            clock = ClockAt.Left, face = Tall, heft = FontWeight.Bold, hour = 104f,
        ),
    )
}

/** El color que más se nota en el fondo, ya aclarado; blanco si no tiene. */
var wallTint by mutableStateOf(Color.White)
/** Se arma una sola vez por cambio: se consulta en cada pieza que se dibuja. */
val skin: Skin by derivedStateOf {
    val s = Skins.all.firstOrNull { it.id == Prefs.skin } ?: Skins.all.first { it.id == "bitchord" }
    if (Prefs.tinted || s.alive) s.tinted(wallTint) else s
}
private val Ash = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
/** Quita el color de las imágenes cuando el estilo es en blanco y negro. */
val ash: ColorFilter? get() = if (skin.gray) Ash else null
fun ashen(c: Int): Color = if (skin.gray) Color(c).luminance().let { Color(it.pow(.4545f), it.pow(.4545f), it.pow(.4545f)) } else Color(c)
/** Lo que se ve de la música en el inicio: lo elegido o lo del estilo. */
val cardShow: Show get() = Prefs.show ?: Show.Both
/** Esquina de los iconos: la forma elegida o la del estilo. */
val rounding: Float get() = Prefs.shape.round ?: skin.round
