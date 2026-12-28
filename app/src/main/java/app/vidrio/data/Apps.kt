package app.vidrio.data

import android.graphics.Picture
import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.vidrio.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.Normalizer

enum class Group(val title: String) {
    Talk("Comunicación"), Watch("Entretenimiento"), Tools("Herramientas"), Day("Productividad"), Out("Viajes y compras"), Fun("Juegos y lectura")
}

/** Cómo se pinta el icono: dibujo propio o el de la aplicación, con el fondo aparte para poder estirarlo. */
sealed interface Glyph {
    data class Own(val res: Int) : Glyph
    /** Silueta que la propia aplicación trae para los temas de Android 13 en adelante. */
    data class Folder(val apps: List<AppInfo>) : Glyph
    /** De un paquete de iconos: ya trae su forma. */
    data class Art(val image: ImageBitmap) : Glyph
    data class Mono(val image: ImageBitmap) : Glyph
    /** [front] trae el margen que Android recorta: mide [SPREAD] veces el icono. [back] es nulo si el fondo es un solo color. */
    data class Full(val front: ImageBitmap, val back: ImageBitmap?, val color: Int, val old: Boolean = false) : Glyph
    companion object { const val SPREAD = 1.5f }
}

/** Una aplicación. [profile] es 0 en la normal y, en una clonada o del trabajo, el número que Android da a ese perfil. */
data class AppInfo(val label: String, val component: ComponentName, val group: Group, val glyph: Glyph, val system: Boolean = false, val profile: Long = 0) {
    private val mark get() = if (profile == 0L) "" else "#$profile"
    val key: String = component.flattenToString() + mark
    /** Con qué nombre se cuentan sus notificaciones: las de una copia van aparte. */
    val badge: String get() = component.packageName + mark
    val search: String = plain(label)
    /** La primera letra de cada palabra: «Mercado Pago» es «mp» y «WhatsApp», «wa». */
    val initials: String = label.split(WORDS).mapNotNull { plain(it).firstOrNull() }.joinToString("")
    /** El grupo en el que se muestra: el que eligió la persona o el que le toca. */
    val shelf: Group get() = Prefs.groups[key] ?: group
}

/** Entre palabras, y donde una minúscula va seguida de mayúscula. */
private val WORDS = Regex("[^\\p{L}\\p{N}]+|(?<=\\p{Ll})(?=\\p{Lu})")

fun plain(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

object Apps {
    private const val ICON_PX = 144
    /** Las últimas que se cargaron, para la pantalla de bloqueo. */
    @Volatile var latest: List<AppInfo> = emptyList()
    private const val BIG_PX = 360

    /** Pistas del paquete para las aplicaciones que trae el celular. El orden importa: gana la primera. */
    private val own = listOf(
        "calculator" to R.drawable.g_clc, "calendar" to R.drawable.g_cal, "deskclock" to R.drawable.g_rel, "clock" to R.drawable.g_rel,
        "contacts" to R.drawable.g_con, "dialer" to R.drawable.g_tel, "incallui" to R.drawable.g_tel, "messaging" to R.drawable.g_msj, "mms" to R.drawable.g_msj,
        "camera" to R.drawable.g_cam, "gallery" to R.drawable.g_fot, "photos" to R.drawable.g_fot, "weather" to R.drawable.g_cli,
        "notes" to R.drawable.g_not, "notepad" to R.drawable.g_not, "keep" to R.drawable.g_not, "recorder" to R.drawable.g_gra, "fmradio" to R.drawable.g_rad,
        "compass" to R.drawable.g_bru, "documentsui" to R.drawable.g_arc, "filemanager" to R.drawable.g_arc, "fileexplorer" to R.drawable.g_arc, "myfiles" to R.drawable.g_arc,
        "downloads" to R.drawable.g_des, "translate" to R.drawable.g_tra, "apps.maps" to R.drawable.g_map, "android.gm" to R.drawable.g_cor, "email" to R.drawable.g_cor,
        "chrome" to R.drawable.g_nav, "browser" to R.drawable.g_nav, "music" to R.drawable.g_mus, "player" to R.drawable.g_mus, "video" to R.drawable.g_vid,
        "health" to R.drawable.g_sal, "vending" to R.drawable.g_com, "settings" to R.drawable.g_aju,
    )

    private val groups = listOf(
        Group.Talk to listOf("dialer", "contact", "messag", "mms", "mail", "android.gm", "whatsapp", "telegram", "orca", "discord", "signal", "tachyon", "zoom", "skype", "teams", "slack", "instagram", "facebook", "twitter", "threads", "snapchat", "linkedin"),
        Group.Day to listOf("calendar", "clock", "note", "keep", "task", "todo", "weather", "remind", "docs", "drive", "office", "notion", "bank", "nequi", "daviplata", "davivienda", "bancolombia", "pay", "wallet", "health", "fit"),
        Group.Watch to listOf("music", "spotify", "photo", "gallery", "camera", "video", "youtube", "netflix", "radio", "recorder", "podcast", "player", "deezer", "tidal", "soundcloud", "disney", "primevideo", "max", "tiktok", "musically", "trill", "capcut"),
        Group.Out to listOf("maps", "waze", "uber", "didi", "indriver", "compass", "translate", "rappi", "mercadolibre", "mercadopago", "amazon", "airbnb", "booking", "vending", "shop", "temu", "shein", "taxi"),
        Group.Fun to listOf("game", "chrome", "browser", "firefox", "kindle", "book", "reddit", "news", "pinterest", "twitch"),
        Group.Tools to listOf("settings", "file", "calculator", "documentsui", "download", "flashlight", "security", "equalizer", "wavelet"),
    )

    suspend fun load(context: Context, pack: String = ""): List<AppInfo> = withContext(Dispatchers.Default) {
        val pm = context.packageManager
        val order = Collator.getInstance()
        val theme = if (Themes.owns(pack)) Themes.open(pack) else null
        val art = if (pack.isEmpty() || pack == IconPack.ORIGINAL || Themes.owns(pack)) null else IconPack.open(context, pack)
        try { coroutineScope {
            val mine = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { ri -> Found(ComponentName(ri.activityInfo.packageName, ri.activityInfo.name), ri.activityInfo.applicationInfo, 0, { ri.loadLabel(pm) }, { ri.loadIcon(pm) }) }
            (mine + copies(context)).filter { it.name.packageName != context.packageName }
                // Con las aplicaciones duales, algunos celulares entregan la misma dos veces.
                .distinctBy { it.name.flattenToString() + it.profile }
                .map { f ->
                    async {
                        val own = f.name
                        val system = f.app.flags and ApplicationInfo.FLAG_SYSTEM != 0
                        val label = f.label().toString()
                        AppInfo(
                            label, own,
                            groupOf(own.packageName, f.app.category),
                            // Un icono que no se puede dibujar no debe tumbar el launcher: queda el genérico de Android.
                            runCatching {
                                (art?.invoke(own) ?: theme?.icon(own, label, system) { f.icon() })?.let { Glyph.Art(draw(it, ICON_PX * 3 / 2, 0)) }
                                    ?: if (pack == IconPack.ORIGINAL) full(f.icon(), ICON_PX) else glyphOf(own.packageName, system) { f.icon() }
                            }.recoverCatching { full(pm.defaultActivityIcon, ICON_PX) }.getOrElse { Glyph.Own(R.drawable.g_arc) },
                            system, f.profile,
                        )
                    }
                }
                .awaitAll()
                .sortedWith { a, b -> order.compare(a.label, b.label) }
        } } finally { theme?.close() }
    }

    private class Found(val name: ComponentName, val app: ApplicationInfo, val profile: Long, val label: () -> CharSequence, val icon: () -> Drawable)

    /** Perfiles que existen pero no dijeron qué tienen: lo suyo no se da por desinstalado. */
    @Volatile private var silent: Set<Long> = emptySet()
    fun unsure(key: String) = key.substringAfterLast('#', "").toLongOrNull()?.let { it in silent } == true

    /** Las aplicaciones clonadas y las del perfil de trabajo. */
    private fun copies(context: Context): List<Found> {
        val la = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val um = context.getSystemService(UserManager::class.java) ?: return emptyList()
        val quiet = HashSet<Long>()
        val out = runCatching { la.profiles }.getOrNull().orEmpty().filter { it != Process.myUserHandle() }.flatMap { u ->
            val n = um.getSerialNumberForUser(u)
            val list = runCatching { la.getActivityList(null, u) }.getOrNull().orEmpty()
            if (list.isEmpty()) quiet += n
            list.map { a -> Found(a.componentName, a.applicationInfo, n, { a.label }, { a.getIcon(0) }) }
        }
        silent = quiet
        return out
    }

    /** El perfil de Android de una aplicación; nulo si ya no existe. */
    fun userOf(context: Context, app: AppInfo): UserHandle? = if (app.profile == 0L) Process.myUserHandle() else context.getSystemService(UserManager::class.java).getUserForSerialNumber(app.profile)

    /** El icono propio de la aplicación, sin paquete ni dibujo del estilo. */
    fun original(context: Context, app: AppInfo): Glyph = full(context.packageManager.getActivityIcon(app.component), ICON_PX)

    fun groupOf(pkg: String, category: Int): Group {
        val p = pkg.lowercase()
        return groups.firstOrNull { (_, words) -> words.any { it in p } }?.first ?: when (category) {
            ApplicationInfo.CATEGORY_GAME, ApplicationInfo.CATEGORY_NEWS -> Group.Fun
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> Group.Watch
            ApplicationInfo.CATEGORY_SOCIAL -> Group.Talk
            ApplicationInfo.CATEGORY_MAPS -> Group.Out
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> Group.Day
            else -> Group.Tools
        }
    }

    private fun glyphOf(pkg: String, system: Boolean, icon: () -> Drawable): Glyph {
        val p = pkg.lowercase()
        if (system) own.firstOrNull { (word, _) -> word in p }?.let { return Glyph.Own(it.second) }
        val d = icon()
        if (Build.VERSION.SDK_INT >= 33 && d is AdaptiveIconDrawable) d.monochrome?.let { return Glyph.Mono(draw(it.mutate().apply { setTint(Color.WHITE) }, (ICON_PX * Glyph.SPREAD).toInt(), 0)) }
        return full(d, ICON_PX)
    }

    /** El icono de la aplicación con más detalle, para los agrandados. */
    suspend fun sharp(context: Context, app: AppInfo): Glyph? = withContext(Dispatchers.Default) {
        if (app.glyph !is Glyph.Full || Prefs.faces[app.key]?.art.orEmpty().let { it.isNotEmpty() && it != Face.ORIGINAL }) null else runCatching { full(context.packageManager.getActivityIcon(app.component), BIG_PX) }.getOrNull()
    }

    internal fun full(d: Drawable, px: Int): Glyph {
        val all = (px * Glyph.SPREAD).toInt()
        // Un icono viejo no trae fondo aparte: llena el marco blanco.
        if (d !is AdaptiveIconDrawable) return Glyph.Full(draw(d, all, (all - px * .98f).toInt() / 2), null, Color.WHITE, old = true)
        val front = d.foreground?.let { draw(it, all, 0) } ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
        val whole = d.background?.let { draw(it, all, 0).asAndroidBitmap() } ?: return Glyph.Full(front, null, Color.WHITE)
        val m = (all - px) / 2
        val back = Bitmap.createBitmap(whole, m, m, px, px)
        val line = IntArray(px * px).also { back.getPixels(it, 0, px, 0, 0, px, px) }
        return if (line.all { it == line[0] }) Glyph.Full(front, null, line[0]) else Glyph.Full(front, back.asImageBitmap(), line[px / 2])
    }

    private fun draw(d: Drawable, px: Int, margin: Int): ImageBitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        d.setBounds(margin, margin, px - margin, px - margin)
        try { d.draw(Canvas(b)) } catch (e: IllegalArgumentException) {
            // El icono está en la tarjeta gráfica: se dibuja allá y se trae de vuelta.
            val p = Picture()
            d.draw(p.beginRecording(px, px)); p.endRecording()
            return Bitmap.createBitmap(p).let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }.asImageBitmap()
        }
        return b.asImageBitmap()
    }

    /** Lo que se muestra la primera vez, hasta que la persona elija. */
    fun defaults(apps: List<AppInfo>, glyphs: List<Int>, skip: Set<String> = emptySet(), count: Int = glyphs.size): List<String> {
        val picked = LinkedHashSet<String>()
        glyphs.forEach { g -> apps.firstOrNull { (it.glyph as? Glyph.Own)?.res == g && it.key !in skip }?.let { picked += it.key } }
        apps.forEach { if (picked.size < count && it.key !in skip) picked += it.key }
        return picked.toList()
    }

    val dockGlyphs = listOf(R.drawable.g_tel, R.drawable.g_msj, R.drawable.g_nav, R.drawable.g_cam)
    val homeGlyphs = listOf(R.drawable.g_cal, R.drawable.g_fot, R.drawable.g_map, R.drawable.g_cor, R.drawable.g_cli, R.drawable.g_not, R.drawable.g_mus, R.drawable.g_aju, R.drawable.g_arc, R.drawable.g_clc)

    fun search(apps: List<AppInfo>, query: String): List<AppInfo> {
        val q = plain(query.trim())
        if (q.isEmpty()) return emptyList()
        // Con una sola letra las iniciales no dicen nada nuevo.
        fun short(a: AppInfo) = q.length > 1 && a.initials.startsWith(q)
        return apps.filter { q in it.search || short(it) }.sortedBy {
            when { it.search.startsWith(q) -> 0; it.search.contains(" $q") -> 1; short(it) -> 2; else -> 3 }
        }
    }

    fun launch(context: Context, app: AppInfo, options: Bundle?): Boolean = runCatching {
        if (app.profile != 0L) { context.getSystemService(LauncherApps::class.java).startMainActivity(app.component, userOf(context, app)!!, null, options); return@runCatching }
        context.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            options,
        )
    }.isSuccess
}
