package app.vidrio

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.vidrio.data.Crash

/** Pantalla de emergencia, hecha con piezas básicas de Android para que funcione aunque falle el resto. */
fun Activity.crashView(error: String): View {
    val pad = (20 * resources.displayMetrics.density).toInt()
    fun text(t: String, size: Float) = TextView(this).apply { text = t; textSize = size; setTextColor(Color.WHITE); setPadding(0, 0, 0, pad / 2) }
    fun button(t: String, run: () -> Unit) = Button(this).apply { text = t; isAllCaps = false; setOnClickListener { run() } }
    val list = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(pad, pad * 3, pad, pad * 3)
        addView(text("Vidrio se cerró por un error", 24f))
        addView(text("Comparte el error para poder corregirlo. Solo se envía si tú lo compartes.", 16f))
        addView(button("Abrir otra vez") { Crash.clear(this@crashView); recreate() })
        addView(button("Compartir el error") {
            runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, error), "Compartir el error")) }
        })
        addView(button("Copiar el error") { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Error de Vidrio", error)) })
        addView(button("Borrar mi configuración y abrir") { getSharedPreferences("vidrio", 0).edit().clear().commit(); app.vidrio.data.Prefs.init(applicationContext); Crash.clear(this@crashView); recreate() })
        addView(button("Volver a mi launcher de antes") { runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } })
        addView(text(error, 11f).apply { setPadding(0, pad, 0, 0); setTextIsSelectable(true) })
    }
    return ScrollView(this).apply { setBackgroundColor(Color.BLACK); addView(list) }
}
