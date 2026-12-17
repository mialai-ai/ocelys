/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Personnalisation par application (1.2.0, phase 1) : exceptions par
 * application au premier plan, sur le modèle global + exception déjà
 * utilisé pour l'animation et l'opacité (BUG-011). Chaque champ vaut
 * null = « Suit le global » ; une valeur = « Exception » pour cette
 * application seulement. Aucun réglage global n'est écrasé : l'effet
 * est calculé à l'usage, au changement d'application au premier plan
 * (service d'accessibilité existant, aucun usage-stats, aucun réseau).
 *
 * Précédence, du plus spécifique au plus général :
 * 1. exception par application (ce fichier),
 * 2. profil Ocelys actif (model/Tools.kt, gestes/éléments),
 * 3. exclusions d'île existantes et réglages globaux.
 * Les exclusions d'île existantes restent donc le « global » de l'île :
 * revenir au global pour une application les retrouve telles quelles,
 * sans perte à la migration.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject

/** État de l'île imposé pour une application ; null = suit le global. */
enum class AppIslandMode { Visible, Hidden, Static }

data class AppProfileOverride(
    val packageName: String,
    val islandMode: AppIslandMode? = null,
    /** Ouverture en grand automatique pendant que l'app est au premier plan. */
    val autoExpand: Boolean? = null,
    val gestures: Boolean? = null,
    val elements: Boolean? = null,
    /** Panneaux autorisés/interdits pendant que l'app est au premier plan. */
    val panels: Boolean? = null,
    /** Opacité des panneaux pour cette app, en pour cent (40 à 100). */
    val panelOpacityPercent: Float? = null
) {
    val isEmpty: Boolean
        get() = islandMode == null && autoExpand == null && gestures == null &&
            elements == null && panels == null && panelOpacityPercent == null

    /** Nombre d'exceptions actives, pour le résumé dans la liste des apps. */
    val exceptionCount: Int
        get() = listOf(
            islandMode != null, autoExpand != null, gestures != null,
            elements != null, panels != null, panelOpacityPercent != null
        ).count { it }

    fun toJson(): JSONObject = JSONObject().apply {
        put("packageName", packageName)
        islandMode?.let { put("islandMode", it.name) }
        autoExpand?.let { put("autoExpand", it) }
        gestures?.let { put("gestures", it) }
        elements?.let { put("elements", it) }
        panels?.let { put("panels", it) }
        panelOpacityPercent?.let { put("panelOpacityPercent", it.toDouble()) }
    }

    companion object {
        fun fromJson(json: JSONObject?): AppProfileOverride? {
            if (json == null) return null
            val pkg = json.optString("packageName", "").take(200)
            if (!isPlausiblePackage(pkg)) return null
            fun boolOrNull(key: String): Boolean? = json.opt(key) as? Boolean
            val opacity = (json.opt("panelOpacityPercent") as? Number)?.toFloat()
                ?.takeIf { it.isFinite() }?.coerceIn(40f, 100f)
            val parsed = AppProfileOverride(
                packageName = pkg,
                islandMode = AppIslandMode.entries.firstOrNull {
                    it.name == json.optString("islandMode", "")
                },
                autoExpand = boolOrNull("autoExpand"),
                gestures = boolOrNull("gestures"),
                elements = boolOrNull("elements"),
                panels = boolOrNull("panels"),
                panelOpacityPercent = opacity
            )
            return parsed.takeUnless { it.isEmpty }
        }

        /** Même esprit que la validation des exclusions : un nom de paquet plausible. */
        fun isPlausiblePackage(pkg: String): Boolean =
            pkg.length in 3..200 && pkg.all { it.isLetterOrDigit() || it == '.' || it == '_' } &&
                pkg.contains('.') && !pkg.startsWith('.') && !pkg.endsWith('.')
    }
}

data class AppProfilesSettings(
    /** Interrupteur général : désactivé par défaut, les exceptions restent conservées. */
    val enabled: Boolean = false,
    val overrides: List<AppProfileOverride> = emptyList()
) {
    /** Exception active pour [packageName], null si désactivé ou si l'app suit le global. */
    fun activeOverrideFor(packageName: String?): AppProfileOverride? {
        if (!enabled || packageName.isNullOrBlank()) return null
        return overrides.firstOrNull { it.packageName == packageName }
    }

    /** Exception stockée (même si l'interrupteur général est éteint), pour l'écran de réglages. */
    fun storedOverrideFor(packageName: String): AppProfileOverride? =
        overrides.firstOrNull { it.packageName == packageName }

    /** Remplace l'exception d'une app ; une exception vide la retire (retour au global). */
    fun withOverride(override: AppProfileOverride): AppProfilesSettings {
        val rest = overrides.filterNot { it.packageName == override.packageName }
        val next = if (override.isEmpty) rest else (rest + override)
            .sortedBy { it.packageName }
            .take(MAX_OVERRIDES)
        return copy(overrides = next)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("overrides", JSONArray().apply { overrides.forEach { put(it.toJson()) } })
    }

    companion object {
        val Default = AppProfilesSettings()
        const val MAX_OVERRIDES = 256

        fun fromJson(json: JSONObject?): AppProfilesSettings {
            if (json == null) return Default
            val array = json.optJSONArray("overrides")
            val overrides = if (array == null) emptyList() else
                (0 until minOf(array.length(), MAX_OVERRIDES))
                    .mapNotNull { AppProfileOverride.fromJson(array.optJSONObject(it)) }
                    .distinctBy { it.packageName }
            return AppProfilesSettings(
                enabled = json.opt("enabled") as? Boolean ?: false,
                overrides = overrides
            )
        }
    }
}
