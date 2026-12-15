// Attention : Code généré par IA
package dev.miai.orbittouch.service

import android.app.Notification
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.miai.orbittouch.data.SettingsStore
import dev.miai.orbittouch.island.IslandMedia
import dev.miai.orbittouch.island.IslandNotification
import dev.miai.orbittouch.island.IslandRuntime

/**
 * Écoute des notifications pour les modules média/notifications de la
 * Smart Island, en opt-in uniquement : l'utilisateur active l'accès dans
 * les réglages système seulement s'il active un de ces modules.
 *
 * Le contenu reste en mémoire (IslandRuntime), n'est jamais stocké ni
 * journalisé, et seules les applications choisies dans les réglages de
 * l'île peuvent apparaître dans le module notifications.
 */
class OrbitNotificationListener : NotificationListenerService() {

    private var mediaCallback: MediaController.Callback? = null
    private var registeredController: MediaController? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        IslandRuntime.onListenerConnected { key -> runCatching { cancelNotification(key) } }
        refresh()
    }

    override fun onListenerDisconnected() {
        unregisterMediaCallback()
        IslandRuntime.onListenerDisconnected()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refresh()
    }

    private fun refresh() {
        val settings = runCatching { SettingsStore(this).loadIsland() }.getOrNull()
        if (settings == null || !settings.enabled) {
            IslandRuntime.updateNotifications(emptyList())
            IslandRuntime.updateMedia(null)
            return
        }
        IslandRuntime.updateNotifications(
            if (settings.notificationsModule) {
                activeNotifications.orEmpty()
                    .filter { sbn ->
                        sbn.packageName in settings.notificationPackages &&
                            sbn.packageName != packageName &&
                            (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
                    }
                    .mapNotNull { sbn -> sbn.toIslandNotification() }
                    .sortedByDescending { it.postTime }
                    .take(5)
            } else {
                emptyList()
            },
        )
        IslandRuntime.updateMedia(
            if (settings.mediaModule) currentMedia(settings.notificationPackages) else null,
        )
    }

    private fun StatusBarNotification.toIslandNotification(): IslandNotification? {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return null
        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
        return IslandNotification(
            key = key,
            packageName = packageName,
            appLabel = appLabel,
            title = title,
            text = text,
            postTime = postTime,
            contentIntent = notification.contentIntent,
        )
    }

    private fun currentMedia(allowedPackages: Set<String>): IslandMedia? {
        val manager = getSystemService(MediaSessionManager::class.java) ?: return null
        val component = ComponentName(this, OrbitNotificationListener::class.java)
        val controllers = runCatching { manager.getActiveSessions(component) }
            .getOrDefault(emptyList())
            .filter { allowedPackages.isEmpty() || it.packageName in allowedPackages }
        val controller = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull() ?: run {
            unregisterMediaCallback()
            return null
        }
        registerMediaCallback(controller)
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            .ifBlank {
                metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty()
            }
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
            .ifBlank {
                metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty()
            }
        if (title.isBlank() && artist.isBlank()) return null
        return IslandMedia(
            packageName = controller.packageName,
            title = title.ifBlank { "Média" },
            artist = artist,
            isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING,
            controller = controller,
        )
    }

    private fun registerMediaCallback(controller: MediaController) {
        if (registeredController?.sessionToken == controller.sessionToken) return
        unregisterMediaCallback()
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
            override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
            override fun onSessionDestroyed() = refresh()
        }
        runCatching { controller.registerCallback(callback) }
        mediaCallback = callback
        registeredController = controller
    }

    private fun unregisterMediaCallback() {
        val controller = registeredController
        val callback = mediaCallback
        if (controller != null && callback != null) {
            runCatching { controller.unregisterCallback(callback) }
        }
        registeredController = null
        mediaCallback = null
    }
}
