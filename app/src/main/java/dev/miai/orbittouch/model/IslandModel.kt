// Attention : Code généré par IA
package dev.miai.orbittouch.model

import org.json.JSONArray
import org.json.JSONObject

/** Préréglages de forme/position de la Smart Island (0.5.0). */
enum class IslandPreset(val label: String) {
    CAMERA("Poinçon central"),
    CORNER("Coin"),
    COMPACT("Pilule compacte"),
    WIDE("Île large"),
    CUSTOM("Personnalisé"),
}

/** Style de fond de l'île (0.5.1). OLED = noir complet uni, sans dégradé. */
enum class IslandBackgroundStyle(val label: String) {
    OLED_BLACK("Noir OLED uni"),
    GRADIENT("Dégradé"),
    TINTED("Teinté"),
}

/** Contenu affiché au repos, quand aucune activité n'est en cours. */
enum class IslandIdleWidget(val label: String) {
    MINIMAL("Discret"),
    CLOCK("Horloge"),
    BATTERY("Batterie"),
    DATE("Date"),
    NEXT_ALARM("Prochaine alarme"),
    NETWORK("Vitesse réseau"),
    UNREAD("Notifications non lues"),
    DO_NOT_DISTURB("Ne pas déranger"),
    ROTATING("Rotation"),
}

enum class IslandBubbleSide(val label: String) {
    LEFT("Bulle à gauche"), RIGHT("Bulle à droite"),
}

enum class IslandSwipeAction(val label: String) {
    NEXT("Activité suivante"), PREVIOUS("Activité précédente"),
    EXPAND("Déployer"), DISMISS("Masquer"),
    QUICK_LAUNCH("Lanceur rapide"), NONE("Aucune"),
}

enum class IslandLockPreset(val label: String) {
    ALL("Tout afficher"), MESSAGES("Messages seulement"),
    CALLS("Appels seulement"), OFF("Masquer sur l'écran verrouillé"),
}

/** Action de l'appui long sur l'île. */
enum class IslandLongPressAction(val label: String) {
    SETTINGS("Réglages de l'île"),
    QUICK_LAUNCHER("Lanceur rapide"),
}

/**
 * Réglages de la Smart Island.
 *
 * La pilule est affichée par le service d'accessibilité, comme les zones
 * de gestes et les boutons flottants. Les modules média et notifications
 * sont désactivés par défaut (opt-in) : l'accès aux notifications n'est
 * demandé que si l'un des deux est activé, et leur contenu n'est jamais
 * stocké ici — seuls les réglages ci-dessous sont persistés.
 *
 * Couleurs : 0 = valeur par défaut (fond sombre, texte clair, accent de
 * l'app). [useMaterialYou] fait suivre l'accent et le halo à la couleur
 * dynamique du fond d'écran (Android 12+) quand aucun accent explicite
 * n'est choisi.
 */
data class IslandSettings(
    val enabled: Boolean = false,
    val activeInApp: Boolean = true,
    /** Position horizontale en pourcentage de l'espace libre (0 = gauche). */
    val positionXPercent: Float = 50f,
    /** Décalage vertical depuis le haut de l'écran, en dp. */
    val offsetYDp: Float = 8f,
    /** Taille globale de la pilule, en pourcentage. */
    val sizePercent: Float = 100f,
    val opacityPercent: Float = 96f,
    /** Centrer la pilule sur le poinçon caméra quand il est détecté. */
    val alignCamera: Boolean = true,
    // Refonte 0.5.0 : préréglage, couleurs, interactions, paysage.
    val preset: IslandPreset = IslandPreset.CAMERA,
    val backgroundArgb: Long = 0L,
    val textArgb: Long = 0L,
    val accentArgb: Long = 0L,
    val glowArgb: Long = 0L,
    val backgroundStyle: IslandBackgroundStyle = IslandBackgroundStyle.OLED_BLACK,
    /** Bordure/halo autour de l'île. Désactivé par défaut (rendu OLED sobre). */
    val glowEnabled: Boolean = false,
    val idleWidget: IslandIdleWidget = IslandIdleWidget.MINIMAL,
    /** Afficher l'heure au repos/compact (sinon jamais dupliquée). */
    val idleShowClock: Boolean = true,
    /** Afficher la batterie au repos/compact. */
    val idleShowBattery: Boolean = true,
    val useMaterialYou: Boolean = false,
    /** Vitesse des animations de morphing, en pourcentage. */
    val animationSpeedPercent: Float = 100f,
    val longPressAction: IslandLongPressAction = IslandLongPressAction.QUICK_LAUNCHER,
    /** Réglages distincts en paysage (sinon ceux du portrait s'appliquent). */
    val separateLandscape: Boolean = false,
    val landscapePositionXPercent: Float = 50f,
    val landscapeOffsetYDp: Float = 8f,
    val landscapeSizePercent: Float = 90f,
    // Modules, désactivables séparément.
    val batteryModule: Boolean = true,
    val torchModule: Boolean = true,
    val timerModule: Boolean = true,
    val mediaModule: Boolean = false,
    val notificationsModule: Boolean = false,
    /** Vitesse réseau locale (TrafficStats), désactivée par défaut. */
    val networkSpeedModule: Boolean = false,
    /** Événements système transitoires (casque, silencieux, Wi-Fi…). */
    val systemEventsModule: Boolean = false,
    // Catégories d'événements système, activables séparément.
    val systemEventAirplane: Boolean = true,
    val systemEventWifi: Boolean = true,
    val systemEventMobileData: Boolean = true,
    val systemEventBluetooth: Boolean = true,
    val systemEventAudio: Boolean = true,
    val systemEventBattery: Boolean = true,
    val systemEventRotation: Boolean = true,
    /**
     * Applications dont les notifications peuvent apparaître dans l'île.
     * Vide = aucune notification affichée (filtrage strict, opt-in par app).
     * Pour le média, le filtre ne s'applique que si la liste n'est pas vide.
     */
    val notificationPackages: Set<String> = emptySet(),
    // --- Clone Smart Island (0.8.0), réécriture fidèle, voir crédits ---
    val cornerRadiusDp: Float = 999f,
    val bubbleSide: IslandBubbleSide = IslandBubbleSide.RIGHT,
    val notchDocked: Boolean = false,
    val gestureSensitivityDp: Float = 28f,
    val hapticStrength: Float = 50f,
    val swipeLeftAction: IslandSwipeAction = IslandSwipeAction.NEXT,
    val swipeRightAction: IslandSwipeAction = IslandSwipeAction.PREVIOUS,
    val swipeUpAction: IslandSwipeAction = IslandSwipeAction.DISMISS,
    val swipeDownAction: IslandSwipeAction = IslandSwipeAction.EXPAND,
    val idleRotateSeconds: Float = 15f,
    val idleWidgetOrder: List<IslandIdleWidget> = listOf(
        IslandIdleWidget.CLOCK, IslandIdleWidget.BATTERY,
        IslandIdleWidget.DATE, IslandIdleWidget.NEXT_ALARM,
        IslandIdleWidget.NETWORK, IslandIdleWidget.UNREAD,
        IslandIdleWidget.DO_NOT_DISTURB,
    ),
    val idlePinnedWidget: IslandIdleWidget? = null,
    val networkThresholdKbps: Float = 0f,
    val groupNotifications: Boolean = true,
    val notificationCooldownSeconds: Float = 0f,
    val excludedPackages: Set<String> = emptySet(),
    val lockPreset: IslandLockPreset = IslandLockPreset.ALL,
    val privacyDots: Boolean = true,
    val historyEnabled: Boolean = false,
    val systemEventVpn: Boolean = true,
    val systemEventUsb: Boolean = true,
    val systemEventHotspot: Boolean = true,
    val systemEventRecording: Boolean = true,
    val systemEventBatterySaver: Boolean = true,
    // Minuteur : durée réglée, puis état courant. L'échéance est persistée
    // pour que le compte à rebours survive à un redémarrage du service.
    val timerDurationMinutes: Float = 5f,
    val timerRunning: Boolean = false,
    val timerEndEpochMs: Long = 0L,
    val timerRemainingMs: Long = 0L,
) {
    /** Temps restant du minuteur, ou null si aucun minuteur n'est engagé. */
    fun timerRemainingNow(nowMs: Long = System.currentTimeMillis()): Long? = when {
        timerRunning && timerEndEpochMs > 0L -> timerEndEpochMs - nowMs
        !timerRunning && timerRemainingMs > 0L -> timerRemainingMs
        else -> null
    }

    val timerFinished: Boolean
        get() = timerRunning && timerEndEpochMs > 0L &&
            System.currentTimeMillis() >= timerEndEpochMs

    /** Réglages clone Smart Island en JSON tolérant (préférences + sauvegarde). */
    fun cloneJson(): JSONObject = JSONObject().apply {
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
        put("bubbleSide", bubbleSide.name)
        put("notchDocked", notchDocked)
        put("gestureSensitivityDp", gestureSensitivityDp.toDouble())
        put("hapticStrength", hapticStrength.toDouble())
        put("swipeLeftAction", swipeLeftAction.name)
        put("swipeRightAction", swipeRightAction.name)
        put("swipeUpAction", swipeUpAction.name)
        put("swipeDownAction", swipeDownAction.name)
        put("idleRotateSeconds", idleRotateSeconds.toDouble())
        put("idleWidgetOrder", JSONArray().apply {
            idleWidgetOrder.forEach { put(it.name) }
        })
        put("idlePinnedWidget", idlePinnedWidget?.name ?: "")
        put("networkThresholdKbps", networkThresholdKbps.toDouble())
        put("groupNotifications", groupNotifications)
        put("notificationCooldownSeconds", notificationCooldownSeconds.toDouble())
        put("excludedPackages", JSONArray().apply {
            excludedPackages.forEach { put(it) }
        })
        put("lockPreset", lockPreset.name)
        put("privacyDots", privacyDots)
        put("historyEnabled", historyEnabled)
        put("systemEventVpn", systemEventVpn)
        put("systemEventUsb", systemEventUsb)
        put("systemEventHotspot", systemEventHotspot)
        put("systemEventRecording", systemEventRecording)
        put("systemEventBatterySaver", systemEventBatterySaver)
    }

    fun withCloneJson(json: JSONObject?): IslandSettings {
        if (json == null) return this
        fun <T : Enum<T>> enumOr(key: String, values: Array<T>, default: T): T =
            values.firstOrNull { it.name == json.optString(key, "") } ?: default
        val order = json.optJSONArray("idleWidgetOrder")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                IslandIdleWidget.entries.firstOrNull {
                    it.name == array.optString(index, "")
                }
            }.filter {
                it != IslandIdleWidget.MINIMAL && it != IslandIdleWidget.ROTATING
            }.distinct()
        }.orEmpty()
        val excluded = json.optJSONArray("excludedPackages")?.let { array ->
            (0 until array.length()).map { array.optString(it, "") }
                .filter { it.isNotBlank() }.toSet()
        }.orEmpty()
        return copy(
            cornerRadiusDp = json.optDouble("cornerRadiusDp", cornerRadiusDp.toDouble())
                .toFloat().coerceIn(8f, 999f),
            bubbleSide = enumOr("bubbleSide", IslandBubbleSide.entries.toTypedArray(), bubbleSide),
            notchDocked = json.optBoolean("notchDocked", notchDocked),
            gestureSensitivityDp = json.optDouble(
                "gestureSensitivityDp", gestureSensitivityDp.toDouble(),
            ).toFloat().coerceIn(12f, 80f),
            hapticStrength = json.optDouble("hapticStrength", hapticStrength.toDouble())
                .toFloat().coerceIn(0f, 100f),
            swipeLeftAction = enumOr(
                "swipeLeftAction", IslandSwipeAction.entries.toTypedArray(), swipeLeftAction,
            ),
            swipeRightAction = enumOr(
                "swipeRightAction", IslandSwipeAction.entries.toTypedArray(), swipeRightAction,
            ),
            swipeUpAction = enumOr(
                "swipeUpAction", IslandSwipeAction.entries.toTypedArray(), swipeUpAction,
            ),
            swipeDownAction = enumOr(
                "swipeDownAction", IslandSwipeAction.entries.toTypedArray(), swipeDownAction,
            ),
            idleRotateSeconds = json.optDouble(
                "idleRotateSeconds", idleRotateSeconds.toDouble(),
            ).toFloat().coerceIn(3f, 120f),
            idleWidgetOrder = order.ifEmpty { idleWidgetOrder },
            idlePinnedWidget = IslandIdleWidget.entries.firstOrNull {
                it.name == json.optString("idlePinnedWidget", "")
            },
            networkThresholdKbps = json.optDouble(
                "networkThresholdKbps", networkThresholdKbps.toDouble(),
            ).toFloat().coerceIn(0f, 100_000f),
            groupNotifications = json.optBoolean("groupNotifications", groupNotifications),
            notificationCooldownSeconds = json.optDouble(
                "notificationCooldownSeconds", notificationCooldownSeconds.toDouble(),
            ).toFloat().coerceIn(0f, 3600f),
            excludedPackages = excluded,
            lockPreset = enumOr("lockPreset", IslandLockPreset.entries.toTypedArray(), lockPreset),
            privacyDots = json.optBoolean("privacyDots", privacyDots),
            historyEnabled = json.optBoolean("historyEnabled", historyEnabled),
            systemEventVpn = json.optBoolean("systemEventVpn", systemEventVpn),
            systemEventUsb = json.optBoolean("systemEventUsb", systemEventUsb),
            systemEventHotspot = json.optBoolean("systemEventHotspot", systemEventHotspot),
            systemEventRecording = json.optBoolean(
                "systemEventRecording", systemEventRecording,
            ),
            systemEventBatterySaver = json.optBoolean(
                "systemEventBatterySaver", systemEventBatterySaver,
            ),
        )
    }
}
