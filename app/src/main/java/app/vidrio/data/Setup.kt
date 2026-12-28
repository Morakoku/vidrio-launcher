package app.vidrio.data

/** Piezas del inicio. Se prenden, se apagan y se ordenan. */
enum class Block(val title: String) { Clock("Hora y fecha"), Gap("Espacio libre"), Icons("Iconos"), Music("Música y letra"), Search("Buscador") }

/** Forma de los iconos; sin [round], la del estilo. */
enum class IconShape(val title: String, val round: Float?) { Skin("Del estilo", null), Circle("Círculo", .5f), Soft("Suave", .29f), Square("Cuadrado", .1f) }

enum class Gesture(val title: String, val first: Act) { Up("Deslizar hacia arriba", Act.Apps), Down("Deslizar hacia abajo", Act.Search), Double("Tocar dos veces", Act.None) }

/** Lo que puede hacer un gesto. */
enum class Act(val title: String) { None("Nada"), Apps("Aplicaciones"), Search("Buscar en internet"), Notices("Ver notificaciones"), Music("Página de música"), Play("Reproducir o pausar"), Options("Opciones") }

/** Medidas de la cuadrícula. En 0, las del estilo. */
data class Grid(val columns: Int = 0, val rows: Int = 0, val drawer: Int = 0, val dock: Int = 4, val size: Float = 1f)

/** Todos los bloques en orden, con lo que está prendido. Sin nada guardado, los del estilo. */
fun blocksOf(saved: List<String>, base: List<Block>): List<Pair<Block, Boolean>> {
    val now = if (saved.isEmpty()) base.map { it to true }
    else saved.mapNotNull { s -> Block.entries.firstOrNull { it.name == s.removePrefix("-") }?.let { it to !s.startsWith("-") } }.distinctBy { it.first }
    return now + Block.entries.filter { b -> now.none { it.first == b } }.map { it to false }
}
