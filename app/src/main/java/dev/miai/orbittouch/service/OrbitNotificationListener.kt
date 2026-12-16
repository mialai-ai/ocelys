// Attention : Code généré par IA
package dev.miai.orbittouch.service

import android.app.Notification
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.miai.orbittouch.data.SettingsStore
import dev.miai.orbittouch.island.IslandMedia
import dev.miai.orbittouch.island.IslandNotification
import dev.miai.orbittouch.island.IslandNotificationAction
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

    private val lastShownByPackage = mutableMapOf<String, Long>()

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
                val now = System.currentTimeMillis()
                val cooldownMs =
                    (settings.notificationCooldownSeconds * 1000f).toLong()
                activeNotifications.orEmpty()
                    .filter { sbn ->
                        sbn.packageName in settings.notificationPackages &&
                            sbn.packageName !in settings.excludedPackages &&
                            sbn.packageName != packageName &&
                            (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
                    }
                    .mapNotNull { sbn -> sbn.toIslandNotification() }
                    .filter { notification ->
                        // Cooldown anti-rafale par application (clone Smart Island).
                        if (cooldownMs <= 0L || notification.isCall) {
                            true
                        } else {
                            val last = lastShownByPackage[notification.packageName] ?: 0L
                            val allowed = now - last >= cooldownMs ||
                                IslandRuntime.notifications.any {
                                    it.key == notification.key
                                }
                            if (allowed) {
                                lastShownByPackage[notification.packageName] = now
                            }
                            allowed
                        }
                    }
                    .sortedWith(
                        compareByDescending<IslandNotification> { it.isCall }
                            .thenByDescending { it.postTime },
                    )
                    .take(12)
            } else {
                emptyList()
            },
            keepHistory = settings.historyEnabled,
        )
        IslandRuntime.updateMedia(
            if (settings.mediaModule) currentMedia(settings.notificationPackages) else null,
        )
    }

    private fun StatusBarNotification.toIslandNotification(): IslandNotification? {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = listOf(
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty(),
        ).firstOrNull { it.isNotBlank() }.orEmpty()
        if (title.isBlank() && text.isBlank()) return null
        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
        val iconBitmap = runCatching {
            val large = extras.getParcelable<Bitmap>(Notification.EXTRA_LARGE_ICON)
            large ?: notification.smallIcon?.loadDrawable(this@OrbitNotificationListener)?.toBitmap(96)
                ?: packageManager.getApplicationIcon(packageName).toBitmap(96)
        }.getOrNull()
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressValue = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val progressIndeterminate =
            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val progress = if (progressMax > 0 && !progressIndeterminate) {
            (progressValue.toFloat() / progressMax).coerceIn(0f, 1f)
        } else {
            null
        }
        val actions = notification.actions.orEmpty().map { action ->
            IslandNotificationAction(
                title = action.title?.toString().orEmpty(),
                pendingIntent = action.actionIntent,
                remoteInputs = action.remoteInputs?.toList().orEmpty(),
            )
        }.filter { it.title.isNotBlank() }
        return IslandNotification(
            key = key,
            packageName = packageName,
            appLabel = appLabel,
            title = title,
            text = text,
            postTime = postTime,
            contentIntent = notification.contentIntent,
            icon = iconBitmap,
            category = notification.category,
            progress = progress,
            actions = actions,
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
        val artwork = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val playback = controller.playbackState
        val position = if (playback != null) {
            val elapsed = if (playback.state == PlaybackState.STATE_PLAYING) {
                (SystemClock.elapsedRealtime() - playback.lastPositionUpdateTime)
                    .coerceAtLeast(0L)
            } else {
                0L
            }
            (playback.position + elapsed).coerceAtLeast(0L)
        } else {
            0L
        }
        return IslandMedia(
            packageName = controller.packageName,
            title = title.ifBlank { "Média" },
            artist = artist,
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            controller = controller,
            artwork = artwork,
            positionMs = position,
            durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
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

/** Convertit une icône en bitmap borné, gardé en mémoire seulement. */
private fun Drawable.toBitmap(sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, sizePx, sizePx)
    draw(canvas)
    return bitmap
}
