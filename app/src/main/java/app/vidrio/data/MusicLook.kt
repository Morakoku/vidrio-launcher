package app.vidrio.data

/** Qué se ve de la música en el inicio. */
enum class Show(val title: String) { Both("Reproductor y letra"), Player("Solo reproductor"), Lyrics("Solo letra") }

enum class LyricStyle(val title: String) { BitChord("BitChord"), Blur("Desenfocada"), Karaoke("Karaoke"), Words("Palabra por palabra"), Line("Una línea"), Plain("Lista") }

enum class LyricAlign(val title: String) { Start("Izquierda"), Center("Centro") }

/** Diseño de la página de música. */
enum class PlayerStyle(val title: String) { BitChord("BitChord"), Card("BitChord con carátula"), Full("Pantalla completa"), Frame("Carátula"), Disc("Disco"), Lyrics("Letra") }

enum class BarStyle(val title: String) { Line("Recta"), Wave("Onda"), Thin("Fina") }
