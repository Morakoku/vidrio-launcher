package app.vidrio.ui

import app.vidrio.data.Block
import app.vidrio.data.Board
import app.vidrio.data.Folder
import app.vidrio.data.Prefs
import app.vidrio.data.Span
import app.vidrio.data.TileSize
import app.vidrio.data.blocksOf
import app.vidrio.data.pack

/** Las páginas del inicio: qué hay en cada puesto y cómo se cambia. La 0 es la principal. */
object Homes {
    const val MOST = 6
    private const val ALL = 12
    /** Widgets que caben en un mismo puesto. */
    const val STACK = 5

    /** Filas que caben en la principal y en las demás; las anota la página al dibujarse. */
    var fitMain = ALL
    var fitPage = ALL
    /** Medida de un puesto, en dp. */
    var cellW = 72f
    var cellH = 84f
    /** La última página del inicio que se vio: ahí caen las cosas nuevas. */
    var last = 0
    /** El último toque cayó sobre un widget, y si ese widget tiene una lista que se desliza. */
    var onWidget = false
    var onList = false

    fun fit(i: Int): Int = if (i == 0) minOf(fitMain, 6) else fitPage
    /** La principal muestra las filas elegidas; las demás se llenan enteras. */
    fun rows(i: Int): Int = if (i == 0) minOf(homeRows, fit(0)) else fit(i)
    fun span(key: String): Span = Prefs.widgets[key] ?: (Prefs.sizes[key] ?: TileSize.One).span
    fun multi(list: List<String>) = list.any { !span(it).one }
    fun at(key: String): Int = Prefs.boards.indexOfFirst { key in it }
    fun height(list: List<String>, i: Int): Int = pack(list.map(::span), fit(i), homeColumns).maxOfOrNull { it.row + it.size.h } ?: 0

    /** Lo que se ve de una página; lo demás queda guardado detrás hasta que la cuadrícula crezca. */
    fun base(i: Int): List<String> {
        val all = Prefs.boards.getOrNull(i) ?: return emptyList()
        val list = all.take(homeColumns * rows(i))
        if (!multi(list)) return list
        // Un icono agrandado puede empujar a los demás a otra fila: se ven mientras quepan.
        val rows = fit(i)
        val sizes = list.map(::span)
        val n = pack(sizes, Int.MAX_VALUE, homeColumns).firstOrNull { it.row + it.size.h > rows }?.index ?: return list
        // Si lo que no cabe es un widget, se muestra más pequeño antes que esconderlo.
        val more = pack(sizes.take(n + 1), rows, homeColumns)
        return list.take(if (!sizes[n].one && more.all { it.row + it.size.h <= rows } && more.dropLast(1).all { it.size == sizes[it.index] || sizes[it.index].w > homeColumns }) n + 1 else n)
    }

    /** Guarda lo que se ve de una página, con más filas en la principal si hacen falta. */
    fun store(i: Int, next: List<String>, seen: Int = base(i).size) {
        val rest = Prefs.boards[i].drop(seen) - next.toSet()
        val need = height(next, i)
        if (i == 0 && need > rows(0)) Prefs.saveGrid(Prefs.grid.copy(rows = need))
        if (rest.none { !Board.isGap(it) }) { Prefs.saveBoard(i, next); return }
        // Vacíos hasta llenar lo visible, para que lo guardado siga detrás.
        val cells = next.sumOf { span(it).run { w * h } }
        Prefs.saveBoard(i, Board.pad(next, next.size + (homeColumns * rows(i) - cells).coerceAtLeast(0)) + rest.filterNot(Board::isGap))
    }

    /** Vacía el puesto sin olvidar el tamaño. */
    fun lift(key: String) {
        val i = at(key); if (i < 0) return
        val b = base(i)
        if (key !in b || !multi(b)) Prefs.saveBoard(i, Board.without(Prefs.boards[i], key)) else store(i, Board.lift(b, ::span, key, homeColumns, fit(i)))
    }
    fun remove(key: String) { lift(key); if (Board.isWidget(key)) forget(key) }

    /** El widget y los que van detrás de él. */
    fun stack(key: String): List<String> = listOf(key) + Prefs.stacks[key].orEmpty()
    /** Suelta un widget con toda su pila, esté donde esté. */
    fun forget(key: String) {
        Prefs.saveWidgets(Prefs.widgets - stack(key).toSet())
        Prefs.saveStacks((Prefs.stacks - key).mapValues { it.value - key })
        if (key in Prefs.swipes.values) Prefs.saveSwipes(Prefs.swipes.filterValues { it != key })
    }
    fun stackOn(root: String, key: String) {
        val size = Prefs.widgets[root] ?: return
        Prefs.saveWidgets(Prefs.widgets + (key to size))
        Prefs.saveStacks(Prefs.stacks + (root to Prefs.stacks[root].orEmpty() + key))
    }
    /** Saca uno de la pila. Devuelve el que queda de primero. */
    fun unstack(root: String, key: String): String {
        val next = Prefs.stacks[root]?.firstOrNull() ?: return root
        if (key != root) { forget(key); return root }
        val size = Prefs.widgets[root]
        if (size != null) Prefs.saveWidgets(Prefs.widgets + (next to size))
        replace(root, next)
        Prefs.saveStacks(Prefs.stacks - root + (next to Prefs.stacks[root].orEmpty().drop(1)))
        Prefs.saveWidgets(Prefs.widgets - root)
        return next
    }

    /** Lo que abre un icono al deslizar hacia arriba; nulo, nada. */
    fun swipe(app: String, to: String?) {
        val old = Prefs.swipes[app]
        Prefs.saveSwipes(if (to == null) Prefs.swipes - app else Prefs.swipes + (app to to))
        if (old != null && old != to && Board.isWidget(old)) Prefs.saveWidgets(Prefs.widgets - old)
    }

    /** Cambia uno por otro en el mismo puesto. */
    fun replace(old: String, new: String) {
        val i = at(old); if (i < 0) return
        if (!span(old).one) Prefs.saveSizes(Prefs.sizes - old + (new to (Prefs.sizes[old] ?: TileSize.One)))
        Prefs.saveBoard(i, Prefs.boards[i].map { if (it == old) new else it })
    }

    /** Las aplicaciones de la carpeta vuelven al inicio: la primera a su puesto y las demás a los huecos. */
    fun unfold(f: Folder) {
        val i = at(f.key); if (i < 0) return
        val apps = f.apps.filter { at(it) < 0 }
        if (apps.isEmpty()) return remove(f.key)
        replace(f.key, apps[0])
        apps.drop(1).forEach { add(it, i) }
    }

    /** Pone algo en la primera página con sitio desde [from]; si ninguna tiene, abre otra. Devuelve la página, o -1. */
    fun add(key: String, from: Int = last): Int {
        val size = span(key)
        fun put(i: Int, rows: Int) = Board.add(base(i), ::span, key, size, homeColumns, rows)
        val pages = Prefs.boards.indices.toList()
        for (i in pages.filter { it >= from } + pages.filter { it < from }) {
            if (i == 0 && !iconsOn) continue
            val next = put(i, maxOf(rows(i), height(base(i), i))) ?: put(i, fit(i)) ?: continue
            store(i, next); return i
        }
        if (Prefs.boards.size >= MOST) return -1
        Prefs.saveExtra(Prefs.extra + listOf(listOf(key)))
        return Prefs.extra.size
    }

    /** Cambia el tamaño sin moverlo de su puesto. Falso si no cabe. */
    fun resize(key: String, size: Span): Boolean {
        val i = at(key); if (i < 0) return false
        val b = base(i)
        val p = pack(b.map(::span), fit(i), homeColumns).firstOrNull { b[it.index] == key } ?: return false
        val next = Board.arrange(b, ::span, key, size, p.col, p.row, homeColumns, fit(i)) ?: return false
        if (Board.isWidget(key)) Prefs.saveWidgets(Prefs.widgets + (key to size.copy(soft = true)))
        else Prefs.saveSizes(Prefs.sizes + (key to TileSize.entries.first { it.w == size.w && it.h == size.h }))
        store(i, next, b.size)
        return true
    }

    /** Quita las páginas que quedaron vacías, menos las que ya lo estaban. */
    fun tidy(blank: Set<Int>): List<Int> {
        val gone = Prefs.extra.indices.filter { Prefs.extra[it].isEmpty() && it + 1 !in blank }
        if (gone.isNotEmpty()) Prefs.saveExtra(Prefs.extra.filterIndexed { i, _ -> i !in gone })
        return gone.map { it + 1 }
    }

    val iconsOn: Boolean get() = blocksOf(Prefs.blocks, skin.blocks).any { it.first == Block.Icons && it.second }
}
