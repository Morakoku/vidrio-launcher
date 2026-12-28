package app.vidrio.data

import android.content.ComponentName

/** Los puestos del inicio. La lista guarda también los vacíos, para que cada icono se quede donde lo pusieron. */
object Board {
    private const val GAP = "hueco/"
    fun isGap(key: String) = key.startsWith(GAP)
    private fun gap(list: List<String>) = GAP + ((list.filter(::isGap).maxOfOrNull { it.removePrefix(GAP).toIntOrNull() ?: 0 } ?: 0) + 1)
    /** Cómo entra un puesto vacío en la lista de iconos: ocupa lugar y no se dibuja. */
    fun tile(key: String) = AppInfo("", ComponentName(GAP.dropLast(1), key.removePrefix(GAP)), Group.Tools, Glyph.Folder(emptyList()), system = true)

    fun without(list: List<String>, key: String): List<String> = list.map { if (it == key) gap(list) else it }

    /** Hasta [size] puestos, con vacíos al final. */
    fun pad(list: List<String>, size: Int): List<String> { var out = list; while (out.size < size) out = out + gap(out); return out }

    /**
     * Pone [key] en el puesto [to]. Si está ocupado, los demás se corren hacia el puesto vacío más cercano;
     * el que deja libre el propio icono también cuenta. Un icono agrandado ([big]) solo cambia de orden.
     */
    fun put(list: List<String>, key: String, to: Int, big: Boolean = false): List<String> {
        val from = list.indexOf(key)
        if (from == to) return list
        if (big && from >= 0) return (list - key).toMutableList().apply { add(to.coerceIn(0, size), key) }
        val out = pad(if (from >= 0) without(list, key) else list, to + 1).toMutableList()
        if (!isGap(out[to])) {
            val free = out.indices.filter { isGap(out[it]) }.minByOrNull { kotlin.math.abs(it - to) } ?: out.size.also { out += gap(out) }
            if (free > to) for (i in free downTo to + 1) out[i] = out[i - 1] else for (i in free until to) out[i] = out[i + 1]
        }
        out[to] = key
        return out
    }

    private const val WIDGET = "widget/"
    fun widget(id: Int) = WIDGET + id
    fun isWidget(key: String) = key.startsWith(WIDGET)
    fun widgetId(key: String): Int = key.removePrefix(WIDGET).toIntOrNull() ?: -1

    private class Spot(val key: String, val col: Int, val row: Int, val size: Span) {
        fun hits(o: Spot) = col < o.col + o.size.w && o.col < col + size.w && row < o.row + o.size.h && o.row < row + size.h
    }
    private fun spots(list: List<String>, span: (String) -> Span, cols: Int, rows: Int) =
        pack(list.map(span), rows, cols).map { Spot(list[it.index], it.col, it.row, it.size) }.filterNot { isGap(it.key) }

    /** La lista que, acomodada en orden, deja cada cosa justo en su puesto: los vacíos de antes van escritos. */
    private fun write(all: List<Spot>, cols: Int): List<String> {
        val out = ArrayList<String>()
        val used = HashSet<Int>()
        val left = all.associateByTo(HashMap()) { it.row * cols + it.col }
        var n = 0; var gaps = 0
        while (left.isNotEmpty()) {
            val s = left.remove(n)
            if (s != null) { out += s.key; for (y in 0 until s.size.h) for (x in 0 until s.size.w) used += n + y * cols + x }
            else if (n !in used) out += GAP + ++gaps
            n++
        }
        return out
    }

    /** El hueco libre más cercano a ese puesto. */
    private fun near(all: List<Spot>, key: String, size: Span, col: Int, row: Int, cols: Int, rows: Int): Spot? =
        (0..rows - size.h).flatMap { r -> (0..cols - size.w).map { c -> Spot(key, c, r, size) } }
            .filter { s -> all.none(s::hits) }.minByOrNull { (it.col - col) * (it.col - col) + (it.row - row) * (it.row - row) }

    /** Pone [key] en ese puesto sin mover lo demás; lo que estorba pasa al hueco más cercano. Nulo si no cabe todo. */
    fun arrange(list: List<String>, span: (String) -> Span, key: String, size: Span, col: Int, row: Int, cols: Int, rows: Int): List<String>? {
        val s = if (size.w > cols) size.copy(w = cols) else size
        if (s.h > rows) return null
        val others = spots(list, span, cols, rows).filter { it.key != key }
        var me = Spot(key, col.coerceIn(0, cols - s.w), row.coerceIn(0, rows - s.h), s)
        var hit = others.filter(me::hits)
        // Un icono no empuja a un widget: se pone al lado.
        if (s.one && hit.any { !it.size.one }) { me = near(others, key, s, me.col, me.row, cols, rows) ?: return null; hit = emptyList() }
        val now = (others - hit.toSet() + me).toMutableList()
        for (h in hit.sortedByDescending { it.size.w * it.size.h }) now += near(now, h.key, h.size, h.col, h.row, cols, rows) ?: return null
        return write(now, cols)
    }

    /** Saca [key] y deja libres todos sus puestos. */
    fun lift(list: List<String>, span: (String) -> Span, key: String, cols: Int, rows: Int): List<String> = write(spots(list, span, cols, rows).filter { it.key != key }, cols)

    /** Pone [key] en el primer hueco donde quepa; nulo si no hay. */
    fun add(list: List<String>, span: (String) -> Span, key: String, size: Span, cols: Int, rows: Int): List<String>? {
        val s = if (size.w > cols) size.copy(w = cols) else size
        val all = spots(list, span, cols, rows)
        for (r in 0..rows - s.h) for (c in 0..cols - s.w) { val me = Spot(key, c, r, s); if (all.none(me::hits)) return write(all + me, cols) }
        return null
    }
}
