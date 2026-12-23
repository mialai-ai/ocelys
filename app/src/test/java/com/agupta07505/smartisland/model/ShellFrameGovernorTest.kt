package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BUG-020 (consommation batterie élevée), 1.11.56 : coupe-circuit
 * de coque. Boucle prouvée ~60 dessins/s à entrées constantes ;
 * le gouverneur la rend inoffensive sans jamais geler une
 * animation légitime (signature qui bouge, hors repos, ou taux
 * du visualiseur ~18 img/s sous le seuil).
 */
class ShellFrameGovernorTest {

    private val signature = ShellRestSignature.of(
        300f, 90f, 12f, 0f, 1f, 1f, 1f
    )

    private fun feed(
        logic: ShellFrameGovernorLogic,
        framesPerSec: Int,
        seconds: Int,
        eligible: Boolean = true,
        sig: ShellRestSignature = signature
    ): ShellGovernorTrip? {
        var trip: ShellGovernorTrip? = null
        val stepMs = 1000L / framesPerSec
        var now = 0L
        repeat(framesPerSec * seconds) {
            logic.onFrame(now, eligible, sig)?.let { trip = it }
            now += stepMs
        }
        return trip
    }

    @Test
    fun `boucle 60 par seconde a entrees constantes declenche`() {
        val trip = feed(ShellFrameGovernorLogic(), 60, 5)
        assertNotNull(trip)
        assertTrue(trip!!.ratePerSec > 38f)
        assertEquals(signature, trip.signature)
    }

    @Test
    fun `visualiseur 18 par seconde ne declenche jamais`() {
        assertNull(feed(ShellFrameGovernorLogic(), 18, 10))
    }

    @Test
    fun `texte defilant 30 par seconde sous le seuil`() {
        assertNull(feed(ShellFrameGovernorLogic(), 30, 10))
    }

    @Test
    fun `signature qui bouge reinitialise la fenetre`() {
        val logic = ShellFrameGovernorLogic()
        var trip: ShellGovernorTrip? = null
        var now = 0L
        // Transition : la largeur change à chaque cadre, 60/s.
        repeat(60 * 6) { i ->
            val sig = ShellRestSignature.of(
                300f + i, 90f, 12f, 0f, 1f, 1f, 1f
            )
            logic.onFrame(now, true, sig)?.let { trip = it }
            now += 16L
        }
        assertNull(trip)
    }

    @Test
    fun `hors repos jamais compte`() {
        assertNull(feed(ShellFrameGovernorLogic(), 60, 6, eligible = false))
    }

    @Test
    fun `rafale courte sous la fenetre ne declenche pas`() {
        // 60/s pendant 2 s seulement : fenêtre de 3 s non atteinte.
        assertNull(feed(ShellFrameGovernorLogic(), 60, 2))
    }

    @Test
    fun `repos strict exige tout a zero et opaque`() {
        fun rest(
            expanded: Boolean = false,
            alpha: Float = 1f,
            pull: Float = 0f,
            mergeAtRest: Boolean = true,
            holdGlow: Float = 0f
        ) = ShellFrameGovernorRules.atRest(
            expanded, false, false, alpha, 1f, 1f, pull,
            mergeAtRest, holdGlow, 0f, 0f, 0f, 0f, 0f
        )
        assertTrue(rest())
        assertFalse(rest(expanded = true))
        assertFalse(rest(alpha = 0.5f))
        assertFalse(rest(pull = 0.2f))
        assertFalse(rest(mergeAtRest = false))
        assertFalse(rest(holdGlow = 0.5f))
    }

    @Test
    fun `identite de couche`() {
        assertTrue(
            ShellFrameGovernorRules.isIdentity(0f, 0f, 1f, 1f, 1f)
        )
        assertFalse(
            ShellFrameGovernorRules.isIdentity(12f, 0f, 1f, 1f, 1f)
        )
        assertFalse(
            ShellFrameGovernorRules.isIdentity(0f, 0f, 1.05f, 1f, 1f)
        )
        assertFalse(
            ShellFrameGovernorRules.isIdentity(0f, 0f, 1f, 1f, 0.9f)
        )
    }

    @Test
    fun `degel sur evenement reel ou expiration`() {
        assertTrue(
            ShellFrameGovernorRules.shouldUnfreeze(1_000L, 0L, true)
        )
        assertFalse(
            ShellFrameGovernorRules.shouldUnfreeze(1_000L, 0L, false)
        )
        assertTrue(
            ShellFrameGovernorRules.shouldUnfreeze(
                ShellFrameGovernorRules.MAX_FREEZE_MS, 0L, false
            )
        )
    }

    @Test
    fun `diff de contexte nomme le champ change`() {
        val frozen = listOf(
            "carte développée" to "non",
            "pulse" to "aucun",
            "mode actif" to "Empty"
        )
        val current = listOf(
            "carte développée" to "oui",
            "pulse" to "aucun",
            "mode actif" to "Music"
        )
        assertEquals(
            "carte développée : non → oui ; mode actif : Empty → Music",
            GovernorContextDiff.format(frozen, current)
        )
        assertEquals("", GovernorContextDiff.format(frozen, frozen))
    }

    @Test
    fun `signature quantifiee stable au sous-pixel`() {
        val a = ShellRestSignature.of(300.2f, 90.1f, 12.2f, 0f, 1f, 1f, 1f)
        val b = ShellRestSignature.of(300.4f, 90.4f, 12.4f, 0f, 1f, 1f, 1f)
        assertEquals(a, b)
    }
}
