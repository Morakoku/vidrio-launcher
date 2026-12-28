package app.vidrio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.vidrio.data.AppInfo
import app.vidrio.data.Face
import app.vidrio.data.IconShelf
import app.vidrio.data.Prefs
import app.vidrio.data.plain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cambiarle el nombre o el icono a una sola aplicación. */
@Composable
internal fun ColumnScope.FaceSettings(app: AppInfo, packs: List<Pair<String, String>>, host: Host, show: (Sheet?) -> Unit) = Scroll {
    val face = Prefs.faces[app.key] ?: Face()
    var name by remember(app.key) { mutableStateOf(app.label) }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        AppTile(app, 56.dp)
        Box(Modifier.weight(1f)) { Field(name, "Nombre") { name = it.take(30); Prefs.saveFace(app.key, face.copy(name = name.trim())) } }
    }
    Head("Icono")
    Group(Modifier, buildList {
        add { Pick("El de siempre", face.art.isEmpty()) { host.setIcon(app, "") } }
        add { Pick("El de la propia aplicación", face.art == Face.ORIGINAL) { host.setIcon(app, Face.ORIGINAL) } }
        add { Option("Una foto", if (face.art.startsWith(Face.PHOTO)) "Elegida" else "") { host.pickIcon(app) } }
    })
    if (packs.isNotEmpty()) {
        Head("De un paquete")
        Group(Modifier, packs.map { (id, title) -> { Option(title, "") { show(Sheet.FaceIcons(app.key, id)) } } })
    } else Foot("Si instalas un paquete de iconos, aquí puedes tomar uno solo de él.")
    if (face != Face()) { Spacer(12.dp); Group(Modifier, listOf { Option("Volver al nombre y al icono de antes", "") { host.setIcon(app, ""); Prefs.saveFace(app.key, Face()); show(null) } }) }
}

/** Los dibujos de un paquete. Primero, el que trae para esa aplicación. */
@Composable
internal fun ColumnScope.FaceIcons(app: AppInfo, pack: String, host: Host, show: (Sheet?) -> Unit) {
    var text by remember { mutableStateOf("") }
    val shelf by produceState<IconShelf?>(null, pack) { value = withContext(Dispatchers.IO) { host.shelf(pack, app) } ?: IconShelf(emptyList(), null, { null }) }
    val s = shelf ?: return Foot("Abriendo el paquete…")
    DisposableEffect(s) { onDispose { runCatching { s.close() } } }
    val seen = remember(s, text) { val q = plain(text.trim()).replace(' ', '_'); (listOfNotNull(s.own) + s.names).distinct().filter { q.isEmpty() || q in it.lowercase() } }
    Field(text, "Buscar (casi siempre en inglés)") { text = it }
    Spacer(12.dp)
    if (seen.isEmpty()) return Foot("No hay dibujos con ese nombre.")
    LazyVerticalGrid(GridCells.Fixed(5), Modifier.weight(1f, false).fillMaxWidth().heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(seen, key = { it }) { n ->
            val picture by produceState<ImageBitmap?>(null, n) { value = withContext(Dispatchers.IO) { runCatching { s.draw(n)?.toBitmap(144, 144)?.asImageBitmap() }.getOrNull() } }
            Box(Modifier.size(56.dp).semantics { contentDescription = n.replace('_', ' ') }.clickable(null, null, onClickLabel = "Usar este") { s.draw(n)?.let { host.setIcon(app, it) }; show(Sheet.Face(app.key)) }, Alignment.Center) {
                picture?.let { Image(it, null, Modifier.size(48.dp)) }
            }
        }
    }
}
