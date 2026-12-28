/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureMemoSearchTest {

    @Test
    fun `recherche insensible casse et accents`() {
        assertTrue(
            GestureMemoSearch.matches(
                "ELEMENTS glisse",
                "Éléments flottants", "Glissé vers le haut", "Ouvrir le panneau"
            )
        )
        assertTrue(
            GestureMemoSearch.matches(
                "coeur", "Gestes composés", "Cœur", "Vibration"
            )
        )
    }

    @Test
    fun `mots combines en et sur famille geste et action`() {
        assertTrue(
            GestureMemoSearch.matches(
                "bord retour",
                "Zones de bord", "Glissé long", "Retour"
            )
        )
        assertFalse(
            GestureMemoSearch.matches(
                "bord vibration",
                "Zones de bord", "Glissé long", "Retour"
            )
        )
    }

    @Test
    fun `recherche vide affiche tout`() {
        assertTrue(GestureMemoSearch.matches("", "Zones de bord"))
        assertTrue(GestureMemoSearch.matches("   ", "Zones de bord"))
    }
}
