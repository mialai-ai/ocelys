/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.data

import android.content.Context
import android.content.Intent
import com.agupta07505.smartisland.util.quietly

data class LaunchableApp(
    val packageName: String,
    val label: String
)

object AppShortcutProvider {
    fun selectedApps(context: Context, packages: List<String>): List<LaunchableApp> =
        packages.mapNotNull { entry ->
            if (PinnedApps.isFolder(entry)) {
                val labels = PinnedApps.members(entry).mapNotNull { appLabel(context, it) }
                if (labels.isEmpty()) null else LaunchableApp(entry, labels.joinToString(", "))
            } else {
                appLabel(context, entry)?.let { LaunchableApp(entry, it) }
            }
        }

    private fun appLabel(context: Context, packageName: String): String? = quietly {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString()
    }

    fun installedApps(context: Context): List<LaunchableApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(launcherIntent, 0)
            .asSequence()
            .map { info ->
                LaunchableApp(
                    packageName = info.activityInfo.packageName,
                    label = info.loadLabel(context.packageManager).toString()
                )
            }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun hasUsageAccess(context: Context): Boolean = false // usage-stats removed in Orbit Touch

    fun shortcuts(
        context: Context,
        selectedPackages: List<String>,
        includeRecent: Boolean,
        limit: Int = PinnedApps.MAX * 2
    ): List<LaunchableApp> {
        val installed = installedApps(context)
        val byPackage = installed.associateBy { it.packageName }
        val selected = selectedPackages.mapNotNull { entry ->
            if (PinnedApps.isFolder(entry)) {
                val labels = PinnedApps.members(entry).mapNotNull { byPackage[it]?.label }
                if (labels.isEmpty()) null else LaunchableApp(entry, labels.joinToString(", "))
            } else {
                byPackage[entry]
            }
        }
        // Recent apps abandoned: they required PACKAGE_USAGE_STATS.
        return selected.take(limit)
    }

}
