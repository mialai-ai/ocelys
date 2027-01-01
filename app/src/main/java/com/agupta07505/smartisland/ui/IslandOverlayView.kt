/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import android.content.res.Configuration
import android.graphics.Rect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.data.IdleDotGeometry
import com.agupta07505.smartisland.data.LaunchableApp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.withEdgePill
import com.agupta07505.smartisland.model.AppShortcutAction
import com.agupta07505.smartisland.model.AutoHideHold
import com.agupta07505.smartisland.model.BubbleOrigin
import com.agupta07505.smartisland.model.CardDepth
import com.agupta07505.smartisland.model.CardPrewarm
import com.agupta07505.smartisland.model.CollapsedPulse
import com.agupta07505.smartisland.model.EdgeCamera
import com.agupta07505.smartisland.model.EdgePillRules
import com.agupta07505.smartisland.model.EdgePulseOwnership
import com.agupta07505.smartisland.model.HideSink
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.model.IslandPhase
import com.agupta07505.smartisland.model.LandscapeLayoutStyle
import com.agupta07505.smartisland.model.NotchTopEdge
import com.agupta07505.smartisland.model.PILL_SPRING_DAMPING
import com.agupta07505.smartisland.model.PILL_SPRING_STIFFNESS
import com.agupta07505.smartisland.model.PillPhase
import com.agupta07505.smartisland.model.ShellLayerQuantize
import com.agupta07505.smartisland.model.SwipeAction
import com.agupta07505.smartisland.model.TapZone
import com.agupta07505.smartisland.model.TorchCardSize
import com.agupta07505.smartisland.model.TwoShellSwap
import com.agupta07505.smartisland.model.cardClosesWidgetIsland
import com.agupta07505.smartisland.model.centreBandOverlapsCutout
import com.agupta07505.smartisland.model.pillOnIsland
import com.agupta07505.smartisland.model.portraitCenterTapIsIdleControl
import com.agupta07505.smartisland.model.widgetIslandHoldsExpand
import com.agupta07505.smartisland.ui.expanded.LocalIslandPalette
import com.agupta07505.smartisland.ui.expanded.LocalMediaExpansion
import com.agupta07505.smartisland.ui.expanded.LocalReaderScroll
import com.agupta07505.smartisland.ui.expanded.LocalStepDrag
import com.agupta07505.smartisland.util.HapticKind
import com.agupta07505.smartisland.util.HapticStrength
import com.agupta07505.smartisland.util.IslandHaptics
import kotlin.math.abs

@Composable
fun IslandOverlayView(
    settings: SmartIslandSettings,
    expanded: Boolean,
    notifications: List<IslandNotification>,
    selectedIndex: Int,
    launcherApps: List<LaunchableApp>?,
    onPageSelected: (Int) -> Unit,
    onOpenNotification: (IslandNotification) -> Unit,
    onLaunchApp: (String) -> Unit,
    onAppAction: (String, AppShortcutAction) -> Unit = { _, _ -> },
    onToggleExpanded: () -> Unit,
    onSetExpanded: ((Boolean) -> Unit)? = null,
    onDragExpand: (Boolean) -> Boolean = { false },
    onPulseTouch: (Boolean) -> Unit = {},
    /** A tap on the pulse over an open card: the card [String] (its pulse id) is opened, its pulse is over. */
    onPulseCardOpen: (String) -> Unit = {},
    onRepulseCurrent: () -> Unit = {},
    onDismissNotification: () -> Unit,
    onOpenFloatingWindow: () -> Unit,
    onOpenNotificationShade: () -> Unit = {},
    statusBarHeight: Float,
    idleWidgetsSuppressed: Boolean = false,
    tickPillHold: Boolean = false,
    onTickPillHold: (Boolean) -> Unit = {},
    textSelecting: Boolean = false,
    onClearTextSelection: () -> Unit = {},
    modifier: Modifier = Modifier,
    isInputActive: Boolean = false,
    onReplyStateChanged: (Boolean) -> Unit = {},
    onTextExpandedChanged: (Boolean) -> Unit = {},
    siblingPickerOpen: Boolean = false,
    readingExpandedText: Boolean = false,
    /** Depth of the shown card (preview / reader / picture). */
    cardDepth: CardDepth = CardDepth.First,
    onCardDeeper: () -> Boolean = { false },
    onCardBack: () -> Boolean = { false },
    onSiblingSelected: (String) -> Unit = {},
    onSiblingPickerClose: () -> Unit = {},
    onOpenSiblingPicker: () -> Boolean = { false },
    onDismissAllNotifications: () -> Unit = {},
    isFullWidth: Boolean = true,
    hasIdleStoredCards: Boolean = false,
    /** Hold on the pill hid it (the view model's pillHidden). */
    pillHidden: Boolean = false,
    /** A fullscreen app hides the island (the view model's fullscreenHidden). */
    fullscreenHidden: Boolean = false,
    onRevealIdleCards: () -> Unit = {},
    onSwitchEvent: (forward: Boolean) -> Unit = {},
    onSwitchNotification: ((forward: Boolean) -> Boolean)? = null,
    onSwitchSibling: (forward: Boolean) -> Boolean = { false },
    onTogglePillHidden: () -> Unit = {},
    onExpandedSurfaceBounds: (Rect?) -> Unit = {},
    onCollapsedSurfaceBounds: (Rect?) -> Unit = {},
    onUserEngaged: () -> Unit = {},
    /** A tap swap begins (true) or is over (false). */
    onSwapBusyChange: (Boolean) -> Unit = {},
    /** Swipe moves or fires on the island: the idle timeout starts counting again. */
    onSwipeActive: () -> Unit = {},
    onHandleHeld: (Boolean) -> Unit = {},
    onDragActive: () -> Unit = {},
    onHandleTap: () -> Unit = {},
    autoExpanded: Boolean = false,
    autoCollapsePinned: Boolean = false,
    pickerOnLeft: Boolean = false,
    landscapeDot: IdleDotGeometry? = null,
    edgeCamera: EdgeCamera? = null,
    widgetPill: Boolean = false,
    onIdleDotTap: () -> Unit = {},
    onOpenAppsLauncher: () -> Unit = {},
    idleClosing: Boolean = false,
    appsLauncherOpen: Boolean = false,
    idleLeaving: Boolean = false,
    widgetIslandOpen: Boolean = false,
    onWidgetIslandChange: (Boolean) -> Unit = {},
    onWidgetIslandShownChange: (Boolean) -> Unit = {},
    /** Secondary bubble is out beside the pill (not merged, not hidden). */
    onSecondaryApartChange: (Boolean) -> Unit = {},
    widgetIslandSnap: Int = 0,
    collapsedPulse: CollapsedPulse.State = CollapsedPulse.State(),
    /** The collapsed pill pulses ([com.agupta07505.smartisland.data.collapsedPulses]); null: portrait only. */
    pulseDriven: Boolean? = null,
    /** Lock screen hides content: the wide pulse shows the glyph without the title. */
    pulseRedacted: Boolean = false,
    onAutoHiddenChange: (Boolean) -> Unit = {}
) {
    val safeIndex = selectedIndex.coerceIn(0, (notifications.size - 1).coerceAtLeast(0))
    val scope = rememberCoroutineScope()
    val ui = remember { IslandInteractionState() }
    SideEffect { onAutoHiddenChange(settings.autoHidePill && ui.isAutoHidden) }
    val onSwapBusyState = rememberUpdatedState(onSwapBusyChange)
    ui.onSwapBusy = { busy -> onSwapBusyState.value(busy) }
    // The service can outlive this composition. Clear its busy flag if the view goes away mid-swap.
    DisposableEffect(ui) { onDispose { onSwapBusyState.value(false) } }
    val selectFromPill = rememberCardSelect(ui, scope, expanded, notifications, safeIndex, onPageSelected)
    val expandedNowState = rememberUpdatedState(expanded)
    val onToggleNow = rememberUpdatedState(onToggleExpanded)
    val wiring = rememberIslandWiring(
        actions = IslandActions(
            expand = ExpandActions(
                toggle = onToggleExpanded,
                setExpanded = onSetExpanded ?: { target -> if (expandedNowState.value != target) onToggleNow.value() },
                dragExpand = onDragExpand,
                reportSurfaceBounds = onExpandedSurfaceBounds,
                reportCollapsedSurfaceBounds = onCollapsedSurfaceBounds
            ),
            card = CardActions(
                selectPage = selectFromPill,
                switchEvent = onSwitchEvent,
                switchNotification = onSwitchNotification,
                deeper = onCardDeeper,
                back = onCardBack,
                open = onOpenNotification,
                dismiss = onDismissNotification,
                dismissAll = onDismissAllNotifications,
                clearTextSelection = onClearTextSelection
            ),
            sibling = SiblingActions(
                switchSibling = onSwitchSibling,
                openPicker = onOpenSiblingPicker,
                closePicker = onSiblingPickerClose
            ),
            idle = IdleActions(
                revealCards = onRevealIdleCards,
                dotTap = onIdleDotTap,
                togglePillHidden = onTogglePillHidden
            ),
            pulse = PulseActions(touch = onPulseTouch, repulseCurrent = onRepulseCurrent),
            system = SystemActions(
                openAppsLauncher = onOpenAppsLauncher,
                openFloatingWindow = onOpenFloatingWindow,
                openNotificationShade = onOpenNotificationShade
            )
        ),
        view = IslandViewState(
            settings = settings,
            notifications = notifications,
            selectedIndex = safeIndex,
            expanded = expanded,
            cardDepth = cardDepth,
            mediaExpansion = LocalMediaExpansion.current,
            readingExpandedText = readingExpandedText,
            siblingPickerOpen = siblingPickerOpen,
            hasIdleStoredCards = hasIdleStoredCards,
            textSelecting = textSelecting
        )
    )
    ExpandCollapseHapticEffect(
        expanded, wiring, launcherOpen = appsLauncherOpen,
        lastUserTouchMs = { ui.lastRealTouchMs }
    )

    WireInteractionCallbacks(
        ui, onUserEngaged, onSwipeActive, onDragActive, onHandleHeld, onHandleTap, onTickPillHold
    )
    WidgetIslandWiring(ui, widgetIslandOpen, onWidgetIslandChange, settings)
    // The reader text reports its scrolling here
    ui.readerScroll = LocalReaderScroll.current
    ui.stepDrag = LocalStepDrag.current
    val context = LocalContext.current
    val runner = remember(context, wiring) { IslandActionRunner(context, wiring) }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    ui.tapSwapSpeed = settings.animationSpeed(isLandscape)
    val screenWidth = configuration.screenWidthDp.dp
    val screenCenter = screenWidth / 2f
    // Landscape (and portrait for a tap on the idle circle)
    val edgeStyleEarly = isLandscape && edgeCamera != null &&
        LandscapeLayoutStyle.isEdge(settings.landscapeLayoutStyle)
    // Edge layout: the hold on the camera middle hides the pill whatever it carries
    @Suppress("NAME_SHADOWING")
    val widgetPill = widgetPill && !(edgeStyleEarly && pillHidden)
    val pillExit = rememberLandscapePillExit(
        // the widget pill is a pill on the island too
        hasContent = pillOnIsland(notifications.isNotEmpty(), widgetPill && isLandscape),
        expanded = expanded,
        isLandscape = isLandscape,
        idleLeaving = idleLeaving,
        notchMode = settings.enableNotchMode || edgeStyleEarly,
        screenWidthDp = screenWidth.value,
        animSpeed = settings.animationSpeed(isLandscape),
        pillOnScreen = !pillHidden && !(settings.autoHidePill && ui.isAutoHidden)
    )
    @Suppress("NAME_SHADOWING")
    val settings = pillExit.frozenNow ?: settings
    val edgeStyle = isLandscape && edgeCamera != null &&
        LandscapeLayoutStyle.isEdge(settings.landscapeLayoutStyle)
    // The long-press hide, or auto-hide with nothing live on the island: the edge layout hides the same way for both
    val edgeHiddenNow = pillHidden || EdgePillRules.autoHiddenIdle(
        settings.autoHidePill, ui.isAutoHidden, notifications.isNotEmpty()
    )
    val edge = rememberEdgePill(
        edgeStyle = edgeStyle,
        edgeCamera = edgeCamera,
        notifications = notifications,
        safeIndex = safeIndex,
        hasIdleStoredCards = hasIdleStoredCards,
        pillHidden = edgeHiddenNow,
        expanded = expanded,
        animationSpeed = settings.animationSpeed(isLandscape)
    )
    val edgeCardsAway = edge.cardsAway
    val edgeIdleHidden = edge.idleHidden
    val edgeLayoutOn = edge.layoutOn
    val edgePresence = edge.presence
    val edgeFade = edge.fade
    val edgeExiting = edge.exiting
    val edgeHideRunning = edge.hideRunning
    val edgeLayerNotifications = edge.layerNotifications
    val edgeLayerIndex = edge.layerIndex
    val edgeDensity = edge.density
    val edgeCutRect = edge.cutRect
    val edgeCutShape = edge.cutShape
    val edgeAlive by edge.alive
    // The edge layout runs on its own settings
    val layoutSettings = if (edgeLayoutOn && edgeCamera != null) settings.withEdgePill(edgeCamera) else settings
    val sideBySide = rememberSideBySide(ui, settings, isLandscape, expanded, siblingPickerOpen, notifications,
        safeIndex)
    val pickerSideBySide = sideBySide.active
    val twoIslandsDrawn = sideBySide.twoIslandsDrawn
    val activeNotification = notifications.getOrNull(safeIndex)
    val splitWidth = rememberSplitWidth(pickerSideBySide, activeNotification?.key)
    var splitCardWidthDp by splitWidth.cardWidthDp
    val splitWidthCache = splitWidth.cache
    val splitWidthEffective = splitWidth.effective
    val activeMode = activeNotification?.mode ?: IslandMode.Empty

    // a card that is pre-composed while collapsed reports its real height itself
    val animSpeedNow = settings.animationSpeed(isLandscape)
    val screenOn = rememberScreenInteractive()
    // BUG-020 (1.11.56) : coupe-circuit de coque. Le contexte
    // regroupe les événements réels qui dégèlent : expansion,
    // notifications, sélection, île-widget, orientation, réglages,
    // touche, écran, pulse (1.11.57 : début/fin de pulse dégèle,
    // la coque ne reste jamais figée à la largeur du pulse),
    // plein écran, pilule masquée, mode et lecture média
    // (1.11.58). Champ par champ en valeurs lisibles bornées :
    // la trace de dégel nomme exactement ce qui a changé, sans
    // titre ni texte de notification. Le gel expire aussi tout
    // seul (réessai borné, jamais un état figé définitif).
    fun ouiNon(value: Boolean) = if (value) "oui" else "non"
    val governorContextFields = listOf(
        "carte développée" to ouiNon(expanded),
        "notifications" to "${notifications.size} carte(s), " +
            "empreinte ${notifications.map { it.key }.hashCode()}",
        "sélection" to selectedIndex.toString(),
        "île-widget ouverte" to ouiNon(widgetIslandOpen),
        "paysage" to ouiNon(isLandscape),
        "réglages" to "empreinte ${settings.hashCode()}",
        "dernière touche" to ui.userInteractionTimestamp.toString(),
        "écran allumé" to ouiNon(screenOn),
        "lanceur d'applications" to ouiNon(appsLauncherOpen),
        "pulse" to (collapsedPulse.pulsing?.id?.toString() ?: "aucun"),
        "plein écran" to ouiNon(fullscreenHidden),
        "pilule masquée" to ouiNon(pillHidden),
        "mode actif" to activeMode.name,
        "lecture média" to ouiNon(
            activeNotification?.mediaIsPlaying == true
        )
    )
    val governorContextKey = governorContextFields.toString()
    LaunchedEffect(governorContextKey) {
        com.agupta07505.smartisland.util.ShellGovernor
            .bind(context, governorContextFields)
    }
    val shellFrozen =
        com.agupta07505.smartisland.util.ShellGovernor.frozen != null
    // BUG-020 (1.11.59) : gel minimal. Rapport 1.11.58 : pendant
    // le gel, seule « Surface coque (dessin) » restait à ~60/s,
    // toutes les autres couches comptées à 0, CPU 67,2 % d'un
    // cœur. Le pulse composé sans dessiner tenait seul la boucle
    // en 1.11.54 et restait composé pendant le gel (visible
    // dérivé seulement) : les sous-arbres invisibles au repos
    // (pulse, Face ID, île-widget fermée, bulle de glissement,
    // poignée, carillon/moments/météo) ne sont plus composés
    // pendant un gel. Compagnons visibles et gestes inchangés ;
    // tout événement réel dégèle par le contexte avant leur retour.
    val frozenMinimal = shellFrozen && !expanded &&
        !widgetIslandOpen && !edgeLayoutOn && !pickerSideBySide
    LaunchedEffect(shellFrozen) {
        if (shellFrozen) {
            kotlinx.coroutines.delay(
                com.agupta07505.smartisland.model
                    .ShellFrameGovernorRules.MAX_FREEZE_MS
            )
            com.agupta07505.smartisland.util.ShellGovernor
                .unfreeze("expiration du gel, réessai automatique")
        }
    }
    val prewarmWanted = notifications.isNotEmpty() &&
        CardPrewarm.shouldPrewarm(activeMode, screenOn, fullscreenHidden || pillHidden)
    var expandedHeight by rememberExpandedHeight(activeMode, notifications.isEmpty(), expanded, prewarmWanted)
    AutoHideEffects(
        expanded, notifications, selectedIndex, settings, ui,
        pulseBusy = (pulseDriven ?: !isLandscape) && collapsedPulse.busy,
        holdLayout = AutoHideHold.applies(isLandscape, settings.enableNotchMode, edgeStyle)
    )

    val holdCutouts = widgetIslandHoldsExpand(widgetIslandOpen, ui.widgetIslandShown)
    val cutoutCards = rememberCutoutCards(holdCutouts, notifications, safeIndex)
    val cutoutNotifications = cutoutCards.notifications
    val cutoutIndex = cutoutCards.index

    val pulsingId = collapsedPulse.pulsing?.id
    val pulseCard = if (pulsingId == null) null else cutoutNotifications.firstOrNull {
        CollapsedPulse.entryOf(it).id == pulsingId
    }
    // The pulse over an open card stands in for the cutout on its spot: a tap on it is a tap on that cutout, the open
    // island swaps to the card that pulses (the shells trade places on the pulse's own bounds), and its pulse is over
    val openPulsingCard: (Int, () -> androidx.compose.ui.geometry.Rect?) -> Unit = openPulse@{ cutoutId, bounds ->
        val id = pulsingId ?: return@openPulse
        val index = cutoutNotifications.indexOfFirst { CollapsedPulse.entryOf(it).id == id }
        if (index < 0) return@openPulse
        ui.userTouched()
        if (turnAroundOnCutoutTap(ui, wiring, index, selectFromPill)) return@openPulse
        ui.markCutout(cutoutId, bounds)
        onPulseCardOpen(id)
        selectFromPill(index)
    }
    val bubbleSwell = rememberBubbleSwell()
    val layout = rememberIslandLayout(
        settings = layoutSettings,
        notifications = cutoutNotifications,
        expanded = expanded,
        safeIndex = cutoutIndex,
        isFullWidth = isFullWidth,
        pickerOnLeft = pickerOnLeft,
        statusBarHeight = statusBarHeight,
        pickerSideBySide = pickerSideBySide,
        surfaceTwoIslands = twoIslandsDrawn,
        splitCardWidthDp = splitWidthEffective,
        expandedHeight = expandedHeight,
        expandedWidthRatio = if (activeMode == IslandMode.Flashlight) TorchCardSize.WIDTH_FRACTION else EXPANDED_WIDTH_RATIO,
        isAutoHidden = ui.isAutoHidden,
        userHidden = edgeIdleHidden,
        idleClosing = idleClosing,
        launcherOpen = appsLauncherOpen,
        context = context,
        configuration = configuration,
        isLandscape = isLandscape,
        screenWidth = screenWidth,
        screenCenter = screenCenter,
        cardSwitching = { ui.cardSwipeSnap },
        landscapePillStretch = widgetPill,
        pillOpen = ui.pillOpen,
        edgeCamera = if (edgeLayoutOn) edgeCamera else null,
        bubbleOrigin = { ui.openedFromBubble },
        pulseDriven = pulseDriven ?: !isLandscape,
        edgeStyle = isLandscape && LandscapeLayoutStyle.isEdge(settings.landscapeLayoutStyle),
        pulseCard = pulseCard,
        pulseRedacted = pulseRedacted,
        bubbleSwell = bubbleSwell.scale
    )
    SideEffect {
        pillExit.record(
            shown = !settings.enableNotchMode && !edgeStyleEarly && !expanded
                && pillOnIsland(notifications.isNotEmpty(), widgetPill && isLandscape) && !layout.isHiding,
            isLandscape = isLandscape,
            settings = settings,
            centerXDp = layout.collapsedMainOffset.value,
            topDp = layout.collapsedTopShift.value,
            widthDp = settings.width,
            heightDp = settings.height
        )
    }
    val pickerLeftFraction = rememberUpdatedState(layout.pickerEdgeFraction)
    val pickerOnLeftState = rememberUpdatedState(pickerOnLeft)
    val layoutState = rememberUpdatedState(layout)
    // BUG-020 : sonde diagnostic, compositions appliquées et
    // changements d'identité du layout (voir BatteryDiagnostics).
    val appliedLayout = remember { arrayOfNulls<IslandLayout>(1) }
    SideEffect {
        val changed = appliedLayout[0] !== layout
        appliedLayout[0] = layout
        com.agupta07505.smartisland.util.BatteryDiagnostics
            .onOverlayCompositionApplied(changed)
    }
    val layoutForSurface by layoutState
    BubbleOriginEffects(ui, layoutState, expandedNowState, isLandscape, frozenMinimal)
    val surfaceBack by remember { derivedStateOf { layoutForSurface.singleSurfaceAlpha >= 0.98f } }
    val edgeSurface = rememberEdgeSurface(layoutState, edge, edgeCamera, expanded, pillHidden, notifications)
    val edgeActive = edgeSurface.active
    val edgePillOwnsSurface = edgeSurface.ownsSurface
    val edgeShellSurface = edgeSurface.shellSurface
    val edgeCutOn = edgeSurface.cutOn
    ShellStateEffects(ui, wiring, layoutState, sideBySide, surfaceBack, expanded, notifications, safeIndex, selectedIndex)
    val switchScaleAnim = rememberSwitchScaleAnim(selectedIndex) {
        // Selection also changes during swaps and on close. Skip the extra bounce in those cases.
        ui.tapSwapActive || System.currentTimeMillis() - ui.lastCardSwipeMs < SWIPE_SWITCH_BOUNCE_SKIP_MS ||
            ui.islandPhase(expandedNowState.value) == IslandPhase.Collapsing
    }
    val collapsedContentFade = rememberCollapsedContentFade(
        activeNotification,
        animSpeedNow,
        fadeOut = pillExit.leavingNow
    )
    val bubblePulsingId = if (pulseCard != null && layout.peakFade != null && !expanded) pulsingId else null
    val swellPulsingId = if (pulseCard != null && layout.edgePulseCard != null && !expanded) pulsingId else bubblePulsingId
    val secondary = rememberIslandSecondary(
        settings = settings,
        notifications = cutoutNotifications,
        safeIndex = cutoutIndex,
        expanded = expanded,
        layout = layout,
        activeNotification = cutoutNotifications.getOrNull(cutoutIndex),
        isFullWidth = isFullWidth,
        isLandscape = isLandscape,
        screenWidth = screenWidth,
        screenCenter = screenCenter,
        landscapeDot = landscapeDot,
        widgetPill = widgetPill,
        userInteractionTimestamp = ui.userInteractionTimestamp,
        switchScaleAnim = switchScaleAnim,
        forceMerge = idleClosing,
        holdMerge = pillExit.leavingNow,
        forcedMergeMs = if (idleClosing) idleClosePlan(animSpeedNow, edgeLayoutOn && edgeCamera != null).step1Ms else 0,
        tapSwapRunning = ui.tapSwapActive,
        onFlightChange = ui::setBubbleFlight,
        bubbleOpen = ui.openedFromBubble,
        pulsingId = bubblePulsingId,
        pulseBusy = layout.peakFade != null && collapsedPulse.busy,
        swell = bubbleSwell.scale
    )
    BubbleSwellEffect(bubbleSwell, swellPulsingId, secondary.cards.secondaryNotification?.key, animSpeedNow, collapsedPulse.morphedFromId)
    AnimScaleProbeEffect()
    MergeTouchHapticEffect(layout, secondary, wiring) { ui.lastRealTouchMs }
    SecondaryApartEffect(secondary, ui, wiring, onSecondaryApartChange, frozenMinimal)

    // Hiding sinks the island into the camera (model/HideSink.kt): auto-hide, hide when idle, the edge pill's hold, and
    // a fullscreen app all move 1 presence value, 1 shown to 0 hidden. Landscape classic keeps its fade
    val fullscreenPresence = animateFloatAsState(
        targetValue = if (fullscreenHidden) 0f else 1f,
        animationSpec = spring(
            dampingRatio = PILL_SPRING_DAMPING,
            stiffness = animSpeedNow.stiffness(PILL_SPRING_STIFFNESS)
        ),
        label = "fullscreenPresence"
    )
    val sinkHole = rememberCameraCutoutArea(settings, isLandscape, withNotchHole = true, assumeCentre = true)
    val sinkPivot = remember(
        layout.sinks, edgeStyle, edgeCamera, edgeCutRect, sinkHole, settings.width, settings.height,
        settings.yOffset, settings.enableNotchMode, isLandscape, layout.collapsedMainOffset
    ) {
        when {
            edgeStyle && edgeCamera != null && edgeCutRect != null -> HideSink.edgePivot(edgeCamera, edgeCutRect)
            layout.sinks -> HideSink.portraitPivot(
                sinkHole, settings.enableNotchMode, isLandscape, settings.yOffset,
                settings.width, settings.height, layout.collapsedMainOffset.value
            )
            else -> null
        }
    }
    // BUG-020 coupure 14 : présence du sink et alpha externe de la
    // coque en états dérivés quantifiés, exactement au repos, pour
    // qu'un micro-reste de ressort n'invalide pas toute la coque à
    // chaque vsync (visible inchangé en plein mouvement).
    val edgeStyleNow by rememberUpdatedState(edgeStyle)
    val hidePresenceState = remember {
        derivedStateOf {
            val hiding = if (layoutState.value.sinks) {
                minOf(layoutState.value.hidingAlpha, if (edgeStyleNow) edgeFade.value else 1f)
            } else 1f
            ShellLayerQuantize.fraction(minOf(hiding, fullscreenPresence.value))
        }
    }
    val hidePresence: () -> Float = { hidePresenceState.value }
    // BUG-020 (urgence batterie) : île masquée plein écran (ou
    // pilule masquée sans carte survivante), le contenu n'est plus
    // composé ni dessiné du tout — avant, il vivait à alpha 0
    // pendant le jeu (widgets, LED, glyphes infinis, visualiseur,
    // pré-chauffage). L'état (ui, layout) est conservé au-dessus,
    // le relais tactile encoche du service reste séparé, et le
    // peek / la sortie plein écran recomposent immédiatement à la
    // même géométrie. Seule la cible tactile invisible de
    // réapparition de la pilule reste, hors plein écran.
    // BUG-091 (île ne s'affiche plus) : pilule active masquée par
    // appui long, les widgets au repos portrait doivent rester
    // dessinés à la place (c'est le sens de la bascule). Avant, les
    // notifications filtrées par pillHidden étant vides, tout le
    // contenu était suspendu, widgets compris : disparition totale,
    // seule une cible invisible restait.
    val idleWidgetsShown = !isLandscape && settings.idleWidgetsEnabled &&
        settings.idleWidgetIds.isNotBlank() && !idleWidgetsSuppressed
    val contentSuspended = fullscreenHidden ||
        (pillHidden && notifications.isEmpty() && !expanded && !widgetIslandOpen &&
            !idleWidgetsShown)
    if (contentSuspended) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (!fullscreenHidden && !edgeLayoutOn) {
                HiddenPillTouchTarget(settings, layout, wiring, ui)
            }
        }
        return
    }
    // BUG-020 bissection : coupures diagnostic seulement (0 hors
    // diagnostic = comportement normal), tactile préservé.
    val bisectCuts = com.agupta07505.smartisland.util.BatteryDiagnostics.bisectCuts()
    val cutSecondary = bisectCuts and
        com.agupta07505.smartisland.util.BisectCut.Secondary.bit != 0
    val cutCardHost = bisectCuts and
        com.agupta07505.smartisland.util.BisectCut.CardHost.bit != 0
    val cutAncestors = bisectCuts and
        com.agupta07505.smartisland.util.BisectCut.Ancestors.bit != 0
    // BUG-020 bissection coupure 9 : aucun contenu dessiné sous les
    // ancêtres ; coque vide même taille, gestes et cibles tactiles
    // invisibles conservés.
    val cutShellEmpty = bisectCuts and
        com.agupta07505.smartisland.util.BisectCut.ShellEmpty.bit != 0
    // BUG-020 coupure cumulative 12 : couches hors coque
    // (île-widget, pulse, Face ID, pilule de bord, fantôme)
    // non composées, coque principale normale.
    val cutOutsideShell = bisectCuts and
        com.agupta07505.smartisland.util.BatteryDiagnostics.BIT_OUTSIDE_SHELL != 0
    // BUG-020 (1.11.53) : bits fins des segments croisés.
    val cutSecondaryExtras = bisectCuts and
        com.agupta07505.smartisland.util.BatteryDiagnostics.BIT_CUT_SECONDARY_EXTRAS != 0
    val cutSecondaryBubble = bisectCuts and
        com.agupta07505.smartisland.util.BatteryDiagnostics.BIT_CUT_SECONDARY_BUBBLE != 0
    val cutWidgetIsland = bisectCuts and
        com.agupta07505.smartisland.util.BatteryDiagnostics.BIT_CUT_WIDGET_ISLAND != 0
    val cutPulseFaceEdge = bisectCuts and
        com.agupta07505.smartisland.util.BatteryDiagnostics.BIT_CUT_PULSE_FACE_EDGE != 0
    // BUG-020 (1.11.54) : second masque fin, subdivision D/J.
    val bisectCuts2 =
        com.agupta07505.smartisland.util.BatteryDiagnostics.bisectCuts2()
    fun cut2(bit: Int) = bisectCuts2 and bit != 0
    val diag = com.agupta07505.smartisland.util.BatteryDiagnostics
    val cutPulse = cutPulseFaceEdge || cut2(diag.BIT2_CUT_PULSE)
    val cutFaceId = cutPulseFaceEdge || cut2(diag.BIT2_CUT_FACE_ID)
    val cutEdge = cutPulseFaceEdge || cut2(diag.BIT2_CUT_EDGE)
    val cutMainGestures = cut2(diag.BIT2_CUT_MAIN_GESTURES)
    val cutTouchTargets = cut2(diag.BIT2_CUT_TOUCH_TARGETS)
    val cutCollapsedLayers = cut2(diag.BIT2_CUT_COLLAPSED_LAYERS)
    val cutHideSink = cutAncestors || cut2(diag.BIT2_CUT_HIDE_SINK)
    val cutOuterAlpha = cutAncestors || cut2(diag.BIT2_CUT_OUTER_ALPHA)
    Box(
        modifier = modifier
            .drawBehind { com.agupta07505.smartisland.util.BatteryDiagnostics.onIslandDraw() }
            // Edge layout keeps the lens clear for the shell too (only while the edge layout is on)
            .edgeLensClear(if (edgeStyle && (edgeLayoutOn || edgeAlive)) edgeCamera else null)
            // BUG-020 (1.11.58) : pendant un gel, présence sink à 1
            // (condition d'éligibilité) : le drawWithContent ancêtre
            // suivait chaque redessin de l'intérieur (27 470
            // exécutions dans le rapport 1.11.57), il n'a plus de
            // nœud. Plein écran / pilule masquée dégèlent par le
            // contexte avant tout sink réel.
            .then(if (cutHideSink || shellFrozen) Modifier else Modifier.hideSink(sinkPivot, hidePresence))
            // Typing in the app below should leave an auto-opened card alone.
            .islandOutsideTap(expanded && !autoExpanded, wiring, isInputActive, autoCollapsePinned, onReplyStateChanged)
            .widgetIslandOutsideTap(widgetIslandOpen && !expanded) { ui.onWidgetGlyphTap?.invoke() },
        contentAlignment = Alignment.TopStart
    ) {
        Box(
            modifier = Modifier.fillMaxSize().islandTopInset { layout.topShift.coerceAtLeast(0.dp).roundToPx() }
                // Edge layout with a translucent pill
                .edgePillCutout(edgeCutOn, edgeCutRect, edgeCutShape),
            contentAlignment = Alignment.TopCenter
        ) {
            // The classic pill's reveal target; the edge pill hides and reveals itself
            if (!edgeLayoutOn && !cutTouchTargets) HiddenPillTouchTarget(settings, layout, wiring, ui)

            val notchMode = settings.enableNotchMode
            val shellEdge = rememberShellEdge(
                notchMode, layout, wiring, ui, edgeCamera, edgeLayoutOn, edgeShellSurface, edgePresence, edgeDensity
            )
            val topRoundness = shellEdge.topRoundness
            val edgeCentreDp = shellEdge.centreDp
            val edgeShellSide = shellEdge.side
            val edgeShellMotion = shellEdge.motion

            // BUG-020 (1.11.60) : pendant un gel, les compagnons
            // visibles restent dessinés à la même place mais leurs
            // animations ambiantes sont en pause (gate fermé, comme
            // le contenu statique depuis 1.11.58) ; reprise au
            // dégel, au premier événement réel ou à expiration.
            AmbientGate(enabled = !frozenMinimal) {
                if (!edgeLayoutOn && !cutSecondary && !cutSecondaryExtras && !cutShellEmpty) CornerPill(settings, layout, secondary, wiring, ui, runner, scope, context)
            }

            // landscape: the collapsed cutout lives in the top corner nearest the camera
            val cornerLockY: () -> Dp =
                { if (isLandscape && !settings.enableNotchMode) layout.collapsedTopShift - layout.topShift else 0.dp }

            AmbientGate(enabled = !frozenMinimal) {
                if (!edgeLayoutOn && !cutSecondary && !cutSecondaryExtras && !cutShellEmpty) MergeBubbleBackdrop(settings, layout, secondary, pillExit, switchScaleAnim, cornerLockY,
                    wiring, ui, screenWidth.value)
            }

            val palette = LocalIslandPalette.current
            val shellOpacity = rememberShellOpacity(
                expanded, activeMode, settings, layoutSettings, layout, pillExit, landscapeDot, animSpeedNow
            )
            val mediaShell = shellOpacity.mediaShell
            val mediaShellOpacity = shellOpacity.opacity

            // landscape, the last card went while the island was open
            val closingOntoIdle: () -> Boolean = {
                isLandscape && !settings.enableNotchMode && !edgeStyle && landscapeDot != null
                    && notifications.isEmpty() && !widgetPill && !appsLauncherOpen &&
                    pillExit.phase == PillPhase.None &&
                    !pillExit.shellSettled()
            }

            val cutoutArea = rememberCameraCutoutArea(settings, isLandscape, withNotchHole = true)
            val centreOverlapsCutout = centreBandOverlapsCutout(
                bandCentreXDp = layout.collapsedMainOffset.value + layout.cameraBand.shiftDp,
                bandWidthDp = layout.cameraBand.widthDp,
                bandTopDp = if (settings.enableNotchMode) 0f else settings.yOffset,
                bandHeightDp = settings.height,
                cutoutCentreXDp = cutoutArea?.centreXDp,
                cutoutWidthDp = cutoutArea?.widthDp ?: 0f,
                cutoutTopDp = cutoutArea?.topDp ?: 0f,
                cutoutHeightDp = cutoutArea?.heightDp ?: 0f
            )

            val pillFades = rememberPillFades(ui, expanded, edgeExiting, edgeActive, edgeShellSurface)
            val pillContentFade = pillFades.contentFade
            val edgeShellAlpha = pillFades.edgeShellAlpha
            // BUG-020 coupure 14 : alpha externe quantifié (voir hidePresence).
            val shellOuterAlphaRawNow by rememberUpdatedState<() -> Float>({
                if ((ui.widgetIslandCovers() && !expanded)
                    || (edgeStyle
                    && (edgePillOwnsSurface || EdgePulseOwnership.ownsSurface(edge.pulseOwnsSurface.value, expanded)))) 0f
                else edgeShellAlpha.value * (if (edgeLayoutOn) EdgePillRules.exitAlpha(edgePresence.value) else 1f)
            })
            val shellOuterAlpha = remember {
                derivedStateOf { ShellLayerQuantize.fraction(shellOuterAlphaRawNow()) }
            }
            // BUG-020 (1.11.63) : sondes diagnostic des cinq
            // animations candidates (voir OverlayShellState).
            AnimCandidateProbes(
                mediaShellOpacity, pillFades.contentAlpha,
                edgeShellAlpha, edgePresence, shellOuterAlpha
            )
            // edge pill: both swap shells meet the pill's own corner radius, as the plain collapse does
            val swapShellRadius: (Float) -> Dp = { open ->
                val pillRadius = edgeCamera?.tuning?.cornerRadiusDp
                if (edgeLayoutOn && pillRadius != null) {
                    TwoShellSwap.radiusAt(pillRadius, layout.safeRadius.value, open).dp
                } else layout.safeRadius
            }
            // Two-shell swap: the outgoing shell collapses into the cutout behind the real (incoming) shell.
            // BUG-020 : fantôme composé seulement pendant un swap actif ; hors swap, son drawBehind
            // plein écran suivait chaque frame de la fenêtre (30 993 exécutions mesurées en 1.11.40).
            if (ui.tapSwapActive && !cutShellEmpty && !cutOutsideShell && !cutEdge) SwapGhostShell(
                ui = ui,
                radius = { open -> swapShellRadius(open) },
                topRoundness = { open ->
                    if (notchMode && !edgeLayoutOn) NotchTopEdge.swapRoundness(open) else 1f
                },
                edgeSide = edgeShellSide?.let { it.onLeft },
                color = { if (palette.isLight) palette.surface else layout.pillBackgroundColor },
                opacity = { mediaShellOpacity.value * layout.singleSurfaceAlpha },
                widthDamping = swapWidthDamping(edgeLayoutOn)
            )
            Box(
                modifier = Modifier
                    // BUG-020 (1.11.56) : pendant un gel du
                    // coupe-circuit, l'alpha externe (valait 1,
                    // condition d'éligibilité) n'a plus de nœud.
                    .then(if (cutOuterAlpha || shellFrozen) Modifier else Modifier.graphicsLayer { com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.ShellOuterAlpha); alpha = shellOuterAlpha.value })
                    .islandPillSurface(layoutSettings.forCard(mediaShell), layout, secondary, pillExit, switchScaleAnim,
                        wiring, ui, topRoundness, pickerSideBySide, twoIslandsDrawn, { mediaShellOpacity.value },
                        reportBounds = surfaceBack, shellHidden = { closingOntoIdle() || FaceIdShell.covering },
                        palette = palette, edgeSide = edgeShellSide, edgeCentreDp = edgeCentreDp,
                        edgeMotion = edgeShellMotion, screenWidthDp = screenWidth.value,
                        shellRadius = { swapShellRadius(ui.swapRealOpenOrNull(wiring.view.expanded) ?: 1f) }, bisectCuts = bisectCuts,
                        governorEligible = {
                            // 1.11.57 : pulse exclu du comptage — son
                            // texte défilant fluide (vsync légitime,
                            // taille de coque constante pendant le
                            // défilement) ne doit jamais déclencher
                            // le gel, ni laisser la coque figée à la
                            // largeur du pulse après sa fin.
                            // 1.11.58 : le gel couvre aussi le
                            // contenu (gate ambiant fermé), donc
                            // jamais pendant une animation visible
                            // légitime : musique en lecture
                            // (visualiseur ~18 img/s), modes à
                            // compteur (minuteur, chrono,
                            // enregistrement, appel). Plein écran,
                            // pilule masquée et sink en cours sont
                            // aussi hors comptage : présence à 1
                            // exigée, le sink ancêtre est coupé
                            // pendant le gel.
                            !expanded && !ui.tapSwapActive &&
                                pulsingId == null &&
                                !widgetIslandOpen && !edgeLayoutOn &&
                                !pickerSideBySide && screenOn &&
                                !fullscreenHidden && !pillHidden &&
                                hidePresence() >= 0.999f &&
                                activeMode !in GOVERNOR_EXCLUDED_MODES &&
                                !(activeMode == IslandMode.Music &&
                                    activeNotification?.mediaIsPlaying == true) &&
                                shellOuterAlpha.value >= 0.999f &&
                                !closingOntoIdle() && !FaceIdShell.covering
                        })
                    .then(if (cutMainGestures) Modifier else Modifier.islandMainGestures(
                        settings = settings,
                        isInputActive = isInputActive,
                        isLandscape = isLandscape,
                        wiring = wiring,
                        ui = ui,
                        runner = runner,
                        scope = scope,
                        context = context,
                        pickerLeftFraction = pickerLeftFraction,
                        pickerOnLeft = pickerOnLeftState,
                        centreOverlapsCutout = centreOverlapsCutout,
                        pillHasContent = pillOnIsland(notifications.isNotEmpty(), widgetPill && isLandscape),
                        cameraBand = layout.cameraBand,
                        slotSide = layout.slotSide,
                        cameraSide = layout.cameraSide,
                        pulseCentreShiftDp = { layoutState.value.pulseCentreShiftDp },
                        pulseRunning = { (pulseDriven ?: !isLandscape) && collapsedPulse.pulsing != null }
                    )),
                contentAlignment = Alignment.TopCenter
            ) {
                val bubbleShell = BubbleOrigin.blends(
                    ui.openedFromBubble, expanded, edgeLayout = edgeLayoutOn, fingerLed = false
                )
                // BUG-020 : doublon alpha 0 — pilule repliée sous
                // l'île-widget ouverte (alpha forcée à 0 ci-dessus) ou
                // sous la carte déployée : ses animations ambiantes
                // sont gatées, valeurs figées, reprise à la fermeture.
                if (!cutShellEmpty && !cutCollapsedLayers) AmbientGate(enabled = !expanded && !widgetIslandOpen) {
                    CollapsedShellLayers(
                        layout = layout,
                        collapsedContentFade = collapsedContentFade,
                        activeMode = activeMode,
                        activeNotification = activeNotification,
                        settings = settings,
                        ui = ui,
                        animSpeedNow = animSpeedNow,
                        idleSuppressed = idleWidgetsSuppressed || tickPillHold,
                        pillContentFade = pillContentFade,
                        edgeLayoutOn = edgeLayoutOn,
                        bubbleShell = bubbleShell,
                        isLandscape = isLandscape,
                        shellFrozen = frozenMinimal
                    )
                }

                // BUG-020 (1.11.58) : pendant un gel carte fermée, le
                // préchauffage de la carte développée est coupé
                // (sous-arbre composé invisible de plus) ; l'ouverture
                // dégèle par le contexte et compose la carte alors.
                if (!cutShellEmpty && (!cutCardHost || expanded) &&
                    !frozenMinimal) ExpandedCardHost(
                    expanded = expanded,
                    layout = layout,
                    settings = settings,
                    notifications = notifications,
                    activeNotification = activeNotification,
                    prewarmWanted = prewarmWanted,
                    launcherApps = launcherApps,
                    launcherOpen = appsLauncherOpen,
                    selectedIndex = selectedIndex,
                    onPageSelected = onPageSelected,
                    onOpenNotification = onOpenNotification,
                    onLaunchApp = onLaunchApp,
                    onAppAction = onAppAction,
                    onToggleExpanded = onToggleExpanded,
                    onReplyStateChanged = onReplyStateChanged,
                    onTextExpandedChanged = onTextExpandedChanged,
                    siblingPickerOpen = siblingPickerOpen,
                    onSiblingSelected = onSiblingSelected,
                    onSiblingPickerClose = onSiblingPickerClose,
                    isLandscape = isLandscape,
                    pickerOnLeft = pickerOnLeft,
                    configuration = configuration,
                    onHeightMeasured = { expandedHeight = it },
                    onSplitCardWidthMeasured = { measured ->
                        activeNotification?.key?.let { key ->
                            if (splitWidthCache.size > SPLIT_WIDTH_CACHE_MAX) splitWidthCache.clear()
                            splitWidthCache[key] = measured
                        }
                        if (abs(measured - splitWidthEffective) > SPLIT_WIDTH_SAME_DP) splitCardWidthDp = measured
                    },
                    ui = ui,
                    animSpeed = animSpeedNow
                )

                if (!cutShellEmpty && (!cutCardHost || expanded) && !frozenMinimal) FloatingWindowHandle(
                    enabled = expanded && !pickerSideBySide && !isInputActive && activeMode == IslandMode.Notification,
                    pullEnabled = settings.floatingWindowEnabled,
                    visible = !pickerSideBySide && !isInputActive && activeMode == IslandMode.Notification,
                    paused = autoCollapsePinned,
                    fade = { layout.expandedAlpha },
                    wiring = wiring,
                    ui = ui
                )
            }

            // BUG-049 : pastilles rondes empilées des cartes au-delà
            // des trois emplacements dessinés, sous la bulle
            // secondaire qui reste au premier plan.
            // BUG-020 (1.11.60) : pastilles visibles seulement carte
            // développée, donc invisibles pendant un gel carte
            // fermée : non composées pendant le gel (leur
            // animateFloatAsState ne vit plus au repos gelé).
            if (!edgeLayoutOn && !cutSecondary && !cutSecondaryExtras && !cutShellEmpty && !frozenMinimal) {
                StackPastilles(settings, layout, secondary, cutoutNotifications, cutoutIndex,
                    expanded, cornerLockY, screenWidth, screenCenter, selectFromPill, wiring, ui)
            }
            AmbientGate(enabled = !frozenMinimal) {
                if (!edgeLayoutOn && !cutSecondary && !cutSecondaryBubble && !cutShellEmpty) {
                    SecondaryBubble(settings, layout, secondary, pillExit, switchScaleAnim, cornerLockY,
                        cutoutNotifications, selectFromPill, wiring, ui, screenWidth.value)
                }
            }
            if (!cutShellEmpty && !cutOutsideShell && !cutWidgetIsland && !frozenMinimal) WidgetIslandLayer(
                open = widgetIslandOpen,
                expanded = expanded,
                hasCards = notifications.isNotEmpty(),
                importantCard = notifications.any { cardClosesWidgetIsland(it.mode) },
                snapCount = widgetIslandSnap,
                settings = settings,
                islandLayout = layout,
                ui = ui,
                screenWidthDp = screenWidth.value,
                isLandscape = isLandscape,
                animSpeed = animSpeedNow,
                onOpenChange = onWidgetIslandChange,
                onShownChange = onWidgetIslandShownChange,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            if (!edgeLayoutOn && !cutSecondary && !cutSecondaryExtras && !cutShellEmpty && !frozenMinimal) PickerGlideBubble(settings, layout, secondary, cornerLockY)
            AmbientGate(enabled = !frozenMinimal) {
                if (!edgeLayoutOn && !cutSecondary && !cutSecondaryExtras && !cutShellEmpty) TertiaryPill(settings, layout, secondary, switchScaleAnim, cornerLockY, screenCenter,
                    selectFromPill, wiring, ui)
            }

            if (!cutTouchTargets) IdleTouchTargets(
                settings, layout, expanded, isLandscape, notifications.isNotEmpty(), pickerSideBySide,
                cutoutArea, centreOverlapsCutout, landscapeDot, edgeLayoutOn, edgeHideRunning, edgeExiting,
                closingOntoIdle, pillExit, secondary, ui, wiring, runner, scope, context
            )

            // BUG-020 (1.11.55), diagnostic seulement : pulse
            // subdivisé pièce par pièce, ou boîte sœur vide à sa
            // place (présence de nœud sans composition du pulse).
            val pulseDiagBits = diag.BIT2_PULSE_SIDE_EFFECT_ONLY or
                diag.BIT2_PULSE_DISPOSABLE_ONLY or
                diag.BIT2_PULSE_CLOSEZONE_ONLY or
                diag.BIT2_PULSE_VISIBLE_ONLY or
                diag.BIT2_PULSE_NO_SIDE_EFFECT or
                diag.BIT2_PULSE_NO_CLOSEZONE or
                diag.BIT2_PULSE_NO_VISIBLE
            if (!cutShellEmpty && !cutOutsideShell &&
                bisectCuts2 and pulseDiagBits != 0
            ) {
                PulseDiagVariant(layout, settings, ui, isLandscape, bisectCuts2)
            } else if (!cutShellEmpty && !cutOutsideShell &&
                bisectCuts2 and (diag.BIT2_SIBLING_BOX_EMPTY or
                    diag.BIT2_SIBLING_BOX_LAYER or
                    diag.BIT2_SIBLING_BOX_DRAW) != 0
            ) {
                Box(
                    modifier = Modifier.align(Alignment.TopCenter)
                        .size(settings.width.dp, settings.height.dp)
                        .then(
                            when {
                                bisectCuts2 and
                                    diag.BIT2_SIBLING_BOX_LAYER != 0 ->
                                    Modifier.graphicsLayer { alpha = 0.99f }
                                bisectCuts2 and
                                    diag.BIT2_SIBLING_BOX_DRAW != 0 ->
                                    Modifier.drawBehind { }
                                else -> Modifier
                            }
                        )
                )
            } else if (!cutShellEmpty && !cutOutsideShell && !cutPulse && !frozenMinimal) PulseOverCardPill(
                layout, settings, animSpeedNow, ui, Modifier.align(Alignment.TopCenter),
                // the camera band keeps what it does on the open island: tap puts it away, hold runs the long press
                bandActive = portraitCenterTapIsIdleControl(isLandscape, settings.enableNotchMode,
                    notifications.isNotEmpty()) && !pickerSideBySide,
                isLandscape = isLandscape,
                onHold = wiring.actions.pulse.touch,
                onBandTap = {
                    ui.touch()
                    routeIslandTap(ui, wiring, scope, TapZone.CameraBand)
                },
                onBandLongPress = {
                    ui.touch()
                    IslandHaptics.play(context, HapticStrength.fromId(wiring.view.settings.hapticStrength),
                        HapticKind.Hold)
                    val longPress = SwipeAction.fromId(wiring.view.settings.longPressAction, SwipeAction.TogglePill)
                    if (longPress != SwipeAction.None) runner.runLongPress(longPress)
                },
                onTap = openPulsingCard
            )

            // face ID scan (ui/FaceIdLayer.kt): drawn last, above the pill and every cutout
            if (!cutShellEmpty && !cutOutsideShell && !cutFaceId && !frozenMinimal) FaceIdLayer(
                settings = settings,
                pillColor = layout.pillBackgroundColor,
                centerOffsetX = layout.collapsedMainOffset,
                isLandscape = isLandscape,
                topOffset = layout.yOffset,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // The edge pill sits outside the top-inset box
        if (!cutShellEmpty && !cutOutsideShell && !cutEdge && edgeStyle && edgeCamera != null && (edgeLayoutOn || edgeAlive)) {
            EdgePillOverlay(
                edge, edgeSurface, edgeCamera, settings, expanded, layout, screenWidth, wiring, runner, ui,
                switchScaleAnim, selectFromPill, animSpeedNow, idleClosing, openPulsingCard
            )
        }

        if (!cutTouchTargets && edgeCamera != null && EdgePillRules.hiddenTargetActive(
                edgeStyle, edgeHiddenNow, notifications.size
            ) && !expanded
        ) {
            EdgeHiddenHoldTarget(edgeCamera, ui, wiring, runner, context)
        }
    }
}

/**
 * BUG-020 (1.11.58) : modes à compteur/pulsation visible que le
 * gel du coupe-circuit ne doit jamais figer (gate ambiant fermé
 * sur le contenu pendant le gel). La musique en lecture est
 * exclue à part : en pause, ses barres sont statiques.
 */
private val GOVERNOR_EXCLUDED_MODES = setOf(
    IslandMode.Timer,
    IslandMode.Stopwatch,
    IslandMode.ScreenRecording,
    IslandMode.AudioRecording,
    IslandMode.IncomingCall
)
