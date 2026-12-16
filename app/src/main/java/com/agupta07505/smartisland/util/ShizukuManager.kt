/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Modified for Orbit Touch refonte: network/Shizuku features removed.
 * Attention : Code généré par IA
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.provider.Settings

/** Shizuku removed in Orbit Touch: every privileged path reports unavailable. */
object ShizukuManager {
    enum class SetupScope { Necessary, All }
    fun findPackageName(context: Context): String? = null
    fun isInstalled(context: Context): Boolean = false
    fun isBinderAvailable(): Boolean = false
    fun hasPermission(): Boolean = false
    fun requestPermission(requestCode: Int = 1001) = Unit
    suspend fun runShellForOutput(command: String): Result<String> =
        Result.failure(IllegalStateException("Shizuku removed in Orbit Touch"))
    fun openShellStream(command: String): Process? = null
    fun runShellForBytes(command: String, maxBytes: Int): ByteArray? = null
    fun savedScope(context: Context): SetupScope? = null
    internal fun getMergedNotificationListeners(context: Context, listenerComponent: String): String =
        quietly { Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") } ?: listenerComponent
    internal fun setupCommands(pkg: String, scope: SetupScope): List<String> = emptyList()
    internal fun optionalCommands(pkg: String): List<String> = emptyList()
    internal fun runtimePermissionCommands(pkg: String): List<String> = emptyList()
    internal fun sensitiveNotificationCommands(pkg: String): List<String> = emptyList()
    internal fun restartCommands(pkg: String, launcherActivity: String, accessibilityComponent: String, notificationComponent: String, accessibilityWasEnabled: Boolean, notificationWasEnabled: Boolean, mergedAccessibilityServices: String): List<String> = emptyList()
    suspend fun repairAccessibility(context: Context): Result<String> = unavailable()
    suspend fun autoGrantNecessaryPermissions(context: Context): Result<String> = unavailable()
    suspend fun autoGrantAllPermissions(context: Context): Result<String> = unavailable()
    suspend fun reapplySavedSetup(context: Context): Result<String> = unavailable()
    fun isSensitiveNotificationAccessAllowed(context: Context): Boolean = false
    suspend fun grantSensitiveNotificationAccessAndRestart(context: Context, onGranted: suspend () -> Unit): Result<String> = unavailable()
    suspend fun grantOemAutostartAndKillProtection(context: Context): Result<String> = unavailable()
    private fun unavailable(): Result<String> = Result.failure(IllegalStateException("Shizuku removed in Orbit Touch"))
}
