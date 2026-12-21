package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientAnimationsTest {
    @Test fun steppedPhaseWrapsAndReverses() {
        // Aller simple : 4 pas de 250 ms sur 1 s bouclent à 0.
        var cycle = 0f
        repeat(4) { cycle = SteppedPhaseMath.advance(cycle, 250L, 1_000L, reverse = false) }
        assertEquals(0f, SteppedPhaseMath.phase(cycle, reverse = false), 0.001f)
        // Aller-retour de période totale 1 s : mi-période = sommet,
        // trois quarts = descente à mi-hauteur.
        cycle = 0f
        repeat(2) { cycle = SteppedPhaseMath.advance(cycle, 250L, 1_000L, reverse = true) }
        assertEquals(1f, SteppedPhaseMath.phase(cycle, reverse = true), 0.001f)
        cycle = SteppedPhaseMath.advance(cycle, 250L, 1_000L, reverse = true)
        assertEquals(0.5f, SteppedPhaseMath.phase(cycle, reverse = true), 0.001f)
        // Soleil 24 s au pas de 200 ms : 3° par pas, pas 60 frames/s.
        val sunStep = SteppedPhaseMath.advance(0f, 200L, 24_000L, reverse = false)
        assertEquals(200f / 24_000f, SteppedPhaseMath.phase(sunStep, false), 0.0001f)
    }

    @Test fun cadencesStayInPromisedRanges() {
        assertTrue(AmbientAnimationName.WeatherSun.stepMs in 100L..250L)
        assertTrue(AmbientAnimationName.WeatherRain.stepMs in 50L..80L)
        assertEquals(80L, AmbientAnimationName.WeatherWind.stepMs)
        assertEquals(80L, AmbientAnimationName.SpeedPulse.stepMs)
        assertEquals(100L, AmbientAnimationName.AlarmGlow.stepMs)
        assertEquals(50L, AmbientAnimationName.TransferGlyph.stepMs)
        assertEquals(50L, AmbientAnimationName.RecordingPulse.stepMs)
        assertEquals(50L, AmbientAnimationName.TimerPulse.stepMs)
        assertTrue(AmbientAnimationName.BatteryPulse.stepMs in 100L..150L)
        assertTrue(AmbientAnimationName.RecorderPulse.stepMs in 50L..80L)
        assertEquals(50L, AmbientAnimationName.MusicWave.stepMs)
        // Visualiseur replié : 55 ms ≈ 18 img/s, cadence d'origine
        // restaurée (110 ms ≈ 9 img/s était saccadé, retour Miai).
        assertEquals(55L, AmbientAnimationName.AudioVisualizer.stepMs)
        // Défilement texte fluide vsync, visible seulement.
        assertEquals(16L, AmbientAnimationName.ExpandedMarquee.stepMs)
        assertEquals(16L, AmbientAnimationName.PulseTextScroll.stepMs)
        // Boucles hors escalier enregistrées, périodes réelles.
        assertEquals(600L, AmbientAnimationName.WifiArcs.stepMs)
        assertEquals(3_025L, AmbientAnimationName.BluetoothAlternate.stepMs)
        assertEquals(110L, AmbientAnimationName.MusicPosition.stepMs)
        assertEquals(990L, AmbientAnimationName.AlarmAlternate.stepMs)
        assertTrue(AmbientAnimationName.WidgetRotation.stepMs >= 3_000L)
        assertTrue(AmbientAnimationName.BurnIn.stepMs >= 60_000L)
        // Seules exceptions sous 50 ms : vsync justifiés en
        // commentaire dans l'enum (torche, barre indéterminée).
        val under50 = AmbientAnimationName.entries.filter { it.stepMs < 50L }
        assertEquals(
            setOf(
                AmbientAnimationName.FlashlightPattern,
                AmbientAnimationName.DownloadIndeterminate,
                AmbientAnimationName.ExpandedMarquee,
                AmbientAnimationName.PulseTextScroll
            ),
            under50.toSet()
        )
        // Noms bornés : énumération fermée, libellés français non vides.
        assertTrue(AmbientAnimationName.entries.all { it.label.isNotBlank() })
    }

    @Test fun registryCountsByNameAndVisibility() {
        val registry = AmbientAnimationRegistry()
        val sun = Any()
        val pillDuplicate = Any()
        registry.transition(sun, AmbientAnimationName.WeatherSun,
            AmbientRunState.RunningVisible, nowMs = 0L)
        // Doublon alpha 0 : demandé mais arrêté masqué.
        registry.transition(pillDuplicate, AmbientAnimationName.WeatherSun,
            AmbientRunState.StoppedHidden, nowMs = 0L)
        // Transition inchangée : aucun double comptage.
        registry.transition(sun, AmbientAnimationName.WeatherSun,
            AmbientRunState.RunningVisible, nowMs = 5_000L)
        var rows = registry.snapshot(nowMs = 10_000L)
        val visible = rows.single { it.visibility == AmbientVisibility.Visible }
        assertEquals(1, visible.current)
        assertEquals(1L, visible.starts)
        assertEquals(10L, visible.activeSeconds)
        val hidden = rows.single { it.visibility == AmbientVisibility.Hidden }
        assertEquals(1, hidden.current)
        assertEquals(1L, hidden.starts)
        assertEquals(0L, hidden.activeSeconds)
        // Le soleil passe masqué : durée visible close, arrêt compté.
        registry.transition(sun, AmbientAnimationName.WeatherSun,
            AmbientRunState.StoppedHidden, nowMs = 12_000L)
        rows = registry.snapshot(nowMs = 20_000L)
        assertEquals(12L, rows.single {
            it.visibility == AmbientVisibility.Visible
        }.activeSeconds)
        assertEquals(2, rows.single {
            it.visibility == AmbientVisibility.Hidden
        }.current)
        registry.remove(sun, nowMs = 20_000L)
        registry.remove(pillDuplicate, nowMs = 20_000L)
        assertTrue(registry.snapshot(nowMs = 20_000L).all { it.current == 0 })
    }

    @Test fun resetKeepsCurrentInstances() {
        val registry = AmbientAnimationRegistry()
        val token = Any()
        registry.transition(token, AmbientAnimationName.SpeedPulse,
            AmbientRunState.RunningVisible, nowMs = 0L)
        registry.reset(nowMs = 30_000L)
        val row = registry.snapshot(nowMs = 40_000L).single()
        // Toujours en cours, démarrages remis à zéro, durée repartie.
        assertEquals(1, row.current)
        assertEquals(0L, row.starts)
        assertEquals(10L, row.activeSeconds)
    }
}
