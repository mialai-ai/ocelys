/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.agupta07505.smartisland.util.AmbientAnimationName
import com.agupta07505.smartisland.util.AmbientRunState
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.CoalescedTickerMath
import com.agupta07505.smartisland.util.FiniteAnimationName
import com.agupta07505.smartisland.util.SteppedPhaseMath
import kotlinx.coroutines.delay

/**
 * BUG-020 (consommation batterie élevée) : gate central des
 * animations ambiantes / infinies.
 *
 * Vrai par défaut : les réglages et aperçus, hors île, animent comme
 * avant. L'île le fournit depuis OverlayIsland avec l'état dérivé de
 * la surface (plein écran, volet ouvert, verrouillé masqué,
 * exemption Off/Static, pilule masquée, auto-masquée…) et des gates
 * locaux le referment pour les doublons alpha 0 (pilule sous
 * l'île-widget ouverte, faces secondaires invisibles, pages voisines
 * du pager via LocalCardShown).
 *
 * Seules les animations ambiantes/infinies lisent ce gate, jamais
 * les ressorts finis de coquille, de sink ou de peek : les
 * transitions d'ouverture/fermeture gardent leur fluidité.
 */
internal val LocalAmbientAnimationsEnabled = compositionLocalOf { true }

/**
 * Referme le gate pour un sous-arbre (doublon alpha 0, surface
 * couverte) sans jamais rouvrir un gate parent fermé.
 */
@Composable
internal fun AmbientGate(enabled: Boolean, content: @Composable () -> Unit) {
    val parent = LocalAmbientAnimationsEnabled.current
    CompositionLocalProvider(
        LocalAmbientAnimationsEnabled provides (parent && enabled),
        content = content
    )
}

/**
 * BUG-020 (consommation batterie élevée) : gate fini symétrique du
 * gate ambient. Une copie alpha 0 (face secondaire/tertiaire/coin
 * invisible, pilule sous l'île-widget, pastille masquée, page voisine)
 * ne doit pas continuer ses animations finies au vsync sur changement
 * de cible : gate fermé, la cible est atteinte en snap, sans frame.
 * Gate ouvert, le spec d'origine est inchangé : aucun impact visible,
 * géométrie et tactile préservés. À appliquer aux animations finies
 * internes des contenus copiés (couleurs, fractions, tailles), jamais
 * aux ressorts de coquille qui portent la transition visible elle-même
 * (ils vivent hors du gate de la copie).
 */
@Composable
internal fun <T> finiteSpec(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
    if (LocalAmbientAnimationsEnabled.current && LocalCardShown.current) spec else snap()

/** Vrai si le contenu est réellement visible (gate ambient + carte). */
@Composable
internal fun finiteAnimationsVisible(): Boolean =
    LocalAmbientAnimationsEnabled.current && LocalCardShown.current

/**
 * Crossfade gaté : copie invisible = cible dessinée directement, une
 * seule face composée, aucune frame de fondu. Visible : Crossfade
 * d'origine inchangé.
 */
@Composable
internal fun <T> GatedCrossfade(
    targetState: T,
    animationSpec: FiniteAnimationSpec<Float>,
    label: String,
    content: @Composable (T) -> Unit
) {
    ReportFiniteAnimation(FiniteAnimationName.Crossfade, targetState)
    if (!finiteAnimationsVisible()) {
        content(targetState)
        return
    }
    Crossfade(
        targetState = targetState,
        animationSpec = animationSpec,
        label = label
    ) { shown -> content(shown) }
}

/**
 * AnimatedContent gaté (BUG-020) : copie invisible (alpha 0, carte
 * non montrée, surface masquée) = cible dessinée directement en
 * snap, une seule face composée, aucune frame de transition.
 * Visible : AnimatedContent d'origine inchangé. Démarrages comptés
 * au registre fini (transitions seulement, diagnostic seulement).
 */
@Composable
internal fun <T> GatedAnimatedContent(
    targetState: T,
    modifier: Modifier = Modifier,
    transitionSpec: AnimatedContentTransitionScope<T>.() -> ContentTransform,
    contentAlignment: Alignment = Alignment.TopStart,
    label: String = "GatedAnimatedContent",
    content: @Composable (T) -> Unit
) {
    ReportFiniteAnimation(FiniteAnimationName.AnimatedContent, targetState)
    if (!finiteAnimationsVisible()) {
        androidx.compose.foundation.layout.Box(
            modifier = modifier,
            contentAlignment = contentAlignment
        ) { content(targetState) }
        return
    }
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = transitionSpec,
        contentAlignment = contentAlignment,
        label = label
    ) { shown -> content(shown) }
}

/**
 * Signale un démarrage d'animation finie nommée au diagnostic
 * (BUG-020) : transitions seulement, coût nul diagnostic coupé.
 * [key] change = relance de la même instance, comptée comme telle.
 */
@Composable
internal fun ReportFiniteAnimation(
    name: FiniteAnimationName,
    key: Any?,
    running: Boolean = true
) {
    val token = remember { Any() }
    LaunchedEffect(name, key, running) {
        if (running) BatteryDiagnostics.onFiniteAnimationStart(token, name)
    }
}

/**
 * BUG-020 : état différé remplaçant les tweens à delayMillis des
 * transferts secondaire/tertiaire/coin. Un tween différé demande des
 * frames au vsync pendant toute l'attente ; ici un simple delay de
 * coroutine bascule la cible à l'échéance, puis l'animation courte
 * d'origine joue. [delayed] faux = bascule immédiate.
 */
@Composable
internal fun rememberDelayedBoolean(
    value: Boolean,
    delayed: Boolean,
    delayMs: Long
): Boolean {
    var shown by remember { mutableStateOf(value) }
    LaunchedEffect(value, delayed, delayMs) {
        if (!delayed || shown == value) {
            shown = value
        } else {
            delay(delayMs.coerceAtLeast(0L))
            shown = value
        }
    }
    return if (delayed) shown else value
}

/**
 * Signale une boucle ambiante qui n'utilise pas [rememberSteppedPhase]
 * (visualiseur déjà cadencé, motif torche, barre indéterminée, LED)
 * au registre du diagnostic : transitions seulement, aucun coût par
 * frame.
 */
@Composable
internal fun ReportAmbientAnimation(
    name: AmbientAnimationName,
    requestedActive: Boolean,
    running: Boolean
) {
    val token = remember { Any() }
    val state = when {
        running -> AmbientRunState.RunningVisible
        requestedActive -> AmbientRunState.StoppedHidden
        else -> AmbientRunState.Inactive
    }
    LaunchedEffect(name, state) {
        BatteryDiagnostics.onAmbientTransition(token, name, state)
    }
    DisposableEffect(token) {
        onDispose { BatteryDiagnostics.onAmbientRemoved(token) }
    }
}

/**
 * Phase ambiante en escalier quantifié, le remplaçant unique des
 * transitions infinies.
 *
 * Avant (1.11.19 et antérieures) : `rememberInfiniteTransition`
 * demandait une frame à chaque vsync pour toute la vie de la
 * surface, même phase lue seulement en graphicsLayer/Canvas — d'où
 * ~42 dessins/s d'île au repos mesurés le 2026-12-21. Ici un ticker
 * `delay` avance la phase par pas de [AmbientAnimationName.stepMs] :
 * l'île ne redessine qu'au pas, et la valeur reste lue en phase de
 * dessin comme avant, sans recomposition.
 *
 * [active] faux, gate fermé ou carte non montrée : aucune boucle,
 * valeur figée à son dernier pas (au repos [restingValue] avant le
 * premier démarrage, comme l'ancien rendu statique), reprise au
 * même point à la réouverture. La période et l'aller-retour sont
 * ceux d'origine ; seul le pas de redessin est quantifié, ce qui est
 * invisible sur ces animations lentes (et dit honnêtement dans les
 * notes de version).
 */
@Composable
internal fun rememberSteppedPhase(
    name: AmbientAnimationName,
    active: Boolean,
    periodMs: Long,
    reverse: Boolean = false,
    from: Float = 0f,
    to: Float = 1f,
    restingValue: Float = from,
    easing: Easing = LinearEasing,
    stepMs: Long = name.stepMs,
    /** Demandée hors visibilité, pour le registre diagnostic. */
    requestedActive: Boolean = active
): State<Float> {
    val gateOpen = LocalAmbientAnimationsEnabled.current && LocalCardShown.current
    val running = active && gateOpen && periodMs > 0L
    ReportAmbientAnimation(name = name, requestedActive = requestedActive, running = running)

    val value = remember(name, periodMs, from, to, restingValue) {
        mutableFloatStateOf(restingValue)
    }
    val cycle = remember(name, periodMs, from, to, restingValue) {
        mutableFloatStateOf(0f)
    }
    // BUG-020 (1.11.50) : noms lisibles dans la trace d'écritures.
    BatteryDiagnostics.labelState("phase stepped ${name.label}", value)
    BatteryDiagnostics.labelState("cycle stepped ${name.label}", cycle)
    LaunchedEffect(running, name, periodMs, reverse, from, to, stepMs) {
        if (!running) return@LaunchedEffect
        // BUG-020 : vraie coalescence — pas quantifié en multiple de
        // 55 ms (50→55, 60→55, 80→110, 100→110, 125→110, 200→220),
        // première échéance sur un multiple d'époque de 55 ms, comme
        // le visualiseur (~18 img/s inchangé). Toutes les échéances
        // tombent ensemble et fusionnent leurs invalidations ; la
        // phase avance du pas effectif, période visuelle inchangée.
        // Un réveil en retard avance les pas manqués en une écriture.
        val step = CoalescedTickerMath.effectiveStepMs(stepMs)
        var dueMs = CoalescedTickerMath.firstDueMs(SystemClock.elapsedRealtime(), step)
        while (true) {
            delay((dueMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            val steps = CoalescedTickerMath.stepsDue(
                SystemClock.elapsedRealtime(), dueMs, step
            ).coerceAtLeast(1L)
            dueMs = CoalescedTickerMath.advanceDueMs(dueMs, step, steps)
            cycle.floatValue = SteppedPhaseMath.advance(
                cycle.floatValue, step * steps, periodMs, reverse
            )
            val phase = easing.transform(SteppedPhaseMath.phase(cycle.floatValue, reverse))
            value.floatValue = from + (to - from) * phase
        }
    }
    return value
}

/**
 * Attend la prochaine échéance d'une période longue (alternance,
 * position musique) sur la grille commune de 55 ms : la période est
 * quantifiée en multiple de 55 (1 000→990, 3 000→3 025, 100→110),
 * les réveils tombent avec les tickers stepped/visualiseur au lieu
 * de déphaser. [dueMs] = échéance précédente (0 au départ), rend la
 * suivante. Un retard avance d'un coup, sans rafale de rattrapage.
 */
internal suspend fun delayAlignedPeriod(periodMs: Long, dueMs: Long): Long {
    var due = dueMs
    val now = SystemClock.elapsedRealtime()
    if (due <= now) due = CoalescedTickerMath.firstDueMs(now, periodMs)
    delay((due - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
    val steps = CoalescedTickerMath.stepsDue(
        SystemClock.elapsedRealtime(), due, periodMs
    ).coerceAtLeast(1L)
    return CoalescedTickerMath.advanceDueMs(due, periodMs, steps)
}

/**
 * Pulsation repliée (enregistrement, minuteur, flèche de transfert),
 * cadencée en escalier par [rememberSteppedPhase]. Période totale
 * inchangée, aller-retour par défaut, repos à 1 comme avant.
 */
@Composable
internal fun rememberSmoothPulse(
    name: AmbientAnimationName,
    active: Boolean,
    periodMs: Long,
    reverse: Boolean = true
): State<Float> = rememberSteppedPhase(
    name = name,
    active = active,
    periodMs = periodMs,
    reverse = reverse,
    restingValue = 1f
)
