package app.vidrio

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import android.view.WindowManager
import app.vidrio.data.Always
import app.vidrio.data.LockAsk
import kotlinx.coroutines.delay
import app.vidrio.data.Apps
import app.vidrio.data.Faces
import app.vidrio.data.Prefs
import app.vidrio.music.MusicState
import app.vidrio.ui.LockActions
import app.vidrio.ui.LockScreen
import app.vidrio.ui.Motion
import app.vidrio.ui.Scene
import app.vidrio.ui.Wallpaper

/** Pone la pantalla de bloqueo al apagarse la pantalla, para que ya esté lista al encenderla. */
object Lock {
    /** Android deja que una aplicación aparezca sola únicamente con este permiso. */
    fun allowed(context: Context) = Settings.canDrawOverlays(context)

    fun watch(context: Context) {
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.action == Intent.ACTION_SCREEN_OFF) { if (Prefs.lockScreen && !talking(c)) off(c) }
                // Si no se pudo dejar encendida y la persona la prende después, lo que quiere ver es el bloqueo.
                else if (dim && SystemClock.elapsedRealtime() - dimAt > 3000) dim = false
            }
        }, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) }, ContextCompat.RECEIVER_EXPORTED)
    }

    /** Se ve la hora con la pantalla siempre encendida. */
    var dim by mutableStateOf(false)
    /** Ya cumplió su tiempo: la próxima vez que Android apague la pantalla, queda apagada. */
    var spent = false
    /** Algo tapa el sensor: está en el bolsillo o boca abajo. */
    var near = false
    private var dimAt = 0L
    private val later = Handler(Looper.getMainLooper())

    private fun off(c: Context) {
        later.removeCallbacksAndMessages(null)
        val always = dim; val done = spent || near
        dim = false; spent = false
        Wallpaper.turn++
        // Con la hora a la vista, el botón de encender lleva a la pantalla de bloqueo.
        if (always && !done) return show(c, wake = true)
        show(c)
        if (!done && canStay(c)) stay(c, 0)
    }

    /** Pone la hora cuando Android ya cerró el celular: encender la pantalla antes le quitaría el bloqueo. */
    private fun stay(c: Context, tries: Int) {
        val guard = c.getSystemService(KeyguardManager::class.java)
        val power = c.getSystemService(PowerManager::class.java)
        if (!guard.isDeviceSecure || guard.isKeyguardLocked) { dim = true; dimAt = SystemClock.elapsedRealtime(); return show(c, wake = true) }
        if (tries == 3) return
        runCatching { power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vidrio:hora").acquire(5000) }
        later.postDelayed({ if (!power.isInteractive) stay(c, tries + 1) }, if (tries == 0) 800L else 3500L)
    }

    private fun battery(c: Context) = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    fun plugged(c: Context) = (battery(c)?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    /** Si la hora se puede quedar a la vista ahora. */
    fun canStay(c: Context): Boolean {
        val cable = plugged(c)
        val b = battery(c)
        val low = b != null && b.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) * 100 < 15 * b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return when (Prefs.lock.always) { Always.Off -> false; Always.Charging -> cable; else -> cable || !low }
    }

    /** En una llamada la pantalla se apaga al acercar el celular a la cara: ahí no debe salir. */
    private fun talking(c: Context) = c.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL

    fun show(c: Context, wake: Boolean = false) { runCatching { c.startActivity(Intent(c, LockActivity::class.java).putExtra(WAKE, wake).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)) } }
}

private const val WAKE = "encender"

class LockActivity : ComponentActivity() {
    private val scene = Scene()
    private var active by mutableStateOf(false)
    private var back by mutableIntStateOf(0)
    private var torch by mutableStateOf<Boolean?>(null)
    private val guard by lazy { getSystemService(KeyguardManager::class.java) }
    private val cameras by lazy { getSystemService(CameraManager::class.java) }
    private var light: String? = null

    /** Con la huella, Android abre el celular por su cuenta y avisa así. */
    private val opened = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = leave() }
    private val torchWatch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, on: Boolean) { if (id == light) torch = on }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTurnScreenOn(intent.getBooleanExtra(WAKE, false))
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        ContextCompat.registerReceiver(this, opened, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_EXPORTED)
        light = runCatching { cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull()
        if (light != null) { torch = false; cameras.registerTorchCallback(torchWatch, Handler(Looper.getMainLooper())) }
        // Atrás hace lo mismo que deslizar: nunca deja a nadie encerrado aquí.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = unlock() })
        setContent {
            var apps by remember { mutableStateOf(Apps.latest) }
            LaunchedEffect(Unit) { if (apps.isEmpty()) { apps = Faces.dress(this@LockActivity, Apps.load(this@LockActivity, Prefs.pack)); Apps.latest = apps } }
            LaunchedEffect(Lock.dim) { dress(Lock.dim) }
            LaunchedEffect(Lock.dim, active, secure) {
                if (Lock.dim || !active || !secure || asked || Prefs.lock.ask != LockAsk.Wake) return@LaunchedEffect
                delay(350)
                if (getSystemService(PowerManager::class.java).isInteractive) { asked = true; unlock() }
            }
            LaunchedEffect(Lock.dim, active) { if (Lock.dim && active) try { watchDim() } finally { proximity(false) } }
            LockScreen(scene, apps, active, back, torch, remember { LockActions({ unlock() }, ::camera, ::toggleTorch, { unlock() }, { a -> unlock { Apps.launch(this, a, null) } }, { Lock.dim = false; Lock.spent = false }, { then -> unlock(then) }) }, secure = secure, dim = Lock.dim)
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setTurnScreenOn(intent.getBooleanExtra(WAKE, false)); asked = false; back++ }

    private var secure by mutableStateOf(false)
    /** En este encendido ya se pidió la huella; si la persona la canceló, no se insiste. */
    private var asked = false

    /** Con la hora a la vista: brillo mínimo, la velocidad más baja de la pantalla y sin barras. */
    private fun dress(on: Boolean) {
        val d = ContextCompat.getDisplayOrDefault(this); val now = d.mode
        val slow = d.supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }.minByOrNull { it.refreshRate }
        window.attributes = window.attributes.apply {
            screenBrightness = if (on) .02f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            preferredDisplayModeId = if (on) slow?.modeId ?: 0 else 0
        }
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).run { if (on) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars()) }
    }

    private var cover: PowerManager.WakeLock? = null
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private var nearSince = 0L
    private val hand = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val n = e.values[0] < minOf(5f, e.sensor.maximumRange)
            if (n && !Lock.near) nearSince = SystemClock.elapsedRealtime()
            Lock.near = n
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
    }

    /** En el bolsillo Android apaga la pantalla y no recibe toques, como en una llamada. */
    private fun proximity(on: Boolean) {
        val power = getSystemService(PowerManager::class.java)
        if (on) {
            sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let { sensors.registerListener(hand, it, SensorManager.SENSOR_DELAY_NORMAL) }
            if (cover == null && power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) cover = runCatching { power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "vidrio:bolsillo").apply { acquire() } }.getOrNull()
        } else {
            sensors.unregisterListener(hand)
            cover?.let { if (it.isHeld) runCatching { it.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY) } }; cover = null
        }
    }

    /** Hasta que se acabe el tiempo, se quede sin carga, se desconecte o pase un rato tapado. Después Android la apaga como siempre. */
    private suspend fun watchDim() {
        proximity(true)
        val from = SystemClock.elapsedRealtime()
        // Al mirar cómo queda desde los ajustes no importa el modo elegido.
        val preview = !Lock.canStay(this)
        while (true) {
            delay(5000)
            val now = SystemClock.elapsedRealtime()
            val time = (preview || Prefs.lock.always == Always.Ten) && now - from > 600_000
            if (time || !preview && !Lock.canStay(this) || Lock.near && now - nearSince > 15_000) break
        }
        Lock.spent = true
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    override fun onStart() {
        super.onStart(); MusicState.start(this)
        Motion.reduced = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    override fun onResume() {
        super.onResume(); active = true
        secure = guard.isKeyguardLocked && guard.isKeyguardSecure
    }
    override fun onPause() { active = false; super.onPause() }
    override fun onStop() { proximity(false); Lock.near = false; MusicState.stop(); super.onStop() }
    override fun onDestroy() { unregisterReceiver(opened); if (light != null) cameras.unregisterTorchCallback(torchWatch); super.onDestroy() }

    private fun leave() { Lock.dim = false; Lock.spent = false; if (!isFinishing) finishAndRemoveTask() }

    /** Si hay clave, la pide Android; al acertar se cierra esta pantalla. */
    private fun unlock(then: () -> Unit = {}) {
        if (!guard.isKeyguardLocked) { then(); return leave() }
        guard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { then(); leave() }
            override fun onDismissCancelled() { back++ }
            override fun onDismissError() { back++ }
        })
    }

    /** Con clave se abre la cámara segura de Android, que no deja ver las fotos guardadas. */
    private fun camera() {
        val secure = guard.isKeyguardLocked && guard.isKeyguardSecure
        val i = Intent(if (secure) MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        val ok = runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (!ok || !secure) unlock()
    }

    private fun toggleTorch() { light?.let { id -> runCatching { cameras.setTorchMode(id, torch != true) } } }
}
