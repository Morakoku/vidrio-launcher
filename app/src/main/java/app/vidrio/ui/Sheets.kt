package app.vidrio.ui

import kotlin.math.roundToInt
import app.vidrio.data.Play
import app.vidrio.data.Moving
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vidrio.data.AppInfo
import app.vidrio.data.Board
import app.vidrio.data.Gesture
import app.vidrio.data.Grid
import app.vidrio.data.IconPack
import app.vidrio.data.MOVES
import app.vidrio.data.Moves
import app.vidrio.data.PageStyle
import app.vidrio.data.Prefs
import app.vidrio.data.Themes
import app.vidrio.data.TileSize
import app.vidrio.data.WidgetPick
import app.vidrio.music.CoverVideo
import app.vidrio.music.MusicState
import kotlin.math.abs
import kotlinx.coroutines.launch

sealed interface Sheet {
    data object Options : Sheet
    data object Moves : Sheet
    data object Players : Sheet
    data object Equalizer : Sheet
    data object EqualizerAll : Sheet
    data object Home : Sheet
    data object Dock : Sheet
    data object Drawer : Sheet
    data object Icons : Sheet
    data object Gestures : Sheet
    data object Music : Sheet
    data object MakeHome : Sheet
    data object Hidden : Sheet
    data object HiddenEdit : Sheet
    data object Wall : Sheet
    data object Song : Sheet
    data class Face(val key: String) : Sheet
    data class FaceIcons(val key: String, val pack: String) : Sheet
    /** Qué abre un icono al deslizar hacia arriba. */
    data class Swipe(val key: String) : Sheet
    /** El widget que sale al deslizar sobre un icono. */
    data class Pop(val key: String, val name: String) : Sheet
    data object Backup : Sheet
    data object Weather : Sheet
    data object LockWeather : Sheet
    data object FindWeather : Sheet
    data object Find : Sheet
    data object LockParts : Sheet
    data object LockTodo : Sheet
    data object LockCount : Sheet
    data object LockApps : Sheet
    data object LockPhrases : Sheet
    data object Pages : Sheet
    data object Lock : Sheet
    /** Qué hace un botón de la pantalla de bloqueo. */
    data class LockSide(val right: Boolean) : Sheet
    data object Widgets : Sheet
    /** Elegir un widget para la pila de otro o para el deslizamiento de un icono: [into] es el nombre de ese widget o icono. */
    data class WidgetsFor(val into: String) : Sheet
    data class WidgetsOf(val pkg: String, val name: String, val into: String = "") : Sheet
    /** Lo que sale al dejar presionado un widget. */
    data class Widget(val key: String) : Sheet
    data class FolderOpen(val id: Int) : Sheet
    data class FolderEdit(val id: Int) : Sheet
    data class PickAct(val gesture: Gesture) : Sheet
    /** Lo que sale al dejar presionada una aplicación. */
    data class Menu(val app: AppInfo, val at: Spot) : Sheet
    /** Cambiar un icono: de la barra, por su puesto, o del inicio, por su nombre. */
    data class Slot(val dock: Boolean, val index: Int, val key: String = "") : Sheet
}

enum class Spot { Home, Dock, Drawer }

/** Atajo que ofrece una aplicación. */
class Quick(val label: String, val run: () -> Unit)

/** Cuántos menús hay detrás: dice si se avanza o se vuelve. */
private val Sheet.depth: Int get() = generateSequence(this) { it.parent }.take(9).count()

/** Paso de un menú a otro: el alto se acomoda y lo nuevo llega del lado hacia el que se va. */
private fun AnimatedContentTransitionScope<Sheet>.steps(kind: Play, ahead: Boolean): ContentTransform {
    if (Motion.off || kind == Play.None) return fadeIn(snap()) togetherWith fadeOut(snap()) using SizeTransform(clip = false) { _, _ -> snap() }
    val way = if (ahead) 1 else -1
    val enter = fadeIn(Motion.swap(Motion.FAST)); val exit = fadeOut(Motion.swap(Motion.QUICK))
    val a = Motion.amount.coerceAtMost(1.5f)
    return when (kind) {
        Play.Slide -> (enter + slideInHorizontally(Motion.move(Motion.MEDIUM)) { (it * .4f * way * a).roundToInt() }) togetherWith (exit + slideOutHorizontally(Motion.move(Motion.FAST)) { (-it * .25f * way * a).roundToInt() })
        Play.Grow -> (enter + scaleIn(Motion.move(Motion.MEDIUM), 1f - .14f * way * a)) togetherWith (exit + scaleOut(Motion.move(Motion.FAST), 1f + .08f * way * a))
        else -> enter togetherWith exit
    } using SizeTransform(clip = false) { _, _ -> Motion.move(Motion.MEDIUM) }
}

/** A dónde vuelve cada menú; nulo si se cierra. */
private val Sheet.parent: Sheet? get() = when (this) {
    Sheet.Home, Sheet.Dock, Sheet.Drawer, Sheet.Icons, Sheet.Music, Sheet.Gestures, Sheet.Backup, Sheet.Moves, Sheet.Widgets, Sheet.Lock, Sheet.Wall, Sheet.Find -> Sheet.Options
    Sheet.FindWeather -> Sheet.Find
    Sheet.LockParts, Sheet.LockPhrases -> Sheet.Lock
    Sheet.LockWeather, Sheet.LockTodo, Sheet.LockCount, Sheet.LockApps -> Sheet.LockParts
    is Sheet.WidgetsOf -> if (into.isEmpty()) Sheet.Widgets else Sheet.WidgetsFor(into)
    is Sheet.WidgetsFor -> if (Board.isWidget(into)) Sheet.Widget(into) else Sheet.Swipe(into)
    Sheet.HiddenEdit -> Sheet.Hidden
    Sheet.Song -> Sheet.Music
    is Sheet.FaceIcons -> Sheet.Face(key)
    Sheet.Pages -> Sheet.Home
    is Sheet.LockSide -> Sheet.Lock
    Sheet.Hidden -> Sheet.Drawer
    Sheet.Weather -> Sheet.Home
    is Sheet.PickAct -> Sheet.Gestures
    else -> null
}

class EqChoice(val id: String, val label: String)

@Composable
fun Sheets(
    scene: Scene, sheet: Sheet?, apps: List<AppInfo>, dock: List<AppInfo>, equalizers: List<EqChoice>, isHome: Boolean, bottom: Dp, host: Host, onGrid: (Grid) -> Unit, onAddHome: (AppInfo) -> Unit, onOpen: (AppInfo, androidx.compose.ui.geometry.Rect?) -> Unit,
    show: (Sheet?) -> Unit, onReplay: () -> Unit, onSlot: (Sheet.Slot, AppInfo) -> Unit, onWallpaper: () -> Unit, onMakeHome: () -> Unit, onAccess: () -> Unit, onWidget: (WidgetPick, String) -> Unit,
) {
    // Se conserva la última hoja mientras baja, para que no se vacíe a mitad de camino.
    var last by remember { mutableStateOf<Sheet?>(null) }
    if (sheet != null) last = sheet
    val kind = Prefs.play(if (last is Sheet.FolderOpen) Moving.Folder else Moving.Menu)
    val open by animateFloatAsState(if (sheet != null) 1f else 0f, Motion.open(kind, if (sheet != null) Motion.SLOW else Motion.FAST, sheet != null), label = "hoja")
    BackHandler(sheet != null) { show(sheet?.parent) }
    if (sheet == null && open < .005f) return
    val shown = last ?: return
    // Estos dejan ver el inicio detrás, para notar el cambio al momento.
    val live = shown is Sheet.Widget || shown in listOf(Sheet.Moves, Sheet.Home, Sheet.Icons, Sheet.Music, Sheet.Wall)
    // Con las ocultas protegidas, tampoco salen en las listas para elegir.
    val picks = remember(apps, Prefs.hidden, Prefs.hideLock) { if (Prefs.hideLock) apps.filter { it.key !in Prefs.hidden } else apps }
    val step = { i: Int -> Modifier.follow(i) { if (sheet == null) 1f else open } }

    // Se cierra arrastrándola hacia abajo; si no llega, vuelve a su sitio.
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(0f) }
    LaunchedEffect(sheet) { if (sheet != null) pull.snapTo(0f) }
    val far = with(LocalDensity.current) { 110.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val most = maxHeight * if (live) .56f else .88f
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = open.coerceIn(0f, 1f) }.background(if (live) Color.Transparent else Color(0x59000000)).clickable(null, null, enabled = sheet != null) { show(null) })
        Column(
            Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 8.dp, bottom = 8.dp + bottom).graphicsLayer {
                if (kind == Play.Slide || kind == Play.Bounce) translationY = pull.value + (1f - open) * (size.height + 60.dp.toPx())
                else {
                    // Crece desde el icono de la carpeta; un menú, desde abajo.
                    val from = scene.tapped?.takeIf { shown is Sheet.FolderOpen && size.height > 0f && size.width > 0f }
                    transformOrigin = if (from == null) TransformOrigin(.5f, 1f)
                        else TransformOrigin((from.center.x / size.width).coerceIn(0f, 1f), ((from.center.y - (scene.size.height - size.height)) / size.height).coerceIn(-2f, 1f))
                    play(kind, open, 0f)
                    if (shown is Sheet.FolderOpen && kind == Play.Grow && !Motion.off) { scaleX = .25f + .75f * open; scaleY = scaleX }
                    translationY = pull.value
                }
            }
                .draggable(
                    rememberDraggableState { d -> scope.launch { pull.snapTo((pull.value + d).coerceAtLeast(0f)) } }, Orientation.Vertical, enabled = sheet != null,
                    onDragStopped = { v -> if (pull.value > far || v > 1400f) show(null) else pull.animateTo(0f, Motion.move(Motion.FAST)) },
                )
                .fillMaxWidth().heightIn(max = most).frost(scene, RoundedCornerShape(skin.sheetRadius), skin.smoke) { open; pull.value }
                // Detiene el toque sin declararse botón: si no, un lector de pantalla leería la hoja como uno solo.
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(16.dp, 8.dp, 16.dp, 16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(CircleShape).background(Color(0x66FFFFFF)))
            val turn = Prefs.play(Moving.Step)
            AnimatedContent(shown, Modifier.fillMaxWidth(), transitionSpec = { steps(turn, targetState.depth >= initialState.depth) }, label = "menú") { content -> Column(Modifier.fillMaxWidth()) { when (content) {
                Sheet.Options -> Options(scene, isHome, step, show, onMakeHome)
                Sheet.Wall -> { Header("Fondo de pantalla", { show(Sheet.Options) }) { show(null) }; WallSettings(onWallpaper) }
                is Sheet.Swipe -> { Header("Al deslizar hacia arriba") { show(null) }; SwipePicker(content.key, picks, host, show) }
                Sheet.Song -> { Header("Corregir esta canción", { show(Sheet.Music) }) { show(null) }; SongSettings() }
                is Sheet.Face -> apps.firstOrNull { it.key == content.key }?.let { a -> Header("Nombre e icono") { show(null) }; FaceSettings(a, remember(apps.size) { host.packs() }, host, show) }
                is Sheet.FaceIcons -> apps.firstOrNull { it.key == content.key }?.let { a -> Header("Elige un icono", { show(content.parent) }) { show(null) }; FaceIcons(a, content.pack, host, show) }
                is Sheet.Pop -> { Header(content.name) { show(null) }; PopWidget(content.key, host) }
                Sheet.Moves -> { Header("Animaciones", { show(Sheet.Options) }) { show(null) }; MoveSettings(onReplay) }
                Sheet.Home -> { Header("Inicio", { show(Sheet.Options) }) { show(null) }; HomeSettings(onGrid, show) }
                Sheet.Weather -> { Header("Clima", { show(Sheet.Home) }) { show(null) }; WeatherSettings { show(Sheet.Home) } }
                Sheet.LockWeather, Sheet.FindWeather -> { val back = content.parent; Header("Clima", { show(back) }) { show(null) }; WeatherSettings { show(back) } }
                Sheet.Find -> { Header("Buscador", { show(Sheet.Options) }) { show(null) }; FindSettings(host, show) }
                Sheet.LockParts -> { Header("Secciones del bloqueo", { show(Sheet.Lock) }) { show(null) }; LockPartSettings(host, show) }
                Sheet.LockTodo -> { Header("Pendientes", { show(Sheet.LockParts) }) { show(null) }; LockTodoSettings() }
                Sheet.LockCount -> { Header("Cuenta regresiva", { show(Sheet.LockParts) }) { show(null) }; LockCountSettings() }
                Sheet.LockApps -> { Header("Aplicaciones de la fila", { show(Sheet.LockParts) }) { show(null) }; LockAppSettings(picks, host) }
                Sheet.LockPhrases -> { Header("Frases", { show(Sheet.Lock) }) { show(null) }; LockPhraseSettings() }
                Sheet.Pages -> { Header("Páginas del inicio", { show(Sheet.Home) }) { show(null) }; PageSettings() }
                Sheet.Lock -> { Header("Pantalla de bloqueo", { show(Sheet.Options) }) { show(null) }; LockSettings(scene, apps, host, show, onAccess) }
                is Sheet.LockSide -> { Header(if (content.right) "Botón derecho" else "Botón izquierdo", { show(Sheet.Lock) }) { show(null) }; LockSidePicker(content.right, picks, show) }
                Sheet.Widgets -> { Header("Widgets", { show(Sheet.Options) }) { show(null) }; WidgetList(host, "", show) }
                is Sheet.WidgetsFor -> { Header("Elige un widget", { show(content.parent) }) { show(null) }; WidgetList(host, content.into, show) }
                is Sheet.WidgetsOf -> { Header(content.name, { show(content.parent) }) { show(null) }; WidgetPicker(content.pkg, host) { onWidget(it, content.into) } }
                is Sheet.Widget -> { Header(host.widgetName(content.key)) { show(null) }; WidgetMenu(content.key, host, show) }
                is Sheet.FolderOpen -> Prefs.folders.firstOrNull { it.id == content.id }?.let { f ->
                    if (Prefs.locked) Header(f.name.ifEmpty { "Carpeta" }) { show(null) } else Header(f.name.ifEmpty { "Carpeta" }, action = "Editar") { show(Sheet.FolderEdit(f.id)) }
                    FolderView(f, apps) { show(null); onOpen(it, null) }
                }
                is Sheet.FolderEdit -> Prefs.folders.firstOrNull { it.id == content.id }?.let { f -> Header("Editar carpeta") { show(null) }; FolderEditor(f, picks, show) }
                Sheet.Dock -> { Header("Barra de abajo", { show(Sheet.Options) }) { show(null) }; DockSettings(dock, onGrid, show) }
                Sheet.Drawer -> { Header("Todas las aplicaciones", { show(Sheet.Options) }) { show(null) }; DrawerSettings(host, onGrid, show) }
                Sheet.Icons -> { Header("Iconos", { show(Sheet.Options) }) { show(null) }; IconSettings(remember(apps, Prefs.pack) { host.packs() }, host, onAccess) }
                Sheet.Music -> { Header("Música y letra", { show(Sheet.Options) }) { show(null) }; MusicSettings(host, show) }
                Sheet.MakeHome -> MakeHome(step, { show(null) }, onMakeHome)
                Sheet.Gestures -> { Header("Gestos", { show(Sheet.Options) }) { show(null) }; GestureSettings(show) }
                Sheet.Backup -> { Header("Copia de seguridad", { show(Sheet.Options) }) { show(null) }; BackupSettings(host) }
                is Sheet.PickAct -> { Header(content.gesture.title, { show(Sheet.Gestures) }) { show(null) }; ActPicker(content.gesture, show) }
                is Sheet.Menu -> { Header(content.app.label.ifEmpty { "Carpeta" }) { show(null) }; AppMenu(content, host, onAddHome, show) }
                Sheet.Hidden -> { Header("Aplicaciones ocultas", { show(Sheet.Drawer) }) { show(null) }; HiddenApps(apps, show) { onOpen(it, null) } }
                Sheet.HiddenEdit -> {
                    Header("Elegir cuáles ocultar", { show(Sheet.Hidden) }) { show(null) }
                    AppGrid(apps, { it.key in Prefs.hidden }) { a -> Prefs.saveHidden(if (a.key in Prefs.hidden) Prefs.hidden - a.key else Prefs.hidden + a.key) }
                    Foot("Siguen instaladas y las abres desde «Aplicaciones ocultas».")
                }
                Sheet.Players -> {
                    Header("Reproductor") { show(null) }
                    Group(step(0), MusicState.players.map { p -> { Pick(p.label, p.pkg == MusicState.current?.pkg) { MusicState.choose(p.pkg); show(null) } } })
                    if (MusicState.players.isEmpty()) Foot("Abre un reproductor y aparece aquí.")
                    if (CoverVideo.status.isNotEmpty()) Foot("Video de esta canción: ${CoverVideo.status.replaceFirstChar { it.lowercase() }}.")
                }
                Sheet.Equalizer -> {
                    Header("Tu ecualizador") { show(null) }
                    fun set(v: String) { Prefs.saveEq(v); show(null) }
                    Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
                        Group(step(0), buildList {
                            equalizers.forEach { e -> add { Pick(e.label, Prefs.eq == e.id) { set(e.id) } } }
                            add { Option("Elegir otra aplicación", "") { show(Sheet.EqualizerAll) } }
                        })
                        Spacer(16.dp)
                        Group(step(2), listOf { Pick("No mostrar el botón", Prefs.eq == Prefs.EQ_HIDDEN) { set(Prefs.EQ_HIDDEN) } })
                    }
                }
                Sheet.EqualizerAll -> {
                    Header("Tu ecualizador") { show(null) }
                    AppGrid(picks, { false }) { Prefs.saveEq(it.key); show(null) }
                }
                is Sheet.Slot -> {
                    Header(if (content.dock) "Icono de la barra" else "Icono del inicio") { show(null) }
                    if (!content.dock) content.key.let { k ->
                        Sizes(Prefs.sizes[k] ?: TileSize.One) { if (!Homes.resize(k, it.span)) host.say("No cabe más grande en esta página.") }
                        Head("Cambiar por otra aplicación")
                    }
                    AppGrid(picks, { it.key == if (content.dock) Prefs.dock.getOrNull(content.index) else content.key }) { onSlot(content, it); show(null) }
                }
            } } }
        }
    }
}

@Composable
internal fun Header(title: String, onBack: (() -> Unit)? = null, action: String = "Listo", onDone: () -> Unit) = Row(Modifier.fillMaxWidth().padding(4.dp, 6.dp, 0.dp, 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    if (onBack != null) Box(Modifier.offset(x = (-8).dp)) { Arrow("Volver", 180f, onClick = onBack) }
    Label(title, 20.sp, Modifier.weight(1f).semantics { heading() }, FontWeight.SemiBold, Color.White, spacing = -.01f, lines = 2)
    Box(Modifier.heightIn(min = Touch).clickable(null, null, onClick = onDone).padding(horizontal = 12.dp), Alignment.Center) { Label(action, 17.sp, weight = FontWeight.SemiBold) }
}

@Composable
internal fun Head(text: String) = Label(text, 14.sp, Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp).semantics { heading() }, color = Dim)

@Composable
internal fun Foot(text: String) = Label(text, 13.sp, Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp), FontWeight.Normal, Dim, lines = 4, lineHeight = 18.sp)

/** Lista agrupada: un solo recuadro y una línea fina entre filas. Su esquina es la de la hoja menos el margen. */
@Composable
internal fun Group(modifier: Modifier, rows: List<@Composable () -> Unit>) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0x1FFFFFFF)).border(.8.dp, Line, RoundedCornerShape(22.dp))) {
    rows.forEachIndexed { i, row ->
        if (i > 0) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(.7.dp).background(Color(0x1FFFFFFF)))
        row()
    }
}

/** Fila que se aclara mientras se toca y crece si la letra del celular es grande. */
@Composable
internal fun Line(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val press = pressAmount(source)
    Row(
        modifier.fillMaxWidth().clickable(source, null, onClick = onClick).drawBehind { drawRect(Color.White.copy(.10f * press.value.coerceIn(0f, 1f))) }
            .heightIn(min = 50.dp).padding(16.dp, 6.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically, content,
    )
}

@Composable
internal fun Pick(text: String, on: Boolean, onClick: () -> Unit) = Line(onClick, Modifier.semantics { selected = on }) {
    Label(text, 17.sp, Modifier.weight(1f), FontWeight.Normal, Color.White, lines = 2)
    val p by animateFloatAsState(if (on) 1f else 0f, Motion.move(Motion.MEDIUM), label = "elegido")
    if (p > 0f) Box(Modifier.size(15.dp, 12.dp).drawBehind {
        // El visto se dibuja de un trazo.
        val a = Offset(0f, size.height * .55f); val b = Offset(size.width * .36f, size.height); val c = Offset(size.width, 0f)
        val w = 2.2.dp.toPx(); val first = (p / .35f).coerceAtMost(1f); val then = ((p - .35f) / .65f).coerceAtLeast(0f)
        drawLine(Color.White, a, a + (b - a) * first, w, StrokeCap.Round)
        if (then > 0f) drawLine(Color.White, b, b + (c - b) * then, w, StrokeCap.Round)
    })
}

/** Las cuatro formas que puede tener un icono del inicio. */
@Composable
private fun Sizes(now: TileSize, onPick: (TileSize) -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0x1FFFFFFF)).border(.8.dp, Line, RoundedCornerShape(22.dp)).padding(6.dp, 8.dp)) {
    TileSize.entries.forEach { s ->
        val p by animateFloatAsState(if (s == now) 1f else 0f, Motion.swap(Motion.FAST), label = "tamaño")
        Column(Modifier.weight(1f).semantics { selected = s == now }.clickable(null, null) { onPick(s) }, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
            Box(Modifier.size(46.dp), Alignment.Center) { Box(Modifier.size(if (s.w == 2) 40.dp else 18.dp, if (s.h == 2) 40.dp else 18.dp).clip(RoundedCornerShape(6.dp)).background(lerp(Color(0x40FFFFFF), Color.White, p))) }
            Label(s.title, 13.sp, color = lerp(Dim, Color.White, p))
        }
    }
}

@Composable
private fun PickIcon(app: AppInfo, on: Boolean) = Box(Modifier.border(2.5.dp, if (on) Color.White else Color.Transparent, RoundedCornerShape(18.dp)).padding(4.dp)) { AppTile(app, 48.dp); Twin(app) }

@Composable
internal fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val p by animateFloatAsState(if (on) 1f else 0f, Motion.swap(Motion.FAST), label = "ficha")
    Box(Modifier.heightIn(min = Touch).clickable(null, null, onClick = onClick), Alignment.Center) {
        Box(Modifier.heightIn(min = 34.dp).clip(CircleShape).background(lerp(Frosted, Color.White, p)).border(.8.dp, Line, CircleShape).padding(horizontal = 16.dp), Alignment.Center) { Label(text, 15.sp, color = lerp(Color.White, skin.onWhite, p)) }
    }
}

/** Muestra de un estilo: tu fondo con sus iconos y su barra en pequeño. */
@Composable
private fun SkinCard(scene: Scene, plain: Skin, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = if (plain.alive) plain.tinted(wallTint) else plain
    val shape = RoundedCornerShape(22.dp)
    val p by animateFloatAsState(if (on) 1f else 0f, Motion.swap(Motion.FAST), label = "estilo")
    Box(modifier.height(132.dp).semantics(mergeDescendants = true) { selected = on }.clip(shape).clickable(null, null, onClick = onClick).border(2.dp, lerp(Line, Color.White, p), shape)) {
        scene.walls?.let { Image(it.soft.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = if (s.gray) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null) }
        Column(Modifier.fillMaxSize().background(if (s.poster) s.dockTint.copy(alpha = .3f) else Color.Black.copy(s.veil)).padding(12.dp), Arrangement.SpaceBetween) {
            // La hora con su letra es lo que más cambia de un estilo a otro.
            Box(Modifier.fillMaxWidth().clearAndSetSemantics { }, if (s.clock == ClockAt.Center) Alignment.Center else Alignment.CenterStart) {
                BasicText("9:41", style = TextStyle(s.ink, (s.hour * .36f / LocalDensity.current.fontScale).sp, s.heft, fontFamily = s.face, letterSpacing = (-.035).em))
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { repeat(s.columns) { Box(Modifier.size(if (s.columns > 5) 13.dp else 16.dp).clip(RoundedCornerShape(16.dp * s.round)).background(if (s.alive) s.pen else Color(0x73FFFFFF))) } }
            Row(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(24.dp * if (s.poster) .5f else .36f)).background(s.dockTint).border(.8.dp, Line, RoundedCornerShape(24.dp * if (s.poster) .5f else .36f)).padding(horizontal = 7.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                repeat(5) { Box(Modifier.size(12.dp).clip(RoundedCornerShape(12.dp * s.round)).background(Color(0xB3FFFFFF))) }
            }
            Label(s.title, 15.sp, weight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun AppGrid(apps: List<AppInfo>, selected: (AppInfo) -> Boolean, onPick: (AppInfo) -> Unit) =
    LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxWidth().heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items(apps, key = { it.key }) { app ->
            Column(Modifier.clickable(null, null) { onPick(app) }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                PickIcon(app, selected(app))
                Label(app.label, 12.sp, Modifier.padding(horizontal = 3.dp), color = Color.White)
            }
        }
    }

/** Primero las pantallas, después cómo se ve todo y al final lo que casi nunca se toca. A la derecha solo va lo que ayuda a decidir. */
@Composable
private fun ColumnScope.Options(scene: Scene, isHome: Boolean, step: (Int) -> Modifier, show: (Sheet?) -> Unit, onMakeHome: () -> Unit) {
    Header("Opciones") { show(null) }
    Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
        val wide = with(LocalDensity.current) { 138.dp.roundToPx() }
        Row(step(0).fillMaxWidth().horizontalScroll(rememberScrollState((Skins.all.indexOfFirst { it.id == skin.id } - 1).coerceAtLeast(0) * wide)), Arrangement.spacedBy(10.dp)) {
            Skins.all.forEach { s -> SkinCard(scene, s, s.id == skin.id, Modifier.width(128.dp)) { Prefs.saveSkin(s.id) } }
        }
        Head("Pantallas")
        Group(step(1), listOf(
            { Option("Inicio", "") { show(Sheet.Home) } },
            { Option("Widgets", "") { show(Sheet.Widgets) } },
            { Option("Barra de abajo", "") { show(Sheet.Dock) } },
            { Option("Buscador", "") { show(Sheet.Find) } },
            { Option("Todas las aplicaciones", "") { show(Sheet.Drawer) } },
            { Option("Música y letra", "") { show(Sheet.Music) } },
            { Option("Pantalla de bloqueo", if (Prefs.lockScreen) "Encendida" else "Apagada") { show(Sheet.Lock) } },
        ))
        Head("Aspecto")
        Group(step(2), listOf(
            { Option("Fondo de pantalla", "") { show(Sheet.Wall) } },
            { Option("Iconos", if (Prefs.pack.isEmpty()) "Del estilo" else if (Prefs.pack == IconPack.ORIGINAL) "Originales" else if (Themes.owns(Prefs.pack)) "Tema" else "Instalado") { show(Sheet.Icons) } },
            { Option("Animaciones", if (Motion.reduced) "Apagadas" else moveName ?: "A tu gusto") { show(Sheet.Moves) } },
        ))
        Head("Uso")
        Group(step(3), buildList {
            add { Option("Gestos", "") { show(Sheet.Gestures) } }
            add { Switch("Bloquear el inicio", Prefs.locked) { Prefs.saveLocked(it) } }
            if (Undo.past.isNotEmpty()) add { Option("Deshacer el último cambio", "") { Undo.back() } }
            add { Option("Copia de seguridad", "") { show(Sheet.Backup) } }
            if (!isHome) add { Option("Usar como inicio del celular", "", onMakeHome) }
        })
    }
}

@Composable
internal fun Switch(text: String, value: Boolean, onChange: (Boolean) -> Unit) = Line(
    { onChange(!value) }, Modifier.semantics(mergeDescendants = true) { role = Role.Switch; toggleableState = ToggleableState(value) },
) {
    Label(text, 17.sp, Modifier.weight(1f), FontWeight.Normal, Color.White, lines = 2)
    val on by animateFloatAsState(if (value) 1f else 0f, Motion.move(Motion.FAST), label = "interruptor")
    Box(Modifier.size(46.dp, 27.dp).drawBehind {
        drawRoundRect(lerp(Color(0x4DFFFFFF), skin.accent, on.coerceIn(0f, 1f)), cornerRadius = CornerRadius(size.height / 2))
        // La perilla se estira a mitad de camino.
        val pull = 5.dp.toPx() * (1f - abs(on * 2f - 1f)) * Motion.amount
        val r = 10.5.dp.toPx(); val x = 13.5.dp.toPx() + 19.dp.toPx() * on
        drawRoundRect(lerp(Color.White, skin.knob, on.coerceIn(0f, 1f)), Offset(x - r - pull, size.height / 2 - r), Size(2 * (r + pull), 2 * r), CornerRadius(r))
    })
}

/** Con la letra del celular muy grande lo elegido baja a otra línea; al lado cortaría el nombre. */
@Composable
internal fun RowScope.NameAndNote(name: String, note: String) {
    val big = LocalDensity.current.fontScale > 1.4f
    val first: @Composable (Modifier) -> Unit = { Label(name, 17.sp, it, FontWeight.Normal, Color.White, lines = if (big) 4 else 2) }
    val second: @Composable () -> Unit = { if (note.isNotEmpty()) Label(note, 16.sp, color = Dim, weight = FontWeight.Normal) }
    if (big) Column(Modifier.weight(1f)) { first(Modifier); second() } else { first(Modifier.weight(1f)); second() }
}

@Composable
internal fun Option(text: String, note: String, onClick: () -> Unit) = Line(onClick) {
    NameAndNote(text, note)
    Box(Modifier.size(6.dp, 11.dp).drawBehind {
        val w = 2.dp.toPx(); val c = Color(0x80FFFFFF)
        drawLine(c, Offset(0f, 0f), Offset(size.width, size.height / 2), w, StrokeCap.Round)
        drawLine(c, Offset(size.width, size.height / 2), Offset(0f, size.height), w, StrokeCap.Round)
    })
}

private fun Moves.near(o: Moves) = abs(speed - o.speed) < .01f && abs(bounce - o.bounce) < .01f && abs(amount - o.amount) < .01f

private val moveName: String? get() = MOVES.firstOrNull { it.second.near(Prefs.moves) }?.first

/** Al soltar cada control se repite la entrada del inicio, para sentir el cambio. */
@Composable
private fun ColumnScope.MoveSettings(onReplay: () -> Unit) = Scroll {
    Group(Modifier, listOf(
        { Choice("Estilo", MOVES.map { it.first }, moveName, { it }, none = "A tu gusto") { n -> Prefs.saveMoves(MOVES.first { it.first == n }.second); onReplay() } },
        { Dial("Velocidad", { (Prefs.moves.speed - .5f) / 1.5f }, onReplay) { Prefs.saveMoves(Prefs.moves.copy(speed = .5f + it * 1.5f)) } },
        { Dial("Rebote", { Prefs.moves.bounce }, onReplay) { Prefs.saveMoves(Prefs.moves.copy(bounce = it)) } },
        { Dial("Intensidad", { Prefs.moves.amount / 1.5f }, onReplay) { Prefs.saveMoves(Prefs.moves.copy(amount = it * 1.5f)) } },
    ))
    if (Motion.off && !Motion.reduced) Foot("Con la intensidad en cero no se mueve nada.")
    Head("En cada parte")
    Group(Modifier, buildList {
        Moving.entries.forEach { m ->
            add { Choice(m.title, m.kinds, Prefs.play(m), { it.title }, demo = { MoveDemo(m) }) { Prefs.savePlay(m, it); if (m == Moving.Entry) onReplay() } }
            if (m == Moving.Entry) add { Choice("Al cambiar de página", PageStyle.entries, Prefs.pages, { it.title }) { Prefs.savePages(it) } }
        }
    })
    Spacer(12.dp)
    Group(Modifier, buildList {
        add { Switch("Carátula viva", Prefs.livingCover) { Prefs.saveLivingCover(it) } }
        if (Prefs.plays.isNotEmpty()) add { Option("Volver a las de fábrica", "") { Prefs.savePlays(emptyMap()) } }
    })
    if (Motion.reduced) Foot("Tu celular tiene apagadas las animaciones. Se activan en sus ajustes de accesibilidad.")
}

/** Muestra de cómo se mueve una parte: corre al elegir y al tocarla. */
@Composable
private fun MoveDemo(m: Moving) {
    val kind = Prefs.play(m)
    var again by remember { mutableIntStateOf(0) }
    val at = remember { Animatable(ENTRY_MS) }
    LaunchedEffect(kind, again) { if (!Motion.off) { at.snapTo(0f); at.animateTo(ENTRY_MS, tween(Motion.ms(ENTRY_MS.toInt()), easing = LinearEasing)) } }
    val several = m == Moving.Entry || m == Moving.Lock
    val shape = RoundedCornerShape(if (m == Moving.Badge) 20.dp else 13.dp)
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp).height(84.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x26000000))
            .semantics { contentDescription = "Repetir la muestra: ${m.title}" }.clickable(null, null) { again++ },
        Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (m == Moving.Change) Swap(again + kind.ordinal, dy = 12, scale = .6f, base = Motion.VERY_SLOW) { Label("${it % 10}", 38.sp, weight = FontWeight.SemiBold) }
        else repeat(if (several) 4 else 1) { i ->
            val wide = m == Moving.Menu || m == Moving.Step || m == Moving.Folder || m == Moving.Find || m == Moving.Open || m == Moving.Unlock
            Box(Modifier.graphicsLayer {
                val t = at.value
                when {
                    m == Moving.Press -> pressed(kotlin.math.sin((t / 600f).coerceIn(0f, 1f) * Math.PI).toFloat())
                    m == Moving.Step && kind == Play.Slide -> { val p = arrive(t, 0, kind); translationX = (1f - p) * 70.dp.toPx(); alpha = p }
                    // Al desbloquear se va; después vuelve sola a su sitio.
                    m == Moving.Unlock -> { val q = Motion.SmoothOut.transform((t / 500f).coerceIn(0f, 1f)).let { if (t >= ENTRY_MS) 0f else it }; alpha = 1f - q; if (kind == Play.Slide) translationY = -q * 40.dp.toPx() else if (kind == Play.Zoom) { scaleX = 1f + .3f * q; scaleY = scaleX } }
                    else -> play(if (kind == Play.Reveal) Play.Grow else kind, arrive(t, i * 2, kind), 38f)
                }
            }.size(if (wide) 96.dp else if (m == Moving.Badge) 26.dp else 44.dp, if (wide) 56.dp else if (m == Moving.Badge) 26.dp else 44.dp).clip(shape).background(if (m == Moving.Badge) Color(0xFFE8443A) else Color.White))
        }
    }
}

@Composable
internal fun Dial(name: String, value: () -> Float, onDone: (() -> Unit)? = null, onChange: (Float) -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
    Label(name, 17.sp, Modifier.width(112.dp), FontWeight.Normal, Color.White, lines = 2)
    Bar(value, name, Modifier.weight(1f), knob = true, onDone = onDone?.let { f -> { f() } }, onChange = onChange)
}
