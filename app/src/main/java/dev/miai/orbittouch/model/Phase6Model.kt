// Attention : Code généré par IA
package dev.miai.orbittouch.model

import org.json.JSONArray
import org.json.JSONObject

/** Forme d'une zone libre hors bords. */
enum class FreeZoneShape(val label: String) {
    ROUNDED_RECT("Rectangle arrondi"),
    CIRCLE("Cercle"),
    BAND_HORIZONTAL("Bande horizontale"),
    BAND_VERTICAL("Bande verticale"),
}

/** Une zone de geste libre, positionnée en pourcentage de l'écran. */
data class FreeZone(
    val id: String,
    val name: String = "Zone libre",
    val enabled: Boolean = true,
    val shape: FreeZoneShape = FreeZoneShape.ROUNDED_RECT,
    val xPercent: Float = 78f,
    val yPercent: Float = 42f,
    val widthPercent: Float = 16f,
    val heightPercent: Float = 12f,
    val opacityPercent: Float = 22f,
    val tap: ActionChoice = ActionChoice(),
    val doubleTap: ActionChoice = ActionChoice(),
    val longPress: ActionChoice = ActionChoice(),
    val swipe: ActionChoice = ActionChoice(),
    val swipeLong: ActionChoice = ActionChoice(),
    val swipeHold: ActionChoice = ActionChoice(),
    val swipeLeft: ActionChoice = ActionChoice(),
    val swipeRight: ActionChoice = ActionChoice(),
    val swipeUp: ActionChoice = ActionChoice(),
    val swipeDown: ActionChoice = ActionChoice(),
) {
    fun choiceFor(trigger: Trigger): ActionChoice = when (trigger) {
        Trigger.TAP -> tap
        Trigger.DOUBLE_TAP -> doubleTap
        Trigger.LONG_PRESS -> longPress
        Trigger.SWIPE -> swipe
        Trigger.SWIPE_LONG -> swipeLong
        Trigger.SWIPE_HOLD -> swipeHold
        Trigger.SWIPE_LEFT -> swipeLeft
        Trigger.SWIPE_RIGHT -> swipeRight
        Trigger.SWIPE_UP -> swipeUp
        Trigger.SWIPE_DOWN -> swipeDown
    }

    fun withChoice(trigger: Trigger, choice: ActionChoice): FreeZone = when (trigger) {
        Trigger.TAP -> copy(tap = choice)
        Trigger.DOUBLE_TAP -> copy(doubleTap = choice)
        Trigger.LONG_PRESS -> copy(longPress = choice)
        Trigger.SWIPE -> copy(swipe = choice)
        Trigger.SWIPE_LONG -> copy(swipeLong = choice)
        Trigger.SWIPE_HOLD -> copy(swipeHold = choice)
        Trigger.SWIPE_LEFT -> copy(swipeLeft = choice)
        Trigger.SWIPE_RIGHT -> copy(swipeRight = choice)
        Trigger.SWIPE_UP -> copy(swipeUp = choice)
        Trigger.SWIPE_DOWN -> copy(swipeDown = choice)
    }
}

enum class WidgetKind(val label: String, val glyph: String) {
    AGENDA("Agenda", "▦"),
    TASKS("Tâches", "✓"),
    NOTES("Notes", "✎"),
    LAUNCHER("Lanceur", "▩"),
    MEDIA("Média", "♪"),
    BATTERY("Batterie", "▰"),
    CONTROLS("Volume et luminosité", "☰"),
    CLIPBOARD("Presse-papiers", "⧉"),
}

enum class WidgetSize(val label: String, val widthDp: Float) {
    SMALL("Petit", 240f),
    MEDIUM("Moyen", 300f),
    LARGE("Grand", 350f),
}

data class WidgetPanel(
    val kind: WidgetKind,
    val enabled: Boolean = true,
    val xPercent: Float = 50f,
    val yPercent: Float = 24f,
    val size: WidgetSize = WidgetSize.MEDIUM,
)

data class MacroStep(
    val choice: ActionChoice = ActionChoice(),
    val delayMs: Long = 350L,
)

data class Macro(
    val id: String,
    val name: String = "Macro",
    val steps: List<MacroStep> = emptyList(),
)

enum class ProfileCondition(val label: String) {
    MANUAL("Manuel"),
    APP("Application au premier plan"),
    ORIENTATION("Orientation"),
    TIME("Horaire"),
}

data class OrbitProfile(
    val id: String,
    val name: String = "Profil",
    val condition: ProfileCondition = ProfileCondition.MANUAL,
    val packageName: String = "",
    val landscape: Boolean = true,
    val startHour: Int = 22,
    val endHour: Int = 7,
    val gesturesEnabled: Boolean = true,
    val floatingEnabled: Boolean = true,
    val freeZonesEnabled: Boolean = true,
    val islandEnabled: Boolean = true,
    val widgetsEnabled: Boolean = true,
)

/**
 * Réglages 0.6.0 : zones libres, widgets en superposition, macros,
 * presse-papiers local et profils. Sérialisés en JSON tolérant pour les
 * préférences et la sauvegarde manuelle.
 */
data class Phase6Settings(
    val freeZonesEnabled: Boolean = false,
    val freeZonesActiveInApp: Boolean = true,
    val freeZonesShow: Boolean = true,
    val freeZoneThresholdDp: Float = 48f,
    val freeZoneLongPressMs: Float = 450f,
    val freeZoneSwipeHoldMs: Float = 650f,
    val freeZones: List<FreeZone> = listOf(
        FreeZone(
            id = "zone-exemple",
            name = "Coin intérieur droit",
            tap = ActionChoice(GestureAction.NOTIFICATIONS),
            swipeLeft = ActionChoice(GestureAction.BACK),
        ),
    ),
    val excludedPackages: Set<String> = emptySet(),
    val widgetsEnabled: Boolean = true,
    val widgetAutoHideSec: Float = 20f,
    val widgetHideOnAppChange: Boolean = true,
    val widgets: List<WidgetPanel> = WidgetKind.entries.map { WidgetPanel(it) },
    val tasks: List<String> = listOf("Essayer les widgets Orbit Touch"),
    val doneTasks: Set<String> = emptySet(),
    val notes: String = "",
    val pinnedPackages: List<String> = emptyList(),
    val macros: List<Macro> = emptyList(),
    val savedTexts: List<String> = emptyList(),
    val clipboardHistoryEnabled: Boolean = false,
    val clipboardHistory: List<String> = emptyList(),
    val profiles: List<OrbitProfile> = emptyList(),
    val activeProfileId: String = "",
) {
    fun widget(kind: WidgetKind): WidgetPanel =
        widgets.firstOrNull { it.kind == kind } ?: WidgetPanel(kind)

    fun withWidget(panel: WidgetPanel): Phase6Settings = copy(
        widgets = WidgetKind.entries.map { kind ->
            if (kind == panel.kind) panel else widget(kind)
        },
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("freeZonesEnabled", freeZonesEnabled)
        put("freeZonesActiveInApp", freeZonesActiveInApp)
        put("freeZonesShow", freeZonesShow)
        put("freeZoneThresholdDp", freeZoneThresholdDp.toDouble())
        put("freeZoneLongPressMs", freeZoneLongPressMs.toDouble())
        put("freeZoneSwipeHoldMs", freeZoneSwipeHoldMs.toDouble())
        put("excludedPackages", JSONArray(excludedPackages.sorted()))
        put("freeZones", JSONArray().apply {
            freeZones.forEach { zone ->
                put(JSONObject().apply {
                    put("id", zone.id); put("name", zone.name)
                    put("enabled", zone.enabled); put("shape", zone.shape.name)
                    put("xPercent", zone.xPercent.toDouble())
                    put("yPercent", zone.yPercent.toDouble())
                    put("widthPercent", zone.widthPercent.toDouble())
                    put("heightPercent", zone.heightPercent.toDouble())
                    put("opacityPercent", zone.opacityPercent.toDouble())
                    Trigger.entries.forEach { trigger ->
                        put("action_${trigger.name}", choiceJson(zone.choiceFor(trigger)))
                    }
                })
            }
        })
        put("widgetsEnabled", widgetsEnabled)
        put("widgetAutoHideSec", widgetAutoHideSec.toDouble())
        put("widgetHideOnAppChange", widgetHideOnAppChange)
        put("widgets", JSONArray().apply {
            widgets.forEach { panel ->
                put(JSONObject().apply {
                    put("kind", panel.kind.name); put("enabled", panel.enabled)
                    put("xPercent", panel.xPercent.toDouble())
                    put("yPercent", panel.yPercent.toDouble())
                    put("size", panel.size.name)
                })
            }
        })
        put("tasks", JSONArray(tasks))
        put("doneTasks", JSONArray(doneTasks.sorted()))
        put("notes", notes)
        put("pinnedPackages", JSONArray(pinnedPackages))
        put("macros", JSONArray().apply {
            macros.forEach { macro ->
                put(JSONObject().apply {
                    put("id", macro.id); put("name", macro.name)
                    put("steps", JSONArray().apply {
                        macro.steps.forEach { step ->
                            put(JSONObject().apply {
                                put("choice", choiceJson(step.choice))
                                put("delayMs", step.delayMs)
                            })
                        }
                    })
                })
            }
        })
        put("savedTexts", JSONArray(savedTexts))
        put("clipboardHistoryEnabled", clipboardHistoryEnabled)
        put("clipboardHistory", JSONArray(clipboardHistory))
        put("profiles", JSONArray().apply {
            profiles.forEach { profile ->
                put(JSONObject().apply {
                    put("id", profile.id); put("name", profile.name)
                    put("condition", profile.condition.name)
                    put("packageName", profile.packageName)
                    put("landscape", profile.landscape)
                    put("startHour", profile.startHour); put("endHour", profile.endHour)
                    put("gesturesEnabled", profile.gesturesEnabled)
                    put("floatingEnabled", profile.floatingEnabled)
                    put("freeZonesEnabled", profile.freeZonesEnabled)
                    put("islandEnabled", profile.islandEnabled)
                    put("widgetsEnabled", profile.widgetsEnabled)
                })
            }
        })
        put("activeProfileId", activeProfileId)
    }

    companion object {
        private fun choiceJson(choice: ActionChoice): JSONObject = JSONObject().apply {
            put("action", choice.action.name)
            put("target", choice.packageName)
            put("label", choice.label)
        }

        private fun parseChoice(json: JSONObject?): ActionChoice {
            if (json == null) return ActionChoice()
            return ActionChoice(
                action = runCatching {
                    GestureAction.valueOf(json.optString("action", "NONE"))
                }.getOrDefault(GestureAction.NONE),
                packageName = json.optString("target", "").take(4096),
                label = json.optString("label", "").take(500),
            )
        }

        private fun JSONObject.bool(key: String, default: Boolean): Boolean =
            if (opt(key) is Boolean) optBoolean(key) else default

        private fun JSONObject.float(key: String, default: Float, min: Float, max: Float): Float {
            val value = (opt(key) as? Number)?.toFloat() ?: return default
            return if (value.isFinite()) value.coerceIn(min, max) else default
        }

        private fun JSONArray?.strings(limit: Int, maxLength: Int = 500): List<String> {
            if (this == null) return emptyList()
            return (0 until minOf(length(), limit)).mapNotNull { index ->
                optString(index, "").take(maxLength).takeIf { it.isNotBlank() }
            }
        }

        fun fromJson(json: JSONObject?): Phase6Settings {
            val defaults = Phase6Settings()
            if (json == null) return defaults
            val zones = mutableListOf<FreeZone>()
            val zonesJson = json.optJSONArray("freeZones")
            if (zonesJson != null) {
                for (index in 0 until minOf(zonesJson.length(), 24)) {
                    val item = zonesJson.optJSONObject(index) ?: continue
                    var zone = FreeZone(
                        id = item.optString("id", "zone-$index").take(80),
                        name = item.optString("name", "Zone libre").take(80),
                        enabled = item.bool("enabled", true),
                        shape = runCatching {
                            FreeZoneShape.valueOf(item.optString("shape", ""))
                        }.getOrDefault(FreeZoneShape.ROUNDED_RECT),
                        xPercent = item.float("xPercent", 78f, 0f, 100f),
                        yPercent = item.float("yPercent", 42f, 0f, 100f),
                        widthPercent = item.float("widthPercent", 16f, 4f, 90f),
                        heightPercent = item.float("heightPercent", 12f, 4f, 90f),
                        opacityPercent = item.float("opacityPercent", 22f, 0f, 90f),
                    )
                    Trigger.entries.forEach { trigger ->
                        zone = zone.withChoice(
                            trigger,
                            parseChoice(item.optJSONObject("action_${trigger.name}")),
                        )
                    }
                    zones.add(zone)
                }
            }
            val panels = WidgetKind.entries.map { kind ->
                val array = json.optJSONArray("widgets")
                var found: JSONObject? = null
                if (array != null) {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        if (item.optString("kind") == kind.name) found = item
                    }
                }
                val base = defaults.widget(kind)
                if (found == null) base else base.copy(
                    enabled = found.bool("enabled", base.enabled),
                    xPercent = found.float("xPercent", base.xPercent, 0f, 100f),
                    yPercent = found.float("yPercent", base.yPercent, 0f, 100f),
                    size = runCatching {
                        WidgetSize.valueOf(found.optString("size", ""))
                    }.getOrDefault(base.size),
                )
            }
            val macros = mutableListOf<Macro>()
            val macrosJson = json.optJSONArray("macros")
            if (macrosJson != null) {
                for (index in 0 until minOf(macrosJson.length(), 30)) {
                    val item = macrosJson.optJSONObject(index) ?: continue
                    val steps = mutableListOf<MacroStep>()
                    val stepsJson = item.optJSONArray("steps")
                    if (stepsJson != null) {
                        for (stepIndex in 0 until minOf(stepsJson.length(), 20)) {
                            val step = stepsJson.optJSONObject(stepIndex) ?: continue
                            steps.add(
                                MacroStep(
                                    choice = parseChoice(step.optJSONObject("choice")),
                                    delayMs = step.optLong("delayMs", 350L)
                                        .coerceIn(0L, 10_000L),
                                ),
                            )
                        }
                    }
                    macros.add(
                        Macro(
                            id = item.optString("id", "macro-$index").take(80),
                            name = item.optString("name", "Macro").take(80),
                            steps = steps,
                        ),
                    )
                }
            }
            val profiles = mutableListOf<OrbitProfile>()
            val profilesJson = json.optJSONArray("profiles")
            if (profilesJson != null) {
                for (index in 0 until minOf(profilesJson.length(), 20)) {
                    val item = profilesJson.optJSONObject(index) ?: continue
                    profiles.add(
                        OrbitProfile(
                            id = item.optString("id", "profil-$index").take(80),
                            name = item.optString("name", "Profil").take(80),
                            condition = runCatching {
                                ProfileCondition.valueOf(item.optString("condition", ""))
                            }.getOrDefault(ProfileCondition.MANUAL),
                            packageName = item.optString("packageName", "").take(200),
                            landscape = item.bool("landscape", true),
                            startHour = item.optInt("startHour", 22).coerceIn(0, 23),
                            endHour = item.optInt("endHour", 7).coerceIn(0, 23),
                            gesturesEnabled = item.bool("gesturesEnabled", true),
                            floatingEnabled = item.bool("floatingEnabled", true),
                            freeZonesEnabled = item.bool("freeZonesEnabled", true),
                            islandEnabled = item.bool("islandEnabled", true),
                            widgetsEnabled = item.bool("widgetsEnabled", true),
                        ),
                    )
                }
            }
            return defaults.copy(
                freeZonesEnabled = json.bool("freeZonesEnabled", defaults.freeZonesEnabled),
                freeZonesActiveInApp = json.bool(
                    "freeZonesActiveInApp", defaults.freeZonesActiveInApp,
                ),
                freeZonesShow = json.bool("freeZonesShow", defaults.freeZonesShow),
                freeZoneThresholdDp = json.float(
                    "freeZoneThresholdDp", defaults.freeZoneThresholdDp, 24f, 160f,
                ),
                freeZoneLongPressMs = json.float(
                    "freeZoneLongPressMs", defaults.freeZoneLongPressMs, 250f, 1200f,
                ),
                freeZoneSwipeHoldMs = json.float(
                    "freeZoneSwipeHoldMs", defaults.freeZoneSwipeHoldMs, 250f, 2000f,
                ),
                freeZones = if (zonesJson == null) defaults.freeZones else zones,
                excludedPackages = json.optJSONArray("excludedPackages")
                    .strings(500, 200).toSet(),
                widgetsEnabled = json.bool("widgetsEnabled", defaults.widgetsEnabled),
                widgetAutoHideSec = json.float(
                    "widgetAutoHideSec", defaults.widgetAutoHideSec, 0f, 300f,
                ),
                widgetHideOnAppChange = json.bool(
                    "widgetHideOnAppChange", defaults.widgetHideOnAppChange,
                ),
                widgets = panels,
                tasks = json.optJSONArray("tasks").strings(100, 300)
                    .ifEmpty { if (json.has("tasks")) emptyList() else defaults.tasks },
                doneTasks = json.optJSONArray("doneTasks").strings(100, 300).toSet(),
                notes = json.optString("notes", "").take(20_000),
                pinnedPackages = json.optJSONArray("pinnedPackages").strings(50, 200),
                macros = macros,
                savedTexts = json.optJSONArray("savedTexts").strings(50, 2000),
                clipboardHistoryEnabled = json.bool(
                    "clipboardHistoryEnabled", defaults.clipboardHistoryEnabled,
                ),
                clipboardHistory = json.optJSONArray("clipboardHistory").strings(30, 2000),
                profiles = profiles,
                activeProfileId = json.optString("activeProfileId", "").take(80),
            )
        }
    }
}
