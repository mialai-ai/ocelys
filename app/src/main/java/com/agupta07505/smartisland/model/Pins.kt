/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Épingles capture d'écran (1.3.0) : le concept de base demandé par
 * Miai — capturer l'écran au premier plan, choisir une zone, garder
 * la miniature flottante déplaçable. L'ancienne variante texte seul
 * (1.2.0) est retirée : les épingles sans image sont abandonnées à
 * la lecture, sans migration silencieuse du contenu.
 *
 * Capacité et consentement, en toute transparence : la capture passe
 * par AccessibilityService.takeScreenshot (Android 11+), qui exige
 * android:canTakeScreenshot="true" dans la configuration du service
 * d'accessibilité. Cette capacité est donc déclarée pour le service
 * entier, pour tous les utilisateurs, dès l'installation — elle ne
 * peut pas être déclarée au cas par cas. En contrepartie, elle est
 * dormante : désactivée par défaut ici, aucun code ne capture tant
 * que l'utilisateur n'a pas donné son consentement explicite dans
 * l'écran Épingles (consentGiven, faux par défaut) ET déclenché
 * lui-même l'action de capture. Aucune permission réseau, image
 * locale uniquement (fichiers privés de l'app), jamais exportée par
 * la sauvegarde. Les fenêtres sécurisées (FLAG_SECURE) sont
 * refusées ou noires par Android : Ocelys ne contourne rien.
 * Après une mise à jour qui change la configuration du service,
 * Android/MIUI peut exiger de désactiver puis réactiver le service
 * d'accessibilité pour reconnaître la nouvelle capacité ; l'app le
 * dit dans l'écran de consentement et en cas d'échec de capture.
 *
 * Plafonds : 24 épingles conservées, 6 flottantes visibles.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class PinItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    /** Nom de fichier image local (dossier privé pins/), jamais un chemin. */
    val imageFile: String = "",
    val imageWidthPx: Int = 0,
    val imageHeightPx: Int = 0,
    /** Paquet de l'app au premier plan lors de la capture, si connu. */
    val sourcePackage: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    /** Position du centre, en pour cent de l'écran. */
    val xPercent: Float = 78f,
    val yPercent: Float = 30f,
    /** Réduite en icône discrète, ou déployée en miniature. */
    val collapsed: Boolean = false,
    /** Largeur déployée en dp, redimensionnable au doigt (BUG-063). */
    val widthDp: Int = DEFAULT_WIDTH_DP,
    /** Affichée en flottant ; sinon seulement dans la liste. */
    val floating: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("imageFile", imageFile)
        put("imageWidthPx", imageWidthPx)
        put("imageHeightPx", imageHeightPx)
        put("sourcePackage", sourcePackage)
        put("createdAtMs", createdAtMs)
        put("xPercent", xPercent.toDouble())
        put("yPercent", yPercent.toDouble())
        put("collapsed", collapsed)
        put("widthDp", widthDp)
        put("floating", floating)
    }

    companion object {
        const val DEFAULT_WIDTH_DP = 248
        const val MIN_WIDTH_DP = 120
        const val MAX_WIDTH_DP = 420
        private val SAFE_FILE_NAME = Regex("[A-Za-z0-9._-]{1,80}")

        fun isSafeImageFile(name: String): Boolean =
            name.isNotBlank() && SAFE_FILE_NAME.matches(name) &&
                !name.contains("..")

        fun fromJson(json: JSONObject?): PinItem? {
            if (json == null) return null
            // Anciennes épingles texte seul (1.2.0) : retirées, pas
            // conservées en variante dégradée (décision de Miai).
            val imageFile = json.optString("imageFile", "")
            if (!isSafeImageFile(imageFile)) return null
            fun percent(key: String, default: Float): Float {
                val raw = (json.opt(key) as? Number)?.toFloat() ?: default
                return if (raw.isFinite()) raw.coerceIn(0f, 100f) else default
            }
            return PinItem(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                title = json.optString("title", "").take(120),
                imageFile = imageFile,
                imageWidthPx = json.optInt("imageWidthPx", 0).coerceIn(0, 8192),
                imageHeightPx = json.optInt("imageHeightPx", 0).coerceIn(0, 8192),
                sourcePackage = json.optString("sourcePackage", "").take(200),
                createdAtMs = json.optLong("createdAtMs", 0L),
                xPercent = percent("xPercent", 78f),
                yPercent = percent("yPercent", 30f),
                collapsed = json.opt("collapsed") as? Boolean ?: false,
                widthDp = json.optInt("widthDp", DEFAULT_WIDTH_DP)
                    .coerceIn(MIN_WIDTH_DP, MAX_WIDTH_DP),
                floating = json.opt("floating") as? Boolean ?: true
            )
        }
    }
}

data class PinsSettings(
    /** Interrupteur général : désactivé par défaut. */
    val enabled: Boolean = false,
    /**
     * Consentement explicite à la capture d'écran, donné dans
     * l'écran Épingles après explication. Faux par défaut, jamais
     * accordé par une sauvegarde importée, révocable à tout moment.
     * Sans lui, aucune capture n'est possible, même si [enabled].
     */
    val consentGiven: Boolean = false,
    val pins: List<PinItem> = emptyList()
) {
    /** Capture possible seulement avec interrupteur ET consentement. */
    val captureAllowed: Boolean get() = enabled && consentGiven

    val floatingPins: List<PinItem>
        get() = if (!enabled) emptyList()
        else pins.filter { it.floating }.take(MAX_FLOATING)

    fun withPin(pin: PinItem): PinsSettings {
        var next = listOf(pin) + pins.filterNot { it.id == pin.id }
        var floatingSeen = 0
        next = next.map { item ->
            if (!item.floating) item else {
                floatingSeen++
                if (floatingSeen > MAX_FLOATING) item.copy(floating = false) else item
            }
        }
        if (next.size > MAX_PINS) {
            val overflow = next.size - MAX_PINS
            val dropIds = (next.asReversed().filter { !it.floating } +
                next.asReversed().filter { it.floating })
                .take(overflow).map { it.id }.toSet()
            next = next.filterNot { it.id in dropIds }
        }
        return copy(pins = next)
    }

    fun withUpdated(pin: PinItem): PinsSettings =
        copy(pins = pins.map { if (it.id == pin.id) pin else it })

    fun without(id: String): PinsSettings =
        copy(pins = pins.filterNot { it.id == id })

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("consentGiven", consentGiven)
        put("pins", JSONArray().apply { pins.forEach { put(it.toJson()) } })
    }

    /**
     * Export de sauvegarde : aucune image, aucun contenu d'épingle,
     * et le consentement ne voyage pas. Seul l'interrupteur est
     * noté ; à l'import il ne s'applique que si le consentement a
     * déjà été donné sur cet appareil.
     */
    fun toBackupJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("pinsExcluded", true)
        put("imagesExcluded", true)
    }

    companion object {
        val Default = PinsSettings()
        const val MAX_PINS = 24
        const val MAX_FLOATING = 6

        fun fromJson(json: JSONObject?): PinsSettings {
            if (json == null) return Default
            val array = json.optJSONArray("pins")
            val pins = if (array == null) emptyList() else
                (0 until minOf(array.length(), MAX_PINS))
                    .mapNotNull { PinItem.fromJson(array.optJSONObject(it)) }
                    .distinctBy { it.id }
            return PinsSettings(
                enabled = json.opt("enabled") as? Boolean ?: false,
                consentGiven = json.opt("consentGiven") as? Boolean ?: false,
                pins = pins
            )
        }

        /**
         * Import de sauvegarde : épingles et images locales
         * préservées, consentement local préservé (jamais accordé
         * par l'import), interrupteur appliqué seulement si le
         * consentement local existe déjà.
         */
        fun fromBackupJson(json: JSONObject?, current: PinsSettings): PinsSettings {
            if (json == null) return current
            val importedEnabled = json.opt("enabled") as? Boolean
                ?: current.enabled
            return current.copy(
                enabled = importedEnabled && current.consentGiven
            )
        }
    }
}
