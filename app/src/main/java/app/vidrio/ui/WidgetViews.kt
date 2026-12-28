package app.vidrio.ui

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import app.vidrio.data.AppInfo
import app.vidrio.data.Board
import app.vidrio.data.Prefs
import app.vidrio.data.WidgetApp
import app.vidrio.data.WidgetPick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Un widget en su puesto. */
@Composable
fun WidgetView(app: AppInfo, w: Dp, h: Dp, host: Host) {
    var view by remember(app.key) { mutableStateOf(host.widgetView(app.key)) }
    // Mientras su aplicación se actualiza, el widget desaparece un momento.
    LaunchedEffect(app.key) { while (view == null) { delay(5000); view = host.widgetView(app.key) } }
    val live = view
    if (live == null) {
        Box(Modifier.fillMaxSize().background(Color(0x59000000)).padding(12.dp), Alignment.Center) { Label("Este widget ya no está disponible", 14.sp, lines = 3, align = TextAlign.Center) }
        return
    }
    AndroidView({ live }, Modifier.fillMaxSize().pointerInput(live) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); Homes.onWidget = true; Homes.onList = slides(live) } })
    // Espera a que termine de estirarse: avisar en cada cuadro lo haría dibujarse de nuevo cada vez.
    LaunchedEffect(live, w, h) { delay(200); host.sizeWidget(live, w, h) }
}

private fun slides(v: View): Boolean = v.canScrollVertically(1) || v.canScrollVertically(-1) || v is ViewGroup && (0 until v.childCount).any { slides(v.getChildAt(it)) }

@Composable
private fun widgetApps(host: Host): List<WidgetApp>? {
    val all by produceState<List<WidgetApp>?>(null) { value = withContext(Dispatchers.IO) { host.widgetApps() } }
    return all
}

/** Primero la aplicación y después sus widgets: así no se cargan todas las muestras a la vez. */
@Composable
internal fun ColumnScope.WidgetList(host: Host, show: (Sheet?) -> Unit) {
    val all = widgetApps(host)
    if (all == null) Foot("Buscando los widgets…") else if (all.isEmpty()) Foot("Ninguna aplicación de este celular trae widgets.")
    else LazyColumn(Modifier.weight(1f, false).heightIn(max = 520.dp)) {
        items(all, key = { it.pkg }) { a -> Option(a.label, a.widgets.size.toString()) { show(Sheet.WidgetsOf(a.pkg, a.label)) } }
    }
}

@Composable
internal fun ColumnScope.WidgetPicker(pkg: String, host: Host, onPick: (WidgetPick) -> Unit) {
    val list = widgetApps(host)?.firstOrNull { it.pkg == pkg }?.widgets ?: return Foot("Buscando los widgets…")
    LazyColumn(Modifier.weight(1f, false).heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.provider.flattenToString() }) { p ->
            val picture by produceState<ImageBitmap?>(null, p) { value = withContext(Dispatchers.IO) { p.picture()?.let { d -> runCatching {
                // Algunas muestras miden miles de puntos.
                val w = d.intrinsicWidth.coerceAtLeast(1); val h = d.intrinsicHeight.coerceAtLeast(1); val k = minOf(1f, 600f / maxOf(w, h))
                d.toBitmap((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1)).asImageBitmap()
            }.getOrNull() } } }
            val s = p.span(Homes.cellW, Homes.cellH, homeColumns, Homes.fit(Homes.last))
            Row(Modifier.fillMaxWidth().clickable(null, null, onClickLabel = "Poner en el inicio") { onPick(p) }.padding(8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Box(Modifier.size(120.dp, 84.dp), Alignment.Center) { picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } }
                Column(Modifier.weight(1f)) { Label(p.label, 17.sp, lines = 2); Label("${s.w} × ${s.h}", 14.sp, color = Dim, weight = FontWeight.Normal) }
            }
        }
    }
}

/** Lo que sale al dejar presionado un widget. */
@Composable
internal fun ColumnScope.WidgetMenu(key: String, host: Host, show: (Sheet?) -> Unit) {
    if (Prefs.locked) { Foot(LOCKED); return }
    val s = Prefs.widgets[key] ?: return
    val page = Homes.at(key).coerceAtLeast(0)
    fun to(w: Int, h: Int) { if (!Homes.resize(key, s.copy(w = w, h = h))) host.say("No cabe más grande en esta página.") }
    Group(Modifier, listOf(
        { Stepper("Ancho", s.w, 1..homeColumns) { to(it, s.h) } },
        { Stepper("Alto", s.h, 1..Homes.fit(page).coerceAtLeast(s.h)) { to(s.w, it) } },
    ))
    Spacer(Modifier.height(12.dp))
    Group(Modifier, listOf { Option("Quitar del inicio", "") { Homes.remove(key); show(null) } })
}

internal const val LOCKED = "El inicio está bloqueado. Se desbloquea en Opciones."

/** Un widget en la lista de iconos. */
internal fun widgetTile(key: String, name: String) = Board.tile(key).copy(label = name, component = android.content.ComponentName("widget", Board.widgetId(key).toString()))
