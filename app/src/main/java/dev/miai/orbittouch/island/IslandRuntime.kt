// Attention : Code généré par IA
package dev.miai.orbittouch.island

import android.app.PendingIntent
import android.graphics.Bitmap
import android.media.session.MediaController
import android.media.session.PlaybackState

/** Notification affichable dans l'île. En mémoire seulement, jamais stockée. */
data class IslandNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val contentIntent: PendingIntent?,
    /** Icône de l'app ou grande icône, en mémoire seulement. */
    val icon: Bitmap? = null,
)

/** Session média active. En mémoire seulement, jamais stockée. */
data class IslandMedia(
    val packageName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val controller: MediaController,
    val artwork: Bitmap? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

/**
 * État vivant de la Smart Island alimenté par le service d'écoute des
 * notifications (opt-in). Aucun contenu n'est persisté ni journalisé :
 * tout disparaît avec le processus.
 */
object IslandRuntime {

    @Volatile
    var listenerConnected: Boolean = false
        private set

    @Volatile
    var notifications: List<IslandNotification> = emptyList()
        private set

    @Volatile
    var media: IslandMedia? = null
        private set

    private val listeners = mutableSetOf<() -> Unit>()
    private var cancelNotification: ((String) -> Unit)? = null

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        listeners.toList().forEach { runCatching { it() } }
    }

    fun onListenerConnected(cancel: (String) -> Unit) {
        listenerConnected = true
        cancelNotification = cancel
        notifyListeners()
    }

    fun onListenerDisconnected() {
        listenerConnected = false
        notifications = emptyList()
        media = null
        cancelNotification = null
        notifyListeners()
    }

    fun updateNotifications(list: List<IslandNotification>) {
        notifications = list
        notifyListeners()
    }

    fun updateMedia(value: IslandMedia?) {
        media = value
        notifyListeners()
    }

    fun dismissNotification(key: String) {
        runCatching { cancelNotification?.invoke(key) }
        notifications = notifications.filter { it.key != key }
        notifyListeners()
    }

    fun mediaPlayPause() {
        val current = media ?: return
        runCatching {
            if (current.controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                current.controller.transportControls.pause()
            } else {
                current.controller.transportControls.play()
            }
        }
    }

    fun mediaNext() {
        runCatching { media?.controller?.transportControls?.skipToNext() }
    }

    fun mediaPrevious() {
        runCatching { media?.controller?.transportControls?.skipToPrevious() }
    }
}
