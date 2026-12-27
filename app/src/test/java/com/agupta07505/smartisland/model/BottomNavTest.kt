package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue #52 : choix des onglets de la barre du bas. Ces tests
 * verrouillent les garde-fous qui empêchent de casser la
 * navigation ou de perdre les réglages : barre historique tant
 * que rien n'est personnalisé, deux à cinq onglets, Accueil ou
 * Paramètres toujours présent, ordre du catalogue.
 */
class BottomNavTest {

    private val catalog = listOf(
        BottomNav.TAB_STUDIO,
        BottomNav.TAB_POSITION,
        BottomNav.TAB_DEMO,
        BottomNav.TAB_SETTINGS,
        BottomNav.detailId("Island"),
        BottomNav.detailId("EdgeGestures"),
        BottomNav.detailId("Elements"),
        BottomNav.detailId("Tools")
    )

    @Test
    fun `barre historique sans personnalisation`() {
        assertEquals(
            listOf(BottomNav.TAB_STUDIO, BottomNav.TAB_SETTINGS),
            BottomNav.sanitize("", catalog, showDemoSection = false)
        )
        assertEquals(
            listOf(
                BottomNav.TAB_STUDIO, BottomNav.TAB_DEMO,
                BottomNav.TAB_SETTINGS
            ),
            BottomNav.sanitize(null, catalog, showDemoSection = true)
        )
        assertFalse(BottomNav.isCustomized(""))
        assertFalse(BottomNav.isCustomized(null))
        assertTrue(BottomNav.isCustomized(BottomNav.TAB_STUDIO))
    }

    @Test
    fun `inconnus ecartes et ordre du catalogue`() {
        assertEquals(
            listOf(
                BottomNav.TAB_STUDIO,
                BottomNav.TAB_SETTINGS,
                BottomNav.detailId("Elements")
            ),
            BottomNav.sanitize(
                "detail:Elements,tab:Inconnu,tab:Settings,tab:Studio",
                catalog,
                showDemoSection = false
            )
        )
    }

    @Test
    fun `plafond de cinq onglets a la lecture`() {
        val stored = catalog.joinToString(",")
        assertEquals(
            catalog.take(BottomNav.MAX_ITEMS),
            BottomNav.sanitize(stored, catalog, showDemoSection = false)
        )
    }

    @Test
    fun `trop court ou sans ancre retombe sur la barre historique`() {
        val legacy = BottomNav.legacyItems(showDemoSection = false)
        assertEquals(
            legacy,
            BottomNav.sanitize(
                BottomNav.TAB_STUDIO, catalog, showDemoSection = false
            )
        )
        assertEquals(
            legacy,
            BottomNav.sanitize(
                "tab:Position,detail:Island,detail:Tools",
                catalog,
                showDemoSection = false
            )
        )
        assertEquals(
            legacy,
            BottomNav.sanitize(
                "nimporte,quoi", catalog, showDemoSection = false
            )
        )
    }

    @Test
    fun `cocher ajoute dans l ordre du catalogue`() {
        val current = listOf(BottomNav.TAB_STUDIO, BottomNav.TAB_SETTINGS)
        assertEquals(
            listOf(
                BottomNav.TAB_STUDIO,
                BottomNav.TAB_SETTINGS,
                BottomNav.detailId("Island")
            ),
            BottomNav.toggle(current, BottomNav.detailId("Island"), catalog)
        )
        assertNull(
            BottomNav.refusalFor(
                current, BottomNav.detailId("Island"), catalog
            )
        )
    }

    @Test
    fun `refus expliques sans rien changer`() {
        val full = catalog.take(BottomNav.MAX_ITEMS)
        assertNull(
            BottomNav.toggle(full, BottomNav.detailId("Tools"), catalog)
        )
        assertEquals(
            BottomNav.Refusal.TooMany,
            BottomNav.refusalFor(full, BottomNav.detailId("Tools"), catalog)
        )

        val two = listOf(BottomNav.TAB_STUDIO, BottomNav.TAB_SETTINGS)
        assertNull(BottomNav.toggle(two, BottomNav.TAB_STUDIO, catalog))
        assertEquals(
            BottomNav.Refusal.TooFew,
            BottomNav.refusalFor(two, BottomNav.TAB_STUDIO, catalog)
        )

        val oneAnchor = listOf(
            BottomNav.TAB_SETTINGS,
            BottomNav.detailId("Island"),
            BottomNav.detailId("Tools")
        )
        assertNull(
            BottomNav.toggle(oneAnchor, BottomNav.TAB_SETTINGS, catalog)
        )
        assertEquals(
            BottomNav.Refusal.LastAnchor,
            BottomNav.refusalFor(oneAnchor, BottomNav.TAB_SETTINGS, catalog)
        )

        assertNull(BottomNav.toggle(two, "tab:Inconnu", catalog))
        assertEquals(
            BottomNav.Refusal.Unknown,
            BottomNav.refusalFor(two, "tab:Inconnu", catalog)
        )
    }

    @Test
    fun `decocher une ancre reste possible si l autre demeure`() {
        val current = listOf(
            BottomNav.TAB_STUDIO,
            BottomNav.TAB_SETTINGS,
            BottomNav.detailId("Island")
        )
        assertEquals(
            listOf(BottomNav.TAB_SETTINGS, BottomNav.detailId("Island")),
            BottomNav.toggle(current, BottomNav.TAB_STUDIO, catalog)
        )
    }
}
