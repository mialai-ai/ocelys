// Attention : Code généré par IA
package dev.miai.orbittouch.data

import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.ActivationAnimation
import dev.miai.orbittouch.model.Edge
import dev.miai.orbittouch.model.FloatingItem
import dev.miai.orbittouch.model.FloatingItemType
import dev.miai.orbittouch.model.FloatingSettings
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.GestureSettings
import dev.miai.orbittouch.model.IslandBackgroundStyle
import dev.miai.orbittouch.model.IslandIdleWidget
import dev.miai.orbittouch.model.IslandLongPressAction
import dev.miai.orbittouch.model.IslandPreset
import dev.miai.orbittouch.model.IslandSettings
import dev.miai.orbittouch.model.ArcDockSettings
import dev.miai.orbittouch.model.Phase6Settings
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Ensemble complet des réglages exportables. */
data class SettingsBackupData(
    val gestures: GestureSettings,
    val floating: FloatingSettings,
    val island: IslandSettings,
    val accentArgb: Long,
    val cornerRadius: Float,
    val useMaterialYou: Boolean = false,
    val phase6: Phase6Settings = Phase6Settings(),
    val arcDock: ArcDockSettings = ArcDockSettings(),
)

data class SettingsImportResult(
    val data: SettingsBackupData,
    val exportedAt: String?,
    val appVersion: String?,
    val fileShortcutCount: Int,
)

/**
 * Sauvegarde manuelle des paramètres dans un fichier JSON lisible.
 *
 * Compatibilité entre versions : les clés sont stables, l'import ignore
 * les champs inconnus, remplace les champs manquants ou illisibles par
 * les valeurs par défaut et borne toutes les valeurs numériques. Un
 * schéma plus récent que [SCHEMA_VERSION] est refusé proprement plutôt
 * (les champs ajoutés en 0.5.0 restent dans le schéma 1 : une ancienne
 * version les ignore, une nouvelle les relit avec valeurs par défaut)
 * que restauré à moitié. Aucune sauvegarde automatique : export et
 * import se font uniquement à la demande, via le sélecteur de fichiers
 * du système.
 */
object SettingsBackup {

    const val SCHEMA_VERSION = 1
    const val APP_ID = "orbit-touch"

    fun export(data: SettingsBackupData, appVersion: String): String {
        val root = JSONObject()
        root.put("app", APP_ID)
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("appVersion", appVersion)
        root.put("exportedAt", isoNow())
        root.put(
            "notes",
            "Sauvegarde manuelle des paramètres Orbit Touch. " +
                "Les raccourcis vers un fichier contiennent une URI : " +
                "après restauration, il peut falloir rechoisir le fichier " +
                "car la permission d'accès n'est pas transférable.",
        )
        root.put("appearance", JSONObject().apply {
            put("accentArgb", data.accentArgb)
            put("cornerRadius", data.cornerRadius.toDouble())
            put("useMaterialYou", data.useMaterialYou)
        })
        root.put("gestures", exportGestures(data.gestures))
        root.put("floating", exportFloating(data.floating))
        root.put("island", exportIsland(data.island))
        root.put("phase6", data.phase6.toJson())
        root.put(
            "arcDock",
            ArcDockSettings(
                arc = data.floating.items.firstOrNull {
                    it.type == FloatingItemType.ARC
                }?.let { it.arc.copy(enabled = it.enabled) } ?: data.arcDock.arc,
                dock = data.floating.items.firstOrNull {
                    it.type == FloatingItemType.DOCK
                }?.let { it.dock.copy(enabled = it.enabled) } ?: data.arcDock.dock,
            ).toJson(),
        )
        return root.toString(2)
    }

    fun parse(raw: String): SettingsImportResult {
        val root = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalArgumentException(
                "Ce fichier n'est pas une sauvegarde Orbit Touch valide (JSON illisible).",
            )
        }
        val app = root.optString("app", "")
        if (app != APP_ID) {
            throw IllegalArgumentException(
                "Ce fichier n'est pas une sauvegarde Orbit Touch.",
            )
        }
        if (!root.has("schemaVersion")) {
            throw IllegalArgumentException(
                "Sauvegarde invalide : version de schéma absente.",
            )
        }
        val schema = root.optInt("schemaVersion", -1)
        if (schema < 1) {
            throw IllegalArgumentException(
                "Sauvegarde invalide : version de schéma illisible.",
            )
        }
        if (schema > SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "Cette sauvegarde vient d'une version plus récente d'Orbit Touch " +
                    "(schéma $schema, cette version comprend jusqu'au schéma " +
                    "$SCHEMA_VERSION). Mettez l'application à jour avant de l'importer.",
            )
        }
        val appearance = root.optJSONObject("appearance")
        val legacyArcDock = ArcDockSettings.fromJson(root.optJSONObject("arcDock"))
        val parsedFloating = parseFloating(root.optJSONObject("floating"))
        // Ancienne sauvegarde : arc/dock en section séparée -> éléments boutons.
        var migratedItems = parsedFloating.items
        if (root.has("arcDock") &&
            migratedItems.none { it.type == FloatingItemType.ARC }
        ) {
            migratedItems = migratedItems +
                FloatingItem.arcItem("arc_importe", legacyArcDock.arc)
        }
        if (root.has("arcDock") &&
            migratedItems.none { it.type == FloatingItemType.DOCK }
        ) {
            migratedItems = migratedItems +
                FloatingItem.dockItem("dock_importe", legacyArcDock.dock)
        }
        val migratedFloating = parsedFloating.copy(
            enabled = parsedFloating.enabled || legacyArcDock.arc.enabled ||
                legacyArcDock.dock.enabled,
            items = migratedItems,
        )
        val data = SettingsBackupData(
            gestures = parseGestures(root.optJSONObject("gestures")),
            floating = migratedFloating,
            island = parseIsland(root.optJSONObject("island")),
            accentArgb = appearance?.optLong("accentArgb", DEFAULT_ACCENT)
                ?: DEFAULT_ACCENT,
            cornerRadius = appearance.floatOr("cornerRadius", 28f, 12f, 40f),
            useMaterialYou = appearance.boolOr("useMaterialYou", false),
            phase6 = Phase6Settings.fromJson(root.optJSONObject("phase6")),
            arcDock = legacyArcDock,
        )
        return SettingsImportResult(
            data = data,
            exportedAt = root.optString("exportedAt", "").ifBlank { null },
            appVersion = root.optString("appVersion", "").ifBlank { null },
            fileShortcutCount = countFileShortcuts(data),
        )
    }

    private const val DEFAULT_ACCENT = 0xFF6750A4L

    private fun isoNow(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date())
    }

    private fun countFileShortcuts(data: SettingsBackupData): Int {
        var count = 0
        data.gestures.zones.forEach { zone ->
            dev.miai.orbittouch.model.Trigger.entries.forEach { trigger ->
                if (zone.choiceFor(trigger).action == GestureAction.OPEN_FILE) count++
            }
        }
        data.floating.items.forEach { item ->
            val choices = listOf(
                item.tap, item.longPress, item.swipeLong, item.swipeHold, item.swipeLeft,
                item.swipeRight, item.swipeUp, item.swipeDown,
            ) + item.menuActions
            count += choices.count { it.action == GestureAction.OPEN_FILE }
        }
        return count
    }

    // ---- Export ----

    private fun exportChoice(choice: ActionChoice): JSONObject = JSONObject().apply {
        put("action", choice.action.name)
        if (choice.packageName.isNotBlank()) put("target", choice.packageName)
        if (choice.label.isNotBlank()) put("label", choice.label)
    }

    private fun exportGestures(settings: GestureSettings): JSONObject = JSONObject().apply {
        put("enabled", settings.enabled)
        put("thicknessDp", settings.thicknessDp.toDouble())
        put("segmentLengthPercent", settings.segmentLengthPercent.toDouble())
        put("thresholdDp", settings.thresholdDp.toDouble())
        put("longSwipeThresholdDp", settings.longSwipeThresholdDp.toDouble())
        put("longPressMs", settings.longPressMs.toDouble())
        put("swipeHoldMs", settings.swipeHoldMs.toDouble())
        put("vibration", settings.vibration)
        put("activationAnimation", settings.activationAnimation.name)
        put("showZones", settings.showZones)
        put("edgeInsetDp", settings.edgeInsetDp.toDouble())
        put("offsetXDp", settings.offsetXDp.toDouble())
        put("offsetYDp", settings.offsetYDp.toDouble())
        put("activeInApp", settings.activeInApp)
        put("zones", JSONArray().apply {
            settings.zones.forEach { zone ->
                put(JSONObject().apply {
                    put("edge", zone.edge.name)
                    put("segment", zone.segment)
                    put("enabled", zone.enabled)
                    put("swipe", exportChoice(zone.swipe))
                    put("swipeLong", exportChoice(zone.swipeLong))
                    put("swipeHold", exportChoice(zone.swipeHold))
                    put("swipeLeft", exportChoice(zone.swipeLeft))
                    put("swipeRight", exportChoice(zone.swipeRight))
                    put("swipeUp", exportChoice(zone.swipeUp))
                    put("swipeDown", exportChoice(zone.swipeDown))
                    put("tap", exportChoice(zone.tap))
                    put("longPress", exportChoice(zone.longPress))
                })
            }
        })
    }

    private fun exportFloating(settings: FloatingSettings): JSONObject = JSONObject().apply {
        put("enabled", settings.enabled)
        put("activeInApp", settings.activeInApp)
        put("longPressMs", settings.longPressMs.toDouble())
        put("longSwipeThresholdDp", settings.longSwipeThresholdDp.toDouble())
        put("swipeHoldMs", settings.swipeHoldMs.toDouble())
        put("activationAnimation", settings.activationAnimation.name)
        put("items", JSONArray().apply {
            settings.items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("enabled", item.enabled)
                    put("type", item.type.name)
                    put(
                        "arc",
                        ArcDockSettings(arc = item.arc.copy(enabled = item.enabled))
                            .toJson().optJSONObject("arc"),
                    )
                    put(
                        "dock",
                        ArcDockSettings(dock = item.dock.copy(enabled = item.enabled))
                            .toJson().optJSONObject("dock"),
                    )
                    put("shape", item.shape.name)
                    put("icon", item.icon.name)
                    put("sizeDp", item.sizeDp.toDouble())
                    put("customWidthDp", item.customWidthDp.toDouble())
                    put("customHeightDp", item.customHeightDp.toDouble())
                    put("opacityPercent", item.opacityPercent.toDouble())
                    put("colorArgb", item.colorArgb)
                    put("positionXPercent", item.positionXPercent.toDouble())
                    put("positionYPercent", item.positionYPercent.toDouble())
                    put("draggable", item.draggable)
                    put("autoHideFade", item.autoHideFade)
                    put("autoHideEdge", item.autoHideEdge)
                    put("autoHideDelaySec", item.autoHideDelaySec.toDouble())
                    put("autoHideOpacityPercent", item.autoHideOpacityPercent.toDouble())
                    put("tap", exportChoice(item.tap))
                    put("longPress", exportChoice(item.longPress))
                    put("swipeLong", exportChoice(item.swipeLong))
                    put("swipeHold", exportChoice(item.swipeHold))
                    put("swipeLeft", exportChoice(item.swipeLeft))
                    put("swipeRight", exportChoice(item.swipeRight))
                    put("swipeUp", exportChoice(item.swipeUp))
                    put("swipeDown", exportChoice(item.swipeDown))
                    put("menuTrigger", item.menuTrigger.name)
                    put("menuLayout", item.menuLayout.name)
                    put("menuActions", JSONArray().apply {
                        item.menuActions.forEach { put(exportChoice(it)) }
                    })
                    put("submenuActions", JSONArray().apply {
                        item.submenuActions.forEach { put(exportChoice(it)) }
                    })
                })
            }
        })
    }

    private fun exportIsland(settings: IslandSettings): JSONObject = JSONObject().apply {
        put("enabled", settings.enabled)
        put("activeInApp", settings.activeInApp)
        put("positionXPercent", settings.positionXPercent.toDouble())
        put("offsetYDp", settings.offsetYDp.toDouble())
        put("sizePercent", settings.sizePercent.toDouble())
        put("opacityPercent", settings.opacityPercent.toDouble())
        put("alignCamera", settings.alignCamera)
        put("preset", settings.preset.name)
        put("backgroundArgb", settings.backgroundArgb)
        put("textArgb", settings.textArgb)
        put("accentArgb", settings.accentArgb)
        put("glowArgb", settings.glowArgb)
        put("backgroundStyle", settings.backgroundStyle.name)
        put("glowEnabled", settings.glowEnabled)
        put("idleWidget", settings.idleWidget.name)
        put("useMaterialYou", settings.useMaterialYou)
        put("animationSpeedPercent", settings.animationSpeedPercent.toDouble())
        put("longPressAction", settings.longPressAction.name)
        put("separateLandscape", settings.separateLandscape)
        put("landscapePositionXPercent", settings.landscapePositionXPercent.toDouble())
        put("landscapeOffsetYDp", settings.landscapeOffsetYDp.toDouble())
        put("landscapeSizePercent", settings.landscapeSizePercent.toDouble())
        put("idleShowClock", settings.idleShowClock)
        put("idleShowBattery", settings.idleShowBattery)
        put("batteryModule", settings.batteryModule)
        put("torchModule", settings.torchModule)
        put("timerModule", settings.timerModule)
        put("mediaModule", settings.mediaModule)
        put("notificationsModule", settings.notificationsModule)
        put("networkSpeedModule", settings.networkSpeedModule)
        put("systemEventsModule", settings.systemEventsModule)
        put("systemEventAirplane", settings.systemEventAirplane)
        put("systemEventWifi", settings.systemEventWifi)
        put("systemEventMobileData", settings.systemEventMobileData)
        put("systemEventBluetooth", settings.systemEventBluetooth)
        put("systemEventAudio", settings.systemEventAudio)
        put("systemEventBattery", settings.systemEventBattery)
        put("systemEventRotation", settings.systemEventRotation)
        put("notificationPackages", JSONArray(settings.notificationPackages.sorted()))
        put("timerDurationMinutes", settings.timerDurationMinutes.toDouble())
        put("clone", settings.cloneJson())
        put("aura", settings.auraJson())
        // Le compte à rebours en cours n'est pas exporté : seul le réglage
        // de durée l'est, l'import repart sans minuteur engagé.
    }

    // ---- Import tolérant ----

    private fun JSONObject?.boolOr(key: String, default: Boolean): Boolean {
        val value = this?.opt(key)
        return if (value is Boolean) value else default
    }

    private fun JSONObject?.floatOr(
        key: String,
        default: Float,
        min: Float,
        max: Float,
    ): Float {
        val value = this?.opt(key)
        val number = when (value) {
            is Number -> value.toFloat()
            is String -> value.toFloatOrNull()
            else -> null
        } ?: return default
        return if (number.isFinite()) number.coerceIn(min, max) else default
    }

    private inline fun <reified T : Enum<T>> JSONObject?.enumOr(
        key: String,
        default: T,
    ): T {
        val raw = this?.optString(key, "") ?: return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private fun parseChoice(json: JSONObject?): ActionChoice {
        if (json == null) return ActionChoice()
        return ActionChoice(
            action = json.enumOr("action", GestureAction.NONE),
            packageName = json.optString("target", "").take(2048),
            label = json.optString("label", "").take(200),
        )
    }

    private fun parseGestures(json: JSONObject?): GestureSettings {
        val defaults = GestureSettings()
        if (json == null) return defaults
        val zonesByKey = defaults.zones.associateBy { it.key }.toMutableMap()
        val zonesJson = json.optJSONArray("zones")
        if (zonesJson != null) {
            for (index in 0 until zonesJson.length()) {
                val zoneJson = zonesJson.optJSONObject(index) ?: continue
                val edge = zoneJson.enumOr("edge", Edge.LEFT)
                val segment = zoneJson.optInt("segment", -1)
                if (segment !in 0..2) continue
                val base = zonesByKey["${edge.name}_$segment"] ?: continue
                zonesByKey[base.key] = base.copy(
                    enabled = zoneJson.boolOr("enabled", base.enabled),
                    swipe = parseChoice(zoneJson.optJSONObject("swipe")),
                    swipeLong = parseChoice(zoneJson.optJSONObject("swipeLong")),
                    swipeHold = parseChoice(zoneJson.optJSONObject("swipeHold")),
                    swipeLeft = parseChoice(zoneJson.optJSONObject("swipeLeft")),
                    swipeRight = parseChoice(zoneJson.optJSONObject("swipeRight")),
                    swipeUp = parseChoice(zoneJson.optJSONObject("swipeUp")),
                    swipeDown = parseChoice(zoneJson.optJSONObject("swipeDown")),
                    tap = parseChoice(zoneJson.optJSONObject("tap")),
                    longPress = parseChoice(zoneJson.optJSONObject("longPress")),
                )
            }
        }
        val animation = json.enumOr(
            "activationAnimation", defaults.activationAnimation,
        )
        return defaults.copy(
            enabled = json.boolOr("enabled", defaults.enabled),
            thicknessDp = json.floatOr("thicknessDp", defaults.thicknessDp, 8f, 40f),
            segmentLengthPercent = json.floatOr(
                "segmentLengthPercent", defaults.segmentLengthPercent, 30f, 100f,
            ),
            thresholdDp = json.floatOr("thresholdDp", defaults.thresholdDp, 24f, 120f),
            longSwipeThresholdDp = json.floatOr(
                "longSwipeThresholdDp", defaults.longSwipeThresholdDp, 80f, 260f,
            ),
            longPressMs = json.floatOr("longPressMs", defaults.longPressMs, 250f, 900f),
            swipeHoldMs = json.floatOr("swipeHoldMs", defaults.swipeHoldMs, 250f, 2000f),
            vibration = json.boolOr("vibration", defaults.vibration),
            visualFeedback = animation != ActivationAnimation.NONE,
            activationAnimation = animation,
            showZones = json.boolOr("showZones", defaults.showZones),
            edgeInsetDp = json.floatOr("edgeInsetDp", defaults.edgeInsetDp, -24f, 48f),
            offsetXDp = json.floatOr("offsetXDp", defaults.offsetXDp, -60f, 60f),
            offsetYDp = json.floatOr("offsetYDp", defaults.offsetYDp, -60f, 60f),
            activeInApp = json.boolOr("activeInApp", defaults.activeInApp),
            zones = defaults.zones.map { zonesByKey[it.key] ?: it },
        )
    }

    private fun parseFloating(json: JSONObject?): FloatingSettings {
        val defaults = FloatingSettings()
        if (json == null) return defaults
        val itemsJson = json.optJSONArray("items")
        val items = mutableListOf<FloatingItem>()
        val seenIds = mutableSetOf<String>()
        if (itemsJson != null) {
            for (index in 0 until minOf(itemsJson.length(), 16)) {
                val itemJson = itemsJson.optJSONObject(index) ?: continue
                var id = itemJson.optString("id", "").take(80)
                if (id.isBlank() || id in seenIds) id = "element_importe_${index + 1}"
                seenIds.add(id)
                val base = FloatingItem(id = id)
                val menuActions = mutableListOf<ActionChoice>()
                val menuJson = itemJson.optJSONArray("menuActions")
                if (menuJson != null) {
                    for (menuIndex in 0 until minOf(
                        menuJson.length(), FloatingItem.MAX_MENU_ACTIONS,
                    )) {
                        menuActions.add(parseChoice(menuJson.optJSONObject(menuIndex)))
                    }
                }
                val submenuActions = mutableListOf<ActionChoice>()
                val submenuJson = itemJson.optJSONArray("submenuActions")
                if (submenuJson != null) {
                    for (menuIndex in 0 until minOf(
                        submenuJson.length(), FloatingItem.MAX_MENU_ACTIONS,
                    )) {
                        submenuActions.add(parseChoice(submenuJson.optJSONObject(menuIndex)))
                    }
                }
                val itemArcDock = ArcDockSettings.fromJson(
                    JSONObject().apply {
                        itemJson.optJSONObject("arc")?.let { put("arc", it) }
                        itemJson.optJSONObject("dock")?.let { put("dock", it) }
                    },
                )
                items.add(
                    base.copy(
                        name = itemJson.optString("name", base.name)
                            .ifBlank { base.name }.take(30),
                        enabled = itemJson.boolOr("enabled", base.enabled),
                        shape = itemJson.enumOr("shape", base.shape),
                        icon = itemJson.enumOr("icon", base.icon),
                        sizeDp = itemJson.floatOr("sizeDp", base.sizeDp, 32f, 120f),
                        customWidthDp = itemJson.floatOr(
                            "customWidthDp", 0f, 0f, 260f,
                        ),
                        customHeightDp = itemJson.floatOr(
                            "customHeightDp", 0f, 0f, 260f,
                        ),
                        opacityPercent = itemJson.floatOr(
                            "opacityPercent", base.opacityPercent, 10f, 100f,
                        ),
                        colorArgb = itemJson.optLong("colorArgb", base.colorArgb),
                        positionXPercent = itemJson.floatOr(
                            "positionXPercent", base.positionXPercent, 0f, 100f,
                        ),
                        positionYPercent = itemJson.floatOr(
                            "positionYPercent", base.positionYPercent, 0f, 100f,
                        ),
                        draggable = itemJson.boolOr("draggable", base.draggable),
                        autoHideFade = itemJson.boolOr("autoHideFade", false),
                        autoHideEdge = itemJson.boolOr("autoHideEdge", false),
                        autoHideDelaySec = itemJson.floatOr(
                            "autoHideDelaySec", base.autoHideDelaySec, 1f, 30f,
                        ),
                        autoHideOpacityPercent = itemJson.floatOr(
                            "autoHideOpacityPercent",
                            base.autoHideOpacityPercent, 5f, 90f,
                        ),
                        tap = parseChoice(itemJson.optJSONObject("tap")),
                        longPress = parseChoice(itemJson.optJSONObject("longPress")),
                        swipeLong = parseChoice(itemJson.optJSONObject("swipeLong")),
                        swipeHold = parseChoice(itemJson.optJSONObject("swipeHold")),
                        swipeLeft = parseChoice(itemJson.optJSONObject("swipeLeft")),
                        swipeRight = parseChoice(itemJson.optJSONObject("swipeRight")),
                        swipeUp = parseChoice(itemJson.optJSONObject("swipeUp")),
                        swipeDown = parseChoice(itemJson.optJSONObject("swipeDown")),
                        menuTrigger = itemJson.enumOr("menuTrigger", base.menuTrigger),
                        menuLayout = itemJson.enumOr("menuLayout", base.menuLayout),
                        menuActions = menuActions,
                        submenuActions = submenuActions,
                        type = itemJson.enumOr("type", base.type),
                        arc = itemArcDock.arc,
                        dock = itemArcDock.dock,
                    ),
                )
            }
        }
        val animation = json.enumOr(
            "activationAnimation", defaults.activationAnimation,
        )
        return defaults.copy(
            enabled = json.boolOr("enabled", defaults.enabled),
            activeInApp = json.boolOr("activeInApp", defaults.activeInApp),
            longPressMs = json.floatOr("longPressMs", defaults.longPressMs, 250f, 900f),
            longSwipeThresholdDp = json.floatOr(
                "longSwipeThresholdDp", defaults.longSwipeThresholdDp, 80f, 260f,
            ),
            swipeHoldMs = json.floatOr("swipeHoldMs", defaults.swipeHoldMs, 250f, 2000f),
            visualFeedback = animation != ActivationAnimation.NONE,
            activationAnimation = animation,
            items = items,
        )
    }

    private fun parseIsland(json: JSONObject?): IslandSettings {
        val defaults = IslandSettings()
        if (json == null) return defaults
        val packages = mutableSetOf<String>()
        val packagesJson = json.optJSONArray("notificationPackages")
        if (packagesJson != null) {
            for (index in 0 until minOf(packagesJson.length(), 2000)) {
                val value = packagesJson.optString(index, "")
                if (value.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) {
                    packages.add(value)
                }
            }
        }
        return defaults.copy(
            enabled = json.boolOr("enabled", defaults.enabled),
            activeInApp = json.boolOr("activeInApp", defaults.activeInApp),
            positionXPercent = json.floatOr(
                "positionXPercent", defaults.positionXPercent, 0f, 100f,
            ),
            offsetYDp = json.floatOr("offsetYDp", defaults.offsetYDp, 0f, 120f),
            sizePercent = json.floatOr("sizePercent", defaults.sizePercent, 70f, 140f),
            opacityPercent = json.floatOr(
                "opacityPercent", defaults.opacityPercent, 30f, 100f,
            ),
            alignCamera = json.boolOr("alignCamera", defaults.alignCamera),
            preset = json.enumOr("preset", defaults.preset),
            backgroundArgb = json.optLong("backgroundArgb", defaults.backgroundArgb),
            textArgb = json.optLong("textArgb", defaults.textArgb),
            accentArgb = json.optLong("accentArgb", defaults.accentArgb),
            glowArgb = json.optLong("glowArgb", defaults.glowArgb),
            backgroundStyle = json.enumOr("backgroundStyle", defaults.backgroundStyle),
            glowEnabled = json.boolOr("glowEnabled", defaults.glowEnabled),
            idleWidget = json.enumOr("idleWidget", defaults.idleWidget),
            useMaterialYou = json.boolOr("useMaterialYou", defaults.useMaterialYou),
            animationSpeedPercent = json.floatOr(
                "animationSpeedPercent", defaults.animationSpeedPercent, 50f, 200f,
            ),
            longPressAction = json.enumOr("longPressAction", defaults.longPressAction),
            separateLandscape = json.boolOr(
                "separateLandscape", defaults.separateLandscape,
            ),
            landscapePositionXPercent = json.floatOr(
                "landscapePositionXPercent", defaults.landscapePositionXPercent, 0f, 100f,
            ),
            landscapeOffsetYDp = json.floatOr(
                "landscapeOffsetYDp", defaults.landscapeOffsetYDp, 0f, 120f,
            ),
            landscapeSizePercent = json.floatOr(
                "landscapeSizePercent", defaults.landscapeSizePercent, 60f, 140f,
            ),
            idleShowClock = json.boolOr("idleShowClock", defaults.idleShowClock),
            idleShowBattery = json.boolOr("idleShowBattery", defaults.idleShowBattery),
            batteryModule = json.boolOr("batteryModule", defaults.batteryModule),
            torchModule = json.boolOr("torchModule", defaults.torchModule),
            timerModule = json.boolOr("timerModule", defaults.timerModule),
            mediaModule = json.boolOr("mediaModule", defaults.mediaModule),
            notificationsModule = json.boolOr(
                "notificationsModule", defaults.notificationsModule,
            ),
            networkSpeedModule = json.boolOr("networkSpeedModule", defaults.networkSpeedModule),
            systemEventsModule = json.boolOr("systemEventsModule", defaults.systemEventsModule),
            systemEventAirplane = json.boolOr("systemEventAirplane", defaults.systemEventAirplane),
            systemEventWifi = json.boolOr("systemEventWifi", defaults.systemEventWifi),
            systemEventMobileData = json.boolOr("systemEventMobileData", defaults.systemEventMobileData),
            systemEventBluetooth = json.boolOr("systemEventBluetooth", defaults.systemEventBluetooth),
            systemEventAudio = json.boolOr("systemEventAudio", defaults.systemEventAudio),
            systemEventBattery = json.boolOr("systemEventBattery", defaults.systemEventBattery),
            systemEventRotation = json.boolOr("systemEventRotation", defaults.systemEventRotation),
            notificationPackages = packages,
            timerDurationMinutes = json.floatOr(
                "timerDurationMinutes", defaults.timerDurationMinutes, 1f, 120f,
            ),
            timerRunning = false,
            timerEndEpochMs = 0L,
            timerRemainingMs = 0L,
        ).withCloneJson(json.optJSONObject("clone"))
            .withAuraJson(json.optJSONObject("aura"))
    }
}
