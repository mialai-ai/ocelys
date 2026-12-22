package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BUG-020 (consommation batterie élevée), coupure 14 : les entrées
 * de la couche de coque sont quantifiées sous le seuil visible et
 * exactement au repos, pour qu'un micro-reste de ressort
 * n'invalide plus la couche à chaque vsync.
 */
class ShellLayerQuantizeTest {

    @Test
    fun `dp quantifie au centieme`() {
        assertEquals(112.35f, ShellLayerQuantize.dp(112.3456f), 0.0001f)
        assertEquals(112.34f, ShellLayerQuantize.dp(112.3444f), 0.0001f)
        assertEquals(-3.21f, ShellLayerQuantize.dp(-3.214f), 0.0001f)
    }

    @Test
    fun `fraction repos exact et pas au millieme`() {
        assertEquals(0f, ShellLayerQuantize.fraction(0.0004f), 0f)
        assertEquals(0f, ShellLayerQuantize.fraction(-0.2f), 0f)
        assertEquals(1f, ShellLayerQuantize.fraction(0.9996f), 0f)
        assertEquals(1f, ShellLayerQuantize.fraction(1.2f), 0f)
        assertEquals(0.437f, ShellLayerQuantize.fraction(0.4372f), 0.0001f)
    }

    @Test
    fun `echelle repos exact a un`() {
        assertEquals(1f, ShellLayerQuantize.scale(1.0004f), 0f)
        assertEquals(1f, ShellLayerQuantize.scale(0.9996f), 0f)
        assertEquals(1.07f, ShellLayerQuantize.scale(1.0702f), 0.0001f)
    }

    @Test
    fun `px geste repos exact a zero`() {
        assertEquals(0f, ShellLayerQuantize.px(0.02f), 0f)
        assertEquals(0f, ShellLayerQuantize.px(-0.02f), 0f)
        assertEquals(12.35f, ShellLayerQuantize.px(12.36f), 0.0001f)
    }

    @Test
    fun `fusion inactive au repos seulement`() {
        assertFalse(ShellLayerQuantize.mergeActive(0f))
        assertFalse(ShellLayerQuantize.mergeActive(0.0004f))
        assertTrue(ShellLayerQuantize.mergeActive(0.01f))
        assertTrue(ShellLayerQuantize.mergeActive(1f))
    }

    @Test
    fun `fusion au repos exact aux deux bouts`() {
        assertTrue(ShellLayerQuantize.mergeAtRest(0f))
        assertTrue(ShellLayerQuantize.mergeAtRest(0.0004f))
        assertTrue(ShellLayerQuantize.mergeAtRest(1f))
        assertTrue(ShellLayerQuantize.mergeAtRest(0.9996f))
        assertFalse(ShellLayerQuantize.mergeAtRest(0.5f))
        assertFalse(ShellLayerQuantize.mergeAtRest(0.01f))
        assertFalse(ShellLayerQuantize.mergeAtRest(0.99f))
    }
}
