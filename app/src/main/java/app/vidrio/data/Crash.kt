package app.vidrio.data

import android.content.Context
import android.os.Build
import java.io.File

/** Si el launcher se cierra, guarda el error en el celular para mostrarlo al volver. No se envía a ninguna parte. */
object Crash {
    private fun file(context: Context) = File(context.filesDir, "cierre.txt")

    fun watch(context: Context, version: String) {
        val app = context.applicationContext ?: context
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { write(app, version, e) }
            before?.uncaughtException(t, e)
        }
    }

    fun write(context: Context, version: String, e: Throwable) =
        file(context).writeText("Vidrio $version · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})\n\n" + e.stackTraceToString().take(12_000))

    fun last(context: Context): String? = runCatching { file(context).takeIf { it.exists() }?.readText() }.getOrNull()
    fun clear(context: Context) { file(context).delete() }
}
