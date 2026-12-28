package app.vidrio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.io.File
import java.text.Collator

/** El nombre y el icono que la persona le puso a una aplicación. [art] vacío: el de siempre; [ORIGINAL]: el de la propia aplicación; si no, una imagen guardada. */
data class Face(val name: String = "", val art: String = "") {
    companion object {
        const val ORIGINAL = "original"
        const val PHOTO = "foto"
        const val PACK = "paquete"

        fun read(text: String): Map<String, Face> = runCatching {
            val a = JSONArray(text)
            (0 until a.length()).map { a.getJSONObject(it) }.associate { o -> o.getString("k") to Face(o.optString("n"), o.optString("i")) }
        }.getOrDefault(emptyMap())

        fun write(all: Map<String, Face>): String = JSONArray(all.map { (k, f) -> JSONObject().put("k", k).put("n", f.name).put("i", f.art) }).toString()
    }
}

/** Los dibujos de un paquete, para elegir uno a mano. [own] es el que trae para esa aplicación. */
class IconShelf(val names: List<String>, val own: String?, val draw: (String) -> Drawable?, private val end: () -> Unit = {}) : Closeable {
    override fun close() = end()
}

/** Los iconos elegidos a mano se guardan como imagen: siguen aunque se desinstale el paquete o se borre la foto. */
object Faces {
    private const val PX = 216
    private val ready = HashMap<String, Glyph>()

    private fun file(context: Context, key: String) = File(File(context.filesDir, "caras").apply { mkdirs() }, key.replace(Regex("[^\\w.]"), "_").takeLast(180) + ".png")

    /** Guarda la imagen y devuelve cómo anotarla; nulo si no se pudo. */
    fun keep(context: Context, key: String, image: Bitmap, kind: String): String? = runCatching {
        // Una foto se recorta al centro para que no se estire.
        val s = minOf(image.width, image.height); val x = (image.width - s) / 2; val y = (image.height - s) / 2
        val out = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(image, Rect(x, y, x + s, y + s), Rect(0, 0, PX, PX), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        file(context, key).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        "$kind ${System.currentTimeMillis()}"
    }.getOrNull()

    fun keep(context: Context, key: String, d: Drawable): String? = runCatching { d.toBitmap(PX, PX) }.getOrNull()?.let { keep(context, key, it, Face.PACK) }
    fun forget(context: Context, key: String) { file(context, key).delete() }

    /** Las aplicaciones con el nombre y el icono que les pusieron, otra vez en orden. */
    suspend fun dress(context: Context, apps: List<AppInfo>): List<AppInfo> {
        val faces = Prefs.faces
        if (faces.isEmpty()) return apps
        return withContext(Dispatchers.Default) {
            val order = Collator.getInstance()
            apps.map { a -> faces[a.key]?.let { f -> a.copy(label = f.name.ifEmpty { a.label }, glyph = glyph(context, a, f) ?: a.glyph) } ?: a }.sortedWith { a, b -> order.compare(a.label, b.label) }
        }
    }

    private fun glyph(context: Context, a: AppInfo, f: Face): Glyph? {
        if (f.art.isEmpty()) return null
        val id = a.key + " " + f.art
        synchronized(ready) { ready[id] }?.let { return it }
        val made = runCatching {
            if (f.art == Face.ORIGINAL) Apps.original(context, a)
            else BitmapFactory.decodeFile(file(context, a.key).path)?.asImageBitmap()?.let { if (f.art.startsWith(Face.PHOTO)) Glyph.Full(CLEAR, it, android.graphics.Color.DKGRAY) else Glyph.Art(it) }
        }.getOrNull() ?: return null
        synchronized(ready) { ready[id] = made }
        return made
    }
    private val CLEAR = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
}
