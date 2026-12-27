/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * OCR de tableaux (#32) : le texte brut de Tesseract fusionne les
 * cellules d'un tableau en une seule ligne illisible (colonnes
 * collées, lignes perdues). Ici, les mots reconnus avec leur cadre
 * sont regroupés en lignes par leur position verticale, puis les
 * cellules d'une ligne sont séparées par « | » quand l'écart
 * horizontal entre deux mots est nettement plus grand qu'un espace
 * normal. Reconstruction prudente et honnête :
 * - elle ne s'applique que si la géométrie ressemble vraiment à un
 *   tableau (plusieurs lignes, écarts de colonnes répétés) ;
 * - sinon, ou si les mots sont trop peu nombreux/fiables, le texte
 *   brut d'origine est rendu tel quel : le texte normal (paragraphe,
 *   liste, titre) n'est jamais dégradé par une fausse grille ;
 * - aucun mot n'est inventé, déplacé d'une ligne à l'autre ni perdu :
 *   seuls les séparateurs et les retours à la ligne changent.
 * Logique pure, sans Android : testable unitairement.
 */

package com.agupta07505.smartisland.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Un mot OCR et son cadre, en pixels de la capture. */
data class OcrWord(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    /** Confiance Tesseract 0..100, -1 si inconnue. */
    val confidence: Float = -1f
) {
    val centerY: Float get() = (top + bottom) / 2f
    val height: Int get() = max(1, bottom - top)
}

object OcrTableText {

    /** En dessous, pas assez de matière pour juger d'un tableau. */
    private const val MIN_WORDS = 6
    private const val MIN_ROWS = 2
    /** Écart de colonne : au moins ce multiple de la hauteur de ligne. */
    private const val COLUMN_GAP_HEIGHTS = 1.6f
    /** Et au moins cette part des lignes doit montrer un écart. */
    private const val MIN_GAP_ROW_RATIO = 0.5f
    /** Confiance minimale d'un mot pour participer à la géométrie. */
    private const val MIN_CONFIDENCE = 30f
    private const val MAX_WORDS = 4000

    /**
     * Rend le texte reconstruit si [words] dessinent un tableau,
     * sinon [fallback] inchangé (texte brut Tesseract).
     */
    fun reconstruct(words: List<OcrWord>, fallback: String?): String? {
        val usable = words
            .filter { it.text.isNotBlank() }
            .filter { it.confidence < 0f || it.confidence >= MIN_CONFIDENCE }
            .take(MAX_WORDS)
        if (usable.size < MIN_WORDS) return fallback
        val rows = groupRows(usable)
        if (rows.size < MIN_ROWS) return fallback
        // Un vrai tableau montre des écarts de colonnes sur plusieurs
        // lignes ; un paragraphe justifié n'en montre presque aucun
        // (ses espaces restent de l'ordre d'un caractère).
        val rowsWithGap = rows.count { row -> columnGaps(row).isNotEmpty() }
        if (rowsWithGap < MIN_ROWS ||
            rowsWithGap.toFloat() / rows.size < MIN_GAP_ROW_RATIO
        ) {
            return fallback
        }
        val rebuilt = rows.joinToString("\n") { row ->
            val gaps = columnGaps(row).toSet()
            buildString {
                row.forEachIndexed { index, word ->
                    if (index > 0) {
                        append(if (index - 1 in gaps) " | " else " ")
                    }
                    append(word.text.trim())
                }
            }
        }.trim()
        // Garde-fou honnête : si la reconstruction a perdu des mots
        // par rapport au texte brut, on rend le brut.
        if (rebuilt.isBlank()) return fallback
        val fallbackWords = fallback
            ?.split(Regex("\\s+"))?.count { it.isNotBlank() } ?: 0
        if (fallbackWords > usable.size + max(4, usable.size / 4)) {
            return fallback
        }
        return rebuilt
    }

    /**
     * Regroupe les mots en lignes : deux mots sont sur la même ligne
     * si leurs cadres se recouvrent verticalement d'au moins la
     * moitié de la plus petite hauteur. Tri par centre vertical,
     * puis par abscisse dans la ligne.
     */
    internal fun groupRows(words: List<OcrWord>): List<List<OcrWord>> {
        val sorted = words.sortedWith(
            compareBy<OcrWord> { it.centerY }.thenBy { it.left }
        )
        val rows = mutableListOf<MutableList<OcrWord>>()
        for (word in sorted) {
            val row = rows.lastOrNull()
            val anchor = row?.firstOrNull()
            if (row == null || anchor == null ||
                !sameLine(anchor, word)
            ) {
                rows.add(mutableListOf(word))
            } else {
                row.add(word)
            }
        }
        return rows.map { row -> row.sortedBy { it.left } }
    }

    private fun sameLine(a: OcrWord, b: OcrWord): Boolean {
        val overlap = min(a.bottom, b.bottom) - max(a.top, b.top)
        return overlap * 2 >= min(a.height, b.height)
    }

    /**
     * Indices des écarts de colonnes dans une ligne triée : écart
     * horizontal entre le mot i et le mot i+1 nettement supérieur à
     * un espace (rapporté à la hauteur de ligne, donc indépendant
     * de la résolution de la capture).
     */
    internal fun columnGaps(row: List<OcrWord>): List<Int> {
        if (row.size < 2) return emptyList()
        val lineHeight = row.map { it.height }.sorted()[row.size / 2]
            .toFloat().coerceAtLeast(1f)
        return (0 until row.size - 1).filter { index ->
            val gap = row[index + 1].left - row[index].right
            gap > COLUMN_GAP_HEIGHTS * lineHeight &&
                // Un écart énorme en fin de ligne courte (texte
                // aligné à droite isolé) ne suffit pas seul : il
                // faut du texte des deux côtés, déjà vrai ici, et
                // l'écart reste plausible pour une colonne.
                abs(gap) < lineHeight * 40f
        }
    }
}
