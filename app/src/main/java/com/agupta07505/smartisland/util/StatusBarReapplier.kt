/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Status bar icon hiding needs privileged system access, which Orbit Touch does not use:
 * the feature is unavailable, so this only reports that state. It never polls, retries or
 * touches the status bar. The settings themselves are kept so a restored backup stays intact.
 */
class StatusBarReapplier {

    enum class Status { Off, Unavailable }

    private val _status = MutableStateFlow(Status.Off)
    val status: StateFlow<Status> = _status.asStateFlow()

    private fun setStatus(value: Status) {
        _status.value = value
        _shared.value = value
    }

    fun onSettings(
        hidden: Boolean,
        plan: StatusBarPlan = StatusBarPlan.Everything,
        dynamic: Boolean = false,
        dynamicActive: Boolean = false,
        dynamicRestoreDelayMs: Long = DynamicStatusBarRules.RESTORE_SETTLE_MS
    ) {
        setStatus(if (hidden) Status.Unavailable else Status.Off)
    }

    /** Nothing to reapply: hiding is unavailable in Orbit Touch. */
    fun trigger(reason: String) = Unit

    fun startWatcher() = Unit

    fun stopWatcher() = Unit

    companion object {
        private val _shared = MutableStateFlow(Status.Off)

        val shared: StateFlow<Status> = _shared.asStateFlow()

        fun clearShared() {
            _shared.value = Status.Off
        }
    }
}
