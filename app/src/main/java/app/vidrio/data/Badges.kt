package app.vidrio.data

import android.app.Notification
import android.os.Process
import android.service.notification.NotificationListenerService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

/** Una notificación, sin su contenido: solo lo necesario para contarla. */
data class Note(val app: String, val group: String?, val summary: Boolean, val messages: Int = 1, val total: Int = 0)

/** Cuántas notificaciones pendientes tiene cada aplicación. No se guarda ni sale del celular. */
object Badges {
    var counts by mutableStateOf<Map<String, Int>>(emptyMap()); internal set
    private val ask = Channel<Unit>(Channel.CONFLATED)

    fun refresh() { ask.trySend(Unit) }

    /** Vuelve a contar cuando algo cambia, como mucho unas seis veces por segundo. */
    suspend fun follow(service: NotificationListenerService) {
        for (x in ask) {
            counts = if (Prefs.badges) runCatching { tally(read(service)) }.getOrDefault(emptyMap()) else emptyMap()
            delay(150)
        }
    }

    private fun read(service: NotificationListenerService): List<Note> {
        val order = service.currentRanking
        val rank = NotificationListenerService.Ranking()
        val users = service.getSystemService(android.os.UserManager::class.java)
        return service.activeNotifications.orEmpty().mapNotNull { s ->
            val n = s.notification
            // Fuera lo fijo (descargas, reproductores) y lo que la persona apagó en los ajustes de Android.
            if (!s.isClearable || n.category == Notification.CATEGORY_TRANSPORT || n.category == Notification.CATEGORY_PROGRESS) return@mapNotNull null
            if (order.getRanking(s.key, rank) && !rank.canShowBadge()) return@mapNotNull null
            @Suppress("DEPRECATION") val messages = n.extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.size ?: 1
            // Las de una copia, a su cuenta.
            val app = if (s.user == Process.myUserHandle()) s.packageName else s.packageName + "#" + users.getSerialNumberForUser(s.user)
            Note(app, n.group, n.flags and Notification.FLAG_GROUP_SUMMARY != 0, messages.coerceAtLeast(1), n.number)
        }
    }

    /** El resumen de un grupo no cuenta si sus notificaciones están. Si la aplicación da su propio total y es mayor, vale ese. */
    fun tally(notes: List<Note>): Map<String, Int> = notes.groupBy { it.app }.mapValues { (_, all) ->
        val real = all.filterNot { s -> s.summary && all.any { !it.summary && it.group == s.group } }
        maxOf(real.sumOf { it.messages }, all.maxOf { it.total })
    }
}
