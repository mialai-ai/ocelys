package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Issue #42 (position de la barre de statistiques aléatoire) :
 * le bord gauche/haut est ancré en pourcentage d'écran, donc un
 * changement de largeur du texte ne déplace plus la bande, sauf
 * collage franc au bord opposé.
 */
class StatsStripPositionTest {

    @Test
    fun `bord gauche stable quand le texte change de largeur`() {
        val position = StatsStripPosition(25f, 50f)
        // Même ancrage, texte court puis long : même abscisse.
        assertEquals(270, position.leftPx(1080, 200))
        assertEquals(270, position.leftPx(1080, 420))
        assertEquals(1200, position.topPx(2400, 60))
        assertEquals(1200, position.topPx(2400, 180))
    }

    @Test
    fun `collage franc aux deux bords`() {
        assertEquals(0, StatsStripPosition(0f, 0f).leftPx(1080, 300))
        // 100 = bord droit collé, quelle que soit la largeur.
        assertEquals(780, StatsStripPosition(100f, 0f).leftPx(1080, 300))
        assertEquals(660, StatsStripPosition(100f, 0f).leftPx(1080, 420))
    }

    @Test
    fun `bande toujours entierement visible`() {
        // Ancrage à 90 % avec un texte large : borné à l'écran.
        assertEquals(660, StatsStripPosition(90f, 0f).leftPx(1080, 420))
        assertEquals(0, StatsStripPosition(50f, 0f).leftPx(1080, 2000))
    }

    @Test
    fun `pourcentage memorise inverse de lancrage`() {
        assertEquals(
            0f, StatsStripPosition.percentFor(0, 1080, 300), 0.001f
        )
        assertEquals(
            100f, StatsStripPosition.percentFor(780, 1080, 300), 0.001f
        )
        val percent = StatsStripPosition.percentFor(270, 1080, 300)
        assertEquals(25f, percent, 0.001f)
        assertEquals(
            270,
            StatsStripPosition(percent, 0f).leftPx(1080, 300)
        )
    }

    @Test
    fun `deplacement depuis les reglages pose la position globale`() {
        // Paquet null = position globale, même en mode par app.
        val settings = StatsStripSettings(perAppPosition = true)
            .withMovedPosition(null, 10f, 20f)
        assertEquals(
            StatsStripPosition(10f, 20f),
            settings.positionFor("com.exemple.app")
        )
        // Le double clic dans une app garde sa position propre.
        val perApp = settings.withMovedPosition("com.exemple.app", 80f, 90f)
        assertEquals(
            StatsStripPosition(80f, 90f),
            perApp.positionFor("com.exemple.app")
        )
        assertEquals(
            StatsStripPosition(10f, 20f),
            perApp.positionFor("com.autre.app")
        )
    }

    @Test
    fun `en bas a gauche dans les reglages malgre position autre app`() {
        // BUG-088 rouvert : En bas + À gauche, une position par
        // application existe pour une autre application, bande
        // visible en haut à droite dans les réglages d'Ocelys.
        val settings = StatsStripSettings(
            edge = StatsStripEdge.Bottom,
            alignment = StatsStripAlignment.Start,
            perAppPosition = true,
            appPositions = mapOf(
                "com.exemple.autre" to StatsStripPosition(100f, 0f)
            )
        )
        // Dans Ocelys, le paquet effectif est global (null).
        val layout = settings.layoutFor(
            packageName = null,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            bandWidthPx = 300,
            bandHeightPx = 180,
            edgeOffsetPx = 36,
            sideOffsetPx = 24
        )
        assertEquals(StatsStripAnchor.BottomStart, layout.anchor)
        assertEquals(24, layout.xPx)
        assertEquals(36, layout.yPx)
        // L'autre application garde sa position propre.
        val other = settings.layoutFor(
            packageName = "com.exemple.autre",
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            bandWidthPx = 300,
            bandHeightPx = 180,
            edgeOffsetPx = 36,
            sideOffsetPx = 24
        )
        assertEquals(StatsStripAnchor.TopStart, other.anchor)
        assertEquals(780, other.xPx)
        assertEquals(0, other.yPx)
    }
}
