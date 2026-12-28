package app.vidrio.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.semantics.stateDescription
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
import app.vidrio.data.Always
import app.vidrio.data.LockAsk
import app.vidrio.data.LockBack
import app.vidrio.data.LockPart
import app.vidrio.data.piecesOf
import app.vidrio.data.LockFace
import app.vidrio.data.LockLook
import app.vidrio.data.LockTint
import app.vidrio.data.Show
import app.vidrio.data.Weather
import app.vidrio.data.blocksOf
import app.vidrio.music.MusicState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Medidas que valen ahora: las elegidas o las del estilo. */
val homeColumns: Int get() = Prefs.grid.columns.takeIf { it > 0 } ?: skin.columns
val homeRows: Int get() = Prefs.grid.rows.takeIf { it > 0 } ?: skin.rows
val drawerColumns: Int get() = Prefs.grid.drawer.takeIf { it > 0 } ?: skin.columns

@Composable
internal fun ColumnScope.Scroll(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), content = content)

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
internal fun Stepper(name: String, value: Int, range: IntRange, text: (Int) -> String = { it.toString() }, onChange: (Int) -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Label(name, 17.sp, Modifier.weight(1f), FontWeight.Normal, lines = 2)
    Sign("Menos: $name", false, value > range.first) { onChange(value - 1) }
    Swap(value, dy = 8) { Label(text(it), 17.sp, Modifier.widthIn(min = 26.dp), FontWeight.SemiBold, align = TextAlign.Center) }
    Sign("Más: $name", true, value < range.last) { onChange(value + 1) }
}

@Composable
private fun Sign(name: String, plus: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val press = pressAmount(source)
    Box(Modifier.size(Touch).semantics { contentDescription = name }.clickable(source, null, enabled, onClick = onClick).graphicsLayer { alpha = if (enabled) 1f else .3f }, Alignment.Center) {
        Box(Modifier.size(30.dp).graphicsLayer { pressed(press.value) }.drawBehind {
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
    Foot("El espacio libre separa lo de arriba de lo de abajo.")
    Head("Cuadrícula")
    Group(Modifier, listOf(
        { Stepper("Columnas", homeColumns, 3..6) { onGrid(g.copy(columns = it)) } },
        { Stepper("Filas", homeRows, 1..6) { onGrid(g.copy(rows = it)) } },
        { Switch("Nombres de los iconos", Prefs.names) { Prefs.saveNames(it) } },
    ))
    Foot("Para mover un icono, déjalo presionado y arrástralo.")
    Head("Páginas")
    Group(Modifier, listOf({ Switch("Página de música a la izquierda", Prefs.musicPage) { Prefs.saveMusicPage(it) } }, { Option("Páginas del inicio", Prefs.boards.size.toString()) { show(Sheet.Pages) } }))
    Head("Otros")
    Group(Modifier, listOf(
        { Option("Clima junto a la fecha", Weather.parse(Prefs.city)?.name ?: "Elegir ciudad") { show(Sheet.Weather) } },
        { Option("Volver a lo del estilo", "") { Prefs.saveBlocks(emptyList()); onGrid(g.copy(columns = 0, rows = 0)) } },
    ))
}

@Composable
internal fun ColumnScope.LockSettings(scene: Scene, apps: List<AppInfo>, host: Host, show: (Sheet?) -> Unit, onAccess: () -> Unit) = Scroll {
    val l = Prefs.lock
    fun set(v: LockLook) = Prefs.saveLock(v)
    Group(Modifier, buildList {
        add { Switch("Usar la de Vidrio", Prefs.lockScreen) { Prefs.saveLockScreen(it); if (it && !host.lockAllowed) host.allowLock() } }
        if (Prefs.lockScreen && !host.lockAllowed) add { Option("Permiso para mostrarse sobre otras apps", "Dar") { host.allowLock() } }
        if (Prefs.lockScreen) add { Choice("Pedir la huella", LockAsk.entries, l.ask, { it.title }) { set(l.copy(ask = it)) } }
        add { Option("Ver cómo queda", "") { show(null); host.showLock() } }
    })
    Foot("La huella y la clave son las de tu celular: Vidrio las llama, pero no las ve ni las cambia.")
    // Apagada no hay nada más que ajustar.
    if (!Prefs.lockScreen) return@Scroll
    Head("Estilo")
    LockSkins(scene)
    Head("Hora")
    Group(Modifier, listOf(
        { Choice("Diseño", LockFace.entries, l.face, { it.title }) { set(l.copy(face = it)) } },
        { Choice("Color", LockTint.entries, l.tint, { it.title }) { set(l.copy(tint = it)) } },
        { Dial("Tamaño", { (Prefs.lock.size - .7f) / .5f }) { set(Prefs.lock.copy(size = .7f + it * .5f)) } },
    ))
    Head("Fondo")
    Group(Modifier, listOf(
        { Choice("Imagen", LockBack.entries, l.back, { it.title }) { if (it == LockBack.Photo) host.pickLockPhoto() else if (it == LockBack.Several) host.pickLockPhotos() else set(l.copy(back = it)) } },
        { Dial("Oscurecer", { Prefs.lock.shade / .7f }) { set(Prefs.lock.copy(shade = it * .7f)) } },
        { Dial("Desenfocar", { Prefs.lock.blur }) { set(Prefs.lock.copy(blur = it)) } },
    ))
    Head("Qué se ve")
    Group(Modifier, buildList {
        add { Switch("Música y letra", Prefs.lockMusic) { Prefs.saveLockMusic(it) } }
        // Se cuentan junto con los globos: sin ellos no hay qué mostrar.
        if (Prefs.badges) add { Switch("Cuántas notificaciones hay", Prefs.lockNotes) { Prefs.saveLockNotes(it) } }
        if (!MusicState.hasAccess && (Prefs.lockMusic || Prefs.lockNotes)) add { Option("Permiso para la música y los avisos", "Dar", onAccess) }
        add { Option("Más secciones", piecesOf(Prefs.lockParts, LockPart.entries).count { it.second }.takeIf { it > 0 }?.toString() ?: "Ninguna") { show(Sheet.LockParts) } }
        add { Option("Frase", l.phrases.let { if (it.size > 1) "${it.size} que cambian" else it.firstOrNull()?.take(18) ?: "Ninguna" }) { show(Sheet.LockPhrases) } }
        add { Option("Botón izquierdo", sideName(l.left, apps)) { show(Sheet.LockSide(false)) } }
        add { Option("Botón derecho", sideName(l.right, apps)) { show(Sheet.LockSide(true)) } }
    })
    Head("Hora siempre a la vista")
    Group(Modifier, listOf(
        { Choice("Mostrar la hora", Always.entries, l.always, { it.title }) { set(l.copy(always = it)) } },
        { Option("Ver cómo queda la hora", "") { show(null); host.showLock(true) } },
    ))
    Foot("Gasta más batería que la de fábrica: si tu celular trae una, usa esa. Se apaga en el bolsillo y con menos de 15 % de carga.")
}

private fun sideName(k: String, apps: List<AppInfo>) = when (k) { "" -> "Nada"; LockLook.TORCH -> "Linterna"; LockLook.CAMERA -> "Cámara"; else -> apps.firstOrNull { it.key == k }?.label ?: "Nada" }

@Composable
internal fun ColumnScope.LockSidePicker(right: Boolean, apps: List<AppInfo>, show: (Sheet?) -> Unit) {
    val now = if (right) Prefs.lock.right else Prefs.lock.left
    fun set(k: String) { Prefs.saveLock(if (right) Prefs.lock.copy(right = k) else Prefs.lock.copy(left = k)); show(Sheet.Lock) }
    Group(Modifier, listOf(LockLook.TORCH, LockLook.CAMERA, "").map { k -> { Pick(sideName(k, apps), now == k) { set(k) } } })
    Head("O una aplicación, que se abre al desbloquear")
    AppGrid(apps, { it.key == now }) { set(it.key) }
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
                p.filter(Board::isWidget).forEach(Homes::forget)
                Prefs.saveExtra(extra.filterIndexed { j, _ -> j != i })
            }.padding(horizontal = 12.dp), Alignment.Center) { Label("Quitar", 15.sp, color = Dim) }
        }
    } })
    Foot("Al quitar una página, sus aplicaciones siguen en el celular. Si te equivocas, vuelve atrás y toca «Deshacer el último cambio».")
    Spacer(12.dp)
    if (Prefs.boards.size < Homes.MOST) Group(Modifier, listOf { Option("Agregar una página", "") { Prefs.saveExtra(extra + listOf(emptyList())) } })
}

@Composable
internal fun ColumnScope.DockSettings(dock: List<AppInfo>, onGrid: (Grid) -> Unit, show: (Sheet?) -> Unit) = Scroll {
    Group(Modifier, listOf(
        {
            Row(Modifier.fillMaxWidth().padding(4.dp, 12.dp)) {
                dock.forEach { a ->
                    Column(Modifier.weight(1f).clickable(null, null, onClickLabel = "Cambiar") { show(Sheet.Slot(true, Prefs.dock.indexOf(a.key))) }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                        AppTile(a, 48.dp)
                        Label(a.label, 12.sp, Modifier.padding(horizontal = 3.dp))
                    }
                }
            }
        },
        { Stepper("Cuántos iconos", Prefs.grid.dock, 2..5) { onGrid(Prefs.grid.copy(dock = it)) } },
        { Switch("Nombres en la barra", Prefs.dockNames) { Prefs.saveDockNames(it) } },
    ))
    Foot("Toca un icono para cambiarlo. El buscador siempre va al final.")
}

@Composable
internal fun ColumnScope.DrawerSettings(host: Host, onGrid: (Grid) -> Unit, show: (Sheet?) -> Unit) = Scroll {
    Group(Modifier, listOf(
        { Stepper("Columnas", drawerColumns, 3..6) { onGrid(Prefs.grid.copy(drawer = it)) } },
        { Switch("Más usadas arriba", Prefs.often) { Prefs.saveOften(it) } },
        { Switch("Pestañas por grupo", Prefs.tabs) { Prefs.saveTabs(it) } },
        { Switch("Letras de la A a la Z", Prefs.letters) { Prefs.saveLetters(it) } },
    ))
    Foot("Al buscar sirven las iniciales: «mp» encuentra Mercado Pago. Para cambiar una de grupo, déjala presionada.")
    Head("Ocultas")
    Group(Modifier, listOf(
        { Option("Aplicaciones ocultas", if (Prefs.hideLock) "Protegidas" else Prefs.hidden.size.takeIf { it > 0 }?.toString() ?: "Ninguna") { if (Prefs.hideLock) host.verify { show(Sheet.Hidden) } else show(Sheet.Hidden) } },
        // También para apagarlo: si no, cualquiera lo quitaría.
        { Switch("Pedir huella o clave para verlas", Prefs.hideLock) { v -> host.verify { Prefs.saveHideLock(v) } } },
    ))
}

@Composable
internal fun ColumnScope.IconSettings(packs: List<Pair<String, String>>, host: Host, onAccess: () -> Unit) = Scroll {
    val all = listOf("" to "Dibujos del estilo", IconPack.ORIGINAL to "Originales de cada aplicación") + packs
    Group(Modifier, buildList {
        add { Choice("Forma", IconShape.entries, Prefs.shape, { it.title }) { Prefs.saveShape(it) } }
        add { Dial("Tamaño", { (Prefs.grid.size - .8f) / .45f }) { Prefs.saveGrid(Prefs.grid.copy(size = .8f + it * .45f)) } }
        add { Switch("Globos de notificaciones", Prefs.badges) { Prefs.saveBadges(it) } }
        if (Prefs.badges && !MusicState.hasAccess) add { Option("Permiso para contarlas", "Dar", onAccess) }
    })
    Head("Paquete")
    Group(Modifier, buildList {
        all.forEach { (id, name) -> add { Pick(name, Prefs.pack == id) { Prefs.savePack(id) } } }
        if (host.ownTheme(Prefs.pack)) add { Option("Borrar este tema", "") { host.removeTheme(Prefs.pack) } }
    })
    Head("Conseguir más")
    Group(Modifier, listOf(
        { Option("Abrir un tema de Infinix", ".xth o .zip") { host.addTheme() } },
        { Option("Buscar paquetes en Play Store", "") { host.findPacks() } },
    ))
    Foot("Los compatibles con Nova aparecen aquí al instalarlos. Lo que un paquete no trae queda con el icono del estilo.")
}

/** Una fila con lo elegido a la derecha; al tocarla muestra ahí mismo todas las opciones, sin cortar ninguna. */
@Composable
internal fun <T> Choice(name: String, all: List<T>, now: T?, title: (T) -> String, none: String = "", demo: (@Composable () -> Unit)? = null, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 1f else 0f, Motion.move(Motion.FAST), label = "desplegar")
    // Abierta cerca del borde, la lista baja sola para que se vean todas las opciones.
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(open) { if (open) { delay(Motion.ms(if (Motion.off) 0 else Motion.MEDIUM) + 30L); view.bringIntoView() } }
    Column(Modifier.bringIntoViewRequester(view).animateContentSize(Motion.move(Motion.MEDIUM))) {
        Line({ open = !open }, Modifier.semantics(mergeDescendants = true) { stateDescription = if (open) "Desplegado" else "Plegado" }) {
            NameAndNote(name, now?.let(title) ?: none)
            // La flecha apunta hacia abajo: esto se abre aquí, no lleva a otra pantalla.
            Box(Modifier.size(11.dp, 6.dp).graphicsLayer { rotationZ = 180f * turn }.drawBehind {
                val w = 2.dp.toPx(); val c = Color(0x80FFFFFF)
                drawLine(c, Offset.Zero, Offset(size.width / 2, size.height), w, StrokeCap.Round)
                drawLine(c, Offset(size.width / 2, size.height), Offset(size.width, 0f), w, StrokeCap.Round)
            })
        }
        if (open) FlowRow(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp), Arrangement.spacedBy(7.dp)) { all.forEach { v -> Chip(title(v), v == now) { onPick(v) } } }
        if (open) demo?.invoke()
    }
}

@Composable
internal fun ColumnScope.MusicSettings(host: Host, show: (Sheet?) -> Unit) = Scroll {
    if (MusicState.title != null) { Group(Modifier, listOf { Option("Corregir esta canción", "") { show(Sheet.Song) } }); Foot("Si la letra o el video no son los suyos, o la letra va corrida."); Spacer(12.dp) }
    Group(Modifier, listOf { Choice("En el inicio", Show.entries, cardShow, { it.title }) { Prefs.saveShow(it) } })
    Foot("Para moverla o quitarla del inicio, entra a Opciones → Inicio.")
    Head("Reproductor")
    Group(Modifier, listOf(
        { Choice("Diseño", PlayerStyle.entries, Prefs.player, { it.title }) { Prefs.savePlayer(it) } },
        { Choice("Barra de avance", BarStyle.entries, Prefs.bar, { it.title }) { Prefs.saveBar(it) } },
        { Switch("Barra de volumen", Prefs.volumeBar) { Prefs.saveVolumeBar(it) } },
        { Option("Ecualizador", when (Prefs.eq) { "" -> "Elegir"; Prefs.EQ_HIDDEN -> "Sin botón"; else -> "Elegido" }) { show(Sheet.Equalizer) } },
    ))
    Head("Letra")
    Group(Modifier, listOf(
        { Choice("Estilo", LyricStyle.entries, Prefs.lyricStyle, { it.title }) { Prefs.saveLyricStyle(it) } },
        { Choice("Alineación", LyricAlign.entries, Prefs.lyricAlign, { it.title }) { Prefs.saveLyricAlign(it) } },
        { Dial("Tamaño", { (Prefs.lyricSize - .8f) / .5f }) { Prefs.saveLyricSize(.8f + it * .5f) } },
        { Switch("Color de la carátula", Prefs.lyricTint) { Prefs.saveLyricTint(it) } },
    ))
    Head("YouTube")
    Group(Modifier, buildList {
        add { Switch("Ver los videos aquí", Prefs.youtube) { Prefs.saveYoutube(it) } }
        add { Switch("Seguir en una ventana pequeña", Prefs.tubeMini) { Prefs.saveTubeMini(it) } }
        add { Switch("También sobre otras aplicaciones", Prefs.tubeOut) { Prefs.saveTubeOut(it); if (it && !host.lockAllowed) host.allowLock() } }
        if (Prefs.tubeOut && !host.lockAllowed) add { Option("Permiso para mostrarse sobre otras apps", "Dar") { host.allowLock() } }
        add { Switch("Subtítulos", Prefs.captions) { Prefs.saveCaptions(it) } }
    })
    Foot("El video de YouTube sigue en la página de música. También puedes mandar uno con Compartir y elegir Vidrio.")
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
    // La copia dice cuáles están ocultas y recuperar una puede quitar la protección.
    fun safe(then: () -> Unit) = if (Prefs.hideLock) host.verify(then) else then()
    Group(Modifier, listOf({ Option("Guardar en un archivo", "") { safe(host::saveBackup) } }, { Option("Recuperar de un archivo", "") { safe(host::loadBackup) } }))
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
        if (free && m.at != Spot.Drawer) add { Option("Al deslizar hacia arriba", if (a.key in Prefs.swipes) "Elegido" else "Nada") { show(Sheet.Swipe(a.key)) } }
        if (free && m.at == Spot.Home && folder == null) add { Option("Quitar del inicio", "") { Homes.remove(a.key); show(null) } }
        if (free && m.at == Spot.Drawer && Homes.at(a.key) < 0) add { Option("Poner en el inicio", "") { show(null); onAddHome(a) } }
        if (m.at == Spot.Drawer && Prefs.tabs) add { Choice("Grupo", app.vidrio.data.Group.entries, a.shelf, { it.title }) { Prefs.saveGroup(a, it) } }
        if (m.at == Spot.Drawer) add { Option("Ocultar de las aplicaciones", "") { Prefs.saveHidden(Prefs.hidden + a.key); show(null) } }
        if (folder == null) add { Option("Nombre e icono", if (a.key in Prefs.faces) "Cambiado" else "") { show(Sheet.Face(a.key)) } }
        if (folder == null) add { Option("Información", "") { show(null); host.info(a) } }
        if (!a.system) add { Option("Desinstalar", "") { show(null); host.uninstall(a) } }
    })
    if (Prefs.locked && m.at != Spot.Drawer) Foot(LOCKED)
}

/** Qué abre un icono al deslizar el dedo hacia arriba sobre él. */
@Composable
internal fun ColumnScope.SwipePicker(key: String, apps: List<AppInfo>, host: Host, show: (Sheet?) -> Unit) {
    val now = Prefs.swipes[key]
    fun set(to: String?) { Homes.swipe(key, to); show(null) }
    val all = remember(apps, Prefs.folders, key) { val by = apps.associateBy { it.key }; (Prefs.folders.map { it.tile(by) } + apps).filter { it.key != key } }
    Group(Modifier, listOf(
        { Pick("Nada", now == null) { set(null) } },
        { Option("Un widget que se asoma", if (now != null && Board.isWidget(now)) host.widgetName(now) else "") { show(Sheet.WidgetsFor(key)) } },
    ))
    Head("O una carpeta o aplicación")
    AppGrid(all, { it.key == now }) { set(it.key) }
}

/** Las que la persona ocultó, para abrirlas desde aquí. */
@Composable
internal fun ColumnScope.HiddenApps(apps: List<AppInfo>, show: (Sheet?) -> Unit, onOpen: (AppInfo) -> Unit) {
    val secret = apps.filter { it.key in Prefs.hidden }
    if (secret.isEmpty()) Foot("No has ocultado ninguna.") else Box(Modifier.weight(1f, false)) { AppGrid(secret, { false }) { show(null); onOpen(it) } }
    Spacer(12.dp)
    Group(Modifier, listOf { Option("Elegir cuáles ocultar", "") { show(Sheet.HiddenEdit) } })
}

@Composable
internal fun ColumnScope.WallSettings(onPick: () -> Unit) = Scroll {
    Group(Modifier, listOf({ Option("Elegir una foto", "", onPick) }, { Switch("Colores según el fondo", Prefs.tinted) { Prefs.saveTinted(it) } }))
    Foot(if (Prefs.tinted && wallTint == Color.White) "Esta foto casi no tiene color: se quedan los del estilo." else "Los menús, la barra, los interruptores y la hora toman el color que más se nota en tu foto.")
}

/** Campo de texto de una línea dentro de un menú. */
@Composable
internal fun Field(value: String, hint: String, onDone: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default, onChange: (String) -> Unit) = Box(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(Frosted).border(.8.dp, Line, CircleShape).padding(horizontal = 18.dp), Alignment.CenterStart,
) {
    BasicTextField(value, onChange, Modifier.fillMaxWidth(), singleLine = true, keyboardActions = onDone, textStyle = TextStyle(Color.White, 17.sp), cursorBrush = SolidColor(Color.White),
        decorationBox = { inner -> Box(Modifier.heightIn(min = Touch), Alignment.CenterStart) { if (value.isEmpty()) Label(hint, 17.sp, color = Dim, weight = FontWeight.Normal); inner() } })
}

@Composable
internal fun ColumnScope.WeatherSettings(done: () -> Unit) {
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
        if (found.isNotEmpty()) Group(Modifier, found.map { c -> { Option(c.name, c.region) { Prefs.saveCity(Weather.pack(c)); done() } } })
        if (found.isEmpty() && Prefs.city.isNotEmpty()) Group(Modifier, listOf { Option("Quitar el clima", Weather.parse(Prefs.city)?.name.orEmpty()) { Prefs.saveCity(""); done() } })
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
