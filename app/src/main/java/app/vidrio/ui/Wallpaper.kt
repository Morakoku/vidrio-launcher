package app.vidrio.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.vidrio.R
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** El fondo nítido y el muy borroso, que da el esmerilado a la barra, los menús y el cajón. */
class Walls(val sharp: Bitmap, val soft: Bitmap)

object Wallpaper {
    /** Margen a cada lado para que el fondo se corra al cambiar de página. */
    const val MARGIN_DP = 26f

    const val HOME = "fondo"
    const val LOCK = "bloqueo"
    private fun file(context: Context, name: String) = File(context.filesDir, "$name.img")

    /** Sube cada vez que se apaga la pantalla: así cambia la foto del bloqueo. */
    var turn by androidx.compose.runtime.mutableIntStateOf(0)
    fun several(i: Int) = "$LOCK-$i"
    fun has(context: Context, name: String) = file(context, name).exists()
    /** Guarda las fotos que se van a turnar; devuelve cuántas se pudieron leer. */
    fun saveSeveral(context: Context, all: List<Uri>): Int {
        var n = 0; all.forEach { if (save(context, it, several(n))) n++ }
        // Las que sobran de la vez anterior no se quedan guardadas.
        if (n > 0) for (i in n until app.vidrio.data.LockLook.MOST) file(context, several(i)).delete()
        return n
    }

    /** Copia la foto elegida, reducida al tamaño que hace falta. */
    fun save(context: Context, uri: Uri, name: String = HOME): Boolean = runCatching {
        val dm = context.resources.displayMetrics
        val limit = max(dm.widthPixels, dm.heightPixels)
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val k = limit * 1.2f / max(info.size.width, info.size.height)
            if (k < 1f) d.setTargetSize((info.size.width * k).roundToInt().coerceAtLeast(1), (info.size.height * k).roundToInt().coerceAtLeast(1))
        }
        val tmp = File(context.filesDir, "$name.tmp")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 93, it) }
        tmp.renameTo(file(context, name))
    }.getOrDefault(false)

    /** Una foto en pequeño, para un icono. */
    fun small(context: Context, uri: Uri): Bitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val k = 432f / minOf(info.size.width, info.size.height)
            if (k < 1f) d.setTargetSize((info.size.width * k).roundToInt().coerceAtLeast(1), (info.size.height * k).roundToInt().coerceAtLeast(1))
        }
    }.getOrNull()

    fun load(context: Context, w: Int, h: Int, density: Float, melts: Boolean, name: String = HOME, photo: Bitmap? = null, gray: Boolean = false, veil: Float = 0f): Walls {
        val full = w + (2 * MARGIN_DP * density).roundToInt()
        val mine = photo ?: file(context, name).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        val out = if (mine != null && !melts) cover(mine, full, h) else melted(mine ?: BitmapFactory.decodeResource(context.resources, R.drawable.fondo, BitmapFactory.Options().apply { inScaled = false }), full, h)
        // Sin color o más oscura, según el estilo. Va en la foto misma: así lo esmerilado queda igual.
        if (gray || veil > 0f) Canvas(out).drawBitmap(out.copy(Bitmap.Config.ARGB_8888, false), 0f, 0f, Paint().apply {
            val k = 1f - veil
            colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(if (gray) 0f else 1f); postConcat(android.graphics.ColorMatrix().apply { setScale(k, k, k, 1f) }) })
        })
        return Walls(out, blur(shrink(out, (full / density / 5).roundToInt()), 5, 3))
    }

    /** La foto elegida, a pantalla completa. */
    private fun cover(photo: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val k = max(w / photo.width.toFloat(), h / photo.height.toFloat())
        Canvas(out).drawBitmap(photo, Matrix().apply { setScale(k, k); postTranslate((w - photo.width * k) / 2f, (h - photo.height * k) / 2f) }, Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
        return out
    }

    /** La foto arriba y, hacia abajo, sus propios colores derretidos. */
    private fun melted(src: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        c.drawBitmap(melt(src), null, android.graphics.Rect(0, 0, w, h), smooth)

        val artH = h * 0.64f
        val boxH = artH * 1.2f
        val k = max(w / src.width.toFloat(), boxH / src.height)
        val save = c.saveLayer(0f, 0f, w.toFloat(), artH, null)
        val m = Matrix().apply {
            setScale(k, k)
            // Una foto vertical se centra; una cuadrada se sube para que el reloj no tape el centro.
            val up = if (src.height > src.width * 1.3f) 0f else -w * 0.26f
            postTranslate((w - src.width * k) / 2f, (up + (boxH - src.height * k) / 2f).coerceAtMost(0f))
        }
        c.drawBitmap(src, m, smooth)
        val mask = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, artH, intArrayOf(black(1f), black(1f), black(.816f), black(.376f), 0), floatArrayOf(0f, .58f, .70f, .84f, 1f), Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        c.drawRect(0f, 0f, w.toFloat(), artH, mask)
        c.restoreToCount(save)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint(Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(black(.42f), 0, 0, black(.28f), black(.42f)), floatArrayOf(0f, .17f, .46f, .72f, 1f), Shader.TileMode.CLAMP)
        })

        return out
    }

    /** Colores de una imagen, muy difuminados y reflejados hacia abajo. */
    fun melt(src: Bitmap): Bitmap {
        val n = 6
        val px = IntArray(n * n)
        average(src, n).getPixels(px, 0, n, 0, 0, n, n)
        val w = 96; val h = 208; val fold = 124
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val v = if (y < fold) y / fold.toFloat() else 1f - (y - fold) / (fold * 0.86f)
            for (x in 0 until w) {
                val u = x / (w - 1f)
                out[y * w + x] = sample(px, n, if (y < fold) u else 1f - u, v)
            }
        }
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        b.setPixels(out, 0, w, 0, 0, w, h)
        return blur(b, 9, 3)
    }

    /** Capa que se pone sobre la carátula o el video: colores derretidos abajo y sombra para leer el texto. */
    fun veil(src: Bitmap, video: Boolean): Bitmap {
        val base = melt(src)
        val w = base.width; val h = base.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(base, 0f, 0f, null)
        val s = if (video) floatArrayOf(.42f, .62f, .76f, .92f) else floatArrayOf(.40f, .52f, .61f, .695f)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0, black(.376f), black(.753f), black(1f)), s, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        })
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(black(.42f), 0, 0, black(.38f), black(.52f)), floatArrayOf(0f, .17f, .44f, .66f, 1f), Shader.TileMode.CLAMP)
        })
        return out
    }

    private fun black(a: Float) = (a * 255).roundToInt() shl 24

    private fun average(src: Bitmap, n: Int): Bitmap = shrink(src, n, n)

    /** Reduce a la mitad varias veces: así cada color sale del promedio y no de un punto suelto. */
    private fun shrink(src: Bitmap, w: Int, h: Int = max(1, (src.height * (w / src.width.toFloat())).roundToInt())): Bitmap {
        var b = src
        while (b.width / 2 > w && b.height / 2 > h) b = Bitmap.createScaledBitmap(b, b.width / 2, b.height / 2, true)
        val r = Bitmap.createScaledBitmap(b, w, h, true)
        return if (r === src || !r.isMutable) r.copy(Bitmap.Config.ARGB_8888, true) else r
    }

    private fun sample(px: IntArray, n: Int, u: Float, v: Float): Int {
        val x = u.coerceIn(0f, 1f) * (n - 1); val y = v.coerceIn(0f, 1f) * (n - 1)
        val x0 = x.toInt().coerceAtMost(n - 2); val y0 = y.toInt().coerceAtMost(n - 2)
        val fx = x - x0; val fy = y - y0
        val a = px[y0 * n + x0]; val b = px[y0 * n + x0 + 1]; val c = px[(y0 + 1) * n + x0]; val d = px[(y0 + 1) * n + x0 + 1]
        fun ch(s: Int): Int {
            val t = ((a shr s) and 255) * (1 - fx) + ((b shr s) and 255) * fx
            val m = ((c shr s) and 255) * (1 - fx) + ((d shr s) and 255) * fx
            return (t * (1 - fy) + m * fy).roundToInt()
        }
        val r = ch(16); val g = ch(8); val l = ch(0)
        val y1 = .3f * r + .59f * g + .11f * l
        fun sat(q: Int) = (y1 + (q - y1) * 1.25f).roundToInt().coerceIn(0, 255)
        return (255 shl 24) or (sat(r) shl 16) or (sat(g) shl 8) or sat(l)
    }

    private fun blur(bmp: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = bmp.width; val h = bmp.height
        val a = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        val b = IntArray(w * h)
        repeat(passes) {
            pass(a, b, w, h, radius, horizontal = true)
            pass(b, a, w, h, radius, horizontal = false)
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.setPixels(a, 0, w, 0, 0, w, h) }
    }

    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val len = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val div = 2 * r + 1
        for (line in 0 until lines) {
            val base = if (horizontal) line * w else line
            val step = if (horizontal) 1 else w
            var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val p = src[base + i.coerceIn(0, len - 1) * step]
                sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
            }
            for (i in 0 until len) {
                dst[base + i * step] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = src[base + (i + r + 1).coerceAtMost(len - 1) * step]
                val rem = src[base + (i - r).coerceAtLeast(0) * step]
                sr += ((add shr 16) and 0xFF) - ((rem shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((rem shr 8) and 0xFF)
                sb += (add and 0xFF) - (rem and 0xFF)
            }
        }
    }
}
