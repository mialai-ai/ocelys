// Attention : Code généré par IA
package dev.miai.orbittouch.model

/**
 * Réglages de la Smart Island (phase 4).
 *
 * La pilule est affichée par le service d'accessibilité, comme les zones
 * de gestes et les boutons flottants. Les modules média et notifications
 * sont désactivés par défaut (opt-in) : l'accès aux notifications n'est
 * demandé que si l'un des deux est activé, et leur contenu n'est jamais
 * stocké ici — seuls les réglages ci-dessous sont persistés.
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
    // Modules, désactivables séparément.
    val batteryModule: Boolean = true,
    val torchModule: Boolean = true,
    val timerModule: Boolean = true,
    val mediaModule: Boolean = false,
    val notificationsModule: Boolean = false,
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
