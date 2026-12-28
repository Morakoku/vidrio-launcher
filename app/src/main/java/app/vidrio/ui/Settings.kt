package app.vidrio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vidrio.data.Act
import app.vidrio.data.AppInfo
import app.vidrio.data.BarStyle
import app.vidrio.data.Block
import app.vidrio.data.Board
import app.vidrio.data.City
import app.vidrio.data.Folder
import app.vidrio.data.Folders
import app.vidrio.data.Gesture
import app.vidrio.data.Grid
import app.vidrio.data.IconPack
import app.vidrio.data.IconShape
import app.vidrio.data.LyricAlign
import app.vidrio.data.LyricStyle
import app.vidrio.data.PlayerStyle
import app.vidrio.data.Prefs
import app.vidrio.data.Show
import app.vidrio.data.Weather
import app.vidrio.data.Where
import app.vidrio.data.blocksOf
import app.vidrio.data.place
import app.vidrio.music.MusicState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Medidas que valen ahora: las elegidas o las del estilo. */
val homeColumns: Int get() = Prefs.grid.columns.takeIf { it > 0 } ?: skin.columns
val homeRows: Int get() = Prefs.grid.rows.takeIf { it > 0 } ?: skin.rows
val drawerColumns: Int get() = Prefs.grid.drawer.takeIf { it > 0 } ?: skin.columns

@Composable
private fun ColumnScope.Scroll(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), content = content)

/** Flecha dibujada; [turn] la gira en grados desde «a la derecha». */
@Composable
internal fun Arrow(name: String, turn: Float, enabled: Boolean = true, onClick: () -> Unit) = Box(
    Modifier.size(Touch).semantics { contentDescription = name }.clickable(null, null, enabled, onClick = onClick), Alignment.Center,
) {
    Box(Modifier.size(7.dp, 13.dp).graphicsLayer { rotationZ = turn; alpha = if (enabled) 1f else .3f }.drawBehind {
        val w = 2.2.dp.toPx()
        drawLine(Color.White, Offset.Zero, Offset(size.width, size.height / 2), w, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width, size.height / 2), Offset(0f, size.height), w, StrokeCap.Round)
    })
}

/** Menos, número y más. */
@Composable
internal fun Stepper(name: String, value: Int, range: IntRange, onChange: (Int) -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Label(name, 17.sp, Modifier.weight(1f), FontWeight.Normal, lines = 2)
    Sign("Menos: $name", false, value > range.first) { onChange(value - 1) }
    Swap(value, dy = 8) { Label(it.toString(), 17.sp, Modifier.width(26.dp), FontWeight.SemiBold, align = TextAlign.Center) }
    Sign("Más: $name", true, value < range.last) { onChange(value + 1) }
}

@Composable
private fun Sign(name: String, plus: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val press = pressAmount(source)
    Box(Modifier.size(Touch).semantics { contentDescription = name }.clickable(source, null, enabled, onClick = onClick).graphicsLayer { alpha = if (enabled) 1f else .3f }, Alignment.Center) {
        Box(Modifier.size(30.dp).graphicsLayer { val s = 1f - .14f * press.value; scaleX = s; scaleY = s }.drawBehind {
            drawCircle(Frosted)
            val a = 5.5.dp.toPx(); val w = 2.dp.toPx()
            drawLine(Color.White, center - Offset(a, 0f), center + Offset(a, 0f), w, StrokeCap.Round)
            if (plus) drawLine(Color.White, center - Offset(0f, a), center + Offset(0f, a), w, StrokeCap.Round)
        })
    }
}

@Composable
internal fun ColumnScope.HomeSettings(onGrid: (Grid) -> Unit, show: (Sheet?) -> Unit) = Scroll {
    val g = Prefs.grid
    val blocks = blocksOf(Prefs.blocks, skin.blocks)
    fun save(v: List<Pair<Block, Boolean>>) = Prefs.saveBlocks(v.map { (b, on) -> if (on) b.name else "-" + b.name })
    Group(Modifier, blocks.mapIndexed { i, (b, on) -> {
        fun move(to: Int) = save(blocks.toMutableList().apply { add(to, removeAt(i)) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Switch(b.title, on) { v -> save(blocks.map { if (it.first == b) b to v else it }) } }
            Arrow("Subir ${b.title}", -90f, i > 0) { move(i - 1) }
            Arrow("Bajar ${b.title}", 90f, i < blocks.lastIndex) { move(i + 1) }
        }
    } })
    Foot("El espacio libre empuja lo de arriba hacia arriba y lo de abajo hacia abajo. Para mover un icono, déjalo presionado y arrástralo.")
    Spacer(12.dp)
    Group(Modifier, listOf { Option("Clima junto a la fecha", Weather.parse(Prefs.city)?.name ?: "Elegir ciudad") { show(Sheet.Weather) } })
    Head("Cuadrícula")
    Group(Modifier, listOf(
        { Stepper("Columnas", homeColumns, 3..6) { onGrid(g.copy(columns = it)) } },
        { Stepper("Filas", homeRows, 1..6) { onGrid(g.copy(rows = it)) } },
        { Switch("Nombres de los iconos", Prefs.names) { Prefs.saveNames(it) } },
    ))
    Foot("Si no caben todas las filas, se muestran las que caben.")
    Head("Páginas")
    Group(Modifier, listOf({ Switch("Página de música a la izquierda", Prefs.musicPage) { Prefs.saveMusicPage(it) } }, { Option("Páginas del inicio", Prefs.boards.size.toString()) { show(Sheet.Pages) } }))
    Spacer(12.dp)
    Group(Modifier, listOf { Option("Volver a lo del estilo", "") { Prefs.saveBlocks(emptyList()); onGrid(g.copy(columns = 0, rows = 0)) } })
}

@Composable
internal fun ColumnScope.LockSettings(host: Host, show: (Sheet?) -> Unit, onAccess: () -> Unit) = Scroll {
    Group(Modifier, buildList {
        add { Switch("Usar la de Vidrio", Prefs.lockScreen) { Prefs.saveLockScreen(it); if (it && !host.lockAllowed) host.allowLock() } }
        if (Prefs.lockScreen && !host.lockAllowed) add { Option("Permiso para mostrarse sobre otras apps", "Dar") { host.allowLock() } }
        add { Option("Ver cómo queda", "") { show(null); host.showLock() } }
    })
    Foot("La huella y la clave las sigue pidiendo tu celular: esta pantalla va antes y no las cambia.")
    Spacer(12.dp)
    Group(Modifier, buildList {
        add { Switch("Música y letra", Prefs.lockMusic) { Prefs.saveLockMusic(it) } }
        // Se cuentan junto con los globos: sin ellos no hay qué mostrar.
        if (Prefs.badges) add { Switch("Cuántas notificaciones hay", Prefs.lockNotes) { Prefs.saveLockNotes(it) } }
        add { Switch("Linterna y cámara", Prefs.lockTools) { Prefs.saveLockTools(it) } }
        if (!MusicState.hasAccess && (Prefs.lockMusic || Prefs.lockNotes)) add { Option("Permiso para la música y los avisos", "Dar", onAccess) }
    })
    Foot("De las notificaciones solo salen el icono y el número, nunca lo que dicen.")
}

@Composable
internal fun ColumnScope.PageSettings() = Scroll {
    if (Prefs.locked) { Foot(LOCKED); return@Scroll }
    val extra = Prefs.extra
    Group(Modifier, listOf<@Composable () -> Unit> { Box(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(16.dp, 6.dp), Alignment.CenterStart) { Label("1. Principal", 17.sp, weight = FontWeight.Normal) } } + extra.mapIndexed { i, p -> {
        fun move(to: Int) = Prefs.saveExtra(extra.toMutableList().apply { add(to, removeAt(i)) })
        val n = i + 2
        val things = p.count { !Board.isGap(it) }
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Label("$n. " + if (things == 0) "Vacía" else if (things == 1) "1 icono o widget" else "$things iconos o widgets", 17.sp, Modifier.weight(1f), FontWeight.Normal, lines = 2)
            Arrow("Subir la página $n", -90f, i > 0) { move(i - 1) }
            Arrow("Bajar la página $n", 90f, i < extra.lastIndex) { move(i + 1) }
            Box(Modifier.heightIn(min = Touch).semantics { contentDescription = "Quitar la página $n" }.clickable(null, null) {
                p.filter(Board::isWidget).let { gone -> if (gone.isNotEmpty()) Prefs.saveWidgets(Prefs.widgets - gone.toSet()) }
                Prefs.saveExtra(extra.filterIndexed { j, _ -> j != i })
            }.padding(horizontal = 12.dp), Alignment.Center) { Label("Quitar", 15.sp, color = Dim) }
        }
    } })
    Foot("Al quitar una página, sus aplicaciones siguen en el celular. Si te equivocas, toca «Deshacer».")
    Spacer(12.dp)
    Group(Modifier, buildList {
        if (Prefs.boards.size < Homes.MOST) add { Option("Agregar una página", "") { Prefs.saveExtra(extra + listOf(emptyList())) } }
        if (Undo.past.isNotEmpty()) add { Option("Deshacer el último cambio", "") { Undo.back() } }
    })
}

@Composable
internal fun ColumnScope.DockSettings(dock: List<AppInfo>, onGrid: (Grid) -> Unit, show: (Sheet?) -> Unit) = Scroll {
    Group(Modifier, listOf(
        {
            Row(Modifier.fillMaxWidth().padding(4.dp, 12.dp)) {
                dock.forEachIndexed { i, a ->
                    Column(Modifier.weight(1f).clickable(null, null, onClickLabel = "Cambiar") { show(Sheet.Slot(true, i)) }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                        AppTile(a, 48.dp)
                        Label(a.label, 12.sp, Modifier.padding(horizontal = 3.dp))
                    }
                }
            }
        },
        { Stepper("Iconos", Prefs.grid.dock, 2..5) { onGrid(Prefs.grid.copy(dock = it)) } },
        { Switch("Nombres en la barra", Prefs.dockNames) { Prefs.saveDockNames(it) } },
    ))
    Foot("Toca un icono para cambiarlo. El buscador siempre va al final.")
}

@Composable
internal fun ColumnScope.DrawerSettings(onGrid: (Grid) -> Unit, show: (Sheet?) -> Unit) = Scroll {
    Group(Modifier, listOf(
        { Stepper("Columnas", drawerColumns, 3..6) { onGrid(Prefs.grid.copy(drawer = it)) } },
        { Switch("Más usadas arriba", Prefs.often) { Prefs.saveOften(it) } },
        { Switch("Pestañas por grupo", Prefs.tabs) { Prefs.saveTabs(it) } },
        { Switch("Letras de la A a la Z", Prefs.letters) { Prefs.saveLetters(it) } },
        { Option("Aplicaciones ocultas", Prefs.hidden.size.takeIf { it > 0 }?.toString() ?: "Ninguna") { show(Sheet.Hidden) } },
    ))
}

@Composable
internal fun ColumnScope.IconSettings(packs: List<Pair<String, String>>, host: Host) = Scroll {
    val all = listOf("" to "Dibujos del estilo", IconPack.ORIGINAL to "Originales de cada aplicación") + packs
    Group(Modifier, buildList {
        all.forEach { (id, name) -> add { Pick(name, Prefs.pack == id) { Prefs.savePack(id) } } }
        add { Option("Abrir un tema de Infinix", ".xth o .zip") { host.addTheme() } }
        if (host.ownTheme(Prefs.pack)) add { Option("Borrar este tema", "") { host.removeTheme(Prefs.pack) } }
        add { Option("Buscar más paquetes", "Play Store") { host.findPacks() } }
    })
    Foot(if (packs.isEmpty()) "Los compatibles con Nova aparecen aquí al instalarlos. Los de la tienda de Infinix se abren desde su archivo." else "Lo que el paquete no trae queda con el icono del estilo. Los de la tienda de Infinix se abren desde su archivo.")
    Spacer(14.dp)
    Dial("Tamaño", { (Prefs.grid.size - .8f) / .45f }) { Prefs.saveGrid(Prefs.grid.copy(size = .8f + it * .45f)) }
    Label("Forma", 13.sp, Modifier.padding(4.dp, 6.dp, 4.dp, 0.dp), color = Dim)
    Row(Modifier.padding(bottom = 10.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) {
        IconShape.entries.forEach { s -> Chip(s.title, Prefs.shape == s) { Prefs.saveShape(s) } }
    }
}

@Composable
private fun Section(text: String) = Label(text, 18.sp, Modifier.padding(4.dp, 18.dp, 4.dp, 2.dp).semantics { heading() }, FontWeight.SemiBold)

@Composable
private fun <T> Chips(name: String, all: List<T>, now: T?, title: (T) -> String, onPick: (T) -> Unit) {
    Label(name, 13.sp, Modifier.padding(4.dp, 8.dp, 4.dp, 0.dp), color = Dim)
    Row(Modifier.padding(bottom = 6.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) { all.forEach { v -> Chip(title(v), v == now) { onPick(v) } } }
}

@Composable
internal fun ColumnScope.MusicSettings() = Scroll {
    val blocks = blocksOf(Prefs.blocks, skin.blocks)
    val spot = if (blocks.none { it.first == Block.Music && it.second }) null else Where.entries.firstOrNull { place(blocks, it) == blocks }
    Section("En el inicio")
    Chips("Qué se ve", Show.entries, cardShow, { it.title }) { Prefs.saveShow(it) }
    Chips("Dónde va", Where.entries, spot, { it.title }) { p -> Prefs.saveBlocks(place(blocks, p).map { (b, on) -> if (on) b.name else "-" + b.name }) }
    Section("Letra")
    Chips("Estilo", LyricStyle.entries, Prefs.lyricStyle, { it.title }) { Prefs.saveLyricStyle(it) }
    Chips("Alineación", LyricAlign.entries, Prefs.lyricAlign, { it.title }) { Prefs.saveLyricAlign(it) }
    Dial("Tamaño", { (Prefs.lyricSize - .8f) / .5f }) { Prefs.saveLyricSize(.8f + it * .5f) }
    Spacer(6.dp)
    Group(Modifier, listOf { Switch("Color de la carátula", Prefs.lyricTint) { Prefs.saveLyricTint(it) } })
    Section("Reproductor completo")
    Chips("Diseño", PlayerStyle.entries, Prefs.player, { it.title }) { Prefs.savePlayer(it) }
    Chips("Barra de avance", BarStyle.entries, Prefs.bar, { it.title }) { Prefs.saveBar(it) }
    Spacer(6.dp)
    Group(Modifier, listOf { Switch("Barra de volumen", Prefs.volumeBar) { Prefs.saveVolumeBar(it) } })
    Foot("Para volver aquí, deja presionado el reproductor.")
}

/** Se pregunta una sola vez; el sí lo confirma Android. */
@Composable
internal fun ColumnScope.MakeHome(step: (Int) -> Modifier, onLater: () -> Unit, onYes: () -> Unit) {
    Label("¿Usar Vidrio como launcher predeterminado?", 24.sp, step(0).padding(12.dp, 14.dp, 12.dp, 0.dp), FontWeight.Bold, spacing = -.02f, lines = 3, lineHeight = 30.sp)
    Label("Así se abre cada vez que toques el botón de inicio. Puedes volver al de antes en los ajustes del celular.", 16.sp, step(1).padding(12.dp, 8.dp, 12.dp, 18.dp), FontWeight.Normal, Dim, lines = 5, lineHeight = 22.sp)
    Box(step(2).fillMaxWidth().height(52.dp).clip(CircleShape).background(Color.White).clickable(onClick = onYes), Alignment.Center) { Label("Sí, usar Vidrio", 17.sp, color = Color.Black, weight = FontWeight.SemiBold) }
    Box(step(3).padding(top = 4.dp).fillMaxWidth().height(50.dp).clip(CircleShape).clickable(onClick = onLater), Alignment.Center) { Label("Ahora no", 17.sp) }
}

@Composable
internal fun ColumnScope.GestureSettings(show: (Sheet?) -> Unit) = Scroll {
    Group(Modifier, Gesture.entries.map { g -> { Option(g.title, Prefs.act(g).title) { show(Sheet.PickAct(g)) } } })
    Foot("Funcionan sobre cualquier parte vacía del inicio.")
}

@Composable
internal fun ColumnScope.ActPicker(g: Gesture, show: (Sheet?) -> Unit) = Scroll {
    Group(Modifier, Act.entries.map { a -> { Pick(a.title, Prefs.act(g) == a) { Prefs.saveAct(g, a); show(Sheet.Gestures) } } })
}

@Composable
internal fun ColumnScope.BackupSettings(host: Host) = Scroll {
    Group(Modifier, listOf({ Option("Guardar en un archivo", "") { host.saveBackup() } }, { Option("Recuperar de un archivo", "") { host.loadBackup() } }))
    Foot("Guarda tus iconos, tamaños, estilo, gestos y animaciones. La foto de fondo no va incluida. Recuperar reemplaza lo que tienes ahora.")
}

/** Lo que sale al dejar presionada una aplicación. */
@Composable
internal fun ColumnScope.AppMenu(m: Sheet.Menu, host: Host, onAddHome: (AppInfo) -> Unit, show: (Sheet?) -> Unit) = Scroll {
    val a = m.app
    val folder = Folders.of(a.key)
    val quick = remember(a) { if (folder != null) emptyList() else host.shortcuts(a) }
    if (quick.isNotEmpty()) { Group(Modifier, quick.map { q -> { Option(q.label, "") { show(null); q.run() } } }); Spacer(12.dp) }
    Group(Modifier, buildList {
        val free = !Prefs.locked
        if (free && m.at == Spot.Dock) Prefs.dock.indexOf(a.key).let { i -> if (i >= 0) add { Option("Cambiar por otra", "") { show(Sheet.Slot(true, i)) } } }
        if (free && m.at == Spot.Home) add { Option("Cambiar o agrandar", "") { show(Sheet.Slot(false, 0, a.key)) } }
        if (!free) Unit
        else if (folder != null) add { Option("Editar la carpeta", "") { show(Sheet.FolderEdit(folder.id)) } }
        else if (m.at != Spot.Drawer) {
            add { Option("Crear una carpeta aquí", "") { show(Sheet.FolderEdit(Folders.make(a.key, m.at == Spot.Dock).id)) } }
            if (m.at == Spot.Home) Prefs.folders.take(4).forEach { f -> add { Option("Meter en «${f.name}»", "") { Folders.toggle(f, a.key); show(null) } } }
        }
        if (free && m.at == Spot.Home && folder == null) add { Option("Quitar del inicio", "") { Homes.remove(a.key); show(null) } }
        if (free && m.at == Spot.Drawer && Homes.at(a.key) < 0) add { Option("Poner en el inicio", "") { show(null); onAddHome(a) } }
        if (m.at == Spot.Drawer) add { Option("Ocultar de las aplicaciones", "") { Prefs.saveHidden(Prefs.hidden + a.key); show(null) } }
        if (folder == null) add { Option("Información", "") { show(null); host.info(a) } }
        if (!a.system) add { Option("Desinstalar", "") { show(null); host.uninstall(a) } }
    })
    if (Prefs.locked && m.at != Spot.Drawer) Foot(LOCKED)
}

/** Campo de texto de una línea dentro de un menú. */
@Composable
private fun Field(value: String, hint: String, onChange: (String) -> Unit) = Box(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(Frosted).border(.8.dp, Line, CircleShape).padding(horizontal = 18.dp), Alignment.CenterStart,
) {
    BasicTextField(value, onChange, Modifier.fillMaxWidth(), singleLine = true, textStyle = TextStyle(Color.White, 17.sp), cursorBrush = SolidColor(Color.White),
        decorationBox = { inner -> Box(Modifier.heightIn(min = Touch), Alignment.CenterStart) { if (value.isEmpty()) Label(hint, 17.sp, color = Dim, weight = FontWeight.Normal); inner() } })
}

@Composable
internal fun ColumnScope.WeatherSettings(show: (Sheet?) -> Unit) {
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val found by produceState(emptyList<City>(), text) {
        delay(400)
        value = runCatching { Weather.search(text) }.onFailure { if (it is CancellationException) throw it; note = "Sin conexión. Prueba otra vez." }.getOrDefault(emptyList())
        if (value.isNotEmpty()) note = "" else if (note.isEmpty() && text.trim().length > 2) note = "No encontré esa ciudad."
    }
    Field(text, "Escribe tu ciudad") { text = it; note = "" }
    Spacer(12.dp)
    Scroll {
        if (found.isNotEmpty()) Group(Modifier, found.map { c -> { Option(c.name, c.region) { Prefs.saveCity(Weather.pack(c)); show(Sheet.Home) } } })
        if (found.isEmpty() && Prefs.city.isNotEmpty()) Group(Modifier, listOf { Option("Quitar el clima", Weather.parse(Prefs.city)?.name.orEmpty()) { Prefs.saveCity(""); show(Sheet.Home) } })
        Foot(note.ifEmpty { "No usa tu ubicación: solo la ciudad que escribas. Los datos son de Open-Meteo." })
    }
}

/** Lo que hay dentro de una carpeta. */
@Composable
internal fun ColumnScope.FolderView(f: Folder, apps: List<AppInfo>, onOpen: (AppInfo) -> Unit) {
    val by = remember(apps) { apps.associateBy { it.key } }
    val inside = f.apps.mapNotNull { by[it] }
    if (inside.isEmpty()) Foot("Está vacía. Toca «Editar» para meter aplicaciones.") else AppGrid(inside, { false }) { onOpen(it) }
}

@Composable
internal fun ColumnScope.FolderEditor(f: Folder, apps: List<AppInfo>, show: (Sheet?) -> Unit) {
    Field(f.name, "Nombre de la carpeta") { Folders.change(f.copy(name = it.take(24))) }
    Spacer(14.dp)
    Box(Modifier.weight(1f, false)) { AppGrid(apps, { it.key in f.apps }) { Folders.toggle(f, it.key) } }
    Spacer(12.dp)
    Group(Modifier, listOf { Option("Deshacer la carpeta", "") { show(null); Folders.undo(f) } })
}
