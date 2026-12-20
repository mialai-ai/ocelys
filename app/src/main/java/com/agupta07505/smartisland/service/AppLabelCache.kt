/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.agupta07505.smartisland.util.runCatchingLogged

/**
 * Batterie : noms d'apps cachés (LRU borné) au lieu d'un IPC
 * PackageManager par notification. Un échec de lecture n'est jamais
 * caché : le prochain post réessaie, avec repli sur l'ApplicationInfo
 * attachée à la notification puis sur le nom de paquet.
 */
internal class AppLabelCache(private val packageManager: PackageManager) {
    private val labels = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_LABELS
    }

    fun labelOf(pkg: String): String = cachedOrLoad(pkg) ?: pkg

    fun labelOf(pkg: String, attachedAppInfo: ApplicationInfo?): String =
        cachedOrLoad(pkg)
            ?: attachedAppInfo?.let {
                runCatchingLogged(TAG, "Label from notification app info failed") {
                    packageManager.getApplicationLabel(it).toString()
                }
            }
            ?: pkg

    private fun cachedOrLoad(pkg: String): String? {
        synchronized(labels) { labels[pkg]?.let { return it } }
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        } catch (e: Exception) {
            com.agupta07505.smartisland.util.AppLogRecorder.e(TAG, "GetApplicationLabel failed", e)
            return null
        }
        synchronized(labels) { labels[pkg] = label }
        return label
    }

    private companion object {
        const val TAG = "SmartIslandNotificationListener"
        const val MAX_LABELS = 128
    }
}
