/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Traduction d'écran légère (1.4.0), contrainte de Miai : app
 * légère, aucun réseau, aucune autorisation nouvelle.
 *
 * Enquête moteurs (2026-12-18) : aucun moteur neuronal local léger
 * et honnête n'existe sous ces contraintes. ML Kit Translate est
 * propriétaire et télécharge ses modèles (réseau) ; Bergamot /
 * Firefox Translations (MPL-2.0) exige un moteur natif et des
 * modèles de plusieurs dizaines de Mo par paire de langues ;
 * Argos/OpenNMT pèse ~100 Mo par modèle ; le TranslationManager
 * d'Android 14+ est absent d'Android 13 et dépend du constructeur ;
 * Apertium (GPL, règles) demanderait ses paquets de données et une
 * intégration lourde pour une qualité limitée. Détail dans
 * docs/PRINCIPES.md.
 *
 * Variante livrée, nommée honnêtement dans l'app : traduction
 * assistée locale par dictionnaire embarqué anglais <-> français
 * (mots et expressions courantes, vocabulaire d'interface), plus,
 * sur appui explicite seulement, l'ouverture du texte dans une app
 * de traduction déjà installée (intent système, Ocelys n'envoie
 * rien elle-même et n'a aucun réseau).
 *
 * Fluidité / sécurité / batterie (règle permanente de Miai) :
 * dictionnaire analysé une seule fois, paresseusement, à la
 * première ouverture du panneau ; traduction bornée (caractères,
 * mots) en mémoire seulement, rien sur disque, aucun polling,
 * aucun capteur, aucun travail écran éteint.
 */

package com.agupta07505.smartisland.model

import java.text.Normalizer

/** Sens de la traduction assistée. */
enum class TranslateDirection { EnToFr, FrToEn }

/** Résultat borné, avec la couverture du dictionnaire. */
data class AssistedTranslation(
    val text: String,
    val knownWords: Int,
    val totalWords: Int
) {
    val coveragePercent: Int
        get() = if (totalWords == 0) 100 else knownWords * 100 / totalWords
}

object ScreenTranslator {

    /** Plafonds : le panneau ne traduit jamais plus que la lecture. */
    const val MAX_CHARS = 20_000
    const val MAX_WORDS = 2_000

    private val WORD = Regex("""[A-Za-zÀ-ÖØ-öø-ÿ']+""")

    /** Dictionnaire anglais -> français, analysé une seule fois. */
    private val enToFr: Map<String, String> by lazy {
        ScreenTranslateDictionary.DATA.lineSequence()
            .mapNotNull { line ->
                val sep = line.indexOf('|')
                if (sep <= 0) null else
                    line.substring(0, sep).trim() to line.substring(sep + 1).trim()
            }
            .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
            .toMap()
    }

    /** Inverse français -> anglais ; la première forme gagne. */
    private val frToEn: Map<String, String> by lazy {
        val out = LinkedHashMap<String, String>()
        for ((en, fr) in enToFr) {
            out.putIfAbsent(normalize(fr), en)
        }
        out
    }

    enum class Detected { French, English, Unknown }

    private val FRENCH_WORDS = setOf(
        "le", "la", "les", "des", "une", "un", "et", "est", "dans",
        "pour", "avec", "vous", "tu", "je", "ne", "pas", "sur",
        "qui", "que", "aux", "du", "de", "en", "au", "ce", "cette",
        "votre", "vos", "mon", "ma", "mes", "être", "avoir", "faire",
        "puis", "rien", "tout", "tous", "plus", "si", "se", "il",
        "elle", "nous", "ils", "mais", "ou", "comme", "chez", "sans"
    )
    private val ENGLISH_WORDS = setOf(
        "the", "a", "an", "and", "is", "in", "for", "with", "you",
        "your", "to", "of", "on", "this", "that", "it", "are", "be",
        "not", "no", "yes", "please", "tap", "click", "open", "close",
        "search", "settings", "back", "next", "done", "cancel", "save"
    )

    /**
     * BUG-056 : détection prudente. Un texte déjà en français ne
     * doit jamais être « traduit » en franglais, et inversement.
     * Mots-outils + accents ; en cas de doute, Unknown et le sens
     * choisi par l'utilisateur s'applique.
     */
    fun detect(text: String): Detected {
        val words = WORD.findAll(text.take(MAX_CHARS))
            .take(400).map { normalize(it.value) }.toList()
        if (words.isEmpty()) return Detected.Unknown
        var french = words.count { it in FRENCH_WORDS }
        var english = words.count { it in ENGLISH_WORDS }
        // Accents français : indice fort, borné.
        french += text.count { it in "àâäéèêëîïôöùûüç" }.coerceAtMost(6)
        return when {
            french >= 2 && french > english * 2 -> Detected.French
            english >= 2 && english > french * 2 -> Detected.English
            french >= 3 && english == 0 -> Detected.French
            english >= 3 && french == 0 -> Detected.English
            else -> Detected.Unknown
        }
    }

    /** Nombre d'entrées du dictionnaire, pour l'écran de réglages. */
    fun dictionarySize(): Int = enToFr.size

    private fun normalize(word: String): String =
        Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .replace('’', '\'')

    /**
     * Traduit mot à mot et expression par expression (3 mots max),
     * ponctuation et casse de début conservées, mots inconnus laissés
     * tels quels. Aucun réseau, aucun disque, borné partout.
     */
    fun translate(text: String, direction: TranslateDirection): AssistedTranslation {
        val source = text.take(MAX_CHARS)
        // BUG-056 : déjà dans la langue d'arrivée = inchangé.
        val detected = detect(source)
        if ((direction == TranslateDirection.EnToFr &&
                detected == Detected.French) ||
            (direction == TranslateDirection.FrToEn &&
                detected == Detected.English)
        ) {
            val total = WORD.findAll(source).take(MAX_WORDS).count()
            return AssistedTranslation(source, total, total)
        }
        val dict = if (direction == TranslateDirection.EnToFr) enToFr else frToEn
        val matches = WORD.findAll(source).take(MAX_WORDS).toList()
        if (matches.isEmpty()) return AssistedTranslation(source, 0, 0)
        val out = StringBuilder(source.length)
        var cursor = 0
        var known = 0
        var i = 0
        while (i < matches.size) {
            val match = matches[i]
            out.append(source, cursor, match.range.first)
            // Expression la plus longue d'abord (3, puis 2 mots), si les
            // mots se suivent avec de simples espaces.
            var consumed = 1
            var replacement: String? = null
            for (span in 3 downTo 2) {
                if (i + span > matches.size) continue
                val parts = (0 until span).map { matches[i + it] }
                val joined = parts.joinToString(" ") { it.value }
                val contiguous = (1 until span).all { k ->
                    source.substring(parts[k - 1].range.last + 1, parts[k].range.first)
                        .isBlank()
                }
                if (!contiguous) continue
                replacement = dict[normalize(joined)]
                if (replacement != null) {
                    consumed = span
                    break
                }
            }
            if (replacement == null) {
                replacement = dict[normalize(match.value)]
            }
            if (replacement != null) {
                known += consumed
                out.append(matchCase(match.value, replacement))
            } else {
                out.append(match.value)
            }
            cursor = matches[i + consumed - 1].range.last + 1
            i += consumed
        }
        out.append(source, cursor, source.length)
        return AssistedTranslation(out.toString(), known, matches.size)
    }

    private fun matchCase(original: String, replacement: String): String = when {
        original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } ->
            replacement.uppercase()
        original.firstOrNull()?.isUpperCase() == true ->
            replacement.replaceFirstChar { it.uppercaseChar() }
        else -> replacement
    }
}
