package app.vidrio.data

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import kotlin.math.ceil

/** Un widget que se puede poner. Las medidas mínimas van en dp y [cells], si la aplicación lo dice, en puestos. */
class WidgetPick(val label: String, val provider: ComponentName, val minW: Float, val minH: Float, val cells: Pair<Int, Int>?, val picture: () -> Drawable?) {
    fun span(cellW: Float, cellH: Float, cols: Int, rows: Int): Span {
        val w = cells?.first ?: ceil(minW / cellW).toInt(); val h = cells?.second ?: ceil(minH / cellH).toInt()
        return Span(w.coerceIn(1, cols), h.coerceIn(1, rows), true)
    }
}
class WidgetApp(val label: String, val pkg: String, val widgets: List<WidgetPick>)

/** Los widgets de Android. Cada uno tiene un número que da el sistema; en el inicio se guarda como «widget/número». */
class Widgets(private val activity: Activity) {
    private val manager = AppWidgetManager.getInstance(activity)
    private val host = AppWidgetHost(activity.applicationContext, HOST)
    private val names = HashMap<Int, String>()

    // Con demasiadas actualizaciones pendientes Android puede fallar aquí; no debe tumbar el launcher.
    fun start() { runCatching { host.startListening() } }
    fun stop() { runCatching { host.stopListening() } }

    fun all(): List<WidgetApp> {
        val pm = activity.packageManager; val d = activity.resources.displayMetrics.density
        return manager.installedProviders.filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 && !(Build.VERSION.SDK_INT >= 28 && it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0) }
            .groupBy { it.provider.packageName }.map { (pkg, list) ->
                val app = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: PackageManager.NameNotFoundException) { pkg }
                WidgetApp(app, pkg, list.map { i ->
                    val cells = if (Build.VERSION.SDK_INT >= 31 && i.targetCellWidth > 0 && i.targetCellHeight > 0) i.targetCellWidth to i.targetCellHeight else null
                    WidgetPick(runCatching { i.loadLabel(pm) }.getOrNull() ?: app, i.provider, i.minWidth / d, i.minHeight / d, cells) { runCatching { i.loadPreviewImage(activity, 0) ?: i.loadIcon(activity, 0) }.getOrNull() }
                }.sortedBy { it.label })
            }.sortedBy { plain(it.label) }
    }

    fun newId(): Int = host.allocateAppWidgetId()
    fun forget(id: Int) { runCatching { host.deleteAppWidgetId(id) } }
    fun bind(id: Int, provider: ComponentName): Boolean = runCatching { manager.bindAppWidgetIdIfAllowed(id, provider) }.getOrDefault(false)
    fun info(id: Int): AppWidgetProviderInfo? = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
    fun name(id: Int): String = names[id] ?: (info(id)?.let { runCatching { it.loadLabel(activity.packageManager) }.getOrNull() }?.also { names[id] = it } ?: "Widget")

    /** Tiene una pantalla de ajustes que hay que pasar antes de usarlo. */
    fun mustSetUp(id: Int): Boolean {
        val i = info(id) ?: return false
        val free = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        return i.configure != null && !(Build.VERSION.SDK_INT >= 31 && i.widgetFeatures and free == free)
    }
    fun setUp(id: Int, request: Int) = host.startAppWidgetConfigureActivityForResult(activity, id, 0, request, null)

    /** La vista viva del widget, o nulo si su aplicación ya no está. */
    fun view(id: Int): View? = info(id)?.let { i -> runCatching { host.createView(activity, id, i).apply { setPadding(0, 0, 0, 0) } }.getOrNull() }

    /** Le avisa su medida en dp, para que elija cómo dibujarse. */
    fun size(v: View, w: Float, h: Float) {
        val a = v as? AppWidgetHostView ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) a.updateAppWidgetSize(Bundle(), listOf(SizeF(w, h)))
            else @Suppress("DEPRECATION") a.updateAppWidgetSize(null, w.toInt(), h.toInt(), w.toInt(), h.toInt())
        }
    }

    /** Suelta los que ya no están en el inicio. Va al abrir y no al quitarlos, para que «Deshacer» los pueda devolver. */
    fun sweep(kept: Set<Int>) { runCatching { host.appWidgetIds.filter { it !in kept }.forEach(::forget) } }

    private companion object { const val HOST = 7 }
}
