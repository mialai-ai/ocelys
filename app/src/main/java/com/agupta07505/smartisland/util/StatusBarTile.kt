/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import com.agupta07505.smartisland.data.SmartIslandSettingsRepository

object StatusBarSwitch {
    suspend fun set(repository: SmartIslandSettingsRepository, value: Boolean) {
        repository.setStatusBarHidden(value)
    }
}

internal enum class StatusBarTileLabel { Off, Unavailable }

internal data class StatusBarTileModel(val active: Boolean, val label: StatusBarTileLabel)

/** Hiding is unavailable in Orbit Touch: the tile only reports that, it never applies anything. */
internal fun statusBarTileModel(hidden: Boolean): StatusBarTileModel =
    if (hidden) StatusBarTileModel(false, StatusBarTileLabel.Unavailable)
    else StatusBarTileModel(false, StatusBarTileLabel.Off)
