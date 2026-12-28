package app.vidrio.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** Paquetes de iconos de los que usan Nova, ADW y otros launchers. */
object IconPack {
    /** En lugar de un paquete: el icono de cada aplicación, sin los dibujos del launcher. */
    const val ORIGINAL = "original"
    private val marks = listOf("com.novalauncher.THEME", "org.adw.launcher.THEMES", "com.gau.go.launcherex.theme")

    /** Paquete y nombre de los que están instalados. */
    fun installed(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        return marks.flatMap { pm.queryIntentActivities(Intent(it), 0) }.distinctBy { it.activityInfo.packageName }
            .map { it.activityInfo.packageName to it.activityInfo.applicationInfo.loadLabel(pm).toString() }.sortedBy { it.second.lowercase() }
    }

    /** Busca el icono de una aplicación en el paquete; nulo si el paquete no lo trae. */
    fun open(context: Context, pkg: String): ((ComponentName) -> Drawable?)? = shelf(context, pkg, null)?.let { (s, own) -> { c: ComponentName -> own(c)?.let(s.draw) } }

    /** Todos sus dibujos, para elegir uno a mano. */
    fun browse(context: Context, pkg: String, c: ComponentName): IconShelf? = shelf(context, pkg, c)?.first

    private fun shelf(context: Context, pkg: String, app: ComponentName?): Pair<IconShelf, (ComponentName) -> String?>? = runCatching {
        val res = context.packageManager.getResourcesForApplication(pkg)
        val id = res.getIdentifier("appfilter", "xml", pkg)
        val names = if (id != 0) res.getXml(id).use { read(it) }
        else res.assets.open("appfilter.xml").use { s -> read(XmlPullParserFactory.newInstance().newPullParser().apply { setInput(s, null) }) }
        // Si cambió la pantalla de entrada de la aplicación, sirve cualquier icono de ese mismo paquete.
        val byApp = names.entries.groupBy({ it.key.substringBefore('/') }, { it.value })
        val own = { c: ComponentName -> names["${c.packageName}/${c.className}"] ?: byApp[c.packageName]?.first() }
        val draw = { n: String ->
            @Suppress("DiscouragedApi") val d = res.getIdentifier(n, "drawable", pkg)
            if (d == 0) null else runCatching { res.getDrawable(d, null) }.getOrNull()
        }
        IconShelf(names.values.distinct().sorted(), app?.let(own), draw) to own
    }.getOrNull()

    /** De «ComponentInfo{paquete/clase}» al nombre del dibujo. */
    fun read(x: XmlPullParser): Map<String, String> {
        val out = HashMap<String, String>()
        while (x.next() != XmlPullParser.END_DOCUMENT) {
            if (x.eventType != XmlPullParser.START_TAG || x.name != "item") continue
            val c = x.getAttributeValue(null, "component")?.substringAfter('{', "")?.substringBefore('}') ?: continue
            val d = x.getAttributeValue(null, "drawable") ?: continue
            val (p, k) = c.split('/').takeIf { it.size == 2 } ?: continue
            out.putIfAbsent("$p/${if (k.startsWith('.')) p + k else k}", d)
        }
        return out
    }
}
