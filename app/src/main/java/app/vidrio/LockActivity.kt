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
import app.vidrio.data.Apps
import app.vidrio.data.Prefs
import app.vidrio.music.MusicState
import app.vidrio.ui.LockActions
import app.vidrio.ui.LockScreen
import app.vidrio.ui.Motion
import app.vidrio.ui.Scene

/** Pone la pantalla de bloqueo al apagarse la pantalla, para que ya esté lista al encenderla. */
object Lock {
    /** Android deja que una aplicación aparezca sola únicamente con este permiso. */
    fun allowed(context: Context) = Settings.canDrawOverlays(context)

    fun watch(context: Context) {
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { if (Prefs.lockScreen && !talking(c)) show(c) }
        }, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_EXPORTED)
    }

    /** En una llamada la pantalla se apaga al acercar el celular a la cara: ahí no debe salir. */
    private fun talking(c: Context) = c.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL

    fun show(c: Context) { runCatching { c.startActivity(Intent(c, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)) } }
}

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
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        ContextCompat.registerReceiver(this, opened, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_EXPORTED)
        light = runCatching { cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull()
        if (light != null) { torch = false; cameras.registerTorchCallback(torchWatch, Handler(Looper.getMainLooper())) }
        // Atrás hace lo mismo que deslizar: nunca deja a nadie encerrado aquí.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = unlock() })
        setContent {
            var apps by remember { mutableStateOf(Apps.latest) }
            LaunchedEffect(Unit) { if (apps.isEmpty()) { apps = Apps.load(this@LockActivity, Prefs.pack); Apps.latest = apps } }
            LockScreen(scene, apps, active, back, torch, remember { LockActions(::unlock, ::camera, ::toggleTorch, ::unlock) })
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); back++ }
    override fun onStart() {
        super.onStart(); MusicState.start(this)
        Motion.reduced = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    override fun onResume() { super.onResume(); active = true }
    override fun onPause() { active = false; super.onPause() }
    override fun onStop() { MusicState.stop(); super.onStop() }
    override fun onDestroy() { unregisterReceiver(opened); if (light != null) cameras.unregisterTorchCallback(torchWatch); super.onDestroy() }

    private fun leave() { if (!isFinishing) finishAndRemoveTask() }

    /** Si hay clave, la pide Android; al acertar se cierra esta pantalla. */
    private fun unlock() {
        if (!guard.isKeyguardLocked) return leave()
        guard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = leave()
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
