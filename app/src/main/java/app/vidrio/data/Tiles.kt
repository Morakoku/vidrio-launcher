package app.vidrio.data

/** Tamaño de un icono del inicio, en puestos de la cuadrícula. */
enum class TileSize(val title: String, val w: Int, val h: Int) {
    One("Normal", 1, 1), Wide("Ancho", 2, 1), Tall("Alto", 1, 2), Big("Grande", 2, 2);
    val span get() = Span(w, h)
}

/** Puestos que ocupa algo del inicio. Un widget ([soft]) se achica de a poco; un icono vuelve de una vez a su tamaño normal. */
data class Span(val w: Int, val h: Int, val soft: Boolean = false) {
    val one get() = w == 1 && h == 1
    fun less() = when { !soft -> Span(1, 1); h > 1 -> copy(h = h - 1); else -> copy(w = w - 1) }
}

data class Place(val index: Int, val col: Int, val row: Int, val size: Span)

/** Acomoda todo en orden, cada cosa en el primer hueco donde cabe. Si no cabe en [maxRows], achica lo último agrandado. */
fun pack(sizes: List<Span>, maxRows: Int, cols: Int = 5): List<Place> {
    val now = sizes.map { if (it.w > cols) it.copy(w = cols) else it }.toMutableList()
    while (true) {
        val used = HashSet<Pair<Int, Int>>()
        val out = now.mapIndexed { i, s ->
            var n = 0
            while (true) {
                val r = n / cols; val c = n % cols
                val cells = (0 until s.h).flatMap { y -> (0 until s.w).map { x -> c + x to r + y } }
                if (c + s.w <= cols && cells.none { it in used }) { used += cells; return@mapIndexed Place(i, c, r, s) }
                n++
            }
            @Suppress("UNREACHABLE_CODE") error("sin puesto")
        }
        val big = now.indexOfLast { !it.one }
        if (big < 0 || (used.maxOfOrNull { it.second } ?: 0) < maxRows) return out
        now[big] = now[big].less()
    }
}
