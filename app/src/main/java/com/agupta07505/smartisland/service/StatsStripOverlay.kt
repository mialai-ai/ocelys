/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * DEMANDE-011 : fine bande flottante de statistiques locales.
 * Garde-fous tactiles (BUG-005, tactile totalement bloqué) : la
 * fenêtre est bornée à la bande elle-même. Par défaut elle reste
 * traversante, sauf le double clic de déplacement demandé en
 * DEMANDE-016 : la seule surface de la bande devient alors
 * tactile (un appui simple dessus est capté, dit dans les
 * réglages et désactivable pour revenir au traversant total).
 * Non focalisable,
 * jamais plein écran. Retrait immédiat : désactivation, exception
 * « panneaux interdits », écran éteint (quiescence), arrêt
 * d'urgence Haut-Bas ×3 ou arrêt du service, via l'hôte.
 * Batterie : le minuteur ne tourne que bande visible et écran
 * allumé, au rythme choisi (2 à 30 s) ; aucun réveil, aucun
 * écouteur permanent, texte redessiné seulement s'il change.
 * Aucune permission nouvelle : batterie (intention système
 * collante), RAM (ActivityManager), stockage (StatFs) et CPU
 * (/proc/stat agrégé, seulement si Android laisse le lire ; sinon
 * le segment est simplement absent, dit dans les réglages).
 * Les valeurs sont lues localement et jamais conservées.
 */

package com.agupta07505.smartisland.service

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.StatFs
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.BurnInSurfaceConfig
import com.agupta07505.smartisland.model.OcelysIslandRules
import com.agupta07505.smartisland.model.StatsStripAnchor
import com.agupta07505.smartisland.model.StatsStripItem
import com.agupta07505.smartisland.model.StatsStripLayout
import com.agupta07505.smartisland.model.StatsStripOrientation
import com.agupta07505.smartisland.model.StatsStripPosition
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.BatterySurface
import com.agupta07505.smartisland.util.OcelysMessage
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pont réglages -> service pour lancer le déplacement au doigt.
 * Enregistré par l'hôte quand le service vit, retiré à l'arrêt :
 * le bouton des réglages sait ainsi dire honnêtement si le mode
 * déplacement est disponible.
 */
object StatsStripMoveBridge {
    @Volatile var startMove: (() -> Boolean)? = null
}

class StatsStripOverlayController(private val context: Context) {

    companion object {
        /** BUG-088 : dernière position effective et sa source, diagnostic borné. */
        @Volatile
        var lastPositionDiagnostic: String? = null
            private set
    }

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    // Batterie : service système en cache, pas de getSystemService par tick.
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val handler = Handler(Looper.getMainLooper())
    private val reader = StatsReader(context)

    private var view: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    // BUG-077 : poignée temporaire hors barre, sans largeur dans
    // la bande : elle ne change ni sa taille ni son clamp.
    private var handleView: TextView? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var tools: ToolsSettings = ToolsSettings.Default
    private var lastKey: List<Any?>? = null
    // Mode déplacement explicite (DEMANDE-011, précision du
    // 2026-12-20) : la bande ne devient tactile que pendant ce
    // mode, bornée à sa propre surface, non focalisable, et
    // redevient traversante dès le doigt levé ou après 30 s sans
    // toucher. Hors de ce mode, FLAG_NOT_TOUCHABLE en permanence.
    private var moveMode = false
    private var lastAllowed = true
    // DEMANDE-016 : application au premier plan (fournie par
    // l'hôte depuis ses événements de fenêtre, aucun sondage) et
    // détection du double clic, horloge monotone, aucun minuteur.
    private var foregroundPackage: String? = null

    /**
     * Issue #42 : paquet qui pilote la position par application.
     * Ocelys lui-même ne compte pas : déplacer la bande depuis les
     * réglages posait une position « pour Ocelys » et la bande
     * revenait à son ancienne place dans toutes les autres
     * applications, d'où une position apparemment aléatoire. Depuis
     * les réglages, on pose donc la position globale ; le double
     * clic dans une application pose toujours la sienne.
     */
    private fun effectivePackage(): String? =
        foregroundPackage?.takeIf { it != context.packageName }

    private var lastTapUpMs = 0L
    private var lastTapRawX = 0f
    private var lastTapRawY = 0f
    private var tapDownMs = 0L
    private var tapDownRawX = 0f
    private var tapDownRawY = 0f
    private var dragStartRawX = 0f
    private var dragStartRawY = 0f
    private var dragStartX = 0
    private var dragStartY = 0
    private val endMoveMode = Runnable { finishMoveMode(save = false) }

    // Issue #27 : anti-marquage de la bande fixe. Translation
    // visuelle seule (fenêtre et tactile inchangés), minuteur
    // seulement bande visible et option active, coupé par
    // removeAll (écran éteint, urgence) et suspendu pendant le
    // déplacement au doigt pour ne pas fausser la position posée.
    private var burnIn: BurnInSurfaceConfig = BurnInSurfaceConfig.Off
    private var burnInStep: Long = 0L
    private var burnInScheduled: Boolean = false
    private val burnInTick = object : Runnable {
        override fun run() {
            burnInScheduled = false
            val band = view ?: return
            if (!burnIn.enabled || band.parent == null || moveMode) return
            val interactive = powerManager?.isInteractive != false
            if (!interactive) {
                removeAll()
                return
            }
            burnInStep++
            applyBurnIn()
            scheduleBurnInTick()
        }
    }

    private fun scheduleBurnInTick() {
        if (burnInScheduled) return
        burnInScheduled = true
        handler.postDelayed(
            burnInTick,
            burnIn.intervalMinutes.coerceIn(1, 60) * 60_000L
        )
    }

    private fun cancelBurnInTick() {
        burnInScheduled = false
        handler.removeCallbacks(burnInTick)
    }

    /** Config effective posée par l'hôte ; idempotent. */
    fun setBurnIn(config: BurnInSurfaceConfig) {
        if (config == burnIn) return
        burnIn = config
        // Nouvel intervalle éventuel : repartir de maintenant.
        cancelBurnInTick()
        restartBurnInTimer()
    }

    private fun applyBurnIn() {
        val band = view ?: return
        if (!burnIn.enabled || moveMode) {
            band.translationX = 0f
            band.translationY = 0f
            return
        }
        val density = context.resources.displayMetrics.density
        val (xDp, yDp) = OcelysIslandRules.burnInOffset(
            burnInStep, burnIn.amplitudeDp
        )
        band.translationX = xDp * density
        band.translationY = yDp * density
    }

    private fun restartBurnInTimer() {
        // Sans repousser un minuteur déjà armé : un rafraîchissement
        // fréquent ne doit pas empêcher le pas d'avancer.
        applyBurnIn()
        val band = view
        if (burnIn.enabled && band?.parent != null && !moveMode) {
            scheduleBurnInTick()
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val current = view ?: return
            if (!tools.statsStrip.enabled || current.parent == null) return
            // Défense en profondeur : l'hôte coupe déjà écran
            // éteint, mais si un réveil nous échappe, on s'arrête
            // au lieu de continuer à lire des statistiques.
            val interactive = powerManager?.isInteractive != false
            if (!interactive) {
                removeAll()
                return
            }
            BatteryDiagnostics.onStatsTick()
            val textChanged = BatteryDiagnostics.timed(BatteryDiagnostics.statsTickTime) {
                refreshText()
            }
            if (textChanged) {
                BatteryDiagnostics.onStatsTextChanged()
            }
            // BUG-088 : réassertion bornée au rythme déjà choisi
            // (2 à 30 s, bande visible et écran allumé seulement).
            // Si le déplacement au changement d'application n'a
            // pas été déclenché ou pas pris par le système, la
            // fenêtre est replacée ici ; déjà en place = simple
            // comparaison, aucun updateViewLayout.
            applyDesiredPosition(measure = textChanged)
            handler.postDelayed(this, refreshDelayMs())
        }
    }

    /** Ancrage modèle -> gravité fenêtre. */
    private fun gravityFor(anchor: StatsStripAnchor): Int = when (anchor) {
        StatsStripAnchor.TopStart -> Gravity.TOP or Gravity.START
        StatsStripAnchor.TopCenter -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        StatsStripAnchor.TopEnd -> Gravity.TOP or Gravity.END
        StatsStripAnchor.BottomStart -> Gravity.BOTTOM or Gravity.START
        StatsStripAnchor.BottomCenter ->
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        StatsStripAnchor.BottomEnd -> Gravity.BOTTOM or Gravity.END
    }

    /**
     * Position fenêtre effective pour l'application courante
     * (BUG-088, résolution pure dans le modèle). [measure] vrai
     * quand le texte vient de changer de taille (issue #42 :
     * collage au bord droit recalculé sur la nouvelle largeur) ;
     * sinon la taille déjà posée suffit, aucun travail en plus.
     */
    private fun desiredLayout(band: TextView, measure: Boolean): StatsStripLayout {
        val metrics = context.resources.displayMetrics
        val strip = tools.statsStrip
        val needsSize = strip.positionFor(effectivePackage()) != null
        val (bandWidth, bandHeight) = when {
            !needsSize -> 0 to 0
            measure || band.width <= 0 || band.height <= 0 ->
                measuredSize(band)
            else -> band.width to band.height
        }
        val layout = strip.layoutFor(
            packageName = effectivePackage(),
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            bandWidthPx = bandWidth,
            bandHeightPx = bandHeight,
            edgeOffsetPx = dp(strip.edgeOffsetDp),
            sideOffsetPx = dp(strip.sideOffsetDp)
        )
        val effective = effectivePackage()
        val source = when {
            strip.perAppPosition && effective != null &&
                effective in strip.appPositions ->
                "position par application"
            strip.hasFreePosition -> "position libre globale"
            else -> "bord/alignement"
        }
        val diagnostic = "position bande de statistiques : source=" + source +
            " premierPlan=" + (foregroundPackage ?: "inconnu") +
            " paquetEffectif=" + (effective ?: "global") +
            " bord=" + strip.edge + " alignement=" + strip.alignment +
            " ancrage=" + layout.anchor +
            " x=" + layout.xPx + " y=" + layout.yPx +
            " libreGlobale=" + strip.freeXPercent + "/" + strip.freeYPercent +
            " positionsParApp=" + strip.appPositions.size
        if (diagnostic != lastPositionDiagnostic) {
            lastPositionDiagnostic = diagnostic
        }
        return layout
    }

    /**
     * Applique la position effective si la fenêtre n'y est pas
     * déjà. Retourne faux si le système refuse le déplacement :
     * la clé de cache est alors effacée pour que le prochain
     * refresh/tick réessaie au lieu de croire la bande en place
     * (BUG-088 : échec silencieux mis en cache, jamais réessayé).
     */
    private fun applyDesiredPosition(measure: Boolean = false): Boolean {
        if (moveMode) return true
        val band = view ?: return true
        val layout = params ?: return true
        if (band.parent == null) return true
        if (!tools.statsStrip.enabled || !lastAllowed) return true
        val desired = desiredLayout(band, measure)
        val gravity = gravityFor(desired.anchor)
        if (layout.gravity == gravity &&
            layout.x == desired.xPx && layout.y == desired.yPx
        ) {
            return true
        }
        layout.gravity = gravity
        layout.x = desired.xPx
        layout.y = desired.yPx
        val applied = runCatching {
            windowManager.updateViewLayout(band, layout)
            BatteryDiagnostics.onWindowUpdateLayout(
                band, BatterySurface.StatsStrip, layout
            )
        }.isSuccess
        if (!applied) lastKey = null
        return applied
    }

    private fun refreshDelayMs(): Long =
        (tools.statsStrip.refreshSeconds * 1_000f).toLong()
            .coerceIn(2_000L, 30_000L)

    /**
     * Aligne la bande sur les réglages. [allowed] = pas d'exception
     * « panneaux interdits » pour l'application au premier plan.
     * L'hôte appelle ceci à chaque reconstruction ; si rien de ce
     * qui concerne la bande n'a changé, on ne touche à rien et le
     * minuteur continue sans être repoussé.
     */
    fun update(
        settings: ToolsSettings,
        allowed: Boolean,
        foregroundPackage: String? = null
    ) {
        tools = settings
        lastAllowed = allowed
        this.foregroundPackage = foregroundPackage
        val strip = settings.statsStrip
        if (!strip.enabled || !allowed) {
            removeAll()
            return
        }
        val metrics = context.resources.displayMetrics
        val key = listOf<Any?>(
            strip, settings.statsStripOpacityPercent(), settings.panelOledBlack,
            metrics.widthPixels, metrics.heightPixels,
            // Position par application : seul le paquet compte, et
            // seulement si le mode est actif (sinon aucun réveil
            // de la bande aux changements d'application).
            if (strip.perAppPosition) effectivePackage() else null
        )
        if (moveMode && view?.parent != null) {
            // Sous le doigt de Miai : ne pas reconstruire la
            // fenêtre, seuls les réglages frais sont gardés.
            lastKey = key
            return
        }
        if (key == lastKey && view?.parent != null) return
        lastKey = key
        val band = view ?: buildView().also { view = it }
        applyStyle(band, settings)
        val layout = params ?: WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Jamais focalisable. Tactile seulement si le double
            // clic de déplacement est activé (surface bornée à la
            // bande) ; sinon traversante comme avant.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).also { params = it }
        layout.flags = if (strip.doubleTapMove) {
            layout.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            layout.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        refreshText()
        // BUG-088 : même résolution pure que la réassertion au
        // tick et au changement d'application, une seule chaîne
        // réglage -> fenêtre (position libre par app/globale en
        // pourcentage d'écran, issue #42, ou bord/alignement).
        val desired = desiredLayout(band, measure = true)
        layout.gravity = gravityFor(desired.anchor)
        layout.x = desired.xPx
        layout.y = desired.yPx
        if (band.parent == null) {
            if (!runCatching { windowManager.addView(band, layout) }.isSuccess) {
                view = null
                params = null
                lastKey = null
                return
            }
            BatteryDiagnostics.registerWindow(band, BatterySurface.StatsStrip, layout)
        } else if (!runCatching {
                windowManager.updateViewLayout(band, layout)
                BatteryDiagnostics.onWindowUpdateLayout(band, BatterySurface.StatsStrip, layout)
            }.isSuccess
        ) {
            // BUG-088 : déplacement refusé par le système, ne pas
            // le mettre en cache comme fait ; le tick réessaiera.
            lastKey = null
        }
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, refreshDelayMs())
        restartBurnInTimer()
    }

    fun invalidate() {
        lastKey = null
    }

    /**
     * Paquet au premier plan à jour même quand le refresh de
     * l'hôte est court-circuité (même position effective) : un
     * déplacement au double clic doit sauvegarder pour la bonne
     * application.
     *
     * BUG-088 : l'affectation seule ne déplaçait rien quand le
     * refresh complet était court-circuité ou n'avait pas été
     * déclenché. La position effective de la nouvelle
     * application est donc appliquée ici, immédiatement ;
     * déjà en place = simple comparaison, aucun déplacement.
     */
    fun setForegroundPackage(packageName: String?) {
        if (moveMode) return
        foregroundPackage = packageName
        applyDesiredPosition()
    }

    /** Retrait immédiat et arrêt du minuteur (urgence, écran éteint…). */
    fun removeAll() {
        cancelBurnInTick()
        handler.removeCallbacks(endMoveMode)
        moveMode = false
        lastTapUpMs = 0L
        handler.removeCallbacks(tick)
        lastKey = null
        reader.resetTransient()
        view?.let { band ->
            band.animate().cancel()
            BatteryDiagnostics.unregisterWindow(band)
            if (band.parent != null) {
                runCatching { windowManager.removeView(band) }
            }
        }
        view = null
        params = null
        removeHandle()
    }

    /**
     * Entre en mode déplacement, seulement sur demande explicite
     * depuis les réglages et bande visible. La fenêtre reste
     * bornée à la bande (un peu plus de marge pour le doigt),
     * non focalisable ; elle redevient traversante au doigt levé
     * ou après 30 s. Retourne faux si la bande n'est pas là.
     */
    fun startMoveMode(showHint: Boolean = true): Boolean {
        val band = view ?: return false
        val layout = params ?: return false
        if (band.parent == null || !tools.statsStrip.enabled) return false
        if (moveMode) return true
        moveMode = true
        cancelBurnInTick()
        applyBurnIn()
        // BUG-077 : ni libellé « Déplacer » ni marge en plus, la
        // bande garde exactement sa taille normale et peut donc
        // être collée à 0 du bord. La poignée est hors barre.
        applyStyle(band, tools)
        refreshText()
        layout.flags = layout.flags and
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching {
            windowManager.updateViewLayout(band, layout)
            BatteryDiagnostics.onWindowUpdateLayout(band, BatterySurface.StatsStrip, layout)
        }
            .onFailure {
                moveMode = false
                return false
            }
        showHandle()
        handler.removeCallbacks(endMoveMode)
        handler.postDelayed(endMoveMode, MOVE_MODE_TIMEOUT_MS)
        if (showHint) {
            OcelysMessage.show(context, R.string.stats_strip_move_hint, long = true)
        }
        return true
    }

    /** Sort du mode déplacement ; [save] mémorise la position. */
    private fun finishMoveMode(save: Boolean) {
        handler.removeCallbacks(endMoveMode)
        if (!moveMode) return
        moveMode = false
        removeHandle()
        val band = view
        val layout = params
        if (save && band != null && layout != null && band.parent != null) {
            val metrics = context.resources.displayMetrics
            // BUG-077 : taille inchangée en déplacement, position
            // directe. Issue #42 : pourcentage du bord gauche/haut
            // sur l'écran, collage franc aux bords, et position
            // globale quand le déplacement vient des réglages
            // (effectivePackage), par application sinon.
            val current = ToolsStore.load(context)
            val saved = current.copy(
                statsStrip = current.statsStrip.withMovedPosition(
                    effectivePackage(),
                    StatsStripPosition.percentFor(
                        layout.x, metrics.widthPixels, band.width
                    ),
                    StatsStripPosition.percentFor(
                        layout.y, metrics.heightPixels, band.height
                    )
                )
            )
            tools = saved
            ToolsStore.save(context, saved)
            OcelysMessage.show(context, R.string.stats_strip_move_saved)
        }
        if (band != null && layout != null && band.parent != null) {
            // Retour immédiat à l'état normal : traversante, ou
            // tactile bornée si le double clic est activé.
            removeHandle()
            layout.flags = if (tools.statsStrip.doubleTapMove) {
                layout.flags and
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            } else {
                layout.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            applyStyle(band, tools)
            refreshText()
            lastKey = null
            update(tools, allowed = lastAllowed, foregroundPackage)
            restartBurnInTimer()
        }
    }

    /**
     * Toucher sur la bande. Hors déplacement : seul le double
     * clic compte (DEMANDE-016) — le second appui, bref et proche
     * du premier, entre en déplacement et le glisser continue
     * sous le même doigt. En déplacement : glisser borné.
     */
    private fun onBandTouch(event: MotionEvent): Boolean {
        if (!moveMode) {
            if (!tools.statsStrip.doubleTapMove) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val now = event.eventTime
                    val near = kotlin.math.abs(event.rawX - lastTapRawX) <= dp(48f) &&
                        kotlin.math.abs(event.rawY - lastTapRawY) <= dp(48f)
                    if (lastTapUpMs > 0L && now - lastTapUpMs <= DOUBLE_TAP_MS && near) {
                        lastTapUpMs = 0L
                        if (!startMoveMode(showHint = false)) return true
                        return onMoveTouch(event)
                    }
                    tapDownMs = now
                    tapDownRawX = event.rawX
                    tapDownRawY = event.rawY
                }
                MotionEvent.ACTION_UP -> {
                    val brief = event.eventTime - tapDownMs <= TAP_MAX_MS
                    val still = kotlin.math.abs(event.rawX - tapDownRawX) <= dp(24f) &&
                        kotlin.math.abs(event.rawY - tapDownRawY) <= dp(24f)
                    if (brief && still) {
                        lastTapUpMs = event.eventTime
                        lastTapRawX = event.rawX
                        lastTapRawY = event.rawY
                    } else {
                        lastTapUpMs = 0L
                    }
                }
                MotionEvent.ACTION_CANCEL -> lastTapUpMs = 0L
            }
            return true
        }
        return onMoveTouch(event)
    }

    /** Glisser du mode déplacement : borné à l'écran, un doigt. */
    private fun onMoveTouch(event: MotionEvent): Boolean {
        if (!moveMode) return false
        val band = view ?: return false
        val layout = params ?: return false
        val metrics = context.resources.displayMetrics
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handler.removeCallbacks(endMoveMode)
                val loc = IntArray(2)
                band.getLocationOnScreen(loc)
                layout.gravity = Gravity.TOP or Gravity.START
                layout.x = loc[0]
                layout.y = loc[1]
                dragStartRawX = event.rawX
                dragStartRawY = event.rawY
                dragStartX = layout.x
                dragStartY = layout.y
                runCatching {
            windowManager.updateViewLayout(band, layout)
            BatteryDiagnostics.onWindowUpdateLayout(band, BatterySurface.StatsStrip, layout)
        }
            }
            MotionEvent.ACTION_MOVE -> {
                val maxX = (metrics.widthPixels - band.width).coerceAtLeast(0)
                val maxY = (metrics.heightPixels - band.height).coerceAtLeast(0)
                // BUG-077 : aimantation franche à 0 (et au bord
                // opposé) dans les derniers dp, collable tout au bord.
                layout.x = snapToEdge(
                    (dragStartX + (event.rawX - dragStartRawX).toInt())
                        .coerceIn(0, maxX), maxX
                )
                layout.y = snapToEdge(
                    (dragStartY + (event.rawY - dragStartRawY).toInt())
                        .coerceIn(0, maxY), maxY
                )
                runCatching {
            windowManager.updateViewLayout(band, layout)
            BatteryDiagnostics.onWindowUpdateLayout(band, BatterySurface.StatsStrip, layout)
        }
                updateHandlePosition()
            }
            MotionEvent.ACTION_UP -> finishMoveMode(save = true)
            MotionEvent.ACTION_CANCEL -> finishMoveMode(save = false)
            else -> return false
        }
        return true
    }

    private fun snapToEdge(value: Int, max: Int): Int = when {
        value <= dp(12f) -> 0
        value >= max - dp(12f) -> max
        else -> value
    }

    /** Poignée temporaire hors barre, non tactile, bornée. */
    private fun showHandle() {
        val band = view ?: return
        if (band.parent == null || handleView?.parent != null) {
            updateHandlePosition()
            return
        }
        val handle = TextView(context).apply {
            text = "⠿"
            isClickable = false
            isFocusable = false
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(6f), dp(2f), dp(6f), dp(2f))
            background = GradientDrawable().apply {
                cornerRadius = dp(999f).toFloat()
                setColor(Color.argb(230, 16, 19, 24))
                setStroke(dp(2f), Color.argb(255, 0, 200, 255))
            }
        }
        val layout = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        handleView = handle
        handleParams = layout
        if (!runCatching { windowManager.addView(handle, layout) }.isSuccess) {
            handleView = null
            handleParams = null
            return
        }
        updateHandlePosition()
    }

    private fun updateHandlePosition() {
        val band = view ?: return
        val handle = handleView ?: return
        val layout = handleParams ?: return
        if (handle.parent == null) return
        val metrics = context.resources.displayMetrics
        val loc = IntArray(2)
        band.getLocationOnScreen(loc)
        handle.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val hw = handle.measuredWidth
        val hh = handle.measuredHeight
        // Côté intérieur : à droite si la bande est à gauche,
        // sinon à gauche ; jamais hors écran, jamais sur la bande.
        val rightX = loc[0] + band.width + dp(6f)
        layout.x = if (rightX + hw <= metrics.widthPixels) {
            rightX
        } else {
            (loc[0] - hw - dp(6f)).coerceAtLeast(0)
        }
        layout.y = (loc[1] + (band.height - hh) / 2)
            .coerceIn(0, (metrics.heightPixels - hh).coerceAtLeast(0))
        runCatching { windowManager.updateViewLayout(handle, layout) }
    }

    private fun removeHandle() {
        handleView?.let { handle ->
            if (handle.parent != null) {
                runCatching { windowManager.removeView(handle) }
            }
        }
        handleView = null
        handleParams = null
    }

    private fun measuredSize(band: TextView): Pair<Int, Int> {
        val metrics = context.resources.displayMetrics
        band.measure(
            View.MeasureSpec.makeMeasureSpec(
                (metrics.widthPixels * 0.96f).toInt(),
                View.MeasureSpec.AT_MOST
            ),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        return band.measuredWidth to band.measuredHeight
    }

    /** Rend vrai si le texte affiché a changé (diagnostic batterie). */
    private fun refreshText(): Boolean {
        val band = view ?: return false
        val column =
            tools.statsStrip.orientation == StatsStripOrientation.Column
        // BUG-077 : aucun libellé « Déplacer » dans la bande, il
        // l'élargissait et empêchait de la coller au bord.
        val base = reader.text(tools.statsStrip.effectiveItems, column)
        // Compteur de pas (#29) : segment ajouté seulement si
        // l'emplacement bande est coché et la valeur connue ;
        // capteur absent ou permission refusée = segment masqué.
        val steps = stepSegment()
        val text = if (steps == null) base else {
            base + (if (column) "\n" else " · ") + steps
        }
        if (band.text?.toString() != text) {
            band.text = text
            return true
        }
        return false
    }


    /** Segment pas de la bande, selon ses coches ; null = masqué. */
    private fun stepSegment(): String? {
        val settings = tools.stepCounter
        if (!settings.surfaceEnabled(
                com.agupta07505.smartisland.model.StepSurface.StatsStrip
            )
        ) {
            return null
        }
        val state = StepCounterController.state.value
        if (!state.ready) return null
        val fmt = java.text.NumberFormat.getIntegerInstance(Locale.FRENCH)
        val parts = mutableListOf<String>()
        if (settings.statsToday) {
            parts += fmt.format(state.todaySteps) + " pas"
        }
        if (settings.statsGoal) {
            val percent = (state.progress(settings.effectiveGoal) * 100)
                .toInt().coerceIn(0, 100)
            parts += percent.toString() + " %"
        }
        if (settings.statsHistory) {
            parts += "7 j : " + fmt.format(state.lastSevenDaysTotal())
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun buildView(): TextView = TextView(context).apply {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(Color.WHITE)
        elevation = dp(6f).toFloat()
        setPadding(dp(10f), dp(3f), dp(10f), dp(3f))
        contentDescription =
            context.getString(R.string.stats_strip_move_description)
        // N'écoute que pendant le mode déplacement explicite ;
        // hors de ce mode la fenêtre est FLAG_NOT_TOUCHABLE et
        // aucun événement n'arrive jusqu'ici.
        setOnTouchListener { _, event -> onBandTouch(event) }
    }

    private fun applyStyle(band: TextView, settings: ToolsSettings) {
        val metrics = context.resources.displayMetrics
        band.maxWidth = (metrics.widthPixels * 0.96f).toInt()
        val column =
            settings.statsStrip.orientation == StatsStripOrientation.Column
        band.maxLines = if (column) {
            settings.statsStrip.effectiveItems.size + 1
        } else {
            1
        }
        band.gravity = if (column) Gravity.CENTER else Gravity.START
        band.setTextSize(
            TypedValue.COMPLEX_UNIT_SP,
            settings.statsStrip.textSizeSp.coerceIn(9f, 16f)
        )
        val alpha = (settings.statsStripOpacityPercent() * 255f / 100f)
            .toInt().coerceIn(0, 255)
        band.background = GradientDrawable().apply {
            cornerRadius = if (column) dp(18f).toFloat() else dp(999f).toFloat()
            // Même fond que les panneaux, noir pur OLED si choisi.
            if (settings.panelOledBlack) {
                setColor(Color.argb(alpha, 0, 0, 0))
            } else {
                setColor(Color.argb(alpha, 16, 19, 24))
            }
            if (moveMode) {
                // Contour visible : c'est le moment de glisser.
                setStroke(dp(2f), Color.argb(255, 0, 200, 255))
            } else {
                setStroke(dp(1f), Color.argb(38, 255, 255, 255))
            }
        }
    }

    private fun dp(value: Float): Int =
        (value * context.resources.displayMetrics.density).roundToInt()
}

/**
 * Lecture locale des statistiques, sans permission nouvelle et
 * sans rien conserver : seuls l'échantillon CPU précédent et le
 * segment stockage (relu au plus toutes les 60 s) vivent en
 * mémoire, effacés dès que la bande disparaît.
 */
private class StatsReader(private val context: Context) {

    // Batterie : service système en cache, pas de getSystemService par tick.
    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    private var previousCpuTotal: Long = -1L
    private var previousCpuIdle: Long = -1L
    private var cpuRetryAtMs: Long = 0L
    private var storageSegment: String? = null
    private var storageReadAtMs: Long = 0L

    fun resetTransient() {
        previousCpuTotal = -1L
        previousCpuIdle = -1L
        cpuRetryAtMs = 0L
        storageSegment = null
        storageReadAtMs = 0L
    }

    // BUG-020 : une seule lecture de l'intention batterie par tick
    // (température + niveau la relisaient chacun).
    private var cachedBatteryIntent: Intent? = null
    private var batteryIntentRead = false

    fun text(items: List<StatsStripItem>, column: Boolean = false): String {
        batteryIntentRead = false
        cachedBatteryIntent = null
        val segments = items.mapNotNull { item ->
            when (item) {
                StatsStripItem.BatteryTemperature -> batteryTemperature()
                StatsStripItem.BatteryLevel -> batteryLevel()
                StatsStripItem.Ram -> ram()
                StatsStripItem.Storage -> storage()
                StatsStripItem.Cpu -> cpu()
            }
        }
        return if (segments.isEmpty()) {
            context.getString(R.string.stats_strip_unavailable)
        } else {
            segments.joinToString(if (column) "\n" else " · ")
        }
    }

    /** Intention batterie collante du système : aucun écouteur à tenir. */
    private fun batteryIntent(): Intent? {
        if (!batteryIntentRead) {
            batteryIntentRead = true
            cachedBatteryIntent = runCatching {
                context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
            }.getOrNull()
        }
        return cachedBatteryIntent
    }

    private fun batteryTemperature(): String? {
        val intent = batteryIntent() ?: return null
        if (!intent.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) return null
        val tenths = intent.getIntExtra(
            BatteryManager.EXTRA_TEMPERATURE,
            Int.MIN_VALUE
        )
        if (tenths == Int.MIN_VALUE) return null
        val value = String.format(Locale.FRENCH, "%.1f", tenths / 10f)
        return context.getString(R.string.stats_strip_temperature, value)
    }

    private fun batteryLevel(): String? {
        val intent = batteryIntent() ?: return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val percent = (level * 100f / scale).roundToInt().coerceIn(0, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return context.getString(
            if (charging) {
                R.string.stats_strip_battery_charging
            } else {
                R.string.stats_strip_battery_level
            },
            percent
        )
    }

    private fun ram(): String? {
        val manager = activityManager ?: return null
        val info = ActivityManager.MemoryInfo()
        runCatching { manager.getMemoryInfo(info) }.getOrElse { return null }
        if (info.totalMem <= 0L) return null
        val usedPercent = ((info.totalMem - info.availMem) * 100f / info.totalMem)
            .roundToInt().coerceIn(0, 100)
        return context.getString(R.string.stats_strip_ram, usedPercent)
    }

    private fun storage(): String? {
        val now = System.currentTimeMillis()
        storageSegment?.let { cached ->
            if (now - storageReadAtMs < STORAGE_CACHE_MS) return cached
        }
        val segment = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            if (total <= 0L) return@runCatching null
            val freePercent = (free * 100f / total).roundToInt().coerceIn(0, 100)
            val freeGb = free / 1_000_000_000f
            val freeText = if (freeGb >= 10f) {
                String.format(Locale.FRENCH, "%.0f", freeGb)
            } else {
                String.format(Locale.FRENCH, "%.1f", freeGb)
            }
            context.getString(R.string.stats_strip_storage, freeText, freePercent)
        }.getOrNull()
        storageSegment = segment
        storageReadAtMs = now
        return segment
    }

    /**
     * CPU agrégé depuis /proc/stat, en différence entre deux
     * lectures. Android/MIUI peut refuser la lecture sans root :
     * dans ce cas le segment est absent (réessai au plus toutes
     * les 60 s, jamais de boucle d'erreur), sans fausse valeur.
     * Le premier échantillon ne donne pas encore de pourcentage :
     * le segment apparaît au rafraîchissement suivant.
     */
    private fun cpu(): String? {
        val now = System.currentTimeMillis()
        if (now < cpuRetryAtMs) return null
        val sample = runCatching {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() }
                ?: return@runCatching null
            val fields = line.split(WHITESPACE)
            if (fields.firstOrNull() != "cpu" || fields.size < 9) {
                return@runCatching null
            }
            val values = fields.drop(1).take(8).map { it.toLong() }
            val idle = values[3] + values[4]
            values.sum() to idle
        }.getOrNull()
        if (sample == null) {
            cpuRetryAtMs = now + CPU_RETRY_MS
            previousCpuTotal = -1L
            previousCpuIdle = -1L
            return null
        }
        val (total, idle) = sample
        val previousTotal = previousCpuTotal
        val previousIdle = previousCpuIdle
        previousCpuTotal = total
        previousCpuIdle = idle
        if (previousTotal < 0L) return null
        val totalDelta = total - previousTotal
        val idleDelta = idle - previousIdle
        if (totalDelta <= 0L) return null
        val busyPercent = ((1f - idleDelta.toFloat() / totalDelta) * 100f)
            .roundToInt().coerceIn(0, 100)
        return context.getString(R.string.stats_strip_cpu, busyPercent)
    }

    private companion object {
        const val STORAGE_CACHE_MS = 60_000L
        const val CPU_RETRY_MS = 60_000L
        // Batterie : Regex précompilée, pas reconstruite à chaque tick CPU.
        val WHITESPACE = Regex("\\s+")
    }
}

private const val MOVE_MODE_TIMEOUT_MS = 30_000L
private const val DOUBLE_TAP_MS = 400L
private const val TAP_MAX_MS = 300L
