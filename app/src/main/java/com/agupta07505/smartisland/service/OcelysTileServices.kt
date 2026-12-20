/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Idée 75 : tuiles Ocelys dans les Réglages rapides Android.
 * Île (activer/couper) et torche. Aucune permission nouvelle.
 */
package com.agupta07505.smartisland.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.model.UtilityType
import com.agupta07505.smartisland.util.UtilityActions
import com.agupta07505.smartisland.util.runCatchingLogged
import com.agupta07505.smartisland.util.runSuspendCatchingLogged
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class OcelysIslandTileService : TileService() {

    @Inject lateinit var repository: SmartIslandSettingsRepository

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate +
            CoroutineExceptionHandler { _, _ -> }
    )
    private var syncJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        syncJob?.cancel()
        syncJob = scope.launch {
            runSuspendCatchingLogged(TAG, "Island tile sync failed") {
                repository.settings
                    .map { it.enabled }
                    .distinctUntilChanged()
                    .collect { render(it) }
            }
        }
    }

    override fun onStopListening() {
        syncJob?.cancel()
        syncJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (isSecure && isLocked) unlockAndRun { toggle() } else toggle()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun toggle() {
        scope.launch {
            runSuspendCatchingLogged(TAG, "Island tile toggle failed") {
                val enabled = repository.settingsNow().enabled
                if (!enabled) {
                    // Réactivation manuelle aussi après un arrêt d'urgence.
                    EmergencyStop.requestReactivate(this@OcelysIslandTileService)
                    SystemServiceRecovery.requestRecovery(this@OcelysIslandTileService)
                }
                repository.setEnabled(!enabled)
            }
        }
    }

    private fun render(enabled: Boolean) {
        runCatchingLogged(TAG, "Island tile render failed") {
            val tile = qsTile ?: return@runCatchingLogged
            tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = getString(R.string.tile_island_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(
                    if (enabled) R.string.tile_state_on else R.string.tile_state_off
                )
            }
            tile.updateTile()
        }
    }

    private companion object {
        const val TAG = "OcelysIslandTile"
    }
}

class OcelysTorchTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        UtilityActions.watchTorch(this)
        render()
    }

    override fun onStopListening() {
        // Batterie : plus de callback torche quand la tuile ne regarde plus.
        UtilityActions.unwatchTorch(this)
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        UtilityActions.run(this, UtilityType.Flashlight)
        render()
    }

    private fun render() {
        runCatchingLogged(TAG, "Torch tile render failed") {
            val tile = qsTile ?: return@runCatchingLogged
            tile.state = if (UtilityActions.torchOn) {
                Tile.STATE_ACTIVE
            } else {
                Tile.STATE_INACTIVE
            }
            tile.label = getString(R.string.tile_torch_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(
                    if (UtilityActions.torchOn) {
                        R.string.tile_state_on
                    } else {
                        R.string.tile_state_off
                    }
                )
            }
            tile.updateTile()
        }
    }

    private companion object {
        const val TAG = "OcelysTorchTile"
    }
}
