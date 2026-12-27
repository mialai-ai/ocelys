/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Automatisation visuelle (1.2.0, phase 3) : « quand je vois ce
 * bouton, appuie dessus ». Règles locales fondées sur les nœuds
 * d'accessibilité déjà accordés (canRetrieveWindowContent, actif pour
 * l'île) : aucune permission nouvelle, aucun réseau, pas de capture
 * d'image (ni MediaProjection, ni canTakeScreenshot), champs mot de
 * passe jamais lus, notre propre paquet jamais observé.
 *
 * Garde-fous, appliqués par le moteur (service/VisualAutomation.kt) :
 * interrupteur général désactivé par défaut, activation par règle,
 * délai minimal entre déclenchements, pas de redéclenchement tant que
 * l'élément reste présent (sauf choix explicite), plafond horaire,
 * confirmation forcée pour les actions sensibles et pour l'appui sur
 * un élément au libellé destructeur, journal local consultable et
 * effaçable, jamais exporté. Les règles, elles, voyagent dans la
 * sauvegarde Ocelys (export/import manuel).
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Correspondance du texte cherché avec le texte ou la description. */
enum class VisualMatchMode { Contains, Exact }

/** Ce que fait la règle quand l'élément est vu. */
enum class VisualActionKind {
    /** Appuie sur l'élément vu (ou son parent cliquable). */
    ClickElement,

    /** Exécute une action du catalogue mutualisé. */
    Catalog
}

/** Confirmation avant exécution ; le sensible force toujours. */
enum class VisualConfirmMode { Never, Always }

data class VisualRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = true,
    /** Texte ou description cherché, insensible à la casse. */
    val query: String = "",
    val matchMode: VisualMatchMode = VisualMatchMode.Contains,
    /** Paquet de l'app visée ; vide = toutes les apps. */
    val packageName: String = "",
    val packageLabel: String = "",
    val actionKind: VisualActionKind = VisualActionKind.ClickElement,
    /** Action du catalogue si [actionKind] vaut Catalog. */
    val choice: GestureActionChoice = GestureActionChoice(),
    val confirmMode: VisualConfirmMode = VisualConfirmMode.Never,
    /** Redéclencher tant que l'élément reste présent (défaut : non). */
    val repeatWhilePresent: Boolean = false,
    /** Délai minimal entre deux déclenchements, en secondes. */
    val cooldownSeconds: Int = DEFAULT_COOLDOWN_SECONDS,
    /** Plafond de déclenchements par heure glissante. */
    val maxPerHour: Int = DEFAULT_MAX_PER_HOUR
) {
    val isUsable: Boolean
        get() = query.isNotBlank() &&
            (actionKind == VisualActionKind.ClickElement ||
                VisualAutomationPolicy.isAllowed(choice.action))

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("enabled", enabled)
        put("query", query)
        put("matchMode", matchMode.name)
        put("packageName", packageName)
        put("packageLabel", packageLabel)
        put("actionKind", actionKind.name)
        put("choice", choice.toJson())
        put("confirmMode", confirmMode.name)
        put("repeatWhilePresent", repeatWhilePresent)
        put("cooldownSeconds", cooldownSeconds)
        put("maxPerHour", maxPerHour)
    }

    companion object {
        const val DEFAULT_COOLDOWN_SECONDS = 30
        const val DEFAULT_MAX_PER_HOUR = 20
        const val MAX_QUERY_CHARS = 200

        fun fromJson(json: JSONObject?): VisualRule? {
            if (json == null) return null
            val query = json.optString("query", "").take(MAX_QUERY_CHARS)
            if (query.isBlank()) return null
            return VisualRule(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                name = json.optString("name", "").take(120),
                enabled = json.opt("enabled") as? Boolean ?: true,
                query = query,
                matchMode = VisualMatchMode.entries.firstOrNull {
                    it.name == json.optString("matchMode", "")
                } ?: VisualMatchMode.Contains,
                packageName = json.optString("packageName", "").take(200),
                packageLabel = json.optString("packageLabel", "").take(120),
                actionKind = VisualActionKind.entries.firstOrNull {
                    it.name == json.optString("actionKind", "")
                } ?: VisualActionKind.ClickElement,
                choice = GestureActionChoice.fromJson(json.optJSONObject("choice")),
                confirmMode = VisualConfirmMode.entries.firstOrNull {
                    it.name == json.optString("confirmMode", "")
                } ?: VisualConfirmMode.Never,
                repeatWhilePresent =
                    json.opt("repeatWhilePresent") as? Boolean ?: false,
                cooldownSeconds = json.optInt(
                    "cooldownSeconds", DEFAULT_COOLDOWN_SECONDS
                ).coerceIn(5, 3600),
                maxPerHour = json.optInt("maxPerHour", DEFAULT_MAX_PER_HOUR)
                    .coerceIn(1, 200)
            )
        }
    }
}

/** Issue d'un déclenchement, affichée telle quelle dans le journal. */
enum class VisualLogOutcome {
    Executed, Confirmed, Refused, ConfirmationExpired, ClickFailed, Test,
    // BUG-039 : séquences enregistrées, même journal local.
    Recorded, SequenceExecuted, SequenceRefused, SequenceFailed
}

data class VisualLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val ruleId: String = "",
    val ruleName: String = "",
    val atMs: Long = System.currentTimeMillis(),
    val packageName: String = "",
    /** Texte de l'élément vu, borné ; jamais un champ mot de passe. */
    val matchedText: String = "",
    /** Libellé de l'action au moment du déclenchement. */
    val actionLabel: String = "",
    val outcome: VisualLogOutcome = VisualLogOutcome.Executed
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("ruleId", ruleId)
        put("ruleName", ruleName)
        put("atMs", atMs)
        put("packageName", packageName)
        put("matchedText", matchedText)
        put("actionLabel", actionLabel)
        put("outcome", outcome.name)
    }

    companion object {
        fun fromJson(json: JSONObject?): VisualLogEntry? {
            if (json == null) return null
            return VisualLogEntry(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                ruleId = json.optString("ruleId", "").take(64),
                ruleName = json.optString("ruleName", "").take(120),
                atMs = json.optLong("atMs", 0L),
                packageName = json.optString("packageName", "").take(200),
                matchedText = json.optString("matchedText", "").take(200),
                actionLabel = json.optString("actionLabel", "").take(200),
                outcome = VisualLogOutcome.entries.firstOrNull {
                    it.name == json.optString("outcome", "")
                } ?: VisualLogOutcome.Executed
            )
        }
    }
}

/**
 * BUG-039 : une étape de séquence enregistrée. Seuls le libellé de
 * l'élément cliqué, son application et le délai sont gardés :
 * jamais un champ mot de passe, jamais un champ de saisie, jamais
 * le texte tapé (le moteur refuse ces nœuds à la capture).
 */
data class RecordedStep(
    val label: String = "",
    val packageName: String = "",
    val longClick: Boolean = false,
    /** Délai avant cette étape, borné à la capture et au rejeu. */
    val delayBeforeMs: Long = 400L
) {
    val looksSensitive: Boolean
        get() = label.isBlank() ||
            VisualAutomationPolicy.looksDestructive(label)

    fun toJson(): JSONObject = JSONObject().apply {
        put("label", label)
        put("packageName", packageName)
        put("longClick", longClick)
        put("delayBeforeMs", delayBeforeMs)
    }

    companion object {
        fun fromJson(json: JSONObject?): RecordedStep? {
            if (json == null) return null
            val label = json.optString("label", "").trim().take(MAX_LABEL_CHARS)
            if (label.isBlank()) return null
            return RecordedStep(
                label = label,
                packageName = json.optString("packageName", "").take(200),
                longClick = json.opt("longClick") as? Boolean ?: false,
                delayBeforeMs = json.optLong("delayBeforeMs", 400L)
                    .coerceIn(0L, MAX_DELAY_MS)
            )
        }

        const val MAX_LABEL_CHARS = 120
        const val MAX_DELAY_MS = 10_000L
    }
}

/**
 * BUG-039 : séquence de clics enregistrée par l'utilisateur,
 * rejouée seulement sur demande explicite (action du catalogue ou
 * bouton). Confirmation forcée au rejeu si une étape semble
 * sensible/destructrice : jamais d'exécution silencieuse
 * destructive.
 */
data class RecordedSequence(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = true,
    val steps: List<RecordedStep> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val needsRunConfirmation: Boolean
        get() = steps.any { it.looksSensitive }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("enabled", enabled)
        put("createdAtMs", createdAtMs)
        put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })
    }

    companion object {
        const val MAX_STEPS = 24

        fun fromJson(json: JSONObject?): RecordedSequence? {
            if (json == null) return null
            val array = json.optJSONArray("steps") ?: return null
            val steps = (0 until minOf(array.length(), MAX_STEPS))
                .mapNotNull { RecordedStep.fromJson(array.optJSONObject(it)) }
            if (steps.isEmpty()) return null
            return RecordedSequence(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                name = json.optString("name", "").take(80),
                enabled = json.opt("enabled") as? Boolean ?: true,
                steps = steps,
                createdAtMs = json.optLong("createdAtMs", 0L)
            )
        }
    }
}

data class VisualAutomationSettings(
    /** Interrupteur général : désactivé par défaut, règles conservées. */
    val enabled: Boolean = false,
    val rules: List<VisualRule> = emptyList(),
    /** BUG-039 : enregistrement de séquences, opt-in séparé. */
    val recorderEnabled: Boolean = false,
    val sequences: List<RecordedSequence> = emptyList(),
    /** Journal local, du plus récent au plus ancien. Jamais exporté. */
    val log: List<VisualLogEntry> = emptyList()
) {
    val activeRules: List<VisualRule>
        get() = if (!enabled) emptyList()
        else rules.filter { it.enabled && it.isUsable }

    fun withRule(rule: VisualRule): VisualAutomationSettings {
        val next = if (rules.any { it.id == rule.id }) {
            rules.map { if (it.id == rule.id) rule else it }
        } else {
            (rules + rule).take(MAX_RULES)
        }
        return copy(rules = next)
    }

    fun withoutRule(id: String): VisualAutomationSettings =
        copy(rules = rules.filterNot { it.id == id })

    fun withSequence(sequence: RecordedSequence): VisualAutomationSettings {
        val next = if (sequences.any { it.id == sequence.id }) {
            sequences.map { if (it.id == sequence.id) sequence else it }
        } else {
            (sequences + sequence).take(MAX_SEQUENCES)
        }
        return copy(sequences = next)
    }

    fun withoutSequence(id: String): VisualAutomationSettings =
        copy(sequences = sequences.filterNot { it.id == id })

    fun withLog(entry: VisualLogEntry): VisualAutomationSettings =
        copy(log = (listOf(entry) + log).take(MAX_LOG))

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("rules", JSONArray().apply { rules.forEach { put(it.toJson()) } })
        put("recorderEnabled", recorderEnabled)
        put(
            "sequences",
            JSONArray().apply { sequences.forEach { put(it.toJson()) } }
        )
        put("log", JSONArray().apply { log.forEach { put(it.toJson()) } })
    }

    /**
     * Export de sauvegarde : les règles voyagent, le journal jamais
     * (il dit ce qui a été vu à l'écran, ça reste sur l'appareil).
     */
    fun toBackupJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("rules", JSONArray().apply { rules.forEach { put(it.toJson()) } })
        // Les séquences voyagent (libellés confirmés à la sauvegarde,
        // dit dans la confirmation) ; le journal, jamais.
        put("recorderEnabled", recorderEnabled)
        put(
            "sequences",
            JSONArray().apply { sequences.forEach { put(it.toJson()) } }
        )
        put("logExcluded", true)
    }

    companion object {
        val Default = VisualAutomationSettings()
        const val MAX_RULES = 24
        const val MAX_SEQUENCES = 24
        const val MAX_LOG = 100

        fun fromJson(json: JSONObject?): VisualAutomationSettings {
            if (json == null) return Default
            val rulesArray = json.optJSONArray("rules")
            val rules = if (rulesArray == null) emptyList() else
                (0 until minOf(rulesArray.length(), MAX_RULES))
                    .mapNotNull { VisualRule.fromJson(rulesArray.optJSONObject(it)) }
                    .distinctBy { it.id }
            val logArray = json.optJSONArray("log")
            val log = if (logArray == null) emptyList() else
                (0 until minOf(logArray.length(), MAX_LOG))
                    .mapNotNull { VisualLogEntry.fromJson(logArray.optJSONObject(it)) }
                    .distinctBy { it.id }
            val sequencesArray = json.optJSONArray("sequences")
            val sequences = if (sequencesArray == null) emptyList() else
                (0 until minOf(sequencesArray.length(), MAX_SEQUENCES))
                    .mapNotNull {
                        RecordedSequence.fromJson(sequencesArray.optJSONObject(it))
                    }
                    .distinctBy { it.id }
            return VisualAutomationSettings(
                enabled = json.opt("enabled") as? Boolean ?: false,
                rules = rules,
                recorderEnabled =
                    json.opt("recorderEnabled") as? Boolean ?: false,
                sequences = sequences,
                log = log
            )
        }

        /** Import : règles et interrupteur remplacés, journal local gardé. */
        fun fromBackupJson(
            json: JSONObject?,
            current: VisualAutomationSettings
        ): VisualAutomationSettings {
            if (json == null) return current
            val imported = fromJson(json)
            return imported.copy(log = current.log)
        }
    }
}

/**
 * Politique de sécurité de l'automatisation visuelle, partagée par
 * l'interface (liste claire) et le moteur (application réelle).
 */
object VisualAutomationPolicy {

    /**
     * Actions du catalogue exclues des règles : « Aucune » n'a pas de
     * sens, ouvrir un fichier exige une URI choisie au cas par cas, et
     * épingler une capture photographierait l'écran en boucle et
     * exige un déclenchement manuel consenti. Tout le
     * reste du catalogue mutualisé est proposable.
     */
    val EXCLUDED_ACTIONS: Set<GestureAction> = setOf(
        GestureAction.NONE,
        GestureAction.OPEN_FILE,
        GestureAction.OPEN_FOLDER,
        GestureAction.PIN_SCREEN_TEXT,
        // Même raison : copier le texte de l'écran lit l'écran et
        // ouvre un panneau ; jamais depuis une règle automatique.
        GestureAction.COPY_SCREEN_TEXT,
        // L'historique des notifications est sensible : son panneau
        // ne s'ouvre que manuellement, jamais par une règle.
        GestureAction.HISTORY_PANEL,
        // Le pointeur une main est un geste manuel : jamais ouvert
        // par une règle automatique.
        GestureAction.ONE_HAND_TOGGLE,
        // La gravité est un effet ludique manuel : jamais déclenché
        // par une règle automatique.
        GestureAction.GRAVITY_TRIGGER,
        // Pense-bête, panneau de contrôle et enregistrement/rejeu de
        // séquence sont des gestes manuels : jamais par une règle.
        GestureAction.REMINDER_PANEL,
        GestureAction.ISLAND_CONTROL_PANEL,
        GestureAction.RECORD_SEQUENCE,
        GestureAction.RUN_SEQUENCE,
        // BUG-075 : défilement et pause des gestes sont des gestes
        // manuels ; jamais par une règle automatique.
        GestureAction.SCROLL_PANEL,
        GestureAction.PAUSE_GESTURES_10S,
        // #53 : un site ne s'ouvre que sur action explicite de
        // l'utilisateur, jamais depuis une règle automatique.
        GestureAction.OPEN_WEBSITE,
        // #20 : le mémo est un panneau manuel, comme les autres.
        GestureAction.GESTURE_MEMO_PANEL,
        // #13/#14 : voile d'écran et tuile d'enregistrement système
        // sont des gestes manuels ; jamais par une règle automatique.
        GestureAction.SCREEN_FILTER_TOGGLE,
        GestureAction.SCREEN_RECORD_SYSTEM,
        // #29 : panneau manuel, jamais par une règle automatique.
        GestureAction.STEP_COUNTER_PANEL
    )

    /**
     * Actions sensibles : jamais silencieuses, confirmation forcée
     * même si la règle dit « sans confirmation ». Une macro peut
     * contenir n'importe quelle étape, coller insère du texte : les
     * deux sont sensibles par construction.
     */
    val SENSITIVE_ACTIONS: Set<GestureAction> = setOf(
        GestureAction.LOCK_SCREEN,
        GestureAction.POWER_MENU,
        GestureAction.DO_NOT_DISTURB,
        GestureAction.ROTATION_AUTO,
        GestureAction.SCREENSHOT,
        GestureAction.RUN_MACRO,
        GestureAction.PASTE_TEXT,
        GestureAction.SWITCH_PROFILE,
        GestureAction.OPEN_SETTING,
        GestureAction.INPUT_METHOD
    )

    fun isAllowed(action: GestureAction): Boolean =
        action.supported && action !in EXCLUDED_ACTIONS

    fun isSensitive(action: GestureAction): Boolean = action in SENSITIVE_ACTIONS

    /**
     * Libellés d'élément considérés destructeurs ou engageants :
     * appuyer dessus exige toujours confirmation. Liste FR + EN,
     * correspondance par mot contenu, insensible à la casse.
     */
    private val DESTRUCTIVE_WORDS = listOf(
        "supprimer", "effacer", "désinstaller", "desinstaller",
        "réinitialiser", "reinitialiser", "formater", "payer",
        "acheter", "commander", "envoyer", "publier", "partager",
        "confirmer l'achat", "valider la commande", "se déconnecter",
        "delete", "remove", "uninstall", "reset", "format", "pay",
        "buy", "purchase", "order", "send", "publish", "share",
        "log out", "sign out", "erase", "discard", "destroy"
    )

    fun looksDestructive(label: String): Boolean {
        val normalized = normalize(label)
        return DESTRUCTIVE_WORDS.any { normalized.contains(it) }
    }

    /** Confirmation requise pour ce déclenchement précis ? */
    fun needsConfirmation(rule: VisualRule, matchedText: String): Boolean =
        rule.confirmMode == VisualConfirmMode.Always ||
            (rule.actionKind == VisualActionKind.Catalog &&
                isSensitive(rule.choice.action)) ||
            (rule.actionKind == VisualActionKind.ClickElement &&
                looksDestructive(matchedText))

    fun normalize(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    fun matches(query: String, candidate: String, mode: VisualMatchMode): Boolean {
        val needle = normalize(query)
        if (needle.isEmpty()) return false
        val haystack = normalize(candidate)
        return when (mode) {
            VisualMatchMode.Contains -> haystack.contains(needle)
            VisualMatchMode.Exact -> haystack == needle
        }
    }
}
