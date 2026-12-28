package app.vidrio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.media.AudioManager
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.Event
import app.vidrio.data.LockPart
import app.vidrio.data.Phone
import app.vidrio.data.Prefs
import app.vidrio.data.Weather
import app.vidrio.data.countdown
import app.vidrio.data.piecesOf
import java.time.LocalDateTime
import kotlinx.coroutines.delay

/** Una debajo de otra hasta donde quepan; la que no cabe entera no sale. */
@Composable
private fun Fit(modifier: Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { all, c ->
    val gap = 8.dp.roundToPx()
    var y = 0
    val shown = ArrayList<Pair<androidx.compose.ui.layout.Placeable, Int>>()
    for (m in all) {
        val p = m.measure(c.copy(minWidth = 0, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        if (p.height == 0) continue
        if (y + p.height > c.maxHeight) break
        shown += p to y; y += p.height + gap
    }
    layout(c.maxWidth, c.maxHeight) { shown.forEach { (p, at) -> p.place(0, at) } }
}

/** Las secciones que la persona eligió para la pantalla de bloqueo. Nada de aquí abre el celular sin la huella. */
@Composable
internal fun LockParts(scene: Scene, apps: List<AppInfo>, active: Boolean, torch: Boolean?, act: LockActions, modifier: Modifier) {
    val context = LocalContext.current
    val parts = piecesOf(Prefs.lockParts, LockPart.entries).filter { it.second }.map { it.first }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(active) { while (true) { now = LocalDateTime.now(); delay(60_000L - System.currentTimeMillis() % 60_000L + 20) } }
    Fit(modifier) { parts.forEach { p -> when (p) {
        LockPart.Hours -> {
            val list = Weather.ahead(now)
            if (Prefs.city.isNotEmpty() && list.isNotEmpty()) Plate(scene) { Row(Modifier.fillMaxWidth().padding(6.dp, 10.dp)) { list.forEachIndexed { i, h ->
                val time = if (i == 0) "Ahora" else Phone.hour(context, h.at)
                Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = "$time: ${h.degrees} grados, ${h.sky}" }, horizontalAlignment = Alignment.CenterHorizontally) { Label(time, 12.sp, color = Dim); Label("${h.degrees}°", 18.sp, weight = FontWeight.SemiBold) }
            } } }
        }
        LockPart.Event -> {
            val e by produceState<Event?>(null, active, now.minute / 5, Phone.asked) { value = Phone.event(context) }
            e?.let { v -> Plate(scene) { Line({ act.after { Phone.calendar(context, v.begin) } }) {
                Icon(R.drawable.u_recent, 20.dp); Label(if (Prefs.lockEventName) v.title else "Próxima cita", 16.sp, Modifier.weight(1f), FontWeight.Normal); Label(Phone.moment(context, v.begin, now.toLocalDate()), 15.sp, color = Dim)
            } } }
        }
        LockPart.Alarm -> remember(now, active) { Phone.alarm(context) }?.let { at -> Plate(scene) { Row(Modifier.fillMaxWidth().padding(16.dp, 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(R.drawable.u_alarm, 20.dp); Label("Alarma", 16.sp, Modifier.weight(1f), FontWeight.Normal); Label(Phone.moment(context, at, now.toLocalDate()), 15.sp, color = Dim)
        } } }
        LockPart.Battery -> remember(now, active) { Phone.power(context) }?.let { b -> Plate(scene) { Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp), Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Icon(R.drawable.u_bat, 21.dp); Label("${b.level} %", 16.sp, Modifier.weight(1f)); if (b.charging) Label(if (b.level >= 100) "Llena" else if (b.leftMs > 0) "Llena en ${Phone.span(b.leftMs)}" else "Cargando", 15.sp, color = Dim) }
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color(0x38FFFFFF))) { Box(Modifier.fillMaxWidth(b.level.coerceIn(0, 100) / 100f).fillMaxHeight().clip(CircleShape).background(Color.White)) }
        } } }
        LockPart.Count -> countdown(Prefs.countName, Prefs.countDay, now.toLocalDate())?.let { (n, what) -> Plate(scene) { Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Label(n, 28.sp, weight = FontWeight.SemiBold); Label(what, 16.sp, Modifier.weight(1f), FontWeight.Normal, lines = 2, lineHeight = 20.sp)
        } } }
        LockPart.Todo -> if (Prefs.todos.isNotEmpty()) Plate(scene) { Prefs.todos.forEachIndexed { i, t ->
            Line({ Prefs.saveTodos(Prefs.todos.mapIndexed { j, o -> if (i == j) o.copy(done = !o.done) else o }) }, Modifier.semantics(mergeDescendants = true) { role = androidx.compose.ui.semantics.Role.Checkbox; toggleableState = ToggleableState(t.done) }) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(if (t.done) Color.White else Color.Transparent).border(1.6.dp, Color.White, CircleShape), Alignment.Center) { if (t.done) Label("✓", 13.sp, color = Color.Black, weight = FontWeight.Bold) }
                Label(t.text, 16.sp, Modifier.weight(1f), FontWeight.Normal, if (t.done) Dim else Color.White)
            }
        } }
        LockPart.Apps -> {
            val list = remember(apps, Prefs.lockApps) { val by = apps.associateBy { it.key }; Prefs.lockApps.mapNotNull(by::get) }
            if (list.isNotEmpty()) Plate(scene) { Row(Modifier.fillMaxWidth().padding(6.dp, 4.dp, 6.dp, 12.dp)) { list.forEach { a -> AppCell(a, Modifier.weight(1f), w = 48.dp) { b, _ -> act.open(b) } } } }
        }
        LockPart.Tools -> {
            var rings by remember(now, active) { mutableStateOf(Phone.rings(context)) }
            Plate(scene) { Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                if (torch != null) Tool(R.drawable.u_torch, "Linterna", torch, act.torch)
                Tool(if (rings == AudioManager.RINGER_MODE_NORMAL) R.drawable.u_sound else R.drawable.u_vibra, when (rings) { AudioManager.RINGER_MODE_NORMAL -> "Con sonido"; AudioManager.RINGER_MODE_VIBRATE -> "En vibrar"; else -> "En silencio" }) { rings = Phone.ring(context) }
                Tool(R.drawable.u_wifi, "Wifi") { act.after { Phone.wifi(context) } }
                Tool(R.drawable.u_bt, "Bluetooth") { act.after { Phone.bluetooth(context) } }
            } }
        }
    } } }
}
