/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicLong

/** Formatage pur du rapport (testable sans Android). */
object BatteryReportFormat {
    fun duration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0L)
        val h = s / 3600; val m = (s % 3600) / 60; val r = s % 60
        return when {
            h > 0 -> "${h} h ${m} min ${r} s"
            m > 0 -> "${m} min ${r} s"
            else -> "${r} s"
        }
    }
    fun perMinute(count: Long, elapsedSeconds: Long): String =
        if (elapsedSeconds <= 0L) "—/min"
        else String.format(Locale.FRANCE, "%.1f/min", count * 60.0 / elapsedSeconds)
    fun percent(part: Double, total: Double): String =
        if (total <= 0.0) "—" else String.format(Locale.FRANCE, "%.1f %%", part * 100.0 / total)
    fun line(label: String, count: Long, elapsedSeconds: Long): String =
        "- $label : $count (${perMinute(count, elapsedSeconds)})"
    /** Durée en millisecondes, une décimale, depuis des nanosecondes. */
    fun ms(nanos: Long): String =
        String.format(Locale.FRANCE, "%.1f ms", nanos.coerceAtLeast(0L) / 1_000_000.0)
    /** Durée CPU en millisecondes entières, formatée en s/min si longue. */
    fun cpuMs(ms: Long): String =
        if (ms < 1000L) "$ms ms" else duration(ms / 1000L)
}

/**
 * Compteur de durées du diagnostic : nombre d'appels, total et maximum.
 * Ne coûte rien diagnostic coupé : [BatteryDiagnostics.timed] sort
 * avant tout nanoTime et n'appelle jamais [record].
 */
class TimedCounter {
    private val count = AtomicLong(0)
    private val totalNs = AtomicLong(0)
    private val maxNs = AtomicLong(0)

    fun record(durationNs: Long) {
        if (durationNs < 0L) return
        count.incrementAndGet()
        totalNs.addAndGet(durationNs)
        while (true) {
            val current = maxNs.get()
            if (durationNs <= current || maxNs.compareAndSet(current, durationNs)) break
        }
    }

    fun reset() {
        count.set(0); totalNs.set(0); maxNs.set(0)
    }

    data class Snapshot(val count: Long, val totalNs: Long, val maxNs: Long) {
        val averageNs: Long get() = if (count > 0L) totalNs / count else 0L
    }

    fun snapshot(): Snapshot = Snapshot(count.get(), totalNs.get(), maxNs.get())

    fun restore(snapshot: Snapshot) {
        count.set(snapshot.count); totalNs.set(snapshot.totalNs)
        maxNs.set(snapshot.maxNs)
    }
}

/** Surfaces principales suivies en dessins/fenêtres par le diagnostic. */
/**
 * BUG-020 : couches graphiques de l'île comptées en exécutions de
 * leur lambda graphicsLayer / dessin Canvas (diagnostic seulement).
 * La mesure 1.11.39 : fenêtre à 58,4 dessins/s, dessin racine à
 * 39 au total — l'invalidation vit dans une couche enfant, ces
 * compteurs nomment laquelle. Diagnostic coupé : un booléen lu.
 */
/** BUG-020 (1.11.61) : émissions des collecteurs snapshotFlow
 * permanents de l'île, comptées en diagnostic seulement pour
 * vérifier la piste externe « snapshotFlow entretient le vsync » :
 * un snapshotFlow observe, il ne demande pas de frame ; si ses
 * émissions restent rares pendant un gel à ~60 dessins/s, il est
 * écarté par la mesure, pas par opinion. */
enum class SnapshotFlowProbe(val label: String) {
    BubbleOrigin("origine bulle"),
    SecondaryApart("secondaire à part"),
    MergeHaptic("fusion haptique")
}

/**
 * BUG-020 (1.11.63) : animations candidates transmises par un
 * relecteur externe (oscillation pendant/hors gel). Audit code :
 * aucune n'est lue en dessin pendant un gel (alpha externe et
 * fondu contenu retirés, alpha surface figée, mouvement de bord
 * nul au repos éligible) ; elles ne peuvent entretenir que la
 * boucle hors gel si leur cible bascule sans cesse (tween/ressort
 * relancé = horloge d'animation entretenue). Compteurs nommés,
 * diagnostic seulement, pour trancher par la mesure : changements
 * ~60/s = oscillation prouvée, 0/rare = écartée dans la mesure,
 * jamais observée = non testée.
 */
enum class AnimCandidate(val label: String) {
    MediaShellOpacity("mediaShellOpacity (opacité coque média)"),
    PillContentAlpha("pillContentAlpha (fondu contenu pilule)"),
    EdgeShellAlpha("edgeShellAlpha (alpha coque de bord)"),
    EdgePresence("edgePresence (présence pilule de bord)"),
    ShellOuterAlpha("shellOuterAlpha (alpha externe quantifiée)")
}

/**
 * BUG-020 (1.11.64) : sondes A-J de la branche gelée
 * islandPillSurface, protocole transmis après mesure 1.11.63
 * (surface coque ~60/s pendant gel, racine ~0/s, couche gel
 * statique ~0, snapshotFlow 0, animations candidates 0
 * changement pendant gel). C et D sont les compteurs de couche
 * existants (FrozenShell, ShellSurface) ; cette énumération
 * couvre A, B, E, F, G, H, I, J. Audit code : A/B/E/F/H lisent
 * des primitifs figés (FrozenShell construit une fois au
 * déclenchement, jamais muté), ils ne peuvent pas
 * s'auto-invalider ; E/F/H appels au rythme de D = conséquence
 * du drawBehind, pas cause. G ne change que si les réglages
 * changent (contexte de gel, dégel attendu). I est le seul
 * lecteur d'état possible en dessin de la branche (flat() lit
 * la progression d'ouverture) si le côté est non nul. J suit
 * les recompositions de l'appelant (paramètres instables,
 * fonction non sautable). C ~0 ne prouve ni RenderNode caché
 * ni non caché : le bloc graphicsLayer pose les propriétés,
 * une invalidation d'enfant réenregistre le dessin sans le
 * réexécuter.
 */
enum class FrozenProbe(val letter: String, val label: String) {
    AOffset("A", "offset figé (composition branche gelée)"),
    BSize("B", "taille figée (composition branche gelée)"),
    ERadius("E", "lambda radius (appels en dessin gelé)"),
    FTopRoundness("F", "lambda topRoundness (appels en dessin gelé)"),
    GColor("G", "couleur pillBackgroundColor (composition)"),
    HAlpha("H", "lambda alpha (appels en dessin gelé)"),
    ISide("I", "côté edgeSide / flat() (dessin gelé)"),
    JRecomposition("J", "recompositions islandPillSurface")
}

enum class IslandLayer(val label: String) {
    Shell("Coque principale (graphicsLayer)"),
    CollapsedContent("Contenu replié (graphicsLayer)"),
    IdleSlot("Slot widget au repos (graphicsLayer)"),
    SideTick("Battement latéral (graphicsLayer)"),
    VerticalTick("Tick vertical chiffres/glyphes (graphicsLayer)"),
    Secondary("Bulle secondaire (graphicsLayer)"),
    Tertiary("Mini-pilule tertiaire (graphicsLayer)"),
    Corner("Pilule de coin (graphicsLayer)"),
    Pastilles("Pastilles empilées (graphicsLayer)"),
    WidgetIsland("Île-widget (graphicsLayer)"),
    MergeBackdrop("Fond de fusion bulle (dessin)"),
    SwapGhost("Coque fantôme swap (graphicsLayer)"),
    FaceId("Face ID (graphicsLayer)"),
    ExpandedHost("Carte développée / préchauffage (graphicsLayer)"),
    GlyphSlotBox("Boîte glyphe repliée (graphicsLayer)"),
    ValueSlotBox("Boîte valeur repliée (graphicsLayer)"),
    SettledSwap("Face repliée stabilisée (graphicsLayer)"),
    ShellSurface("Surface coque (dessin)"),
    // BUG-020 bissection (1.11.43) : chaque modificateur enfant de
    // la coque repliée et de ses ancêtres, jusqu'ici non instrumenté.
    // Mesure 1.11.42 : aucune entrée instrumentée ne change par
    // frame, l'invalidation vient d'un enfant de cette liste.
    ShellShadow("Ombre coque (graphicsLayer)"),
    ShellClip("Clip coque (graphicsLayer)"),
    HoldGlow("Contour appui maintenu (dessin)"),
    LockCue("Contour verrouillage geste (dessin)"),
    ShellOuterAlpha("Alpha externe coque (graphicsLayer)"),
    HideSinkLayer("Sink masquage (graphicsLayer)"),
    HideSinkDraw("Sink masquage (dessin)"),
    BurnInLayer("Anti-marquage / voile racine (graphicsLayer)"),
    ShellAnimatedSize("Taille animée coque (layout)"),
    PillContentSize("Taille contenu replié (layout)"),
    CameraHoleMask("Masque trou caméra (dessin)"),
    SwapFaceAlpha("Alpha face échange repliée (graphicsLayer)"),
    PillContentFade("Fondu contenu pilule (graphicsLayer)"),
    TickLayersAlpha("Alpha couches carillon/moments/météo (graphicsLayer)"),
    GlyphDraw("Dessin boîte glyphe (dessin)"),
    ValueDraw("Dessin boîte valeur (dessin)"),
    HandleLayer("Poignée fenêtre flottante (graphicsLayer)"),
    // BUG-020 (1.11.45) : ancêtres au-dessus de la coque, jusqu'ici
    // non instrumentés (racine de la fenêtre île).
    RootWindowDraw("Dessin racine fenêtre île (drawWithContent)"),
    RootWindowLayer("Alpha racine fenêtre île (graphicsLayer)"),
    // BUG-020 (1.11.52) : taille animée par appelant (voir
    // LayerInput) ; l'agrégat partagé comptait coque + bulle +
    // fond à chaque frame, d'où des taux > 60/s fictifs.
    SecondaryAnimatedSize("Taille animée bulle secondaire (layout)"),
    BackdropAnimatedSize("Taille animée fond de fusion (layout)"),
    EdgeAnimatedSize("Taille animée compagnon de bord (layout)"),
    PulseAnimatedSize("Taille animée pulse sur carte (layout)"),
    // BUG-020 (1.11.60) : couche constante unique du gel statique
    // (coque + contenu), comptée pour nommer si elle réexécute.
    FrozenShell("Gel statique coque+contenu (graphicsLayer)")
}

/**
 * BUG-020 (consommation batterie élevée) : entrées lues par les
 * lambdas de couche de la pilule repliée, comptées seulement quand
 * la valeur a vraiment changé depuis la dernière exécution. La
 * mesure 1.11.41 : boîtes glyphe/valeur, face stabilisée, contenu
 * replié et surface coque à ~152 000 exécutions chacune, slot
 * widget à 0 — chaque lambda qui tourne lit un état qui bouge par
 * frame, ces compteurs nomment lequel. Diagnostic coupé : un
 * booléen lu, aucune comparaison.
 */
enum class LayerInput(val label: String) {
    Pulse("Entrée pulse (boîtes glyphe/valeur)"),
    PeakAlpha("Entrée alpha pulse (face stabilisée)"),
    LineExtra("Entrée hauteur de ligne pulse (face stabilisée)"),
    CollapsedAlpha("Entrée alpha contenu replié"),
    FadePresence("Entrée fondu de présence (contenu replié)"),
    Chime("Entrée carillon (contenu replié)"),
    PillEnter("Entrée glissé d'entrée (contenu replié)"),
    SingleSurfaceAlpha("Entrée alpha surface unique (surface coque)"),
    ShellRadius("Entrée rayon coque (surface coque)"),
    ExpandProgress("Entrée progression d'ouverture (surface coque)"),
    ShellWidth("Entrée largeur coque"),
    ShellHeight("Entrée hauteur coque"),
    HidingAlpha("Entrée alpha masquage (coque)"),
    // BUG-020 bissection (1.11.43) : entrées de la lambda coque
    // jusqu'ici non instrumentées (origine brute des ressorts,
    // fusion secondaire, gestes au repos). Toutes déjà lues par la
    // lambda : aucune observation nouvelle, diagnostic coupé un
    // booléen lu avant l'évaluation.
    ShellOriginX("Entrée origine X coque (ressort brut)"),
    ShellOriginY("Entrée origine Y coque (ressort brut)"),
    MergeAnim("Entrée fusion bulle secondaire (coque)"),
    SecondaryOffset("Entrée décalage bulle secondaire (coque)"),
    BubbleWidth("Entrée largeur bulle secondaire (coque)"),
    SwitchScale("Entrée échelle échange carte (coque)"),
    PillArm("Entrée armement geste pilule (coque)"),
    DeadZone("Entrée zone morte geste (coque)"),
    SwipePull("Entrée tirage geste pilule (coque)"),
    DragOffset("Entrée glissé vertical pilule (coque)"),
    PillDragX("Entrée glissé horizontal pilule (coque)"),
    HandlePull("Entrée tirage poignée (coque)"),
    CardPop("Entrée ressort échange carte (coque)"),
    PillExitAlpha("Entrée alpha sortie pilule (coque)"),
    HoldGlowInput("Entrée contour appui maintenu"),
    LockCueInput("Entrée contour verrouillage geste"),
    // BUG-020 (1.11.44) : valeurs de taille réellement relues par
    // les layouts/dessins, comptées seulement si elles changent.
    // Mesure 1.11.43 sans coupure : taille coque/contenu, masque
    // caméra et alpha échange à ~40 700 exécutions, largeur coque
    // changée 740 fois seulement. Ces entrées tranchent entre
    // animation de taille qui ne se stabilise pas (changements à
    // ~60/s) et layout qui suit une invalidation venue d'ailleurs
    // (exécutions à ~60/s, changements rares).
    ShellLayoutWidthPx("Entrée largeur layout coque (px)"),
    ShellLayoutHeightPx("Entrée hauteur layout coque (px)"),
    PillContentWidthPx("Entrée largeur layout contenu replié (px)"),
    CameraMaskWidthPx("Entrée largeur masque trou caméra (px)"),
    SwapFaceAlphaValue("Entrée alpha face échange (valeur)"),
    // BUG-020 (1.11.52) : islandAnimatedSize sert la coque, la
    // bulle secondaire, le fond de fusion, les compagnons de bord
    // et le pulse ; toutes partageaient ShellLayoutWidthPx, dont
    // la « dernière valeur » alternait entre largeurs différentes
    // à chaque frame : 120 changements/s possibles sans aucune
    // oscillation réelle (double comptage d'instrumentation).
    // Une entrée par appelant, valeurs et instances séparées.
    SecondaryLayoutWidthPx("Entrée largeur layout bulle secondaire (px)"),
    SecondaryLayoutHeightPx("Entrée hauteur layout bulle secondaire (px)"),
    BackdropLayoutWidthPx("Entrée largeur layout fond de fusion (px)"),
    BackdropLayoutHeightPx("Entrée hauteur layout fond de fusion (px)"),
    EdgeLayoutWidthPx("Entrée largeur layout compagnon de bord (px)"),
    EdgeLayoutHeightPx("Entrée hauteur layout compagnon de bord (px)"),
    PulseLayoutWidthPx("Entrée largeur layout pulse sur carte (px)"),
    PulseLayoutHeightPx("Entrée hauteur layout pulse sur carte (px)")
}

/**
 * BUG-020 (consommation batterie élevée) : interrupteurs de
 * bissection du diagnostic, dans l'ordre de test conseillé (du
 * sous-arbre le plus suspect au moins). Désactivés par défaut,
 * persistés, et sans aucun effet quand le diagnostic batterie est
 * coupé : la coupure ne vaut que pendant une mesure. Un seul
 * interrupteur à la fois, 5 min écran allumé, rapport à chaque
 * fois : le sous-arbre dont la coupure fait chuter les dessins/s
 * contient la source d'invalidation. Le tactile n'est jamais
 * coupé (seul le dessin/composition du sous-arbre l'est), sauf le
 * contenu replié et les bulles qui disparaissent visuellement le
 * temps de la mesure, ce que le libellé dit.
 */
enum class BisectCut(val label: String, val description: String) {
    CollapsedContent(
        "1. Couper le contenu replié (glyphe + valeur)",
        "La pilule reste vide pendant la mesure ; tactile inchangé."
    ),
    ShellSurface(
        "2. Couper le fond et les contours de la coque",
        "Fond, contour d'appui et contour de verrouillage non dessinés."
    ),
    Shadow(
        "3. Couper l'ombre de la coque",
        "Élévation/ombre de la pilule supprimée pendant la mesure."
    ),
    Clip(
        "4. Couper le clip de la coque",
        "Forme de découpe de la pilule supprimée pendant la mesure."
    ),
    Secondary(
        "5. Couper secondaire, tertiaire, pastilles, coin, fusion",
        "Bulles et fond de fusion (flou gooey) non composés."
    ),
    Ticks(
        "6. Couper carillon, moments du jour, météo ponctuelle",
        "Couches ponctuelles au-dessus du contenu replié non composées."
    ),
    CardHost(
        "7. Couper carte préchauffée et poignée (pilule repliée)",
        "Sans effet carte ouverte ; au repos, plus de préchauffage."
    ),
    Ancestors(
        "8. Couper sink, anti-marquage et alpha racine",
        "Couches ancêtres de la coque en dessin direct, sans état lu."
    ),
    // BUG-020 (1.11.45) : bissection 1-8 sans chute (~59 dessins/s
    // partout). 9 vide tout le contenu dessiné sous les ancêtres
    // (coque à la même taille, gestes et cibles tactiles conservés) :
    // si ça tombe, la source est dans le contenu/coque ; si ça tient,
    // elle est dans le squelette ancêtre ou hors composition. 10 ne
    // compose plus rien dans la fenêtre île (vide, non tactile) : si
    // les dessins de la fenêtre tiennent encore, l'invalidation vient
    // de l'extérieur de la composition (fenêtre/système/service).
    ShellEmpty(
        "9. Couper la coque entière (vide, tactile conservé)",
        "Aucun contenu dessiné ; coque vide même taille, gestes actifs."
    ),
    WindowEmpty(
        "10. Couper la fenêtre île (non composée, non tactile)",
        "Île invisible pendant la mesure ; retour par les réglages."
    ),
    // BUG-020 (1.11.46) : coupure 9 mesurée (6 min 50 s écran
    // allumé, CPU 9,5 % d'un cœur, île principale 1,2 dessins/s
    // contre ~59,5 sans coupure) : la source est dans le contenu
    // dessiné collectivement, mais aucune coupure 1-8 seule ne
    // fait chuter. Audit hors 1-8 : la couche graphique de la
    // coque (translation/alpha/échelle, lit fusion/décalage/
    // largeur de la bulle secondaire même coupure 5 active),
    // l'île-widget composée fermée, le pulse sur carte, Face ID,
    // la pilule de bord, le fantôme de swap et le contenu
    // « bulle d'origine » n'étaient couverts par aucune coupure
    // 1-8, seulement par la 9. Les coupures 11-14 sont
    // cumulatives et partitionnent ce que la 9 retire : 11 =
    // coque principale seule vide (1+2+3+4+6+7+couche coque),
    // couches hors coque présentes ; 12 = inverse (5+île-widget+
    // pulse+Face ID+bord+fantôme), coque normale ; puis si la
    // coque est nommée, 13 = intérieur (1+6+7+bulle d'origine),
    // 14 = enveloppe (2+3+4+couche coque). 13+14 ≈ 11, 11+12 ≈ 9
    // (ancêtres et taille animée conservés comme en 9).
    ShellOnlyEmpty(
        "11. Cumulatif : coque principale seule vide",
        "1+2+3+4+6+7+couche coque ; hors-coque présent, tactile gardé."
    ),
    OutsideShell(
        "12. Cumulatif : couches hors coque coupées",
        "5+île-widget+pulse+Face ID+bord+fantôme ; coque normale."
    ),
    InnerContent(
        "13. Cumulatif : intérieur de la coque coupé",
        "1+6+7+bulle d'origine ; enveloppe et couche coque présentes."
    ),
    ShellEnvelope(
        "14. Cumulatif : enveloppe et couche de coque coupées",
        "2+3+4+couche coque ; contenu présent, position possiblement décalée."
    );

    val bit: Int get() = 1 shl ordinal
}

enum class BatterySurface(val label: String) {
    Island("Île"),
    StatsStrip("Bande de statistiques"),
    GestureZones("Zones de gestes"),
    Elements("Éléments flottants"),
    Panels("Panneaux")
}

/**
 * BUG-020 (consommation batterie élevée) : diagnostic local,
 * désactivé par défaut. Coupé, chaque point de mesure ne coûte
 * qu'une lecture de booléen volatil : aucun /proc, aucun nanoTime,
 * aucun écouteur de dessin, aucun minuteur, aucun réseau, aucune
 * écriture disque, aucune boucle d'images (seul le registre de
 * fenêtres, références faibles, reçoit un put aux add/remove/
 * updateLayout déjà existants). Activé depuis les options
 * développeur, il compte les réveils réels, le CPU par fil, les
 * dessins par surface et les durées des chemins chauds, pour
 * prouver avant/après sur l'appareil. Jamais de titre, texte ou
 * clé de notification ; seuls les noms de paquets des posts sont
 * comptés (32 max), et le rapport le dit. Mémoire seulement, perdu
 * au redémarrage, rien n'est conservé entre deux activations.
 */
object BatteryDiagnostics {

    @Volatile
    var enabled: Boolean = false
        private set

    // BUG-020 bissection : masque des coupures choisies, persisté,
    // effectif seulement diagnostic activé. La version est un état
    // Compose lu en composition par l'île : basculer un
    // interrupteur recompose l'île une fois, aucun coût par frame.
    @Volatile var bisectMask: Int = 0
        private set
    private val bisectVersion = mutableIntStateOf(0)

    // BUG-020 : bits primitifs internes des coupures cumulatives
    // 11-14, jamais persistés ni affichés : couche graphique de
    // la coque et couches hors coque (île-widget, pulse, Face
    // ID, pilule de bord, fantôme de swap), hors 1-8.
    const val BIT_SHELL_LAYER: Int = 1 shl 20
    const val BIT_OUTSIDE_SHELL: Int = 1 shl 21
    // BUG-020 (1.11.53) : bits fins de la partition croisée
    // coque x hors-coque. Mesure 1.11.52 : 11 (coque vide) et 12
    // (hors-coque coupé) tiennent tous deux ~60 surface/s, seule
    // la 9 chute : deux chemins qui entretiennent chacun la
    // boucle, ou un état partagé lu des deux côtés. 13/14
    // gardaient le hors-coque, donc ne subdivisaient rien. Ces
    // bits ne servent qu'aux segments automatiques croisés,
    // jamais persistés comme interrupteurs manuels.
    const val BIT_CUT_SECONDARY_EXTRAS: Int = 1 shl 22
    const val BIT_CUT_SECONDARY_BUBBLE: Int = 1 shl 23
    const val BIT_CUT_WIDGET_ISLAND: Int = 1 shl 24
    const val BIT_CUT_PULSE_FACE_EDGE: Int = 1 shl 25
    const val BIT_CUT_VISUALIZER: Int = 1 shl 26

    // BUG-020 (1.11.54) : second masque fin, segments automatiques
    // seulement, jamais persisté comme interrupteur manuel.
    // Mesure croisée 1.11.53 : D (couche coque seule, aucun
    // dessin) et J (pulse/Face ID/bord/fantôme seuls, coque vide)
    // tiennent seuls ~60 surface/s, CPU ~70 % d'un cœur, écritures
    // d'état ~1/s ; intérieur, contenu, secondaire, île-widget
    // chutent. Aucun des trois de J ne dessinait (0 exécution
    // pulse/Face ID/bord) : leur simple composition, ou le
    // squelette commun (taille animée, gestes, cibles, ancêtres),
    // entretient la boucle. Ces bits subdivisent D et J.
    @Volatile var bisectMask2: Int = 0
        private set
    const val BIT2_CUT_PULSE: Int = 1 shl 0
    const val BIT2_CUT_FACE_ID: Int = 1 shl 1
    const val BIT2_CUT_EDGE: Int = 1 shl 2
    const val BIT2_CUT_MAIN_GESTURES: Int = 1 shl 3
    const val BIT2_CUT_TOUCH_TARGETS: Int = 1 shl 4
    const val BIT2_CUT_COLLAPSED_LAYERS: Int = 1 shl 5
    const val BIT2_LAYER_CONSTANT: Int = 1 shl 6
    const val BIT2_SIZE_CONSTANT: Int = 1 shl 7
    const val BIT2_LAYER_ORIGIN_ONLY: Int = 1 shl 8
    const val BIT2_LAYER_SECONDARY_ONLY: Int = 1 shl 9
    const val BIT2_LAYER_GESTURE_ONLY: Int = 1 shl 10
    const val BIT2_CUT_HIDE_SINK: Int = 1 shl 11
    const val BIT2_CUT_OUTER_ALPHA: Int = 1 shl 12
    const val BIT2_CUT_BURN_IN: Int = 1 shl 13
    // BUG-020 (1.11.55) : subdivision pulse / présence de couche.
    // Mesure 1.11.54 : pulse seul (composé mais sans dessin, retour
    // anticipé) et couche coque constante (alpha 1, aucune lecture
    // d'état) tiennent chacun ~60 surface/s, CPU 58-66 % d'un cœur,
    // écritures ~1/s, taille animée coque exécutée 60/s dans les
    // deux cas ; squelette seul, Face ID seul et bord seul chutent.
    // Aucun mécanisme nommé dans le code : ces bits subdivisent la
    // composition du pulse pièce par pièce et le type de couche.
    const val BIT2_LAYER_EMPTY: Int = 1 shl 14
    const val BIT2_LAYER_ALPHA99: Int = 1 shl 15
    const val BIT2_LAYER_CLIP: Int = 1 shl 16
    const val BIT2_LAYER_SHADOW: Int = 1 shl 17
    const val BIT2_LAYER_TRANSLATION: Int = 1 shl 18
    const val BIT2_LAYER_SCALE: Int = 1 shl 19
    const val BIT2_LAYER_DRAWBEHIND: Int = 1 shl 20
    const val BIT2_PULSE_SIDE_EFFECT_ONLY: Int = 1 shl 21
    const val BIT2_PULSE_DISPOSABLE_ONLY: Int = 1 shl 22
    const val BIT2_PULSE_CLOSEZONE_ONLY: Int = 1 shl 23
    const val BIT2_PULSE_VISIBLE_ONLY: Int = 1 shl 24
    const val BIT2_PULSE_NO_SIDE_EFFECT: Int = 1 shl 25
    const val BIT2_PULSE_NO_CLOSEZONE: Int = 1 shl 26
    const val BIT2_PULSE_NO_VISIBLE: Int = 1 shl 27
    const val BIT2_SIBLING_BOX_EMPTY: Int = 1 shl 28
    const val BIT2_SIBLING_BOX_LAYER: Int = 1 shl 29
    const val BIT2_SIBLING_BOX_DRAW: Int = 1 shl 30

    /** Second masque effectif (0 diagnostic coupé), lu en composition. */
    fun bisectCuts2(): Int {
        bisectVersion.intValue
        return if (!enabled) 0 else bisectMask2
    }

    /** Coupures effectives (0 diagnostic coupé), lu en composition. */
    fun bisectCuts(): Int {
        bisectVersion.intValue
        if (!enabled) return 0
        var cuts = bisectMask
        if (cuts and BisectCut.ShellOnlyEmpty.bit != 0) {
            cuts = cuts or BisectCut.CollapsedContent.bit or
                BisectCut.ShellSurface.bit or BisectCut.Shadow.bit or
                BisectCut.Clip.bit or BisectCut.Ticks.bit or
                BisectCut.CardHost.bit or BIT_SHELL_LAYER
        }
        if (cuts and BisectCut.OutsideShell.bit != 0) {
            cuts = cuts or BisectCut.Secondary.bit or BIT_OUTSIDE_SHELL
        }
        if (cuts and BisectCut.InnerContent.bit != 0) {
            cuts = cuts or BisectCut.CollapsedContent.bit or
                BisectCut.Ticks.bit or BisectCut.CardHost.bit
        }
        if (cuts and BisectCut.ShellEnvelope.bit != 0) {
            cuts = cuts or BisectCut.ShellSurface.bit or
                BisectCut.Shadow.bit or BisectCut.Clip.bit or
                BIT_SHELL_LAYER
        }
        return cuts
    }

    fun bisectCutOn(cut: BisectCut): Boolean = bisectMask and cut.bit != 0

    fun setBisectCut(context: Context, cut: BisectCut, on: Boolean) {
        bisectMask = if (on) bisectMask or cut.bit else bisectMask and cut.bit.inv()
        prefs(context).edit().putInt("bisectMask", bisectMask).apply()
        bisectVersion.intValue++
    }

    fun clearBisectCuts(context: Context) {
        if (bisectMask == 0 && bisectMask2 == 0) return
        bisectMask = 0
        bisectMask2 = 0
        prefs(context).edit().putInt("bisectMask", 0).apply()
        bisectVersion.intValue++
    }

    private fun loadBisectCuts(context: Context) {
        bisectMask = prefs(context).getInt("bisectMask", 0) and
            ((1 shl BisectCut.entries.size) - 1)
        bisectVersion.intValue++
    }

    // BUG-076 : l'état activé et la durée choisie sont persistés.
    // Avant, tout vivait en mémoire : un redémarrage du processus
    // pendant le test (journal du 2026-12-21, processus relancé à
    // 10 h 49) retombait silencieusement à désactivé, compteurs
    // perdus, interrupteur mensonger. Maintenant le diagnostic
    // reprend tout seul, et le rapport dit honnêtement le nombre
    // de redémarrages et que les compteurs ne couvrent que la
    // fenêtre depuis le dernier.
    @Volatile var plannedDurationMinutes: Int = 0
        private set
    @Volatile var sessionStartedAtMs: Long = 0L
        private set
    @Volatile var processRestarts: Int = 0
        private set
    @Volatile var restoredAfterRestart: Boolean = false
        private set
    @Volatile var lastSessionExpired: Boolean = false
        private set

    // DEMANDE-020 : compteurs sauvegardés toutes les 2 minutes
    // (diagnostic activé seulement, une écriture SharedPreferences
    // bornée, coût négligeable) et repris après redémarrage sans
    // repartir de zéro. La fenêtre du rapport reste honnête :
    // elle couvre depuis le début de session, avec le trou du
    // processus mort dit dans le rapport.
    @Volatile var countersSavedAtMs: Long = 0L
        private set
    @Volatile var countersRestored: Boolean = false
        private set
    private var saveHandler: Handler? = null
    private var saveContext: Context? = null
    private val saveRunnable = object : Runnable {
        override fun run() {
            val context = saveContext ?: return
            if (!enabled) return
            saveCounters(context)
            saveHandler?.postDelayed(this, SAVE_INTERVAL_MS)
        }
    }

    private fun startPeriodicSave(context: Context) {
        saveContext = context.applicationContext
        val handler = saveHandler ?: Handler(Looper.getMainLooper())
            .also { saveHandler = it }
        handler.removeCallbacks(saveRunnable)
        handler.postDelayed(saveRunnable, SAVE_INTERVAL_MS)
    }

    private fun stopPeriodicSave() {
        saveHandler?.removeCallbacks(saveRunnable)
    }

    private fun namedCounters(): List<Pair<String, AtomicLong>> = listOf(
        "accessibilityEvents" to accessibilityEvents,
        "a11yScreenOff" to a11yScreenOff,
        "windowListReads" to windowListReads,
        "rootReads" to rootReads,
        "shadeReads" to shadeReads,
        "rankingReads" to rankingReads,
        "fullscreenReads" to fullscreenReads,
        "transferSamples" to transferSamples,
        "hotspotPolls" to hotspotPolls,
        "gestureRefreshes" to gestureRefreshes,
        "notificationPosts" to notificationPosts,
        "notificationRemovals" to notificationRemovals,
        "notificationReposts" to notificationReposts,
        "notificationCoalesced" to notificationCoalesced,
        "shadeCancels" to shadeCancels,
        "shadeRetries" to shadeRetries,
        "islandRecompositions" to islandRecompositions,
        "islandDraws" to islandDraws,
        "settingsRecompositions" to settingsRecompositions,
        "panelBuilds" to panelBuilds,
        "widgetBeats" to widgetBeats,
        "widgetRotations" to widgetRotations,
        "widgetDataSamples" to widgetDataSamples,
        "statsTicks" to statsTicks,
        "statsTextChanges" to statsTextChanges,
        "gestureRebuilds" to gestureRebuilds,
        "settingsEmissions" to settingsEmissions,
        "settingsParses" to settingsParses,
        "monitorWakeups" to monitorWakeups,
        "automationScans" to automationScans,
        "automationNodes" to automationNodes,
        "feedbackFrames" to feedbackFrames,
        "windowLayoutApplies" to windowLayoutApplies,
        "rootInvalidations" to rootInvalidations,
        "rootRequestLayouts" to rootRequestLayouts,
        "procCaptures" to procCaptures,
        "drawListenerCalls" to drawListenerCalls
    ) + IslandLayer.entries.map { layer ->
        "layer_${layer.name}" to layerFrames[layer.ordinal]
    } + AnimCandidate.entries.flatMap { candidate ->
        listOf(
            "anim_${candidate.name}" to animChanges[candidate.ordinal],
            "animFrozen_${candidate.name}" to
                animChangesFrozen[candidate.ordinal],
            "animUnfrozen_${candidate.name}" to
                animChangesUnfrozen[candidate.ordinal]
        )
    } + FrozenProbe.entries.flatMap { probe ->
        listOf(
            "probeCallsFrozen_${probe.name}" to
                probeCallsFrozen[probe.ordinal],
            "probeCallsUnfrozen_${probe.name}" to
                probeCallsUnfrozen[probe.ordinal],
            "probeChangesFrozen_${probe.name}" to
                probeChangesFrozen[probe.ordinal],
            "probeChangesUnfrozen_${probe.name}" to
                probeChangesUnfrozen[probe.ordinal]
        )
    } + listOf(
        "probeSideSeenFrozen" to probeSideSeenFrozen,
        "probeSideSeenUnfrozen" to probeSideSeenUnfrozen
    ) + LayerInput.entries.map { input ->
        // Ancienne sauvegarde sans ces clés : défaut 0, compatible.
        "layerInput_${input.name}" to layerInputChanges[input.ordinal]
    }

    private fun saveCounters(context: Context) {
        if (!enabled) return
        countersSavedAtMs = System.currentTimeMillis()
        val editor = prefs(context).edit()
            .putLong("countersSavedAtMs", countersSavedAtMs)
            .putLong("countersStartedAtMs", startedAtMs)
        namedCounters().forEach { (name, counter) ->
            editor.putLong("counter_$name", counter.get())
        }
        editor.putString("instanceRegistry", instanceRegistry.serialize())
        a11yOwn.forEachIndexed { i, c -> editor.putLong("a11yOwn_$i", c.get()) }
        a11yOther.forEachIndexed { i, c -> editor.putLong("a11yOther_$i", c.get()) }
        timedCounters.forEachIndexed { i, (_, counter) ->
            val snap = counter.snapshot()
            editor.putLong("timed_${i}_count", snap.count)
                .putLong("timed_${i}_totalNs", snap.totalNs)
                .putLong("timed_${i}_maxNs", snap.maxNs)
        }
        surfaceStats.forEach { (surface, stats) ->
            editor.putLong("surface_${surface.name}_draws", stats.draws.get())
                .putLong("surface_${surface.name}_layouts",
                    stats.updateLayouts.get())
                .putLong("surface_${surface.name}_drawsScreenOff",
                    stats.drawsScreenOff.get())
                .putLong("surface_${surface.name}_histLt16", stats.histLt16.get())
                .putLong("surface_${surface.name}_hist16To33", stats.hist16To33.get())
                .putLong("surface_${surface.name}_hist33To100", stats.hist33To100.get())
                .putLong("surface_${surface.name}_histGe100", stats.histGe100.get())
                .putLong("surface_${surface.name}_maxPerSecond", stats.maxDrawsPerSecond)
        }
        // BUG-020 : segments écran/CPU checkpointés avant écriture
        // (totaux complets), animations finies par nom borné.
        screenSegments.checkpoint(
            SystemClock.elapsedRealtime(), Process.getElapsedCpuTime()
        )
        val seg = screenSegments.snapshot(
            SystemClock.elapsedRealtime(), Process.getElapsedCpuTime()
        )
        editor.putLong("seg_screenOnMs", seg.screenOnMs)
            .putLong("seg_screenOffMs", seg.screenOffMs)
            .putLong("seg_screenUnknownMs", seg.screenUnknownMs)
            .putLong("seg_cpuOnMs", seg.cpuOnMs)
            .putLong("seg_cpuOffMs", seg.cpuOffMs)
            .putLong("seg_cpuUnknownMs", seg.cpuUnknownMs)
        editor.putString("windowInstances",
            windowTracker.checkpoint(SystemClock.elapsedRealtime()))
        finiteRegistry.counts().forEach { (name, pair) ->
            editor.putLong("finite_${name.name}_starts", pair.first)
                .putLong("finite_${name.name}_restarts", pair.second)
        }
        synchronized(topPackages) {
            editor.putString("topPackages",
                topPackages.entries.joinToString("\n") { "${it.key}\t${it.value}" })
        }
        editor.apply()
    }

    private fun loadCounters(context: Context): Boolean {
        val prefs = prefs(context)
        val savedAt = prefs.getLong("countersSavedAtMs", 0L)
        if (savedAt <= 0L) return false
        countersSavedAtMs = savedAt
        namedCounters().forEach { (name, counter) ->
            counter.set(prefs.getLong("counter_$name", 0L))
        }
        instanceRegistry.restore(
            prefs.getString("instanceRegistry", "") ?: "", savedAt)
        a11yOwn.forEachIndexed { i, c -> c.set(prefs.getLong("a11yOwn_$i", 0L)) }
        a11yOther.forEachIndexed { i, c ->
            c.set(prefs.getLong("a11yOther_$i", 0L))
        }
        timedCounters.forEachIndexed { i, (_, counter) ->
            counter.restore(TimedCounter.Snapshot(
                prefs.getLong("timed_${i}_count", 0L),
                prefs.getLong("timed_${i}_totalNs", 0L),
                prefs.getLong("timed_${i}_maxNs", 0L)
            ))
        }
        surfaceStats.forEach { (surface, stats) ->
            val aggregate = prefs.getLong("surface_${surface.name}_draws", 0L)
            stats.draws.set(aggregate)
            // BUG-020 : agrégat repris = « repris de sauvegarde » de la
            // réconciliation (le registre fenêtres repart vide, c'est
            // lui qui expliquait l'écart de 54 751 dessins en 1.11.30).
            stats.restoredDraws.set(aggregate)
            stats.updateLayouts.set(
                prefs.getLong("surface_${surface.name}_layouts", 0L))
            stats.drawsScreenOff.set(
                prefs.getLong("surface_${surface.name}_drawsScreenOff", 0L))
            stats.histLt16.set(prefs.getLong("surface_${surface.name}_histLt16", 0L))
            stats.hist16To33.set(prefs.getLong("surface_${surface.name}_hist16To33", 0L))
            stats.hist33To100.set(prefs.getLong("surface_${surface.name}_hist33To100", 0L))
            stats.histGe100.set(prefs.getLong("surface_${surface.name}_histGe100", 0L))
            stats.maxDrawsPerSecond =
                prefs.getLong("surface_${surface.name}_maxPerSecond", 0L)
        }
        // Segments : nouvelles clés optionnelles. Ancienne sauvegarde
        // sans segments = partielle étiquetée, temps inconnu explicite.
        if (prefs.contains("seg_screenOnMs")) {
            screenSegments.restoreTotals(
                prefs.getLong("seg_screenOnMs", 0L),
                prefs.getLong("seg_screenOffMs", 0L),
                prefs.getLong("seg_screenUnknownMs", 0L),
                prefs.getLong("seg_cpuOnMs", 0L),
                prefs.getLong("seg_cpuOffMs", 0L),
                prefs.getLong("seg_cpuUnknownMs", 0L)
            )
            screenPartialOldSave = false
        } else {
            screenSegments.restoreTotals(0L, 0L, 0L, 0L, 0L, 0L)
            val started = prefs.getLong("countersStartedAtMs", 0L)
            if (started > 0L && savedAt > started) {
                screenSegments.addUnknown(savedAt - started)
            }
            screenPartialOldSave = true
        }
        // Trou du processus mort : inconnu, jamais allumé ni éteint.
        val deadGapMs = System.currentTimeMillis() - savedAt
        if (deadGapMs > 0L) screenSegments.addUnknown(deadGapMs)
        finiteRegistry.restore(
            FiniteAnimationName.entries.associateWith { name ->
                prefs.getLong("finite_${name.name}_starts", 0L) to
                    prefs.getLong("finite_${name.name}_restarts", 0L)
            }
        )
        windowTracker.restore(
            prefs.getString("windowInstances", "") ?: "",
            SystemClock.elapsedRealtime()
        )
        // Les fenêtres vivantes du nouveau processus sont de nouvelles
        // instances : celles du checkpoint sont fermées à la reprise.
        synchronized(windows) {
            windows.values.forEach { entry ->
                entry.instanceId = windowTracker.born(
                    entry.roleLabel(), SystemClock.elapsedRealtime()
                )
            }
        }
        synchronized(topPackages) {
            topPackages.clear()
            prefs.getString("topPackages", "")?.lineSequence()
                ?.forEach { line ->
                    val parts = line.split("\t")
                    if (parts.size == 2) {
                        parts[1].toLongOrNull()?.let { topPackages[parts[0]] = it }
                    }
                }
        }
        val started = prefs.getLong("countersStartedAtMs", 0L)
        if (started > 0L) {
            startedAtMs = started
            startedElapsedMs = SystemClock.elapsedRealtime() -
                (System.currentTimeMillis() - started).coerceAtLeast(0L)
        }
        countersRestored = true
        return true
    }

    private const val SAVE_INTERVAL_MS = 120_000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(
            "battery_diagnostics", Context.MODE_PRIVATE)

    /** Reprend une session persistée après redémarrage du processus. */
    fun restore(context: Context) {
        loadBisectCuts(context)
        if (enabled) return
        val prefs = prefs(context)
        if (!prefs.getBoolean("enabled", false)) return
        plannedDurationMinutes = prefs.getInt("plannedMinutes", 0)
        sessionStartedAtMs = prefs.getLong("sessionStartedAtMs", 0L)
        if (plannedDurationMinutes > 0 && sessionStartedAtMs > 0L &&
            System.currentTimeMillis() - sessionStartedAtMs >
            plannedDurationMinutes * 60_000L
        ) {
            // Durée écoulée pendant que le processus était mort :
            // état honnête, pas de reprise fantôme.
            prefs.edit().putBoolean("enabled", false).apply()
            lastSessionExpired = true
            return
        }
        processRestarts = prefs.getInt("processRestarts", 0) + 1
        prefs.edit().putInt("processRestarts", processRestarts).apply()
        restoredAfterRestart = true
        enabled = true
        reset()
        loadCounters(context)
        startWriteTrace()
        startScreenTracking(context)
        startPeriodicSave(context)
        resumeAutoIfNeeded(context)
    }

    /** Arrête proprement si la durée choisie est écoulée. */
    fun checkExpiry(context: Context): Boolean {
        if (!enabled || plannedDurationMinutes <= 0 ||
            sessionStartedAtMs <= 0L) return false
        if (System.currentTimeMillis() - sessionStartedAtMs <=
            plannedDurationMinutes * 60_000L) return false
        lastSessionExpired = true
        updateEnabled(context, false)
        return true
    }

    fun sessionElapsedSeconds(): Long =
        if (sessionStartedAtMs <= 0L) elapsedSeconds()
        else ((System.currentTimeMillis() - sessionStartedAtMs) / 1000L)
            .coerceAtLeast(0L)

    private val accessibilityEvents = AtomicLong(0)
    // état/fenêtres/contenu/clic/clic long/autre × propre/autre
    private val a11yOwn = Array(6) { AtomicLong(0) }
    private val a11yOther = Array(6) { AtomicLong(0) }
    private val a11yScreenOff = AtomicLong(0)
    private val windowListReads = AtomicLong(0)
    private val rootReads = AtomicLong(0)
    private val shadeReads = AtomicLong(0)
    private val rankingReads = AtomicLong(0)
    private val fullscreenReads = AtomicLong(0)
    private val transferSamples = AtomicLong(0)
    private val hotspotPolls = AtomicLong(0)
    private val gestureRefreshes = AtomicLong(0)
    private val notificationPosts = AtomicLong(0)
    private val notificationRemovals = AtomicLong(0)
    private val notificationReposts = AtomicLong(0)
    private val notificationCoalesced = AtomicLong(0)
    private val shadeCancels = AtomicLong(0)
    private val shadeRetries = AtomicLong(0)
    private val islandRecompositions = AtomicLong(0)
    private val islandDraws = AtomicLong(0)
    private val layerFrames = Array(IslandLayer.entries.size) { AtomicLong(0) }
    private val layerInputChanges = Array(LayerInput.entries.size) { AtomicLong(0) }
    // Dernière valeur vue par entrée (fil principal seulement, les
    // lambdas de couche y tournent) ; NaN = jamais vue.
    private val layerInputLast = FloatArray(LayerInput.entries.size) { Float.NaN }
    private val layerInputMin = FloatArray(LayerInput.entries.size) { Float.NaN }
    private val layerInputMax = FloatArray(LayerInput.entries.size) { Float.NaN }
    private val settingsRecompositions = AtomicLong(0)
    private val panelBuilds = AtomicLong(0)
    private val widgetBeats = AtomicLong(0)
    private val widgetRotations = AtomicLong(0)
    private val widgetDataSamples = AtomicLong(0)
    private val statsTicks = AtomicLong(0)
    private val statsTextChanges = AtomicLong(0)
    private val gestureRebuilds = AtomicLong(0)
    private val settingsEmissions = AtomicLong(0)
    private val settingsParses = AtomicLong(0)
    private val monitorWakeups = AtomicLong(0)
    private val automationScans = AtomicLong(0)
    private val automationNodes = AtomicLong(0)
    private val feedbackFrames = AtomicLong(0)
    private val windowLayoutApplies = AtomicLong(0)
    // BUG-020 (1.11.45) : invalidations directes de la vue racine
    // de la fenêtre île (diagnostic seulement, un booléen lu sinon).
    private val rootInvalidations = AtomicLong(0)
    private val rootRequestLayouts = AtomicLong(0)
    // BUG-020 (1.11.52) : insets fenêtre et relais tactile
    // (onComputeInternalInsets), exemples horodatés bornés.
    private val snapshotFlowEmissions =
        Array(SnapshotFlowProbe.entries.size) { AtomicLong(0) }
    // BUG-020 (1.11.65) : compositions appliquées de l'île et
    // changements d'identité du layout appliqué. Avant le
    // correctif d'identité, chaque recomposition créait un layout
    // neuf écrit pendant la composition : les deux compteurs
    // montaient au rythme des frames pendant que les écritures
    // appliquées restaient basses. Après : compositions appliquées
    // rares au repos, identité seulement sur changement réel.
    private val overlayAppliedCompositions = AtomicLong(0)
    private val layoutIdentityChanges = AtomicLong(0)
    // BUG-020 (1.11.63) : candidats animation, changements exacts
    // de valeur, ventilés gel/hors gel, exemples bornés.
    private val animChanges =
        Array(AnimCandidate.entries.size) { AtomicLong(0) }
    private val animChangesFrozen =
        Array(AnimCandidate.entries.size) { AtomicLong(0) }
    private val animChangesUnfrozen =
        Array(AnimCandidate.entries.size) { AtomicLong(0) }
    private val animLast =
        FloatArray(AnimCandidate.entries.size) { Float.NaN }
    private val animMin =
        FloatArray(AnimCandidate.entries.size) { Float.NaN }
    private val animMax =
        FloatArray(AnimCandidate.entries.size) { Float.NaN }
    private val animExamples =
        Array(AnimCandidate.entries.size) { ArrayDeque<String>() }
    // BUG-020 (1.11.64) : sondes A-J branche gelée (voir
    // FrozenProbe), diagnostic seulement.
    private val probeCallsFrozen =
        Array(FrozenProbe.entries.size) { AtomicLong(0) }
    private val probeCallsUnfrozen =
        Array(FrozenProbe.entries.size) { AtomicLong(0) }
    private val probeChangesFrozen =
        Array(FrozenProbe.entries.size) { AtomicLong(0) }
    private val probeChangesUnfrozen =
        Array(FrozenProbe.entries.size) { AtomicLong(0) }
    private val probeLast =
        FloatArray(FrozenProbe.entries.size) { Float.NaN }
    private val probeLast2 =
        FloatArray(FrozenProbe.entries.size) { Float.NaN }
    private val probeMin =
        FloatArray(FrozenProbe.entries.size) { Float.NaN }
    private val probeMax =
        FloatArray(FrozenProbe.entries.size) { Float.NaN }
    private var probeColorLast: Long = Long.MIN_VALUE
    private val probeSideSeenFrozen = AtomicLong(0)
    private val probeSideSeenUnfrozen = AtomicLong(0)
    private val probeExamples =
        Array(FrozenProbe.entries.size) { ArrayDeque<String>() }
    // BUG-020 (1.11.64, phase 2) : buffer d'événements
    // horodatés corrélés à D (ShellSurface gelée). Amonts
    // suivis : J recomposition gelée, G/A/B changements, C
    // couche gelée, I changement flat/côté, écritures d'état
    // pendant gel, transitions de gel. Chaque D gelée est
    // classée par l'amont le plus proche dans les 50 ms
    // précédentes (ou aucun) ; anneau borné de séquences
    // amont → D, auteurs par pile échantillonnée bornée.
    // Diagnostic seulement, aucun réseau.
    private val corrKinds = listOf(
        "J recomposition", "G couleur", "A offset", "B taille",
        "C couche gelée", "I côté/flat", "écriture d'état",
        "transition de gel"
    )
    private val corrCounts = LongArray(corrKinds.size)
    private var corrNone = 0L
    private var corrTotalD = 0L
    private var corrLastAtMs = -1L
    private var corrLastKind = -1
    private var corrLastDetail = ""
    private var corrLastConsumed = true
    private var corrLastFrozenBranch: Boolean? = null
    private var corrWritesFrozen = 0L
    private val corrEvents = ArrayDeque<String>()
    private val corrAuthors = HashMap<String, Long>()

    private fun corrStamp(nowMs: Long): String {
        val rel = if (startedElapsedMs > 0L) {
            nowMs - startedElapsedMs
        } else nowMs
        return String.format(
            java.util.Locale.FRANCE, "t+%.3fs", rel / 1000f
        )
    }

    @Synchronized
    private fun corrPush(line: String) {
        corrEvents.addLast(line)
        while (corrEvents.size > 120) corrEvents.removeFirst()
    }

    @Synchronized
    private fun corrAuthor(kind: String, caller: String) {
        if (caller.isBlank()) return
        val key = kind + " ← " + caller
        val known = corrAuthors[key]
        if (known != null) corrAuthors[key] = known + 1
        else if (corrAuthors.size < 32) corrAuthors[key] = 1
    }

    /**
     * Amont horodaté. [record] faux = mise à jour de
     * corrélation seulement (événement fréquent type J ou
     * écriture, anneau échantillonné par l'appelant).
     */
    @Synchronized
    private fun corrUpstream(
        kindIndex: Int, detail: String, record: Boolean
    ) {
        if (!enabled) return
        val now = SystemClock.elapsedRealtime()
        corrLastAtMs = now
        corrLastKind = kindIndex
        corrLastDetail = detail
        corrLastConsumed = false
        if (record) {
            corrPush(corrStamp(now) + " amont " +
                corrKinds[kindIndex] + " : " + detail)
        }
    }

    /** D gelée : classe par amont le plus proche ≤ 50 ms. */
    @Synchronized
    private fun corrOnSurfaceDraw() {
        if (!enabled) return
        val now = SystemClock.elapsedRealtime()
        corrTotalD++
        val dt = if (corrLastAtMs >= 0L) now - corrLastAtMs else -1L
        if (corrLastKind >= 0 && dt in 0..50L) {
            corrCounts[corrLastKind]++
            if (!corrLastConsumed) {
                corrLastConsumed = true
                corrPush(corrStamp(now) + " D surface coque " +
                    "corrélée +" + dt + " ms après " +
                    corrKinds[corrLastKind] + " (" +
                    corrLastDetail + ")")
            }
        } else {
            corrNone++
        }
    }

    private fun corrSnapshot(): LongArray =
        corrCounts.copyOf() + longArrayOf(corrNone, corrTotalD)

    private val insetsApplied = AtomicLong(0)
    private val touchRelayComputes = AtomicLong(0)

    // Durées des chemins chauds (diagnostic activé seulement).
    val statsTickTime = TimedCounter()
    val windowListIpcTime = TimedCounter()
    val rootIpcTime = TimedCounter()
    val shadeIpcTime = TimedCounter()
    val rankingIpcTime = TimedCounter()
    val fullscreenIpcTime = TimedCounter()
    val fullscreenAnalysisTime = TimedCounter()
    val logRecordTime = TimedCounter()
    val logDiskWriteTime = TimedCounter()

    private val timedCounters: List<Pair<String, TimedCounter>> = listOf(
        "Ticks bande de statistiques (lecture + texte)" to statsTickTime,
        "Lecture IPC liste des fenêtres" to windowListIpcTime,
        "Lectures IPC racine (rootInActiveWindow / racine de fenêtre)" to rootIpcTime,
        "Lectures IPC volet (notifications actives)" to shadeIpcTime,
        "Lecture IPC classement (ranking)" to rankingIpcTime,
        "Plein écran : lecture IPC de la liste" to fullscreenIpcTime,
        "Plein écran : analyse de la liste partagée" to fullscreenAnalysisTime
    )

    private val topPackages = HashMap<String, Long>()

    @Volatile private var startedAtMs: Long = 0L
    @Volatile private var startedElapsedMs: Long = 0L
    @Volatile private var cpuBaselineMs: Long = -1L
    @Volatile private var mainCpuBaselineNs: Long = -1L
    @Volatile private var mainCpuThreadId: Long = -1L
    @Volatile private var threadBaseline: ThreadCpuSnapshot? = null

    // Coût propre du diagnostic, dit dans le rapport.
    private val procCaptures = AtomicLong(0)
    private val drawListenerCalls = AtomicLong(0)

    // BUG-020 outil de trace (demande Miai) : timeline par
    // seconde + écritures d'état Compose échantillonnées,
    // diagnostic activé seulement, anneaux bornés, aucun réseau.
    private val frameTrace = FrameTrace()
    private val stateWriteTrace = StateWriteTrace()
    private var writeObserverDispose: (() -> Unit)? = null

    // BUG-020 (1.11.50) : étiquettes lisibles d'états suspects.
    // La trace 1.11.49 ne donnait que des classes obfusquées
    // (u03 = MutableState générique, q03 = MutableFloatState,
    // décodées via le mapping R8 de la CI) et un écrivain
    // englobant (ensureCollapsedWindow). Les états suspects
    // s'enregistrent ici sous un nom lisible ; les autres sont
    // comptés par instance, type lisible et classe de valeur.
    private val stateLabels: MutableMap<Any, String> =
        Collections.synchronizedMap(WeakHashMap<Any, String>())

    fun labelState(name: String, state: Any) {
        // BUG-020 (1.11.51) : inconditionnel (clés faibles, borné
        // par les états vivants) — avant, un état créé avant
        // l'activation du diagnostic n'était jamais étiqueté.
        stateLabels[state] = name
    }

    private fun stateWriteKey(state: Any): String {
        stateLabels[state]?.let { return "état « $it »" }
        val type = when (state) {
            is MutableFloatState -> "Float"
            is MutableIntState -> "Int"
            is MutableLongState -> "Long"
            is SnapshotStateList<*> -> "liste"
            is State<*> -> {
                // BUG-020 (1.11.52) : type de valeur lisible même
                // obfusqué par R8 (mesure 1.11.51 décodée via le
                // mapping CI : dk0 = Dp, qz2 = PagerMeasureResult,
                // h03 = Pair, ur3 = Size, ko1 = InputMode). Les
                // tests de type survivent à l'obfuscation, pas les
                // noms de classes.
                val v = runCatching { state.value }.getOrNull()
                val valueClass = when (v) {
                    null -> "null"
                    is Dp -> "Dp"
                    is Size -> "Size"
                    is Pair<*, *> -> "Pair"
                    is InputMode -> "InputMode"
                    is Float -> "Float"
                    is Int -> "Int"
                    is Boolean -> "Boolean"
                    is Long -> "Long"
                    is String -> "String"
                    else -> v.javaClass.name.substringAfterLast('.')
                }
                "générique<$valueClass>"
            }
            else -> state.javaClass.name.substringAfterLast('.')
        }
        return type
    }

    private fun startWriteTrace() {
        if (writeObserverDispose != null) return
        val handle = Snapshot.registerGlobalWriteObserver { state ->
            if (!enabled) return@registerGlobalWriteObserver
            val now = SystemClock.elapsedRealtime()
            frameTrace.onStateWrite(now)
            val key = stateWriteKey(state)
            val sampledWrite = stateWriteTrace.onWrite(
                key, System.identityHashCode(state)
            )
            if (ShellGovernor.frozen != null) {
                // Phase 2 : écriture pendant gel = amont
                // candidat de D. Anneau échantillonné (8
                // premières puis 1/64), corrélation à chaque
                // écriture, auteur si pile échantillonnée.
                corrWritesFrozen++
                val record = corrWritesFrozen <= 8L ||
                    corrWritesFrozen % 64L == 0L
                corrUpstream(6, key, record)
            }
            if (sampledWrite) {
                // Pile profonde : jusqu'à 5 cadres de l'app, pour
                // nommer la vraie fonction écrivante, pas le
                // cadre englobant de composition.
                // BUG-020 (1.11.52) : en release R8 les noms de
                // classes de l'app sont obfusqués, l'ancien filtre
                // « com.agupta07505 » ne gardait aucun cadre :
                // aucun écrivain n'était jamais affiché. On exclut
                // les cadres connus (Compose, Kotlin, Android,
                // diagnostic) et on garde les autres, obfusqués
                // mais comptés et corrélables au mapping R8 du run.
                val caller = sampledCaller()
                stateWriteTrace.recordCaller(key, caller)
                if (ShellGovernor.frozen != null) {
                    corrAuthor("écriture d'état " + key, caller)
                }
            }
        }
        writeObserverDispose = { handle.dispose() }
    }

    private fun stopWriteTrace() {
        writeObserverDispose?.invoke()
        writeObserverDispose = null
    }

    /**
     * Pile échantillonnée lisible autant que possible : cadres
     * hors Compose/Kotlin/Android/diagnostic, 5 max, joints par
     * « ← ». En release les noms sont obfusqués mais stables dans
     * le build et décodables via le mapping R8 du run CI.
     */
    private fun sampledCaller(): String =
        Throwable().stackTrace
            .filter { frame ->
                val c = frame.className
                !c.startsWith("androidx.compose") &&
                    !c.startsWith("androidx.lifecycle") &&
                    !c.startsWith("kotlin") &&
                    !c.startsWith("kotlinx") &&
                    !c.startsWith("java.") &&
                    !c.startsWith("android.") &&
                    !c.startsWith("com.android") &&
                    !c.contains("BatteryDiagnostics") &&
                    !c.contains("FrameTrace") &&
                    !c.contains("OverlayComposeView")
            }
            .take(5)
            .joinToString(" ← ") { frame ->
                frame.className.substringAfterLast('.') +
                    "." + frame.methodName
            }

    // BUG-020 (1.11.52) : exemples d'événements bornés et
    // horodatés (t+ relatif au début de session), piles
    // échantillonnées comptées pour invalidate/requestLayout
    // racine, insets et relais tactile. Diagnostic seulement.
    private val eventExamples = ArrayDeque<String>()
    private val invalidateCallers = HashMap<String, Long>()
    private val requestLayoutCallers = HashMap<String, Long>()

    @Synchronized
    private fun recordExample(kind: String, detail: String) {
        val rel = if (startedElapsedMs > 0L) {
            (SystemClock.elapsedRealtime() - startedElapsedMs) / 1000L
        } else 0L
        eventExamples.addLast("t+${rel}s $kind : $detail")
        while (eventExamples.size > 40) eventExamples.removeFirst()
    }

    @Synchronized
    private fun recordSampledCaller(
        map: HashMap<String, Long>, caller: String
    ) {
        if (caller.isBlank()) return
        val known = map[caller]
        if (known != null) map[caller] = known + 1
        else if (map.size < 24) map[caller] = 1
        else map["(autres piles)"] = (map["(autres piles)"] ?: 0L) + 1
    }

    fun onInsetsApplied() {
        if (!enabled) return
        val n = insetsApplied.incrementAndGet()
        if (n == 1L || n % 60L == 0L) {
            recordExample("insets fenêtre", "application n°$n")
        }
    }

    fun onTouchRelayCompute() {
        if (!enabled) return
        val n = touchRelayComputes.incrementAndGet()
        if (n == 1L || n % 60L == 0L) {
            recordExample(
                "relais tactile",
                "onComputeInternalInsets n°$n"
            )
        }
    }


    // ----------------------------------------------------------------
    // BUG-020 (1.11.52) : bissection automatique séquentielle.
    // Un bouton, chaque coupure tour à tour en segments bornés
    // (stabilisation exclue + mesure), journal par segment,
    // pause écran éteint (aucun minuteur écran éteint : reprise
    // par le watcher d'écran), arrêt propre sur urgence ou
    // désactivation, reprise après redémarrage du processus,
    // retour automatique au comportement normal. Tactile jamais
    // coupé sauf le segment coupure 10 déjà existant (fenêtre non
    // composée, retour automatique au segment suivant).
    // ----------------------------------------------------------------
    val autoRunningState = mutableStateOf(false)
    val autoStatusState = mutableStateOf("")
    private val autoResults = mutableListOf<AutoBisectResult>()
    private var autoIndex = 0
    private var autoMeasuring = false
    private var autoPhaseEndsAtMs = 0L
    private var autoPausedAtMs = 0L
    private var autoContext: Context? = null
    private var autoHandler: Handler? = null
    private var autoStart: AutoSnapshot? = null
    private var autoNote = ""

    private data class AutoSnapshot(
        val atMs: Long,
        val islandDraws: Long,
        val surfaceDraws: Long,
        val cpuMs: Long,
        val secondary: Long,
        val shell: Long,
        val widthChanges: Long,
        val stateWrites: Long,
        val rootInv: Long,
        val rootReq: Long,
        val a11y: Long,
        val insets: Long,
        val relay: Long,
        val writers: Map<String, Long>,
        val layers: LongArray
    )

    private fun autoSnapshot(): AutoSnapshot {
        val (totalWrites, entries) = stateWriteTrace.snapshot()
        return AutoSnapshot(
            atMs = SystemClock.elapsedRealtime(),
            islandDraws = islandDraws.get(),
            surfaceDraws = surfaceStats.getValue(BatterySurface.Island)
                .draws.get(),
            cpuMs = Process.getElapsedCpuTime(),
            secondary = layerFrames[IslandLayer.Secondary.ordinal].get(),
            shell = layerFrames[IslandLayer.Shell.ordinal].get(),
            widthChanges = listOf(
                LayerInput.ShellLayoutWidthPx,
                LayerInput.SecondaryLayoutWidthPx,
                LayerInput.BackdropLayoutWidthPx,
                LayerInput.EdgeLayoutWidthPx,
                LayerInput.PulseLayoutWidthPx
            ).sumOf { layerInputChanges[it.ordinal].get() },
            stateWrites = totalWrites,
            rootInv = rootInvalidations.get(),
            rootReq = rootRequestLayouts.get(),
            a11y = accessibilityEvents.get(),
            insets = insetsApplied.get(),
            relay = touchRelayComputes.get(),
            writers = entries.associate { it.first to it.second.writes },
            layers = LongArray(layerFrames.size) { layerFrames[it].get() }
        )
    }

    private val autoTick = object : Runnable {
        override fun run() {
            if (!autoRunningState.value) return
            val context = autoContext ?: return
            if (!enabled) {
                stopAutoBisect(context, "diagnostic désactivé")
                return
            }
            if (com.agupta07505.smartisland.data.EmergencyStop
                    .isStopped(context)
            ) {
                stopAutoBisect(context, "arrêt d'urgence")
                return
            }
            if (screenOnNow() == false) {
                // Pause nette : aucun minuteur écran éteint, le
                // watcher d'écran relancera à l'allumage.
                if (autoPausedAtMs == 0L) {
                    autoPausedAtMs = SystemClock.elapsedRealtime()
                    autoStatusState.value =
                        "En pause (écran éteint) — reprise automatique " +
                            "à l'allumage, segment " +
                            "${autoIndex + 1}/" +
                            "${AutoBisectPlan.segments().size}"
                    recordExample("bissection auto", "pause écran éteint")
                }
                return
            }
            val now = SystemClock.elapsedRealtime()
            val remaining = ((autoPhaseEndsAtMs - now) / 1000L)
                .coerceAtLeast(0L)
            val segment = AutoBisectPlan.segments()
                .getOrNull(autoIndex) ?: run {
                finishAutoBisect(context)
                return
            }
            autoStatusState.value =
                "Segment ${autoIndex + 1}/" +
                    "${AutoBisectPlan.segments().size} : " +
                    "${segment.label} — " +
                    (if (autoMeasuring) "mesure" else "stabilisation") +
                    ", encore ~${remaining} s. Écran allumé, ne " +
                    "touchez pas l'île."
            if (now >= autoPhaseEndsAtMs) {
                if (!autoMeasuring) {
                    autoMeasuring = true
                    autoStart = autoSnapshot()
                    autoPhaseEndsAtMs = now +
                        AutoBisectPlan.MEASURE_SECONDS * 1000L
                    recordExample(
                        "bissection auto",
                        "mesure segment ${autoIndex + 1} " +
                            "« ${segment.label} »"
                    )
                } else {
                    completeAutoSegment(context, segment)
                    return
                }
            }
            autoHandler?.postDelayed(this, 1000L)
        }
    }

    fun startAutoBisect(context: Context) {
        val app = context.applicationContext
        if (autoRunningState.value) return
        if (!enabled) updateEnabled(app, true, 0)
        autoResults.clear()
        autoIndex = 0
        autoNote = ""
        autoContext = app
        autoRunningState.value = true
        prefs(app).edit().putBoolean("autoActive", true)
            .putString("autoResults", "").apply()
        recordExample("bissection auto", "lancement mesure automatique")
        applyAutoSegment(app)
    }

    /** Reprise après redémarrage : segment courant recommencé. */
    fun resumeAutoIfNeeded(context: Context) {
        val app = context.applicationContext
        if (autoRunningState.value || !enabled) return
        val prefs = prefs(app)
        if (!prefs.getBoolean("autoActive", false)) return
        autoResults.clear()
        prefs.getString("autoResults", "").orEmpty()
            .lines().filter { it.isNotBlank() }
            .mapNotNull { AutoBisectResult.decode(it) }
            .forEach { autoResults += it }
        autoIndex = autoResults.size
        autoContext = app
        if (autoIndex >= AutoBisectPlan.segments().size) {
            finishAutoBisect(app)
            return
        }
        autoRunningState.value = true
        autoNote = "repris après redémarrage du processus, " +
            "segment recommencé"
        recordExample(
            "bissection auto",
            "reprise après redémarrage au segment ${autoIndex + 1}"
        )
        applyAutoSegment(app)
    }

    private fun applyAutoSegment(context: Context) {
        val segment = AutoBisectPlan.segments().getOrNull(autoIndex)
            ?: run { finishAutoBisect(context); return }
        bisectMask = segment.mask
        bisectMask2 = segment.mask2
        prefs(context).edit().putInt("bisectMask", bisectMask).apply()
        bisectVersion.intValue++
        if (segment.withoutDrawListener) detachDrawListeners()
        else attachDrawListeners()
        autoMeasuring = false
        autoStart = null
        autoPausedAtMs = 0L
        autoPhaseEndsAtMs = SystemClock.elapsedRealtime() +
            AutoBisectPlan.SETTLE_SECONDS * 1000L
        autoStatusState.value =
            "Segment ${autoIndex + 1}/" +
                "${AutoBisectPlan.segments().size} : ${segment.label}"
        val handler = autoHandler ?: Handler(Looper.getMainLooper())
            .also { autoHandler = it }
        handler.removeCallbacks(autoTick)
        handler.postDelayed(autoTick, 250L)
    }

    private fun completeAutoSegment(
        context: Context, segment: AutoBisectPlan.Segment
    ) {
        val start = autoStart
        val end = autoSnapshot()
        if (start != null) {
            val seconds = ((end.atMs - start.atMs) / 1000.0)
                .coerceAtLeast(1.0)
            fun rate(delta: Long) = delta / seconds
            val writerDeltas = end.writers.mapValues { (k, v) ->
                v - (start.writers[k] ?: 0L)
            }.filter { it.value > 0L }
                .entries.sortedByDescending { it.value }.take(4)
                .joinToString(" ; ") { "${it.key} ${it.value}" }
            val topLayers = IslandLayer.entries
                .map { it.label to (end.layers[it.ordinal] -
                    start.layers[it.ordinal]) }
                .filter { it.second > 0L }
                .sortedByDescending { it.second }.take(5)
                .joinToString(" ; ") {
                    "${it.first} " + String.format(java.util.Locale.FRANCE, "%.1f", it.second / seconds) + "/s"
                }
            autoResults += AutoBisectResult(
                label = segment.label,
                measureSeconds = seconds,
                islandDrawsPerSecond =
                    rate(end.islandDraws - start.islandDraws),
                surfaceDrawsPerSecond =
                    rate(end.surfaceDraws - start.surfaceDraws),
                cpuPercentOfCore =
                    (end.cpuMs - start.cpuMs) / (seconds * 10.0),
                secondaryExecPerSecond =
                    rate(end.secondary - start.secondary),
                shellExecPerSecond = rate(end.shell - start.shell),
                widthChangesPerSecond =
                    rate(end.widthChanges - start.widthChanges),
                stateWritesPerSecond =
                    rate(end.stateWrites - start.stateWrites),
                rootInvalidatesPerSecond =
                    rate(end.rootInv - start.rootInv),
                rootRequestLayoutsPerSecond =
                    rate(end.rootReq - start.rootReq),
                accessibilityEventsPerSecond =
                    rate(end.a11y - start.a11y),
                insetsPerSecond = rate(end.insets - start.insets),
                touchRelayPerSecond = rate(end.relay - start.relay),
                topWriters = writerDeltas,
                note = autoNote,
                topLayers = topLayers
            )
            autoNote = ""
            prefs(context).edit().putString(
                "autoResults",
                autoResults.joinToString("\n") { it.encode() }
            ).apply()
            recordExample(
                "bissection auto",
                "segment ${autoIndex + 1} terminé : " +
                    "${autoResults.last().surfaceDrawsPerSecond} " +
                    "surface/s, CPU " +
                    "${autoResults.last().cpuPercentOfCore} % d'un cœur"
            )
        }
        autoIndex++
        if (autoIndex >= AutoBisectPlan.segments().size) {
            finishAutoBisect(context)
        } else {
            applyAutoSegment(context)
        }
    }

    private fun finishAutoBisect(context: Context) {
        autoRunningState.value = false
        autoHandler?.removeCallbacks(autoTick)
        bisectMask = 0
        bisectMask2 = 0
        prefs(context).edit().putInt("bisectMask", 0)
            .putBoolean("autoActive", false).apply()
        bisectVersion.intValue++
        if (enabled) attachDrawListeners()
        autoStatusState.value =
            "Mesure automatique terminée (${autoResults.size} " +
                "segments) : comportement normal restauré. " +
                "Copiez le rapport Markdown."
        recordExample("bissection auto", "terminée, retour au normal")
        saveCounters(context)
    }

    fun stopAutoBisect(context: Context, reason: String) {
        if (!autoRunningState.value) return
        autoNote = "arrêt : $reason"
        recordExample("bissection auto", "arrêt propre : $reason")
        finishAutoBisect(context.applicationContext)
        autoStatusState.value =
            "Mesure automatique arrêtée ($reason) : comportement " +
                "normal restauré, ${autoResults.size} segment(s) " +
                "conservé(s) dans le rapport."
    }

    /** Appelé par le watcher d'écran (diagnostic activé). */
    private fun onAutoScreenChanged(interactive: Boolean) {
        if (!autoRunningState.value) return
        val context = autoContext ?: return
        if (!interactive) {
            if (autoPausedAtMs == 0L) {
                autoPausedAtMs = SystemClock.elapsedRealtime()
            }
            autoHandler?.removeCallbacks(autoTick)
            autoStatusState.value =
                "En pause (écran éteint) — reprise automatique à " +
                    "l'allumage."
        } else if (autoPausedAtMs > 0L) {
            val pausedMs = SystemClock.elapsedRealtime() - autoPausedAtMs
            autoPausedAtMs = 0L
            // Le temps éteint ne compte ni en stabilisation ni en
            // mesure ; la fenêtre de mesure est décalée d'autant
            // et le segment le dit dans sa note.
            autoPhaseEndsAtMs += pausedMs
            autoStart = autoStart?.copy(
                atMs = autoStart!!.atMs + pausedMs
            )
            autoNote = "pause écran éteint de " +
                "${pausedMs / 1000L} s : durée exclue, " +
                "compteurs écran éteint inclus"
            recordExample(
                "bissection auto",
                "reprise après ${pausedMs / 1000L} s écran éteint"
            )
            autoHandler?.removeCallbacks(autoTick)
            autoHandler?.postDelayed(autoTick, 250L)
        }
    }

    fun autoResultsSnapshot(): List<AutoBisectResult> =
        autoResults.toList()

    /** Résultats persistés, relus pour le rapport après redémarrage. */
    fun loadAutoResults(context: Context) {
        if (autoResults.isNotEmpty() || autoRunningState.value) return
        prefs(context).getString("autoResults", "").orEmpty()
            .lines().filter { it.isNotBlank() }
            .mapNotNull { AutoBisectResult.decode(it) }
            .forEach { autoResults += it }
    }

    fun updateEnabled(context: Context, value: Boolean,
                      durationMinutes: Int = plannedDurationMinutes) {
        loadBisectCuts(context)
        if (value && !enabled) {
            enabled = true
            plannedDurationMinutes = durationMinutes.coerceAtLeast(0)
            sessionStartedAtMs = System.currentTimeMillis()
            processRestarts = 0
            restoredAfterRestart = false
            lastSessionExpired = false
            prefs(context).edit()
                .putBoolean("enabled", true)
                .putInt("plannedMinutes", plannedDurationMinutes)
                .putLong("sessionStartedAtMs", sessionStartedAtMs)
                .putInt("processRestarts", 0)
                .apply()
            countersRestored = false
            countersSavedAtMs = 0L
                screenPartialOldSave = false
            reset()
            startWriteTrace()
            startScreenTracking(context)
            saveCounters(context)
            startPeriodicSave(context)
        } else if (!value && enabled) {
            stopAutoBisect(context, "diagnostic désactivé")
            saveCounters(context)
            enabled = false
            stopWriteTrace()
            stopScreenTracking()
            stopPeriodicSave()
            detachDrawListeners()
            prefs(context).edit().putBoolean("enabled", false).apply()
        } else if (value && enabled &&
            durationMinutes != plannedDurationMinutes) {
            plannedDurationMinutes = durationMinutes.coerceAtLeast(0)
            prefs(context).edit()
                .putInt("plannedMinutes", plannedDurationMinutes).apply()
        }
    }

    fun reset() {
        listOf(accessibilityEvents, a11yScreenOff, windowListReads, rootReads,
            shadeReads, rankingReads, fullscreenReads, transferSamples, hotspotPolls,
            gestureRefreshes, notificationPosts, notificationRemovals,
            notificationReposts, notificationCoalesced, shadeCancels, shadeRetries,
            islandRecompositions, islandDraws, settingsRecompositions, panelBuilds,
            widgetBeats, widgetRotations, widgetDataSamples, statsTicks, statsTextChanges,
            gestureRebuilds, settingsEmissions, settingsParses, monitorWakeups,
            automationScans, automationNodes, feedbackFrames, windowLayoutApplies,
            rootInvalidations, rootRequestLayouts, insetsApplied,
            *snapshotFlowEmissions,
            overlayAppliedCompositions, layoutIdentityChanges,
            touchRelayComputes, procCaptures, drawListenerCalls
        ).forEach { it.set(0) }
        layerFrames.forEach { it.set(0) }
        animChanges.forEach { it.set(0) }
        animChangesFrozen.forEach { it.set(0) }
        animChangesUnfrozen.forEach { it.set(0) }
        // Dernière valeur conservée : 0 changement avec une valeur
        // connue écarte le candidat, sans exiger une émission.
        for (i in animLast.indices) {
            animMin[i] = animLast[i]
            animMax[i] = animLast[i]
            synchronized(animExamples[i]) { animExamples[i].clear() }
        }
        probeCallsFrozen.forEach { it.set(0) }
        probeCallsUnfrozen.forEach { it.set(0) }
        probeChangesFrozen.forEach { it.set(0) }
        probeChangesUnfrozen.forEach { it.set(0) }
        probeLast.fill(Float.NaN)
        probeLast2.fill(Float.NaN)
        probeMin.fill(Float.NaN)
        probeMax.fill(Float.NaN)
        probeColorLast = Long.MIN_VALUE
        probeSideSeenFrozen.set(0)
        probeSideSeenUnfrozen.set(0)
        probeExamples.forEach { synchronized(it) { it.clear() } }
        synchronized(this) {
            corrCounts.fill(0L)
            corrNone = 0L
            corrTotalD = 0L
            corrLastAtMs = -1L
            corrLastKind = -1
            corrLastDetail = ""
            corrLastConsumed = true
            corrLastFrozenBranch = null
            corrWritesFrozen = 0L
            corrEvents.clear()
            corrAuthors.clear()
        }
        layerInputChanges.forEach { it.set(0) }
        layerInputLast.fill(Float.NaN)
        layerInputMin.fill(Float.NaN)
        layerInputMax.fill(Float.NaN)
        synchronized(secondaryInstances) { secondaryInstances.clear() }
        a11yOwn.forEach { it.set(0) }
        a11yOther.forEach { it.set(0) }
        timedCounters.forEach { it.second.reset() }
        logRecordTime.reset()
        logDiskWriteTime.reset()
        surfaceStats.values.forEach { it.reset() }
        // Sans perdre les animations en cours : compteurs à zéro,
        // instances courantes toujours comptées, durées reparties.
        ambientRegistry.reset(SystemClock.elapsedRealtime())
        finiteRegistry.reset()
        frameTrace.reset()
        stateWriteTrace.reset()
        synchronized(this) {
            eventExamples.clear()
            invalidateCallers.clear()
            requestLayoutCallers.clear()
        }
        instanceRegistry.reset()
        ambientInstanceIds.clear()
        // Segments repartis à zéro ; si le watcher tourne déjà (reset
        // en cours de session), le segment rouvre sur l'état réel.
        val watcherOn = screenWatcher?.interactive
        screenSegments.reset()
        if (enabled && watcherOn != null) {
            screenSegments.start(
                SystemClock.elapsedRealtime(), Process.getElapsedCpuTime(), watcherOn
            )
        }
        synchronized(windows) {
            // Rebaser naissance et attachement écran-allumé : les
            // durées du rapport couvrent la fenêtre de mesure.
            val nowElapsed = SystemClock.elapsedRealtime()
            windows.values.forEach {
                it.lastDrawNs = 0L
                it.draws.set(0)
                it.drawsScreenOff.set(0)
                it.bornElapsedMs = nowElapsed
                it.screenOnMs = 0L
                it.screenOnSinceElapsedMs =
                    if (watcherOn == true) nowElapsed else -1L
            }
            retiredWindows.clear()
            retiredOverflow.clear()
        }
        windowTracker.reset(SystemClock.elapsedRealtime(), watcherOn)
        if (enabled) {
            synchronized(windows) {
                windows.values.forEach { entry ->
                    if (entry.instanceId < 0L) {
                        entry.instanceId = windowTracker.born(
                            entry.roleLabel(), SystemClock.elapsedRealtime()
                        )
                    }
                }
            }
        }
        synchronized(topPackages) { topPackages.clear() }
        startedAtMs = System.currentTimeMillis()
        startedElapsedMs = SystemClock.elapsedRealtime()
        cpuBaselineMs = Process.getElapsedCpuTime()
        // Même fil à la lecture qu'à la base, sinon indisponible.
        mainCpuThreadId = Thread.currentThread().id
        mainCpuBaselineNs = Debug.threadCpuTimeNanos()
        // Base CPU par fil : /proc lu seulement diagnostic activé.
        threadBaseline = if (enabled) captureThreads() else null
        if (enabled) attachDrawListeners()
    }

    private fun captureThreads(): ThreadCpuSnapshot? {
        procCaptures.incrementAndGet()
        return ThreadCpuReader.capture()
    }

    /**
     * Chronomètre [block] dans [counter], diagnostic activé seulement.
     * Coupé, sort avant tout nanoTime : seul le booléen volatil est lu.
     */
    inline fun <T> timed(counter: TimedCounter, block: () -> T): T {
        if (!enabled) return block()
        val start = System.nanoTime()
        try {
            return block()
        } finally {
            counter.record(System.nanoTime() - start)
        }
    }

    fun onAccessibilityEvent() { if (enabled) accessibilityEvents.incrementAndGet() }

    fun onAccessibilityEvent(eventType: Int, ownPackage: Boolean, screenOn: Boolean) {
        if (!enabled) return
        accessibilityEvents.incrementAndGet()
        if (!screenOn) a11yScreenOff.incrementAndGet()
        val index = when (eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> 0
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> 1
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> 2
            AccessibilityEvent.TYPE_VIEW_CLICKED -> 3
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> 4
            else -> 5
        }
        (if (ownPackage) a11yOwn else a11yOther)[index].incrementAndGet()
    }

    fun onWindowListRead() { if (enabled) windowListReads.incrementAndGet() }
    fun onRootRead() { if (enabled) rootReads.incrementAndGet() }
    fun onShadeRead() { if (enabled) shadeReads.incrementAndGet() }
    fun onRankingRead() { if (enabled) rankingReads.incrementAndGet() }
    fun onFullscreenRead() { if (enabled) fullscreenReads.incrementAndGet() }
    fun onTransferSample() { if (enabled) transferSamples.incrementAndGet() }
    fun onHotspotPoll() { if (enabled) hotspotPolls.incrementAndGet() }
    fun onGestureRefresh() { if (enabled) gestureRefreshes.incrementAndGet() }

    fun onNotificationPost(packageName: String? = null, repost: Boolean = false) {
        if (!enabled) return
        frameTrace.onNotification(SystemClock.elapsedRealtime())
        notificationPosts.incrementAndGet()
        if (repost) notificationReposts.incrementAndGet()
        if (!packageName.isNullOrBlank()) synchronized(topPackages) {
            val key = when {
                topPackages.containsKey(packageName) -> packageName
                topPackages.size < MAX_TOP_PACKAGES -> packageName
                else -> OTHER_PACKAGE
            }
            topPackages[key] = (topPackages[key] ?: 0L) + 1L
        }
    }

    fun onNotificationRemoval() { if (enabled) notificationRemovals.incrementAndGet() }
    fun onNotificationCoalesced() { if (enabled) notificationCoalesced.incrementAndGet() }
    fun onShadeCancel() { if (enabled) shadeCancels.incrementAndGet() }
    fun onShadeRetry() { if (enabled) shadeRetries.incrementAndGet() }
    fun onIslandRecomposition() { if (enabled) islandRecompositions.incrementAndGet() }
    fun onSnapshotFlowEmission(probe: SnapshotFlowProbe) {
        if (enabled) snapshotFlowEmissions[probe.ordinal].incrementAndGet()
    }
    /** Composition de l'île appliquée (SideEffect), diagnostic seulement. */
    fun onOverlayCompositionApplied(layoutIdentityChanged: Boolean) {
        if (!enabled) return
        overlayAppliedCompositions.incrementAndGet()
        if (layoutIdentityChanged) layoutIdentityChanges.incrementAndGet()
    }
    /**
     * BUG-020 (1.11.63) : valeur courante d'une animation candidate,
     * émise par snapshotFlow (observe, ne demande aucune frame).
     * Compteurs et exemples diagnostic seulement ; hors diagnostic,
     * seule la dernière valeur est retenue (une écriture par
     * changement réel, collecteurs permanents comme les sondes
     * 1.11.61, pour ne pas rater l'activation du diagnostic).
     * Première observation = base, pas un changement.
     */
    fun onAnimCandidate(candidate: AnimCandidate, value: Float) {
        val ord = candidate.ordinal
        val previous = animLast[ord]
        animLast[ord] = value
        if (!enabled) return
        if (animMin[ord].isNaN() || value < animMin[ord]) {
            animMin[ord] = value
        }
        if (animMax[ord].isNaN() || value > animMax[ord]) {
            animMax[ord] = value
        }
        if (previous.isNaN() || value == previous) return
        val frozenNow = ShellGovernor.frozen != null
        animChanges[ord].incrementAndGet()
        if (frozenNow) animChangesFrozen[ord].incrementAndGet()
        else animChangesUnfrozen[ord].incrementAndGet()
        synchronized(animExamples[ord]) {
            if (animExamples[ord].size >= 8) {
                animExamples[ord].removeFirst()
            }
            val atSeconds = if (startedElapsedMs > 0L) {
                (SystemClock.elapsedRealtime() - startedElapsedMs) / 1000L
            } else 0L
            animExamples[ord].addLast(
                "t+${atSeconds}s valeur=" +
                    String.format(java.util.Locale.FRANCE, "%.4f", value) +
                    if (frozenNow) " (gel)" else " (hors gel)"
            )
        }
    }

    /**
     * BUG-020 (1.11.64) : observation composition des sondes
     * A/B/G/I/J. Appelée à chaque exécution de
     * islandPillSurface ; diagnostic coupé, un booléen lu.
     * A/B seulement en branche gelée (NaN hors gel). Une
     * composition abandonnée peut compter : J mesure des
     * exécutions de fonction, pas des frames présentées.
     */
    fun onPillSurfaceComposition(
        frozenBranch: Boolean,
        offsetXDp: Float,
        offsetYDp: Float,
        widthDp: Float,
        heightDp: Float,
        colorBits: Long,
        sideNonNull: Boolean
    ) {
        if (!enabled) return
        probeCall(FrozenProbe.JRecomposition, frozenBranch)
        if (corrLastFrozenBranch != frozenBranch) {
            val first = corrLastFrozenBranch == null
            corrLastFrozenBranch = frozenBranch
            if (!first) {
                corrUpstream(7,
                    if (frozenBranch) "entrée en gel"
                    else "sortie de gel", true)
            }
        }
        if (frozenBranch) {
            // J amont : corrélation à chaque recomposition,
            // anneau et pile échantillonnés (8 premières puis
            // 1/64) pour ne pas noyer ni coûter à 60/s.
            val jCount = probeCallsFrozen[
                FrozenProbe.JRecomposition.ordinal].get()
            val sampleJ = jCount <= 8L || jCount % 64L == 0L
            corrUpstream(0, "recomposition n°" + jCount, sampleJ)
            if (sampleJ) {
                corrAuthor("J recomposition", sampledCaller())
            }
        }
        if (sideNonNull) {
            if (frozenBranch) {
                if (probeSideSeenFrozen.get() == 0L) {
                    corrUpstream(5, "côté non nul vu en gel", true)
                }
                probeSideSeenFrozen.incrementAndGet()
            } else probeSideSeenUnfrozen.incrementAndGet()
        }
        // G : couleur de fond, changements exacts.
        probeCall(FrozenProbe.GColor, frozenBranch)
        if (probeColorLast == Long.MIN_VALUE) {
            probeColorLast = colorBits
        } else if (colorBits != probeColorLast) {
            probeColorLast = colorBits
            probeChange(FrozenProbe.GColor, frozenBranch,
                "couleur=" + java.lang.Long.toHexString(colorBits))
            if (frozenBranch) {
                corrUpstream(1,
                    "couleur=" +
                        java.lang.Long.toHexString(colorBits), true)
                corrAuthor("G couleur", sampledCaller())
            }
        }
        if (frozenBranch) {
            observeProbe(FrozenProbe.AOffset, true,
                offsetXDp, offsetYDp,
                "offset=" + fmtProbe(offsetXDp) + "," +
                    fmtProbe(offsetYDp) + " dp")
            observeProbe(FrozenProbe.BSize, true,
                widthDp, heightDp,
                "taille=" + fmtProbe(widthDp) + "x" +
                    fmtProbe(heightDp) + " dp")
        }
    }

    /**
     * BUG-020 (1.11.64) : valeurs déjà calculées par le
     * drawBehind gelé (aucune lecture d'état ajoutée : flat()
     * est la valeur déjà lue pour la forme de côté). E/F/H/I
     * appels au rythme de D = conséquence, changements de
     * valeur = suspect.
     */
    fun onFrozenSurfaceDraw(
        radiusDp: Float,
        topRoundness: Float,
        alpha: Float,
        sideFlat: Float?
    ) {
        if (!enabled) return
        corrOnSurfaceDraw()
        observeProbe(FrozenProbe.ERadius, true, radiusDp, 0f,
            "radius=" + fmtProbe(radiusDp) + " dp")
        observeProbe(FrozenProbe.FTopRoundness, true,
            topRoundness, 0f,
            "topRoundness=" + fmtProbe(topRoundness))
        observeProbe(FrozenProbe.HAlpha, true, alpha, 0f,
            "alpha=" + fmtProbe(alpha))
        if (sideFlat != null) {
            observeProbe(FrozenProbe.ISide, true, sideFlat, 0f,
                "flat=" + fmtProbe(sideFlat))
        }
    }

    private fun fmtProbe(value: Float): String =
        String.format(java.util.Locale.FRANCE, "%.4f", value)

    private fun probeCall(probe: FrozenProbe, frozen: Boolean) {
        if (frozen) probeCallsFrozen[probe.ordinal].incrementAndGet()
        else probeCallsUnfrozen[probe.ordinal].incrementAndGet()
    }

    private fun probeChange(
        probe: FrozenProbe, frozen: Boolean, display: String
    ) {
        if (frozen) {
            probeChangesFrozen[probe.ordinal].incrementAndGet()
        } else {
            probeChangesUnfrozen[probe.ordinal].incrementAndGet()
        }
        synchronized(probeExamples[probe.ordinal]) {
            val examples = probeExamples[probe.ordinal]
            if (examples.size >= 8) examples.removeFirst()
            val atSeconds = if (startedElapsedMs > 0L) {
                (SystemClock.elapsedRealtime() - startedElapsedMs) / 1000L
            } else 0L
            examples.addLast("t+" + atSeconds + "s " + display +
                if (frozen) " (gel)" else " (hors gel)")
        }
    }

    private fun observeProbe(
        probe: FrozenProbe,
        frozen: Boolean,
        value: Float,
        value2: Float,
        display: String
    ) {
        val ord = probe.ordinal
        probeCall(probe, frozen)
        val previous = probeLast[ord]
        val previous2 = probeLast2[ord]
        probeLast[ord] = value
        probeLast2[ord] = value2
        if (probeMin[ord].isNaN() || value < probeMin[ord]) {
            probeMin[ord] = value
        }
        if (probeMax[ord].isNaN() || value > probeMax[ord]) {
            probeMax[ord] = value
        }
        if (previous.isNaN()) return
        if (value != previous || value2 != previous2) {
            probeChange(probe, frozen, display)
            // Phase 2 : A/B/I changements = amonts de D, auteur
            // échantillonné borné par le compteur d'auteurs.
            val kindIndex = when (probe) {
                FrozenProbe.AOffset -> 2
                FrozenProbe.BSize -> 3
                FrozenProbe.ISide -> 5
                else -> -1
            }
            if (kindIndex >= 0 && frozen) {
                corrUpstream(kindIndex, display, true)
                val changes = probeChangesFrozen[ord].get()
                if (changes <= 8L || changes % 64L == 0L) {
                    corrAuthor(corrKinds[kindIndex], sampledCaller())
                }
            }
        }
    }

    private fun probeSnapshot(): LongArray {
        val out = LongArray(FrozenProbe.entries.size * 4 + 2)
        FrozenProbe.entries.forEach { probe ->
            val ord = probe.ordinal
            out[ord * 4] = probeCallsFrozen[ord].get()
            out[ord * 4 + 1] = probeCallsUnfrozen[ord].get()
            out[ord * 4 + 2] = probeChangesFrozen[ord].get()
            out[ord * 4 + 3] = probeChangesUnfrozen[ord].get()
        }
        out[out.size - 2] = probeSideSeenFrozen.get()
        out[out.size - 1] = probeSideSeenUnfrozen.get()
        return out
    }

    /** Phase dessin seulement : incrément, aucune lecture d'état. */
    fun onIslandDraw() { if (enabled) islandDraws.incrementAndGet() }
    // BUG-020 (1.11.52) : exécutions de la couche secondaire par
    // instance de composition (clés faibles, borné) : 120/s sur
    // une instance = vraie boucle double ; 60/s sur deux
    // instances = double comptage / doublon de composition.
    private val secondaryInstances: MutableMap<Any, Long> =
        Collections.synchronizedMap(WeakHashMap<Any, Long>())

    fun onSecondaryLayerFrame(instance: Any) {
        onLayerFrame(IslandLayer.Secondary)
        if (!enabled) return
        synchronized(secondaryInstances) {
            if (secondaryInstances.size < 16 ||
                secondaryInstances.containsKey(instance)
            ) {
                secondaryInstances[instance] =
                    (secondaryInstances[instance] ?: 0L) + 1L
            }
        }
    }

    /** Exécution d'une lambda de couche nommée, phase dessin seulement. */
    fun onLayerFrame(layer: IslandLayer) {
        if (!enabled) return
        layerFrames[layer.ordinal].incrementAndGet()
        if (layer == IslandLayer.FrozenShell) {
            // C amont : corrélation à chaque exécution, anneau
            // et pile échantillonnés.
            val cCount = layerFrames[layer.ordinal].get()
            val sampleC = cCount <= 8L || cCount % 64L == 0L
            corrUpstream(4, "exécution n°" + cCount, sampleC)
            if (sampleC) {
                corrAuthor("C couche gelée", sampledCaller())
            }
        }
        when (layer) {
            IslandLayer.Shell -> frameTrace.onShellExec(SystemClock.elapsedRealtime())
            IslandLayer.ValueDraw -> frameTrace.onValueDraw(SystemClock.elapsedRealtime())
            IslandLayer.Secondary -> frameTrace.onSecondaryExec(SystemClock.elapsedRealtime())
            IslandLayer.ShellAnimatedSize ->
                frameTrace.onAnimatedSizeExec(SystemClock.elapsedRealtime())
            else -> Unit
        }
    }

    /**
     * BUG-020 (1.11.56) : base du coupe-circuit de coque, capturée
     * au début de sa fenêtre d'observation, diagnostic activé
     * seulement. Au déclenchement, le delta nomme les couches et
     * écrivains actifs pendant la boucle prouvée.
     */
    class GovernorBaseline internal constructor(
        internal val layers: LongArray,
        internal val totalWrites: Long,
        internal val writers: Map<String, Long>,
        internal val islandDraws: Long,
        internal val cpuMs: Long,
        internal val atMs: Long,
        internal val screenOnMs: Long,
        internal val screenOffMs: Long,
        internal val cpuOnMs: Long,
        internal val snapshotFlow: LongArray,
        internal val animCandidates: LongArray,
        internal val frozenProbes: LongArray,
        internal val correlation: LongArray,
        internal val overlayApplied: Long,
        internal val layoutIdentity: Long
    )

    fun captureGovernorBaseline(): GovernorBaseline? {
        if (!enabled) return null
        val (total, entries) = stateWriteTrace.snapshot()
        val seg = screenSnapshot()
        return GovernorBaseline(
            LongArray(layerFrames.size) { layerFrames[it].get() },
            total,
            entries.associate { (key, entry) -> key to entry.writes },
            islandDraws.get(),
            Process.getElapsedCpuTime(),
            SystemClock.elapsedRealtime(),
            seg.screenOnMs,
            seg.screenOffMs,
            seg.cpuOnMs,
            LongArray(snapshotFlowEmissions.size) {
                snapshotFlowEmissions[it].get()
            },
            LongArray(animChanges.size) { animChanges[it].get() },
            probeSnapshot(),
            synchronized(this) { corrSnapshot() },
            overlayAppliedCompositions.get(),
            layoutIdentityChanges.get()
        )
    }

    fun formatGovernorDelta(
        baseline: GovernorBaseline?,
        seconds: Float
    ): String {
        if (baseline == null) {
            return "diagnostic coupé pendant la fenêtre, " +
                "couches/écrivains non nommés"
        }
        // BUG-020 (1.11.60) : taux rapportés aux secondes écran
        // ALLUMÉ de la fenêtre, pas au temps mural. Rapport
        // 1.11.59 : un gel de 154 s incluant ~148 s d'écran
        // éteint affichait 1,9 dessin/s et CPU 2,2 %, lu à tort
        // comme un gel efficace selon le contexte ; écran
        // allumé, tous les gels mesurés tournaient à ~58-60/s.
        val seg = screenSnapshot()
        val onSeconds = ((seg.screenOnMs - baseline.screenOnMs)
            .coerceAtLeast(0L)) / 1000f
        val offSeconds = ((seg.screenOffMs - baseline.screenOffMs)
            .coerceAtLeast(0L)) / 1000f
        val span = if (onSeconds >= 0.5f) onSeconds
            else seconds.coerceAtLeast(0.1f)
        fun rate(delta: Long): String = String.format(
            java.util.Locale.FRANCE, "%.1f/s", delta / span
        )
        val topLayers = IslandLayer.entries
            .map { it to (layerFrames[it.ordinal].get() -
                baseline.layers[it.ordinal]) }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .take(8)
            .joinToString(", ") { "${it.first.label} ${rate(it.second)}" }
        val (total, entries) = stateWriteTrace.snapshot()
        val topWriters = entries
            .map { (key, entry) ->
                key to (entry.writes - (baseline.writers[key] ?: 0L))
            }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .take(5)
            .joinToString(", ") { "${it.first} ${rate(it.second)}" }
        // BUG-020 (1.11.58) : dessins de l'île et CPU processus sur
        // la même fenêtre, pour juger le gel lui-même (avant/après)
        // sans nouveau test demandé à Miai.
        val drawsRate = String.format(
            java.util.Locale.FRANCE, "%.1f/s",
            (islandDraws.get() - baseline.islandDraws) / span
        )
        val cpuDeltaMs = if (onSeconds >= 0.5f) {
            (seg.cpuOnMs - baseline.cpuOnMs).coerceAtLeast(0L)
        } else {
            Process.getElapsedCpuTime() - baseline.cpuMs
        }
        val cpuShare = String.format(
            java.util.Locale.FRANCE, "%.1f %% d'un cœur",
            cpuDeltaMs / (span * 10f)
        )
        val screenLine = String.format(
            java.util.Locale.FRANCE,
            "écran allumé %.1f s, éteint %.1f s, taux par " +
                "seconde écran allumé ; ",
            onSeconds, offSeconds
        )
        val snapshotFlowLine = SnapshotFlowProbe.entries
            .joinToString(", ") { probe ->
                "${probe.label} " + rate(
                    snapshotFlowEmissions[probe.ordinal].get() -
                        baseline.snapshotFlow[probe.ordinal]
                )
            }
        return screenLine +
            "dessins île $drawsRate, CPU processus $cpuShare ; " +
            "top couches : ${topLayers.ifEmpty { "aucune" }} ; " +
            "écritures d'état ${rate(total - baseline.totalWrites)}" +
            " (top écrivains : ${topWriters.ifEmpty { "aucun" }}) ; " +
            "émissions snapshotFlow : $snapshotFlowLine ; " +
            "compositions île appliquées " +
            rate(overlayAppliedCompositions.get() - baseline.overlayApplied) +
            ", identité layout " +
            rate(layoutIdentityChanges.get() - baseline.layoutIdentity) +
            " ; " +
            "animations candidates (changements) : " +
            AnimCandidate.entries.joinToString(", ") { candidate ->
                "${candidate.name} " + rate(
                    animChanges[candidate.ordinal].get() -
                        baseline.animCandidates[candidate.ordinal]
                )
            } + " ; " + frozenProbeDeltaLine(baseline, span)
    }

    /**
     * BUG-020 (1.11.64) : taux A-J de la fenêtre (gel ou
     * déclenchement), appels/changements par seconde écran
     * allumé. C/D = couches existantes. Lecture : A/B
     * changements pendant gel = valeurs figées qui bougent ;
     * E/F/H au rythme de D sans changement = conséquence du
     * drawBehind ; G changements = couleur ; I flat appels ou
     * changements = côté ; J au rythme de D = recomposition,
     * remonter l'appelant ; D seul à ~60/s, A-J ~0 =
     * invalidation d'enfant dans la couche ou système.
     */
    private fun frozenProbeDeltaLine(
        baseline: GovernorBaseline, span: Float
    ): String {
        fun rate(delta: Long): String = String.format(
            java.util.Locale.FRANCE, "%.1f/s", delta / span
        )
        val now = probeSnapshot()
        fun probeRate(probe: FrozenProbe, slot: Int): String {
            val index = probe.ordinal * 4 + slot
            return rate(now[index] - baseline.frozenProbes[index])
        }
        fun pair(probe: FrozenProbe): String =
            "${probe.letter} appels gel " + probeRate(probe, 0) +
                "/changements gel " + probeRate(probe, 2)
        val layerC = rate(
            layerFrames[IslandLayer.FrozenShell.ordinal].get() -
                baseline.layers[IslandLayer.FrozenShell.ordinal]
        )
        val layerD = rate(
            layerFrames[IslandLayer.ShellSurface.ordinal].get() -
                baseline.layers[IslandLayer.ShellSurface.ordinal]
        )
        val sideSeen = rate(
            now[now.size - 2] - baseline.frozenProbes[now.size - 2]
        )
        return "sondes coque gelée A-J : " +
            pair(FrozenProbe.AOffset) + ", " +
            pair(FrozenProbe.BSize) + ", " +
            "C couche gel statique $layerC, " +
            "D surface coque $layerD, " +
            pair(FrozenProbe.ERadius) + ", " +
            pair(FrozenProbe.FTopRoundness) + ", " +
            pair(FrozenProbe.GColor) + " (hors gel appels " +
            probeRate(FrozenProbe.GColor, 1) + "/changements " +
            probeRate(FrozenProbe.GColor, 3) + "), " +
            pair(FrozenProbe.HAlpha) + ", " +
            "I côté non nul vu gel $sideSeen, " +
            pair(FrozenProbe.ISide) + " (flat), " +
            "J recompositions gel " +
            probeRate(FrozenProbe.JRecomposition, 0) +
            "/hors gel " + probeRate(FrozenProbe.JRecomposition, 1) +
            " ; " + correlationDeltaLine(baseline)
    }

    /**
     * Phase 2 : part des D gelées de la fenêtre précédées
     * (≤ 50 ms) par chaque amont, ou par aucun amont connu.
     */
    private fun correlationDeltaLine(
        baseline: GovernorBaseline
    ): String {
        val now = synchronized(this) { corrSnapshot() }
        val total = now[now.size - 1] - baseline.correlation[now.size - 1]
        if (total <= 0L) return "corrélation D : aucune D gelée"
        fun share(delta: Long): String = String.format(
            java.util.Locale.FRANCE, "%.0f %%", delta * 100f / total
        )
        val parts = corrKinds.indices.mapNotNull { i ->
            val delta = now[i] - baseline.correlation[i]
            if (delta > 0L) {
                corrKinds[i] + " " + share(delta)
            } else null
        }
        val none = now[now.size - 2] - baseline.correlation[now.size - 2]
        return "corrélation D (amont ≤ 50 ms, " + total +
            " D gelées) : " +
            (parts + listOf("aucun amont " + share(none)))
                .joinToString(", ")
    }

    /** BUG-020 (1.11.56) : traces du coupe-circuit de coque. */
    private fun StringBuilder.appendGovernorSection() {
        appendLine("Coupe-circuit de coque (gouverneur d'images) :")
        // BUG-020 (1.11.59) : rapport nettoyé à la demande du
        // mainteneur — anciennes traces persistées hors fenêtre
        // des compteurs exclues, doublons supprimés, contexte figé
        // raccourci ; chiffres, cause de dégel et couches pendant
        // le gel conservés, lisibles et récupérables.
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
        val all = ShellGovernor.tracesSnapshot()
        val inWindow = all.filter { trace ->
            val stamp = trace.substringAfter(" ", "")
                .substringBefore(" :")
            val at = runCatching { fmt.parse(stamp)?.time }.getOrNull()
            at == null || startedAtMs <= 0L || at >= startedAtMs - 1000L
        }.distinct()
        val traces = inWindow.takeLast(12)
        if (traces.isEmpty()) {
            appendLine("- aucun déclenchement enregistré " +
                "(seuil 38 dessins/s soutenus 3 s à entrées " +
                "constantes, carte fermée, hors animation légitime)")
        }
        if (all.size > traces.size) {
            appendLine("- traces anciennes/hors fenêtre exclues : " +
                "${all.size - traces.size}")
        }
        traces.forEach { trace ->
            // BUG-020 (1.11.60) : contexte court conservé
            // (notifications, mode actif, écran) — le rapport
            // 1.11.59 le supprimait, impossible de nommer le
            // contexte d'un gel efficace ou non.
            val context = Regex(
                "contexte figé : (.*?)[.] Coque et contenu"
            ).find(trace)?.groupValues?.get(1)
            val shortContext = context?.split(", ")
                ?.filter { field ->
                    field.startsWith("notifications=") ||
                        field.startsWith("mode actif=") ||
                        field.startsWith("écran allumé=") ||
                        field.startsWith("carte développée=")
                }
                ?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }
                ?.let { " ; contexte figé : $it" } ?: ""
            val short = trace
                .replace(Regex(" ; contexte figé : .*?[.] Coque et contenu.*?jusqu'au prochain événement réel ou 120 s[.]"), "$shortContext.")
                .replace(Regex(", signature .*? millièmes"), "")
            appendLine("- $short")
        }
        appendLine("- état actuel : " +
            if (ShellGovernor.frozen != null) {
                "coque figée en état statique"
            } else "enveloppe normale")
        // BUG-020 (1.11.58) : gel en cours mesuré en direct
        // (dessins/CPU/couches depuis le gel), diagnostic seulement.
        ShellGovernor.freezeStatsLine()?.let {
            appendLine("- gel en cours : $it")
        }
    }

    /**
     * BUG-020 : valeur d'entrée lue par une lambda de couche ; comptée
     * seulement si elle a changé au-delà d'un epsilon invisible.
     * Diagnostic coupé : un booléen lu, rien d'autre.
     */
    fun onLayerInput(input: LayerInput, value: Float) {
        if (!enabled) return
        val ord = input.ordinal
        if (layerInputMin[ord].isNaN() || value < layerInputMin[ord]) {
            layerInputMin[ord] = value
        }
        if (layerInputMax[ord].isNaN() || value > layerInputMax[ord]) {
            layerInputMax[ord] = value
        }
        val last = layerInputLast[input.ordinal]
        if (CpuCostReport.inputChanged(last, value, 0.0001f)) {
            layerInputLast[input.ordinal] = value
            layerInputChanges[input.ordinal].incrementAndGet()
            if (input == LayerInput.ShellLayoutWidthPx) {
                frameTrace.onWidthChange(SystemClock.elapsedRealtime())
            }
        }
    }
    fun onSettingsRecomposition() { if (enabled) settingsRecompositions.incrementAndGet() }
    fun onPanelBuild() { if (enabled) panelBuilds.incrementAndGet() }
    fun onWidgetBeat() { if (enabled) widgetBeats.incrementAndGet() }
    fun onWidgetRotation() { if (enabled) widgetRotations.incrementAndGet() }
    fun onWidgetDataSample() { if (enabled) widgetDataSamples.incrementAndGet() }
    fun onStatsTick() { if (enabled) statsTicks.incrementAndGet() }
    fun onStatsTextChanged() { if (enabled) statsTextChanges.incrementAndGet() }
    fun onGestureRebuild() { if (enabled) gestureRebuilds.incrementAndGet() }
    fun onSettingsEmission() { if (enabled) settingsEmissions.incrementAndGet() }
    fun onSettingsParse() { if (enabled) settingsParses.incrementAndGet() }
    fun onMonitorWakeup() { if (enabled) monitorWakeups.incrementAndGet() }
    fun onAutomationScan() { if (enabled) automationScans.incrementAndGet() }
    fun onAutomationNodes(nodes: Int) {
        if (enabled && nodes > 0) automationNodes.addAndGet(nodes.toLong())
    }
    fun onFeedbackFrame() { if (enabled) feedbackFrames.incrementAndGet() }
    fun onWindowLayoutApply() { if (enabled) windowLayoutApplies.incrementAndGet() }
    fun onRootInvalidate() {
        if (!enabled) return
        val n = rootInvalidations.incrementAndGet()
        if (n == 1L || n % 64L == 0L) {
            val caller = sampledCaller()
            recordSampledCaller(invalidateCallers, caller)
            recordExample("invalidate racine", "n°$n, pile : $caller")
        }
    }

    fun onRootRequestLayout() {
        if (!enabled) return
        val n = rootRequestLayouts.incrementAndGet()
        if (n == 1L || n % 64L == 0L) {
            val caller = sampledCaller()
            recordSampledCaller(requestLayoutCallers, caller)
            recordExample("requestLayout racine", "n°$n, pile : $caller")
        }
    }

    // BUG-020 : registre des animations ambiantes/infinies par nom et
    // état de visibilité. Toujours tenu (transitions seulement, zéro
    // par frame) pour que le rapport nomme ce qui tourne encore au
    // repos et ce que le gate a arrêté masqué ; diagnostic coupé, le
    // coût se limite à ces rares démarrages/arrêts de boucle.
    private val ambientRegistry = AmbientAnimationRegistry()

    fun onAmbientTransition(token: Any, name: AmbientAnimationName, state: AmbientRunState) {
        ambientRegistry.transition(token, name, state, SystemClock.elapsedRealtime())
        if (!enabled) return
        when (state) {
            AmbientRunState.RunningVisible -> {
                if (token !in ambientInstanceIds && ambientInstanceIds.size < 128) {
                    val id = instanceRegistry.start("Animation ambiante / ticker",
                        name.label, callerFromStack(), System.currentTimeMillis())
                    if (id > 0L) ambientInstanceIds[token] = id
                }
            }
            AmbientRunState.StoppedHidden, AmbientRunState.Inactive -> {
                ambientInstanceIds.remove(token)?.let {
                    instanceRegistry.stop(it, System.currentTimeMillis())
                }
            }
        }
    }

    fun onAmbientRemoved(token: Any) {
        ambientRegistry.remove(token, SystemClock.elapsedRealtime())
        ambientInstanceIds.remove(token)?.let {
            instanceRegistry.stop(it, System.currentTimeMillis())
        }
    }

    // BUG-020 : registre de cycle de vie par instance (idée Miai).
    // Diagnostic coupé : aucun enregistrement, coût nul. Les
    // fenêtres ont déjà leur registre d'instances (naissance,
    // retrait, max simultané) dans le rapport ; ici animations
    // ambiantes/tickers, démarrages finis et compositions coque.
    private val instanceRegistry = InstanceLifecycleRegistry()
    private val ambientInstanceIds = HashMap<Any, Long>()

    /** Fonction appelante réelle, diagnostic activé seulement (transitions rares). */
    private fun callerFromStack(): String {
        val skip = listOf("BatteryDiagnostics", "ReportAmbientAnimation",
            "ReportFiniteAnimation", "rememberSteppedPhase", "SteppedPulseKt")
        val frame = Thread.currentThread().stackTrace.firstOrNull { f ->
            f.className.startsWith("com.agupta07505.smartisland") &&
                skip.none { f.className.contains(it) }
        } ?: return "inconnue"
        return frame.className.substringAfterLast('.') + "." + frame.methodName
    }

    /** Composition suivie (coque) : rend l'id à passer à [onInstanceStop]. */
    fun onInstanceStart(kind: String, name: String): Long {
        if (!enabled) return 0L
        return instanceRegistry.start(kind, name, callerFromStack(),
            System.currentTimeMillis())
    }

    fun onInstanceStop(id: Long) {
        if (id > 0L) instanceRegistry.stop(id, System.currentTimeMillis())
    }

    // BUG-020 : animations finies par nom borné (pulse, swap,
    // secondaire, tertiaire, coin, sink/peek, préchauffage,
    // battement). Transitions seulement ; diagnostic coupé, seul le
    // booléen volatil est lu, aucun registre touché.
    private val finiteRegistry = FiniteAnimationRegistry()

    fun onFiniteAnimationStart(token: Any, name: FiniteAnimationName) {
        if (!enabled) return
        finiteRegistry.recordStart(token, name)
        // Fin non signalée par l'API d'animation : démarrage daté
        // seulement, jamais compté comme instance vivante.
        instanceRegistry.recordEvent("Animation finie (démarrage)",
            name.label, callerFromStack(), System.currentTimeMillis())
    }

    fun finiteSnapshot(): List<FiniteAnimationRegistry.Row> = finiteRegistry.snapshot()

    // BUG-020 : temps écran allumé/éteint/inconnu et CPU ventilé.
    // Watcher seulement diagnostic activé (aucun écouteur/handler
    // coupé) ; AOD/DOZE = éteint via ScreenPowerState. CPU
    // échantillonné aux bascules et au checkpoint de sauvegarde.
    private val screenSegments = ScreenSegmentAccumulator()

    // BUG-020 : instances de fenêtres par id/rôle (union, chevauchement,
    // max simultanées, anomalies) — prouve ou innocente les doublons.
    private val windowTracker = WindowInstanceTracker()
    private var screenWatcher: ScreenPowerWatcher? = null
    @Volatile var screenPartialOldSave: Boolean = false
        private set

    private fun startScreenTracking(context: Context) {
        if (!enabled || screenWatcher != null) return
        val watcher = ScreenPowerWatcher(context.applicationContext) { interactive ->
            if (!enabled) return@ScreenPowerWatcher
            val now = SystemClock.elapsedRealtime()
            // Ferme l'attachement écran-allumé des fenêtres vivantes
            // avant la bascule, pour leurs durées ∩ écran allumé.
            accumulateWindowScreenOn(now)
            screenSegments.transition(now, Process.getElapsedCpuTime(), interactive)
            // BUG-020 (dénominateur 1.11.35) : marquer les fenêtres du
            // NOUVEL état. Avant, éteint→allumé ne rouvrait jamais le
            // segment allumé (since restait -1) et allumé→éteint le
            // laissait ouvert (since reposé à now) : taux fictif
            // 145,2/s au lieu de ~47,8/s.
            markWindowsScreenOnSince(now, interactive)
            windowTracker.onScreenTransition(now, interactive)
            onAutoScreenChanged(interactive)
        }
        screenWatcher = watcher
        watcher.start()
        screenSegments.start(
            SystemClock.elapsedRealtime(), Process.getElapsedCpuTime(),
            watcher.interactive
        )
        markWindowsScreenOnSince(SystemClock.elapsedRealtime(), watcher.interactive)
        windowTracker.setScreenState(
            SystemClock.elapsedRealtime(), watcher.interactive
        )
    }

    private fun stopScreenTracking() {
        val now = SystemClock.elapsedRealtime()
        // Arrêt figé : fermer les segments allumés ouverts, sinon le
        // rapport lu après arrêt gonflait les durées indéfiniment.
        accumulateWindowScreenOn(now)
        markWindowsScreenOnSince(now, false)
        windowTracker.freeze(now)
        screenSegments.checkpoint(now, Process.getElapsedCpuTime())
        screenWatcher?.stop()
        screenWatcher = null
    }

    /** État écran courant du diagnostic : vrai/faux, null si inconnu. */
    fun screenOnNow(): Boolean? =
        if (enabled) screenWatcher?.interactive else screenSegments.currentOn

    fun screenSnapshot(): ScreenSegmentAccumulator.Snapshot =
        screenSegments.snapshot(
            SystemClock.elapsedRealtime(), Process.getElapsedCpuTime()
        )

    /** Ajoute aux fenêtres vivantes leur attachement écran-allumé écoulé. */
    private fun accumulateWindowScreenOn(nowElapsedMs: Long) {
        if (screenSegments.currentOn != true) return
        synchronized(windows) {
            windows.values.forEach { entry ->
                val since = entry.screenOnSinceElapsedMs
                if (since >= 0L) {
                    entry.screenOnMs += (nowElapsedMs - since).coerceAtLeast(0L)
                    entry.screenOnSinceElapsedMs = nowElapsedMs
                }
            }
        }
    }

    private fun markWindowsScreenOnSince(nowElapsedMs: Long, on: Boolean) {
        synchronized(windows) {
            windows.values.forEach { entry ->
                entry.screenOnSinceElapsedMs = if (on) nowElapsedMs else -1L
            }
        }
    }

    /** Lignes du registre ambient, pour le rapport et les tests. */
    fun ambientSnapshot(): List<AmbientAnimationRegistry.Row> =
        ambientRegistry.snapshot(SystemClock.elapsedRealtime())

    // -----------------------------------------------------------------
    // Registre des fenêtres des surfaces principales.
    // Références faibles : le registre ne retient aucune vue. Les
    // add/remove/updateLayout existants s'y branchent ; diagnostic
    // coupé, aucun écouteur de dessin n'est attaché.
    // -----------------------------------------------------------------

    private class WindowEntry(
        var surface: BatterySurface,
        var params: WeakReference<WindowManager.LayoutParams>?,
        /** Rôle lisible dans le rapport (« principale », « relais »…). */
        var windowName: String? = null
    ) {
        var listener: ViewTreeObserver.OnDrawListener? = null
        @Volatile var lastDrawNs: Long = 0L

        // BUG-020 : dessins de cette fenêtre seule (l'agrégat par
        // surface mélangeait fenêtre île principale et relais
        // tactile, impossible de localiser la source vsync).
        // Incrémenté dans l'écouteur de dessin, donc diagnostic
        // activé seulement : coût nul diagnostic coupé.
        val draws = AtomicLong(0)
        val drawsScreenOff = AtomicLong(0)
        // Rebasé à la remise à zéro du diagnostic.
        @Volatile var bornElapsedMs: Long = SystemClock.elapsedRealtime()
        // Attachement ∩ écran allumé cumulé + segment ouvert.
        @Volatile var screenOnMs: Long = 0L
        @Volatile var screenOnSinceElapsedMs: Long = -1L
        @Volatile var lastWidthPx: Int = 0
        @Volatile var lastHeightPx: Int = 0
        /** Id d'instance diagnostic, -1 hors mesure. */
        @Volatile var instanceId: Long = -1L

        fun roleLabel(): String =
            surface.label + " " + (windowName ?: "sans rôle")

        fun attachmentMs(nowElapsedMs: Long): Long =
            (nowElapsedMs - bornElapsedMs).coerceAtLeast(0L)

        fun attachmentScreenOnMs(nowElapsedMs: Long): Long {
            var total = screenOnMs
            val since = screenOnSinceElapsedMs
            if (since >= 0L) total += (nowElapsedMs - since).coerceAtLeast(0L)
            return total
        }
    }

    private val windows: MutableMap<View, WindowEntry> =
        Collections.synchronizedMap(WeakHashMap<View, WindowEntry>())

    /**
     * BUG-020 : agrégat borné des fenêtres retirées pendant la
     * mesure. Sans lui, une fenêtre principale recréée (session,
     * écran, urgence) emportait ses dessins hors du rapport par
     * fenêtre : mesure 1.11.25, 28 655 dessins île sans fenêtre.
     * Clé rôle+taille, aucune référence à la vue, plafond dur.
     */
    private data class RetiredWindowKey(
        val surface: BatterySurface, val name: String,
        val widthPx: Int, val heightPx: Int
    )

    private class RetiredWindowStats {
        var count: Long = 0L
        var draws: Long = 0L
        var drawsScreenOff: Long = 0L
        var lifetimeMs: Long = 0L
        var lifetimeScreenOnMs: Long = 0L
        var maxDrawsOneWindow: Long = 0L
    }

    private val retiredWindows = mutableMapOf<RetiredWindowKey, RetiredWindowStats>()

    // BUG-020 : seau de débordement hors plafond de 32 clés retirées,
    // par surface — avant, les dessins des clés au-delà du plafond
    // étaient jetés et l'agrégat devenait inexplicable.
    private val retiredOverflow =
        mutableMapOf<BatterySurface, RetiredWindowStats>()

    private class SurfaceStats {
        val draws = AtomicLong(0)
        // Agrégat chargé à la reprise de sauvegarde (réconciliation).
        val restoredDraws = AtomicLong(0)
        val drawsScreenOff = AtomicLong(0)
        val updateLayouts = AtomicLong(0)
        val histLt16 = AtomicLong(0)
        val hist16To33 = AtomicLong(0)
        val hist33To100 = AtomicLong(0)
        val histGe100 = AtomicLong(0)
        @Volatile var maxDrawsPerSecond: Long = 0L
        private var bucketSecond: Long = -1L
        private var bucketCount: Long = 0L

        @Synchronized
        fun recordDraw(nowNs: Long, lastDrawNs: Long) {
            draws.incrementAndGet()
            if (lastDrawNs > 0L) {
                val intervalMs = (nowNs - lastDrawNs) / 1_000_000L
                when {
                    intervalMs < 16L -> histLt16.incrementAndGet()
                    intervalMs < 33L -> hist16To33.incrementAndGet()
                    intervalMs < 100L -> hist33To100.incrementAndGet()
                    else -> histGe100.incrementAndGet()
                }
            }
            // Max par seconde calendaire (bucket), pas fenêtre glissante.
            val second = nowNs / 1_000_000_000L
            if (second != bucketSecond) {
                bucketSecond = second
                bucketCount = 0L
            }
            bucketCount += 1L
            if (bucketCount > maxDrawsPerSecond) maxDrawsPerSecond = bucketCount
        }

        @Synchronized
        fun reset() {
            draws.set(0); restoredDraws.set(0); drawsScreenOff.set(0)
            updateLayouts.set(0)
            histLt16.set(0); hist16To33.set(0); hist33To100.set(0); histGe100.set(0)
            maxDrawsPerSecond = 0L
            bucketSecond = -1L; bucketCount = 0L
        }
    }

    private val surfaceStats: Map<BatterySurface, SurfaceStats> =
        BatterySurface.entries.associateWith { SurfaceStats() }

    /** À appeler après un addView réussi d'une surface principale. */
    fun registerWindow(
        view: View,
        surface: BatterySurface,
        params: WindowManager.LayoutParams? = null,
        windowName: String? = null
    ) {
        val entry = synchronized(windows) {
            val existing = windows[view]
            if (existing != null) {
                existing.surface = surface
                if (windowName != null) existing.windowName = windowName
                if (params != null && existing.params?.get() !== params) {
                    existing.params = WeakReference(params)
                }
                existing
            } else {
                WindowEntry(surface, params?.let { WeakReference(it) }, windowName)
                    .also { windows[view] = it }
            }
        }
        if (view.width > 0) entry.lastWidthPx = view.width
        else if (params != null && params.width > 0) entry.lastWidthPx = params.width
        if (view.height > 0) entry.lastHeightPx = view.height
        else if (params != null && params.height > 0) entry.lastHeightPx = params.height
        if (enabled && entry.screenOnSinceElapsedMs < 0L &&
            screenSegments.currentOn == true
        ) {
            entry.screenOnSinceElapsedMs = SystemClock.elapsedRealtime()
        }
        if (enabled && entry.instanceId < 0L) {
            entry.instanceId = windowTracker.born(
                entry.roleLabel(), SystemClock.elapsedRealtime()
            )
        }
        if (enabled) attachDrawListener(view, entry)
    }

    /** À appeler avant le removeView d'une surface principale. */
    fun unregisterWindow(view: View) {
        val entry = synchronized(windows) {
            val removed = windows.remove(view)
            // BUG-020 : archiver même diagnostic coupé si la fenêtre a
            // dessiné pendant la mesure (coupure en cours de session),
            // sinon ses dessins sortaient de la réconciliation.
            if (removed != null && (enabled || removed.draws.get() > 0L)) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val width = if (view.width > 0) view.width else removed.lastWidthPx
                val height = if (view.height > 0) view.height else removed.lastHeightPx
                val key = RetiredWindowKey(
                    removed.surface, removed.windowName ?: "sans rôle", width, height
                )
                val existing = retiredWindows[key]
                val stats = when {
                    existing != null -> existing
                    retiredWindows.size < 32 ->
                        RetiredWindowStats().also { retiredWindows[key] = it }
                    else -> retiredOverflow.getOrPut(removed.surface) {
                        RetiredWindowStats()
                    }
                }
                stats.count++
                stats.draws += removed.draws.get()
                stats.drawsScreenOff += removed.drawsScreenOff.get()
                stats.lifetimeMs += removed.attachmentMs(nowElapsed)
                stats.lifetimeScreenOnMs += removed.attachmentScreenOnMs(nowElapsed)
                if (removed.draws.get() > stats.maxDrawsOneWindow) {
                    stats.maxDrawsOneWindow = removed.draws.get()
                }
            }
            removed
        } ?: return
        if (entry.instanceId >= 0L) {
            windowTracker.retire(entry.instanceId, SystemClock.elapsedRealtime())
            entry.instanceId = -1L
        }
        detachDrawListener(view, entry)
    }

    /**
     * À appeler à chaque updateViewLayout d'une surface principale :
     * compté diagnostic activé, registre tenu à jour dans tous les cas.
     */
    fun onWindowUpdateLayout(
        view: View,
        surface: BatterySurface,
        params: WindowManager.LayoutParams? = null,
        windowName: String? = null
    ) {
        if (enabled) surfaceStats.getValue(surface).updateLayouts.incrementAndGet()
        registerWindow(view, surface, params, windowName)
    }

    private fun attachDrawListeners() {
        val snapshot = synchronized(windows) { windows.entries.map { it.key to it.value } }
        snapshot.forEach { (view, entry) -> attachDrawListener(view, entry) }
    }

    private fun detachDrawListeners() {
        val snapshot = synchronized(windows) { windows.entries.map { it.key to it.value } }
        snapshot.forEach { (view, entry) -> detachDrawListener(view, entry) }
    }

    private fun attachDrawListener(view: View, entry: WindowEntry) {
        if (entry.listener != null) return
        // Garde d'identité : si un détachement a manqué (vue détachée
        // au moment de couper), l'ancien écouteur resté dans un
        // observateur périmé ne compte pas en double à la réactivation.
        lateinit var listener: ViewTreeObserver.OnDrawListener
        listener = ViewTreeObserver.OnDrawListener {
            if (!enabled || entry.listener !== listener) return@OnDrawListener
            drawListenerCalls.incrementAndGet()
            val nowNs = System.nanoTime()
            val last = entry.lastDrawNs
            entry.lastDrawNs = nowNs
            entry.draws.incrementAndGet()
            if (entry.instanceId >= 0L) {
                windowTracker.recordDraw(
                    entry.instanceId, screenSegments.currentOn == false
                )
            }
            val stats = surfaceStats.getValue(entry.surface)
            if (screenSegments.currentOn == false) {
                entry.drawsScreenOff.incrementAndGet()
                stats.drawsScreenOff.incrementAndGet()
            }
            stats.recordDraw(nowNs, last)
            if (entry.surface == BatterySurface.Island) {
                frameTrace.onIslandDraw(SystemClock.elapsedRealtime())
            }
        }
        entry.listener = listener
        runCatching { view.viewTreeObserver.addOnDrawListener(listener) }
            .onFailure { entry.listener = null }
    }

    private fun detachDrawListener(view: View, entry: WindowEntry) {
        val listener = entry.listener ?: return
        entry.listener = null
        runCatching {
            val observer = view.viewTreeObserver
            if (observer.isAlive) observer.removeOnDrawListener(listener)
        }
    }

    fun elapsedSeconds(): Long =
        if (startedElapsedMs <= 0L) 0L
        else ((SystemClock.elapsedRealtime() - startedElapsedMs) / 1000L).coerceAtLeast(0L)

    /** Libellé français et valeur, dans l'ordre d'affichage. */
    fun snapshot(): List<Pair<String, Long>> = listOf(
        "Événements d'accessibilité reçus" to accessibilityEvents.get(),
        "Notifications reçues (posts)" to notificationPosts.get(),
        "Reposts même clé" to notificationReposts.get(),
        "Posts fusionnés (coalescence)" to notificationCoalesced.get(),
        "Retraits de notifications" to notificationRemovals.get(),
        "Annulations du volet" to shadeCancels.get(),
        "Nouveaux essais d'annulation du volet" to shadeRetries.get(),
        "Dessins de l'île" to islandDraws.get(),
        "Recompositions de l'île" to islandRecompositions.get(),
        "Compositions île appliquées" to overlayAppliedCompositions.get(),
        "Changements d'identité du layout" to layoutIdentityChanges.get(),
        "Recompositions des réglages" to settingsRecompositions.get(),
        "Constructions de panneaux" to panelBuilds.get(),
        "Battements widgets au repos" to widgetBeats.get(),
        "Rotations widgets au repos" to widgetRotations.get(),
        "Échantillons données widgets" to widgetDataSamples.get(),
        "Ticks bande de statistiques" to statsTicks.get(),
        "Textes bande de statistiques changés" to statsTextChanges.get(),
        "Reconstructions zones de gestes (après signature)" to gestureRebuilds.get(),
        "Lectures IPC fenêtres" to windowListReads.get(),
        "Lectures IPC racine" to rootReads.get(),
        "Lectures IPC volet" to shadeReads.get(),
        "Lectures IPC classement (ranking)" to rankingReads.get(),
        "Lectures plein écran (barre de statut)" to fullscreenReads.get(),
        "Échantillons de vitesse réseau" to transferSamples.get(),
        "Sondages point d'accès" to hotspotPolls.get(),
        "Reconstructions gestes/éléments" to gestureRefreshes.get(),
        "Émissions de réglages relues" to settingsEmissions.get(),
        "Analyses complètes des réglages" to settingsParses.get(),
        "Réveils des moniteurs" to monitorWakeups.get(),
        "Scans d'automatisation visuelle" to automationScans.get(),
        "Nœuds d'automatisation visités" to automationNodes.get(),
        "Images d'animation du retour visuel (gestes, éléments, île ; ~39 par activation de 650 ms, plus le suivi du doigt)" to feedbackFrames.get(),
        "Applications de la disposition de fenêtre de l'île" to windowLayoutApplies.get(),
        "Invalidations directes racine fenêtre île (View.invalidate)" to rootInvalidations.get(),
        "Demandes de layout racine fenêtre île (requestLayout)" to rootRequestLayouts.get()
    )

    /** Rapport texte français copiable/partageable/exportable. */

    /**
     * Rapport en Markdown structuré (demande Miai) : mêmes données
     * que le texte, titres par section et tableaux libellé/valeur,
     * lisible et parsable. Dérivé du rapport texte, aucune mesure
     * supplémentaire, anciennes sauvegardes compatibles.
     */
    fun reportMarkdown(versionName: String): String {
        val lines = report(versionName).lines()
        return buildString {
            var inTable = false
            fun closeTable() { if (inTable) { appendLine(); inTable = false } }
            lines.forEachIndexed { index, raw ->
                val line = raw.trimEnd()
                when {
                    index == 0 -> appendLine("# $line")
                    line.isBlank() -> closeTable()
                    line.endsWith(":") && !line.startsWith("-") && !line.startsWith(" ") -> {
                        closeTable(); appendLine("## ${line.dropLast(1)}"); appendLine()
                    }
                    line.startsWith("- ") -> {
                        val body = line.drop(2)
                        val sep = body.indexOf(" : ")
                        if (!inTable) {
                            appendLine("| Élément | Valeur |")
                            appendLine("|---|---|")
                            inTable = true
                        }
                        if (sep > 0) {
                            appendLine("| ${body.take(sep).replace("|", "\\|")} | ${body.drop(sep + 3).replace("|", "\\|")} |")
                        } else {
                            appendLine("| ${body.replace("|", "\\|")} |  |")
                        }
                    }
                    line.startsWith("  - ") || line.startsWith("    ") -> {
                        closeTable(); appendLine("- ${line.trim().removePrefix("- ")}")
                    }
                    else -> { closeTable(); appendLine(line); appendLine() }
                }
            }
            closeTable()
        }
    }

    /**
     * Compteurs du rapport en CSV (section;élément;valeur), pour
     * traitement en tableur. Même source que le texte.
     */
    fun reportCsv(versionName: String): String {
        fun esc(v: String) = "\"" + v.replace("\"", "\"\"") + "\""
        return buildString {
            appendLine("section;élément;valeur")
            var section = "Rapport"
            report(versionName).lines().forEach { raw ->
                val line = raw.trim()
                when {
                    line.endsWith(":") && !line.startsWith("-") ->
                        section = line.dropLast(1)
                    line.startsWith("- ") -> {
                        val body = line.drop(2)
                        val sep = body.indexOf(" : ")
                        if (sep > 0) appendLine(
                            listOf(section, body.take(sep), body.drop(sep + 3))
                                .joinToString(";") { esc(it) })
                        else appendLine(
                            listOf(section, body, "").joinToString(";") { esc(it) })
                    }
                }
            }
        }
    }

    fun report(versionName: String): String {
        val elapsed = elapsedSeconds()
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
        val start = if (startedAtMs > 0L) fmt.format(Date(startedAtMs)) else "inconnu"
        val end = fmt.format(Date(System.currentTimeMillis()))
        val cpuNow = Process.getElapsedCpuTime()
        val cpuDeltaMs = if (cpuBaselineMs >= 0L && cpuNow >= cpuBaselineMs)
            cpuNow - cpuBaselineMs else -1L
        val mainNowNs = Debug.threadCpuTimeNanos()
        val mainDeltaMs = if (mainCpuBaselineNs >= 0L && mainNowNs >= mainCpuBaselineNs &&
            Thread.currentThread().id == mainCpuThreadId)
            (mainNowNs - mainCpuBaselineNs) / 1_000_000L else -1L
        // Lecture /proc seulement diagnostic activé.
        val captureStartNs = if (enabled) System.nanoTime() else 0L
        val threadNow = if (enabled) captureThreads() else null
        val captureMs = if (enabled) (System.nanoTime() - captureStartNs) / 1_000_000L else 0L
        val labels = listOf("état de fenêtre", "fenêtres", "contenu", "clic", "clic long", "autre")
        return buildString {
            appendLine("Rapport diagnostic batterie Ocelys")
            appendLine("Version : $versionName")
            appendLine("État : " + if (enabled) "actif" else "arrêté")
            if (sessionStartedAtMs > 0L) {
                appendLine("Session commencée le " +
                    fmt.format(Date(sessionStartedAtMs)) +
                    " (durée totale " +
                    BatteryReportFormat.duration(sessionElapsedSeconds()) + ")")
            }
            appendLine("Durée choisie : " + if (plannedDurationMinutes > 0)
                "$plannedDurationMinutes min" else "sans limite")
            if (processRestarts > 0) {
                appendLine("Redémarrages du processus pendant la session : " +
                    "$processRestarts — le diagnostic a repris tout seul, " +
                    "compteurs repris de la sauvegarde périodique " +
                    "(toutes les 2 minutes), trou du processus mort " +
                    "inclus dans la fenêtre.")
            }
            if (lastSessionExpired) {
                appendLine("La durée choisie était écoulée : session " +
                    "arrêtée proprement, pas de reprise fantôme.")
            }
            appendLine("Fenêtre des compteurs : $start → $end (${BatteryReportFormat.duration(elapsed)})")
            if (countersSavedAtMs > 0L) {
                appendLine("Dernière sauvegarde des compteurs : " +
                    fmt.format(Date(countersSavedAtMs)) +
                    if (countersRestored) " (reprise après redémarrage)" else "")
            }
            if (cpuDeltaMs >= 0L) {
                val core = BatteryReportFormat.percent(
                    cpuDeltaMs.toDouble(), (elapsed * 1000L).toDouble())
                // BUG-020 : moyenne de session séparée et étiquetée non
                // comparable — après redémarrage, le numérateur ne
                // couvre que le processus courant, le dénominateur
                // toute la session (écran éteint compris). La référence
                // est le CPU % cœur écran allumé ci-dessous.
                appendLine("CPU processus (processus courant) : " +
                    "${BatteryReportFormat.duration(cpuDeltaMs / 1000L)} " +
                    "($core d'un cœur en moyenne de session — NON comparable " +
                    "entre sessions, écran éteint et redémarrages mélangés)")
            } else {
                appendLine("CPU processus : indisponible")
            }
            appendLine()
            appendScreenSection()
            appendLine()
            appendThreadCpuSection(threadNow, cpuDeltaMs, mainDeltaMs)
            appendLine()
            appendSurfaceSection(elapsed)
            appendLine()
            appendGovernorSection()
            appendLine()
            appendAnimCandidateSection(elapsed)
            appendLine()
            appendFrozenProbeSection(elapsed)
            appendLine()
            appendFrozenCorrelationSection()
            appendLine()
            appendIslandWindowDrawSection(elapsed)
            appendLine()
            appendWindowInstanceSection()
            appendLine()
            appendAmbientSection()
            appendLine()
            appendLayerSection()
            appendLine()
            appendAutoBisectSection()
            appendLine()
            appendHypothesesSection(elapsed)
            appendFrameTraceSection()
            appendLine()
            appendCpuCostSection(threadNow, cpuDeltaMs, captureMs)
            appendLine()
            appendLine("Compteurs (total et par minute) :")
            snapshot().filter { it.second > 0L }.forEach { (label, value) ->
                appendLine(BatteryReportFormat.line(label, value, elapsed))
            }
            appendLine()
            appendLine("Événements d'accessibilité par type (propre paquet / autre) :")
            labels.forEachIndexed { i, label ->
                appendLine(BatteryReportFormat.line(
                    "$label (propre)", a11yOwn[i].get(), elapsed))
                appendLine(BatteryReportFormat.line(
                    "$label (autre)", a11yOther[i].get(), elapsed))
            }
            appendLine(BatteryReportFormat.line(
                "événements écran éteint", a11yScreenOff.get(), elapsed))
            appendLine()
            appendLine("Attention : les paquets ci-dessous sont les applications " +
                "qui ont posté des notifications pendant la fenêtre (noms de " +
                "paquets seulement, jamais titre, texte ni clé).")
            val tops = synchronized(topPackages) {
                topPackages.entries.sortedByDescending { it.value }.take(10)
            }
            if (tops.isEmpty()) appendLine("- aucun post compté")
            tops.forEach { (pkg, count) ->
                appendLine(BatteryReportFormat.line(pkg, count, elapsed))
            }
            appendLine()
            appendVibrationSection(fmt)
            appendLine()
            appendLimitsSection()
        }.trimEnd()
    }

    /**
     * Issue #44 : dernières vibrations d'Ocelys avec leur source,
     * émises ou avalées (regroupement, automatique sans toucher).
     * Historique mémoire borné, jamais persisté : il sert à nommer
     * une vibration orpheline ressentie, pas à surveiller.
     */
    private fun StringBuilder.appendVibrationSection(fmt: SimpleDateFormat) {
        appendLine("Vibrations récentes (source, de la plus récente à la plus ancienne) :")
        VibrationGate.lastDecision?.let { d ->
            appendLine(
                "- dernière décision porte vibrations : " + d.reason +
                    " ; ringerMode=" + d.ringerMode +
                    " modeRingerInterne=" + d.internalRingerMode +
                    " zenMode=" + d.zenMode +
                    " dndFilter=" + d.dndFilter +
                    " zenRingerLevel=" + d.zenRingerLevel +
                    " silencieuxActif=" + d.silentActive +
                    " dndActif=" + d.dndActive +
                    " cocheSilencieux=" + d.noVibrationInSilentMode +
                    " cocheDnd=" + d.noVibrationInDndMode
            )
        }
        com.agupta07505.smartisland.service.StatsStripOverlayController
            .lastPositionDiagnostic?.let { appendLine("- $it") }
        val entries = VibrationHistory.snapshot()
        if (entries.isEmpty()) {
            appendLine("- aucune depuis le démarrage du processus")
        }
        entries.forEach { entry ->
            val state = when {
                entry.emitted && entry.note.isBlank() -> "émise"
                entry.emitted -> "émise (${entry.note})"
                else -> "non émise (${entry.note})"
            }
            appendLine("- " + fmt.format(Date(entry.atMs)) + " : " +
                entry.source + " — " + state)
        }
    }

    /**
     * BUG-020 : écran allumé/éteint/inconnu (AOD = éteint), CPU
     * ventilé par segment, référence = CPU % cœur écran allumé.
     */
    private fun StringBuilder.appendScreenSection() {
        val seg = screenSnapshot()
        appendLine("Écran et CPU ventilé (AOD/doze = éteint) :")
        appendLine("- écran allumé connu : " +
            BatteryReportFormat.duration(seg.screenOnMs / 1000L))
        appendLine("- écran éteint connu : " +
            BatteryReportFormat.duration(seg.screenOffMs / 1000L))
        appendLine("- écran inconnu (processus mort / ancienne sauvegarde) : " +
            BatteryReportFormat.duration(seg.screenUnknownMs / 1000L))
        appendLine("- état écran actuel : " + when (seg.currentOn) {
            true -> "allumé"
            false -> "éteint"
            null -> "inconnu (diagnostic arrêté ou pas encore repris)"
        })
        if (screenPartialOldSave) {
            appendLine("- sauvegarde ancienne sans segments : ventilation " +
                "partielle, le temps avant la première sauvegarde de cette " +
                "version est compté en inconnu")
        }
        val pctOn = seg.cpuPercentCoreScreenOn
        appendLine("- CPU écran allumé : ${BatteryReportFormat.cpuMs(seg.cpuOnMs)}" +
            if (pctOn != null) {
                " (" + String.format(Locale.FRANCE, "%.1f %%", pctOn) +
                    " d'un cœur écran allumé — référence comparable)"
            } else " (% cœur écran allumé indisponible : aucun temps allumé connu)")
        appendLine("- CPU écran éteint : ${BatteryReportFormat.cpuMs(seg.cpuOffMs)}" +
            if (seg.screenOffMs > 0L) {
                " (" + BatteryReportFormat.percent(
                    seg.cpuOffMs.toDouble(), seg.screenOffMs.toDouble()) +
                    " d'un cœur écran éteint)"
            } else "")
        appendLine("- CPU écran inconnu : ${BatteryReportFormat.cpuMs(seg.cpuUnknownMs)}")
        appendLine("- CPU échantillonné aux bascules d'écran et au " +
            "checkpoint de sauvegarde (2 min) ; entre deux échantillons, " +
            "attribué au segment courant")
    }

    private fun StringBuilder.appendInstanceSection() {
        val now = System.currentTimeMillis()
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.FRANCE)
        appendLine("Instances suivies (cycle de vie, diagnostic seulement) :")
        val alive = instanceRegistry.aliveEntries()
        appendLine("- vivantes : ${alive.size}" +
            if (instanceRegistry.overflow > 0L)
                " (plafond atteint, ${instanceRegistry.overflow} démarrage(s) non suivi(s))"
            else "")
        instanceRegistry.aliveByName().forEach { (name, count) ->
            appendLine("  - $name : $count vivante(s)")
        }
        alive.sortedBy { it.startedAtMs }.forEach { e ->
            appendLine("- #${e.id} [${e.kind}] ${e.name} — démarrée " +
                "${fmt.format(Date(e.startedAtMs))} par ${e.caller}, " +
                "toujours vivante, âge " +
                BatteryReportFormat.duration(e.ageMs(now) / 1000L))
        }
        val recent = instanceRegistry.recentEntries()
        appendLine("- récemment arrêtées/démarrées : ${recent.size} " +
            "(anneau borné, plus anciennes écartées)")
        recent.takeLast(20).forEach { e ->
            appendLine("- #${e.id} [${e.kind}] ${e.name} — " +
                "${fmt.format(Date(e.startedAtMs))} → " +
                "${fmt.format(Date(e.stoppedAtMs))} par ${e.caller}, " +
                "durée " + BatteryReportFormat.duration(e.ageMs(now) / 1000L))
        }
        appendLine("- limites : instances démarrées avant l'activation " +
            "du diagnostic absentes ; animations finies datées au " +
            "démarrage seulement (fin non signalée) ; fenêtres déjà " +
            "suivies par instance plus haut ; tickers hors registre " +
            "ambient (bande de statistiques, rotation widgets) non " +
            "suivis ici, leurs compteurs sont plus haut")
    }

    /**
     * BUG-020 (1.11.63) : verdict par animation candidate, chiffres
     * bruts seulement (pas de verdict automatique mensonger) :
     * changements exacts, taux par seconde écran allumé, part
     * pendant gel / hors gel, valeurs et exemples bornés.
     */
    private fun StringBuilder.appendAnimCandidateSection(elapsed: Long) {
        val seg = screenSnapshot()
        val span = if (seg.screenOnMs >= 500L) {
            seg.screenOnMs / 1000f
        } else elapsed.coerceAtLeast(1L).toFloat()
        appendLine("Animations candidates batterie (changements de " +
            "valeur, diagnostic seulement) :")
        AnimCandidate.entries.forEach { candidate ->
            val ord = candidate.ordinal
            val changes = animChanges[ord].get()
            val rateText = String.format(
                java.util.Locale.FRANCE, "%.2f/s", changes / span
            )
            val valueText = if (animLast[ord].isNaN()) {
                "valeur jamais observée (non testée)"
            } else {
                "dernière valeur " + String.format(
                    java.util.Locale.FRANCE, "%.4f", animLast[ord]
                ) + ", min " + String.format(
                    java.util.Locale.FRANCE, "%.4f", animMin[ord]
                ) + ", max " + String.format(
                    java.util.Locale.FRANCE, "%.4f", animMax[ord]
                )
            }
            appendLine("- ${candidate.label} : $changes " +
                "changement(s), $rateText écran allumé, pendant gel " +
                "${animChangesFrozen[ord].get()}, hors gel " +
                "${animChangesUnfrozen[ord].get()} ; $valueText")
            val examples = synchronized(animExamples[ord]) {
                animExamples[ord].toList()
            }
            if (examples.isNotEmpty()) {
                appendLine("  exemples (8 derniers max) : " +
                    examples.joinToString(" ; "))
            }
        }
        appendLine("- lecture : ~60 changements/s soutenus = " +
            "oscillation prouvée (cible qui bascule, horloge " +
            "d'animation entretenue) ; 0 ou rare au repos = écartée " +
            "dans cette mesure ; jamais observée = non testée. " +
            "snapshotFlow peut fusionner des changements dans une " +
            "même frame : taux = borne basse. Aucune de ces valeurs " +
            "n'est lue en dessin pendant un gel (nœuds retirés ou " +
            "alpha figée) : un taux élevé pendant gel nomme une " +
            "oscillation, pas un dessin de coque.")
    }

    /**
     * BUG-020 (1.11.64) : sondes A-J de la branche gelée,
     * chiffres bruts et tableau de lecture, aucun verdict
     * automatique. Taux pendant gel précis : traces de
     * gel/dégel ci-dessus (fenêtre du gel, secondes écran
     * allumé) ; ici totaux de session et taux écran allumé.
     */
    private fun StringBuilder.appendFrozenProbeSection(elapsed: Long) {
        val seg = screenSnapshot()
        val span = if (seg.screenOnMs >= 500L) {
            seg.screenOnMs / 1000f
        } else elapsed.coerceAtLeast(1L).toFloat()
        fun rateText(count: Long): String = String.format(
            java.util.Locale.FRANCE, "%.2f/s", count / span
        )
        appendLine("Sondes coque gelée A-J (branche gelée " +
            "islandPillSurface, diagnostic seulement) :")
        FrozenProbe.entries.forEach { probe ->
            val ord = probe.ordinal
            if (probe == FrozenProbe.JRecomposition) {
                appendLine("- J ${probe.label} : gel " +
                    "${probeCallsFrozen[ord].get()} (" +
                    rateText(probeCallsFrozen[ord].get()) +
                    " écran allumé), hors gel " +
                    "${probeCallsUnfrozen[ord].get()} (" +
                    rateText(probeCallsUnfrozen[ord].get()) + ")")
            } else if (probe == FrozenProbe.GColor) {
                val colorText = if (
                    probeColorLast == Long.MIN_VALUE
                ) {
                    "jamais observée (non testée)"
                } else {
                    "dernière couleur " +
                        java.lang.Long.toHexString(probeColorLast)
                }
                appendLine("- G ${probe.label} : appels gel " +
                    "${probeCallsFrozen[ord].get()}, hors gel " +
                    "${probeCallsUnfrozen[ord].get()} ; " +
                    "changements gel " +
                    "${probeChangesFrozen[ord].get()}, hors gel " +
                    "${probeChangesUnfrozen[ord].get()} ; $colorText")
            } else if (probe == FrozenProbe.ISide) {
                val valueText = if (probeLast[ord].isNaN()) {
                    "flat jamais appelé en dessin gelé"
                } else {
                    "dernier flat " + fmtProbe(probeLast[ord]) +
                        ", min " + fmtProbe(probeMin[ord]) +
                        ", max " + fmtProbe(probeMax[ord])
                }
                appendLine("- I ${probe.label} : côté non nul vu " +
                    "gel ${probeSideSeenFrozen.get()}, hors gel " +
                    "${probeSideSeenUnfrozen.get()} ; flat appels " +
                    "gel ${probeCallsFrozen[ord].get()} (" +
                    rateText(probeCallsFrozen[ord].get()) +
                    "), changements gel " +
                    "${probeChangesFrozen[ord].get()} ; $valueText")
            } else {
                val valueText = if (probeLast[ord].isNaN()) {
                    "jamais observée (non testée)"
                } else if (
                    probe == FrozenProbe.AOffset ||
                    probe == FrozenProbe.BSize
                ) {
                    "dernière valeur " + fmtProbe(probeLast[ord]) +
                        "," + fmtProbe(probeLast2[ord]) + " dp"
                } else {
                    "dernière valeur " + fmtProbe(probeLast[ord]) +
                        ", min " + fmtProbe(probeMin[ord]) +
                        ", max " + fmtProbe(probeMax[ord])
                }
                appendLine("- ${probe.letter} ${probe.label} : " +
                    "appels gel ${probeCallsFrozen[ord].get()} (" +
                    rateText(probeCallsFrozen[ord].get()) +
                    "), changements gel " +
                    "${probeChangesFrozen[ord].get()} ; $valueText")
            }
            val examples = synchronized(probeExamples[ord]) {
                probeExamples[ord].toList()
            }
            if (examples.isNotEmpty()) {
                appendLine("  exemples changements (8 derniers " +
                    "max) : " + examples.joinToString(" ; "))
            }
            // C et D après B, ordre A-J.
            if (probe == FrozenProbe.BSize) {
                val c = layerFrames[IslandLayer.FrozenShell.ordinal].get()
                val d = layerFrames[IslandLayer.ShellSurface.ordinal].get()
                appendLine("- C Gel statique coque+contenu " +
                    "(graphicsLayer) : $c exécution(s) (" +
                    rateText(c) + " écran allumé, session entière ; " +
                    "taux pendant gel dans les traces de dégel)")
                appendLine("- D Surface coque (dessin drawBehind) : " +
                    "$d exécution(s) (" + rateText(d) +
                    " écran allumé, session entière ; taux pendant " +
                    "gel dans les traces de dégel)")
            }
        }
        appendLine("- lecture : A/B changements pendant gel = " +
            "valeurs figées qui bougent (nouveau gel ou bug de " +
            "figeage) ; C ~0 ne prouve ni RenderNode caché ni " +
            "non caché (le bloc graphicsLayer pose les " +
            "propriétés, un enfant invalidé réenregistre le " +
            "dessin sans le réexécuter) ; E/F/H appels au rythme " +
            "de D sans changement de valeur = conséquence du " +
            "drawBehind, pas cause ; G changements pendant gel " +
            "= couleur qui bouge ; I côté non nul et flat au " +
            "rythme de D ou qui change = lecture d'état en " +
            "dessin suspecte ; J au rythme de D pendant gel = " +
            "recomposition, remonter l'appelant ; D seul à " +
            "~60/s avec A-C et E-J ~0 = invalidation née dans " +
            "le contenu enfant de la couche ou raison système, " +
            "pas dans l'enveloppe gelée. A/B/E/F/H lisent des " +
            "primitifs figés : aucun ne peut s'auto-invalider.")
    }

    /**
     * Phase 2 : buffer horodaté corrélé à D, auteurs
     * échantillonnés, et préparation trace système si D reste
     * seule active. Chiffres bruts, aucun verdict automatique.
     */
    private fun StringBuilder.appendFrozenCorrelationSection() {
        val snapshot = synchronized(this) { corrSnapshot() }
        val events = synchronized(this) { corrEvents.toList() }
        val authors = synchronized(this) {
            corrAuthors.entries.sortedByDescending { it.value }
                .take(12).map { it.key to it.value }
        }
        val total = snapshot[snapshot.size - 1]
        val none = snapshot[snapshot.size - 2]
        appendLine("Corrélation surface coque gelée D " +
            "(buffer horodaté, diagnostic seulement) :")
        if (total <= 0L) {
            appendLine("- aucune D gelée observée dans la session " +
                "(non testée)")
        } else {
            fun share(delta: Long): String = String.format(
                java.util.Locale.FRANCE, "%.1f %%",
                delta * 100f / total
            )
            appendLine("- D gelées classées : " + total +
                " ; amont le plus proche dans les 50 ms " +
                "précédentes :")
            corrKinds.indices.forEach { i ->
                if (snapshot[i] > 0L) {
                    appendLine("  - " + corrKinds[i] + " : " +
                        snapshot[i] + " (" + share(snapshot[i]) + ")")
                }
            }
            appendLine("  - aucun amont connu ≤ 50 ms : " + none +
                " (" + share(none) + ")")
            appendLine("- écritures d'état pendant gel : " +
                corrWritesFrozen)
        }
        if (authors.isNotEmpty()) {
            appendLine("- auteurs échantillonnés (pile bornée, " +
                "noms obfusqués en release, décodables via le " +
                "mapping R8 du run CI) :")
            authors.forEach { (author, count) ->
                appendLine("  - " + author + " : " + count +
                    " échantillon(s)")
            }
        }
        if (events.isNotEmpty()) {
            appendLine("- séquences horodatées (anneau borné, " +
                events.size + " dernières, amonts fréquents " +
                "échantillonnés 8 puis 1/64) :")
            events.takeLast(40).forEach { appendLine("  - " + it) }
        }
        appendLine("- lecture : D majoritairement précédée de J " +
            "ou d'écritures dans la même frame = amont nommé, " +
            "auteur ci-dessus ; D majoritairement sans amont " +
            "≤ 50 ms avec A-C et E-J ~0 = invalidation née " +
            "dans le contenu enfant de la couche ou raison " +
            "système. Dans ce seul cas, trace système courte " +
            "préparée : diagnostic activé, l'app émet les " +
            "sections atrace « Ocelys surface coque gelée » et " +
            "« Ocelys couche gelée » (aucun réseau, aucune " +
            "permission) ; la capture Perfetto elle-même exige " +
            "un ordinateur (adb shell perfetto, 10 s, catégories " +
            "gfx/view/sched) ou Android Studio, l'app ne peut " +
            "pas la démarrer seule sans shell ni privilège, et " +
            "aucune permission ne sera demandée pour cela. " +
            "Hors ce cas, aucune trace système n'est nécessaire.")
    }

    private fun StringBuilder.appendLayerSection() {
        appendLine("Exécutions de couches de l'île par sous-arbre " +
            "(lambda graphicsLayer / dessin, diagnostic seulement) :")
        IslandLayer.entries.forEach { layer ->
            appendLine("- ${layer.label} : " +
                "${layerFrames[layer.ordinal].get()} exécution(s)")
        }
        appendLine("- une couche à ~60/s nomme la source vsync ; " +
            "le dessin racine (« Dessins de l'île ») ne compte que " +
            "les invalidations de la racine")
        appendLine("Entrées de couche ayant vraiment changé " +
            "(valeur relue par la lambda, écart > 0,0001) :")
        LayerInput.entries.forEach { input ->
            val ord = input.ordinal
            val range = if (layerInputMin[ord].isNaN()) "" else
                " (valeurs ${layerInputMin[ord]} à " +
                    "${layerInputMax[ord]}, dernière " +
                    "${layerInputLast[ord]})"
            appendLine("- ${input.label} : " +
                "${layerInputChanges[ord].get()} changement(s)$range")
        }
        appendLine("- une entrée à ~60/s est la source qui invalide " +
            "sa couche à chaque vsync ; une couche qui tourne sans " +
            "entrée qui change suit une invalidation venue d'ailleurs")
        val cuts = BisectCut.entries.filter { bisectCutOn(it) }
        appendLine("Bissection (coupures diagnostic actives pendant " +
            "cette mesure) :")
        if (cuts.isEmpty()) {
            appendLine("- aucune coupure : comportement normal")
        } else {
            cuts.forEach { appendLine("- ${it.label}") }
        }
        appendLine("- protocole : un seul interrupteur à la fois, " +
            "compteurs remis à zéro, 5 min écran allumé, rapport à " +
            "chaque fois, dans l'ordre numéroté ; la coupure qui " +
            "fait chuter les dessins/s nomme le sous-arbre source")
        appendLine("- coupure 9 (coque vide, tactile conservé) : " +
            "chute = source dans le contenu dessiné ; tenue = " +
            "squelette ancêtre ou hors composition. Coupure 10 " +
            "(fenêtre non composée, non tactile) : chute = source " +
            "dans la composition ; tenue = invalidation externe " +
            "à la composition (fenêtre/système/service)")
        appendLine("- coupures cumulatives 11-14 (après chute en " +
            "9 sans chute en 1-8) : 11 coque principale seule " +
            "vide, 12 couches hors coque coupées (partition de " +
            "la 9) ; si 11 chute et 12 tient, 13 intérieur de " +
            "coque puis 14 enveloppe+couche de coque " +
            "(partition de la 11). Un seul interrupteur à la " +
            "fois, compteurs remis à zéro, 5 min écran allumé " +
            "sans toucher l'île, rapport à chaque fois")
    }

    /**
     * DEMANDE-023 : coût CPU de chaque ligne du rapport. Réutilise
     * les durées déjà chronométrées et les compteurs existants ;
     * aucun chronométrage ajouté, diagnostic coupé coût nul. Le
     * rendu par frame est une estimation bornée étiquetée (résidu),
     * jamais présentée comme mesurée. Persisté de fait : toutes les
     * entrées viennent de compteurs déjà sauvegardés/repris.
     */

    private fun StringBuilder.appendAutoBisectSection() {
        val running = if (autoRunningState.value) {
            AutoBisectPlan.segments().getOrNull(autoIndex)?.label
        } else null
        AutoBisectReport.lines(
            autoResults.toList(), running,
            if (autoPausedAtMs > 0L) "écran éteint" else null
        ).forEach { appendLine(it) }
        if (autoStatusState.value.isNotBlank()) {
            appendLine("- état mesure automatique : " +
                autoStatusState.value)
        }
    }

    /**
     * BUG-020 (1.11.52) : chaque possibilité sans trace d'écriture
     * visible, avec compteur ou test discriminant, valeurs,
     * exemples horodatés, piles échantillonnées, instances et
     * verdict prouvée / écartée / non testée. Borné, structuré,
     * parsable (mêmes lignes en Markdown tableaux et en CSV).
     */
    private fun StringBuilder.appendHypothesesSection(elapsed: Long) {
        fun rate(count: Long): String =
            if (elapsed > 0L) String.format(
                Locale.FRANCE, "%.1f/s", count.toDouble() / elapsed
            ) else "—/s"
        // BUG-020 (1.11.53) : surface fenêtre, pas racine île (~0/s).
        val draws = surfaceStats.getValue(BatterySurface.Island).draws.get()
        val (_, writeEntries) = stateWriteTrace.snapshot()
        val totalWrites = writeEntries.sumOf { it.second.writes }
        val baseline = autoResults.firstOrNull()
        val autoDone = autoResults.size >=
            AutoBisectPlan.segments().size
        fun segmentVerdict(labelPart: String): String {
            val seg = autoResults.firstOrNull {
                it.label.contains(labelPart)
            } ?: return "non testée (segment absent)"
            return AutoBisectReport.verdict(seg, baseline)
        }
        appendLine("Hypothèses sans trace d'écriture visible " +
            "(verdict par possibilité) :")
        appendLine("- invalidation sans écriture d'état : dessins " +
            "île $draws (${rate(draws)}), écritures d'état " +
            "$totalWrites (${rate(totalWrites)}), ratio " +
            "dessins/écriture " +
            (if (totalWrites > 0L) String.format(
                Locale.FRANCE, "%.2f", draws.toDouble() / totalWrites
            ) else "—") +
            " ; invalidate racine ${rootInvalidations.get()} " +
            "(${rate(rootInvalidations.get())}) ; verdict : " +
            when {
                draws > 0L && totalWrites < draws / 4 ->
                    "compatible (dessins sans écritures " +
                        "proportionnelles), source à nommer par " +
                        "les segments"
                totalWrites >= draws && draws > 0L ->
                    "écartée comme explication unique (les " +
                        "écritures suffisent à expliquer les dessins)"
                else -> "non testée (mesure trop courte)"
            })
        appendLine("- transition infinie interne Compose : aucune " +
            "rememberInfiniteTransition dans l'île (seul " +
            "infiniteRepeatable Face ID, borné par session) ; " +
            "animations ambiantes et finies ci-dessus ; test " +
            "discriminant : segments J, J pulse seul, J Face ID " +
            "seul, J bord seul ; verdict J : " +
            segmentVerdict("J : pulse") + " ; pulse seul : " +
            segmentVerdict("J pulse seul") + " ; Face ID seul : " +
            segmentVerdict("J Face ID seul") + " ; bord seul : " +
            segmentVerdict("J bord seul"))
        appendLine("- ressort/Animatable qui ne se stabilise pas : " +
            "écritures Float/Dp par type et états étiquetés " +
            "ci-dessous, top écrivains par segment dans la " +
            "bissection automatique ; un ressort non stabilisé " +
            "écrit à chaque frame dans la référence et s'arrête " +
            "dans le segment qui coupe son sous-arbre ; verdict : " +
            if (autoDone) "tranché par les segments ci-dessus"
            else "non testée (mesure automatique incomplète)")
        appendLine("- withFrameNanos/Choreographer/ValueAnimator : " +
            "aucun Choreographer ajouté (un callback créerait les " +
            "frames mesurées) ; withFrameNanos connus bornés " +
            "(gestes, LED, carte) ; discriminant : dessins/s " +
            "élevés avec écritures et invalidate racine bas = " +
            "boucle pilotée par vsync interne ; verdict : " +
            when {
                draws > 0L && rootInvalidations.get() < draws / 4 &&
                    totalWrites < draws / 4 ->
                    "compatible, sous-arbre à nommer par segments"
                draws > 0L ->
                    "non nécessaire pour expliquer les dessins " +
                        "(écritures ou invalidations suffisantes)"
                else -> "non testée"
            })
        appendLine("- drawWithContent qui s'auto-invalide : racine " +
            "fenêtre île (RootWindowDraw ci-dessus), invalidate " +
            "racine ${rootInvalidations.get()} " +
            "(${rate(rootInvalidations.get())}), piles " +
            "échantillonnées ci-dessous ; test discriminant : " +
            "segment squelette seul (ancêtres conservés, tout le " +
            "reste coupé) ; verdict : " +
            segmentVerdict("Squelette seul"))
        appendLine("- oscillation layout taille/largeur : " +
            "requestLayout racine ${rootRequestLayouts.get()} " +
            "(${rate(rootRequestLayouts.get())}), changements de " +
            "largeur par appelant séparés ci-dessus (coque, " +
            "bulle, fond, bord, pulse) avec plages de valeurs ; " +
            "verdict : " +
            when {
                rootRequestLayouts.get() > draws / 2 && draws > 0L ->
                    "compatible (requestLayout au rythme des dessins)"
                draws > 0L ->
                    "écartée comme moteur principal (requestLayout " +
                        "rare devant les dessins)"
                else -> "non testée"
            })
        appendLine("- insets fenêtre : applications insets " +
            "${insetsApplied.get()} (${rate(insetsApplied.get())}) " +
            "via la sonde plein écran ; verdict : " +
            when {
                insetsApplied.get() > draws / 2 && draws > 0L ->
                    "compatible (insets au rythme des dessins)"
                draws > 0L -> "écartée (insets rares)"
                else -> "non testée"
            })
        appendLine("- accessibilité : événements " +
            "${accessibilityEvents.get()} " +
            "(${rate(accessibilityEvents.get())}), détail par " +
            "type ci-dessous ; verdict : " +
            when {
                accessibilityEvents.get() > draws / 2 && draws > 0L ->
                    "compatible (événements au rythme des dessins)"
                draws > 0L -> "écartée (événements rares)"
                else -> "non testée"
            })
        appendLine("- relais tactile : onComputeInternalInsets " +
            "${touchRelayComputes.get()} " +
            "(${rate(touchRelayComputes.get())}) ; il suit les " +
            "dessins sans les créer (calcul de région au dessin) ; " +
            "verdict : " +
            if (touchRelayComputes.get() > 0L) {
                "conséquence mesurée, pas moteur prouvé ; coût " +
                    "inclus dans le CPU du segment"
            } else "non testée (relais inactif sur cet appareil)")
        val noListener = autoResults.firstOrNull {
            it.label.contains("sans écouteur")
        }
        appendLine("- écouteur de dessin du diagnostic lui-même : " +
            "appels ${drawListenerCalls.get()} " +
            "(${rate(drawListenerCalls.get())}) ; test " +
            "discriminant : segment référence sans écouteur " +
            "(dessins île comptés par drawBehind, indépendants " +
            "de l'écouteur) ; verdict : " +
            if (noListener == null) {
                "non testée (segment absent)"
            } else {
                AutoBisectReport.verdict(noListener, baseline)
            })
        val secondaryTotal =
            layerFrames[IslandLayer.Secondary.ordinal].get()
        val instances = synchronized(secondaryInstances) {
            secondaryInstances.values.sortedDescending()
        }
        appendLine("- double comptage des compteurs : couche " +
            "secondaire $secondaryTotal exécutions " +
            "(${rate(secondaryTotal)}) sur ${instances.size} " +
            "instance(s) de composition" +
            (if (instances.isNotEmpty()) {
                " (par instance : " +
                    instances.joinToString(", ") + ")"
            } else "") +
            " ; largeurs et tailles animées séparées par " +
            "appelant depuis cette version (avant : entrée " +
            "partagée coque/bulle/fond, 120 changements/s " +
            "fictifs possibles) ; verdict : " +
            when {
                instances.size >= 2 ->
                    "plusieurs instances composées : doublon ou " +
                        "relais à nommer, taux par instance " +
                        "ci-dessus"
                instances.size == 1 ->
                    "une seule instance : pas de double comptage " +
                        "d'instance pour la secondaire"
                else -> "non testée (secondaire jamais composée)"
            })
        appendLine("Piles échantillonnées (invalidate et " +
            "requestLayout racine, 1 sur 64, noms obfusqués en " +
            "release décodables via le mapping R8 du run) :")
        val inv = synchronized(this) { HashMap(invalidateCallers) }
        if (inv.isEmpty()) {
            appendLine("- invalidate racine : aucune pile échantillonnée")
        } else {
            inv.entries.sortedByDescending { it.value }.take(8)
                .forEach {
                    appendLine("- invalidate racine ×${it.value} : ${it.key}")
                }
        }
        val req = synchronized(this) { HashMap(requestLayoutCallers) }
        if (req.isEmpty()) {
            appendLine("- requestLayout racine : aucune pile échantillonnée")
        } else {
            req.entries.sortedByDescending { it.value }.take(8)
                .forEach {
                    appendLine("- requestLayout racine ×${it.value} : ${it.key}")
                }
        }
        appendLine("Exemples d'événements horodatés (bornés, " +
            "t+ relatif au début de session) :")
        val examples = synchronized(this) { eventExamples.toList() }
        if (examples.isEmpty()) {
            appendLine("- aucun exemple enregistré")
        } else {
            examples.forEach { appendLine("- $it") }
        }
    }

    private fun StringBuilder.appendCpuCostSection(
        threadNow: ThreadCpuSnapshot?,
        cpuDeltaMs: Long,
        captureMs: Long
    ) {
        val seg = screenSnapshot()
        val rows = mutableListOf<CpuCostReport.Row>()
        var measuredNonRenderMs = 0.0
        timedCounters.forEach { (label, counter) ->
            val snap = counter.snapshot()
            measuredNonRenderMs += snap.totalNs / 1_000_000.0
            rows += CpuCostReport.Row(
                label = label,
                kind = CpuCostReport.Kind.Measured,
                totalMs = snap.totalNs / 1_000_000.0,
                maxMs = snap.maxNs / 1_000_000.0,
                executions = snap.count,
                attribution = "fil principal (durée murale chronométrée, " +
                    "diagnostic activé seulement)"
            )
        }
        val logRecord = logRecordTime.snapshot()
        val logDisk = logDiskWriteTime.snapshot()
        measuredNonRenderMs += (logRecord.totalNs + logDisk.totalNs) / 1_000_000.0
        rows += CpuCostReport.Row(
            label = "Journal record()",
            kind = CpuCostReport.Kind.Measured,
            totalMs = logRecord.totalNs / 1_000_000.0,
            maxMs = logRecord.maxNs / 1_000_000.0,
            executions = logRecord.count,
            attribution = "fil appelant"
        )
        rows += CpuCostReport.Row(
            label = "Journal écriture disque",
            kind = CpuCostReport.Kind.Measured,
            totalMs = logDisk.totalNs / 1_000_000.0,
            maxMs = logDisk.maxNs / 1_000_000.0,
            executions = logDisk.count,
            attribution = "fil d'écriture du journal"
        )
        val residualMs = CpuCostReport.renderResidualMs(seg.cpuOnMs, measuredNonRenderMs)
        val islandDrawsTotal = surfaceStats.getValue(BatterySurface.Island).draws.get()
        rows += CpuCostReport.Row(
            label = "Rendu île par frame (résidu borné, contient aussi " +
                "le non chronométré : accessibilité, notifications, gestes, GC)",
            kind = CpuCostReport.Kind.Estimated,
            totalMs = residualMs,
            executions = islandDrawsTotal,
            attribution = "fil principal + RenderThread + pilotes GPU, " +
                "sous-arbre île",
            durationMs = seg.screenOnMs
        )
        val surfaceDrawsTotal = BatterySurface.entries.sumOf {
            surfaceStats.getValue(it).draws.get()
        }
        BatterySurface.entries.forEach { surface ->
            val draws = surfaceStats.getValue(surface).draws.get()
            rows += CpuCostReport.Row(
                label = "Dessins surface ${surface.label} (part du résidu au prorata des dessins)",
                kind = CpuCostReport.Kind.Estimated,
                totalMs = if (surfaceDrawsTotal > 0L) {
                    residualMs * draws / surfaceDrawsTotal
                } else 0.0,
                executions = draws,
                attribution = "surface ${surface.label}, fil principal + RenderThread"
            )
        }
        val layerExecTotal = IslandLayer.entries.sumOf {
            layerFrames[it.ordinal].get()
        }
        IslandLayer.entries.forEach { layer ->
            val exec = layerFrames[layer.ordinal].get()
            rows += CpuCostReport.Row(
                label = "Couche ${layer.label} (part du résidu au prorata des exécutions)",
                kind = CpuCostReport.Kind.Estimated,
                totalMs = if (layerExecTotal > 0L) {
                    residualMs * exec / layerExecTotal
                } else 0.0,
                executions = exec,
                attribution = "sous-arbre île, fil principal (lambda) + RenderThread"
            )
        }
        LayerInput.entries.forEach { input ->
            rows += CpuCostReport.Row(
                label = input.label,
                kind = CpuCostReport.Kind.Unattributed,
                totalMs = null,
                executions = layerInputChanges[input.ordinal].get(),
                attribution = "état lu par la lambda de couche, fil principal"
            )
        }
        val base = threadBaseline
        if (enabled && base != null && threadNow != null) {
            val deltas = ThreadCpuReader.deltas(base, threadNow)
            val mainMs = deltas.firstOrNull { it.tid == threadNow.pid }?.deltaMs ?: 0L
            val renderMs = deltas.filter { it.comm.contains("RenderThread") }
                .sumOf { it.deltaMs }
            val othersMs = (deltas.sumOf { it.deltaMs } - mainMs - renderMs)
                .coerceAtLeast(0L)
            rows += CpuCostReport.Row(
                label = "Fil principal (toutes tâches confondues)",
                kind = CpuCostReport.Kind.Measured,
                totalMs = mainMs.toDouble(),
                attribution = "fil principal, delta /proc",
                durationMs = seg.screenOnMs
            )
            rows += CpuCostReport.Row(
                label = "RenderThread (toutes surfaces)",
                kind = CpuCostReport.Kind.Measured,
                totalMs = renderMs.toDouble(),
                attribution = "RenderThread, delta /proc",
                durationMs = seg.screenOnMs
            )
            rows += CpuCostReport.Row(
                label = "Autres fils (GPU, GC, binder, pools…)",
                kind = CpuCostReport.Kind.Measured,
                totalMs = othersMs.toDouble(),
                attribution = "agrégat des autres fils vivants, delta /proc",
                durationMs = seg.screenOnMs
            )
            if (cpuDeltaMs >= 0L) {
                rows += CpuCostReport.Row(
                    label = "Non attribué aux fils vivants (fils morts, arrondis)",
                    kind = CpuCostReport.Kind.Unattributed,
                    totalMs = (cpuDeltaMs - deltas.sumOf { it.deltaMs })
                        .coerceAtLeast(0L).toDouble(),
                    attribution = "processus moins somme des fils vivants"
                )
            }
        }
        ambientSnapshot().forEach { row ->
            rows += CpuCostReport.Row(
                label = "Animation ambiante ${row.name.label} [${row.visibility.label}]",
                kind = CpuCostReport.Kind.Unattributed,
                totalMs = null,
                executions = row.starts,
                attribution = "boucle ambiante, coût inclus dans le rendu estimé",
                durationMs = row.activeSeconds * 1000L
            )
        }
        finiteSnapshot().forEach { row ->
            rows += CpuCostReport.Row(
                label = "Animation finie ${row.name.label}",
                kind = CpuCostReport.Kind.Unattributed,
                totalMs = null,
                executions = row.starts + row.restarts,
                attribution = "animation finie, coût inclus dans le rendu estimé"
            )
        }
        snapshot().forEach { (label, value) ->
            rows += CpuCostReport.Row(
                label = "Compteur $label",
                kind = CpuCostReport.Kind.Unattributed,
                totalMs = null,
                executions = value,
                attribution = "compteur sans chronométrage propre, " +
                    "coût inclus dans le résidu ou les fils"
            )
        }
        rows += CpuCostReport.Row(
            label = "Événements d'accessibilité (tous types)",
            kind = CpuCostReport.Kind.Unattributed,
            totalMs = null,
            executions = accessibilityEvents.get(),
            attribution = "service d'accessibilité, fil principal"
        )
        rows += CpuCostReport.Row(
            label = "Diagnostic lui-même (écouteur de dessin, lectures /proc)",
            kind = CpuCostReport.Kind.Unattributed,
            totalMs = null,
            executions = drawListenerCalls.get() + procCaptures.get(),
            attribution = "diagnostic activé seulement ; dernière lecture " +
                "/proc ${captureMs} ms ; coupé : aucun écouteur, aucun /proc, " +
                "aucun chronométrage"
        )
        CpuCostReport.formatSection(
            rows = rows,
            screenOnMs = seg.screenOnMs,
            cpuScreenOnMs = seg.cpuOnMs,
            measuredNonRenderMs = measuredNonRenderMs,
            renderResidualMs = residualMs
        ).forEach { appendLine(it) }
    }

    private fun StringBuilder.appendFiniteSection() {
        appendLine("Animations finies par nom (démarrages / relances, " +
            "transitions seulement) :")
        val rows = finiteSnapshot()
        if (rows.isEmpty()) {
            appendLine("- aucune animation finie nommée pendant la fenêtre")
            return
        }
        rows.forEach { row ->
            appendLine("- ${row.name.label} : ${row.starts} démarrage(s), " +
                "${row.restarts} relance(s) de la même instance")
        }
    }

    /** Réconciliation dessins d'une surface (voir DrawReconciliation). */
    private fun reconciliation(surface: BatterySurface): DrawReconciliation {
        val stats = surfaceStats.getValue(surface)
        val live = synchronized(windows) {
            windows.values.filter { it.surface == surface }.sumOf { it.draws.get() }
        }
        val retired = synchronized(windows) {
            retiredWindows.entries.filter { it.key.surface == surface }
                .sumOf { it.value.draws }
        }
        val overflow = synchronized(windows) {
            retiredOverflow[surface]?.draws ?: 0L
        }
        return DrawReconciliation(
            aggregate = stats.draws.get(),
            live = live,
            retired = retired,
            restored = stats.restoredDraws.get(),
            overflow = overflow
        )
    }

    private fun StringBuilder.appendThreadCpuSection(
        threadNow: ThreadCpuSnapshot?,
        cpuDeltaMs: Long,
        mainDeltaMs: Long
    ) {
        appendLine("CPU par fil (delta depuis l'activation ou la remise à zéro) :")
        val base = threadBaseline
        if (!enabled || base == null || threadNow == null) {
            appendLine("- indisponible (diagnostic coupé ou /proc illisible sur cet appareil)")
            if (mainDeltaMs >= 0L && cpuDeltaMs >= 0L) {
                val share = BatteryReportFormat.percent(
                    mainDeltaMs.toDouble(), cpuDeltaMs.toDouble())
                appendLine("- fil principal (mesure de repli) : " +
                    "${BatteryReportFormat.cpuMs(mainDeltaMs)} ($share du CPU du processus)")
            }
            return
        }
        val deltas = ThreadCpuReader.deltas(base, threadNow)
        fun share(ms: Long): String =
            if (cpuDeltaMs > 0L) " (${BatteryReportFormat.percent(ms.toDouble(), cpuDeltaMs.toDouble())} du processus)"
            else ""
        val main = deltas.firstOrNull { it.tid == threadNow.pid }
        if (main != null) {
            appendLine("- fil principal (tid ${main.tid}) : " +
                "${BatteryReportFormat.cpuMs(main.deltaMs)}${share(main.deltaMs)}")
        } else {
            appendLine("- fil principal : indisponible")
        }
        val renderMs = deltas.filter { it.comm.contains("RenderThread") }.sumOf { it.deltaMs }
        appendLine("- RenderThread : ${BatteryReportFormat.cpuMs(renderMs)}${share(renderMs)}")
        val binderMs = deltas.filter { it.comm.startsWith("Binder") }.sumOf { it.deltaMs }
        appendLine("- agrégat Binder : ${BatteryReportFormat.cpuMs(binderMs)}${share(binderMs)}")
        val defaultMs = deltas.filter { it.comm.startsWith("DefaultDispatch") }.sumOf { it.deltaMs }
        appendLine("- agrégat DefaultDispatcher : ${BatteryReportFormat.cpuMs(defaultMs)}${share(defaultMs)}")
        val poolMs = deltas.filter { it.comm.contains("pool", ignoreCase = true) }.sumOf { it.deltaMs }
        appendLine("- agrégat pools (nom contenant « pool ») : " +
            "${BatteryReportFormat.cpuMs(poolMs)}${share(poolMs)}")
        appendLine("- plus gros fils (les agrégats ci-dessus les recoupent) :")
        deltas.take(8).forEach { delta ->
            val born = if (delta.bornDuringWindow) ", né pendant la fenêtre" else ""
            appendLine("  - ${delta.comm} (tid ${delta.tid}) : " +
                "${BatteryReportFormat.cpuMs(delta.deltaMs)}${share(delta.deltaMs)}$born")
        }
        val sumMs = deltas.sumOf { it.deltaMs }
        appendLine("- somme des fils vivants : ${BatteryReportFormat.cpuMs(sumMs)}${share(sumMs)}")
        if (cpuDeltaMs >= 0L) {
            val unattributed = cpuDeltaMs - sumMs
            appendLine("- non attribué (processus − somme des fils vivants) : " +
                "${BatteryReportFormat.cpuMs(unattributed.coerceAtLeast(0L))}" +
                if (unattributed < 0L) " (somme supérieure au processus : arrondis des ticks)" else "")
        }
        val bornCount = deltas.count { it.bornDuringWindow }
        appendLine("- fils vivants : ${deltas.size} (dont $bornCount nés pendant la fenêtre)")
    }

    private fun StringBuilder.appendSurfaceSection(elapsed: Long) {
        appendLine("Dessins par surface (écouteur de dessin, diagnostic activé seulement) :")
        val seg = screenSnapshot()
        BatterySurface.entries.forEach { surface ->
            val stats = surfaceStats.getValue(surface)
            val drawsOn = (stats.draws.get() - stats.drawsScreenOff.get())
                .coerceAtLeast(0L)
            val perMinOn = if (seg.screenOnMs > 0L) {
                String.format(Locale.FRANCE, "%.1f/min écran allumé",
                    drawsOn * 60_000.0 / seg.screenOnMs)
            } else "—/min écran allumé"
            appendLine("- ${surface.label} : ${stats.draws.get()} dessins " +
                "(${BatteryReportFormat.perMinute(stats.draws.get(), elapsed)} session, " +
                "$perMinOn), dont ${stats.drawsScreenOff.get()} écran éteint, " +
                "max ${stats.maxDrawsPerSecond} dessins/s, " +
                "${stats.updateLayouts.get()} updateLayout")
            appendLine("  intervalles entre dessins d'une même fenêtre : " +
                "<16 ms : ${stats.histLt16.get()}, 16-33 ms : ${stats.hist16To33.get()}, " +
                "33-100 ms : ${stats.hist33To100.get()}, ≥100 ms : ${stats.histGe100.get()}")
            val rec = reconciliation(surface)
            appendLine("  réconciliation : agrégat ${rec.aggregate} = " +
                "vivantes ${rec.live} + retirées ${rec.retired} + " +
                "repris sauvegarde ${rec.restored} + débordement plafond " +
                "${rec.overflow} + écart résiduel ${rec.residual}")
        }
    }

    /**
     * BUG-020 : dessins par fenêtre île séparés (taille px et
     * dessins/min par fenêtre), pour localiser principale vs
     * relais/secondaire au lieu de l'agrégat « Île ». Fenêtre
     * retirée pendant la fenêtre : ses dessins restent dans
     * l'agrégat par surface mais plus ici, le rapport le dit.
     */
    private fun StringBuilder.appendIslandWindowDrawSection(elapsed: Long) {
        appendLine("Dessins par fenêtre île (séparés, diagnostic activé seulement) :")
        val nowElapsed = SystemClock.elapsedRealtime()
        data class LiveRow(
            val name: String, val width: Int, val height: Int,
            val draws: Long, val drawsOff: Long, val attached: Boolean,
            val attachmentMs: Long, val attachmentOnMs: Long
        )
        val islandWindows = synchronized(windows) {
            windows.entries
                .filter { it.value.surface == BatterySurface.Island }
                .map { (view, entry) ->
                    val params = entry.params?.get()
                    val width = when {
                        view.width > 0 -> view.width
                        params != null && params.width > 0 -> params.width
                        else -> 0
                    }
                    val height = when {
                        view.height > 0 -> view.height
                        params != null && params.height > 0 -> params.height
                        else -> 0
                    }
                    LiveRow(
                        entry.windowName ?: "sans rôle", width, height,
                        entry.draws.get(), entry.drawsScreenOff.get(),
                        view.isAttachedToWindow,
                        entry.attachmentMs(nowElapsed),
                        entry.attachmentScreenOnMs(nowElapsed)
                    )
                }
                .sortedByDescending { it.draws }
        }
        if (islandWindows.isEmpty()) {
            appendLine("- aucune fenêtre île vivante enregistrée")
        }
        islandWindows.forEach { row ->
            val rateOn = if (row.attachmentOnMs > 0L) {
                String.format(Locale.FRANCE, "%.1f dessins/s attachement écran allumé",
                    (row.draws - row.drawsOff).coerceAtLeast(0L) * 1000.0 / row.attachmentOnMs)
            } else "taux écran allumé inconnu"
            appendLine("- île ${row.name} vivante : ${row.width}×${row.height} px, " +
                "${row.draws} dessins (${BatteryReportFormat.perMinute(row.draws, elapsed)} session, " +
                "$rateOn), dont ${row.drawsOff} écran éteint, " +
                "attachement ${BatteryReportFormat.duration(row.attachmentMs / 1000L)} " +
                "dont écran allumé ${BatteryReportFormat.duration(row.attachmentOnMs / 1000L)}" +
                if (row.attached) "" else " (non attachée)")
        }
        val retired = synchronized(windows) {
            retiredWindows.entries
                .filter { it.key.surface == BatterySurface.Island }
                .map { it.key to it.value }
                .sortedByDescending { it.second.draws }
        }
        retired.forEach { (key, stats) ->
            val rate = if (stats.lifetimeMs > 0L) {
                String.format(Locale.FRANCE, "%.1f/min d'attachement",
                    stats.draws * 60_000.0 / stats.lifetimeMs)
            } else "durée inconnue"
            val rateOn = if (stats.lifetimeScreenOnMs > 0L) {
                String.format(Locale.FRANCE, "%.1f dessins/s attachement écran allumé",
                    (stats.draws - stats.drawsScreenOff).coerceAtLeast(0L) * 1000.0 /
                        stats.lifetimeScreenOnMs)
            } else "taux écran allumé inconnu"
            appendLine("- île ${key.name} retirée : ${key.widthPx}×${key.heightPx} px, " +
                "${stats.count} instance(s), ${stats.draws} dessins " +
                "(${BatteryReportFormat.perMinute(stats.draws, elapsed)} session, $rate, $rateOn, " +
                "dont ${stats.drawsScreenOff} écran éteint, " +
                "max ${stats.maxDrawsOneWindow} sur une fenêtre, " +
                "durée cumulée ${BatteryReportFormat.duration(stats.lifetimeMs / 1000L)} " +
                "dont écran allumé ${BatteryReportFormat.duration(stats.lifetimeScreenOnMs / 1000L)})")
        }
        if (retired.isEmpty()) {
            appendLine("- aucune fenêtre île retirée pendant la mesure")
        }
        val overflow = synchronized(windows) { retiredOverflow[BatterySurface.Island] }
        if (overflow != null && overflow.count > 0L) {
            appendLine("- île retirées hors plafond de clés : ${overflow.count} instance(s), " +
                "${overflow.draws} dessins, durée cumulée " +
                "${BatteryReportFormat.duration(overflow.lifetimeMs / 1000L)} dont écran allumé " +
                BatteryReportFormat.duration(overflow.lifetimeScreenOnMs / 1000L))
        }
        // Rôles des autres surfaces : durées agrégées vivantes+retirées.
        BatterySurface.entries.filter { it != BatterySurface.Island }.forEach { surface ->
            val liveRows = synchronized(windows) {
                windows.values.filter { it.surface == surface }.map {
                    Triple(it.windowName ?: "sans rôle", it.attachmentMs(nowElapsed),
                        it.attachmentScreenOnMs(nowElapsed))
                }
            }
            val retiredRows = synchronized(windows) {
                retiredWindows.entries.filter { it.key.surface == surface }
                    .map { Triple(it.key.name, it.value.lifetimeMs, it.value.lifetimeScreenOnMs) }
            }
            (liveRows + retiredRows).groupBy { it.first }.forEach { (role, rows) ->
                appendLine("- ${surface.label} $role : attachement cumulé " +
                    "${BatteryReportFormat.duration(rows.sumOf { it.second } / 1000L)} " +
                    "dont écran allumé " +
                    BatteryReportFormat.duration(rows.sumOf { it.third } / 1000L))
            }
        }
    }


    /**
     * BUG-020 : instances de fenêtres par rôle — union murale/allumée,
     * chevauchement (somme − union : > 0 = doublons simultanés prouvés),
     * max simultanées, taux sur l'union allumée (dénominateur honnête,
     * correctif du taux fictif 145,2/s de la mesure 1.11.35).
     */
    private fun StringBuilder.appendWindowInstanceSection() {
        val now = SystemClock.elapsedRealtime()
        val snap = windowTracker.snapshot(now)
        appendLine("Instances de fenêtres par rôle (id, naissance/retrait, " +
            "union et chevauchement) :")
        if (snap.roles.isEmpty()) {
            appendLine("- aucune instance suivie pendant la fenêtre")
        }
        snap.roles.forEach { role ->
            val rate = role.drawsPerSecondScreenOnUnion?.let {
                String.format(Locale.FRANCE, "%.1f dessins/s sur l'union allumée", it)
            } ?: "taux allumé inconnu"
            appendLine("- ${role.role} : ${role.instances} instance(s) " +
                "(${role.liveInstances} vivante(s), max ${role.maxSimultaneous} " +
                "simultanée(s)), ${role.draws} dessins dont " +
                "${role.drawsScreenOff} écran éteint, $rate, " +
                "mural somme ${BatteryReportFormat.duration(role.wallSumMs / 1000L)} / " +
                "union ${BatteryReportFormat.duration(role.wallUnionMs / 1000L)} / " +
                "chevauchement ${BatteryReportFormat.duration(role.wallOverlapMs / 1000L)}, " +
                "allumé somme ${BatteryReportFormat.duration(role.screenOnSumMs / 1000L)} / " +
                "union ${BatteryReportFormat.duration(role.screenOnUnionMs / 1000L)} / " +
                "chevauchement ${BatteryReportFormat.duration(role.screenOnOverlapMs / 1000L)}")
        }
        snap.instances.sortedByDescending { it.draws }.take(12).forEach { instance ->
            appendLine("  - #${instance.id} ${instance.role} : " +
                (if (instance.live) "vivante" else "retirée") +
                ", ${instance.draws} dessins, mural " +
                "${BatteryReportFormat.duration(instance.wallMs(now) / 1000L)} dont allumé " +
                BatteryReportFormat.duration(instance.screenOnMs(now) / 1000L))
        }
        if (snap.retiredDropped > 0L) {
            appendLine("- instances retirées hors anneau borné : " +
                "${snap.retiredDropped} (plus anciennes écartées)")
        }
        if (snap.anomalyCount > 0L) {
            appendLine("- anomalies d'invariants : ${snap.anomalyCount} " +
                "(dernières : ${snap.anomalies.joinToString(" ; ")})")
        } else {
            appendLine("- anomalies d'invariants : aucune")
        }
    }

    private fun StringBuilder.appendAmbientSection() {
        appendLine("Animations ambiantes / infinies (par nom et visibilité, " +
            "registre tenu en continu, transitions seulement) :")
        val rows = ambientSnapshot()
        if (rows.isEmpty()) {
            appendLine("- aucune animation ambiante demandée pendant la fenêtre")
            return
        }
        rows.forEach { row ->
            val active = if (row.visibility == AmbientVisibility.Visible) {
                ", ${BatteryReportFormat.duration(row.activeSeconds)} actives cumulées"
            } else {
                ""
            }
            appendLine("- ${row.name.label} [${row.visibility.label}] : " +
                "${row.current} en cours, ${row.starts} démarrage(s)$active")
        }
        appendLine("- « masquée / carte fermée » = demandée mais arrêtée par le " +
            "gate de visibilité (aucune boucle, valeur figée) ; une ligne " +
            "« visible » au repos nomme ce qui redessine encore l'île.")
    }

    private fun StringBuilder.appendDurationSection() {
        appendLine("Durées mesurées (appels, total, moyenne, maximum) :")
        timedCounters.forEach { (label, counter) ->
            val snap = counter.snapshot()
            appendLine("- $label : ${snap.count} appels, total " +
                "${BatteryReportFormat.ms(snap.totalNs)}, moyenne " +
                "${BatteryReportFormat.ms(snap.averageNs)}, max " +
                BatteryReportFormat.ms(snap.maxNs))
        }
        appendLine("- textes bande de statistiques changés : ${statsTextChanges.get()}")
    }

    private fun StringBuilder.appendWindowSection() {
        val inventory = synchronized(windows) {
            windows.entries.map { (view, entry) ->
                val params = entry.params?.get()
                val width = when {
                    view.width > 0 -> view.width
                    params != null && params.width > 0 -> params.width
                    else -> 0
                }
                val height = when {
                    view.height > 0 -> view.height
                    params != null && params.height > 0 -> params.height
                    else -> 0
                }
                Triple(entry.surface, width to height, view.isAttachedToWindow)
            }
        }
        appendLine("Fenêtres vivantes des surfaces principales (registre, références faibles) :")
        if (inventory.isEmpty()) {
            appendLine("- aucune fenêtre enregistrée")
            return
        }
        var totalPx = 0L
        BatterySurface.entries.forEach { surface ->
            val ofSurface = inventory.filter { it.first == surface }
            if (ofSurface.isEmpty()) return@forEach
            val sizes = ofSurface.joinToString(", ") { (_, size, attached) ->
                totalPx += size.first.toLong() * size.second.toLong()
                "${size.first}×${size.second} px" + if (attached) "" else " (non attachée)"
            }
            appendLine("- ${surface.label} : ${ofSurface.size} fenêtre(s) : $sizes")
        }
        val megaPx = String.format(Locale.FRANCE, "%.2f", totalPx / 1_000_000.0)
        appendLine("- surface totale des fenêtres enregistrées : $totalPx px ($megaPx Mpx)")
    }

    private fun StringBuilder.appendJournalSection() {
        appendLine("Journal (enregistrement des logs) :")
        val record = logRecordTime.snapshot()
        appendLine("- record() : ${record.count} appels, total " +
            "${BatteryReportFormat.ms(record.totalNs)}, moyenne " +
            "${BatteryReportFormat.ms(record.averageNs)}, max " +
            BatteryReportFormat.ms(record.maxNs))
        val disk = logDiskWriteTime.snapshot()
        appendLine("- écriture disque (fil d'écriture) : ${disk.count} écritures, total " +
            "${BatteryReportFormat.ms(disk.totalNs)}, moyenne " +
            "${BatteryReportFormat.ms(disk.averageNs)}, max " +
            BatteryReportFormat.ms(disk.maxNs))
    }


    /**
     * BUG-020 outil de trace (demande Miai) : timeline par
     * seconde, transition vers la boucle pleine et écritures
     * d'état Compose échantillonnées avec fonction écrivante.
     * Les compteurs agrégés ne disent pas quand la boucle
     * s'arme ; cette section corrèle dessins/s, couches,
     * largeur, notifications et écritures d'état dans le temps.
     */
    private fun StringBuilder.appendFrameTraceSection() {
        appendLine("Trace frames et écritures d'état (diagnostic seulement) :")
        val buckets = frameTrace.snapshot()
        if (buckets.isEmpty()) {
            appendLine("- aucune trace : diagnostic activé trop récemment ou " +
                "processus redémarré depuis la dernière mesure")
        } else {
            val first = buckets.first().startElapsedMs
            fun rel(bucket: FrameTrace.Bucket): Long =
                (bucket.startElapsedMs - first) / 1000L
            val peak = buckets.maxByOrNull { it.islandDraws }
            appendLine("- secondes tracées : ${buckets.size} " +
                "(anneau borné 30 min, seau d'1 s)")
            if (peak != null) {
                appendLine("- pic dessins île : ${peak.islandDraws}/s à " +
                    "t+${rel(peak)} s (coque ${peak.shellExec}/s, " +
                    "valeur ${peak.valueDraw}/s, secondaire " +
                    "${peak.secondaryExec}/s, taille ${peak.animatedSizeExec}/s, " +
                    "largeur ${peak.widthChanges} changements/s, " +
                    "écritures d'état ${peak.stateWrites}/s)")
            }
            val loopAt = FrameTrace.firstSustainedLoopSecond(buckets)
            if (loopAt >= 0L) {
                val loopRel = (loopAt - first) / 1000L
                appendLine("- première boucle soutenue (>30 dessins/s, 5 s) : " +
                    "t+$loopRel s")
                buckets.filter {
                    it.startElapsedMs in (loopAt - 10_000L) until (loopAt + 5_000L)
                }.forEach { b ->
                    appendLine("- t+${rel(b)} s : dessins ${b.islandDraws}/s, " +
                        "coque ${b.shellExec}/s, valeur ${b.valueDraw}/s, " +
                        "secondaire ${b.secondaryExec}/s, taille " +
                        "${b.animatedSizeExec}/s, largeur ${b.widthChanges}/s, " +
                        "notifications ${b.notifications}, écritures " +
                        "d'état ${b.stateWrites}/s")
                }
            } else {
                appendLine("- aucune boucle soutenue (>30 dessins/s, 5 s) " +
                    "dans la trace")
            }
            // Timeline par minute : moyenne dessins/s et max.
            val byMinute = buckets.groupBy { rel(it) / 60L }
            byMinute.entries.sortedBy { it.key }.forEach { (minute, list) ->
                val avg = list.sumOf { it.islandDraws }.toDouble() / list.size
                val max = list.maxOf { it.islandDraws }
                val notif = list.sumOf { it.notifications }
                val writes = list.sumOf { it.stateWrites }
                appendLine("- minute ${minute + 1} : dessins île " +
                    String.format(Locale.FRANCE, "%.1f", avg) +
                    "/s en moyenne, max $max/s, notifications $notif, " +
                    "écritures d'état $writes")
            }
        }
        val (totalWrites, writeEntries) = stateWriteTrace.snapshot()
        appendLine("- écritures d'état Compose observées : $totalWrites " +
            "(observateur global, diagnostic seulement ; pile " +
            "échantillonnée, fonction écrivante indicative)")
        writeEntries.take(20).forEach { (name, entry) ->
            val callers = entry.callers.entries
                .sortedByDescending { it.value }.take(5)
                .joinToString(" ; ") { "${it.key} (×${it.value})" }
            appendLine("- écritures $name : ${entry.writes}, " +
                "instances distinctes ${if (entry.instancesCapped) "≥" else ""}" +
                "${entry.instances.size}" +
                if (callers.isNotBlank()) {
                    ", écrivains échantillonnés (1 pile/16) : $callers" +
                        if (entry.otherCallerSamples > 0) {
                            " ; autres ×${entry.otherCallerSamples}"
                        } else ""
                } else "")
        }
    }

    private fun StringBuilder.appendDiagnosticCostSection(captureMs: Long) {
        val timedSamples = timedCounters.sumOf { it.second.snapshot().count } +
            logRecordTime.snapshot().count + logDiskWriteTime.snapshot().count
        appendLine("Coût du diagnostic lui-même :")
        appendLine("- lectures /proc des fils : ${procCaptures.get()} " +
            "(base + rapports, dernière lecture $captureMs ms)")
        appendLine("- appels de l'écouteur de dessin : ${drawListenerCalls.get()}")
        appendLine("- échantillons chronométrés : $timedSamples")
        appendLine("- diagnostic coupé : aucun /proc, aucun nanoTime, " +
            "aucun écouteur de dessin ni d'écran ; seuls les add/remove/updateLayout " +
            "déjà existants touchent le registre de fenêtres, et les " +
            "démarrages/arrêts d'animations ambiantes leur registre " +
            "(transitions seulement, zéro par frame)")
    }

    private fun StringBuilder.appendLimitsSection() {
        appendLine("Limites de ce rapport :")
        appendLine("- GPU, SurfaceFlinger et travail système hors du processus : hors champ")
        appendLine("- fils morts pendant la fenêtre : leur CPU tombe dans le non attribué")
        appendLine("- noms de fils tronqués à 15 caractères par le noyau")
        appendLine("- max dessins/s : par seconde calendaire, pas fenêtre glissante ; " +
            "histogramme agrégé par surface, intervalles mesurés par fenêtre")
        appendLine("- compteurs repris de la sauvegarde périodique (2 min) après " +
            "redémarrage ; le trou du processus mort est en écran inconnu, " +
            "et les fenêtres d'avant redémarrage sont dans « repris sauvegarde »")
    }

    private const val MAX_TOP_PACKAGES = 32
    private const val OTHER_PACKAGE = "(autres paquets)"
}
