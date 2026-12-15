// Attention : Code généré par IA
package dev.miai.orbittouch.model

import org.json.JSONArray
import org.json.JSONObject

/** Côté d'écran portant la poignée du menu en arc ou la languette du dock. */
enum class EdgeSide(val label: String) {
    LEFT("Gauche"),
    RIGHT("Droite"),
}

/**
 * Menu en arc (0.7.0, inspiré d'Arc / Side Dock) : poignée au bord,
 * glisser vers l'intérieur, viser une action sur l'arc, relâcher pour
 * déclencher. Optionnel et désactivé par défaut.
 * [colorArgb] à 0 signifie « couleur d'accent de l'app ».
 */
data class ArcMenuSettings(
    val enabled: Boolean = false,
    val activeInApp: Boolean = true,
    val side: EdgeSide = EdgeSide.RIGHT,
    val positionYPercent: Float = 55f,
    val handleLengthDp: Float = 120f,
    val handleThicknessDp: Float = 18f,
    val colorArgb: Long = 0L,
    val opacityPercent: Float = 85f,
    val radiusDp: Float = 124f,
    val iconSizeDp: Float = 52f,
    val openingAngleDeg: Float = 140f,
    val animationMs: Float = 220f,
    val vibration: Boolean = true,
    val showLabels: Boolean = true,
    val actions: List<ActionChoice> = listOf(
        ActionChoice(GestureAction.BACK),
        ActionChoice(GestureAction.HOME),
        ActionChoice(GestureAction.RECENTS),
        ActionChoice(GestureAction.NOTIFICATIONS),
        ActionChoice(GestureAction.FLASHLIGHT),
        ActionChoice(GestureAction.SCREENSHOT),
    ),
) {
    companion object {
        const val MAX_ACTIONS = 8
    }
}

/**
 * Dock latéral escamotable (0.7.0, inspiré de Side Dock) : languette
 * discrète au bord, panneau d'apps et d'outils à l'appel, curseurs
 * volume et luminosité intégrés. Optionnel et désactivé par défaut.
 * [colorArgb] / [panelColorArgb] à 0 = accent / fond sombre par défaut.
 */
data class DockSettings(
    val enabled: Boolean = false,
    val activeInApp: Boolean = true,
    val side: EdgeSide = EdgeSide.RIGHT,
    val positionYPercent: Float = 55f,
    val tabLengthDp: Float = 76f,
    val tabThicknessDp: Float = 16f,
    val colorArgb: Long = 0L,
    val opacityPercent: Float = 80f,
    val panelWidthDp: Float = 228f,
    val iconSizeDp: Float = 48f,
    val columns: Float = 3f,
    val cornerRadiusDp: Float = 28f,
    val panelColorArgb: Long = 0L,
    val panelOpacityPercent: Float = 95f,
    /** 0 = jamais de masquage automatique. */
    val autoHideSec: Float = 6f,
    val closeOnOutsideTap: Boolean = true,
    val closeAfterChoice: Boolean = true,
    val volumeSlider: Boolean = true,
    val brightnessSlider: Boolean = false,
    val actions: List<ActionChoice> = listOf(
        ActionChoice(GestureAction.BACK),
        ActionChoice(GestureAction.HOME),
        ActionChoice(GestureAction.RECENTS),
        ActionChoice(GestureAction.NOTIFICATIONS),
        ActionChoice(GestureAction.QUICK_SETTINGS),
        ActionChoice(GestureAction.FLASHLIGHT),
        ActionChoice(GestureAction.SCREENSHOT),
        ActionChoice(GestureAction.LOCK_SCREEN),
        ActionChoice(GestureAction.MEDIA_PLAY_PAUSE),
    ),
) {
    companion object {
        const val MAX_ACTIONS = 12
    }
}

/**
 * Réglages arc + dock, sérialisés en JSON tolérant (préférences et
 * sauvegarde manuelle) : tout champ manquant ou illisible prend sa
 * valeur par défaut, les anciennes sauvegardes restent importables.
 */
data class ArcDockSettings(
    val arc: ArcMenuSettings = ArcMenuSettings(),
    val dock: DockSettings = DockSettings(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("arc", JSONObject().apply {
            put("enabled", arc.enabled)
            put("activeInApp", arc.activeInApp)
            put("side", arc.side.name)
            put("positionYPercent", arc.positionYPercent.toDouble())
            put("handleLengthDp", arc.handleLengthDp.toDouble())
            put("handleThicknessDp", arc.handleThicknessDp.toDouble())
            put("colorArgb", arc.colorArgb)
            put("opacityPercent", arc.opacityPercent.toDouble())
            put("radiusDp", arc.radiusDp.toDouble())
            put("iconSizeDp", arc.iconSizeDp.toDouble())
            put("openingAngleDeg", arc.openingAngleDeg.toDouble())
            put("animationMs", arc.animationMs.toDouble())
            put("vibration", arc.vibration)
            put("showLabels", arc.showLabels)
            put("actions", choicesJson(arc.actions))
        })
        put("dock", JSONObject().apply {
            put("enabled", dock.enabled)
            put("activeInApp", dock.activeInApp)
            put("side", dock.side.name)
            put("positionYPercent", dock.positionYPercent.toDouble())
            put("tabLengthDp", dock.tabLengthDp.toDouble())
            put("tabThicknessDp", dock.tabThicknessDp.toDouble())
            put("colorArgb", dock.colorArgb)
            put("opacityPercent", dock.opacityPercent.toDouble())
            put("panelWidthDp", dock.panelWidthDp.toDouble())
            put("iconSizeDp", dock.iconSizeDp.toDouble())
            put("columns", dock.columns.toDouble())
            put("cornerRadiusDp", dock.cornerRadiusDp.toDouble())
            put("panelColorArgb", dock.panelColorArgb)
            put("panelOpacityPercent", dock.panelOpacityPercent.toDouble())
            put("autoHideSec", dock.autoHideSec.toDouble())
            put("closeOnOutsideTap", dock.closeOnOutsideTap)
            put("closeAfterChoice", dock.closeAfterChoice)
            put("volumeSlider", dock.volumeSlider)
            put("brightnessSlider", dock.brightnessSlider)
            put("actions", choicesJson(dock.actions))
        })
    }

    companion object {
        private fun choicesJson(actions: List<ActionChoice>): JSONArray =
            JSONArray().apply { actions.forEach { put(it.encode()) } }

        private fun JSONObject?.bool(key: String, default: Boolean): Boolean =
            this?.optBoolean(key, default) ?: default

        private fun JSONObject?.num(
            key: String,
            default: Float,
            min: Float,
            max: Float,
        ): Float {
            val value = this?.optDouble(key, Double.NaN) ?: Double.NaN
            return if (value.isNaN()) default else value.toFloat().coerceIn(min, max)
        }

        private fun JSONObject?.side(key: String, default: EdgeSide): EdgeSide =
            runCatching { EdgeSide.valueOf(this?.optString(key, "") ?: "") }
                .getOrDefault(default)

        private fun JSONObject?.choices(key: String, max: Int): List<ActionChoice>? {
            val array = this?.optJSONArray(key) ?: return null
            return (0 until array.length())
                .map { ActionChoice.decode(array.optString(it, "")) }
                .filter { it.action != GestureAction.NONE }
                .take(max)
        }

        fun fromJson(json: JSONObject?): ArcDockSettings {
            if (json == null) return ArcDockSettings()
            val defaults = ArcDockSettings()
            val arcJson = json.optJSONObject("arc")
            val dockJson = json.optJSONObject("dock")
            val arc = defaults.arc.copy(
                enabled = arcJson.bool("enabled", defaults.arc.enabled),
                activeInApp = arcJson.bool("activeInApp", defaults.arc.activeInApp),
                side = arcJson.side("side", defaults.arc.side),
                positionYPercent = arcJson.num("positionYPercent", 55f, 5f, 95f),
                handleLengthDp = arcJson.num("handleLengthDp", 120f, 48f, 260f),
                handleThicknessDp = arcJson.num("handleThicknessDp", 18f, 8f, 44f),
                colorArgb = arcJson?.optLong("colorArgb", 0L) ?: 0L,
                opacityPercent = arcJson.num("opacityPercent", 85f, 10f, 100f),
                radiusDp = arcJson.num("radiusDp", 124f, 72f, 220f),
                iconSizeDp = arcJson.num("iconSizeDp", 52f, 36f, 80f),
                openingAngleDeg = arcJson.num("openingAngleDeg", 140f, 60f, 180f),
                animationMs = arcJson.num("animationMs", 220f, 0f, 600f),
                vibration = arcJson.bool("vibration", defaults.arc.vibration),
                showLabels = arcJson.bool("showLabels", defaults.arc.showLabels),
                actions = arcJson.choices("actions", ArcMenuSettings.MAX_ACTIONS)
                    ?: defaults.arc.actions,
            )
            val dock = defaults.dock.copy(
                enabled = dockJson.bool("enabled", defaults.dock.enabled),
                activeInApp = dockJson.bool("activeInApp", defaults.dock.activeInApp),
                side = dockJson.side("side", defaults.dock.side),
                positionYPercent = dockJson.num("positionYPercent", 55f, 5f, 95f),
                tabLengthDp = dockJson.num("tabLengthDp", 76f, 40f, 200f),
                tabThicknessDp = dockJson.num("tabThicknessDp", 16f, 8f, 44f),
                colorArgb = dockJson?.optLong("colorArgb", 0L) ?: 0L,
                opacityPercent = dockJson.num("opacityPercent", 80f, 10f, 100f),
                panelWidthDp = dockJson.num("panelWidthDp", 228f, 160f, 340f),
                iconSizeDp = dockJson.num("iconSizeDp", 48f, 36f, 76f),
                columns = dockJson.num("columns", 3f, 2f, 4f),
                cornerRadiusDp = dockJson.num("cornerRadiusDp", 28f, 0f, 48f),
                panelColorArgb = dockJson?.optLong("panelColorArgb", 0L) ?: 0L,
                panelOpacityPercent = dockJson.num("panelOpacityPercent", 95f, 40f, 100f),
                autoHideSec = dockJson.num("autoHideSec", 6f, 0f, 60f),
                closeOnOutsideTap = dockJson.bool(
                    "closeOnOutsideTap", defaults.dock.closeOnOutsideTap,
                ),
                closeAfterChoice = dockJson.bool(
                    "closeAfterChoice", defaults.dock.closeAfterChoice,
                ),
                volumeSlider = dockJson.bool("volumeSlider", defaults.dock.volumeSlider),
                brightnessSlider = dockJson.bool(
                    "brightnessSlider", defaults.dock.brightnessSlider,
                ),
                actions = dockJson.choices("actions", DockSettings.MAX_ACTIONS)
                    ?: defaults.dock.actions,
            )
            return ArcDockSettings(arc = arc, dock = dock)
        }
    }
}
