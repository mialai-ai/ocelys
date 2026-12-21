/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

/**
 * BUG-020 (consommation batterie élevée) : animations ambiantes /
 * infinies, noms bornés et cadences en escalier.
 *
 * Une transition infinie Compose demande une frame à chaque vsync,
 * même quand la phase n'est lue qu'en dessin (graphicsLayer/Canvas) :
 * la mesure du 2026-12-21 en 1.11.19 donnait ~42 dessins/s d'île au
 * repos (soleil météo 24 s, pulsation vitesse, doublons alpha 0…).
 * Ces animations avancent donc par pas quantifiés (ticker `delay`,
 * jamais vsync) : le rendu visible est le même à l'œil, mais l'île
 * ne redessine qu'au pas, et plus du tout quand la surface est
 * masquée (voir le gate dans ui/AmbientAnimation.kt).
 *
 * [stepMs] est le pas de redessin de chaque animation lente légitime.
 */
enum class AmbientAnimationName(val label: String, val stepMs: Long) {
    WeatherSun("Soleil météo (rotation lente)", 200L),
    WeatherRain("Pluie météo (gouttes)", 60L),
    WeatherWind("Vent météo (balancement)", 80L),
    SpeedPulse("Pulsation vitesse réseau rapide", 80L),
    AlarmGlow("Halo alarme proche", 100L),
    TransferGlyph("Glyphe transfert (copie/suppression/installation)", 50L),
    TransferArrow("Flèche transfert (montée/descente)", 50L),
    RecordingPulse("Pulsation enregistrement d'écran repliée", 50L),
    AudioRecordingPulse("Pulsation enregistrement audio repliée", 50L),
    TimerPulse("Pulsation minuteur repliée", 50L),
    BatteryPulse("Pulsation batterie développée", 125L),
    RecorderPulse("Pulsation enregistreur développé", 60L),
    MusicWave("Onde musique développée", 50L),
    // 55 ms ≈ 18 img/s, cadence d'origine restaurée à la demande
    // de Miai (jolie, pas besoin de 24) ; visible seulement.
    AudioVisualizer("Visualiseur audio replié (~18 img/s)", 55L),
    // vsync justifié : motif torche SOS/stroboscope, la précision
    // d'image fait le motif ; carte développée montrée seulement,
    // gate fermé = aucune frame (voir FlashlightExpanded).
    FlashlightPattern("Motif torche développé (SOS/stroboscope)", 16L),
    // vsync justifié : barre indéterminée Material, carte développée
    // montrée seulement, gate fermé = barre statique (voir
    // DownloadExpanded) ; pas de version en escalier équivalente.
    DownloadIndeterminate("Barre de transfert indéterminée développée", 16L),
    LedAmbient("Mouvement ambient LED", 50L),
    // Boucles hors escalier, enregistrées pour que le diagnostic
    // nomme tout ce qui peut redessiner : stepMs = période réelle
    // du ticker quand elle est fixe, sinon période minimale /
    // nominale (dite dans le libellé quand elle varie).
    // vsync justifié : défilement de texte fluide, visible
    // seulement (carte montrée + surface active), aucun
    // défilement invisible ; retour de Miai le 2026-12-21.
    ExpandedMarquee("Texte développé défilant (fluide, visible seulement)", 16L),
    // vsync justifié : défilement pilule pulse fluide, visible
    // seulement (surface active), aucun défilement invisible.
    PulseTextScroll("Texte pilule pulse défilant (fluide, visible seulement)", 16L),
    WifiArcs("Arcs Wi-Fi (cycle 600 ms)", 600L),
    BluetoothAlternate("Alternance Bluetooth image/batterie (~3 s, grille 55)", 3_025L),
    AnimatedMedia("Image animée de notification (GIF, cadence du fichier)", 50L),
    MusicPosition("Position musique développée (110 ms, grille 55)", 110L),
    WidgetRotation("Rotation widgets au repos (cycle réglé, min. 3 s)", 3_000L),
    SideTickBeat("Battement latéral widgets au repos (période réglée)", 2_500L),
    LedBeat("Battement LED widgets au repos (période réglée)", 2_500L),
    AlarmAlternate("Alternance alarme heure/icône (~1 s, grille 55)", 990L),
    // Session Face ID courte et événementielle : anneau en vsync
    // (seul infiniteRepeatable toléré, voir la garde), stepMs
    // nominal, pas la cadence réelle d'image.
    FaceIdScan("Scan Face ID (session courte, vsync)", 50L),
    BurnIn("Anti-marquage OLED (intervalle réglé, min. 1 min)", 60_000L)
}

/** État de visibilité au moment où une animation tourne ou est arrêtée. */
enum class AmbientVisibility(val label: String) {
    Visible("visible"),
    Hidden("masquée / carte fermée")
}

enum class AmbientRunState {
    /** Demandée et gate ouvert : la boucle tourne, surface visible. */
    RunningVisible,

    /** Demandée mais gate fermé : aucune boucle, valeur figée. */
    StoppedHidden,

    /** Non demandée (pause, terminé, animations système coupées…). */
    Inactive
}

/**
 * Mathématique pure de la phase en escalier, testable sans Android.
 *
 * Le cycle interne vaut 0..1 en aller simple, 0..2 en aller-retour
 * ([reverse]) : la phase affichée est le triangle 0→1→0, de période
 * totale [periodMs] dans les deux cas (comme les anciennes
 * transitions : aller-retour = tween de période/2 en Reverse).
 */
object SteppedPhaseMath {
    fun cycleLength(reverse: Boolean): Float = if (reverse) 2f else 1f

    /** Avance le cycle d'un pas de [stepMs], en bouclant. */
    fun advance(cycle: Float, stepMs: Long, periodMs: Long, reverse: Boolean): Float {
        if (periodMs <= 0L || stepMs <= 0L) return cycle
        val halfPeriodsPerStep = if (reverse) 2f else 1f
        val next = cycle + halfPeriodsPerStep * stepMs.toFloat() / periodMs.toFloat()
        val length = cycleLength(reverse)
        val wrapped = next % length
        return if (wrapped < 0f) wrapped + length else wrapped
    }

    /** Phase 0..1 affichée pour un cycle interne. */
    fun phase(cycle: Float, reverse: Boolean): Float {
        val length = cycleLength(reverse)
        var c = cycle % length
        if (c < 0f) c += length
        return if (!reverse || c <= 1f) c.coerceIn(0f, 1f) else (2f - c).coerceIn(0f, 1f)
    }
}

/**
 * Registre des animations ambiantes pour le diagnostic batterie.
 *
 * Toujours tenu, mais transitions seulement : aucun travail par
 * frame, aucun minuteur. Chaque instance composée s'enregistre sous
 * un jeton opaque et signale ses changements d'état ; le registre
 * compte, par nom × visibilité, les instances en cours, les
 * démarrages et les secondes-actives cumulées. Diagnostic coupé, le
 * coût se limite à ces rares transitions (démarrage/arrêt d'une
 * boucle), jamais à un coût par image.
 */
class AmbientAnimationRegistry {
    private class Entry(
        var name: AmbientAnimationName,
        var state: AmbientRunState,
        var sinceMs: Long
    )

    private class Totals {
        var starts: Long = 0L
        var activeMs: Long = 0L
    }

    private val entries = HashMap<Any, Entry>()
    private val totals = HashMap<Pair<AmbientAnimationName, AmbientVisibility>, Totals>()

    private fun totalsFor(name: AmbientAnimationName, visibility: AmbientVisibility): Totals =
        totals.getOrPut(name to visibility) { Totals() }

    /** Signale l'état d'une instance ; sans effet si inchangé. */
    @Synchronized
    fun transition(
        token: Any,
        name: AmbientAnimationName,
        state: AmbientRunState,
        nowMs: Long
    ) {
        val existing = entries[token]
        if (existing != null && existing.name == name && existing.state == state) return
        if (existing != null) close(existing, nowMs)
        if (state == AmbientRunState.Inactive) {
            entries.remove(token)
            return
        }
        entries[token] = Entry(name, state, nowMs)
        val visibility = if (state == AmbientRunState.RunningVisible) {
            AmbientVisibility.Visible
        } else {
            AmbientVisibility.Hidden
        }
        totalsFor(name, visibility).starts += 1L
    }

    /** L'instance quitte la composition. */
    @Synchronized
    fun remove(token: Any, nowMs: Long) {
        val existing = entries.remove(token) ?: return
        close(existing, nowMs)
    }

    private fun close(entry: Entry, nowMs: Long) {
        if (entry.state != AmbientRunState.RunningVisible) return
        val elapsed = (nowMs - entry.sinceMs).coerceAtLeast(0L)
        totalsFor(entry.name, AmbientVisibility.Visible).activeMs += elapsed
    }

    /**
     * Remise à zéro des compteurs sans perdre les instances en cours :
     * elles restent comptées comme actives/arrêtées, leur durée repart
     * de [nowMs] et leurs démarrages ne sont pas recomptés.
     */
    @Synchronized
    fun reset(nowMs: Long) {
        totals.clear()
        entries.values.forEach { it.sinceMs = nowMs }
    }

    data class Row(
        val name: AmbientAnimationName,
        val visibility: AmbientVisibility,
        /** Instances dans cet état à l'instant du rapport. */
        val current: Int,
        /** Entrées dans cet état depuis la remise à zéro. */
        val starts: Long,
        /** Secondes-actives cumulées (visible seulement, en cours incluses). */
        val activeSeconds: Long
    )

    @Synchronized
    fun snapshot(nowMs: Long): List<Row> {
        val rows = ArrayList<Row>()
        for (name in AmbientAnimationName.entries) {
            for (visibility in AmbientVisibility.entries) {
                val wanted = if (visibility == AmbientVisibility.Visible) {
                    AmbientRunState.RunningVisible
                } else {
                    AmbientRunState.StoppedHidden
                }
                val currentEntries = entries.values.filter {
                    it.name == name && it.state == wanted
                }
                val total = totals[name to visibility]
                val starts = total?.starts ?: 0L
                if (currentEntries.isEmpty() && starts == 0L) continue
                var activeMs = total?.activeMs ?: 0L
                if (visibility == AmbientVisibility.Visible) {
                    activeMs += currentEntries.sumOf {
                        (nowMs - it.sinceMs).coerceAtLeast(0L)
                    }
                }
                rows += Row(
                    name = name,
                    visibility = visibility,
                    current = currentEntries.size,
                    starts = starts,
                    activeSeconds = activeMs / 1000L
                )
            }
        }
        return rows
    }
}
