package app.vidrio.ui

import app.vidrio.data.Show
import app.vidrio.data.Block
import androidx.compose.ui.graphics.Color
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
)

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
    )
}

val skin: Skin get() = Skins.all.firstOrNull { it.id == Prefs.skin } ?: Skins.all.first { it.id == "bitchord" }
/** Lo que se ve de la música en el inicio: lo elegido o lo del estilo. */
val cardShow: Show get() = Prefs.show ?: Show.Both
/** Esquina de los iconos: la forma elegida o la del estilo. */
val rounding: Float get() = Prefs.shape.round ?: skin.round
