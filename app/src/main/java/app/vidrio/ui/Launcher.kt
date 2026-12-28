package app.vidrio.ui

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vidrio.data.Act
import app.vidrio.data.AppInfo
import app.vidrio.data.Apps
import app.vidrio.data.Block
import app.vidrio.data.Board
import app.vidrio.data.Face
import app.vidrio.data.Folders
import app.vidrio.data.IconShelf
import app.vidrio.data.Grid
import app.vidrio.data.PlayerStyle
import app.vidrio.music.YouTube
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import app.vidrio.data.Phone
import app.vidrio.data.Moving
import app.vidrio.data.Prefs
import app.vidrio.data.Where
import app.vidrio.data.Show
import app.vidrio.data.TileSize
import app.vidrio.data.WidgetApp
import app.vidrio.data.WidgetPick
import app.vidrio.data.blocksOf
import app.vidrio.music.CoverVideo
import app.vidrio.music.LyricLine
import app.vidrio.music.MusicState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo que solo puede hacer la actividad. */
interface Host {
    fun launch(app: AppInfo, from: Rect?)
    fun web(query: String)
    fun voice(onText: (String) -> Unit)
    fun equalizer()
    fun equalizers(apps: List<AppInfo>): List<EqChoice>
    fun musicAccess()
    fun openPlayer()
    fun pickWallpaper()
    fun makeHome()
    fun shortcuts(app: AppInfo): List<Quick>
    fun info(app: AppInfo)
    fun uninstall(app: AppInfo)
    fun say(text: String)
    fun notices()
    fun packs(): List<Pair<String, String>>
    fun findPacks()
    /** Abrir el archivo de un tema de Infinix. */
    fun addTheme()
    fun removeTheme(id: String)
    /** Es un tema abierto a mano, que se puede borrar. */
    fun ownTheme(id: String): Boolean
    /** Las aplicaciones que traen widgets. Es lento: se llama fuera de la pantalla. */
    fun widgetApps(): List<WidgetApp>
    /** Pide el permiso y los ajustes que hagan falta y avisa cuando está listo, con su nombre en el inicio. */
    fun addWidget(w: WidgetPick, onReady: (String) -> Unit)
    fun widgetView(key: String): View?
    fun widgetName(key: String): String
    fun sizeWidget(v: View, w: Dp, h: Dp)
    /** Tiene permiso para salir sola al apagar la pantalla. */
    val lockAllowed: Boolean
    fun allowLock()
    /** Pide la huella o la clave del celular y sigue solo si es correcta. */
    fun verify(then: () -> Unit)
    /** Los dibujos de un paquete o tema. Es lento: se llama fuera de la pantalla. */
    fun shelf(pack: String, app: AppInfo): IconShelf?
    /** Le pone un icono a una sola aplicación: [Face.ORIGINAL], vacío para el de siempre, o un dibujo. */
    fun setIcon(app: AppInfo, art: String)
    fun setIcon(app: AppInfo, d: android.graphics.drawable.Drawable)
    fun pickIcon(app: AppInfo)
    /** Muestra la pantalla de bloqueo, o la hora siempre a la vista. */
    fun showLock(always: Boolean = false)
    fun pickLockPhoto()
    /** Varias fotos para que se turnen en la pantalla de bloqueo. */
    fun pickLockPhotos()
    /** Muestra la pregunta de Android para un permiso; la respuesta cambia [app.vidrio.data.Phone.asked]. */
    fun ask(permission: String)
    fun saveBackup()
    fun loadBackup()
}

@Composable
fun Launcher(
    scene: Scene, apps: List<AppInfo>, host: Host, homePress: Int, isHome: Boolean, resumed: Boolean, entries: Int = 0,
    startPage: Int = 1, startSheet: Sheet? = null, startSearch: Boolean = false, sampleLyrics: List<LyricLine>? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // Las páginas se cuentan 0 música, 1 la principal, 2 la siguiente del inicio… y al final las aplicaciones, aunque la de música esté apagada.
    val first = if (Prefs.musicPage) 0 else 1
    val homes = Prefs.boards.size
    val pager = rememberPagerState((if (startPage == 2) homes + 1 else startPage) - first) { Prefs.boards.size + 2 - first }
    remember { Undo.reset(); Homes.last = 0; true }
    var sheet by remember { mutableStateOf(startSheet) }
    var searching by remember { mutableStateOf(startSearch) }
    var query by remember { mutableStateOf("") }
    var where by remember { mutableStateOf(Where.Web) }
    var clean by remember { mutableStateOf(false) }
    val open by animateFloatAsState(if (searching) 1f else 0f, Motion.open(Prefs.play(Moving.Find), if (searching) Motion.MEDIUM else Motion.QUICK), label = "buscador")
    // Al cerrarse conserva lo que mostraba hasta que termina de irse.
    var asked by remember { mutableStateOf(query to where) }
    if (searching) asked = query to where
    val veilOff by animateFloatAsState(if (clean) 1f else 0f, Motion.move(if (clean) Motion.QUICK else Motion.FAST), label = "limpio")
    scene.raw = { first + pager.currentPage + pager.currentPageOffsetFraction }
    // Entre las páginas del inicio ni la barra ni el fondo cambian: para ellos es una sola.
    scene.pos = { val x = scene.raw(); val n = Prefs.boards.size; if (x <= 1f) x else 1f + (x - n).coerceAtLeast(0f) }
    scene.search = { open.coerceIn(0f, 1f) }

    /** Saca de las carpetas, del inicio y de la barra lo que ya no está instalado. */
    fun clean(keys: MutableSet<String>) {
        val kept = Prefs.folders.filter { Homes.at(it.key) >= 0 || it.key in Prefs.dock }.map { f -> f.copy(apps = f.apps.filter { it in keys || Apps.unsure(it) }) }
        if (kept != Prefs.folders) Prefs.saveFolders(kept)
        kept.mapTo(keys) { it.key }
        Prefs.boards.flatten().filter { it !in keys && !Apps.unsure(it) && !Board.isGap(it) && !Board.isWidget(it) }.forEach(Homes::remove)
    }
    LaunchedEffect(apps) {
        if (apps.isEmpty()) return@LaunchedEffect
        // Se completa solo la primera vez o cuando se desinstaló algo que estaba puesto.
        val keys = apps.mapTo(HashSet()) { it.key }
        Prefs.keepOnly { it in keys || Apps.unsure(it) }
        clean(keys)
        Prefs.dock.filterTo(keys, Apps::unsure)
        val want = minOf(Prefs.grid.dock, apps.size)
        if (Prefs.dock.size < want || Prefs.dock.any { it !in keys }) Prefs.saveDock(fill(Prefs.dock, keys, Apps.defaults(apps.filter { it.profile == 0L }, Apps.dockGlyphs, count = want + 4), want))
        if (!Prefs.hasHome) Prefs.saveHome(fill(emptyList(), keys, Apps.defaults(apps.filter { it.profile == 0L }, Apps.homeGlyphs, Prefs.dock.toSet()), 10))
    }
    /** Al agrandar la cuadrícula o la barra, los puestos nuevos se llenan; al achicarla, los iconos quedan guardados. */
    fun setGrid(g: Grid) {
        val before = Prefs.grid
        Prefs.saveGrid(g)
        val keys = apps.mapTo(HashSet()) { it.key }.apply { Prefs.folders.mapTo(this) { it.key }; (Prefs.dock + Prefs.home).filterTo(this, Apps::unsure) }
        if (g.dock > before.dock && Prefs.dock.size < g.dock) Prefs.saveDock(fill(Prefs.dock, keys, Apps.defaults(apps.filter { it.profile == 0L }, Apps.dockGlyphs, count = g.dock + 4), g.dock))
        val want = homeColumns * homeRows
        if ((g.columns != before.columns || g.rows != before.rows) && Prefs.home.size < want && Prefs.home.none { Board.isGap(it) || Board.isWidget(it) }) Prefs.saveHome(fill(Prefs.home, keys, Apps.defaults(apps.filter { it.profile == 0L }, Apps.homeGlyphs, Prefs.dock.toSet(), want * 2), want))
    }
    val byKey = remember(apps, Prefs.folders) { val by = apps.associateBy { it.key }; by + Prefs.folders.associate { it.key to it.tile(by) } }
    val seen = remember(apps, Prefs.hidden) { apps.filter { it.key !in Prefs.hidden } }
    val drag = remember { Drag() }
    // Si algo falta, su puesto se ve vacío y los demás no se corren.
    fun tiles(keys: List<String>) = keys.map { if (Board.isGap(it)) Board.tile(it) else if (Board.isWidget(it)) widgetTile(it, host.widgetName(it)) else byKey[it] ?: Board.tile("hueco/~$it") }
    val dockPlan by remember { derivedStateOf { drag.dockPlan() } }
    val homePlan by remember { derivedStateOf { drag.plan() } }
    val dock = (dockPlan ?: Prefs.dock.take(Prefs.grid.dock)).mapNotNull { byKey[it] }
    LaunchedEffect(apps) {
        if (apps.isEmpty()) return@LaunchedEffect
        Undo.clean = { clean(apps.mapTo(HashSet()) { it.key }) }
        Undo.start()
        // Un arrastre cuenta entero, al soltar; y varios toques seguidos en un ajuste, como uno solo.
        snapshotFlow { if (drag.app != null) null else Prefs.layout }.collectLatest { if (it != null) { kotlinx.coroutines.delay(250); Undo.note(it) } }
    }

    val title = MusicState.title
    val artist = MusicState.artist
    val fix = songFix
    val lyrics = rememberLyrics(sampleLyrics)
    val fromTube = MusicState.shared != null || Prefs.youtube && YouTube.isApp(MusicState.current?.pkg)
    LaunchedEffect(title, artist, MusicState.outsideLong / 1000, fromTube, MusicState.shared?.id, fix.tube) {
        MusicState.tube = MusicState.shared?.id
        if (fromTube && MusicState.shared == null && fix.tube.isNotEmpty()) { MusicState.tube = fix.tube; return@LaunchedEffect }
        if (!fromTube || MusicState.shared != null || title == null || artist == null) return@LaunchedEffect
        CoverVideo.status = "Buscando"
        repeat(3) { n ->
            val found = runCatching { YouTube.find(title, artist, MusicState.outsideLong) }
            // Al cambiar de video a mitad de la búsqueda, manda el nuevo.
            coroutineContext.ensureActive()
            found.onSuccess { MusicState.tube = it; if (it == null) CoverVideo.status = "No apareció en YouTube"; return@LaunchedEffect }
            CoverVideo.status = CoverVideo.OFFLINE
            if (n < 2) kotlinx.coroutines.delay(15_000)
        }
    }
    val tube = MusicState.tube?.takeIf { it !in YouTube.failed }
    val video by produceState<String?>(null, title, artist, fromTube, fix.video, fix.title, fix.artist) {
        value = null
        if (fromTube) return@produceState
        CoverVideo.status = ""
        // Con el nombre escrito a mano, el disco que dice el reproductor ya no es de fiar.
        val mine = fix.title.isNotEmpty()
        val name = if (mine) fix.title else title; val by = if (mine) fix.artist else artist; val album = MusicState.album.takeIf { !mine }
        if (!fix.video) CoverVideo.status = "Lo quitaste para esta canción"
        else if (sampleLyrics == null && name != null && by != null) {
            CoverVideo.status = "Buscando"
            value = CoverVideo.find(context, name, by, album)
            // Apple rechaza a ratos cuando se le pregunta mucho; se insiste mientras siga la misma canción.
            repeat(3) { if (value == null && CoverVideo.status == CoverVideo.OFFLINE) { kotlinx.coroutines.delay(30_000); value = CoverVideo.find(context, name, by, album) } }
            if (value != null) CoverVideo.status = "Cargando" else if (CoverVideo.status != CoverVideo.OFFLINE) CoverVideo.status = "Esta canción no tiene"
        }
    }

    LaunchedEffect(MusicState.art) {
        val a = MusicState.art
        MusicState.tint = if (a == null) Color.White else withContext(Dispatchers.Default) { runCatching { tintOf(a.asAndroidBitmap().software()) }.getOrDefault(Color.White) }
    }
    // Una sola vez, cuando ya se ve el inicio: después queda en las opciones.
    LaunchedEffect(isHome, resumed, apps.isEmpty()) {
        if (isHome || !resumed || apps.isEmpty() || Prefs.asked || sheet != null) return@LaunchedEffect
        kotlinx.coroutines.delay(900)
        Prefs.saveAsked(); sheet = Sheet.MakeHome
    }

    // Con las ocultas protegidas, al salir de Vidrio se cierran para que nadie las encuentre abiertas.
    LaunchedEffect(resumed) { if (!resumed && Prefs.hideLock && (sheet == Sheet.Hidden || sheet == Sheet.HiddenEdit)) sheet = null }
    LaunchedEffect(entries) { if (entries > 0) scene.playEntry() }
    fun replay() { scope.launch { scene.playEntry() } }
    LaunchedEffect(homePress) {
        if (homePress == 0) return@LaunchedEffect
        sheet = null; searching = false; query = ""; where = Where.Web
        pager.animateScrollToPage(1 - first, animationSpec = Motion.move(Motion.FAST))
    }
    val at = first + pager.currentPage
    val page = if (at == 0) 0 else if (at <= homes) 1 else 2
    if (page == 1) Homes.last = at - 1 else Homes.last = Homes.last.coerceAtMost(homes - 1)
    // El video es solo de la página de música: en el inicio va el fondo de pantalla.
    val onMusic = first == 0 && (page == 0 || pager.targetPage == 0)
    val musicOn = blocksOf(Prefs.blocks, skin.blocks).any { it.first == Block.Music && it.second }
    LaunchedEffect(pager.settledPage) { if (first + pager.settledPage != 0) clean = false }
    // Al prender o apagar la página de música, se queda en el inicio.
    LaunchedEffect(first) { if (pager.currentPage != 1 - first && sheet == Sheet.Home) pager.scrollToPage(1 - first) }
    fun slide(raw: Int) { scope.launch { withFrameNanos { }; pager.animateScrollToPage((raw - first).coerceAtLeast(0), animationSpec = Motion.move(Motion.MEDIUM)) } }
    fun go(p: Int) = slide(if (p == 2) Prefs.boards.size + 1 else p)
    fun closeSearch() { searching = false; query = ""; where = Where.Web }
    /** Pone la aplicación donde quepa, empezando por la última página que se vio. */
    fun addHome(a: AppInfo) {
        if (Prefs.locked) return host.say(LOCKED)
        val i = Homes.add(a.key)
        if (i < 0) host.say(CROWDED) else if (i > 0) host.say("${a.label} quedó en la página ${i + 1}.")
    }
    /** Va al inicio, a la pila de otro widget o al deslizamiento de un icono, según [into]. */
    fun addWidget(w: WidgetPick, into: String) {
        if (Prefs.locked) return host.say(LOCKED)
        sheet = null
        host.addWidget(w) done@{ k ->
            if (Board.isWidget(into)) { Homes.stackOn(into, k); return@done }
            Prefs.saveWidgets(Prefs.widgets + (k to w.span(Homes.cellW, Homes.cellH, homeColumns, Homes.fitPage)))
            // Se muestra de una vez, para ver cómo quedó.
            if (into.isNotEmpty()) { Homes.swipe(into, k); sheet = Sheet.Pop(k, w.label); return@done }
            val i = Homes.add(k)
            if (i < 0) { Prefs.saveWidgets(Prefs.widgets - k); host.say(CROWDED) } else slide(i + 1)
        }
    }
    /** Lo escrito o dictado va directo al navegador, o al sitio elegido. */
    fun search(text: String, to: Where = where) {
        val t = text.trim()
        if (t.isNotEmpty()) { Prefs.searched(t); if (to == Where.Web) host.web(t) else if (!Phone.find(context, to, t)) host.say("Este celular no tiene con qué abrir eso.") }
        closeSearch()
    }
    fun launchApp(a: AppInfo, r: Rect?) {
        scene.tapped = r
        Folders.of(a.key)?.let { sheet = Sheet.FolderOpen(it.id); return }
        Prefs.used(a.key); host.launch(a, r) }
    /** Lo que hace deslizar hacia arriba sobre un icono; nulo si no tiene nada o si eso ya no está. */
    fun swipeOf(a: AppInfo): (() -> Unit)? {
        val to = Prefs.swipes[a.key] ?: return null
        if (Board.isWidget(to)) return { sheet = Sheet.Pop(to, a.label.ifEmpty { "Carpeta" }) }
        val b = byKey[to] ?: return null
        return { launchApp(b, null) }
    }
    fun hold(s: Sheet) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); sheet = s }
    val focus = LocalFocusManager.current
    val landing = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    fun drop() {
        val a = drag.app ?: return
        if (!drag.moved) { val s = drag.from; drag.clear(); sheet = if (Board.isWidget(a.key)) Sheet.Widget(a.key) else Sheet.Menu(a, s); return }
        val home = drag.home()
        val end = drag.save()
        if (end is String) host.say(end)
        val to = if (end is String) home else end as? Offset
        drag.landing = true
        landing[0] = scope.launch {
            val start = drag.at
            if (to != null && !Motion.off) animate(0f, 1f, animationSpec = Motion.move(Motion.FAST)) { v, _ -> drag.at = lerp(start, to, v) }
            drag.clear()
        }
    }
    fun grip(s: Spot, page: Int = Homes.last) = Grip(
        drag, s, page, { landing[0]?.cancel(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
        { focus.clearFocus(); if (s == Spot.Drawer) slide(Homes.last + 1) }, ::drop,
    )
    // Quieto encima de otro icono: se ofrece hacer una carpeta. Mientras tanto, los demás solo hacen sitio.
    val over by remember { derivedStateOf { drag.over() } }
    LaunchedEffect(over) {
        drag.folder = null
        if (over != null) { kotlinx.coroutines.delay(900); if (drag.active) { drag.folder = over; haptic.performHapticFeedback(HapticFeedbackType.LongPress) } }
    }
    // Con el dedo en un borde se pasa de página; después de la última se abre una nueva.
    val edge by remember { derivedStateOf { drag.edge(scene.size.width.toFloat(), with(density) { 26.dp.toPx() }) } }
    LaunchedEffect(edge) {
        while (edge != 0) {
            kotlinx.coroutines.delay(650)
            val to = drag.page + edge
            if (!drag.active || to < 0) break
            if (to >= Prefs.boards.size) { if (to >= Homes.MOST || drag.base.all { Board.isGap(it) || it == drag.app?.key }) break; Prefs.saveExtra(Prefs.extra + listOf(emptyList())); withFrameNanos { } }
            drag.turn(to); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            // Aparte: al llegar a la primera, este efecto se corta y cortaría también el movimiento.
            slide(to + 1)
        }
    }
    LaunchedEffect(drag.app == null) {
        if (drag.app != null) return@LaunchedEffect
        val gone = drag.tidy()
        // Al irse una página de antes, se sigue viendo la misma.
        if (gone.isNotEmpty()) pager.requestScrollToPage((at - gone.count { it <= at - 1 } - first).coerceAtLeast(1 - first))
    }
    // Llegó un video compartido, o se le dio reproducir desde el inicio.
    LaunchedEffect(MusicState.asked) {
        if (!MusicState.wanted) return@LaunchedEffect
        sheet = null; closeSearch()
        if (Prefs.musicPage) go(0) else { MusicState.wanted = false; host.openPlayer() }
    }
    LaunchedEffect(Undo.offer, sheet == null) { if (Undo.offer > 0 && sheet == null) { kotlinx.coroutines.delay(6000); Undo.offer = 0 } }
    fun openMusic() { if (Prefs.musicPage) go(0) else host.openPlayer() }
    fun act(a: Act) = when (a) {
        Act.None -> Unit
        Act.Apps -> go(2)
        Act.Search -> searching = true
        Act.Notices -> host.notices()
        Act.Music -> openMusic()
        Act.Play -> MusicState.playPause()
        Act.Options -> sheet = Sheet.Options
    }
    fun openEq() { if (Prefs.eq.isEmpty()) sheet = Sheet.Equalizer else host.equalizer() }

    BackHandler { if (searching) closeSearch() else if (at != 1) go(1) }

    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val ime = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val dockBottom = maxOf(18.dp, nav + 6.dp)
    val height = with(density) { scene.size.height.toDp() }

    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { scene.size = it }.carry(drag)) {
        Box(Modifier.fillMaxSize()) {
            scene.walls?.let { w ->
                // Un poco más ancho que la pantalla: el margen permite que se corra al cambiar de página.
                Box(Modifier.fillMaxSize().graphicsLayer {
                    scaleX = 1f + 2 * Wallpaper.MARGIN_DP * this.density / size.width
                    translationX = scene.wallShift(this.density)
                }) { Image(w.sharp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = scene.deep() }) {
                    Image(w.soft.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
                    Box(Modifier.fillMaxSize().background(skin.shade))
                }
            }
            if (first == 0 && title != null && tube == null && Prefs.player != PlayerStyle.BitChord && Prefs.player != PlayerStyle.Card && (MusicState.art != null || video != null)) Box(Modifier.fillMaxSize().graphicsLayer {
                val o = -scene.pos()
                translationX = o * size.width
                pageMove(o)
            }) {
                CoverStage(scene, MusicState.art, video.takeIf { onMusic }, resumed && MusicState.playing && (page == 0 || pager.targetPage == 0)) { veilOff }
            }
        }

        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 2, userScrollEnabled = !searching && sheet == null && drag.app == null) { n ->
            val here = first + n
            Box(Modifier.fillMaxSize().graphicsLayer { pageMove(here - scene.raw()) }) { when (here) {
                0 -> MusicPage(
                    scene, lyrics, video.takeIf { onMusic }, tube, resumed && page == 0, clean, status, nav, height,
                    { clean = !clean }, { sheet = Sheet.Players }, ::openEq, { hold(Sheet.Equalizer) }, host::musicAccess, host::openPlayer, { hold(Sheet.Music) },
                )
                in 1..homes -> HomePage(
                    scene, here - 1, ::tiles, drag, grip(Spot.Home, here - 1), homePlan.takeIf { drag.page == here - 1 }, ::swipeOf, { a, w, h -> WidgetStack(a.key, w, h, host, drag.app == null) }, lyrics, resumed && at == here, height, status, dockBottom + dockHeight + 30.dp, ::launchApp,
                    { hold(if (Board.isWidget(it.key)) Sheet.Widget(it.key) else Sheet.Menu(it, Spot.Home)) }, { hold(Sheet.Options) }, { act(Prefs.act(it)) }, { searching = true }, ::openMusic, { hold(Sheet.Music) }, host::musicAccess,
                )
                else -> VaultPage(scene, seen, grip(Spot.Drawer), page == 2, status, if (page == 2) maxOf(nav, ime) else nav, { sheet = Sheet.Options }, { hold(Sheet.Menu(it, Spot.Drawer)) }, ::launchApp)
            } }
        }

        // Se crea al llegar a la página de música y dura hasta que cambie el video.
        var tubeOn by remember(tube) { mutableStateOf(false) }
        if (onMusic && tube != null) SideEffect { tubeOn = true }
        if (tube != null && tubeOn) androidx.compose.runtime.key(tube) {
            TubeWindow(tube, scene, pager, page == 0, resumed, !searching && sheet == null && drag.app == null, status + 8.dp, dockBottom + dockHeight + 34.dp) { go(0) }
        }

        val keyboardUp = maxOf(ime + 10.dp, dockBottom)
        // Tocar fuera de la barra cierra el buscador.
        if (searching) Box(Modifier.fillMaxSize().clickable(null, null, onClickLabel = "Cerrar el buscador", onClick = ::closeSearch))

        Dock(
            scene, dock, drag, grip(Spot.Dock), ::swipeOf, { scene.search() }, searching, query, where.hint, { query = it }, ::launchApp, { searching = true },
            { host.voice { search(it) } },
            { search(query) },
            { hold(dock.getOrNull(it)?.let { a -> Sheet.Menu(a, Spot.Dock) } ?: Sheet.Dock) },
            Modifier.align(Alignment.BottomCenter).padding(start = if (skin.dockBare) 19.dp else 14.dp, end = if (skin.dockBare) 19.dp else 14.dp, bottom = if (searching) keyboardUp else dockBottom)
                .graphicsLayer { translationY = kotlin.math.abs(1f - scene.pos()).coerceAtMost(1f) * (140.dp.toPx() + nav.toPx()) },
        )
        // Encima de la barra, cerca del pulgar; la lupa sigue mandando lo escrito a internet.
        if (searching || open > .01f) BoxWithConstraints(Modifier.fillMaxSize()) {
            FindPanel(
                scene, seen, asked.first, asked.second, host, { where = it }, { t, w -> search(t, w) }, { a, r -> closeSearch(); launchApp(a, r) }, ::closeSearch,
                Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = keyboardUp + dockHeight + 10.dp).fillMaxWidth().graphicsLayer { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f); play(Prefs.play(Moving.Find), scene.search(), 70f) },
                (maxHeight - keyboardUp - dockHeight - status - 18.dp).coerceAtLeast(120.dp),
            )
        }
        val undo by animateFloatAsState(if (Undo.offer > 0 && page == 1 && sheet == null && !searching && drag.app == null) 1f else 0f, Motion.move(Motion.FAST), label = "deshacer")
        PageDots(scene, first, Modifier.align(Alignment.BottomCenter).padding(bottom = dockBottom + dockHeight + 12.dp).graphicsLayer { alpha = (1f - kotlin.math.abs(1f - scene.pos()) * 2f).coerceIn(0f, 1f) * (1f - scene.search()) * (1f - undo) })
        if (undo > .01f) Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = dockBottom + dockHeight).graphicsLayer { alpha = undo; scaleX = .9f + .1f * undo; scaleY = scaleX }
                .height(Touch).clickable(null, null) { Undo.back() }, Alignment.Center,
        ) { Box(Modifier.frost(scene, CircleShape, skin.smoke).padding(horizontal = 18.dp, vertical = 6.dp)) { Label("Deshacer", 15.sp) } }

        SideEffect { drag.top = with(density) { (status + 68.dp).toPx() } }
        RemoveZone(scene, drag, Modifier.align(Alignment.TopCenter).padding(top = status + 12.dp))
        Carried(drag)

        val eqs = remember(apps, sheet == Sheet.Equalizer) { if (sheet == Sheet.Equalizer) host.equalizers(apps) else emptyList() }
        Sheets(
            scene, sheet, apps, dock, eqs, isHome, maxOf(nav, ime), host, ::setGrid, ::addHome, ::launchApp, { sheet = it }, ::replay,
            { s, a ->
                if (s.dock) {
                    val list = Prefs.dock.toMutableList()
                    val old = list.indexOf(a.key)
                    // Si ya estaba en otro puesto, se intercambian en lugar de repetirse.
                    if (old >= 0) list[old] = list[s.index]
                    list[s.index] = a.key
                    Prefs.saveDock(list)
                } else if (a.key != s.key) {
                    // Cada puesto conserva su tamaño, esté en la página que esté.
                    val size = Prefs.sizes[s.key] ?: TileSize.One; val other = Prefs.sizes[a.key] ?: TileSize.One
                    val was = Homes.at(a.key) >= 0
                    Prefs.saveSizes(Prefs.sizes - s.key + (a.key to size) + (if (was) mapOf(s.key to other) else emptyMap()))
                    Prefs.boards.forEachIndexed { i, b -> if (a.key in b || s.key in b) Prefs.saveBoard(i, b.map { if (it == s.key) a.key else if (it == a.key) s.key else it }) }
                }
            },
            { sheet = null; host.pickWallpaper() }, { sheet = null; host.makeHome() }, host::musicAccess, ::addWidget,
        )
    }

    LaunchedEffect(scene.size, Prefs.wallpaper, skin.melts, skin.gray, skin.veil) {
        if (scene.size.width == 0) return@LaunchedEffect
        val walls = withContext(Dispatchers.Default) { Wallpaper.load(context, scene.size.width, scene.size.height, density.density, skin.melts, gray = skin.gray, veil = skin.veil) }
        scene.walls = walls
        wallTint = withContext(Dispatchers.Default) { runCatching { tintOf(walls.soft) }.getOrDefault(Color.White) }
    }
}

private const val CROWDED = "No queda sitio en ninguna página. Quita algo o haz una carpeta."

private fun fill(now: List<String>, keys: Set<String>, defaults: List<String>, want: Int): List<String> {
    val kept = now.filter { it in keys }
    return kept + defaults.filter { it !in kept }.take((want - kept.size).coerceAtLeast(0))
}
