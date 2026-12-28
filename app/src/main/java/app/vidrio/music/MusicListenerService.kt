package app.vidrio.music

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.vidrio.data.Badges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android solo deja controlar los reproductores y contar notificaciones a quien tenga este permiso.
 * No cambiar el nombre de la clase: el permiso va unido a él y la persona tendría que darlo otra vez.
 */
class MusicListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() { super.onCreate(); scope.launch { Badges.follow(this@MusicListenerService) } }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
    override fun onListenerConnected() { MusicState.refreshIfUsed(this); Badges.refresh() }
    override fun onListenerDisconnected() = Badges.refresh()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = Badges.refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Badges.refresh()
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = Badges.refresh()
}
