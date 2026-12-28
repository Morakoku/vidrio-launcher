package app.vidrio.ui

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.PowerManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import app.vidrio.Lock
import app.vidrio.MainActivity
import app.vidrio.R
import app.vidrio.data.Prefs
import app.vidrio.music.MusicState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/** El video de YouTube en una ventana pequeña sobre las demás aplicaciones, si la persona lo pidió en los ajustes. */
internal object TubeOut {
    private var app: Context? = null
    private var player: TubePlayer? = null
    private var box: FrameLayout? = null
    private var scope: CoroutineScope? = null
    /** Dónde la dejaron la última vez, en píxeles; negativo si nunca la han movido. */
    private var lastX = -1
    private var lastY = -1
    val showing get() = box != null
    val visible get() = box?.visibility == View.VISIBLE

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            // Con el celular bloqueado no se ve ni suena; al desbloquear reaparece en pausa.
            if (i.action == Intent.ACTION_SCREEN_OFF) { player?.pause(); box?.visibility = View.GONE }
            else if (i.action == Intent.ACTION_USER_PRESENT || !c.getSystemService(KeyguardManager::class.java).isKeyguardLocked) box?.visibility = View.VISIBLE
        }
    }

    /** Se sale del launcher: el video pasa a su ventana o se pausa. */
    fun leave(c: Context, recreating: Boolean) {
        val t = TubeSpot.player ?: return
        if (box != null || !t.playing) return
        val ok = !recreating && Prefs.tubeOut && Lock.allowed(c) && c.getSystemService(PowerManager::class.java).isInteractive && !c.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!ok || !show(c.applicationContext, t)) t.pause()
    }

    /** De vuelta en el launcher: el video regresa a su sitio sin cortarse. */
    fun back() {
        val b = box ?: return
        val t = player
        runCatching { app!!.getSystemService(WindowManager::class.java).removeViewImmediate(b) }
        runCatching { app!!.unregisterReceiver(screen) }
        scope?.cancel(); scope = null
        box = null; player = null
        t?.home()
        MusicState.stop()
    }

    /** El video se acabó de quitar: su ventana también. */
    fun drop(t: TubePlayer) { if (player === t) back() }

    @SuppressLint("ClickableViewAccessibility")
    private fun show(c: Context, t: TubePlayer): Boolean {
        val wm = c.getSystemService(WindowManager::class.java)
        val dm = c.resources.displayMetrics
        fun dp(v: Int) = (v * dm.density).toInt()
        val w = dp(208).coerceAtMost((dm.widthPixels * .6f).toInt()); val h = w * 9 / 16
        val at = WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; title = "Video de Vidrio" }
        fun place(nx: Int, ny: Int) { at.x = nx.coerceIn(0, (dm.widthPixels - w).coerceAtLeast(0)); at.y = ny.coerceIn(0, (dm.heightPixels - h).coerceAtLeast(0)) }
        if (lastX < 0) place(dm.widthPixels - w - dp(10), dp(48)) else place(lastX, lastY)

        val b = FrameLayout(c).apply {
            setBackgroundColor(Color.BLACK)
            outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, 16 * dm.density) }
            clipToOutline = true
        }
        // Encima del video, para que arrastrar y tocar sean de la ventana y no de la página.
        val slop = ViewConfiguration.get(c).scaledTouchSlop
        val cover = View(c).apply {
            contentDescription = "Video. Toca para volver a Vidrio"
            setOnClickListener {
                MusicState.openHere()
                runCatching { c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            var fx = 0f; var fy = 0f; var sx = 0; var sy = 0; var moved = false
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { fx = e.rawX; fy = e.rawY; sx = at.x; sy = at.y; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        if (abs(e.rawX - fx) > slop || abs(e.rawY - fy) > slop) moved = true
                        if (moved) { place(sx + (e.rawX - fx).toInt(), sy + (e.rawY - fy).toInt()); runCatching { wm.updateViewLayout(b, at) } }
                    }
                    MotionEvent.ACTION_UP -> if (moved) { lastX = at.x; lastY = at.y } else v.performClick()
                }
                true
            }
        }
        fun button(icon: Int, name: String, side: Int, onClick: () -> Unit) = ImageView(c).apply {
            setImageResource(icon); contentDescription = name
            val out = dp(7); val inner = dp(15)
            background = InsetDrawable(GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x99000000.toInt()) }, out)
            setPadding(inner, inner, inner, inner)
            setOnClickListener { onClick() }
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), side)
        }
        val play = button(R.drawable.u_pause, "Pausar el video", Gravity.BOTTOM or Gravity.START) { if (t.playing) t.pause() else t.play() }
        val close = button(R.drawable.u_close, "Cerrar el video", Gravity.TOP or Gravity.END) { t.pause(); TubeSpot.mini = false; back() }

        t.move(b)
        b.addView(cover, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)); b.addView(play); b.addView(close)
        if (runCatching { wm.addView(b, at) }.isFailure) { t.home(); return false }
        app = c; player = t; box = b
        // La música se sigue escuchando desde aquí para no perder de qué video se trata.
        MusicState.hold()
        ContextCompat.registerReceiver(c, screen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) }, ContextCompat.RECEIVER_EXPORTED)
        scope = MainScope().also { s -> s.launch { snapshotFlow { t.playing }.collect { on ->
            play.setImageResource(if (on) R.drawable.u_pause else R.drawable.u_play); play.contentDescription = if (on) "Pausar el video" else "Seguir el video"
        } } }
        return true
    }
}
