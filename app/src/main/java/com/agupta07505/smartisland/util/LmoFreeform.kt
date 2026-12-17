/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo

/** LMO Freeform (LibreMobileOS, bundled in several custom ROMs). */
object LmoFreeform {
    const val PACKAGE = "com.libremobileos.freeform"
    const val ACTION_START = "com.libremobileos.freeform.START_FREEFORM"
    const val EXTRA_PACKAGE = "packageName"
    const val EXTRA_ACTIVITY = "activityName"
    const val EXTRA_USER_ID = "userId"
    const val EXTRA_TASK_ID = "taskId"

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Null if the app has no launcher activity. */
    fun launcherComponent(pm: PackageManager, packageName: String): ComponentName? =
        pm.getLaunchIntentForPackage(packageName)?.component

    /**
     * Activity an activity-type PendingIntent would open (Android 14+ `queryIntentComponents`, by reflection as it is
     * not in the public SDK)
     */
    fun pendingIntentActivity(pending: PendingIntent): ComponentName? = try {
        val infos = PendingIntent::class.java.getMethod("queryIntentComponents", Int::class.javaPrimitiveType)
            .invoke(pending, 0) as? List<*>
        val info = (infos?.firstOrNull() as? ResolveInfo)?.activityInfo
        info?.let { ComponentName(it.packageName, it.name) }
    } catch (_: Throwable) {
        null
    }

    fun startIntent(component: ComponentName, userId: Int = 0, taskId: Int = -1): Intent =
        Intent(ACTION_START).apply {
            setPackage(PACKAGE)
            putExtra(EXTRA_PACKAGE, component.packageName)
            putExtra(EXTRA_ACTIVITY, component.className)
            putExtra(EXTRA_USER_ID, userId)
            putExtra(EXTRA_TASK_ID, taskId)
        }
}
