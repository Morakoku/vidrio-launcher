package app.vidrio.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Temas de Infinix, Tecno e itel (.xth, .zth o el zip de sus iconos). Por dentro son un zip con una carpeta «icons»:
 * «com_whatsapp.webp» o «com.whatsapp.webp», o en dos capas terminadas en «_bg» y «_top».
 */
object Themes {
    private const val MARK = "tema:"
    private const val MOST = 400L * 1024 * 1024
    val brand: Boolean get() = Build.MANUFACTURER.lowercase().let { m -> listOf("infinix", "tecno", "itel", "transsion").any { it in m } }

    fun owns(id: String) = id.startsWith(MARK)
    private fun home(context: Context) = File(context.filesDir, "temas")
    fun mine(context: Context, id: String) = owns(id) && File(id.removePrefix(MARK)).parentFile == home(context)

    /** Los abiertos a mano y los que el celular deje leer. */
    fun installed(context: Context): List<Pair<String, String>> {
        val own = home(context).listFiles().orEmpty().sorted().map { MARK + it.path to it.nameWithoutExtension.substringAfter('~') }
        return own + if (brand) onPhone(context).map { MARK + it.path to (title(it) ?: it.nameWithoutExtension) } else emptyList()
    }

    /** Guarda una copia del tema y devuelve cómo elegirlo; nulo si el archivo no trae iconos. */
    fun add(context: Context, input: InputStream, name: String): String? {
        val tmp = File(context.cacheDir, "tema.tmp"); val inner = File(context.cacheDir, "tema-dentro.tmp")
        try {
            if (!copy(input, tmp)) return null
            var from = tmp
            if (!hasIcons(from)) {
                // Algunos traen los iconos en otro zip metido adentro.
                val found = runCatching { ZipFile(tmp).use { z -> z.entries().asSequence().firstOrNull { it.name.substringAfterLast('/').lowercase() in listOf("icons.zip", "theme.zip", "icons") && !it.isDirectory }?.let { e -> copy(z.getInputStream(e), inner) } } }.getOrNull()
                if (found != true || !hasIcons(inner)) return null
                from = inner
            }
            val label = (title(tmp) ?: name.substringBeforeLast('.')).replace(Regex("[/|~\\p{Cntrl}]"), " ").trim().take(40).ifEmpty { "Tema" }
            val dir = home(context).apply { mkdirs() }
            // El mismo tema abierto otra vez reemplaza al anterior.
            dir.listFiles().orEmpty().filter { it.nameWithoutExtension.substringAfter('~') == label }.forEach { it.delete() }
            val to = File(dir, "${System.currentTimeMillis()}~$label.xth")
            if (!from.renameTo(to)) from.copyTo(to, true)
            return MARK + to.path
        } finally { tmp.delete(); inner.delete() }
    }

    fun remove(context: Context, id: String) { if (mine(context, id)) File(id.removePrefix(MARK)).delete() }

    fun open(id: String): Theme? = runCatching { theme(File(id.removePrefix(MARK))) }.getOrNull()

    private fun copy(input: InputStream, to: File): Boolean = input.use { i ->
        to.outputStream().use { o ->
            val b = ByteArray(1 shl 16); var all = 0L
            while (true) { val n = i.read(b); if (n < 0) break; all += n; if (all > MOST) return false; o.write(b, 0, n) }
        }
        true
    }

    private fun hasIcons(f: File) = runCatching { theme(f)?.use { it.size >= 5 } }.getOrNull() == true

    private fun title(f: File): String? = runCatching {
        val text = if (f.isDirectory) File(f, "manifest.json").readText() else ZipFile(f).use { z -> z.getEntry("manifest.json")?.let { e -> z.getInputStream(e).bufferedReader().readText() } }
        JSONObject(text!!).getString("name").takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun theme(f: File): Theme? {
        if (f.isDirectory) {
            val files = f.walkTopDown().maxDepth(4).filter { it.isFile }.associateBy { it.relativeTo(f).path }
            return Theme(files.mapValues { (_, v) -> { v.inputStream() } }) {}
        }
        val z = ZipFile(f)
        return Theme(z.entries().asSequence().filter { !it.isDirectory }.associate { e -> e.name to { z.getInputStream(e) } }) { z.close() }
    }

    /**
     * Dónde deja XOS los temas de su tienda. Según la versión, Android no permite que otra aplicación lea esas carpetas;
     * se intenta, y si no se puede queda abrir el archivo a mano.
     */
    private fun onPhone(context: Context): List<File> {
        val out = LinkedHashSet<File>()
        val dirs = listOf("/data/theme", "/data/system/theme", "/data/transsion/theme", "/data/misc/theme", "/data/vendor/theme", "/tr_product/theme", "/product/theme", "/system_ext/theme", "/system/theme") +
            listOf("com.transsion.theme", "com.transsion.XOSLauncher", "com.transsion.hilauncher").flatMap { p -> listOf("Theme", "DIY").map { "/storage/emulated/0/Android/data/$p/files/$it" } }
        fun look(f: File, deep: Int) {
            if (f.isFile) { if (f.canRead() && f.extension.lowercase() in listOf("xth", "zth")) out += f }
            else if (File(f, "icons").isDirectory) out += f
            else if (deep > 0) f.listFiles().orEmpty().take(60).forEach { look(it, deep - 1) }
        }
        dirs.forEach { runCatching { look(File(it), 3) } }
        // El propio sistema dice qué temas hay; aquí solo se pregunta, no se cambia nada.
        runCatching {
            val c = Class.forName("com.transsion.resource.theme.TranThemeManager")
            val m = c.getConstructor(Context::class.java).newInstance(context)
            listOf("getCurrentRunningPackageInfoList", "getInstalledPackageInfoList").flatMap { n -> runCatching { c.getMethod(n).invoke(m) as? List<*> }.getOrNull().orEmpty() }.filterNotNull().forEach { t ->
                val said = t.javaClass.fields.mapNotNull { runCatching { it.get(t) }.getOrNull() } +
                    t.javaClass.methods.filter { it.parameterCount == 0 && it.name.startsWith("get") && it.returnType in listOf(String::class.java, File::class.java) }.mapNotNull { runCatching { it.invoke(t) }.getOrNull() }
                said.map { it.toString() }.filter { it.startsWith("/") }.forEach { p -> runCatching { look(File(p), 2); File(p).parentFile?.let { look(it, 0) } } }
            }
        }
        return out.filter { hasIcons(it) }
    }
}

/** Un tema abierto: busca el dibujo de cada aplicación por su nombre. */
class Theme(files: Map<String, () -> InputStream>, private val end: () -> Unit) : Closeable {
    private val images = HashMap<String, () -> InputStream>()
    private val named = HashMap<String, String>()
    /** Cuántos dibujos tienen nombre de aplicación: así un zip de fotos no pasa por tema. */
    val size: Int get() = images.keys.count { n -> KNOWN.any { n.startsWith(it) } }

    init {
        fun dir(p: String) = p.lowercase().split('/').dropLast(1)
        val inside = files.keys.any { "icons" in dir(it) }
        files.forEach { (path, open) ->
            val d = dir(path); val file = path.substringAfterLast('/')
            // «app», «preview» y los fondos traen imágenes que no son iconos.
            if (if (inside) "icons" !in d else d.any { it in SKIP }) return@forEach
            if (file.substringAfterLast('.').lowercase() in listOf("webp", "png", "jpg")) images.putIfAbsent(norm(file.substringBeforeLast('.')), open)
        }
        files.entries.firstOrNull { it.key.substringAfterLast('/') == "package_icons.xml" }?.let { e -> runCatching { e.value().use { s ->
            val x = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(s, null) }
            while (x.next() != XmlPullParser.END_DOCUMENT) if (x.eventType == XmlPullParser.START_TAG) {
                val p = x.getAttributeValue(null, "pkg"); val n = x.getAttributeValue(null, "iconname")
                if (p != null && n != null) named.putIfAbsent(p.lowercase(), norm(n))
            }
        } } }
    }

    private fun has(n: String) = n in images || (n + "_top" in images && n + "_bg" in images)

    /** Nombre del dibujo de esa aplicación; nulo si el tema no la trae. */
    fun find(c: ComponentName, label: String, system: Boolean): String? {
        val p = c.packageName; val k = c.className
        sequenceOf(named["$p/$k".lowercase()], named[p.lowercase()], norm("${p}_$k"), norm(k), norm("${p}_${k.substringAfterLast('.')}"), norm(p), norm(label).replace("_", ""))
            .firstOrNull { it != null && has(it) }?.let { return it }
        if (!system) return null
        // El teléfono, la calculadora y demás cambian de paquete según el celular: se busca por lo que hacen.
        val q = p.lowercase()
        val words = SAME.firstOrNull { g -> g.any { it in q } } ?: return null
        return images.keys.map { it.removeSuffix("_bg").removeSuffix("_top") }.filter { n -> has(n) && ODD.none { n.startsWith(it) } && words.any { it in n } }.minWithOrNull(compareBy({ it.length }, { it }))
    }

    fun icon(c: ComponentName, label: String, system: Boolean, original: () -> Drawable): Drawable? {
        return find(c, label, system)?.let(::piece) ?: dress(original())
    }

    /** Un dibujo por su nombre, en una capa o en dos. */
    fun piece(n: String): Drawable? {
        val back = image(n + "_bg"); val front = image(n + "_top")
        return if (back != null && front != null) AdaptiveIconDrawable(draw(back), draw(front)) else image(n)?.let(::draw)
    }
    /** Los dibujos que son un icono entero. */
    val names: List<String> get() = images.keys.map { it.removeSuffix("_bg").removeSuffix("_top") }.distinct().filter { n -> has(n) && ODD.none { n.startsWith(it) } }.sorted()

    /** A lo que el tema no dibuja se le pone su molde: la forma, el fondo y el borde. */
    private fun dress(d: Drawable): Drawable? {
        val mask = mask ?: return null
        val b = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888); val all = Rect(0, 0, PX, PX); val c = Canvas(b)
        val p = Paint(Paint.FILTER_BITMAP_FLAG)
        if (d is AdaptiveIconDrawable) {
            // Sus capas traen un margen de sobra, que el molde recorta.
            val m = PX / 4
            listOf(d.background, d.foreground).forEach { l -> l?.setBounds(-m, -m, PX + m, PX + m); l?.draw(c) }
        } else { val m = PX / 8; d.setBounds(m, m, PX - m, PX - m); d.draw(c) }
        c.drawBitmap(mask, null, all, Paint(p).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        plate?.let { c.drawBitmap(it, null, all, Paint(p).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OVER) }) }
        edge?.let { c.drawBitmap(it, null, all, p) }
        return draw(b)
    }

    // Un molde sin partes transparentes no recorta nada: no sirve.
    private val mask by lazy { (image("icon_theme_mask") ?: image("icon_mask"))?.takeIf { it.getPixel(0, 0) ushr 24 < 128 } }
    private val plate by lazy { image("icon_theme_background") ?: image("icon_bg") }
    private val edge by lazy { image("icon_theme_foreground") ?: image("icon_border") }

    @Suppress("DEPRECATION") private fun draw(b: Bitmap) = BitmapDrawable(b).apply { isFilterBitmap = true }

    private fun image(n: String): Bitmap? = images[n]?.let { open ->
        runCatching {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open().use { BitmapFactory.decodeStream(it.buffered(), null, size) }
            var by = 1; while (maxOf(size.outWidth, size.outHeight) / by > 512) by *= 2
            open().use { BitmapFactory.decodeStream(it.buffered(), null, BitmapFactory.Options().apply { inSampleSize = by }) }
        }.getOrNull()
    }

    override fun close() = end()

    companion object {
        private const val PX = 216
        private val SKIP = setOf("app", "preview", "wallpaper", "wallpapers", "thumbnail", "drawable")
        /** Piezas del tema que no son el icono de una aplicación. */
        private val ODD = listOf("icon_", "hios_", "xos_", "transsion_calendar", "calendar_", "x_", "alias_", "folder", "lockscreen_", "memory_", "com_android_launcher3")
        private val SAME = listOf(
            listOf("dialer", "caller", "phone"), listOf("messag", "mms", "sms"), listOf("deskclock", "clock"), listOf("calculator"), listOf("calendar"), listOf("camera"), listOf("gallery", "photo"),
            listOf("weather"), listOf("settings"), listOf("contacts"), listOf("filemanager", "fileexplorer", "documentsui", "myfiles", "files"), listOf("recorder"), listOf("fmradio", "radio"), listOf("compass"),
            listOf("notepad", "notes", "note"), listOf("music"), listOf("browser"), listOf("vending", "playstore"), listOf("video"), listOf("theme"),
        )
        private val KNOWN = listOf("com_", "org_", "net_", "whatsapp", "facebook", "youtube", "instagram", "camera", "phone", "settings", "messages", "calculator", "gallery", "chrome", "contacts")
        fun norm(s: String) = plain(s.trim()).replace('.', '_').replace(" ", "")
    }
}
