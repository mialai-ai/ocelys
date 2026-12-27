package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lot B : défauts préservés et lectures tolérantes des nouvelles
 * options (#39 visibilité zone par zone, #41 aperçu discret,
 * #43 clics du panneau Applications, #27 anti-marquage des
 * surfaces fixes, #30 température en gros). Une sauvegarde
 * ancienne, sans ces champs, doit relire exactement les
 * comportements d'avant.
 */
class LotBOptionsTest {

    // ---- #39 / #41 : gestes ----

    @Test
    fun `zone sans surcharge suit le global`() {
        val zone = GestureZone(GestureEdge.LEFT, 1)
        assertNull(zone.showOverride)
        assertFalse(EdgeGestureSettings(showZones = false).zoneVisible(zone))
        assertTrue(EdgeGestureSettings(showZones = true).zoneVisible(zone))
    }

    @Test
    fun `exceptions de visibilite par zone`() {
        val forced = GestureZone(GestureEdge.LEFT, 1, showOverride = true)
        val hidden = GestureZone(GestureEdge.RIGHT, 2, showOverride = false)
        assertTrue(
            EdgeGestureSettings(showZones = false).zoneVisible(forced)
        )
        assertFalse(
            EdgeGestureSettings(showZones = true).zoneVisible(hidden)
        )
    }

    @Test
    fun `gestes aller retour json et sauvegarde ancienne`() {
        val settings = EdgeGestureSettings(
            showZones = true,
            previewDiscreet = true,
            zones = EdgeGestureSettings().zones.map { zone ->
                if (zone.key == "LEFT_1") {
                    zone.copy(showOverride = false)
                } else {
                    zone
                }
            }
        )
        val reread = EdgeGestureSettings.fromJson(settings.toJson())
        assertTrue(reread.previewDiscreet)
        assertFalse(reread.zoneVisible(reread.zone(GestureEdge.LEFT, 1)))
        assertTrue(reread.zoneVisible(reread.zone(GestureEdge.RIGHT, 1)))

        val legacy = EdgeGestureSettings.fromJson(JSONObject())
        assertFalse(legacy.previewDiscreet)
        assertNull(legacy.zone(GestureEdge.LEFT, 1).showOverride)
    }

    // ---- #43 : panneau Applications ----

    @Test
    fun `clics applications defauts et aller retour`() {
        val defaults = ToolsSettings()
        assertEquals(
            AppDrawerLaunchMode.Fullscreen,
            defaults.appDrawerPrimaryLaunch
        )
        assertEquals(
            AppDrawerLaunchMode.Floating,
            defaults.appDrawerSecondaryLaunch
        )

        val swapped = defaults.copy(
            appDrawerPrimaryLaunch = AppDrawerLaunchMode.Floating,
            appDrawerSecondaryLaunch = AppDrawerLaunchMode.Fullscreen
        )
        val reread = ToolsSettings.fromJson(swapped.toJson())
        assertEquals(
            AppDrawerLaunchMode.Floating, reread.appDrawerPrimaryLaunch
        )
        assertEquals(
            AppDrawerLaunchMode.Fullscreen,
            reread.appDrawerSecondaryLaunch
        )
    }

    @Test
    fun `clics applications valeur inconnue retombe sur le defaut`() {
        val reread = ToolsSettings.fromJson(
            JSONObject(
                """{"appDrawerPrimaryLaunch":"Nimporte",""" +
                    """"appDrawerSecondaryLaunch":"Aussi"}"""
            )
        )
        assertEquals(
            AppDrawerLaunchMode.Fullscreen,
            reread.appDrawerPrimaryLaunch
        )
        assertEquals(
            AppDrawerLaunchMode.Floating,
            reread.appDrawerSecondaryLaunch
        )
    }

    // ---- #27 / #30 : compléments île ----

    @Test
    fun `anti marquage surfaces suit le global desactive par defaut`() {
        val defaults = OcelysIslandExtras()
        assertFalse(defaults.burnInEnabled)
        assertTrue(defaults.burnInElements)
        assertTrue(defaults.burnInStatsStrip)
        assertFalse(defaults.batteryTempBig)
        assertFalse(BurnInSurfaceConfig.forElements(defaults).enabled)
        assertFalse(BurnInSurfaceConfig.forStatsStrip(defaults).enabled)

        val globalOn = defaults.copy(burnInEnabled = true)
        assertTrue(BurnInSurfaceConfig.forElements(globalOn).enabled)
        assertTrue(BurnInSurfaceConfig.forStatsStrip(globalOn).enabled)

        val elementsOff = globalOn.copy(burnInElements = false)
        assertFalse(BurnInSurfaceConfig.forElements(elementsOff).enabled)
        assertTrue(BurnInSurfaceConfig.forStatsStrip(elementsOff).enabled)
    }

    @Test
    fun `poignee jamais decalee vers l exterieur`() {
        for (step in 0L..40L) {
            val left = OcelysIslandRules.burnInOffsetForEdge(
                step, 2f, ElementEdge.Left
            )
            val right = OcelysIslandRules.burnInOffsetForEdge(
                step, 2f, ElementEdge.Right
            )
            assertTrue(left.first >= 0f)
            assertTrue(right.first <= 0f)
            assertTrue(kotlin.math.abs(left.second) <= 2f)
            assertTrue(kotlin.math.abs(right.second) <= 2f)
        }
        // Surface libre : cycle complet inchangé.
        assertEquals(
            OcelysIslandRules.burnInOffset(5L, 2f),
            OcelysIslandRules.burnInOffsetForEdge(5L, 2f, null)
        )
    }

    @Test
    fun `complements aller retour json et sauvegarde ancienne`() {
        val extras = OcelysIslandExtras(
            burnInEnabled = true,
            burnInElements = false,
            batteryTempBig = true
        )
        val reread = OcelysIslandExtras.fromJson(extras.toJson())
        assertTrue(reread.burnInEnabled)
        assertFalse(reread.burnInElements)
        assertTrue(reread.burnInStatsStrip)
        assertTrue(reread.batteryTempBig)

        val legacy = OcelysIslandExtras.fromJson("{}")
        assertFalse(legacy.burnInEnabled)
        assertTrue(legacy.burnInElements)
        assertTrue(legacy.burnInStatsStrip)
        assertFalse(legacy.batteryTempBig)
    }
}
