/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Lecture du texte de l'écran pour « Copier le texte de l'écran »
 * (1.3.0), sans autorisation en plus : seuls les nœuds
 * d'accessibilité déjà accessibles au service
 * (canRetrieveWindowContent, actif depuis le clone pour l'île) sont
 * lus, et seulement au moment où Miai déclenche l'action. Aucune
 * image ici : les épingles capture d'écran vivent dans
 * ScreenshotPinCapture.kt, avec leur consentement propre.
 * Conséquence franche, dite dans l'app : les images, vidéos et
 * textes dessinés sans nœud (certains jeux, canvas) ne sont pas
 * copiables ainsi.
 *
 * Garde-fous : champs mot de passe jamais lus (sous-arbre entier
 * sauté), parcours borné (nœuds, profondeur, candidats, longueur),
 * fenêtre d'application seulement (jamais nos overlays : île,
 * panneaux, éléments). BUG-027 : les réglages d'Ocelys sont une
 * fenêtre d'application comme les autres, donc copiables ; avant,
 * notre propre paquet était exclu en bloc et le panneau restait
 * vide dans les paramètres.
 * rien n'est conservé sur disque : la lecture reste en mémoire et
 * est effacée à la fermeture du panneau.
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/** Résultat d'une lecture, en mémoire seulement jusqu'au choix de l'épingle. */
data class ScreenTextCapture(
    val packageName: String = "",
    /** Texte sélectionné dans l'app, si une sélection existe. */
    val selection: String? = null,
    /** Éléments de texte visibles, dans l'ordre de lecture. */
    val candidates: List<String> = emptyList(),
    val capturedAtMs: Long = 0L
) {
    /** Tout copier : plafond borné comme le reste. */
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

    private const val MAX_NODES = 900
    private const val MAX_DEPTH = 40
    private const val MAX_CANDIDATES = 80
    private const val MAX_CANDIDATE_CHARS = 2_000

    private data class Found(val text: String, val top: Int, val left: Int)

    /**
     * Lit la fenêtre active. À appeler avant d'ouvrir un panneau Ocelys,
     * sinon la fenêtre active devient la nôtre. Retourne une capture
     * vide (jamais d'exception) si rien n'est lisible.
     */
    fun capture(service: AccessibilityService): ScreenTextCapture {
        // Fenêtre d'application au premier plan (réglages Ocelys
        // compris, BUG-027), jamais un overlay : île, panneau ou
        // élément Ocelys ne doit pas être lu à la place de l'écran.
        val root = runCatching {
            service.windows.orEmpty()
                .firstOrNull {
                    it.type == AccessibilityWindowInfo.TYPE_APPLICATION
                }
                ?.root
        }.getOrNull() ?: runCatching { service.rootInActiveWindow }
            .getOrNull()?.takeIf {
                // Repli seulement si ce n'est pas notre propre
                // fenêtre (overlay) : sinon capture vide honnête.
                it.packageName?.toString() != service.packageName
            }
            ?: return ScreenTextCapture(
                capturedAtMs = System.currentTimeMillis()
            )
        val rootPackage = root.packageName?.toString().orEmpty()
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
                // Mot de passe : nœud et sous-arbre jamais lus.
                if (node.isPassword) return@runCatching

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
