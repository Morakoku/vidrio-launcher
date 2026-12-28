package app.vidrio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.provider.Settings
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.vidrio.data.Prefs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Arranca la aplicación entera, con muchas aplicaciones instaladas y como queda después de actualizar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "es-w393dp-h873dp-440dpi")
class RealStartTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun install(n: Int) {
        val pm = shadowOf(context.packageManager)
        val names = listOf("com.android.dialer", "com.google.android.apps.messaging", "com.android.chrome", "com.transsion.camera", "com.google.android.calendar", "com.whatsapp", "com.instagram.android", "com.spotify.music")
        repeat(n) { i ->
            val p = names.getOrElse(i) { "com.prueba.app$it" }
            val info = PackageInfo().apply {
                packageName = p
                applicationInfo = ApplicationInfo().apply { packageName = p; name = "Aplicación $i"; nonLocalizedLabel = "Aplicación $i"; if (i < 5) flags = ApplicationInfo.FLAG_SYSTEM }
            }
            pm.installPackage(info)
            val c = ComponentName(p, "$p.Main")
            pm.addActivityIfNotPresent(c)
            pm.addIntentFilterForActivity(c, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
            val dot = context.getDrawable(R.drawable.u_play)!!
            val icon = when (i % 4) {
                0 -> AdaptiveIconDrawable(ColorDrawable(Color.RED), InsetDrawable(dot, .27f), InsetDrawable(dot, .27f))
                1 -> AdaptiveIconDrawable(ColorDrawable(Color.BLUE), InsetDrawable(dot, .27f))
                2 -> BitmapDrawable(context.resources, Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888))
                else -> AdaptiveIconDrawable(null, null)
            }
            pm.setApplicationIcon(p, icon); pm.addActivityIcon(c, icon)
        }
    }

    private fun walk() {
        Prefs.init(context); Prefs.saveAsked()
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            repeat(20) { Thread.sleep(80); rule.waitForIdle() }
            rule.onRoot().performTouchInput { swipeLeft() }; rule.waitForIdle()
            repeat(2) { rule.onRoot().performTouchInput { swipeRight() }; rule.waitForIdle() }
            rule.onRoot().performTouchInput { swipeLeft() }; rule.waitForIdle()
            s.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); s.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED); rule.waitForIdle()
            s.recreate(); rule.waitForIdle()
            rule.onNodeWithContentDescription("Buscar").performClick(); rule.waitForIdle()
        }
    }

    @Test fun primeraVez() { install(90); walk() }
    @Test fun casiSinAplicaciones() { install(2); walk() }
    @Test fun conPermisoDeNotificaciones() {
        install(40)
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", ComponentName(context, app.vidrio.music.MusicListenerService::class.java).flattenToString())
        walk()
    }
    @Test fun despuesDeActualizar() {
        install(40)
        context.getSharedPreferences("vidrio", 0).edit().putBoolean("liquid", true).putBoolean("names", true).putFloat("m_s", 1f).putInt("m_p", 1).putFloat("t_b", .4f)
            .putString("dock", "com.android.dialer/.Main|com.borrada/.Main|com.whatsapp/com.whatsapp.Main|x").putString("home", (0..7).joinToString("|") { "com.prueba.app${it + 10}/com.prueba.app${it + 10}.Main" }).commit()
        Prefs.init(context)
        walk()
    }
    @Test fun bitchord() { install(60); Prefs.saveSkin("bitchord"); walk(); Prefs.saveSkin("") }

    /** Algunos celulares entregan iconos guardados en la tarjeta gráfica, que no se dejan dibujar como los demás. */
    @Test fun iconoEnLaTarjetaGrafica() {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }.copy(Bitmap.Config.HARDWARE, false)
        draws(BitmapDrawable(context.resources, b))
        draws(AdaptiveIconDrawable(ColorDrawable(Color.RED), BitmapDrawable(context.resources, b)))
    }

    /** La misma aplicación dos veces en la lista del sistema, como con las aplicaciones duales. */
    @Test fun aplicacionRepetida() {
        install(20)
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val one = context.packageManager.queryIntentActivities(q, 0)
        @Suppress("DEPRECATION") shadowOf(context.packageManager).setResolveInfosForIntent(q, one + one.take(3))
        org.junit.Assert.assertTrue(context.packageManager.queryIntentActivities(q, 0).let { l -> l.size > l.distinctBy { it.activityInfo.packageName }.size })
        walk()
    }

    private fun draws(d: android.graphics.drawable.Drawable) = org.junit.Assert.assertNotNull(app.vidrio.data.Apps.full(d, 144))

    @Test fun alCerrarseMuestraElError() {
        app.vidrio.data.Crash.write(context, "9.9", IllegalStateException("fallo de prueba"))
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            s.onActivity { a ->
                val seen = ArrayList<android.view.View>()
                a.window.decorView.findViewsWithText(seen, "fallo de prueba", android.view.View.FIND_VIEWS_WITH_TEXT)
                org.junit.Assert.assertEquals(1, seen.size)
                val again = ArrayList<android.view.View>().also { a.window.decorView.findViewsWithText(it, "Abrir otra vez", android.view.View.FIND_VIEWS_WITH_TEXT) }
                again.single().performClick()
            }
            rule.waitForIdle()
            org.junit.Assert.assertNull(app.vidrio.data.Crash.last(context))
        }
    }

    @Test fun ajustesDanados() {
        context.getSharedPreferences("vidrio", 0).edit().putInt("skin", 3).putString("g_c", "x").commit()
        VidrioApp::class.java.getMethod("onCreate").invoke(context)
        org.junit.Assert.assertEquals("", Prefs.skin)
    }

    /** Sale al apagar la pantalla solo si está encendida, no en una llamada, y se va al desbloquear con la huella. */
    @Test fun bloqueoDeVerdad() {
        val app = shadowOf(context as android.app.Application)
        val audio = context.getSystemService(android.media.AudioManager::class.java)
        fun off(): Intent? { context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF)); shadowOf(android.os.Looper.getMainLooper()).idle(); return app.nextStartedActivity }
        Prefs.saveLockScreen(false); org.junit.Assert.assertNull(off())
        Prefs.saveLockScreen(true); audio.mode = android.media.AudioManager.MODE_IN_CALL; org.junit.Assert.assertNull(off())
        audio.mode = android.media.AudioManager.MODE_NORMAL
        org.junit.Assert.assertEquals("app.vidrio.LockActivity", off()?.component?.className)
        ActivityScenario.launch(LockActivity::class.java).use { s ->
            var now: LockActivity? = null; s.onActivity { now = it }; rule.waitForIdle(); org.junit.Assert.assertFalse(now!!.isFinishing)
            context.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT)); shadowOf(android.os.Looper.getMainLooper()).idle()
            org.junit.Assert.assertTrue("sigue abierta", now!!.isFinishing)
        }
        // Atrás también sale cuando no hay clave.
        ActivityScenario.launch(LockActivity::class.java).use { s ->
            var now: LockActivity? = null
            s.onActivity { now = it; it.onBackPressedDispatcher.onBackPressed() }; shadowOf(android.os.Looper.getMainLooper()).idle()
            org.junit.Assert.assertTrue("sigue abierta", now!!.isFinishing)
        }
        Prefs.saveLockScreen(false)
    }
}
