/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.search

import java.text.Normalizer
import java.util.Collections
import java.util.WeakHashMap

data class SearchableSetting(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val keywords: List<String> = emptyList(),
    val screen: String = "",
    val searchPriority: Int = 0
)

/**
 * Matching for the settings search box, with no Android classes
 */
object SettingsSearch {
    const val MAX_RESULTS = 25

    private val combiningMarks = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /** Lower-cases, strips accents and turns every run of punctuation into 1 space. */
    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return decomposed
            .replace(combiningMarks, "")
            .lowercase()
            .replace(separators, " ")
            .trim()
    }

    fun tokens(query: String): List<String> =
        normalize(query).split(' ').filter { it.isNotEmpty() }

    // Prepared (normalised) forms, computed once per index list instead of
    // on every keystroke (refonte.7 scroll/typing fluidity).
    private class Prepared(
        val title: String,
        val titleWords: List<String>,
        val titleCompact: String,
        val keywordTexts: List<String>,
        val keywordCompact: List<String>,
        val rest: String,
        val restCompact: String
    )

    private val preparedCache: MutableMap<List<SearchableSetting>, List<Prepared>> =
        Collections.synchronizedMap(WeakHashMap())

    private fun prepared(items: List<SearchableSetting>): List<Prepared> =
        preparedCache.getOrPut(items) {
            items.map { item ->
                val title = normalize(item.title)
                val keywordTexts = item.keywords.map { normalize(it) }
                val rest = normalize(item.subtitle + " " + item.screen)
                Prepared(
                    title = title,
                    titleWords = title.split(' ').filter { it.isNotEmpty() },
                    titleCompact = title.replace(" ", ""),
                    keywordTexts = keywordTexts,
                    keywordCompact = keywordTexts.map { it.replace(" ", "") },
                    rest = rest,
                    restCompact = rest.replace(" ", "")
                )
            }
        }

    /** Matching rows for [query], best first. A blank query matches nothing. */
    fun search(items: List<SearchableSetting>, query: String): List<SearchableSetting> {
        val words = tokens(query)
        if (words.isEmpty()) return emptyList()
        val prepared = prepared(items)
        return items
            .mapIndexedNotNull { index, item ->
                val score = score(prepared[index], words)
                if (score > 0) Triple(item, score, index) else null
            }
            .sortedWith(
                compareByDescending<Triple<SearchableSetting, Int, Int>> { it.second }
                    .thenByDescending { it.first.searchPriority }
                    .thenBy { it.third }
            )
            .take(MAX_RESULTS)
            .map { it.first }
    }

    /** Total score of [item] for [words], or 0 when any word finds no match at all. */
    internal fun score(item: SearchableSetting, words: List<String>): Int =
        score(prepared(listOf(item)).first(), words)

    private fun score(prepared: Prepared, words: List<String>): Int {
        val title = prepared.title
        val titleWords = prepared.titleWords
        // The compact forms (no separators) let "wifi" find "Wi-Fi"
        val titleCompact = prepared.titleCompact
        val keywordTexts = prepared.keywordTexts
        val keywordCompact = prepared.keywordCompact
        val rest = prepared.rest
        val restCompact = prepared.restCompact

        var total = 0
        for (word in words) {
            val best = when {
                title.startsWith(word) -> 100
                titleWords.any { it.startsWith(word) } -> 80
                title.contains(word) -> 60
                titleCompact.contains(word) -> 55
                keywordTexts.any { it.startsWith(word) } || keywordCompact.any { it.startsWith(word) } -> 50
                keywordTexts.any { it.contains(word) } || keywordCompact.any { it.contains(word) } -> 40
                rest.contains(word) || restCompact.contains(word) -> 20
                else -> 0
            }
            if (best == 0) return 0
            total += best
        }
        return total
    }
}
