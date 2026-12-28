package app.vidrio

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction

import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import app.vidrio.data.AppInfo
import app.vidrio.data.Face
import app.vidrio.data.IconShelf
import app.vidrio.data.Glyph
import app.vidrio.ui.Quick
import app.vidrio.data.Group
import app.vidrio.data.Prefs
import app.vidrio.data.TileSize
import app.vidrio.music.LyricLine
import app.vidrio.music.MusicState
import app.vidrio.ui.EqChoice
import app.vidrio.ui.Host
import app.vidrio.ui.Launcher
import app.vidrio.ui.appear
import app.vidrio.ui.Scene
import app.vidrio.ui.Sheet
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** Dibuja las pantallas con el motor gráfico de Android. Las imágenes quedan en app/build/pantallas. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-440dpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private var finger = true
    private val host = object : Host {
        override fun launch(app: AppInfo, from: Rect?) { opened += app.label }
        override fun web(query: String) { opened += "web: $query" }
        override fun voice(onText: (String) -> Unit) = Unit
        override fun equalizer() { opened += "ecualizador" }
        override fun equalizers(apps: List<AppInfo>) = listOf(EqChoice("sistema", "Ecualizador del celular"), EqChoice("w", "Wavelet"))
        override fun musicAccess() = Unit
        override fun openPlayer() = Unit
        override fun pickWallpaper() = Unit
        override fun makeHome() = Unit
        override fun shortcuts(app: AppInfo) = if (app.label == "Mapas") listOf(Quick("Ir a la casa") { opened += "atajo" }) else emptyList()
        override fun info(app: AppInfo) { opened += "info: ${app.label}" }
        override fun uninstall(app: AppInfo) { opened += "quitar: ${app.label}" }
        override fun notices() { opened += "notificaciones" }
        override fun packs() = listOf("x.pack" to "Whicons")
        override fun findPacks() { opened += "tienda" }
        override fun addTheme() { opened += "tema" }
        override fun removeTheme(id: String) = Unit
        override fun ownTheme(id: String) = false
        override fun say(text: String) { opened += text }
        override fun widgetApps() = listOf(app.vidrio.data.WidgetApp("Reloj", "reloj", listOf(app.vidrio.data.WidgetPick("Reloj grande", ComponentName("reloj", "a"), 250f, 110f, null) { android.graphics.drawable.ColorDrawable(-0xff8844) })))
        override fun addWidget(w: app.vidrio.data.WidgetPick, onReady: (String) -> Unit) { opened += "widget: ${w.label}"; onReady("widget/7") }
        override fun widgetView(key: String): android.view.View? = if (key == "widget/404") null else android.widget.TextView(org.robolectric.RuntimeEnvironment.getApplication()).apply { text = "Lunes de prueba"; textSize = 26f; setTextColor(-1); setBackgroundColor(0xFF2456A8.toInt()); gravity = android.view.Gravity.CENTER; setOnClickListener { opened += "toque en el widget" } }
        override fun widgetName(key: String) = "Reloj grande"
        override fun sizeWidget(v: android.view.View, w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp) = Unit
        override val lockAllowed = false
        /** Falso: quien prueba no pasa la huella. */
        override fun verify(then: () -> Unit) { opened += "huella"; if (finger) then() }
        override fun allowLock() { opened += "permiso de bloqueo" }
        override fun pickLockPhoto() { opened += "foto de bloqueo" }
        override fun pickLockPhotos() { opened += "fotos de bloqueo" }
        override fun ask(permission: String) { opened += "permiso: " + permission.substringAfterLast('.') }
        override fun showLock(always: Boolean) { opened += "ver bloqueo" }
        override fun saveBackup() = Unit
        override fun loadBackup() = Unit
        override fun shelf(pack: String, app: AppInfo) = IconShelf(listOf("camera_one", "map_blue", "music_note"), "music_note", { android.graphics.drawable.ColorDrawable(if (it == "map_blue") -0xffaa33 else -0x44bbee) })
        override fun setIcon(app: AppInfo, art: String) { Prefs.saveFace(app.key, (Prefs.faces[app.key] ?: Face()).copy(art = art)) }
        override fun setIcon(app: AppInfo, d: android.graphics.drawable.Drawable) { opened += "icono: ${app.label}" }
        override fun pickIcon(app: AppInfo) { opened += "foto: ${app.label}" }
    }
    /** Iconos de verdad para las capturas, si están preparados en app/build/iconos. */
    private fun real(name: String): Glyph? = File("build/iconos/$name.png").takeIf { it.exists() }?.let { app.vidrio.data.Apps.full(android.graphics.drawable.BitmapDrawable(null, BitmapFactory.decodeFile(it.path)), 144) }

    private val apps = listOf(
        Triple("Teléfono", R.drawable.g_tel, Group.Talk), Triple("Mensajes", R.drawable.g_msj, Group.Talk), Triple("Internet", R.drawable.g_nav, Group.Fun), Triple("Cámara", R.drawable.g_cam, Group.Watch),
        Triple("Calendario", R.drawable.g_cal, Group.Day), Triple("Fotos", R.drawable.g_fot, Group.Watch), Triple("Mapas", R.drawable.g_map, Group.Out), Triple("Correo", R.drawable.g_cor, Group.Talk),
        Triple("Clima", R.drawable.g_cli, Group.Day), Triple("Notas", R.drawable.g_not, Group.Day), Triple("Música", R.drawable.g_mus, Group.Watch), Triple("Ajustes", R.drawable.g_aju, Group.Tools),
        Triple("Contactos", R.drawable.g_con, Group.Talk), Triple("Reloj", R.drawable.g_rel, Group.Day), Triple("Videos", R.drawable.g_vid, Group.Watch), Triple("Radio", R.drawable.g_rad, Group.Watch), Triple("Spotify", R.drawable.g_mus, Group.Watch),
        Triple("Archivos", R.drawable.g_arc, Group.Tools), Triple("Juegos", R.drawable.g_jue, Group.Fun),
    ).map { (n, g, k) -> AppInfo(n, ComponentName(n, n), k, real(n) ?: Glyph.Own(g)) }
    private val lines = listOf("Camino por el callejón", "sin preguntar la hora", "Que llueva lo que falte", "yo ya venía llorando", "Se me mojó la rabia").mapIndexed { i, t -> LyricLine(i * 4000L, t) }

    private var extra = emptyList<AppInfo>()
    private fun show(page: Int = 1, sheet: Sheet? = null, search: Boolean = false, song: Boolean = true): Scene {
        val cover = BitmapFactory.decodeStream(javaClass.getResourceAsStream("/portada.jpg")).asImageBitmap()
        MusicState.sample("Callejón", "Canción de ejemplo", if (song) cover else null, 198_000)
        val scene = Scene()
        val press = mutableStateOf(0)
        rule.setContent { Launcher(scene, apps + extra, host, press.value, false, false, 0, page, sheet, search, lines) }
        rule.waitUntil(20_000) { scene.walls != null }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        return scene
    }

    private fun shot(name: String) {
        val dir = File("build/pantallas").apply { mkdirs() }
val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        var result = -1
        PixelCopy.request(rule.activity.window, b, { result = it }, Handler(Looper.getMainLooper()))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("captura", PixelCopy.SUCCESS, result)
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }

    private val counted = mapOf("Teléfono" to 1, "Mensajes" to 34, "Correo" to 128, "Mapas" to 8)
    private fun bitchord() = Prefs.saveSkin("bitchord")
    @org.junit.Before @org.junit.After fun limpiar() { app.vidrio.ui.Homes.cellW = 72f; MusicState.choose(""); app.vidrio.music.YouTube.failed = emptyMap(); app.vidrio.data.Badges.counts = emptyMap(); app.vidrio.data.Weather.now = null
        app.vidrio.data.Weather.hours = emptyList(); listOf("vidrio", "privado").forEach { rule.activity.getSharedPreferences(it, 0).edit().clear().commit() }; Prefs.init(rule.activity)
        // Las pruebas de antes se hicieron con el estilo Infinix y el reproductor de Vidrio.
        Prefs.saveSkin("infinix"); Prefs.savePlayer(app.vidrio.data.PlayerStyle.Full); Prefs.saveLyricStyle(app.vidrio.data.LyricStyle.Blur)
    }
    private fun key(name: String) = apps.first { it.label == name }.key
    private fun tap(text: String) { rule.onNodeWithText(text).performClick(); rule.waitForIdle() }
    private fun press(name: String) { rule.onNodeWithContentDescription(name).performClick(); rule.waitForIdle() }

    /** Como recién instalado: todo BitChord. */
    private fun fresh() { Prefs.saveSkin("bitchord"); Prefs.savePlayer(app.vidrio.data.PlayerStyle.BitChord); Prefs.saveLyricStyle(app.vidrio.data.LyricStyle.BitChord) }
    private fun rest(ms: Long) { rule.mainClock.advanceTimeBy(ms); rule.waitForIdle(); Thread.sleep(300); rule.mainClock.advanceTimeBy(400); rule.waitForIdle() }

    @Test fun todoBitchordInicio() { fresh(); show(); rest(1200); shot("70-bitchord-inicio") }
    @Test fun indicadorSigueElDedoYElIconoAbre() {
        fresh(); show(); rest(600)
        val n = rule.onNodeWithContentDescription("Internet")
        val box = n.fetchSemanticsNode().boundsInRoot
        fun light(): Int { shot("76-bitchord-barra"); val b = BitmapFactory.decodeFile("build/pantallas/76-bitchord-barra.png"); return android.graphics.Color.red(b.getPixel((box.left + box.width * .2f).toInt(), box.center.y.toInt())) }
        val before = light()
        n.performTouchInput { down(center) }; rule.mainClock.advanceTimeBy(250)
        val touched = light()
        org.junit.Assert.assertTrue("el indicador no llegó: $before → $touched", touched > before + 12)
        // La captura puede tardar tanto que ya cuente como toque largo: se suelta sin abrir y se toca aparte.
        n.performTouchInput { cancel() }; rule.waitForIdle(); opened.clear(); n.performClick(); rule.waitForIdle()
        assertEquals(listOf("Internet"), opened)
    }
    @Test fun todoBitchordReproductor() {
        fresh(); show(0); rest(1500); shot("71-bitchord-reproductor")
        press("Abrir la letra"); rest(1200); shot("72-bitchord-letra")
        press("Cerrar la letra"); rest(900); shot("73-bitchord-vuelve")
    }
    @Test fun todoBitchordTarjeta() { fresh(); Prefs.savePlayer(app.vidrio.data.PlayerStyle.Card); show(0); rest(1500); shot("74-bitchord-caratula") }
    @Test fun todoBitchordSinPortada() { fresh(); show(0, song = false); rest(1200); shot("75-bitchord-sin-portada") }

    /** El video no se dibuja en las pruebas: aquí se mira su sitio, en negro. */
    @Test fun videoDeYoutube() {
        fresh(); val cover = BitmapFactory.decodeStream(javaClass.getResourceAsStream("/portada.jpg")).asImageBitmap()
        val v = app.vidrio.music.YouTube.Video("jNQXAC9IVRw", "Cómo hacer arepas", "Cocina de la casa")
        MusicState.sampleShared(v, cover); show(0); MusicState.sampleShared(v, cover); rule.waitForIdle(); rest(1500)
        shot("76-youtube")
        press("Poner los subtítulos"); assertEquals(true, Prefs.captions); press("Quitar los subtítulos"); assertEquals(false, Prefs.captions)
        press("Abrir la letra"); rest(1200); shot("77-youtube-letra"); press("Cerrar la letra"); rest(900)
        app.vidrio.music.YouTube.failed = mapOf(v.id to 150); rest(900); shot("78-youtube-no-deja")
        rule.onNodeWithText("Ver en YouTube").performClick()
        app.vidrio.music.YouTube.failed = emptyMap(); MusicState.sampleShared(null)
    }

    /** Al salir de la página de música el video sigue en pequeño; se arrastra, se pausa, se agranda y se cierra. */
    @Test fun videoEnPequeno() {
        fresh(); val cover = BitmapFactory.decodeStream(javaClass.getResourceAsStream("/portada.jpg")).asImageBitmap()
        val v = app.vidrio.music.YouTube.Video("jNQXAC9IVRw", "Cómo hacer arepas", "Cocina de la casa")
        MusicState.sampleShared(v, cover); val scene = show(0); MusicState.sampleShared(v, cover); rest(1500)
        val fake = object : MusicState.Inside {
            override var playing by androidx.compose.runtime.mutableStateOf(true); override val durationMs = 60_000L
            override fun positionMs() = 5000L; override fun play() { playing = true }; override fun pause() { playing = false }; override fun seekTo(ms: Long) = Unit
        }
        rule.runOnIdle { MusicState.inside = fake }; rest(300)
        fun swipe(left: Boolean) { rule.onRoot().performTouchInput { val y = height * .93f; if (left) swipe(P(width * .9f, y), P(width * .1f, y), 200) else swipe(P(width * .1f, height * .45f), P(width * .9f, height * .45f), 200) }; rest(1200) }
        // Deslizar encima del video también cambia de página.
        val name = "Video. Toca para agrandarlo"
        rule.onNodeWithContentDescription(name).assertDoesNotExist()
        rule.onRoot().performTouchInput { swipe(P(width * .9f, height * .3f), P(width * .1f, height * .3f), 200) }; rest(1200)
        assertEquals(1f, scene.pos(), .01f); assertEquals(true, fake.playing)
        val a = rule.onNodeWithContentDescription(name).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        shot("63-video-pequeno")
        rule.onNodeWithContentDescription(name).performTouchInput { down(center); moveBy(P(-60f, 60f)); moveBy(P(-200f, 500f)); up() }; rest(400)
        val b = rule.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue("no se movió: $a → $b", b.top > a.top + 200 && b.left < a.left - 100); assertEquals(1f, scene.pos(), .01f)
        press("Pausar el video"); assertEquals(false, fake.playing); press("Seguir el video"); assertEquals(true, fake.playing)
        rule.onNodeWithContentDescription(name).performTouchInput { click(center) }; rest(1200); assertEquals(0f, scene.pos(), .01f)
        rule.onNodeWithContentDescription(name).assertDoesNotExist()
        swipe(true); press("Cerrar el video"); rest(300); assertEquals(false, fake.playing); rule.onNodeWithContentDescription(name).assertDoesNotExist()
        // Apagada la ventana, no sale.
        Prefs.saveTubeMini(false); rule.runOnIdle { fake.playing = true }; rest(400); rule.onNodeWithContentDescription(name).assertDoesNotExist()
        rule.runOnIdle { MusicState.inside = null; MusicState.sampleShared(null) }
    }

    /** Compartir un video lleva a la página de música, también la segunda vez; al elegir otro reproductor se va. */
    @Test fun compartirVideo() {
        fresh(); show(); rule.onNodeWithContentDescription("Poner los subtítulos").assertDoesNotExist()
        rule.runOnIdle { MusicState.share("jNQXAC9IVRw", 5000) }; rest(2500)
        rule.onNodeWithContentDescription("Poner los subtítulos").assertExists()
        assertEquals("jNQXAC9IVRw", MusicState.tube)
        rule.runOnIdle { MusicState.share("6bRDsZ5S2QQ", 0) }; rest(2500)
        assertEquals("6bRDsZ5S2QQ", MusicState.tube)
        rule.runOnIdle { MusicState.choose("otro") }; rest(500)
        assertEquals(null, MusicState.shared); assertEquals(false, MusicState.wanted); assertEquals(null, MusicState.tube)
    }

    @Test fun leePaquetesDeIconos() {
        val xml = """<resources><item component="ComponentInfo{com.a/com.a.Main}" drawable="uno"/><item component="ComponentInfo{com.b/.Main}" drawable="dos"/><item component=":CALENDAR" drawable="x"/><item component="ComponentInfo{mal}" drawable="x"/></resources>"""
        val x = org.xmlpull.v1.XmlPullParserFactory.newInstance().newPullParser().apply { setInput(xml.reader()) }
        assertEquals(mapOf("com.a/com.a.Main" to "uno", "com.b/com.b.Main" to "dos"), app.vidrio.data.IconPack.read(x))
    }

    @Test fun carpetas() {
        app.vidrio.data.Badges.counts = counted
        show()
        rule.onNodeWithContentDescription("Mapas").performTouchInput { longClick() }; rule.waitForIdle()
        tap("Crear una carpeta aquí")
        listOf("Correo", "Videos", "Spotify", "Juegos", "Radio").forEach { rule.onAllNodesWithText(it).onLast().performClick(); rule.waitForIdle() }
        shot("31-carpeta-editar")
        tap("Listo")
        val f = Prefs.folders.single()
        assertEquals(6, f.apps.size)
        assertEquals(f.key, Prefs.home[2])
        assertEquals(false, key("Correo") in Prefs.home)
        shot("32-carpeta")
        press("Carpeta")
        shot("33-carpeta-abierta")
        rule.onAllNodesWithText("Videos").onLast().performClick(); rule.waitForIdle()
        assertEquals(listOf("Videos"), opened)
        app.vidrio.data.Folders.undo(f)
        assertEquals(key("Mapas"), Prefs.home[2])
        assertEquals(emptyList<Any>(), Prefs.folders)
    }

    @Test fun inicioPorBloques() {
        show(sheet = Sheet.Home); fingers()
        press("Bajar Hora y fecha"); press("Bajar Hora y fecha")
        assertEquals(listOf("Gap", "Icons", "Clock", "Music"), Prefs.blocks.take(4))
        rule.onNodeWithText("Música y letra").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Buscador").performScrollTo().performClick(); rule.waitForIdle()
        shot("34-bloques")
        listOf("Más: Columnas", "Más: Filas").forEach { rule.onNodeWithContentDescription(it).performScrollTo().performClick(); rule.waitForIdle() }
        assertEquals(6 to 3, Prefs.grid.columns to Prefs.grid.rows)
        assertEquals(15, Prefs.home.size)
        tap("Listo"); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        shot("35-inicio-propio")
    }

    @Test fun sinPaginaDeMusica() {
        val scene = show(sheet = Sheet.Home)
        rule.onNodeWithText("Página de música a la izquierda").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(1f, scene.pos(), .01f)
        tap("Listo"); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeRight() }; rule.waitForIdle()
        assertEquals(1f, scene.pos(), .01f)
        rule.onRoot().performTouchInput { swipeLeft() }; rule.waitForIdle()
        assertEquals(2f, scene.pos(), .01f)
    }

    @Test fun gestos() {
        val scene = show()
        Prefs.saveAct(app.vidrio.data.Gesture.Down, app.vidrio.data.Act.Notices)
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipe(Offset(centerX, height * .2f), Offset(centerX, height * .4f)) }; rule.waitForIdle()
        assertEquals(listOf("notificaciones"), opened)
        rule.onRoot().performTouchInput { swipe(Offset(centerX, height * .4f), Offset(centerX, height * .2f)) }; rule.waitForIdle()
        assertEquals(2f, scene.pos(), .01f)
    }

    @Test fun deslizarSobreUnIcono() {
        val scene = show()
        val from = key("Mapas")
        fun up() { rule.onNodeWithContentDescription("Mapas").performTouchInput { swipe(center, Offset(centerX, centerY - 260f)) }; rule.waitForIdle() }
        app.vidrio.ui.Homes.swipe(from, key("Notas")); rule.waitForIdle()
        up(); assertEquals(listOf("Notas"), opened); assertEquals("también se fue a las aplicaciones", 1f, scene.pos(), .01f)
        // El widget emergente no ocupa puesto, y al cambiarlo se suelta.
        Prefs.saveWidgets(mapOf("widget/9" to app.vidrio.data.Span(4, 2, true))); app.vidrio.ui.Homes.swipe(from, "widget/9"); rule.waitForIdle()
        up(); rest(900); rule.onNodeWithText("Listo").assertExists(); shot("110-widget-emergente"); tap("Listo"); rest(900)
        app.vidrio.ui.Homes.swipe(from, null); rule.waitForIdle(); assertEquals(0, Prefs.widgets.size)
        // Sin nada elegido, el gesto vuelve a ser el de la pantalla.
        up(); rest(900); assertEquals(2f, scene.pos(), .01f)
    }

    @Test fun elegirElDeslizamiento() {
        show(sheet = Sheet.Swipe(key("Mapas"))); shot("111-elegir-deslizamiento")
        tap("Un widget que se asoma"); rule.waitUntil(5000) { rule.onAllNodesWithText("Reloj").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Reloj").onLast().performClick(); rule.waitForIdle()
        rule.waitUntil(5000) { rule.onAllNodesWithText("Reloj grande").fetchSemanticsNodes().isNotEmpty() }; tap("Reloj grande"); rest(900)
        assertEquals("widget/7", Prefs.swipes[key("Mapas")]); assertEquals("ocupó un puesto", -1, app.vidrio.ui.Homes.at("widget/7"))
    }

    @Test fun pilaDeWidgets() {
        val homes = app.vidrio.ui.Homes; val span = app.vidrio.data.Span(4, 2, true)
        Prefs.saveExtra(listOf(listOf("widget/1"))); Prefs.saveWidgets(mapOf("widget/1" to span)); homes.stackOn("widget/1", "widget/2"); homes.stackOn("widget/1", "widget/3")
        assertEquals(listOf("widget/1", "widget/2", "widget/3"), homes.stack("widget/1"))
        show(page = 1, sheet = Sheet.Widget("widget/1")); fingers(); shot("112-pila-de-widgets")
        // Al quitar el primero, el que sigue toma su puesto y su tamaño.
        press("Quitar Reloj grande, el 1")
        assertEquals("widget/2", Prefs.extra[0][0]); assertEquals(listOf("widget/2", "widget/3"), homes.stack("widget/2")); assertEquals(span, Prefs.widgets["widget/2"])
        tap("Quitar todos del inicio"); assertEquals(0, Prefs.widgets.size); assertEquals(0, Prefs.stacks.size)
    }

    @Test fun buscarAplicacionesDesdeElInicio() {
        show(search = true)
        rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("juegos"); rest(600)
        shot("113-buscar-aplicaciones")
        rule.onAllNodesWithText("Juegos").onLast().performClick(); rule.waitForIdle(); assertEquals(listOf("Juegos"), opened)
    }

    @Test fun ocultasConHuella() {
        Prefs.saveHidden(listOf(key("Juegos"))); Prefs.saveHideLock(true); finger = false
        show(sheet = Sheet.Drawer); fingers(); shot("114-ocultas")
        tap("Aplicaciones ocultas"); assertEquals(listOf("huella"), opened); rule.onNodeWithText("Elegir cuáles ocultar").assertDoesNotExist()
        // Apagar la protección también la pide.
        tap("Pedir huella o clave para verlas"); assertEquals(true, Prefs.hideLock)
        finger = true; tap("Aplicaciones ocultas"); assertEquals(3, opened.size); assertEquals("huella", opened.last())
    }

    @Test fun nombreEIconoDeUna() {
        show(sheet = Sheet.Face(key("Juegos"))); rest(500); shot("116-nombre-e-icono"); fingers()
        rule.onAllNodesWithText("Juegos").onLast().performTextReplacement("Ratos libres"); rule.waitForIdle()
        assertEquals("Ratos libres", Prefs.faces[key("Juegos")]?.name)
        tap("El de la propia aplicación"); assertEquals(app.vidrio.data.Face("Ratos libres", app.vidrio.data.Face.ORIGINAL), Prefs.faces[key("Juegos")])
        tap("Whicons"); rest(500); shot("117-iconos-del-paquete")
        rule.onNodeWithContentDescription("camera one").assertExists(); press("map blue"); assertEquals("icono: Juegos", opened.last())
        rest(500); rule.onNodeWithText("Volver al nombre y al icono de antes").performScrollTo(); tap("Volver al nombre y al icono de antes"); assertEquals(null, Prefs.faces[key("Juegos")])
    }

    @Test fun corregirCancion() {
        show(sheet = Sheet.Song); rest(500); fingers()
        rule.onNodeWithContentDescription("Más: Mover la letra").performClick(); rule.waitForIdle()
        assertEquals(250L, app.vidrio.ui.songFix.shiftMs); rule.onNodeWithText("+0,25 s").assertExists()
        shot("118-corregir-cancion")
        tap("Mostrar su video"); assertEquals(false, app.vidrio.ui.songFix.video)
        rule.onNodeWithText("Sin letra").performScrollTo(); tap("Sin letra"); assertEquals("-", app.vidrio.ui.songFix.lyric)
        rule.onNodeWithText("Volver a lo automático").performScrollTo(); tap("Volver a lo automático"); assertEquals(app.vidrio.data.Fix(), app.vidrio.ui.songFix)
    }

    @Test fun aplicacionClonada() {
        val copy = apps.first { it.label == "Mensajes" }.copy(profile = 10)
        assertEquals(key("Mensajes") + "#10", copy.key)
        app.vidrio.data.Badges.counts = mapOf("Mensajes" to 3, "Mensajes#10" to 7)
        extra = listOf(copy); Prefs.saveHome(listOf(key("Mensajes"), copy.key))
        show(); rest(600); shot("119-clonada")
        rule.onAllNodes(androidx.compose.ui.test.hasStateDescription("Copia, 7 notificaciones")).assertCountEquals(3); extra = emptyList()
    }

    private fun skinShot(id: String, n: Int) { Prefs.saveSkin(id); show(); rest(900); fingers(); shot("$n-estilo-$id") }
    @Test fun estiloNoche() = skinShot("noche", 120)
    @Test fun estiloRevista() = skinShot("revista", 121)
    @Test fun estiloBlancoYNegro() = skinShot("gris", 122)
    @Test fun estiloColores() = skinShot("colores", 123)
    @Test fun estiloCompacto() = skinShot("compacto", 124)
    @Test fun elegirEstilo() { show(sheet = Sheet.Options); fingers(); shot("125-elegir-estilo"); rule.onNodeWithText("Compacto").performScrollTo(); tap("Compacto"); assertEquals("compacto", app.vidrio.ui.skin.id); rest(600); shot("126-opciones-compacto") }
    /** Sin nada sonando, el inicio no dice nada ni guarda el sitio. */
    @Test fun inicioSinMusica() {
        show(); MusicState.sample(null, null, null, 0); rest(900); shot("127-sin-musica")
        // En la página de música, que está al lado, sí se explica qué hacer.
        assertEquals(0, rule.onAllNodesWithText("No hay nada sonando").fetchSemanticsNodes().count { it.positionInRoot.x >= 0 }); rule.onNodeWithText("Callejón").assertDoesNotExist()
        MusicState.sample("Callejón", "Canción de ejemplo", null, 198_000); rest(900); rule.onAllNodesWithText("Callejón").onLast().assertExists()
    }
    @Test fun elegirEstiloDeBloqueo() {
        Prefs.saveLockScreen(true); Prefs.saveLock(app.vidrio.data.LockLook(note = "Mi frase", left = "", back = app.vidrio.data.LockBack.Cover))
        show(sheet = Sheet.Lock); rest(500); fingers(); rule.onNodeWithText("Clásica").performScrollTo(); shot("128-estilos-de-bloqueo")
        rule.onNodeWithText("En palabras").performScrollTo(); shot("129-estilos-de-bloqueo"); tap("En palabras")
        assertEquals(app.vidrio.data.LockLook(app.vidrio.data.LockFace.Words, 1f, app.vidrio.data.LockTint.Photo, shade = .25f, note = "Mi frase", left = ""), Prefs.lock)
        rule.onNodeWithText("Noche").performScrollTo(); shot("130-estilos-de-bloqueo")
    }
    private fun lockSkin(name: String, n: Int) = look(app.vidrio.data.LockSkin.all.first { it.title == name }.dress(app.vidrio.data.LockLook()), "$n-bloqueo-${name.lowercase().replace(' ', '-')}")
    @Test fun bloqueoRevista() = lockSkin("Revista", 131)
    @Test fun bloqueoCartel() = lockSkin("Cartel", 132)
    @Test fun bloqueoBorde() = lockSkin("Borde", 133)
    @Test fun bloqueoAgujas() = lockSkin("Agujas", 134)
    @Test fun bloqueoPalabras() = lockSkin("En palabras", 135)
    @Test fun bloqueoAbajo() = lockSkin("Abajo", 136)
    @Test fun bloqueoDisco() = lockSkin("Disco", 137)
    @Test fun bloqueoNoche() = lockSkin("Noche", 138)

    private fun grant(vararg p: String) = shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).grantPermissions(*p)
    @Test fun buscadorDeFabrica() {
        apps.take(9).forEachIndexed { i, a -> repeat(9 - i) { Prefs.used(a.key) } }
        listOf("clima mañana", "receta de pasticho", "farmacia abierta").forEach(Prefs::searched)
        show(search = true); rest(700); shot("140-buscador"); fingers()
        press("Borrar «clima mañana»"); assertEquals(listOf("farmacia abierta", "receta de pasticho"), Prefs.recents)
        tap("receta de pasticho"); assertEquals("web: receta de pasticho", opened.last()); assertEquals("receta de pasticho", Prefs.recents.first())
    }
    @Test fun buscadorCompleto() {
        apps.take(9).forEach { Prefs.used(it.key) }; repeat(3) { Prefs.used(key("Mapas")) }; Prefs.searched("clima mañana")
        Prefs.saveCity("Bogotá;4.6;-74.1"); app.vidrio.data.Weather.now = app.vidrio.data.Weather.Now(19, "Algo nublado")
        app.vidrio.data.Phone.copy(rule.activity, "+57 300 000 0000")
        Prefs.saveFind(app.vidrio.data.FindPart.entries.map { it.name })
        show(search = true); rest(900); shot("141-buscador-completo"); fingers()
        rule.onNodeWithText("Ir a la casa").performScrollTo(); shot("142-buscador-completo")
        rule.onNodeWithText("Usar lo que copiaste").performScrollTo(); tap("Usar lo que copiaste"); rule.onNodeWithText("+57 300 000 0000").assertExists(); rule.onNodeWithText("WhatsApp").performScrollTo(); shot("143-buscador-copiado"); fingers()
        tap("Ir a la casa"); assertEquals("atajo", opened.last())
    }
    @Test fun buscadorCuentasYSitios() {
        show(search = true); rest(500); tap("YouTube"); rule.onAllNodesWithText("Buscar en YouTube").onLast().assertExists()
        rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("25.000 x 3"); rest(500); shot("144-buscador-cuenta")
        tap("Copiar"); assertEquals("Copiado: 75.000", opened.last()); assertEquals("75.000", app.vidrio.data.Phone.copied(rule.activity))
        rule.onAllNodesWithText("Mapas").onLast().performClick(); rule.waitForIdle(); rule.onAllNodes(hasSetTextAction()).onLast().performImeAction(); rule.waitForIdle()
        assertEquals("geo", shadowOf(rule.activity).nextStartedActivity.data!!.scheme)
    }
    /** Contesta como la agenda y el calendario del celular. */
    class Fake : android.content.ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: android.net.Uri): String? = null
        override fun insert(uri: android.net.Uri, v: android.content.ContentValues?): android.net.Uri? = null
        override fun delete(uri: android.net.Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: android.net.Uri, v: android.content.ContentValues?, s: String?, a: Array<String>?) = 0
        override fun query(uri: android.net.Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): android.database.Cursor = android.database.MatrixCursor(p!!).apply {
            if (uri.authority == "com.android.calendar") addRow(p.map { if (it == "title") "Entregar pedido" else System.currentTimeMillis() + 3_600_000L })
            else listOf("Ana Prueba" to "300 000 0001", "Ana Prueba" to "300 000 0009", "Luis" to "300 000 0002").forEach { (n, t) -> addRow(p.map { when (it) { "lookup" -> n; "display_name" -> n; "data1" -> t; else -> null } }) }
        }
    }
    @Test fun contactosYCalendario() {
        grant(android.Manifest.permission.READ_CONTACTS, android.Manifest.permission.READ_CALENDAR)
        listOf("com.android.contacts", "com.android.calendar").forEach { org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(it, Fake()) }
        Prefs.saveFind(listOf("Today", "People", "Where", "-Recent", "-Apps")); show(search = true); rest(900)
        rule.onNodeWithText("Entregar pedido").assertExists(); assertEquals(1, rule.onAllNodesWithText("Ana").fetchSemanticsNodes().size); tap("Ana"); rest(300); fingers(); shot("155-buscador-personas")
        tap("Llamar"); assertEquals("tel:300%20000%200001", shadowOf(rule.activity).nextStartedActivity.data.toString())
    }
    @Test fun bloqueoOcultaElNombreDeLaCita() {
        grant(android.Manifest.permission.READ_CALENDAR); org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("com.android.calendar", Fake())
        Prefs.saveLockParts(listOf("Event")); lockScreen(); rule.onNodeWithText("Próxima cita", substring = true).assertExists(); rule.onNodeWithText("Entregar pedido", substring = true).assertDoesNotExist()
        Prefs.saveLockEventName(true); rest(400); rule.onNodeWithText("Entregar pedido", substring = true).assertExists()
    }
    @Test fun ajustesDelBuscador() {
        Prefs.searched("algo privado"); show(sheet = Sheet.Find); rest(500); fingers(); shot("145-ajustes-buscador")
        tap("Búsquedas recientes"); assertEquals(0, Prefs.recents.size); Prefs.searched("otra"); assertEquals(0, Prefs.recents.size)
        tap("Personas de siempre"); assertEquals("permiso: READ_CONTACTS", opened.last())
        press("Bajar Personas de siempre"); assertEquals(app.vidrio.data.FindPart.Clip, app.vidrio.data.piecesOf(Prefs.find, app.vidrio.data.FindPart.entries)[3].first)
        rule.onNodeWithText("Resultado de las cuentas").performScrollTo(); shot("146-ajustes-buscador")
    }
    private fun lockAll(vararg p: app.vidrio.data.LockPart) {
        Prefs.saveCity("Bogotá;4.6;-74.1"); val now = java.time.LocalDateTime.now().withMinute(0)
        app.vidrio.data.Weather.hours = (0 until 12).map { app.vidrio.data.Weather.Hour(now.plusHours(it.toLong()), 19 - it / 2, "Lluvia") }
        Prefs.saveTodos(listOf(app.vidrio.data.Todo("Comprar pan", true), app.vidrio.data.Todo("Llamar al cliente"))); Prefs.saveCount("el viaje", java.time.LocalDate.now().plusDays(12).toString())
        Prefs.saveLockApps(listOf("Teléfono", "Mensajes", "Videos", "Mapas").map(::key)); Prefs.saveLockParts(p.map { it.name })
    }
    @Test fun bloqueoConSecciones() {
        Prefs.saveLockMusic(false); lockAll(*app.vidrio.data.LockPart.entries.toTypedArray()); lockScreen(torch = true); fingers(); shot("147-bloqueo-secciones")
        tap("Llamar al cliente"); assertEquals(listOf(true, true), Prefs.todos.map { it.done })
    }
    @Test fun bloqueoConSeccionesYMusica() {
        lockAll(app.vidrio.data.LockPart.Tools, app.vidrio.data.LockPart.Apps, app.vidrio.data.LockPart.Count, app.vidrio.data.LockPart.Todo); Prefs.saveLock(app.vidrio.data.LockLook(note = "Hoy va a salir bien\nHoy va a salir bien"))
        lockScreen(torch = false); fingers(); shot("148-bloqueo-secciones-musica")
        rule.onAllNodesWithText("Mapas").onLast().performClick(); rule.waitForIdle(); assertEquals("app Mapas", opened.last())
    }
    @Test fun bloqueoAbajoConSecciones() { lockAll(app.vidrio.data.LockPart.Hours, app.vidrio.data.LockPart.Todo); Prefs.saveLock(app.vidrio.data.LockLook(face = app.vidrio.data.LockFace.Low)); lockScreen(); fingers(); shot("149-bloqueo-abajo-secciones") }
    @Test fun ajustesDeSeccionesDelBloqueo() {
        show(sheet = Sheet.LockParts); rest(500); fingers(); listOf("Próxima cita", "Cuenta regresiva", "Pendientes", "Fila de aplicaciones").forEach { rule.onAllNodesWithText(it).onFirst().performScrollTo().performClick(); rule.waitForIdle() }
        assertEquals("permiso: READ_CALENDAR", opened.last()); rule.onNodeWithText("Aplicaciones de la fila").performScrollTo(); fingers(); shot("150-ajustes-secciones-bloqueo")
        tap("Aplicaciones de la fila"); rest(400); shot("151-fila-de-aplicaciones")
    }
    @Test fun escribirPendientesYFrases() {
        show(sheet = Sheet.LockTodo); rest(500); rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("Pagar la luz"); rule.waitForIdle(); tap("Agregar"); rest(300)
        assertEquals("Pagar la luz", Prefs.todos.single().text); fingers(); shot("152-pendientes"); press("Borrar «Pagar la luz»"); assertEquals(0, Prefs.todos.size)
    }
    @Test fun escribirFrases() {
        Prefs.saveLock(app.vidrio.data.LockLook(note = "La de antes")); show(sheet = Sheet.LockPhrases); rest(500)
        rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("Otra"); rule.waitForIdle(); tap("Agregar"); assertEquals(listOf("La de antes", "Otra"), Prefs.lock.phrases); shot("153-frases")
    }
    @Test fun cuentaRegresiva() { Prefs.saveCount("el viaje", "2030-01-06"); show(sheet = Sheet.LockCount); rest(500); fingers(); shot("154-cuenta-regresiva"); rule.onNodeWithText("6 de enero de 2030").assertExists() }

    @Test fun coloresDelFondo() {
        Prefs.saveTinted(true)
        show(sheet = Sheet.Wall); rest(900); shot("115-colores-del-fondo"); fingers()
        org.junit.Assert.assertNotEquals(androidx.compose.ui.graphics.Color.White, app.vidrio.ui.wallTint)
        org.junit.Assert.assertNotEquals(app.vidrio.ui.Skins.all.first { it.id == app.vidrio.ui.skin.id }.accent, app.vidrio.ui.skin.accent)
        Prefs.saveTinted(false)
    }

    @Test fun ocultarAplicaciones() {
        show(page = 2)
        rule.onAllNodesWithText("Juegos").onLast().performTouchInput { longClick() }; rule.waitForIdle()
        shot("36-menu-aplicaciones")
        tap("Ocultar de las aplicaciones"); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        rule.onNodeWithText("Juegos").assertDoesNotExist()
        assertEquals(listOf(key("Juegos")), Prefs.hidden)
    }

    @Test fun laBarraConCinco() {
        bitchord()
        Prefs.saveGrid(Prefs.grid.copy(dock = 5, size = 1.25f, columns = 6, drawer = 6)); show()
        val all = apps.mapNotNull { a -> rule.onAllNodes(androidx.compose.ui.test.hasContentDescription(a.label)).fetchSemanticsNodes().firstOrNull()?.boundsInRoot }
        val b = rule.onNodeWithContentDescription("Buscar").fetchSemanticsNode().boundsInRoot
        val row = all.filter { it.center.y > b.top }.sortedBy { it.left } + b
        assertEquals(6, row.size)
        row.zipWithNext().forEach { (l, r) -> org.junit.Assert.assertTrue("$l $r", l.right <= r.left + 1f) }
        shot("37-barra-cinco")
    }

    @Test fun ponerEnElInicioLleno() {
        show(page = 2)
        assertEquals(10, Prefs.home.size)
        rule.onAllNodesWithText("Juegos").onLast().performTouchInput { longClick() }; rule.waitForIdle()
        tap("Poner en el inicio")
        // O queda a la vista en una fila nueva, o se avisa que no cabe; nunca se agrega escondido.
        if (key("Juegos") in Prefs.home) assertEquals(3 to 10, Prefs.grid.rows to Prefs.home.indexOf(key("Juegos"))) else assertEquals(listOf("El inicio está lleno. Quita un icono o usa una carpeta."), opened)
    }

    @Test fun clima() {
        Prefs.saveCity("Bogotá;4.61;-74.08"); app.vidrio.data.Weather.now = app.vidrio.data.Weather.Now(21, "Nublado"); show(); shot("38-clima")
    }
    @Test fun copiaDeSeguridad() {
        show()
        Prefs.saveSkin("bitchord"); Prefs.saveGrid(app.vidrio.data.Grid(6, 3, 4, 5, 1.1f)); Prefs.saveNames(true); Prefs.saveCity("Bogotá;4.61;-74.08")
        app.vidrio.data.Folders.make(Prefs.home[0], false)
        val text = Prefs.export(); val home = Prefs.home; val folders = Prefs.folders
        Prefs.saveSkin(""); Prefs.saveGrid(app.vidrio.data.Grid()); Prefs.saveHome(emptyList()); Prefs.saveFolders(emptyList()); Prefs.saveNames(false)
        assertEquals(false, Prefs.restore(rule.activity, "{\"otro\":1}"))
        assertEquals("", Prefs.skin)
        // Un dato con otro tipo se ignora en vez de dañar la configuración.
        assertEquals(true, Prefs.restore(rule.activity, text.replace("\"b:true\"", "\"i:7\"")))
        assertEquals(true, Prefs.restore(rule.activity, text))
        assertEquals(listOf("bitchord", app.vidrio.data.Grid(6, 3, 4, 5, 1.1f), home, folders, true), listOf(Prefs.skin, Prefs.grid, Prefs.home, Prefs.folders, Prefs.names))
    }
    @Test fun menuBarra() {
        show(sheet = Sheet.Dock); fingers(); shot("40-barra")
    }
    @Test fun menuIconos() { show(sheet = Sheet.Icons); fingers(); shot("42-iconos") }
    @Test fun menuAplicaciones() { show(sheet = Sheet.Drawer); fingers(); shot("41-aplicaciones") }
    @Test fun menuGestos() { show(sheet = Sheet.Gestures); fingers(); shot("43-gestos") }
    @Test fun menuCopia() { show(sheet = Sheet.Backup); fingers(); shot("44-copia") }
    @Test fun menuClima() { show(sheet = Sheet.Weather); fingers(); shot("45-clima") }


    /** Los iconos de la barra miden lo mismo que la lupa y están a su altura, en los dos estilos. */
    @Test fun barraAlineada() {
        val at = mutableListOf<Pair<Float, Float>>()
        show()
        app.vidrio.ui.Skins.all.forEach { s ->
            Prefs.saveSkin(s.id); rule.waitForIdle(); rule.mainClock.advanceTimeBy(800); rule.waitForIdle()
            val a = rule.onNodeWithContentDescription("Teléfono").fetchSemanticsNode().boundsInRoot
            val b = rule.onNodeWithContentDescription("Buscar").fetchSemanticsNode().boundsInRoot
            at += a.bottom to b.bottom
        }
        at.forEach { (a, b) -> assertEquals(b, a, 1.5f) }
    }

    @Test fun globos() { app.vidrio.data.Badges.counts = counted; show(); shot("17-globos") }
    @Test fun globosEnAplicaciones() { app.vidrio.data.Badges.counts = counted; show(page = 2); shot("18-globos-apps") }
    @Test fun bitchordInicio() { bitchord(); app.vidrio.data.Badges.counts = counted; show(); fingers(); shot("20-bc-inicio") }
    @Test fun bitchordAplicaciones() { bitchord(); app.vidrio.data.Badges.counts = counted; show(page = 2); fingers(); shot("21-bc-apps") }
    @Test fun bitchordOpciones() { bitchord(); show(sheet = Sheet.Options); fingers(); shot("22-bc-opciones") }
    @Test fun bitchordBuscar() { bitchord(); show(search = true); shot("23-bc-buscar") }
    @Test fun cambiarDeEstilo() {
        show(sheet = Sheet.Options)
        val before = Prefs.home
        rule.onNodeWithText("BitChord").performClick()
        rule.waitForIdle()
        assertEquals("bitchord", app.vidrio.ui.skin.id)
        rule.onNodeWithText("Infinix").performClick()
        rule.waitForIdle()
        assertEquals("infinix" to before, app.vidrio.ui.skin.id to Prefs.home)
    }

    @Test fun inicio() { show(); shot("1-inicio") }
    @Test fun musica() { show(page = 0); Thread.sleep(600); rule.waitForIdle(); shot("3-musica") }
    @Test fun sinCaratula() { show(page = 0, song = false); shot("4-sin-caratula") }
    @Test fun boveda() { show(page = 2); shot("5-boveda") }
    @Test fun buscar() { show(search = true); shot("6-buscar") }
    @Test fun opciones() { show(sheet = Sheet.Options); shot("7-opciones") }


    @Test fun tocarAbreCadaIcono() {
        show()
        rule.onNodeWithContentDescription("Teléfono").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Correo").performClick()
        rule.waitForIdle()
        assertEquals(listOf("Teléfono", "Correo"), opened)
        rule.onNodeWithContentDescription("Mapas").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("Cambiar o agrandar").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Icono del inicio").assertExists()
        rule.onAllNodesWithText("Archivos").onLast().performClick()
        rule.waitForIdle()
        assertEquals("Archivos", apps.first { it.key == Prefs.home[2] }.label)
    }

    @Test fun deslizarCambiaDePagina() {
        val scene = show()
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(2f, scene.pos(), .01f)
        repeat(2) { rule.onRoot().performTouchInput { swipeRight() }; rule.waitForIdle() }
        assertEquals(0f, scene.pos(), .01f)
        // La barra de volumen no debe cambiar de página.
        rule.onNodeWithContentDescription("Volumen").performTouchInput { swipe(center, centerLeft + Offset(5f, 0f)) }
        rule.waitForIdle()
        assertEquals(0f, scene.pos(), .01f)
        rule.onNodeWithContentDescription("Abrir el ecualizador").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Wavelet").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Abrir el ecualizador").performClick()
        rule.waitForIdle()
        assertEquals("w" to listOf("ecualizador"), Prefs.eq to opened)
    }

    @Test fun buscarEscribiendo() {
        show(search = true)
        rule.onNode(isFocused()).assertExists()
        rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("cámara")
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).onLast().performImeAction()
        rule.waitForIdle()
        // Va al navegador aunque exista una aplicación llamada Cámara, y la barra se cierra.
        assertEquals(listOf("web: cámara"), opened)
        rule.onNode(isFocused()).assertDoesNotExist()
    }

    @Test fun elegirIcono() { show(sheet = Sheet.Slot(true, 1)); shot("14-elegir-icono") }
    @Test fun menuSobreLaMusica() { show(page = 0, sheet = Sheet.Equalizer); Thread.sleep(600); rule.waitForIdle(); shot("15-menu-musica") }

    /** Iconos como los de una aplicación instalada: uno de Android nuevo y uno viejo, en las cuatro formas. */
    @Test fun iconosDeAplicacionesReales() {
        val d = rule.activity.getDrawable(R.drawable.u_play)!!
        val new = android.graphics.drawable.AdaptiveIconDrawable(
            android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(0xFFFF9A2E.toInt(), 0xFFE0218A.toInt())), android.graphics.drawable.InsetDrawable(d, .27f),
        )
        val old = android.graphics.drawable.ShapeDrawable(android.graphics.drawable.shapes.OvalShape()).apply { paint.color = 0xFF1DB954.toInt() }
        val g = listOf(new, old).map { app.vidrio.data.Apps.full(it, 144) as Glyph.Full }
        assertEquals(listOf(true, false), g.map { it.back != null })
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                g.forEach { x -> androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    val a = apps[0].copy(glyph = x)
                    app.vidrio.ui.AppTile(a, 56.dp); app.vidrio.ui.AppTile(a, 146.dp, 56.dp, 56.dp); app.vidrio.ui.AppTile(a, 56.dp, 146.dp, 56.dp)
                    app.vidrio.ui.AppTile(a, 90.dp, 90.dp, 56.dp)
                } }
            }
        }
        rule.waitForIdle()
        shot("16-iconos-reales")
    }

    @Test fun nombresEnLaBarra() { Prefs.saveDockNames(true); show(); fingers(); shot("8-nombres") }

    @Test fun agrandarUnIcono() {
        show()
        rule.onNodeWithContentDescription("Mapas").performTouchInput { longClick() }
        rule.waitForIdle()
        shot("30-menu")
        rule.onNodeWithText("Cambiar o agrandar").performClick()
        rule.waitForIdle()
        shot("9-tamano")
        rule.onNodeWithText("Ancho").performClick()
        rule.waitForIdle()
        assertEquals(TileSize.Wide, Prefs.sizes[apps.first { it.label == "Mapas" }.key])
        rule.onNodeWithText("Listo").performClick()
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        shot("10-agrandado")
    }

    @Test fun animaciones() { show(sheet = Sheet.Moves); shot("12-animaciones") }

    @Test fun letraGrande() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        try { show(sheet = Sheet.Options); shot("13-letra-grande") } finally { org.robolectric.RuntimeEnvironment.setFontScale(1f) }
    }

    /** Regla de Apple: nada que se toque mide menos de 44 puntos. */
    private fun fingers() {
        val d = rule.activity.resources.displayMetrics.density
        val small = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.size.height > 0 }.filter { it.size.height / d < 43.5f || it.size.width / d < 43.5f }
            .map { n -> n.config.toString().take(90) + " " + n.size.width / d + "x" + n.size.height / d }
        assertEquals(emptyList<String>(), small)
    }
    @Test fun toquesInicio() { show(); fingers() }
    private fun look(name: String, page: Int = 0, set: () -> Unit) { set(); show(page = page); Thread.sleep(500); rule.waitForIdle(); shot(name) }
    @Test fun discoYOnda() = look("50-disco") { Prefs.savePlayer(app.vidrio.data.PlayerStyle.Disc); Prefs.saveBar(app.vidrio.data.BarStyle.Wave) }
    @Test fun caratulaEnmarcada() = look("51-caratula") { Prefs.savePlayer(app.vidrio.data.PlayerStyle.Frame); Prefs.saveBar(app.vidrio.data.BarStyle.Thin); Prefs.saveVolumeBar(false) }
    @Test fun letraCompleta() = look("52-letra") { Prefs.savePlayer(app.vidrio.data.PlayerStyle.Lyrics) }
    @Test fun letraKaraoke() = look("53-karaoke") { Prefs.savePlayer(app.vidrio.data.PlayerStyle.Lyrics); Prefs.saveLyricStyle(app.vidrio.data.LyricStyle.Karaoke); Prefs.saveLyricAlign(app.vidrio.data.LyricAlign.Center); Prefs.saveLyricTint(true) }
    @Test fun letraPorPalabras() = look("54-palabras") { Prefs.savePlayer(app.vidrio.data.PlayerStyle.Lyrics); Prefs.saveLyricStyle(app.vidrio.data.LyricStyle.Words); Prefs.saveLyricSize(1.3f) }
    @Test fun inicioSoloLetra() = look("55-solo-letra", 1) { Prefs.saveShow(app.vidrio.data.Show.Lyrics) }
    @Test fun inicioSoloReproductor() = look("56-solo-reproductor", 1) { Prefs.saveShow(app.vidrio.data.Show.Player) }
    @Test fun preguntaPredeterminado() { show(sheet = Sheet.MakeHome); shot("58-predeterminado"); fingers(); tap("Ahora no") }
    @Test fun ajustesDeMusica() {
        show(sheet = Sheet.Music); fingers()
        tap("En el inicio"); tap("Solo letra")
        assertEquals(app.vidrio.data.Show.Lyrics, Prefs.show)
        shot("57-ajustes-musica")
        fun all(name: String, titles: List<String>, now: (String) -> Unit) {
            rule.onNodeWithText(name).performScrollTo().performClick(); rule.waitForIdle()
            // Cada una se ve completa, sin deslizar hacia los lados.
            titles.forEach { p -> rule.onNode(androidx.compose.ui.test.hasTextExactly(p).and(hasClickAction())).performScrollTo().assertIsDisplayed().performClick(); rule.waitForIdle(); now(p) }
            shot("60-elegir-$name"); rule.onNodeWithText(name).performScrollTo().performClick(); rule.waitForIdle()
        }
        rule.onNodeWithText("También sobre otras aplicaciones").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(true, Prefs.tubeOut); assertEquals("permiso de bloqueo", opened.last())
        rule.onNodeWithText("Subtítulos").performScrollTo(); rest(300); shot("64-ajustes-youtube")
        all("Diseño", app.vidrio.data.PlayerStyle.entries.map { it.title }) { assertEquals(it, Prefs.player.title) }
        all("Estilo", app.vidrio.data.LyricStyle.entries.map { it.title }) { assertEquals(it, Prefs.lyricStyle.title) }
    }
    @Test fun ondaEnMovimiento() {
        rule.mainClock.autoAdvance = false
        rule.setContent { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(24.dp)) { app.vidrio.data.BarStyle.entries.forEach { app.vidrio.ui.Bar({ .55f }, it.title, androidx.compose.ui.Modifier.fillMaxWidth(), look = it, moving = true) } } }
        rule.mainClock.advanceTimeBy(900)
        shot("59-barras")
    }
    @Test fun toquesMusica() { show(page = 0); fingers() }
    @Test fun toquesBoveda() { show(page = 2); fingers() }
    @Test fun opcionesAbajo() { bitchord(); Prefs.saveLockScreen(true); show(sheet = Sheet.Options); rule.onNodeWithText("Copia de seguridad").performScrollTo(); rest(300); shot("61-opciones-abajo") }
    @Test fun ajustesConLetraGrande() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        try { Prefs.saveLockScreen(true); show(sheet = Sheet.Lock); tap("Usar la de Vidrio"); tap("Usar la de Vidrio"); rule.onNodeWithText("Diseño").performScrollTo(); shot("62-ajustes-letra-grande") } finally { org.robolectric.RuntimeEnvironment.setFontScale(1f) }
    }
    @Test fun toquesOpciones() { show(sheet = Sheet.Options); fingers() }
    @Test fun toquesAnimaciones() { show(sheet = Sheet.Moves); fingers() }

    @Test fun laEntradaTerminaConTodoEnSuPuesto() {
        val scene = show()
        scene.entry = 0f
        rule.waitForIdle()
        assertEquals(0f, scene.appear(3), .001f)
        scene.entry = app.vidrio.ui.ENTRY_MS
        assertEquals(1f, scene.appear(12), .001f)
        app.vidrio.ui.Motion.reduced = true
        scene.entry = 0f
        assertEquals(1f, scene.appear(3), .001f)
        app.vidrio.ui.Motion.reduced = false
    }

    @Test fun laHojaSeCierraArrastrando() {
        show(sheet = Sheet.Moves)
        rule.onNodeWithText("Animaciones").performTouchInput { swipeDown(startY = centerY, endY = centerY + 900f) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        rule.onNodeWithText("Animaciones").assertDoesNotExist()
    }

    // ---- Mover aplicaciones ----
    private fun middle(name: String, last: Boolean = false) = rule.onAllNodesWithContentDescription(name).let { if (last) it.onLast() else it.onFirst() }.fetchSemanticsNode().boundsInRoot.let { androidx.compose.ui.geometry.Offset(it.center.x, it.top + 90f) }
    private fun lift(from: androidx.compose.ui.geometry.Offset) { rule.onRoot().performTouchInput { down(from) }; rule.mainClock.advanceTimeBy(700); rule.waitForIdle() }
    private fun carry(to: androidx.compose.ui.geometry.Offset) {
        rule.onRoot().performTouchInput { moveBy(androidx.compose.ui.geometry.Offset(40f, 0f)) }
        repeat(2) { rule.onRoot().performTouchInput { moveTo(to) }; rule.mainClock.advanceTimeBy(450); rule.waitForIdle() }
    }
    private fun release() { rule.onRoot().performTouchInput { up() }; rule.mainClock.advanceTimeBy(600); rule.waitForIdle() }
    private fun names() = Prefs.home.map { k -> apps.firstOrNull { it.key == k }?.label ?: if (app.vidrio.data.Board.isGap(k)) "-" else "carpeta" }

    @Test fun losDemasHacenSitio() {
        val b = app.vidrio.data.Board
        fun put(l: String, k: String, to: Int) = b.put(l.map { if (it == '-') "hueco/${l.indexOf(it)}" else it.toString() }, k, to).joinToString("") { if (b.isGap(it)) "-" else it }
        assertEquals("bacd", put("abcd", "a", 1)); assertEquals("dabc", put("abcd", "d", 0)); assertEquals("bcda", put("abcd", "a", 3))
        // Hay un vacío más cerca que el puesto que dejó: solo se corre el de al lado.
        assertEquals("-bcad", put("abcd-", "a", 3))
        assertEquals("-bcd--a", put("abcd", "a", 6)); assertEquals("abxcd", put("abcd", "x", 2))
        val gaps = b.pad(listOf("a"), 5); assertEquals(5, gaps.toSet().size)
    }

    @Test fun arrastraYSueltaEnElInicio() {
        show(); val before = names(); val a = before[0]; val c = before[7]
        val home = middle(a); val far = middle(c)
        lift(home); carry(far); shot("80-arrastrando"); release()
        assertEquals(before.toMutableList().apply { remove(a); add(7, a) }, names())
        assertEquals(emptyList<String>(), opened)
        rule.onAllNodesWithText("Quitar del inicio").assertCountEquals(0)
        shot("81-ya-movido")
    }

    @Test fun quitarDejaElPuestoVacioYSePuedeOcupar() {
        show(); val before = names(); val gone = before[1]; val spot = middle(gone)
        lift(spot); carry(androidx.compose.ui.geometry.Offset(spot.x, 60f)); shot("82-quitar"); release()
        assertEquals(before.toMutableList().apply { set(1, "-") }, names())
        val last = before.last()
        lift(middle(last)); carry(spot); release()
        assertEquals(before.dropLast(1).toMutableList().apply { set(1, last) }, names())
        shot("83-puesto-ocupado")
    }

    @Test fun deLaBarraAlInicioYAlReves() {
        show(); val before = names(); val a = before[3]
        lift(middle(a)); carry(middle("Mensajes")); shot("84-a-la-barra"); release()
        assertEquals(key(a), Prefs.dock[1]); assertEquals("Mensajes", names()[3])
        val spot = middle(before[0])
        lift(middle("Teléfono")); carry(spot); release()
        // El inicio está lleno en dos filas, así que se abre otra o avisa; nunca se pierde un icono.
        val all = Prefs.home.toSet() + Prefs.dock
        org.junit.Assert.assertTrue((before + listOf("Mensajes", "Teléfono", "Internet", "Cámara")).all { key(it) in all })
        shot("85-de-la-barra")
    }

    @Test fun quietoEncimaHaceCarpeta() {
        show(); val before = names(); val a = before[0]; val b = before[2]
        val to = middle(b)
        lift(middle(a)); carry(to); rule.mainClock.advanceTimeBy(1200); rule.waitForIdle(); shot("86-carpeta"); release()
        assertEquals(listOf(key(b), key(a)), Prefs.folders.single().apps)
        assertEquals(listOf("-", before[1], "carpeta"), names().take(3))
    }

    @Test fun deTodasLasAplicacionesAlInicio() {
        Prefs.saveHome(listOf(key("Mapas"), key("Correo"))); show(2)
        lift(rule.onAllNodesWithText("Juegos").onLast().fetchSemanticsNode().boundsInRoot.let { androidx.compose.ui.geometry.Offset(it.center.x, it.top + 90f) })
        rule.onRoot().performTouchInput { moveBy(androidx.compose.ui.geometry.Offset(-90f, 0f)) }; rule.mainClock.advanceTimeBy(900); rule.waitForIdle()
        val m = middle("Correo"); val step = m.x - middle("Mapas").x
        carry(androidx.compose.ui.geometry.Offset(m.x + step * 2, m.y)); shot("87-desde-aplicaciones"); release()
        assertEquals(listOf("Mapas", "Correo", "-", "Juegos"), names())
    }

    private fun label(k: String) = apps.firstOrNull { it.key == k }?.label ?: if (app.vidrio.data.Board.isGap(k)) "-" else if (app.vidrio.data.Board.isWidget(k)) "widget" else "carpeta"
    private fun edge(right: Boolean) = androidx.compose.ui.geometry.Offset(if (right) rule.activity.window.decorView.width - 20f else 20f, 1100f)
    private fun P(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(x, y)

    @Test fun llevarUnIconoAUnaPaginaNueva() {
        val scene = show(); val before = names(); val a = before[1]
        lift(middle(a)); carry(edge(true)); rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        assertEquals(2f, scene.raw(), .01f); assertEquals(1f, scene.pos(), .01f)
        rule.onRoot().performTouchInput { moveTo(P(300f, 700f)) }; rule.mainClock.advanceTimeBy(500); rule.waitForIdle()
        shot("90-pagina-nueva"); release()
        assertEquals(1, Prefs.extra.size)
        assertEquals(listOf(a), Prefs.extra[0].map(::label).filter { it != "-" })
        assertEquals("-", names()[1]); assertEquals(before.size, names().size)
        rule.mainClock.advanceTimeBy(1000); rule.waitForIdle(); shot("91-en-la-segunda")
        // De vuelta a la principal: la página que queda vacía se va.
        lift(middle(a)); carry(edge(false)); rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        // Con el dedo en el borde, el primero ya se corrió al segundo puesto para hacer sitio: ese es el hueco de antes.
        val spot = middle(before[0])
        rule.onRoot().performTouchInput { moveTo(spot) }; rule.mainClock.advanceTimeBy(500); rule.waitForIdle(); release()
        rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        assertEquals(0, Prefs.extra.size); assertEquals(before, names()); assertEquals(1f, scene.raw(), .01f)
    }

    @Test fun paginasSePasanConElDedoYAtrasVuelve() {
        Prefs.saveExtra(listOf(listOf(key("Radio"), key("Juegos")), listOf(key("Archivos"))))
        val scene = show()
        repeat(2) { rule.onRoot().performTouchInput { swipe(P(950f, 1500f), P(150f, 1500f), 200) }; rule.mainClock.advanceTimeBy(1200); rule.waitForIdle() }
        assertEquals(3f, scene.raw(), .01f); assertEquals(1f, scene.pos(), .01f); fingers(); shot("92-tercera-pagina")
        rule.onRoot().performTouchInput { swipe(P(950f, 1500f), P(150f, 1500f), 200) }; rule.mainClock.advanceTimeBy(1200); rule.waitForIdle()
        assertEquals("aplicaciones", 2f, scene.pos(), .01f)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.mainClock.advanceTimeBy(1200); rule.waitForIdle()
        assertEquals(1f, scene.raw(), .01f)
    }

    @Test fun bloqueadoNoSeMueveNada() {
        Prefs.saveLocked(true); show(); val before = names()
        lift(middle(before[0])); carry(middle(before[7])); release()
        assertEquals(before, names())
        rule.onAllNodesWithText("Quitar del inicio").assertCountEquals(0)
        rule.onNodeWithText("Información").assertExists()
        shot("93-bloqueado")
    }

    @Test fun deshacerDevuelveElIcono() {
        show(); val before = names(); val spot = middle(before[1])
        rule.mainClock.advanceTimeBy(600); rule.waitForIdle()
        lift(spot); carry(P(spot.x, 60f)); release(); rule.mainClock.advanceTimeBy(900); rule.waitForIdle()
        assertEquals("-", names()[1])
        shot("94-deshacer"); fingers()
        tap("Deshacer"); assertEquals(before, names())
        rule.mainClock.advanceTimeBy(900); rule.waitForIdle()
        rule.onAllNodesWithText("Deshacer").assertCountEquals(0)
    }

    @Test fun ponerMoverYQuitarUnWidget() {
        // Con los iconos apagados en la principal, va a una página nueva.
        Prefs.saveBlocks(listOf("Clock", "Gap", "-Icons", "Music"))
        val scene = show(sheet = Sheet.Widgets)
        rule.waitUntil(5000) { rule.onAllNodesWithText("Reloj").fetchSemanticsNodes().isNotEmpty() }; shot("95-widgets")
        rule.onAllNodesWithText("Reloj").onLast().performClick(); rule.waitForIdle()
        rule.waitUntil(5000) { rule.onAllNodesWithText("Reloj grande").fetchSemanticsNodes().isNotEmpty() }; rest(300); shot("96-elegir-widget"); fingers()
        tap("Reloj grande"); rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        val at = app.vidrio.ui.Homes.at("widget/7")
        assertEquals("$opened", app.vidrio.data.Span(4, 2, true), Prefs.widgets["widget/7"])
        assertEquals(at + 1f, scene.raw(), .01f)
        shot("97-widget-puesto")
        // Un toque es del widget; dejarlo presionado abre su menú y no las opciones.
        rule.onRoot().performTouchInput { click(P(500f, 500f)) }; rule.waitForIdle()
        lift(P(500f, 500f)); release()
        rule.onNodeWithText("Quitar del inicio").assertExists(); rule.onAllNodesWithText("Fondo de pantalla").assertCountEquals(0)
        shot("98-menu-widget")
        press("Menos: Ancho"); press("Más: Alto")
        assertEquals(app.vidrio.data.Span(3, 3, true), Prefs.widgets["widget/7"])
        tap("Listo"); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        lift(P(400f, 500f)); carry(P(700f, 1300f)); shot("99-moviendo-widget"); release(); rule.mainClock.advanceTimeBy(900); rule.waitForIdle()
        org.junit.Assert.assertTrue("no se movió: ${Prefs.boards}", app.vidrio.data.Board.isGap(Prefs.boards[at][0])); shot("100-widget-movido")
        lift(P(700f, 1300f)); release(); tap("Quitar del inicio")
        assertEquals(-1, app.vidrio.ui.Homes.at("widget/7")); assertEquals(0, Prefs.widgets.size)
    }

    @Test fun widgetEntreIconosNoLosPierde() {
        Prefs.saveWidgets(mapOf("widget/404" to app.vidrio.data.Span(3, 2, true)))
        Prefs.saveExtra(listOf(listOf("Radio", "Juegos", "Archivos", "Reloj").map(::key) + "widget/404"))
        show(); rule.onRoot().performTouchInput { swipe(P(950f, 1500f), P(150f, 1500f), 200) }; rule.mainClock.advanceTimeBy(1200); rule.waitForIdle(); shot("101-widget-perdido")
        lift(middle("Radio")); carry(P(900f, 1200f)); release(); rule.mainClock.advanceTimeBy(900); rule.waitForIdle()
        assertEquals(setOf("Radio", "Juegos", "Archivos", "Reloj", "widget"), Prefs.extra[0].map(::label).toSet() - "-")
        shot("102-icono-junto-a-widget")
    }

    /** Quien ya tenía un icono grande no pierde de vista los demás al actualizar. */
    @Test fun iconoGrandeDeAntesNoEscondeNada() {
        Prefs.saveHome(apps.drop(4).take(10).map { it.key }); Prefs.saveSizes(mapOf(apps[4].key to TileSize.Big)); show()
        assertEquals(10, app.vidrio.ui.Homes.base(0).size)
        apps.drop(4).take(10).forEach { rule.onAllNodesWithContentDescription(it.label).onFirst().assertExists() }
        lift(middle(apps[8].label)); carry(P(500f, 1300f)); release()
        assertEquals(apps.drop(4).take(10).map { it.key }.toSet(), Prefs.home.filterNot(app.vidrio.data.Board::isGap).toSet())
        shot("104-grande-de-antes")
    }

    private fun lockScreen(back: androidx.compose.runtime.IntState = androidx.compose.runtime.mutableIntStateOf(0), torch: Boolean = false, secure: Boolean = false, dim: Boolean = false) {
        app.vidrio.data.Badges.counts = counted
        MusicState.sample("Callejón", "Canción de ejemplo", BitmapFactory.decodeStream(javaClass.getResourceAsStream("/portada.jpg")).asImageBitmap(), 198_000)
        val scene = Scene()
        rule.setContent { app.vidrio.ui.LockScreen(scene, apps, false, back.intValue, torch, app.vidrio.ui.LockActions({ opened += "abrir" }, { opened += "cámara" }, { opened += "linterna" }, {}, { opened += "app " + it.label }, { opened += "despertar" }), lines, secure, dim) }
        if (!dim) rule.waitUntil(20_000) { scene.walls != null }; rest(600)
    }

    @Test fun pantallaDeBloqueo() {
        val back = androidx.compose.runtime.mutableIntStateOf(0)
        lockScreen(back); fingers(); shot("110-bloqueo")
        press("Linterna"); press("Cámara"); assertEquals(listOf("linterna", "cámara"), opened)
        // Un deslizamiento corto no abre; uno largo sí, y si se cancela la clave todo vuelve.
        val y = rule.onNodeWithText("Desliza hacia arriba").fetchSemanticsNode().boundsInRoot.top
        rule.onRoot().performTouchInput { swipe(P(500f, 1200f), P(500f, 1080f), 600) }; rest(600)
        assertEquals(2, opened.size)
        rule.onRoot().performTouchInput { swipe(P(500f, 1500f), P(500f, 700f), 200) }; rest(300)
        assertEquals("abrir", opened.last()); assertEquals(3, opened.size)
        back.intValue++; rest(600)
        assertEquals(y, rule.onNodeWithText("Desliza hacia arriba").fetchSemanticsNode().boundsInRoot.top, 1f)
    }
    @Test fun pantallaDeBloqueoBitchord() { fresh(); lockScreen(torch = true); fingers(); shot("111-bloqueo-bitchord") }
    @Test fun pantallaDeBloqueoSinExtras() { Prefs.saveLockMusic(false); Prefs.saveLockNotes(false); Prefs.saveLock(app.vidrio.data.LockLook(left = "", right = "")); lockScreen(); shot("112-bloqueo-sencillo") }
    private fun look(l: app.vidrio.data.LockLook, name: String, secure: Boolean = false) { Prefs.saveLock(l); lockScreen(secure = secure); fingers(); shot(name) }
    @Test fun bloqueoEnDosFilas() = look(app.vidrio.data.LockLook(face = app.vidrio.data.LockFace.Stacked, tint = app.vidrio.data.LockTint.Music, back = app.vidrio.data.LockBack.Cover, note = "Si lo encuentras, llama al 300 000 0000"), "114-bloqueo-dos-filas", true)
    @Test fun bloqueoALaIzquierda() {
        look(app.vidrio.data.LockLook(face = app.vidrio.data.LockFace.Side, tint = app.vidrio.data.LockTint.Photo, blur = 1f, shade = .3f, note = "Hoy va a salir bien", left = key("Radio")), "115-bloqueo-izquierda")
        press("Radio"); assertEquals("app Radio", opened.last())
    }
    @Test fun bloqueoFina() = look(app.vidrio.data.LockLook(face = app.vidrio.data.LockFace.Thin, size = 1.2f), "116-bloqueo-fina")
    @Test fun horaSiempreALaVista() {
        lockScreen(dim = true); shot("117-siempre-encendida")
        rule.onRoot().performTouchInput { click(P(500f, 1500f)) }; rest(300); assertEquals("despertar", opened.last())
    }
    @Test fun elegirBotonDeBloqueo() {
        show(sheet = Sheet.LockSide(true)); fingers(); shot("118-boton-bloqueo")
        tap("Nada"); assertEquals("", Prefs.lock.right)
    }
    @Test fun ajustesDeBloqueoAbajo() {
        Prefs.saveLockScreen(true); show(sheet = Sheet.Lock); rule.onNodeWithText("Mostrar la hora").performScrollTo(); tap("Mostrar la hora"); rule.onNodeWithText("Ver cómo queda la hora").performScrollTo(); rest(600); shot("119-ajustes-bloqueo-abajo")
        tap("Mientras carga"); assertEquals(app.vidrio.data.Always.Charging, Prefs.lock.always)
    }
    @Test fun ajustesDeBloqueo() {
        show(sheet = Sheet.Lock); fingers()
        tap("Usar la de Vidrio"); assertEquals(true, Prefs.lockScreen); assertEquals("permiso de bloqueo", opened.last())
        rule.mainClock.advanceTimeBy(600); rule.waitForIdle(); shot("113-ajustes-bloqueo")
        tap("Ver cómo queda"); assertEquals("ver bloqueo", opened.last())
    }

    @Test fun ajustesDePaginas() {
        Prefs.saveExtra(listOf(listOf(key("Radio")), listOf(key("Juegos"), key("Reloj")))); show(sheet = Sheet.Pages); fingers(); shot("103-paginas")
        press("Bajar la página 2"); assertEquals(listOf(2, 1), Prefs.extra.map { it.size })
        press("Quitar la página 2"); assertEquals(1, Prefs.extra.size)
        rule.mainClock.advanceTimeBy(600); rule.waitForIdle()
        // Deshacer está una sola vez, en el menú principal.
        press("Volver"); press("Volver"); rule.onNodeWithText("Deshacer el último cambio").performScrollTo(); tap("Deshacer el último cambio"); assertEquals(2, Prefs.extra.size)
        rule.onNodeWithText("Inicio").performScrollTo(); tap("Inicio"); rule.onNodeWithText("Páginas del inicio").performScrollTo(); tap("Páginas del inicio")
        tap("Agregar una página"); assertEquals(3, Prefs.extra.size)
    }

    @Test fun abreTemasDeInfinix() {
        fun png(color: Int): ByteArray = java.io.ByteArrayOutputStream().also { o -> Bitmap.createBitmap(162, 162, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }.compress(Bitmap.CompressFormat.PNG, 90, o) }.toByteArray()
        fun mask(): ByteArray = java.io.ByteArrayOutputStream().also { o -> Bitmap.createBitmap(162, 162, Bitmap.Config.ARGB_8888).also { b -> android.graphics.Canvas(b).drawCircle(81f, 81f, 80f, android.graphics.Paint().apply { color = -1 }) }.compress(Bitmap.CompressFormat.PNG, 90, o) }.toByteArray()
        fun zip(vararg e: Pair<String, ByteArray>) = java.io.ByteArrayOutputStream().also { o -> java.util.zip.ZipOutputStream(o).use { z -> e.forEach { (n, b) -> z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(b) } } }.toByteArray()
        val red = png(0xFFFF0000.toInt()); val blue = png(0xFF0000FF.toInt())
        val icons = arrayOf("icons/com_whatsapp.webp" to red, "icons/com.spotify.music_bg.webp" to red, "icons/com.spotify.music_top.webp" to blue, "icons/com_android_calculator2.png" to blue, "icons/com_facebook_katana.png" to red, "icons/org_telegram_messenger.png" to red, "icons/icon_theme_mask.webp" to mask())
        val c = rule.activity; val t = app.vidrio.data.Themes
        val id = t.add(c, zip("manifest.json" to """{"name":"Noche/Azul"}""".toByteArray(), "wallpapers/drawable/com_x.webp" to red, *icons).inputStream(), "x.xth")!!
        assertEquals(listOf(id to "Noche Azul"), t.installed(c))
        t.open(id)!!.use { th ->
            assertEquals("com_whatsapp", th.find(ComponentName("com.whatsapp", "com.whatsapp.Main"), "WhatsApp", false))
            assertEquals("com_spotify_music", th.find(ComponentName("com.spotify.music", "x"), "Spotify", false))
            // La calculadora de Infinix tiene otro paquete que la del tema.
            assertEquals("com_android_calculator2", th.find(ComponentName("com.transsion.calculator", "x"), "Calculadora", true))
            assertEquals(null, th.find(ComponentName("com.nequi", "x"), "Nequi", false))
            org.junit.Assert.assertTrue(th.icon(ComponentName("com.spotify.music", "x"), "Spotify", false) { error("no hace falta") } is android.graphics.drawable.AdaptiveIconDrawable)
            // Lo que el tema no trae sale recortado con su molde.
            val d = th.icon(ComponentName("com.nequi", "x"), "Nequi", false) { android.graphics.drawable.ColorDrawable(-0xff0100) } as android.graphics.drawable.BitmapDrawable
            assertEquals(0, d.bitmap.getPixel(2, 2)); assertEquals(-0xff0100, d.bitmap.getPixel(108, 108))
        }
        // El mismo tema otra vez no se repite, y los iconos pueden venir en un zip metido adentro.
        t.add(c, zip("manifest.json" to """{"name":"Noche/Azul"}""".toByteArray(), *icons).inputStream(), "x.xth"); assertEquals(1, t.installed(c).size)
        assertEquals("otro", t.installed(c).let { t.add(c, zip("icons.zip" to zip(*icons)).inputStream(), "otro.zth")!! }.substringAfter('~').substringBefore('.'))
        assertEquals(null, t.add(c, zip("foto1.png" to red, "foto2.png" to red).inputStream(), "fotos.zip"))
        assertEquals(null, t.add(c, "no soy un zip".toByteArray().inputStream(), "a.txt"))
        t.installed(c).forEach { t.remove(c, it.first) }; assertEquals(emptyList<Any>(), t.installed(c))
    }
    @Test fun ajustesDeIconos() { fresh(); show(sheet = Sheet.Icons); shot("88-iconos"); rule.onNodeWithText("Abrir un tema de Infinix").performScrollTo(); tap("Abrir un tema de Infinix"); assertEquals(listOf("tema"), opened) }

    // Errores encontrados en la revisión de la 0.18.0: cada uno con lo que lo delata.
    @Test fun bloqueoNoMuestraLasOcultas() {
        Prefs.saveLockMusic(false); Prefs.saveHidden(listOf("Correo", "Videos", "Mapas").map(::key)); Prefs.saveHideLock(true)
        lockAll(app.vidrio.data.LockPart.Apps); Prefs.saveLock(app.vidrio.data.LockLook(left = key("Mapas"))); lockScreen()
        rule.onNodeWithContentDescription("Mensajes: 34").assertExists()
        rule.onNodeWithContentDescription("Correo: 128").assertDoesNotExist(); rule.onNodeWithContentDescription("Mapas").assertDoesNotExist(); rule.onNodeWithText("Videos").assertDoesNotExist()
        // Sin protección siguen saliendo: solo se quitaron de la lista.
        Prefs.saveHideLock(false); rest(400); rule.onNodeWithContentDescription("Correo: 128").assertExists()
    }
    @Test fun horaALaVistaNoMuestraLasOcultas() {
        Prefs.saveHidden(listOf(key("Correo"))); Prefs.saveHideLock(true); lockScreen(dim = true)
        rule.onNodeWithContentDescription("Mensajes: 34").assertExists(); rule.onNodeWithContentDescription("Correo: 128").assertDoesNotExist()
    }
    @Test fun soloLaCitaNoDejaUnRenglonVacio() {
        grant(android.Manifest.permission.READ_CALENDAR); org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("com.android.calendar", Fake())
        Prefs.saveFind(listOf("Today", "Where", "-Recent", "-Apps")); show(search = true); rest(900)
        org.junit.Assert.assertNull(app.vidrio.data.Phone.power(rule.activity))
        val below = rule.onAllNodesWithText("YouTube").onFirst().fetchSemanticsNode().boundsInRoot.top - rule.onNodeWithText("Entregar pedido").fetchSemanticsNode().boundsInRoot.bottom
        val dp = below / rule.activity.resources.displayMetrics.density
        org.junit.Assert.assertTrue("quedan $dp dp", dp < 25f)
    }
    @Test fun barraConUnaCopiaApagadaCambiaLaQueSeToca() {
        val f = app.vidrio.data.Apps::class.java.getDeclaredField("silent").apply { isAccessible = true }
        try {
            f.set(null, setOf(10L))
            Prefs.saveDock(listOf(key("Teléfono"), "copia/copia#10", key("Internet"), key("Cámara"))); show(sheet = Sheet.Dock); rest(500)
            rule.onAllNodesWithText("Internet").onLast().performClick(); rest(500); rule.onAllNodesWithText("Notas").onLast().performClick(); rest(300)
            assertEquals(listOf(key("Teléfono"), "copia/copia#10", key("Notas"), key("Cámara")), Prefs.dock)
        } finally { f.set(null, emptySet<Long>()) }
    }
    @Test fun apagarLaPantallaNoRehaceElMismoFondo() {
        val scene = Scene(); Prefs.saveLockMusic(false)
        rule.setContent { app.vidrio.ui.LockScreen(scene, apps, false, 0, false, app.vidrio.ui.LockActions({}, {}, {}, {})) }
        rule.waitUntil(20_000) { scene.walls != null }; rest(300); val before = scene.walls
        app.vidrio.ui.Wallpaper.turn++; repeat(25) { Thread.sleep(80); rest(50) }
        org.junit.Assert.assertSame(before, scene.walls)
    }
    @Test fun loDesinstaladoSeOlvida() {
        Prefs.used("ya/no"); Prefs.used(key("Mapas")); Prefs.saveLockApps(listOf("ya/no", key("Mapas"))); show()
        assertEquals(setOf(key("Mapas")), Prefs.uses.keys); assertEquals(1, Prefs.hours.size); assertEquals(listOf(key("Mapas")), Prefs.lockApps)
    }
    @Test fun lasFotosDeAntesNoSeQuedanGuardadas() {
        val c = rule.activity; val src = File(c.cacheDir, "f.jpg").apply { outputStream().use { o -> ScreensTest::class.java.getResourceAsStream("/portada.jpg")!!.copyTo(o) } }
        val u = android.net.Uri.fromFile(src); val w = app.vidrio.ui.Wallpaper
        assertEquals(3, w.saveSeveral(c, listOf(u, u, u))); assertEquals(1, w.saveSeveral(c, listOf(u)))
        assertEquals(listOf(true, false, false), (0..2).map { w.has(c, w.several(it)) })
    }
    @Test fun siElNavegadorSeCaeVidrioSigue() {
        val t = app.vidrio.ui.TubePlayer(rule.activity, "abcdefghijk", 0)
        val gone = object : android.webkit.RenderProcessGoneDetail() { override fun didCrash() = false; override fun rendererPriorityAtExit() = 0 }
        assertEquals(true, t.web.webViewClient.onRenderProcessGone(t.web, gone)); org.junit.Assert.assertTrue("abcdefghijk" in app.vidrio.music.YouTube.failed)
    }
    @Test fun enSilencioNoDiceVibrar() {
        rule.activity.getSystemService(android.media.AudioManager::class.java).ringerMode = android.media.AudioManager.RINGER_MODE_SILENT
        lockAll(app.vidrio.data.LockPart.Tools); lockScreen(); rule.onNodeWithText("En vibrar").assertDoesNotExist(); rule.onNodeWithText("En silencio").assertExists()
    }
    @Test fun laCopiaNoSaltaLaProteccion() {
        finger = false; Prefs.saveHideLock(true); show(sheet = Sheet.Backup); rest(400); opened.clear()
        tap("Recuperar de un archivo"); tap("Guardar en un archivo"); assertEquals(listOf("huella", "huella"), opened)
    }

    // ---- Animaciones por parte ----
    @Test fun ajustesDeCadaAnimacion() {
        show(sheet = Sheet.Moves); rest(500); shot("140-animaciones")
        rule.onNodeWithText("Abrir menús").performScrollTo(); tap("Abrir menús"); rest(1500); shot("141-animacion-menus")
        rule.onAllNodesWithText("Rebotar")[1].performClick(); rest(1500); assertEquals(app.vidrio.data.Play.Bounce, Prefs.play(app.vidrio.data.Moving.Menu)); shot("142-animacion-elegida")
        rule.onNodeWithText("Volver a las de fábrica").performScrollTo(); tap("Volver a las de fábrica"); assertEquals(app.vidrio.data.Play.Slide, Prefs.play(app.vidrio.data.Moving.Menu))
    }
    @Test fun lasAnimacionesSeGuardanYVanEnLaCopia() {
        Prefs.savePlay(app.vidrio.data.Moving.Entry, app.vidrio.data.Play.Flip); val copy = Prefs.export()
        Prefs.savePlays(emptyMap()); assertEquals(true, Prefs.restore(rule.activity, copy)); assertEquals(app.vidrio.data.Play.Flip, Prefs.play(app.vidrio.data.Moving.Entry))
        assertEquals(emptyMap<Any, Any>(), app.vidrio.data.playsOf(mapOf("Entry" to "Reveal", "Nada" to "Grow", "Menu" to "xx")))
    }
    /** Con cualquier tipo, el menú abre, se pasa a otro y se cierra dejando todo en su puesto. */
    @Test fun todosLosTiposTerminanBien() {
        val m = app.vidrio.data.Moving.entries; show(sheet = Sheet.Options)
        for (n in 0 until m.maxOf { it.kinds.size }) {
            Prefs.savePlays(m.associateWith { it.kinds[n % it.kinds.size] })
            rest(1500); rule.onNodeWithText("Gestos").performScrollTo(); tap("Gestos"); rest(900)
            rule.onNodeWithText("Tocar dos veces").assertExists(); rule.onNodeWithText("Copia de seguridad").assertDoesNotExist()
            press("Volver"); rest(900); rule.onNodeWithText("Copia de seguridad").assertExists()
        }
    }
    @Test fun pasoDeMenuAMedias() {
        show(sheet = Sheet.Options); rest(500); rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Widgets").performClick(); rule.mainClock.advanceTimeBy(110); shot("143-paso-de-menu"); rule.mainClock.autoAdvance = true
    }
    @Test fun carpetaSaleDeSuIcono() {
        Prefs.saveFolders(listOf(app.vidrio.data.Folder(1, "Fotos y más", listOf(key("Cámara"), key("Mapas"), key("Videos"))))); Prefs.saveHome(listOf("carpeta/1") + Prefs.home.take(5)); show(); rest(500)
        rule.mainClock.autoAdvance = false; rule.onAllNodesWithContentDescription("Fotos y más").onFirst().performClick(); rule.mainClock.advanceTimeBy(90); shot("144-carpeta-a-medias")
        rule.mainClock.autoAdvance = true; rest(900); shot("145-carpeta-abierta"); rule.onNodeWithText("Editar").assertExists()
    }
    /** Un toque muy corto también tiene que hundir el icono. */
    @Test fun elToqueCortoSeNota() {
        val source = androidx.compose.foundation.interaction.MutableInteractionSource(); var top = 0f
        rule.setContent { val p = app.vidrio.ui.pressAmount(source).value; androidx.compose.runtime.SideEffect { top = maxOf(top, p) } }
        val down = androidx.compose.foundation.interaction.PressInteraction.Press(androidx.compose.ui.geometry.Offset.Zero)
        rule.runOnIdle { source.tryEmit(down); source.tryEmit(androidx.compose.foundation.interaction.PressInteraction.Release(down)) }
        rest(900); org.junit.Assert.assertTrue("llegó a $top", top > .9f)
    }
    @Test fun elBloqueoEntraYQuedaCompleto() {
        for (k in app.vidrio.data.Moving.Lock.kinds) assertEquals(1f, app.vidrio.ui.arrive(app.vidrio.ui.ENTRY_MS, 7, k), 0f)
        app.vidrio.data.Badges.counts = counted; val scene = Scene(); val on = mutableStateOf(false)
        rule.setContent { app.vidrio.ui.LockScreen(scene, apps, on.value, 0, false, app.vidrio.ui.LockActions({}, {}, {}, {})) }
        rule.waitUntil(20_000) { scene.walls != null }; rule.mainClock.autoAdvance = false; on.value = true
        rule.mainClock.advanceTimeBy(200); shot("146-bloqueo-entrando"); rule.mainClock.advanceTimeBy(1500); shot("147-bloqueo-completo"); rule.mainClock.autoAdvance = true
    }
}
