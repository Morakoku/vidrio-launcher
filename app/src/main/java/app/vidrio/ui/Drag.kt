package app.vidrio.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import app.vidrio.data.AppInfo
import app.vidrio.data.Board
import app.vidrio.data.Folders
import app.vidrio.data.Prefs
import app.vidrio.data.pack
import kotlin.math.hypot
import kotlin.math.roundToInt

/** El icono que se lleva en el dedo y a dónde caería si se soltara ya. */
class Drag {
    var app by mutableStateOf<AppInfo?>(null); private set
    var from = Spot.Home; private set
    /** La página del inicio sobre la que está el dedo, y de la que salió. */
    var page by mutableIntStateOf(0)
    private var start = 0
    /** Páginas que ya estaban vacías al empezar. */
    private var blank: Set<Int>? = null
    /** Dónde está el dedo, en la pantalla entera. */
    var at by mutableStateOf(Offset.Zero)
    var moved by mutableStateOf(false)
    /** Ya se soltó y va camino a su puesto. */
    var landing by mutableStateOf(false)
    /** El icono con el que haría una carpeta. */
    var folder by mutableStateOf<String?>(null)
    private var extra by mutableIntStateOf(0)

    // Los llenan el inicio y la barra al acomodarse.
    private val grids = List(Homes.MOST) { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    fun gridAt(i: Int, c: LayoutCoordinates) { grids.getOrNull(i)?.value = c }
    var barAt by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
    // Se mide al preguntar: mientras cambia la página, las piezas se corren sin avisar.
    private fun place(c: LayoutCoordinates?) = c?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) } ?: Rect.Zero
    val grid: Rect get() = place(grids.getOrNull(page)?.value)
    val bar: Rect get() = place(barAt)
    internal var grip: Grip? = null
    internal var finger = PointerId(0)
    var row = 1f
    var unit = 1f
    val fit: Int get() = Homes.fit(page)
    var top = 0f

    val active: Boolean get() = app != null && moved && !landing
    /** El que no se dibuja en su puesto porque va en el dedo. */
    val hidden: String? get() = app?.key?.takeIf { moved }

    fun lift(a: AppInfo, g: Grip, p: Offset, id: PointerId) { clear(); app = a; from = g.spot; grip = g; at = p; finger = id; page = g.page; start = g.page; blank = Prefs.extra.indices.filter { Prefs.extra[it].isEmpty() }.mapTo(HashSet()) { it + 1 } }
    fun clear() { app = null; moved = false; landing = false; folder = null; extra = 0 }
    fun move(p: Offset) {
        moved = true; at = p
        // Al pasar por debajo del último icono se abre una fila más, si cabe.
        if (page == 0 && extra == 0 && slot() == null && !out && p.y > grid.bottom && filled < fit) extra = 1
    }

    val base: List<String> get() = Homes.base(page)
    private fun places(list: List<String>) = pack(list.map(Homes::span), fit, homeColumns)
    private fun rowsOf(list: List<String>) = places(list).maxOfOrNull { it.row + it.size.h } ?: 0
    private val filled: Int get() = rowsOf(base).coerceAtLeast(1)
    /** Filas que se muestran mientras se arrastra. */
    val rows: Int get() = if (page == 0) filled + extra else fit

    /** Hacia dónde pasar de página: el dedo está en un borde. */
    fun edge(width: Float, margin: Float): Int = if (!active || slot() != null || out) 0 else if (at.x < margin && page > 0) -1 else if (at.x > width - margin) 1 else 0
    fun turn(to: Int) { page = to; extra = 0; folder = null }
    /** Se van las páginas que este movimiento dejó vacías. */
    fun tidy(): List<Int> = blank?.let { blank = null; Homes.tidy(it) } ?: emptyList()

    /** En la zona de quitar, arriba. */
    val out: Boolean get() = active && from == Spot.Home && at.y < top

    val dock: List<String> get() = Prefs.dock.take(Prefs.grid.dock)
    fun slot(): Int? {
        if (!active || Board.isWidget(app!!.key) || bar.isEmpty || at.y < bar.top - unit * .3f) return null
        return ((at.x - bar.left) / bar.width * (dock.size + 1)).toInt().coerceIn(0, dock.size)
    }
    /** La barra como quedaría. Con menos de cuatro iconos hay sitio para otro; si no, cambia de lugar con el que está. */
    fun dockPlan(): List<String>? {
        val i = slot() ?: return null
        val k = app?.key ?: return null
        val rest = dock - k
        return rest.toMutableList().apply { if (rest.size < 4 || k in dock) add(i.coerceAtMost(size), k) else set(i.coerceAtMost(lastIndex), k) }
    }

    /** Puesto del inicio que queda bajo el dedo. */
    fun target(): Int? {
        if (!active || out || slot() != null || grid.width <= 0f || at.y < grid.top - row) return null
        val c = ((at.x - grid.left) / grid.width * homeColumns).toInt().coerceIn(0, homeColumns - 1)
        val r = ((at.y - grid.top) / row).toInt().coerceIn(0, rows - 1)
        val all = places(base)
        all.firstOrNull { p -> c in p.col until p.col + p.size.w && r in p.row until p.row + p.size.h }?.let { return it.index }
        val used = all.flatMapTo(HashSet()) { p -> (0 until p.size.h).flatMap { y -> (0 until p.size.w).map { x -> (p.row + y) * homeColumns + p.col + x } } }
        return base.size + (0 until r * homeColumns + c).count { it !in used }
    }

    /** El icono que está justo debajo del dedo, si con él se puede hacer una carpeta. */
    fun over(): String? {
        val a = app ?: return null
        val k = base.getOrNull(target() ?: return null) ?: return null
        if (k == a.key || Board.isGap(k) || Board.isWidget(k) || Board.isWidget(a.key) || Folders.of(a.key) != null) return null
        val c = center(base, k) ?: return null
        return k.takeIf { hypot(at.x - c.x, at.y - c.y) < unit * .36f }
    }

    /** El inicio como quedaría; nulo si el dedo no está sobre él o si ahí no cabe. */
    fun plan(): List<String>? {
        if (folder != null) return null
        val k = app?.key ?: return null
        val to = target() ?: return null
        val s = Homes.span(k)
        if (s.one && !Homes.multi(base)) return Board.put(base, k, to).dropLastWhile(Board::isGap)
        // Con algo grande de por medio cada cosa va a un puesto exacto, y lo grande se toma por el centro.
        val c = ((at.x - grid.left) / grid.width * homeColumns - (s.w - 1) / 2f).toInt()
        val r = ((at.y - grid.top) / row - (s.h - 1) / 2f).toInt()
        return Board.arrange(base, Homes::span, k, s, c, r, homeColumns, fit)
    }

    fun center(list: List<String>, key: String): Offset? = places(list).firstOrNull { list[it.index] == key }?.let { p ->
        Offset(grid.left + grid.width / homeColumns * (p.col + p.size.w / 2f), grid.top + row * (p.row + (p.size.h - 1) / 2f) + unit / 2)
    }
    fun barCenter(i: Int, n: Int) = Offset(bar.left + bar.width / (n + 1) * (i + .5f), bar.center.y)

    /** Guarda el cambio. Devuelve a dónde va el icono a posarse, o un aviso si no se pudo. */
    fun save(): Any? {
        val k = app?.key ?: return null
        val into = folder
        if (into != null) {
            val f = Folders.of(into) ?: Folders.make(into, false)
            if (k !in f.apps) Folders.toggle(f, k)
            if (from == Spot.Dock) leaveDock(k)
            return center(base, f.key)
        }
        if (out) { Homes.remove(k); return null }
        dockPlan()?.let { next ->
            val gone = (dock - next.toSet()).firstOrNull()
            if (from == Spot.Home) { if (gone == null || Homes.at(gone) >= 0) Homes.remove(k) else Homes.replace(k, gone) }
            Prefs.saveDock(next)
            if (next.size != Prefs.grid.dock) Prefs.saveGrid(Prefs.grid.copy(dock = next.size))
            return barCenter(next.indexOf(k), next.size)
        }
        val next = plan() ?: return if (target() != null) FULL else home()
        if (from == Spot.Dock && dock.size <= 2) return "La barra necesita al menos dos aplicaciones."
        if (rowsOf(next) > fit) return FULL
        // Si venía de otra página, deja vacío su puesto allá.
        if (k !in base) Homes.lift(k)
        Homes.store(page, next)
        if (from == Spot.Dock) leaveDock(k)
        return center(next, k)
    }
    private fun leaveDock(k: String) { if (dock.size > 2) { val next = dock - k; Prefs.saveDock(next); Prefs.saveGrid(Prefs.grid.copy(dock = next.size)) } }
    /** De vuelta a donde estaba. */
    fun home(): Offset? { val k = app?.key ?: return null; return when (from) { Spot.Home -> if (page == start) center(base, k) else null; Spot.Dock -> dock.indexOf(k).takeIf { it >= 0 }?.let { barCenter(it, dock.size) }; else -> null } }

    private companion object { const val FULL = "En esta página no cabe. Quita algo o llévalo a otra." }
}

/** Lo que un icono necesita para poder arrastrarse. */
class Grip(val drag: Drag, val spot: Spot, val page: Int, val onLift: () -> Unit, val onMove: () -> Unit, val onDrop: () -> Unit)

/** Al dejar presionado se levanta. Si después el dedo se mueve, lo lleva; si se suelta ahí mismo, sale su menú. */
@Composable
fun Modifier.grip(app: AppInfo, g: Grip?): Modifier {
    if (g == null) return this
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val now by rememberUpdatedState(g)
    val who by rememberUpdatedState(app)
    return onGloballyPositioned { at[0] = it }.pointerInput(app.key, g.spot) {
        awaitEachGesture {
            val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Si se suelta, se corre o llega otro dedo antes de tiempo, era un toque o un deslizamiento.
            val other = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    val c = e.changes.firstOrNull { it.id == d.id }
                    if (c == null || !c.pressed || e.changes.size > 1 || (c.position - d.position).getDistance() > viewConfiguration.touchSlop) break
                }
                true
            }
            if (other != null || now.drag.app != null && !now.drag.landing) return@awaitEachGesture
            fun root(p: Offset) = at[0]?.takeIf { it.isAttached }?.localToRoot(p)
            val start = root(d.position) ?: return@awaitEachGesture
            // De aquí en adelante lo sigue la pantalla entera: este icono puede irse con su página.
            now.drag.lift(who, now, start, d.id); now.onLift()
        }
    }
}

/** Sigue el dedo que lleva un icono. Va en la pantalla entera y pasa antes que todo lo demás. */
fun Modifier.carry(drag: Drag): Modifier = pointerInput(drag) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val g = drag.grip
            if (g == null || drag.app == null || drag.landing) continue
            val c = e.changes.firstOrNull { it.id == drag.finger }
            // Un dedo que se levanta con el evento ya usado es Android cancelando el gesto.
            if (c == null || !c.pressed && c.isConsumed) { drag.clear(); continue }
            val first = !drag.moved
            // Con el inicio bloqueado no se lleva nada: al soltar sale su menú.
            if (!Prefs.locked && (!first || (c.position - drag.at).getDistance() > viewConfiguration.touchSlop)) { drag.move(c.position); if (first) g.onMove() }
            e.changes.forEach { it.consume() }
            if (!c.pressed) g.onDrop()
        }
    }
}

/** El icono bajo el dedo, por encima de todo. */
@Composable
fun Carried(drag: Drag) {
    val app = drag.app ?: return
    if (!drag.moved) return
    // Un widget no se copia: se ve su sombra y, debajo, dónde va a quedar.
    if (Board.isWidget(app.key)) {
        val s = Homes.span(app.key)
        val w = Homes.cellW.dp * s.w - 5.dp; val h = Homes.cellH.dp * s.h - 12.dp
        Box(Modifier.offset { IntOffset((drag.at.x - w.toPx() / 2).roundToInt(), (drag.at.y - h.toPx() / 2).roundToInt()) }.size(w, h).clearAndSetSemantics { }.graphicsLayer { alpha = if (drag.out) .5f else 1f }
            .clip(RoundedCornerShape(22.dp)).background(Color(0x40FFFFFF)).border(.8.dp, Line, RoundedCornerShape(22.dp)), Alignment.Center) { Label(app.label, 15.sp, shadow = true) }
        return
    }
    Box(Modifier.offset { IntOffset((drag.at.x - Unit1.toPx() / 2).roundToInt(), (drag.at.y - Unit1.toPx() / 2).roundToInt()) }.clearAndSetSemantics { }.graphicsLayer {
        val s = if (drag.landing) 1f else if (drag.folder != null) .8f else 1.12f
        scaleX = s; scaleY = s; alpha = if (drag.out) .6f else 1f
    }) { AppTile(app, Unit1, bare = drag.from == Spot.Dock && skin.dockBare) }
}

/** Arriba, mientras se lleva un icono del inicio. */
@Composable
fun RemoveZone(scene: Scene, drag: Drag, modifier: Modifier) {
    if (!drag.active || drag.from != Spot.Home) return
    Box(modifier.clearAndSetSemantics { }.frost(scene, CircleShape, if (drag.out) Color(0xCCE8443A) else skin.smoke).padding(horizontal = 22.dp, vertical = 12.dp)) { Label("Quitar del inicio", 16.sp) }
}

/** Señala el icono con el que se haría la carpeta. */
@Composable
fun Modifier.ring(drag: Drag, key: String): Modifier {
    val p by animateFloatAsState(if (drag.folder == key) 1f else 0f, Motion.move(Motion.FAST), label = "carpeta")
    return graphicsLayer { val s = 1f + .06f * p; scaleX = s; scaleY = s }.drawBehind {
        if (p > .01f) { val u = Unit1.toPx() * 1.24f; drawRoundRect(Color.White.copy(.32f * p), Offset((size.width - u) / 2, Head.toPx() + (Unit1.toPx() - u) / 2), Size(u, u), CornerRadius(u * rounding)) }
    }
}
