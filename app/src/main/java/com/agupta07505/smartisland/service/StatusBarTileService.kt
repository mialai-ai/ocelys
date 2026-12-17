/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.util.AppLogRecorder
import com.agupta07505.smartisland.util.StatusBarSwitch
import com.agupta07505.smartisland.util.StatusBarTileLabel
import com.agupta07505.smartisland.util.StatusBarTileModel
import com.agupta07505.smartisland.util.runCatchingLogged
import com.agupta07505.smartisland.util.runSuspendCatchingLogged
import com.agupta07505.smartisland.util.statusBarTileModel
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
class StatusBarTileService : TileService() {

    @Inject lateinit var repository: SmartIslandSettingsRepository

    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, error ->
        AppLogRecorder.e(TAG, "Unhandled tile coroutine failure", error)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + coroutineExceptionHandler)
    private var syncJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        syncJob?.cancel()
        syncJob = scope.launch {
            runSuspendCatchingLogged(TAG, "Tile sync failed") {
                repository.settings
                    .map { it.statusBarHidden }
                    .distinctUntilChanged()
                    .collect { render(statusBarTileModel(it)) }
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
            runSuspendCatchingLogged(TAG, "Tile toggle failed") {
                val hidden = repository.settings.first().statusBarHidden
                if (hidden) {
                    // A restored backup can leave the setting on: the tile can still switch it off
                    StatusBarSwitch.set(repository, false)
                } else {
                    Toast.makeText(
                        this@StatusBarTileService,
                        R.string.feature_unavailable_orbit,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun render(model: StatusBarTileModel) {
        runCatchingLogged(TAG, "Tile render failed") {
            val tile = qsTile ?: return@runCatchingLogged
            tile.state = if (model.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = getString(R.string.status_bar_tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(labelRes(model.label))
            }
            tile.updateTile()
        }
    }

    private fun labelRes(label: StatusBarTileLabel): Int = when (label) {
        StatusBarTileLabel.Off -> R.string.status_bar_tile_off
        StatusBarTileLabel.Unavailable -> R.string.feature_unavailable_orbit
    }

    private companion object {
        const val TAG = "StatusBarTile"
    }
}
