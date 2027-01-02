package com.agupta07505.smartisland.model

import com.agupta07505.smartisland.util.MediaSnapshot
import com.agupta07505.smartisland.util.chooseIdleMusic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Widget Musique au repos (plaçable au milieu de la rotation) et
 * temps estimé avant charge complète, seulement si Android
 * fournit une estimation fiable.
 */
class IdleMusicChargeEstimateTest {

    @Test
    fun `musique au milieu de la rotation, ordre conserve`() {
        val kinds = IdleWidgets.parse("date,music,battery")
        assertEquals(
            listOf(IdleWidgetKind.Date, IdleWidgetKind.Music, IdleWidgetKind.Battery),
            kinds
        )
        assertEquals("date,music,battery", IdleWidgets.serialize(kinds))
        // Décocher puis recocher la remet en fin de liste, le
        // glisser du sélecteur la replace où on veut.
        assertEquals("date,battery", IdleWidgets.toggle("date,music,battery", IdleWidgetKind.Music))
        assertEquals(
            "date,battery,music",
            IdleWidgets.toggle("date,battery", IdleWidgetKind.Music)
        )
    }

    @Test
    fun `contenu musique seulement avec session reelle`() {
        assertFalse(
            WidgetIslandContent.hasContent(
                IdleWidgetKind.Music, charging = false, nextAlarmMs = 0L,
                nowMs = 0L, hasWeather = false, hasMusic = false
            )
        )
        assertTrue(
            WidgetIslandContent.hasContent(
                IdleWidgetKind.Music, charging = false, nextAlarmMs = 0L,
                nowMs = 0L, hasWeather = false, hasMusic = true
            )
        )
    }

    private fun snapshot(title: String?, playing: Boolean, inactive: Boolean = false) =
        MediaSnapshot(
            packageName = "app.exemple",
            title = title,
            artist = null,
            artwork = null,
            durationMs = null,
            positionMs = null,
            isPlaying = playing,
            isSessionInactive = inactive
        )

    @Test
    fun `session choisie lecture dabord sinon pause recente`() {
        val paused = snapshot("Pause", playing = false)
        val playing = snapshot("Lecture", playing = true)
        assertEquals(playing, chooseIdleMusic(listOf(paused, playing)))
        assertEquals(paused, chooseIdleMusic(listOf(paused)))
        assertNull(chooseIdleMusic(emptyList()))
        assertNull(chooseIdleMusic(listOf(snapshot("Fin", true, inactive = true))))
        assertNull(chooseIdleMusic(listOf(snapshot("  ", true))))
    }

    @Test
    fun `estimation charge seulement si fiable`() {
        val hour = 60L * 60L * 1000L
        assertEquals(hour, WidgetIslandContent.reliableChargeEstimateMs(hour, 60f, charging = true))
        // Android dit -1 quand il ne sait pas : rien d'inventé.
        assertNull(WidgetIslandContent.reliableChargeEstimateMs(-1L, 60f, charging = true))
        assertNull(WidgetIslandContent.reliableChargeEstimateMs(0L, 60f, charging = true))
        assertNull(WidgetIslandContent.reliableChargeEstimateMs(48 * hour, 60f, charging = true))
        assertNull(WidgetIslandContent.reliableChargeEstimateMs(hour, 100f, charging = true))
        assertNull(WidgetIslandContent.reliableChargeEstimateMs(hour, 60f, charging = false))
    }

    @Test
    fun `texte estimation charge en francais`() {
        assertEquals("moins d'1 min", WidgetIslandContent.chargeEstimateText(20_000L))
        assertEquals("45 min", WidgetIslandContent.chargeEstimateText(45L * 60_000L))
        assertEquals("1 h 05", WidgetIslandContent.chargeEstimateText(65L * 60_000L))
        assertEquals("2 h", WidgetIslandContent.chargeEstimateText(120L * 60_000L))
    }
}
