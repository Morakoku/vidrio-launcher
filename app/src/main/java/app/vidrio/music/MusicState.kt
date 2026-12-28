package app.vidrio.music

import android.content.ComponentName
import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.Rating
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class PlayerSource(val pkg: String, val label: String)

/** Lo que suena en cualquier reproductor que publique una MediaSession, y sus controles. */
object MusicState {
    var hasAccess by mutableStateOf(false)
        private set
    var title by mutableStateOf<String?>(null)
        private set
    var artist by mutableStateOf<String?>(null)
        private set
    var album by mutableStateOf<String?>(null)
        private set
    var art by mutableStateOf<ImageBitmap?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var canSeek by mutableStateOf(false)
        private set
    var players by mutableStateOf<List<PlayerSource>>(emptyList())
        private set
    var current by mutableStateOf<PlayerSource?>(null)
        private set

    /** Volumen de la música, de 0 a 1. */
    var volume by mutableFloatStateOf(0f)
        private set
    /** null si el reproductor no deja marcar favoritas desde afuera. */
    /** Color de la carátula, para la letra. */
    var tint by mutableStateOf(androidx.compose.ui.graphics.Color.White)
        internal set
    var liked by mutableStateOf<Boolean?>(null)
        private set

    private var likeAction: PlaybackState.CustomAction? = null
    private val LIKE = Regex("like|heart|fav|thumb.?up|me gusta|save|guardar|collection", RegexOption.IGNORE_CASE)
    private val LIKED = Regex("unlike|remove|quitar|eliminar|liked|unfav|added|undo", RegexOption.IGNORE_CASE)
    private val DISLIKE = Regex("dislike|thumb.?down|no me gusta", RegexOption.IGNORE_CASE)

    private val scope: CoroutineScope = MainScope()
    private var app: Context? = null
    private var users = 0
    private var manager: MediaSessionManager? = null
    private var listener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var controller: MediaController? = null
    private var sessions: List<MediaController> = emptyList()
    private var chosen: String? = null
    private var artJob: Job? = null

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = show(metadata)
        override fun onPlaybackStateChanged(state: PlaybackState?) = showState(state)
        override fun onSessionDestroyed() = attach(null)
    }

    /** Varias pantallas usan este estado a la vez: cada start() lleva su stop(). */
    fun start(context: Context) {
        users++
        refresh(context)
    }

    fun stop() {
        users = (users - 1).coerceAtLeast(0)
        if (users == 0) release()
    }

    fun refreshIfUsed(context: Context) { if (users > 0) refresh(context) }

    fun refresh(context: Context) {
        release()
        val ctx = context.applicationContext
        app = ctx
        hasAccess = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        if (!hasAccess) return
        val sm = ctx.getSystemService(MediaSessionManager::class.java) ?: return
        val component = ComponentName(ctx, MusicListenerService::class.java)
        val l = MediaSessionManager.OnActiveSessionsChangedListener { pick(it) }
        runCatching {
            sm.addOnActiveSessionsChangedListener(l, component)
            manager = sm
            listener = l
            pick(sm.getActiveSessions(component))
        }
    }

    private fun release() {
        listener?.let { runCatching { manager?.removeOnActiveSessionsChangedListener(it) } }
        listener = null
        manager = null
        attach(null)
    }

    fun choose(pkg: String) {
        chosen = pkg
        pick(sessions)
    }

    private fun pick(list: List<MediaController>?) {
        sessions = list.orEmpty()
        players = sessions.map { PlayerSource(it.packageName, labelOf(it.packageName)) }.distinctBy { it.pkg }
        attach(
            sessions.firstOrNull { it.packageName == chosen }
                ?: sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: sessions.firstOrNull(),
        )
    }

    private fun labelOf(pkg: String): String = runCatching {
        val pm = app!!.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun attach(c: MediaController?) {
        controller?.unregisterCallback(callback)
        controller = c
        c?.registerCallback(callback)
        current = c?.let { PlayerSource(it.packageName, labelOf(it.packageName)) }
        show(c?.metadata)
        showState(c?.playbackState)
    }

    private fun showState(s: PlaybackState?) {
        playing = s?.state == PlaybackState.STATE_PLAYING || s?.state == PlaybackState.STATE_BUFFERING
        likeAction = s?.customActions?.firstOrNull { "${it.action} ${it.name}".let { t -> LIKE.containsMatchIn(t) && !DISLIKE.containsMatchIn(t) } }
        showLike()
        canSeek = ((s?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO) != 0L
    }

    private fun show(m: MediaMetadata?) {
        title = m?.getString(MediaMetadata.METADATA_KEY_TITLE)?.ifBlank { null }
        artist = (m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))?.ifBlank { null }
        album = m?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.ifBlank { null }
        durationMs = (m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        showLike()
        artJob?.cancel()
        val bitmap = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        art = bitmap?.asImageBitmap()
        if (bitmap == null && m != null) {
            val uri = m.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI) ?: m.getString(MediaMetadata.METADATA_KEY_ART_URI) ?: return
            artJob = scope.launch { art = withContext(Dispatchers.IO) { loadArt(uri) } }
        }
    }

    private fun showLike() {
        val action = likeAction
        val rating = controller?.metadata?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)
        liked = when {
            action != null -> LIKED.containsMatchIn("${action.action} ${action.name}")
            controller?.ratingType == Rating.RATING_HEART -> rating?.hasHeart() == true
            controller?.ratingType == Rating.RATING_THUMB_UP_DOWN -> rating?.isThumbUp == true
            else -> null
        }
    }

    fun toggleLike() {
        val c = controller ?: return
        val now = liked ?: return
        val action = likeAction
        when {
            action != null -> c.transportControls.sendCustomAction(action, null)
            c.ratingType == Rating.RATING_HEART -> c.transportControls.setRating(Rating.newHeartRating(!now))
            c.ratingType == Rating.RATING_THUMB_UP_DOWN ->
                c.transportControls.setRating(if (now) Rating.newUnratedRating(Rating.RATING_THUMB_UP_DOWN) else Rating.newThumbRating(true))
        }
        // El reproductor confirma con su propio aviso; esto solo evita la espera.
        liked = !now
    }

    fun readVolume(context: Context) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        volume = am.getStreamVolume(AudioManager.STREAM_MUSIC) / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
    }

    fun changeVolume(context: Context, v: Float) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        volume = v
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(v * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), 0) }
    }

    /** Datos de muestra para las pruebas de imagen. */
    internal fun sample(t: String?, a: String?, cover: ImageBitmap?, duration: Long) {
        hasAccess = true; title = t; artist = a; art = cover; durationMs = duration; playing = t != null; canSeek = true; liked = false; volume = .6f
        current = t?.let { PlayerSource("demo", "Spotify") }
    }

    private fun loadArt(uri: String): ImageBitmap? = runCatching {
        val stream = if (uri.startsWith("https://")) {
            (URL(uri).openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000 }.inputStream
        } else {
            app!!.contentResolver.openInputStream(Uri.parse(uri))
        }
        stream?.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    }.getOrNull()

    /** Posición calculada: el reproductor solo avisa cuando cambia de estado. */
    fun positionMs(): Long {
        val s = controller?.playbackState ?: return 0L
        val extra = if (s.state == PlaybackState.STATE_PLAYING) {
            ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
        } else 0L
        val p = (s.position + extra).coerceAtLeast(0L)
        return if (durationMs > 0) p.coerceAtMost(durationMs) else p
    }

    fun playPause() { controller?.transportControls?.let { if (playing) it.pause() else it.play() } }
    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
    fun seekTo(ms: Long) { controller?.transportControls?.seekTo(ms) }

    fun openPlayer(context: Context) {
        val c = controller ?: return
        val intent = context.packageManager.getLaunchIntentForPackage(c.packageName) ?: return
        runCatching { context.startActivity(intent) }
    }
}
