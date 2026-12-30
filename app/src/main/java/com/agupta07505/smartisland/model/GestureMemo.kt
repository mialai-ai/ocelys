/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Mémo « Mes gestes » (#20) : la liste lisible de tout ce qui est
 * configuré — zones de bord, éléments flottants (déclencheurs et
 * menus), gestes deux doigts (global et exceptions) et gestes
 * composés — construite depuis les réglages réels, jamais depuis une
 * copie. Même construction pour l'écran des réglages et pour le
 * panneau borné : les deux affichent exactement la même chose.
 * Seules les actions réellement configurées apparaissent ; une
 * famille désactivée est signalée comme telle au lieu de laisser
 * croire que ses gestes marchent. Borné partout, logique pure.
 */

package com.agupta07505.smartisland.model

/** Familles du mémo, dans l'ordre d'affichage. */
enum class GestureMemoSection {
    EdgeZones, Elements, TwoFinger, Compound
}

/**
 * Une ligne du mémo : [source] dit où (zone, élément, surface),
 * [gesture] le déclencheur, [choice] l'action. Les libellés sont
 * résolus par l'affichage (chaînes localisées) ; [source] et
 * [gesture] portent déjà les noms saisis par l'utilisateur quand il
 * y en a, sinon des clés stables traduites à l'affichage.
 */
data class GestureMemoEntry(
    val section: GestureMemoSection,
    val source: String,
    val gesture: String,
    val choice: GestureActionChoice,
    /** Faux si la famille ou la surface est désactivée : ligne grisée. */
    val active: Boolean = true
)

data class GestureMemo(
    val entries: List<GestureMemoEntry>,
    /** Vrai si la liste a été plafonnée (affiché honnêtement). */
    val truncated: Boolean = false
) {
    fun entriesOf(section: GestureMemoSection): List<GestureMemoEntry> =
        entries.filter { it.section == section }
}

/**
 * Recherche du mémo : insensible à la casse et aux accents, mots
 * combinés en ET. Logique pure et bornée, partagée réglages/panneau,
 * aucun suivi ni coût quand le mémo est fermé.
 */
object GestureMemoSearch {
    private val diacritics = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
            .replace(diacritics, "")
            .lowercase(java.util.Locale.FRENCH)
            .replace("œ", "oe")
            .replace("æ", "ae")

    fun matches(query: String, vararg fields: String): Boolean {
        val tokens = normalize(query).split(separators).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true
        val haystack = normalize(fields.joinToString(" "))
        return tokens.all { token -> haystack.contains(token) }
    }
}

object GestureMemoBuilder {

    const val MAX_ENTRIES = 240

    fun build(
        edge: EdgeGestureSettings,
        elements: ElementsSettings,
        tools: ToolsSettings
    ): GestureMemo {
        val entries = mutableListOf<GestureMemoEntry>()
        // Zones de bord : seulement les déclencheurs configurés.
        for (zone in edge.zones) {
            for (trigger in GestureTrigger.entries) {
                val choice = zone.choiceFor(trigger)
                if (choice.action == GestureAction.NONE) continue
                entries.add(
                    GestureMemoEntry(
                        section = GestureMemoSection.EdgeZones,
                        source = "edge:${zone.edge.name}:${zone.segment}",
                        gesture = "trigger:${trigger.name}",
                        choice = choice,
                        active = edge.enabled && zone.enabled
                    )
                )
            }
        }
        // Éléments flottants : déclencheurs puis entrées de menu.
        for (element in elements.elements) {
            val source = element.name.ifBlank { "element:${element.id}" }
            val active = elements.enabled && element.enabled
            for ((trigger, choice) in elementTriggers(element)) {
                if (choice.action == GestureAction.NONE) continue
                entries.add(
                    GestureMemoEntry(
                        GestureMemoSection.Elements, source,
                        "trigger:${trigger.name}", choice, active
                    )
                )
            }
            for (entry in element.menuEntries) {
                addMenuEntry(entries, source, entry, active, depth = 0)
            }
        }
        // Deux doigts : global, puis exceptions par surface. Une
        // exception « Aucune » est une information (désactivé ici),
        // elle apparaît comme telle.
        if (tools.twoFingerGlobalActions.isNotEmpty() ||
            tools.twoFingerSurfaceActions.isNotEmpty()
        ) {
            for (gesture in TwoFingerGesture.entries) {
                val choice = tools.twoFingerGlobalActions[gesture.name]
                    ?: continue
                entries.add(
                    GestureMemoEntry(
                        GestureMemoSection.TwoFinger, "twofinger:global",
                        "twofinger:${gesture.name}", choice,
                        active = tools.twoFingerEnabled &&
                            choice.action != GestureAction.NONE
                    )
                )
            }
            for ((surface, choices) in tools.twoFingerSurfaceActions) {
                for (gesture in TwoFingerGesture.entries) {
                    val choice = choices[gesture.name] ?: continue
                    entries.add(
                        GestureMemoEntry(
                            GestureMemoSection.TwoFinger,
                            "twofinger:$surface",
                            "twofinger:${gesture.name}", choice,
                            active = tools.twoFingerEnabled &&
                                choice.action != GestureAction.NONE
                        )
                    )
                }
            }
        }
        // Gestes composés : enchaînement lisible -> action finale.
        for (gesture in tools.compoundGestures) {
            if (gesture.choice.action == GestureAction.NONE) continue
            entries.add(
                GestureMemoEntry(
                    section = GestureMemoSection.Compound,
                    source = gesture.name.ifBlank { "compound:${gesture.id}" },
                    gesture = gesture.steps.joinToString(" → ") { step ->
                        CompoundStepKey.triggerOf(step)?.name ?: step
                    },
                    choice = gesture.choice,
                    active = tools.compoundGesturesEnabled && gesture.isUsable
                )
            )
        }
        return GestureMemo(
            entries = entries.take(MAX_ENTRIES),
            truncated = entries.size > MAX_ENTRIES
        )
    }

    private fun addMenuEntry(
        entries: MutableList<GestureMemoEntry>,
        source: String,
        entry: ElementMenuEntry,
        active: Boolean,
        depth: Int
    ) {
        if (entry.choice.action != GestureAction.NONE) {
            entries.add(
                GestureMemoEntry(
                    GestureMemoSection.Elements, source,
                    "menu:" + entry.label.ifBlank { "menu" },
                    entry.choice, active
                )
            )
        }
        if (depth < 1) {
            entry.children.forEach { child ->
                addMenuEntry(entries, source, child, active, depth + 1)
            }
        }
    }

    /** Déclencheurs d'un élément, dans l'ordre des réglages. */
    fun elementTriggers(
        element: FloatingElement
    ): List<Pair<GestureTrigger, GestureActionChoice>> = if (
        element.isOrbitBubble
    ) {
        // Maintien-glisser-relâcher ouvre le menu : seuls appui et
        // double appui sont des déclencheurs séparés.
        listOf(
            GestureTrigger.TAP to element.tap,
            GestureTrigger.DOUBLE_TAP to element.doubleTap
        )
    } else listOf(
        GestureTrigger.TAP to element.tap,
        GestureTrigger.DOUBLE_TAP to element.doubleTap,
        GestureTrigger.LONG_PRESS to element.longPress,
        GestureTrigger.SWIPE_UP to element.swipeUp,
        GestureTrigger.SWIPE_DOWN to element.swipeDown,
        GestureTrigger.SWIPE_LEFT to element.swipeLeft,
        GestureTrigger.SWIPE_RIGHT to element.swipeRight,
        GestureTrigger.SWIPE_LONG to element.swipeLong,
        GestureTrigger.SWIPE_HOLD to element.swipeHold,
        GestureTrigger.SWIPE_HOLD_LEFT to element.swipeHoldLeft,
        GestureTrigger.SWIPE_HOLD_RIGHT to element.swipeHoldRight,
        GestureTrigger.SWIPE_HOLD_UP to element.swipeHoldUp,
        GestureTrigger.SWIPE_HOLD_DOWN to element.swipeHoldDown
    )
}
