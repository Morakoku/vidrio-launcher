package app.vidrio.ui

import android.Manifest
import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.FindPart
import app.vidrio.data.LockPart
import app.vidrio.data.Phone
import app.vidrio.data.Piece
import app.vidrio.data.Prefs
import app.vidrio.data.Todo
import app.vidrio.data.Weather
import app.vidrio.data.packPieces
import app.vidrio.data.piecesOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Interruptor y orden de cada sección. [onTurnOn] pide el permiso de la que lo necesite, solo al encenderla. */
@Composable
private fun <T : Piece> Pieces(all: List<Pair<T, Boolean>>, save: (List<String>) -> Unit, onTurn: (T, Boolean) -> Unit) = Group(Modifier, all.mapIndexed { i, (p, on) -> {
    fun move(to: Int) = save(packPieces(all.toMutableList().apply { add(to, removeAt(i)) }))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Switch(p.title, on) { v -> save(packPieces(all.map { if (it.first == p) p to v else it })); onTurn(p, v) } }
        Arrow("Subir ${p.title}", -90f, i > 0) { move(i - 1) }
        Arrow("Bajar ${p.title}", 90f, i < all.lastIndex) { move(i + 1) }
    }
} })

@Composable
internal fun ColumnScope.FindSettings(host: Host, show: (Sheet?) -> Unit) = Scroll {
    val context = LocalContext.current
    val all = piecesOf(Prefs.find, FindPart.entries)
    val on = all.filter { it.second }.map { it.first }
    Pieces(all, Prefs::saveFind) { p, v ->
        if (v && p == FindPart.People && !Phone.can(context, Manifest.permission.READ_CONTACTS)) host.ask(Manifest.permission.READ_CONTACTS)
        if (v && p == FindPart.Today && !Phone.can(context, Manifest.permission.READ_CALENDAR)) host.ask(Manifest.permission.READ_CALENDAR)
        // Apagarlas también borra lo que había.
        if (!v && p == FindPart.Recent) Prefs.saveRecents(emptyList())
    }
    Foot("Salen en este orden sobre el teclado. Lo que buscas y las horas en que usas cada aplicación se quedan en tu celular.")
    val needs = listOfNotNull<@Composable () -> Unit>(
        if (FindPart.People in on && !Phone.can(context, Manifest.permission.READ_CONTACTS)) ({ Option("Permiso para tus contactos", "Dar") { host.ask(Manifest.permission.READ_CONTACTS) } }) else null,
        if (FindPart.Today in on && !Phone.can(context, Manifest.permission.READ_CALENDAR)) ({ Option("Permiso para tu calendario", "Dar") { host.ask(Manifest.permission.READ_CALENDAR) } }) else null,
        if (FindPart.Today in on && Prefs.city.isEmpty()) ({ Option("Ciudad del clima", "Elegir") { show(Sheet.FindWeather) } }) else null,
        if (FindPart.Song in on && !app.vidrio.music.MusicState.hasAccess) ({ Option("Permiso para la música", "Dar") { host.musicAccess() } }) else null,
    )
    if (needs.isNotEmpty()) { Head("Falta para que salgan"); Group(Modifier, needs) }
    if (FindPart.People in on) Foot("Salen los contactos que marcaste con estrella en tu agenda.")
    if (FindPart.Actions in on) Foot("Los atajos solo salen si Vidrio es el inicio de tu celular.")
    Head("Mientras escribes")
    Group(Modifier, listOf(
        { Switch("Aplicaciones que coinciden", Prefs.findApps) { Prefs.saveFindApps(it) } },
        { Switch("Resultado de las cuentas", Prefs.findMath) { Prefs.saveFindMath(it) } },
    ))
}

@Composable
internal fun ColumnScope.LockPartSettings(host: Host, show: (Sheet?) -> Unit) = Scroll {
    val context = LocalContext.current
    val all = piecesOf(Prefs.lockParts, LockPart.entries)
    val on = all.filter { it.second }.map { it.first }
    Pieces(all, Prefs::saveLockParts) { p, v -> if (v && p == LockPart.Event && !Phone.can(context, Manifest.permission.READ_CALENDAR)) host.ask(Manifest.permission.READ_CALENDAR) }
    Foot("Van debajo de la hora en este orden. Si no caben todas, salen las primeras. Las puede ver cualquiera que prenda tu celular.")
    val set = buildList<@Composable () -> Unit> {
        if (LockPart.Hours in on) add { Option("Ciudad del clima", Weather.parse(Prefs.city)?.name ?: "Elegir") { show(Sheet.LockWeather) } }
        if (LockPart.Event in on && !Phone.can(context, Manifest.permission.READ_CALENDAR)) add { Option("Permiso para tu calendario", "Dar") { host.ask(Manifest.permission.READ_CALENDAR) } }
        if (LockPart.Event in on) add { Switch("Mostrar el nombre de la cita", Prefs.lockEventName) { Prefs.saveLockEventName(it) } }
        if (LockPart.Count in on) add { Option("Cuenta regresiva", Prefs.countName.ifEmpty { "Elegir fecha" }) { show(Sheet.LockCount) } }
        if (LockPart.Todo in on) add { Option("Pendientes", if (Prefs.todos.isEmpty()) "Escribir" else Prefs.todos.size.toString()) { show(Sheet.LockTodo) } }
        if (LockPart.Apps in on) add { Option("Aplicaciones de la fila", if (Prefs.lockApps.isEmpty()) "Elegir" else Prefs.lockApps.size.toString()) { show(Sheet.LockApps) } }
    }
    if (set.isNotEmpty()) { Head("Ajustes de estas secciones"); Group(Modifier, set) }
}

/** Una lista corta que la persona escribe. */
@Composable
private fun ColumnScope.Writing(all: List<String>, hint: String, most: Int, long: Int, foot: String, onChange: (List<String>) -> Unit, onRemove: (Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    fun add() { val t = text.trim(); if (t.isNotEmpty() && all.size < most) { onChange(all + t); text = "" } }
    if (all.size < most) Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Field(text, hint, KeyboardActions { add() }) { text = it.replace('\n', ' ').take(long) } }
        Box(Modifier.padding(start = 4.dp).heightIn(min = Touch).clickable(null, null, enabled = text.isNotBlank(), onClick = ::add).padding(12.dp), Alignment.Center) { Label("Agregar", 16.sp, weight = FontWeight.SemiBold, color = if (text.isBlank()) Dim else androidx.compose.ui.graphics.Color.White) }
    }
    Spacer(12.dp)
    Scroll {
        if (all.isNotEmpty()) Group(Modifier, all.mapIndexed { i, t -> { Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(t, 17.sp, Modifier.weight(1f).padding(vertical = 8.dp), FontWeight.Normal, lines = 2, lineHeight = 22.sp)
            Box(Modifier.size(Touch).semantics { contentDescription = "Borrar «$t»" }.clickable(null, null) { onRemove(i) }, Alignment.Center) { Icon(R.drawable.u_close, 16.dp, tint = Dim) }
        } } })
        Foot(foot)
    }
}

@Composable
internal fun ColumnScope.LockTodoSettings() = Writing(Prefs.todos.map { it.text }, "Escribe un pendiente", Todo.MOST, 50, "Hasta ${Todo.MOST}. Los tachas tocándolos en la pantalla de bloqueo.",
    { Prefs.saveTodos(Prefs.todos + Todo(it.last())) }, { i -> Prefs.saveTodos(Prefs.todos.filterIndexed { j, _ -> i != j }) })

@Composable
internal fun ColumnScope.LockPhraseSettings() = Prefs.lock.phrases.let { all ->
    fun save(v: List<String>) = Prefs.saveLock(Prefs.lock.copy(note = v.joinToString("\n")))
    Writing(all, "Una frase o un teléfono de contacto", 12, 60, "Con una sola, sale siempre esa. Con varias, cada día sale otra.", { save(it) }, { i -> save(all.filterIndexed { j, _ -> i != j }) })
}

@Composable
internal fun ColumnScope.LockCountSettings() {
    val context = LocalContext.current
    val day = runCatching { LocalDate.parse(Prefs.countDay) }.getOrNull()
    Field(Prefs.countName, "Qué esperas: el viaje, su cumpleaños…") { Prefs.saveCount(it.take(30), Prefs.countDay) }
    Spacer(12.dp)
    Group(Modifier, listOf { Option("Fecha", day?.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es"))) ?: "Elegir") {
        val d = day ?: LocalDate.now().plusDays(7)
        DatePickerDialog(context, android.R.style.Theme_DeviceDefault_Dialog_Alert, { _, y, m, n -> Prefs.saveCount(Prefs.countName, LocalDate.of(y, m + 1, n).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).apply { datePicker.minDate = System.currentTimeMillis() - 1000 }.show()
    } })
    Foot(if (day != null && day.isBefore(LocalDate.now())) "Esa fecha ya pasó, por eso no se muestra." else "Se muestra cuántos días faltan. Después de la fecha desaparece sola.")
}

@Composable
internal fun ColumnScope.LockAppSettings(apps: List<AppInfo>, host: Host) {
    Foot("Hasta cinco. Se abren después de la huella.")
    Spacer(10.dp)
    // Las ocultas con protección no salen aquí: tampoco quitan sitio.
    val row = Prefs.lockApps.filter { k -> apps.any { it.key == k } }
    AppGrid(apps, { it.key in row }) { a -> if (a.key in row) Prefs.saveLockApps(row - a.key) else if (row.size < 5) Prefs.saveLockApps(row + a.key) else host.say("Ya hay cinco. Quita una primero.") }
}
