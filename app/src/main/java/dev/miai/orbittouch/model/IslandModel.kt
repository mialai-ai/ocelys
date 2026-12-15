// Attention : Code généré par IA
package dev.miai.orbittouch.model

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
    ROTATING("Rotation"),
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
}
