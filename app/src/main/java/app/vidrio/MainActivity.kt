package app.vidrio

import app.vidrio.data.Play
import app.vidrio.data.Moving
import android.app.ActivityOptions
import android.app.Application
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import app.vidrio.data.AppInfo
import app.vidrio.data.Apps
import app.vidrio.data.Face
import app.vidrio.data.Faces
import app.vidrio.data.IconShelf
import app.vidrio.data.Board
import app.vidrio.data.Crash
import app.vidrio.data.IconPack
import app.vidrio.data.LockBack
import app.vidrio.data.LockLook
import app.vidrio.data.Phone
import app.vidrio.data.Prefs
import app.vidrio.data.Themes
import app.vidrio.data.WidgetPick
import app.vidrio.data.Widgets
import app.vidrio.data.plain
import app.vidrio.data.webAddress
import app.vidrio.music.MusicListenerService
import app.vidrio.music.MusicState
import app.vidrio.ui.EqChoice
import app.vidrio.ui.Homes
import app.vidrio.ui.Host
import app.vidrio.ui.TubeOut
import app.vidrio.ui.Launcher
import app.vidrio.ui.Motion
import app.vidrio.ui.Quick
import app.vidrio.music.YouTube
import app.vidrio.ui.Scene
import app.vidrio.ui.Wallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VidrioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Crash.watch(this, runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty())
        // Si un ajuste guardado está dañado, se empieza de cero en vez de no abrir.
        runCatching { Prefs.init(this) }.onFailure { getSharedPreferences("vidrio", MODE_PRIVATE).edit().clear().commit(); Prefs.init(this) }
        Lock.watch(this)
    }
}

class MainActivity : ComponentActivity(), Host {
    private val scene = Scene()
    private var homePress by mutableIntStateOf(0)
    private var packages by mutableIntStateOf(0)
    private var isHome by mutableStateOf(true)
    private var entries by mutableIntStateOf(0)
    private var resumed by mutableStateOf(false)
    private var onVoice: ((String) -> Unit)? = null
    private val widgets by lazy { Widgets(this) }
    /** El widget que se está poniendo. */
    private var newWidget = 0
    private var onWidget: ((String) -> Unit)? = null
    private val widgetAsk = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == RESULT_OK) setUpWidget() else dropWidget() }

    private val photo = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) saveWallpaper(uri) }
    private val lockPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { Wallpaper.save(this@MainActivity, uri, Wallpaper.LOCK) }
            if (ok) Prefs.saveLock(Prefs.lock.copy(back = LockBack.Photo, photoAt = System.currentTimeMillis())) else say("No se pudo leer esa foto.")
        }
    }
    private val lockPhotos = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(LockLook.MOST)) { uris ->
        if (uris.isNotEmpty()) lifecycleScope.launch {
            val n = withContext(Dispatchers.IO) { Wallpaper.saveSeveral(this@MainActivity, uris) }
            if (n > 0) Prefs.saveLock(Prefs.lock.copy(back = LockBack.Several, many = n, manyAt = System.currentTimeMillis())) else say("No se pudieron leer esas fotos.")
        }
    }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> Phone.asked++; if (!ok) say("Sin ese permiso no sale. Si Android ya no pregunta, se da en los ajustes de la aplicación, en Permisos.") }
    private var iconFor: AppInfo? = null
    private val iconPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val app = iconFor; iconFor = null
        if (uri != null && app != null) lifecycleScope.launch {
            val art = withContext(Dispatchers.IO) { Wallpaper.small(this@MainActivity, uri)?.let { Faces.keep(this@MainActivity, app.key, it, Face.PHOTO) } }
            if (art != null) face(app, art) else say("No se pudo leer esa foto.")
        }
    }
    private val role = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { isHome = checkHome() }
    private val panel = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    private var onVerified: (() -> Unit)? = null
    private val keyAsk = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val then = onVerified; onVerified = null
        if (r.resultCode == RESULT_OK) then?.invoke()
    }
    private val speech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { onVoice?.invoke(it) }
        onVoice = null
    }

    private val backupOut = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Prefs.export().toByteArray()) } }.isSuccess }
            say(if (ok) "Copia guardada." else "No se pudo guardar la copia.")
        }
    }
    private val backupIn = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch {
            // Una copia pesa unos pocos KB; más que esto es otro archivo.
            val text = withContext(Dispatchers.IO) { runCatching { contentResolver.openInputStream(uri)!!.bufferedReader().use { r -> CharArray(500_000).let { b -> var n = 0; while (n < b.size) { val k = r.read(b, n, b.size - n); if (k < 0) break; n += k }; String(b, 0, n) } } }.getOrNull() }
            if (text != null && Prefs.restore(this@MainActivity, text)) {
                // Los widgets de otro celular o ya borrados no se pueden recuperar.
                val lost = Prefs.widgets.keys.filter { widgets.info(Board.widgetId(it)) == null }
                lost.forEach(Homes::remove); packages++
                say(if (lost.isEmpty()) "Configuración recuperada." else "Configuración recuperada. Los widgets hay que ponerlos otra vez.")
            } else say("Ese archivo no es una copia de este launcher.")
        }
    }

    private val themeIn = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch {
            val id = withContext(Dispatchers.IO) { runCatching {
                val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "Tema"
                Themes.add(this@MainActivity, contentResolver.openInputStream(uri)!!, name)
            }.getOrNull() }
            if (id != null) { Prefs.savePack(id); say("Iconos del tema puestos.") } else say("Ese archivo no trae iconos. Busca uno que termine en .xth, .zth o .zip.")
        }
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Al actualizar una aplicación, Android avisa que la quitó un momento antes de ponerla: su icono no se debe perder.
            if (intent.action != Intent.ACTION_PACKAGE_REMOVED || !intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) packages++
        }
    }
    /** Lo que se instala o se quita en un perfil clonado o de trabajo; lo del principal lo avisa [packageReceiver]. */
    private val copies = object : LauncherApps.Callback() {
        private fun note(u: android.os.UserHandle) { if (u != Process.myUserHandle()) packages++ }
        override fun onPackageAdded(p: String, u: android.os.UserHandle) = note(u)
        override fun onPackageRemoved(p: String, u: android.os.UserHandle) = note(u)
        override fun onPackageChanged(p: String, u: android.os.UserHandle) = note(u)
        override fun onPackagesAvailable(p: Array<out String>, u: android.os.UserHandle, replacing: Boolean) = note(u)
        override fun onPackagesUnavailable(p: Array<out String>, u: android.os.UserHandle, replacing: Boolean) = note(u)
    }
    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = MusicState.readVolume(context)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        useFastestScreen()
        ContextCompat.registerReceiver(this, packageReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addAction(Intent.ACTION_PACKAGE_CHANGED); addDataScheme("package")
        }, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(this, volumeReceiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), ContextCompat.RECEIVER_EXPORTED)
        runCatching { getSystemService(LauncherApps::class.java).registerCallback(copies) }
        Crash.last(this)?.let { setContentView(crashView(it)); return }
        // Al girar o volver a crearse no se repite el video que ya se mandó.
        if (savedInstanceState == null) received(intent)
        widgets.sweep(Prefs.widgets.keys.mapTo(HashSet(), Board::widgetId))
        setContent {
            var apps by remember { mutableStateOf(emptyList<AppInfo>()) }
            var plain by remember { mutableStateOf(emptyList<AppInfo>()) }
            LaunchedEffect(packages, Prefs.pack) { plain = Apps.load(this@MainActivity, Prefs.pack) }
            // Aparte: cambiar un nombre no vuelve a leer todas las aplicaciones.
            LaunchedEffect(plain, Prefs.faces) { if (plain.isNotEmpty()) { apps = Faces.dress(this@MainActivity, plain); Apps.latest = apps } }
            Launcher(scene, apps, this, homePress, isHome, resumed, entries)
        }
    }

    /** Pide la velocidad más alta de la pantalla (144 Hz si la tiene) sin cambiar la resolución. */
    private fun useFastestScreen() {
        val d = ContextCompat.getDisplayOrDefault(this)
        val now = d.mode
        val best = d.supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    override fun onStart() {
        super.onStart(); MusicState.start(this); TubeOut.back(); widgets.start()
        Motion.reduced = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        entries++
    }
    override fun onStop() {
        TubeOut.leave(this, isChangingConfigurations || isFinishing); MusicState.stop(); widgets.stop()
        // Se esconde cuando ya no se ve, para que al volver entre desde cero y sin parpadeo.
        if (!Motion.off) scene.entry = 0f
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        // Pudo dar un permiso en los ajustes del celular.
        Phone.asked++
        isHome = checkHome()
        lockAllowed = Lock.allowed(this)
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onDestroy() {
        unregisterReceiver(packageReceiver)
        runCatching { getSystemService(LauncherApps::class.java).unregisterCallback(copies) }
        unregisterReceiver(volumeReceiver)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homePress++
        received(intent)
    }

    /** Un enlace mandado con «Compartir» desde YouTube o desde el navegador. */
    private fun received(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND) return
        val text = i.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val id = YouTube.idIn(text)
        if (id == null) say("Vidrio solo recibe videos de YouTube.") else MusicState.share(id, YouTube.startIn(text))
    }

    override fun say(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    private fun tryStart(intent: Intent): Boolean = runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    override fun launch(app: AppInfo, from: Rect?) {
        val v = window.decorView
        // Sin saber dónde estaba el icono, sale del centro.
        val at = from ?: Rect(v.width * .4f, v.height * .45f, v.width * .6f, v.height * .55f)
        fun own(enter: Int) = ActivityOptions.makeCustomAnimation(this, enter, if (enter == 0) 0 else R.anim.home_away)
        val options = when (if (Motion.off) Play.None else Prefs.play(Moving.Open)) {
            Play.Reveal -> ActivityOptions.makeClipRevealAnimation(v, at.left.toInt(), at.top.toInt(), at.width.toInt(), at.height.toInt())
            Play.Slide -> own(R.anim.app_slide)
            Play.Zoom -> own(R.anim.app_zoom)
            Play.Fade -> own(R.anim.app_fade)
            Play.None -> own(0)
            else -> ActivityOptions.makeScaleUpAnimation(v, at.left.toInt(), at.top.toInt(), at.width.toInt(), at.height.toInt())
        }.toBundle()
        if (!Apps.launch(this, app, options)) say("No se pudo abrir ${app.label}.")
    }

    /** Abre el navegador predeterminado; una dirección como «ejemplo.com» se abre tal cual. */
    override fun web(query: String) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(webAddress(query)))
        // Sin fijar el navegador, la aplicación de Google podría quedarse con la búsqueda.
        val any = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
        val browser = packageManager.resolveActivity(any, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.takeIf { it != "android" }
        if (!tryStart(Intent(i).setPackage(browser)) && !tryStart(i)) say("Este celular no tiene navegador.")
    }

    override fun voice(onText: (String) -> Unit) {
        onVoice = onText
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Di qué quieres buscar en internet")
        runCatching { speech.launch(i) }.onFailure { say("Este celular no tiene búsqueda por voz.") }
    }

    private fun systemPanel() = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
        .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
        .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, MusicState.current?.pkg ?: packageName)

    override fun equalizers(apps: List<AppInfo>): List<EqChoice> {
        val words = Regex("ecualiz|equaliz|\\beq\\b|wavelet|dolby|viper|bass ?boost|sound ?(alive|assistant)|dirac|mi ?sound")
        val found = apps.filter { words.containsMatchIn(plain("${it.label} ${it.component.packageName}")) }.map { EqChoice(it.key, it.label) }
        val system = systemPanel().resolveActivity(packageManager) != null
        return (if (system) listOf(EqChoice(Prefs.EQ_SYSTEM, "Ecualizador del celular")) else emptyList()) + found
    }

    override fun equalizer() {
        val ok = if (Prefs.eq == Prefs.EQ_SYSTEM) runCatching { panel.launch(systemPanel()) }.isSuccess
        else ComponentName.unflattenFromString(Prefs.eq.substringBefore('#'))?.let { c ->
            tryStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(c))
        } == true
        if (!ok) { Prefs.saveEq(""); say("Ese ecualizador ya no está. Toca otra vez para elegir otro.") }
    }

    override fun musicAccess() {
        val c = ComponentName(this, MusicListenerService::class.java)
        val direct = Build.VERSION.SDK_INT >= 30 && tryStart(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, c.flattenToString()),
        )
        if (!direct) tryStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    override fun openPlayer() {
        if (MusicState.current != null) MusicState.openPlayer(this)
        else if (!tryStart(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))) say("Abre tu reproductor desde las aplicaciones.")
    }

    override fun pickWallpaper() = photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    private fun saveWallpaper(uri: Uri) {
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { Wallpaper.save(this@MainActivity, uri) }
            if (ok) Prefs.wallpaperChanged() else say("No se pudo leer esa foto.")
        }
    }

    /** Android solo entrega los atajos al launcher que está puesto como inicio. */
    override fun shortcuts(app: AppInfo): List<Quick> = runCatching {
        val la = getSystemService(LauncherApps::class.java)
        if (!la.hasShortcutHostPermission()) return emptyList()
        val q = LauncherApps.ShortcutQuery().setPackage(app.component.packageName).setActivity(app.component).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
        la.getShortcuts(q, Apps.userOf(this, app) ?: return emptyList()).orEmpty().filter { it.isEnabled }.sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank })).take(4).map { s ->
            Quick((s.shortLabel ?: s.longLabel ?: app.label).toString()) { runCatching { la.startShortcut(s, null, null) }.onFailure { say("No se pudo abrir ese atajo.") } }
        }
    }.getOrDefault(emptyList())

    override fun info(app: AppInfo) {
        if (app.profile != 0L) { runCatching { getSystemService(LauncherApps::class.java).startAppDetailsActivity(app.component, Apps.userOf(this, app)!!, null, null) }.onFailure { say("No se pudo abrir su información.") }; return }
        tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.component.packageName, null)))
    }
    /** Android pregunta antes de desinstalar. */
    override fun uninstall(app: AppInfo) { if (!tryStart(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null)).putExtra(Intent.EXTRA_USER, Apps.userOf(this, app)))) say("No se pudo desinstalar ${app.label}.") }
    override fun shelf(pack: String, app: AppInfo) =
        if (Themes.owns(pack)) Themes.open(pack)?.let { t -> IconShelf(t.names, t.find(app.component, app.label, app.system), t::piece, t::close) } else IconPack.browse(this, pack, app.component)
    private fun face(app: AppInfo, art: String) = Prefs.saveFace(app.key, (Prefs.faces[app.key] ?: Face()).copy(art = art))
    override fun setIcon(app: AppInfo, art: String) { Faces.forget(this, app.key); face(app, art) }
    override fun setIcon(app: AppInfo, d: android.graphics.drawable.Drawable) { Faces.keep(this, app.key, d)?.let { face(app, it) } ?: say("No se pudo usar ese icono.") }
    override fun pickIcon(app: AppInfo) { iconFor = app; iconPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    override fun packs() = IconPack.installed(this) + Themes.installed(this)
    override fun addTheme() { runCatching { themeIn.launch(arrayOf("*/*")) }.onFailure { say("Este celular no tiene administrador de archivos.") } }
    override fun removeTheme(id: String) { if (Prefs.pack == id) Prefs.savePack(""); Themes.remove(this, id) }
    override fun ownTheme(id: String) = Themes.mine(this, id)
    override fun findPacks() { if (!tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=icon%20pack&c=apps")))) web("icon pack android") }
    override fun widgetApps() = widgets.all()
    override fun widgetView(key: String) = widgets.view(Board.widgetId(key))
    override fun widgetName(key: String) = widgets.name(Board.widgetId(key))
    override fun sizeWidget(v: View, w: Dp, h: Dp) = widgets.size(v, w.value, h.value)
    /** Android pregunta una vez si este launcher puede poner widgets. */
    override fun addWidget(w: WidgetPick, onReady: (String) -> Unit) {
        newWidget = widgets.newId(); onWidget = onReady
        if (widgets.bind(newWidget, w.provider)) return setUpWidget()
        val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newWidget).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, w.provider)
        runCatching { widgetAsk.launch(ask) }.onFailure { dropWidget(); say("Este celular no deja poner widgets desde aquí.") }
    }
    private fun setUpWidget() {
        if (!widgets.mustSetUp(newWidget)) return widgetReady()
        runCatching { widgets.setUp(newWidget, SET_UP) }.onFailure { dropWidget(); say("No se pudo abrir la configuración de ese widget.") }
    }
    private fun widgetReady() { val id = newWidget; val done = onWidget; newWidget = 0; onWidget = null; if (id != 0) done?.invoke(Board.widget(id)) }
    private fun dropWidget() { if (newWidget != 0) widgets.forget(newWidget); newWidget = 0; onWidget = null }
    @Deprecated("La configuración de un widget solo se puede abrir así")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SET_UP) { if (resultCode == RESULT_OK) widgetReady() else dropWidget() }
    }
    private companion object { const val SET_UP = 41 }

    override var lockAllowed by mutableStateOf(true)
    override fun allowLock() { if (!tryStart(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null))) && !tryStart(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))) say("Este celular no muestra ese permiso.") }
    /** La pantalla de Android para confirmar quién es: ofrece la huella y, si no, la clave. Vidrio no ve ninguna de las dos. */
    override fun verify(then: () -> Unit) {
        @Suppress("DEPRECATION")
        val ask = getSystemService(android.app.KeyguardManager::class.java).createConfirmDeviceCredentialIntent("Aplicaciones ocultas", "Confirma que eres tú")
            ?: return say("Primero ponle una clave o huella al celular, en sus ajustes.")
        onVerified = then
        runCatching { keyAsk.launch(ask) }.onFailure { onVerified = null; say("Este celular no deja pedir la clave desde aquí.") }
    }
    override fun showLock(always: Boolean) { Lock.dim = always; Lock.show(this) }
    override fun pickLockPhoto() { lockPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    override fun pickLockPhotos() { lockPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    override fun ask(permission: String) { runCatching { this.permission.launch(permission) } }
    override fun saveBackup() { runCatching { backupOut.launch("vidrio-copia.json") }.onFailure { say("Este celular no tiene administrador de archivos.") } }
    override fun loadBackup() { runCatching { backupIn.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }.onFailure { say("Este celular no tiene administrador de archivos.") } }

    /** Android no ofrece una forma pública de bajar el panel; esta es la que usan los demás launchers. */
    @android.annotation.SuppressLint("WrongConstant")
    override fun notices() {
        runCatching { Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(getSystemService("statusbar")) }
            .onFailure { say("Este celular no deja abrir las notificaciones desde aquí.") }
    }

    private fun checkHome(): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }

    override fun makeHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                runCatching { role.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)) }.onSuccess { return }
            }
        }
        tryStart(Intent(Settings.ACTION_HOME_SETTINGS))
    }
}
