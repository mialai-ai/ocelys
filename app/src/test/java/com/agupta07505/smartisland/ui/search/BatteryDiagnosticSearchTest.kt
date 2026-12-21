package com.agupta07505.smartisland.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryDiagnosticSearchTest {

    // Index construit sans ressources Android : les titres venant des
    // chaînes sont vides, l'entrée diagnostic a un titre français en dur.
    private val index = buildSettingsSearchIndex { "" }
    private val items = index.map { it.item }

    @Test fun entryExistsWithAnchor() {
        val entry = index.firstOrNull { it.item.id == BATTERY_DIAGNOSTIC_SEARCH_ID }
        assertEquals("Rapport diagnostic batterie", entry?.item?.title)
        assertEquals(BATTERY_DIAGNOSTIC_ROW_KEY, entry?.rowKey)
    }

    @Test fun foundByFrenchQueries() {
        for (query in listOf(
            "diagnostic batterie", "consommation", "décharge", "cpu",
            "rapport batterie", "autonomie"
        )) {
            val results = SettingsSearch.search(items, query)
            assertTrue(
                "« $query » doit trouver le diagnostic batterie",
                results.any { it.id == BATTERY_DIAGNOSTIC_SEARCH_ID }
            )
        }
    }

    @Test fun diagnosticBatterieRanksFirst() {
        val results = SettingsSearch.search(items, "diagnostic batterie")
        assertEquals(BATTERY_DIAGNOSTIC_SEARCH_ID, results.firstOrNull()?.id)
    }
}
