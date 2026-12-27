/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Écran Gestes (1.0.0-refonte.6, réorganisé) : interrupteur principal et
 * aperçu téléphone en haut, zones 4×3, déclencheurs, tous les curseurs
 * de sensibilité regroupés (ceux de la 0.9.0, chacun avec reset), retour
 * (vibration, animation), autorisations en bas. Sélecteur d'actions
 * mutualisé avec l'île et la bibliothèque Actions.
 */

package com.agupta07505.smartisland.ui.sections

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.AppShortcutProvider
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.FeedbackFamily
import com.agupta07505.smartisland.data.LaunchableApp
import com.agupta07505.smartisland.model.EdgeGestureSettings
import com.agupta07505.smartisland.model.EdgeStripAccent
import com.agupta07505.smartisland.model.EdgeStripStyle
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GestureAnimation
import com.agupta07505.smartisland.model.DoubleTapAnimation
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GesturePreviewDisplay
import com.agupta07505.smartisland.model.GestureTrigger
import com.agupta07505.smartisland.model.GestureZone
import com.agupta07505.smartisland.service.EdgeGestureFeedback
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.ui.PermissionCard
import com.agupta07505.smartisland.ui.actions.SharedActionPickerDialog
import com.agupta07505.smartisland.ui.actions.gestureActionLabel
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.search.searchAnchor
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun EdgeGesturesSection(onOpenVibrations: () -> Unit = {}) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        EdgeGestureStore.load(context)
        ToolsStore.load(context)
    }
    val settings by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    // Idée 36 : style effectif de la famille bord (exception de
    // famille, style commun, sinon animation historique).
    val feedback = tools.visualFeedback
    val edgeFamilyStyle = feedback.resolve(
        FeedbackFamily.Edge, legacy = settings.animation
    )
    fun update(updated: EdgeGestureSettings) = EdgeGestureStore.save(context, updated)

    var selectedEdge by remember { mutableStateOf(GestureEdge.LEFT) }
    var selectedSegment by remember { mutableIntStateOf(1) }
    var selectedTrigger by remember { mutableStateOf(GestureTrigger.SWIPE) }
    var showActionPicker by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<GestureAction?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val zone = settings.zone(selectedEdge, selectedSegment)
            update(
                settings.withZone(
                    zone.withChoice(
                        selectedTrigger,
                        GestureActionChoice(
                            GestureAction.OPEN_FILE,
                            uri.toString(),
                            documentDisplayName(context, uri)
                        )
                    )
                )
            )
        }
    }

    // BUG-033 : sélecteur de dossier système ; permission
    // persistante en lecture seule, seulement sur ce choix explicite.
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val zone = settings.zone(selectedEdge, selectedSegment)
            update(
                settings.withZone(
                    zone.withChoice(
                        selectedTrigger,
                        GestureActionChoice(
                            GestureAction.OPEN_FOLDER,
                            uri.toString(),
                            folderDisplayName(context, uri)
                        )
                    )
                )
            )
        }
    }

    val overlayGranted = remember(tick) { Settings.canDrawOverlays(context) }
    val accessibilityGranted = remember(tick) {
        context.isOverlayAccessibilityServiceEnabled()
    }
    val selectedZone = settings.zone(selectedEdge, selectedSegment)
    val selectedChoice = selectedZone.choiceFor(selectedTrigger)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.gestures_desc))

        // #20 : mémo lisible de tous les gestes configurés.
        GestureMemoCard()

        // Interrupteur principal + aperçu téléphone, dès le haut de l'écran
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppSwitchRow(
                    title = stringResource(R.string.gestures_enable),
                    subtitle = stringResource(
                        if (overlayGranted && accessibilityGranted) {
                            R.string.gestures_enable_desc
                        } else {
                            R.string.gestures_enable_needs_perm
                        }
                    ),
                    checked = settings.enabled,
                    onCheckedChange = { update(settings.copy(enabled = it)) }
                )
                SettingsDescription(
                    stringResource(
                        if (accessibilityGranted) R.string.gestures_service_active
                        else R.string.gestures_service_waiting
                    )
                )
                ZonePreview(
                    settings = settings,
                    selectedEdge = selectedEdge,
                    selectedSegment = selectedSegment,
                    onSelect = { edge, segment ->
                        selectedEdge = edge
                        selectedSegment = segment
                    }
                )
            }
        }

        // Zones (4 bords × 3 segments) et déclencheurs de la zone choisie
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.gestures_zones_title))
                SettingsDescription(stringResource(R.string.gestures_zones_hint))
                Text(
                    text = zoneTitle(selectedZone),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                AppSwitchRow(
                    title = stringResource(R.string.gestures_zone_enabled),
                    checked = selectedZone.enabled,
                    onCheckedChange = {
                        update(settings.withZone(selectedZone.copy(enabled = it)))
                    }
                )
                // Issue #39 : visibilité de cette zone seule,
                // exception au global « Afficher les zones ».
                Text(
                    text = stringResource(R.string.gestures_zone_show),
                    style = MaterialTheme.typography.labelLarge
                )
                SettingsDescription(
                    stringResource(R.string.gestures_zone_show_desc)
                )
                ScopeBadge(
                    isException = selectedZone.showOverride != null,
                    effectiveValue = stringResource(
                        if (settings.zoneVisible(selectedZone)) {
                            R.string.gestures_zone_visible
                        } else {
                            R.string.gestures_zone_hidden
                        }
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        label = stringResource(R.string.like_global),
                        selected = selectedZone.showOverride == null,
                        configured = false,
                        configuredLabel = null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            update(
                                settings.withZone(
                                    selectedZone.copy(showOverride = null)
                                )
                            )
                        }
                    )
                    ChoiceChip(
                        label = stringResource(R.string.gestures_zone_visible),
                        selected = selectedZone.showOverride == true,
                        configured = false,
                        configuredLabel = null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            update(
                                settings.withZone(
                                    selectedZone.copy(showOverride = true)
                                )
                            )
                        }
                    )
                    ChoiceChip(
                        label = stringResource(R.string.gestures_zone_hidden),
                        selected = selectedZone.showOverride == false,
                        configured = false,
                        configuredLabel = null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            update(
                                settings.withZone(
                                    selectedZone.copy(showOverride = false)
                                )
                            )
                        }
                    )
                }
                SettingsDescription(stringResource(R.string.gestures_legend))
                SettingsGroupTitle(stringResource(R.string.gestures_triggers_title))
                TriggerChips(
                    zone = selectedZone,
                    triggers = listOf(
                        GestureTrigger.SWIPE, GestureTrigger.SWIPE_LONG,
                        GestureTrigger.SWIPE_HOLD, GestureTrigger.TAP,
                        GestureTrigger.DOUBLE_TAP, GestureTrigger.LONG_PRESS
                    ),
                    selectedTrigger = selectedTrigger,
                    onSelect = { selectedTrigger = it }
                )
                Text(
                    text = stringResource(R.string.gestures_directional),
                    style = MaterialTheme.typography.labelLarge
                )
                TriggerChips(
                    zone = selectedZone,
                    triggers = listOf(
                        GestureTrigger.SWIPE_LEFT, GestureTrigger.SWIPE_RIGHT,
                        GestureTrigger.SWIPE_UP, GestureTrigger.SWIPE_DOWN,
                        GestureTrigger.SWIPE_HOLD_LEFT,
                        GestureTrigger.SWIPE_HOLD_RIGHT,
                        GestureTrigger.SWIPE_HOLD_UP,
                        GestureTrigger.SWIPE_HOLD_DOWN
                    ),
                    selectedTrigger = selectedTrigger,
                    onSelect = { selectedTrigger = it }
                )
                SettingsDescription(stringResource(R.string.gestures_long_explain))
                Button(
                    onClick = { showActionPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(
                            R.string.gestures_action_button,
                            choiceLabel(selectedChoice)
                        )
                    )
                }
                Text(
                    text = stringResource(R.string.gestures_animation_zone),
                    style = MaterialTheme.typography.labelLarge
                )
                SettingsDescription(stringResource(R.string.gestures_animation_zone_desc))
                ScopeBadge(
                    isException = selectedZone.animationOverride != null,
                    effectiveValue = animationLabel(
                        feedback.resolve(
                            FeedbackFamily.Edge,
                            legacy = settings.animation,
                            specific = selectedZone.animationOverride
                        )
                    )
                )
                if (selectedZone.animationOverride != null) {
                    SettingsDescription(stringResource(R.string.scope_back_to_global))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        label = stringResource(R.string.like_global),
                        selected = selectedZone.animationOverride == null,
                        configured = false,
                        configuredLabel = null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            update(
                                settings.withZone(
                                    selectedZone.copy(animationOverride = null)
                                )
                            )
                        }
                    )
                }
                GestureAnimation.entries.chunked(2).forEach { rowAnimations ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowAnimations.forEach { animation ->
                            ChoiceChip(
                                label = animationLabel(animation),
                                selected = selectedZone.animationOverride == animation,
                                configured = false,
                                configuredLabel = null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    update(
                                        settings.withZone(
                                            selectedZone.copy(
                                                animationOverride = animation
                                            )
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.double_tap_animation_zone),
                    style = MaterialTheme.typography.labelLarge
                )
                ScopeBadge(
                    isException = selectedZone.doubleTapAnimationOverride != null,
                    effectiveValue = doubleTapAnimationLabel(
                        settings.doubleTapAnimationFor(selectedZone)
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        label = stringResource(R.string.like_global),
                        selected = selectedZone.doubleTapAnimationOverride == null,
                        configured = false,
                        configuredLabel = null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            update(
                                settings.withZone(
                                    selectedZone.copy(
                                        doubleTapAnimationOverride = null
                                    )
                                )
                            )
                        }
                    )
                }
                DoubleTapAnimation.entries.chunked(2).forEach { rowStyles ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowStyles.forEach { style ->
                            ChoiceChip(
                                label = doubleTapAnimationLabel(style),
                                selected =
                                    selectedZone.doubleTapAnimationOverride == style,
                                configured = false,
                                configuredLabel = null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    update(
                                        settings.withZone(
                                            selectedZone.copy(
                                                doubleTapAnimationOverride = style
                                            )
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Sensibilité : tous les curseurs regroupés et visibles, comme en
        // 0.9.0, chacun avec son reset individuel
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.gestures_sensitivity_title))
                SettingsDescription(stringResource(R.string.gestures_sensitivity_desc))
                val defaults = EdgeGestureSettings.Default
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_thickness),
                    value = settings.thicknessDp, default = defaults.thicknessDp,
                    range = 8f..40f, suffix = "dp", anchorKey = "edge.thickness"
                ) { update(settings.copy(thicknessDp = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_segment_length),
                    value = settings.segmentLengthPercent,
                    default = defaults.segmentLengthPercent,
                    range = 30f..100f, suffix = "%", anchorKey = "edge.segment_length"
                ) { update(settings.copy(segmentLengthPercent = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_edge_inset),
                    value = settings.edgeInsetDp, default = defaults.edgeInsetDp,
                    range = -24f..48f, suffix = "dp", anchorKey = "edge.edge_inset"
                ) { update(settings.copy(edgeInsetDp = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_offset_x),
                    value = settings.offsetXDp, default = defaults.offsetXDp,
                    range = -60f..60f, suffix = "dp", anchorKey = "edge.offset_x"
                ) { update(settings.copy(offsetXDp = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_offset_y),
                    value = settings.offsetYDp, default = defaults.offsetYDp,
                    range = -60f..60f, suffix = "dp", anchorKey = "edge.offset_y"
                ) { update(settings.copy(offsetYDp = it)) }
                GestureSlider(
                    label = stringResource(
                        R.string.gesture_slider_top_corner_exclusion
                    ),
                    value = settings.topCornerExclusionDp,
                    default = defaults.topCornerExclusionDp,
                    range = 0f..160f, suffix = "dp", step = 4f,
                    anchorKey = "edge.top_corner_exclusion"
                ) { update(settings.copy(topCornerExclusionDp = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_threshold),
                    value = settings.thresholdDp, default = defaults.thresholdDp,
                    range = 24f..120f, suffix = "dp", anchorKey = "edge.threshold"
                ) { update(settings.copy(thresholdDp = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_long_threshold),
                    value = settings.longSwipeThresholdDp,
                    default = defaults.longSwipeThresholdDp,
                    range = 80f..260f, suffix = "dp", anchorKey = "edge.long_threshold"
                ) { update(settings.copy(longSwipeThresholdDp = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_swipe_hold),
                    value = settings.swipeHoldMs, default = defaults.swipeHoldMs,
                    // BUG-019 : 80 ms minimum, pas de 5 ms pour
                    // régler finement la zone courte.
                    range = 80f..2000f, suffix = "ms", step = 5f,
                    anchorKey = "edge.swipe_hold"
                ) { update(settings.copy(swipeHoldMs = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_long_press),
                    value = settings.longPressMs, default = defaults.longPressMs,
                    range = 250f..900f, suffix = "ms", step = 10f,
                    anchorKey = "edge.long_press"
                ) { update(settings.copy(longPressMs = it)) }
                GestureSlider(
                    label = stringResource(R.string.gesture_slider_double_tap_delay),
                    value = settings.doubleTapDelayMs,
                    default = defaults.doubleTapDelayMs,
                    range = 180f..600f, suffix = "ms", step = 10f,
                    anchorKey = "edge.double_tap_delay"
                ) { update(settings.copy(doubleTapDelayMs = it)) }
                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.gestures_reset_sliders))
                }
            }
        }

        // Retour : vibration, animation d'activation, actif aussi dans l'app
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.gestures_feedback_title))
                com.agupta07505.smartisland.ui.components.ClickableRowItem(
                    label = stringResource(R.string.vibrations_menu_title),
                    subtitle = stringResource(R.string.vibrations_menu_desc),
                    icon = androidx.compose.material.icons.Icons.Rounded.Vibration,
                    onClick = onOpenVibrations
                )
                AnimationRow(
                    selected = edgeFamilyStyle,
                    isException = when {
                        feedback.familyOverride(FeedbackFamily.Edge) != null ->
                            true
                        feedback.globalStyle != null -> false
                        else -> null
                    },
                    onFollowGlobal = if (
                        feedback.familyOverride(FeedbackFamily.Edge) != null
                    ) {
                        {
                            ToolsStore.save(
                                context,
                                tools.copy(
                                    visualFeedback = feedback
                                        .withFamilyOverride(
                                            FeedbackFamily.Edge, null
                                        )
                                )
                            )
                        }
                    } else {
                        null
                    },
                    onSelect = { style ->
                        // Sans style commun ni exception de famille, le
                        // réglage historique reste la source, comme avant.
                        if (feedback.globalStyle == null &&
                            feedback.familyOverride(
                                FeedbackFamily.Edge
                            ) == null
                        ) {
                            update(settings.copy(animation = style))
                        } else {
                            ToolsStore.save(
                                context,
                                tools.copy(
                                    visualFeedback = feedback
                                        .withFamilyOverride(
                                            FeedbackFamily.Edge, style
                                        )
                                )
                            )
                        }
                    }
                )
                DoubleTapAnimationRow(
                    selected = settings.doubleTapAnimation,
                    onSelect = { update(settings.copy(doubleTapAnimation = it)) }
                )
                // DEMANDE-022 : aperçu et exploration des gestes,
                // désactivé par défaut. Activé, la bulle montre
                // l'action du geste en cours et les glissés partent
                // au relâchement ; relâcher sur la zone annule.
                AppSwitchRow(
                    title = stringResource(R.string.gestures_preview),
                    subtitle = stringResource(R.string.gestures_preview_desc),
                    checked = settings.previewEnabled,
                    onCheckedChange = {
                        update(settings.copy(previewEnabled = it))
                    },
                    searchKey = "edge.preview"
                )
                if (settings.previewEnabled) {
                    Text(
                        text = stringResource(
                            R.string.gestures_preview_display
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GesturePreviewDisplay.entries.forEach { display ->
                            ChoiceChip(
                                label = stringResource(
                                    when (display) {
                                        GesturePreviewDisplay.ICON ->
                                            R.string.gestures_preview_display_icon
                                        GesturePreviewDisplay.ICON_TEXT ->
                                            R.string.gestures_preview_display_icon_text
                                        GesturePreviewDisplay.TEXT ->
                                            R.string.gestures_preview_display_text
                                    }
                                ),
                                selected = settings.previewDisplay == display,
                                configured = false,
                                configuredLabel = null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    update(
                                        settings.copy(previewDisplay = display)
                                    )
                                }
                            )
                        }
                    }
                    // Issue #41 : bulle plus discrète, optionnel.
                    AppSwitchRow(
                        title = stringResource(
                            R.string.gestures_preview_discreet
                        ),
                        subtitle = stringResource(
                            R.string.gestures_preview_discreet_desc
                        ),
                        checked = settings.previewDiscreet,
                        onCheckedChange = {
                            update(settings.copy(previewDiscreet = it))
                        }
                    )
                }
                AppSwitchRow(
                    title = stringResource(R.string.gestures_show_zones),
                    subtitle = stringResource(R.string.gestures_show_zones_desc),
                    checked = settings.showZones,
                    onCheckedChange = { update(settings.copy(showZones = it)) }
                )
                EdgeStripStyleControls(settings) { update(it) }
                AppSwitchRow(
                    title = stringResource(R.string.gestures_active_in_app),
                    subtitle = stringResource(R.string.gestures_active_in_app_desc),
                    checked = settings.activeInApp,
                    onCheckedChange = { update(settings.copy(activeInApp = it)) }
                )
                AppSwitchRow(
                    title = stringResource(R.string.gestures_keyboard_lower_zones),
                    subtitle = stringResource(R.string.gestures_keyboard_lower_zones_desc),
                    checked = settings.disableLowerSideZonesWithKeyboard,
                    onCheckedChange = {
                        update(settings.copy(disableLowerSideZonesWithKeyboard = it))
                    }
                )
            }
        }

        // Autorisations nécessaires, en bas (état aussi rappelé en haut)
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.gestures_perm_title))
                SettingsDescription(stringResource(R.string.gestures_perm_desc))
            }
        }
        PermissionCard(
            title = stringResource(R.string.perm_overlay_title),
            description = stringResource(R.string.perm_overlay_desc),
            granted = overlayGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            }
        )
        PermissionCard(
            title = stringResource(R.string.perm_accessibility_title),
            description = stringResource(R.string.perm_accessibility_desc),
            granted = accessibilityGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
        )

        SettingsDescription(stringResource(R.string.gestures_miui_note))
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.gestures_reset_sliders)) },
            text = { Text(stringResource(R.string.gestures_reset_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    val d = EdgeGestureSettings.Default
                    update(
                        settings.copy(
                            thicknessDp = d.thicknessDp,
                            segmentLengthPercent = d.segmentLengthPercent,
                            thresholdDp = d.thresholdDp,
                            longSwipeThresholdDp = d.longSwipeThresholdDp,
                            longPressMs = d.longPressMs,
                            swipeHoldMs = d.swipeHoldMs,
                            doubleTapDelayMs = d.doubleTapDelayMs,
                            edgeInsetDp = d.edgeInsetDp,
                            offsetXDp = d.offsetXDp,
                            offsetYDp = d.offsetYDp,
                            topCornerExclusionDp = d.topCornerExclusionDp
                        )
                    )
                }) { Text(stringResource(R.string.gestures_reset_sliders)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    if (showActionPicker) {
        val entries = ActionCatalog.entries.filter {
            it.gestureAction?.supported == true
        }
        SharedActionPickerDialog(
            title = stringResource(R.string.gesture_action_picker_title),
            items = rememberCatalogItems(entries),
            currentId = ActionCatalog.idOf(selectedChoice.action),
            onDismiss = { showActionPicker = false },
            onSelect = { item ->
                showActionPicker = false
                val action = item.entry.gestureAction ?: GestureAction.NONE
                when (action) {
                    GestureAction.OPEN_FILE -> filePicker.launch(arrayOf("*/*"))
                    GestureAction.OPEN_FOLDER -> folderPicker.launch(null)
                    GestureAction.OPEN_APP, GestureAction.OPEN_APP_FLOATING,
                    GestureAction.OPEN_SPLIT_PAIR,
                    GestureAction.OPEN_WEBSITE,
                    GestureAction.OPEN_SETTING,
                    GestureAction.RUN_MACRO, GestureAction.SWITCH_PROFILE,
                    GestureAction.PASTE_TEXT, GestureAction.RUN_SEQUENCE ->
                        pendingAction = action
                    else -> update(
                        settings.withZone(
                            selectedZone.withChoice(
                                selectedTrigger, GestureActionChoice(action)
                            )
                        )
                    )
                }
            }
        )
    }

    pendingAction?.let { action ->
        if (actionNeedsToolTarget(action)) {
            ToolTargetPickerDialog(
                action = action,
                onDismiss = { pendingAction = null },
                onSelect = { choice ->
                    pendingAction = null
                    update(settings.withZone(selectedZone.withChoice(selectedTrigger, choice)))
                }
            )
        } else if (action == GestureAction.OPEN_SPLIT_PAIR) {
            SplitPairPickerDialog(
                onDismiss = { pendingAction = null },
                onSelect = { choice ->
                    pendingAction = null
                    update(settings.withZone(selectedZone.withChoice(selectedTrigger, choice)))
                }
            )
        } else if ((action == GestureAction.OPEN_APP ||
                    action == GestureAction.OPEN_APP_FLOATING)) {
            AppPickerDialog(
                onDismiss = { pendingAction = null },
                onSelect = { app ->
                    pendingAction = null
                    update(
                        settings.withZone(
                            selectedZone.withChoice(
                                selectedTrigger,
                                GestureActionChoice(action, app.packageName, app.label)
                            )
                        )
                    )
                }
            )
        } else {
            SettingPickerDialog(
                onDismiss = { pendingAction = null },
                onSelect = { key, label ->
                    pendingAction = null
                    update(
                        settings.withZone(
                            selectedZone.withChoice(
                                selectedTrigger,
                                GestureActionChoice(action, key, label)
                            )
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun GestureSlider(
    label: String,
    value: Float,
    default: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String,
    step: Float = 1f,
    anchorKey: String? = null,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().searchAnchor(anchorKey),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SliderSettingItem(
                label = label,
                value = value,
                range = range,
                onValueChange = onValueChange,
                suffix = suffix,
                step = step
            )
        }
        IconButton(
            onClick = { onValueChange(default) },
            enabled = value != default
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.gestures_reset_sliders),
                tint = if (value != default) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Styles de languette (#21) : forme, transparence et accent
 * indépendants, aperçu statique. Zone tactile inchangée.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EdgeStripStyleControls(
    settings: EdgeGestureSettings,
    update: (EdgeGestureSettings) -> Unit
) {
    SettingsGroupTitle(stringResource(R.string.gestures_strip_title))
    SettingsDescription(stringResource(R.string.gestures_strip_desc))
    val styles = listOf(
        EdgeStripStyle.Current to R.string.gestures_strip_current,
        EdgeStripStyle.ThinPill to R.string.gestures_strip_thin,
        EdgeStripStyle.ThickPill to R.string.gestures_strip_thick,
        EdgeStripStyle.Segments to R.string.gestures_strip_segments,
        EdgeStripStyle.Chevrons to R.string.gestures_strip_chevrons
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        styles.forEach { (style, label) ->
            FilterChip(
                selected = settings.stripStyle == style,
                onClick = { update(settings.copy(stripStyle = style)) },
                label = { Text(stringResource(label)) }
            )
        }
    }
    SliderSettingItem(
        label = stringResource(R.string.gestures_strip_opacity),
        value = settings.stripOpacityPercent,
        range = 5f..100f,
        onValueChange = {
            update(settings.copy(stripOpacityPercent = it))
        },
        suffix = "%",
        step = 1f
    )
    SettingsGroupTitle(stringResource(R.string.gestures_strip_accent))
    val accents = listOf(
        EdgeStripAccent.Default to R.string.gestures_strip_accent_default,
        EdgeStripAccent.Cyan to R.string.gestures_strip_accent_cyan,
        EdgeStripAccent.Green to R.string.gestures_strip_accent_green,
        EdgeStripAccent.Orange to R.string.gestures_strip_accent_orange,
        EdgeStripAccent.Pink to R.string.gestures_strip_accent_pink,
        EdgeStripAccent.Violet to R.string.gestures_strip_accent_violet,
        EdgeStripAccent.White to R.string.gestures_strip_accent_white
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        accents.forEach { (accent, label) ->
            FilterChip(
                selected = settings.stripAccent == accent,
                onClick = { update(settings.copy(stripAccent = accent)) },
                label = { Text(stringResource(label)) }
            )
        }
    }
    EdgeStripPreview(settings)
}

/** Aperçu statique léger de la languette, aucun minuteur. */
@Composable
private fun EdgeStripPreview(settings: EdgeGestureSettings) {
    val accent = settings.stripAccent.argb?.let { Color(it) }
        ?: MaterialTheme.colorScheme.primary
    val color = accent.copy(
        alpha = settings.stripOpacityPercent.coerceIn(5f, 100f) / 100f
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(
            modifier = Modifier
                .padding(start = 12.dp)
                .width(18.dp)
                .height(44.dp)
        ) {
            val w = size.width
            val h = size.height
            fun pill(x0: Float, x1: Float, y0: Float, y1: Float) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x0, y0),
                    size = androidx.compose.ui.geometry.Size(x1 - x0, y1 - y0),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        minOf(x1 - x0, y1 - y0) / 2f
                    )
                )
            }
            when (settings.stripStyle) {
                EdgeStripStyle.Current -> pill(0f, w, 0f, h)
                EdgeStripStyle.ThinPill ->
                    pill(w * 0.36f, w * 0.64f, h * 0.08f, h * 0.92f)
                EdgeStripStyle.ThickPill ->
                    pill(w * 0.10f, w * 0.90f, h * 0.03f, h * 0.97f)
                EdgeStripStyle.Segments -> {
                    val count = 5
                    val gap = h * 0.035f
                    val segment = (h - gap * (count + 1)) / count
                    for (i in 0 until count) {
                        val start = gap + i * (segment + gap)
                        pill(w * 0.22f, w * 0.78f, start, start + segment)
                    }
                }
                EdgeStripStyle.Chevrons -> {
                    val count = 4
                    for (i in 0 until count) {
                        val center = h * (i + 0.5f) / count
                        val half = h / count * 0.28f
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(w * 0.22f, center - half)
                            lineTo(w * 0.78f, center)
                            lineTo(w * 0.22f, center + half)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = maxOf(2f, w * 0.16f),
                                cap = androidx.compose.ui.graphics
                                    .StrokeCap.Round,
                                join = androidx.compose.ui.graphics
                                    .StrokeJoin.Round
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZonePreview(
    settings: EdgeGestureSettings,
    selectedEdge: GestureEdge,
    selectedSegment: Int,
    onSelect: (GestureEdge, Int) -> Unit
) {
    val previewThickness = settings.thicknessDp.coerceIn(10f, 28f).dp
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(220.dp)
                .height(360.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    2.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    RoundedCornerShape(36.dp)
                )
        ) {
            settings.zones.forEach { zone ->
                val selected = zone.edge == selectedEdge && zone.segment == selectedSegment
                val color = when {
                    !zone.enabled ->
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                    selected -> MaterialTheme.colorScheme.primary
                    zone.hasAnyAction() ->
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                }
                val segmentOffset = (zone.segment - 1) * 112
                val modifier = when (zone.edge) {
                    GestureEdge.LEFT -> Modifier
                        .align(Alignment.CenterStart)
                        .offset(y = segmentOffset.dp)
                        .size(width = previewThickness, height = 104.dp)
                    GestureEdge.RIGHT -> Modifier
                        .align(Alignment.CenterEnd)
                        .offset(y = segmentOffset.dp)
                        .size(width = previewThickness, height = 104.dp)
                    GestureEdge.BOTTOM -> Modifier
                        .align(Alignment.BottomCenter)
                        .offset(x = ((zone.segment - 1) * 68).dp)
                        .size(width = 62.dp, height = previewThickness)
                    GestureEdge.TOP -> Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = ((zone.segment - 1) * 68).dp)
                        .size(width = 62.dp, height = previewThickness)
                }
                Box(
                    modifier = modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(color)
                        .border(
                            width = if (settings.zoneVisible(zone)) {
                                2.dp
                            } else {
                                0.dp
                            },
                            color = MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(zone.edge, zone.segment) }
                )
            }
        }
    }
}

@Composable
private fun TriggerChips(
    zone: GestureZone,
    triggers: List<GestureTrigger>,
    selectedTrigger: GestureTrigger,
    onSelect: (GestureTrigger) -> Unit
) {
    triggers.chunked(2).forEach { rowTriggers ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rowTriggers.forEach { trigger ->
                val choice = zone.choiceFor(trigger)
                ChoiceChip(
                    label = triggerLabel(trigger),
                    selected = selectedTrigger == trigger,
                    configured = choice.action != GestureAction.NONE,
                    configuredLabel = if (choice.action != GestureAction.NONE) {
                        choiceLabel(choice)
                    } else {
                        null
                    },
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(trigger) }
                )
            }
            if (rowTriggers.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/** Pastille : sélection forte, configuré teinté avec coche et nom d'action. */
@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    configured: Boolean,
    configuredLabel: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val background = when {
        selected -> MaterialTheme.colorScheme.primary
        configured -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val foreground = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        configured -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .border(
                width = if (selected || configured) 2.dp else 0.dp,
                color = if (selected || configured) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (configured) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = foreground,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = label,
                    color = foreground,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected || configured) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Normal
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (configured && !configuredLabel.isNullOrBlank()) {
                Text(
                    text = configuredLabel,
                    color = foreground.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AnimationRow(
    selected: GestureAnimation,
    isException: Boolean? = null,
    onFollowGlobal: (() -> Unit)? = null,
    onSelect: (GestureAnimation) -> Unit
) {
    val context = LocalContext.current
    val accentColor = MaterialTheme.colorScheme.primary
    val accent = accentColor.toArgb()
    var previewRun by remember { mutableStateOf(0) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(selected, previewRun) {
        if (selected != GestureAnimation.NONE) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(650))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.gestures_animation_global),
            style = MaterialTheme.typography.labelLarge
        )
        ScopeBadge(isException = isException, effectiveValue = animationLabel(selected))
        SettingsDescription(stringResource(R.string.gestures_animation_global_desc))
        SettingsDescription(stringResource(R.string.gestures_animation_desc))
        if (onFollowGlobal != null) {
            SettingsDescription(stringResource(R.string.scope_back_to_global))
            ChoiceChip(
                label = stringResource(R.string.like_global),
                selected = false,
                configured = false,
                configuredLabel = null,
                modifier = Modifier.fillMaxWidth(),
                onClick = onFollowGlobal
            )
        }
        GestureAnimation.entries.chunked(2).forEach { rowAnimations ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowAnimations.forEach { animation ->
                    ChoiceChip(
                        label = animationLabel(animation),
                        selected = selected == animation,
                        configured = false,
                        configuredLabel = null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSelect(animation)
                            previewRun++
                            EdgeGestureFeedback.showPreview(context, animation, accent)
                        }
                    )
                }
            }
        }
        // BUG-007 : aperçu dans l'écran même, toujours visible, même sans
        // permission de superposition (l'aperçu overlay pouvait échouer
        // silencieusement).
        Canvas(
            modifier = Modifier.fillMaxWidth().height(72.dp)
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val p = progress.value
            val alpha = (1f - p).coerceIn(0f, 1f)
            when (selected) {
                GestureAnimation.NONE -> drawCircle(
                    accentColor.copy(alpha = 0.35f), 10.dp.toPx(), Offset(cx, cy)
                )
                GestureAnimation.CLASSIC -> {
                    val halfW = (30f + 70f * p).dp.toPx()
                    val halfH = (16f - 4f * p).dp.toPx()
                    drawRoundRect(
                        accentColor.copy(alpha = alpha * 0.85f),
                        topLeft = Offset(cx - halfW, cy - halfH),
                        size = androidx.compose.ui.geometry.Size(halfW * 2, halfH * 2),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(halfH, halfH)
                    )
                }
                GestureAnimation.HALO -> {
                    drawCircle(
                        accentColor.copy(alpha = alpha),
                        (14f + 26f * p).dp.toPx(), Offset(cx, cy),
                        style = Stroke(width = (5f - 3f * p).dp.toPx())
                    )
                    drawCircle(accentColor.copy(alpha = alpha), 7.dp.toPx(), Offset(cx, cy))
                }
                GestureAnimation.WAVE -> {
                    for (ring in 0..2) {
                        val local = ((p - ring * 0.18f) / 0.64f)
                            .coerceIn(0f, 1f)
                        drawCircle(
                            accentColor.copy(alpha = (1f - local) * 0.9f),
                            (8f + 30f * local).dp.toPx(), Offset(cx, cy),
                            style = Stroke(
                                width = (4f - 2f * local).dp.toPx()
                            )
                        )
                    }
                    drawCircle(
                        accentColor.copy(alpha = alpha),
                        6.dp.toPx(), Offset(cx, cy)
                    )
                }
                GestureAnimation.BOUNCE -> {
                    val eased = p + 0.45f * sin(p * Math.PI).toFloat() * (1f - p)
                    drawCircle(
                        accentColor.copy(alpha = alpha * 0.5f),
                        (14f * (1f + 0.25f * sin(p * Math.PI).toFloat())).dp.toPx(),
                        Offset(cx, cy)
                    )
                    for (i in 0 until 6) {
                        val angle = i * Math.PI / 3
                        val dist = (18f + 30f * eased).dp.toPx()
                        drawCircle(
                            accentColor.copy(alpha = alpha),
                            5.dp.toPx(),
                            Offset(
                                cx + (dist * cos(angle)).toFloat(),
                                cy + (dist * sin(angle)).toFloat()
                            )
                        )
                    }
                }
            }
        }
        OutlinedButton(
            onClick = {
                previewRun++
                EdgeGestureFeedback.showPreview(context, selected, accent)
            },
            enabled = selected != GestureAnimation.NONE,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.gestures_animation_preview)) }
    }
}

@Composable
internal fun AppPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (LaunchableApp) -> Unit,
    // BUG-030 : titre et en-tête optionnels (choix en deux étapes
    // de l'écran partagé : haut, puis bas ou application actuelle).
    title: String? = null,
    header: (@Composable () -> Unit)? = null,
    // Exclusion délibérée et expliquée dans le dialogue, réservée
    // aux listes où Ocelys n'aurait aucun effet (portée d'une règle
    // d'automatisation visuelle : le moteur ignore notre fenêtre).
    excludeOwnPackage: Boolean = false
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<LaunchableApp>?>(null) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val all = AppShortcutProvider.installedApps(context)
            if (excludeOwnPackage) {
                all.filter { it.packageName != context.packageName }
            } else {
                all
            }
        }
    }
    val filtered = (apps ?: emptyList()).filter {
        query.isBlank() || it.label.contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title ?: stringResource(R.string.gesture_app_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                header?.invoke()
                if (excludeOwnPackage) {
                    Text(
                        text = stringResource(
                            R.string.gesture_app_picker_own_excluded
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.gesture_app_search)) },
                    singleLine = true,
                    enabled = apps != null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (apps == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .padding(8.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.gesture_apps_loading))
                    }
                } else if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.gesture_apps_none))
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(
                        if (apps == null || filtered.isEmpty()) 0.dp else 360.dp
                    )
                ) {
                    items(filtered) { app ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(app) }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        ) {
                            Text(text = app.label)
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

@Composable
internal fun SettingPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String, String) -> Unit
) {
    val options = listOf(
        "wifi" to R.string.gesture_setting_wifi,
        "bluetooth" to R.string.gesture_setting_bluetooth,
        "display" to R.string.gesture_setting_display,
        "sound" to R.string.gesture_setting_sound,
        "battery" to R.string.gesture_setting_battery,
        "apps" to R.string.gesture_setting_apps,
        "accessibility" to R.string.gesture_setting_accessibility,
        "date" to R.string.gesture_setting_date,
        "input" to R.string.gesture_setting_input,
        "security" to R.string.gesture_setting_security,
        "general" to R.string.gesture_setting_general
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gesture_setting_picker_title)) },
        text = {
            LazyColumn(modifier = Modifier.height(420.dp)) {
                items(options) { (key, labelRes) ->
                    val label = stringResource(labelRes)
                    Text(
                        text = label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(key, label) }
                            .padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

@Composable
private fun zoneTitle(zone: GestureZone): String {
    val edgeLabel = stringResource(
        when (zone.edge) {
            GestureEdge.LEFT -> R.string.gesture_zone_left
            GestureEdge.RIGHT -> R.string.gesture_zone_right
            GestureEdge.BOTTOM -> R.string.gesture_zone_bottom
            GestureEdge.TOP -> R.string.gesture_zone_top
        }
    )
    val segmentRes = when (zone.edge) {
        GestureEdge.LEFT, GestureEdge.RIGHT -> listOf(
            R.string.gesture_segment_top,
            R.string.gesture_segment_middle,
            R.string.gesture_segment_bottom
        )[zone.segment]
        GestureEdge.BOTTOM, GestureEdge.TOP -> listOf(
            R.string.gesture_segment_left,
            R.string.gesture_segment_middle,
            R.string.gesture_segment_right
        )[zone.segment]
    }
    return "$edgeLabel · ${stringResource(segmentRes)}"
}

@Composable
private fun triggerLabel(trigger: GestureTrigger): String = stringResource(
    when (trigger) {
        GestureTrigger.SWIPE -> R.string.gesture_trigger_swipe
        GestureTrigger.SWIPE_LONG -> R.string.gesture_trigger_swipe_long
        GestureTrigger.SWIPE_HOLD -> R.string.gesture_trigger_swipe_hold
        GestureTrigger.SWIPE_HOLD_LEFT -> R.string.gesture_trigger_swipe_hold_left
        GestureTrigger.SWIPE_HOLD_RIGHT -> R.string.gesture_trigger_swipe_hold_right
        GestureTrigger.SWIPE_HOLD_UP -> R.string.gesture_trigger_swipe_hold_up
        GestureTrigger.SWIPE_HOLD_DOWN -> R.string.gesture_trigger_swipe_hold_down
        GestureTrigger.SWIPE_LEFT -> R.string.gesture_dir_left
        GestureTrigger.SWIPE_RIGHT -> R.string.gesture_dir_right
        GestureTrigger.SWIPE_UP -> R.string.gesture_dir_up
        GestureTrigger.SWIPE_DOWN -> R.string.gesture_dir_down
        GestureTrigger.TAP -> R.string.gesture_trigger_tap
        GestureTrigger.LONG_PRESS -> R.string.gesture_trigger_long_press
        GestureTrigger.DOUBLE_TAP -> R.string.gesture_trigger_double_tap
    }
)

@Composable
private fun doubleTapAnimationLabel(style: DoubleTapAnimation): String =
    stringResource(
        when (style) {
            DoubleTapAnimation.Same -> R.string.double_tap_animation_same
            DoubleTapAnimation.DoubleRing -> R.string.double_tap_animation_double_ring
            DoubleTapAnimation.PulsePair -> R.string.double_tap_animation_pulse_pair
            DoubleTapAnimation.Burst -> R.string.double_tap_animation_burst
        }
    )

/** BUG-038 : style global du double tap, aperçu immédiat au choix. */
@Composable
private fun DoubleTapAnimationRow(
    selected: DoubleTapAnimation,
    onSelect: (DoubleTapAnimation) -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.double_tap_animation_title),
            style = MaterialTheme.typography.labelLarge
        )
        ScopeBadge(
            isException = null,
            effectiveValue = doubleTapAnimationLabel(selected)
        )
        SettingsDescription(stringResource(R.string.double_tap_animation_desc))
        DoubleTapAnimation.entries.chunked(2).forEach { rowStyles ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowStyles.forEach { style ->
                    ChoiceChip(
                        label = doubleTapAnimationLabel(style),
                        selected = selected == style,
                        configured = false,
                        configuredLabel = null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSelect(style)
                            EdgeGestureFeedback.showDoubleTapPreview(
                                context, style, accent
                            )
                        }
                    )
                }
            }
        }
        OutlinedButton(
            onClick = {
                EdgeGestureFeedback.showDoubleTapPreview(context, selected, accent)
            },
            enabled = selected != DoubleTapAnimation.Same,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.double_tap_animation_preview)) }
    }
}

@Composable
private fun animationLabel(animation: GestureAnimation): String = stringResource(
    when (animation) {
        GestureAnimation.NONE -> R.string.gesture_animation_none
        GestureAnimation.CLASSIC -> R.string.gesture_animation_classic
        GestureAnimation.HALO -> R.string.gesture_animation_halo
        GestureAnimation.BOUNCE -> R.string.gesture_animation_bounce
        GestureAnimation.WAVE -> R.string.gesture_animation_wave
    }
)

@Composable
internal fun choiceLabel(choice: GestureActionChoice): String = when {
    choice.action == GestureAction.OPEN_FILE && choice.label.isNotBlank() ->
        stringResource(R.string.gesture_open_file_named, choice.label)
    choice.action == GestureAction.OPEN_FOLDER && choice.label.isNotBlank() ->
        stringResource(R.string.gesture_open_folder_named, choice.label)
    choice.action == GestureAction.OPEN_APP && choice.label.isNotBlank() ->
        stringResource(R.string.gesture_open_app_named, choice.label)
    choice.action == GestureAction.OPEN_WEBSITE && choice.label.isNotBlank() ->
        stringResource(R.string.gesture_open_website_named, choice.label)
    choice.label.isNotBlank() -> "${gestureActionLabel(choice.action)} : ${choice.label}"
    else -> gestureActionLabel(choice.action)
}

/** Nom lisible d'un dossier SAF : document d'arbre, sinon chemin décodé. */
internal fun folderDisplayName(
    context: android.content.Context,
    uri: Uri
): String {
    val documentUri = runCatching {
        android.provider.DocumentsContract.buildDocumentUriUsingTree(
            uri,
            android.provider.DocumentsContract.getTreeDocumentId(uri)
        )
    }.getOrNull()
    if (documentUri != null) {
        val name = documentDisplayName(context, documentUri)
        if (name.isNotBlank() && name != "Fichier") return name
    }
    val decoded = runCatching {
        android.provider.DocumentsContract.getTreeDocumentId(uri)
    }.getOrNull().orEmpty()
    return decoded.substringAfter(':', decoded)
        .trim('/').substringAfterLast('/')
        .takeIf { it.isNotBlank() } ?: "Dossier"
}

internal fun documentDisplayName(
    context: android.content.Context,
    uri: Uri
): String {
    val fromProvider = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
    return fromProvider?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "Fichier"
}
