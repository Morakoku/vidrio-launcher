package app.vidrio.data

/** Qué se ve de la música en el inicio. */
enum class Show(val title: String) { Both("Reproductor y letra"), Player("Solo reproductor"), Lyrics("Solo letra") }

enum class LyricStyle(val title: String) { BitChord("BitChord"), Blur("Desenfocada"), Karaoke("Karaoke"), Words("Palabra por palabra"), Line("Una línea"), Plain("Lista") }

enum class LyricAlign(val title: String) { Start("Izquierda"), Center("Centro") }

/** Diseño de la página de música. */
enum class PlayerStyle(val title: String) { BitChord("BitChord"), Card("BitChord con carátula"), Full("Pantalla completa"), Frame("Carátula"), Disc("Disco"), Lyrics("Letra") }

enum class BarStyle(val title: String) { Line("Recta"), Wave("Onda"), Thin("Fina") }

/** Puesto de la música en el inicio. */
enum class Where(val title: String) { Top("Arriba"), Clock("Junto a la hora"), Bottom("Abajo") }

fun place(blocks: List<Pair<Block, Boolean>>, p: Where): List<Pair<Block, Boolean>> {
    val rest = blocks.filter { it.first != Block.Music }.toMutableList()
    val at = when (p) { Where.Top -> 0; Where.Clock -> rest.indexOfFirst { it.first == Block.Clock } + 1; Where.Bottom -> rest.size }
    return rest.apply { add(at, Block.Music to true) }
}
