package com.agupta07505.smartisland.model

import kotlin.math.abs
import kotlin.math.round

/**
 * BUG-020 (consommation batterie élevée), coupure 14 : enveloppe et
 * couche de coque coupées, l'île tombe d'environ 59,5 à 4,4
 * dessins/s et le CPU écran allumé de 72-76 % à 5,6 % d'un cœur.
 * La couche de la coque lisait des états bruts (origine des
 * ressorts, fusion/décalage/largeur de la bulle secondaire,
 * échelles, alphas, gestes) : un micro-reste sous le seuil visible
 * invalidait la couche, l'ombre, le clip et le fond à chaque
 * vsync, alors qu'aucune entrée ne changeait vraiment.
 *
 * Ces quantifications bornent ce que la couche voit : pas de
 * 0,01 dp (environ 0,03 px) pour les positions/tailles, 0,001 pour
 * les fractions/échelles/alphas, 0,05 px pour les décalages de
 * geste, et valeur de repos exacte (0 ou 1) dès que l'écart est
 * sous le pas. En plein mouvement, le pas par frame dépasse
 * largement le quantum : le visible est inchangé. Utilisées en
 * états dérivés, elles ne réveillent la couche que lorsque la
 * valeur quantifiée change vraiment.
 */
object ShellLayerQuantize {

    /** Position/taille en dp, pas de 0,01 dp. */
    fun dp(value: Float): Float = round(value * 100f) / 100f

    /** Fraction 0..1 (fusion, alpha, progression), repos exact 0/1. */
    fun fraction(value: Float): Float = when {
        value <= 0.0005f -> 0f
        value >= 0.9995f -> 1f
        else -> round(value * 1000f) / 1000f
    }

    /** Échelle autour de 1, repos exact 1. */
    fun scale(value: Float): Float =
        if (abs(value - 1f) <= 0.0005f) 1f else round(value * 1000f) / 1000f

    /** Décalage de geste en px, pas de 0,05 px, repos exact 0. */
    fun px(value: Float): Float =
        if (abs(value) <= 0.025f) 0f else round(value * 20f) / 20f

    /** Vrai seulement si la fusion peut encore gonfler la coque. */
    fun mergeActive(merge: Float): Boolean = fraction(merge) > 0f

    /**
     * Fusion au repos exact (0 = bulle sortie, 1 = fusionnée) :
     * le gonflement de la coque y vaut exactement 1, donc la
     * couche ne doit plus lire décalage/largeur de la bulle.
     * BUG-020 mesure longue 1.11.47 : après une fusion au repos,
     * ces lectures restaient armées à chaque frame de la coque.
     */
    fun mergeAtRest(merge: Float): Boolean =
        fraction(merge) <= 0f || fraction(merge) >= 1f
}
