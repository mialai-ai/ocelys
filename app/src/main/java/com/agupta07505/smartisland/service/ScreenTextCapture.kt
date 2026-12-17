/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Lecture du texte de l'écran pour les épingles, sans autorisation en
 * plus : seuls les nœuds d'accessibilité déjà accessibles au service
 * (canRetrieveWindowContent, actif depuis le clone pour l'île) sont
 * lus, et seulement au moment où Miai déclenche « Épingler le texte de
 * l'écran ». Aucune capture d'image : pas de MediaProjection (nouveau
 * consentement système), pas de canTakeScreenshot (capacité sensible
 * nouvelle du service). Conséquence franche, dite dans l'app : les
 * images, vidéos et textes dessinés sans nœud (certains jeux, canvas)
 * ne peuvent pas être épinglés ainsi.
 *
 * Garde-fous : champs mot de passe jamais lus, notre propre paquet
 * ignoré, parcours borné (nœuds, profondeur, candidats, longueur),
 * rien n'est conservé sur disque avant le choix explicite d'épingler.
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.agupta07505.smartisland.model.PinItem

/** Résultat d'une lecture, en mémoire seulement jusqu'au choix de l'épingle. */
data class ScreenTextCapture(
    val packageName: String = "",
    /** Texte sélectionné dans l'app, si une sélection existe. */
    val selection: String? = null,
    /** Éléments de texte visibles, dans l'ordre de lecture. */
    val candidates: List<String> = emptyList(),
    val capturedAtMs: Long = 0L
) {
    val allText: String
        get() = candidates.joinToString("\n").take(PinItem.MAX_TEXT)

    /** Tout copier : plafond plus large que celui d'une épingle. */
    val allTextForCopy: String
        get() = candidates.joinToString("\n").take(MAX_COPY_CHARS)

    companion object {
        /** Plafond d'une copie groupée, borné comme le reste. */
        const val MAX_COPY_CHARS = 20_000
    }

    val isEmpty: Boolean
        get() = selection.isNullOrBlank() && candidates.isEmpty()
}

/** Dernière capture, partagée entre l'action et le panneau Épingles. */
object ScreenTextCaptureStore {
    @Volatile
    var last: ScreenTextCapture? = null

    fun clear() {
        last = null
    }
}

object ScreenTextReader {

    private const val MAX_NODES = 600
    private const val MAX_DEPTH = 40
    private const val MAX_CANDIDATES = 50
    private const val MAX_CANDIDATE_CHARS = 2_000

    private data class Found(val text: String, val top: Int, val left: Int)

    /**
     * Lit la fenêtre active. À appeler avant d'ouvrir un panneau Ocelys,
     * sinon la fenêtre active devient la nôtre. Retourne une capture
     * vide (jamais d'exception) si rien n'est lisible.
     */
    fun capture(service: AccessibilityService): ScreenTextCapture {
        val root = runCatching { service.rootInActiveWindow }.getOrNull()
            ?: return ScreenTextCapture(capturedAtMs = System.currentTimeMillis())
        val rootPackage = root.packageName?.toString().orEmpty()
        if (rootPackage == service.packageName) {
            return ScreenTextCapture(
                packageName = rootPackage,
                capturedAtMs = System.currentTimeMillis()
            )
        }
        var selection: String? = null
        val found = mutableListOf<Found>()
        val bounds = Rect()
        // Parcours itératif borné : un arbre énorme ou cyclique ne peut
        // ni bloquer ni faire boucler le service.
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = stack.removeLast()
            visited++
            runCatching {
                if (node.isPassword) return@runCatching
                val nodePackage = node.packageName?.toString().orEmpty()
                if (nodePackage == service.packageName) return@runCatching

                val text = node.text?.toString()?.trim().orEmpty()
                if (selection == null && text.isNotEmpty()) {
                    val start = node.textSelectionStart
                    val end = node.textSelectionEnd
                    if (start in 0 until text.length && end > start) {
                        selection = text.substring(start, minOf(end, text.length))
                            .trim().take(ScreenTextCapture.MAX_COPY_CHARS)
                            .ifBlank { null }
                    }
                }

                val label = text.ifBlank {
                    node.contentDescription?.toString()?.trim().orEmpty()
                }
                if (label.isNotBlank() && node.isVisibleToUser) {
                    node.getBoundsInScreen(bounds)
                    if (bounds.width() > 0 && bounds.height() > 0) {
                        found += Found(
                            text = label.take(MAX_CANDIDATE_CHARS),
                            top = bounds.top,
                            left = bounds.left
                        )
                    }
                }

                if (depth < MAX_DEPTH) {
                    // Empilés à l'envers pour garder l'ordre des enfants.
                    for (i in node.childCount - 1 downTo 0) {
                        node.getChild(i)?.let { stack.addLast(it to depth + 1) }
                    }
                }
            }
        }
        // Déduplication des seuls doublons consécutifs (même texte
        // exposé par un parent et son enfant) : un texte répété à
        // deux endroits de l'écran reste copiable aux deux endroits.
        val candidates = found
            .sortedWith(compareBy({ it.top }, { it.left }))
            .map { it.text }
            .fold(mutableListOf<String>()) { acc, text ->
                if (acc.lastOrNull() != text) acc += text
                acc
            }
            .take(MAX_CANDIDATES)
        return ScreenTextCapture(
            packageName = rootPackage,
            selection = selection,
            candidates = candidates,
            capturedAtMs = System.currentTimeMillis()
        )
    }
}
