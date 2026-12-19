/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Gestes composés (idée 33) et motifs haptiques (idée 37), 1.6.0.
 * Tout est optionnel et désactivé par défaut : sans l'interrupteur,
 * aucun enchaînement n'est observé et les vibrations restent celles
 * d'avant. Format JSON propre à Ocelys, tolérant et borné.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Une étape d'un geste composé, identifiée par une clé stable :
 * `edge:<BORD>:<segment>:<déclencheur>` pour une zone de bord,
 * `element:<id>:<déclencheur>` pour un élément flottant.
 * Les déclencheurs d'élément réutilisent les noms de [GestureTrigger]
 * (TAP, DOUBLE_TAP, LONG_PRESS, SWIPE_UP/DOWN/LEFT/RIGHT,
 * SWIPE_LONG, SWIPE_HOLD).
 */
object CompoundStepKey {
    fun edge(zone: GestureZone, trigger: GestureTrigger): String =
        "edge:${zone.edge.name}:${zone.segment}:${trigger.name}"

    fun element(elementId: String, trigger: GestureTrigger): String =
        "element:$elementId:${trigger.name}"

    fun isValid(key: String): Boolean {
        val parts = key.split(":")
        return when (parts.firstOrNull()) {
            "edge" -> parts.size == 4 &&
                GestureEdge.entries.any { it.name == parts[1] } &&
                parts[2].toIntOrNull() in 0..2 &&
                GestureTrigger.entries.any { it.name == parts[3] }
            "element" -> parts.size == 3 && parts[1].isNotBlank() &&
                parts[1].length <= 64 &&
                GestureTrigger.entries.any { it.name == parts[2] } &&
                parts[2] != GestureTrigger.SWIPE.name
            else -> false
        }
    }

    /** Zone concernée par une clé de bord, ou null. */
    fun edgeZone(key: String): Pair<GestureEdge, Int>? {
        val parts = key.split(":")
        if (parts.size != 4 || parts[0] != "edge") return null
        val edge = GestureEdge.entries.firstOrNull { it.name == parts[1] }
            ?: return null
        val segment = parts[2].toIntOrNull()?.takeIf { it in 0..2 }
            ?: return null
        return edge to segment
    }

    fun triggerOf(key: String): GestureTrigger? =
        GestureTrigger.entries.firstOrNull { it.name == key.substringAfterLast(":") }

    fun elementIdOf(key: String): String? {
        val parts = key.split(":")
        return if (parts.size == 3 && parts[0] == "element") parts[1] else null
    }
}

/**
 * Geste composé : 2 à 4 étapes dans l'ordre, chacune dans le délai
 * [windowMs] après la précédente, puis une action du catalogue.
 * L'action directe éventuelle d'une étape continue de s'exécuter :
 * pour un enchaînement « pur », choisir des déclencheurs sans action
 * directe (l'écran de création le dit et le signale).
 */
data class CompoundGesture(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = true,
    val steps: List<String> = emptyList(),
    val choice: GestureActionChoice = GestureActionChoice(),
    val windowMs: Float = DEFAULT_WINDOW_MS
) {
    val isUsable: Boolean
        get() = enabled && steps.size in MIN_STEPS..MAX_STEPS &&
            steps.all { CompoundStepKey.isValid(it) } &&
            choice.action != GestureAction.NONE && choice.action.supported &&
            choice.action != GestureAction.RECORD_SEQUENCE &&
            choice.action != GestureAction.RUN_SEQUENCE

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("enabled", enabled)
        put("steps", JSONArray().apply { steps.forEach { put(it) } })
        put("choice", choice.toJson())
        put("windowMs", windowMs.toDouble())
    }

    companion object {
        const val MIN_STEPS = 2
        const val MAX_STEPS = 4
        const val DEFAULT_WINDOW_MS = 2500f
        const val MIN_WINDOW_MS = 800f
        const val MAX_WINDOW_MS = 5000f

        fun fromJson(json: JSONObject?): CompoundGesture? {
            if (json == null) return null
            val array = json.optJSONArray("steps")
            val steps = if (array == null) emptyList() else
                (0 until minOf(array.length(), MAX_STEPS))
                    .map { array.optString(it, "").take(96) }
                    .filter { CompoundStepKey.isValid(it) }
            val choice = GestureActionChoice.fromJson(json.optJSONObject("choice"))
                .let { if (it.action.supported) it else GestureActionChoice() }
            val window = (json.opt("windowMs") as? Number)?.toFloat()
                ?.takeIf { it.isFinite() }
                ?.coerceIn(MIN_WINDOW_MS, MAX_WINDOW_MS) ?: DEFAULT_WINDOW_MS
            return CompoundGesture(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                name = json.optString("name", "").take(80),
                enabled = json.opt("enabled") as? Boolean ?: true,
                steps = steps,
                choice = choice,
                windowMs = window
            )
        }
    }
}

/** Avancement visible d'un enchaînement en cours. */
data class CompoundProgress(
    val gesture: CompoundGesture,
    val doneSteps: Int,
    val deadlineMs: Long
)

/**
 * Moteur d'enchaînement, sans Android : plusieurs gestes peuvent
 * partager un début, chacun avance de son côté. Un geste différent
 * de l'étape attendue annule l'enchaînement concerné (mais peut en
 * commencer un autre). Si plusieurs enchaînements se terminent sur
 * la même étape, seul le plus long s'exécute : jamais deux actions
 * pour un seul geste, donc pas de déclenchement accidentel en double.
 * Aucun minuteur propre : l'expiration est vérifiée à l'étape
 * suivante et par l'affichage de progression.
 */
class CompoundGestureMatcher {
    private data class State(var done: Int, var deadlineMs: Long)

    private val states = mutableMapOf<String, State>()

    fun cancel() = states.clear()

    fun activeProgress(
        gestures: List<CompoundGesture>,
        nowMs: Long
    ): CompoundProgress? {
        prune(gestures, nowMs)
        return gestures.filter { it.isUsable }
            .mapNotNull { gesture ->
                states[gesture.id]?.let {
                    CompoundProgress(gesture, it.done, it.deadlineMs)
                }
            }
            .maxWithOrNull(
                compareBy({ it.doneSteps }, { it.gesture.steps.size })
            )
    }

    /**
     * Enregistre une étape. Retourne le geste terminé à exécuter,
     * ou null. [progress] reçoit l'avancement après l'étape (null
     * si plus rien n'est en cours).
     */
    fun onStep(
        gestures: List<CompoundGesture>,
        key: String,
        nowMs: Long
    ): CompoundGesture? {
        val usable = gestures.filter { it.isUsable }
        prune(usable, nowMs)
        var completed: CompoundGesture? = null
        for (gesture in usable) {
            val state = states[gesture.id]
            when {
                state != null && gesture.steps.getOrNull(state.done) == key -> {
                    state.done += 1
                    state.deadlineMs = nowMs + gesture.windowMs.toLong()
                    if (state.done >= gesture.steps.size) {
                        states.remove(gesture.id)
                        if (completed == null ||
                            gesture.steps.size > completed.steps.size
                        ) {
                            completed = gesture
                        }
                    }
                }
                state != null -> {
                    // Étape inattendue : cet enchaînement est annulé.
                    // La même étape peut le recommencer si c'est son début.
                    states.remove(gesture.id)
                    if (gesture.steps.firstOrNull() == key) {
                        states[gesture.id] = State(
                            1, nowMs + gesture.windowMs.toLong()
                        )
                    }
                }
                gesture.steps.firstOrNull() == key -> {
                    states[gesture.id] = State(
                        1, nowMs + gesture.windowMs.toLong()
                    )
                }
            }
        }
        // Un enchaînement terminé annule les autres en cours : l'action
        // part, on repart proprement, pas d'effet de bord différé.
        if (completed != null) states.clear()
        return completed
    }

    private fun prune(gestures: List<CompoundGesture>, nowMs: Long) {
        val ids = gestures.map { it.id }.toSet()
        states.entries.removeAll { (id, state) ->
            id !in ids || nowMs > state.deadlineMs
        }
    }
}

/** Motifs de vibration proposés (idée 37). Classic = comportement d'avant. */
enum class HapticPattern {
    Classic, Tick, DoubleTick, TripleTick, LongPulse, Rising, Falling
}

/** Événements pouvant recevoir un motif en exception. */
enum class HapticEvent {
    IslandExpand, IslandCollapse, IslandSwipe, IslandHold,
    IslandMerge, IslandLock, Gesture, Element,
    CompoundStep, CompoundComplete, AppDrawerLaunch
}
