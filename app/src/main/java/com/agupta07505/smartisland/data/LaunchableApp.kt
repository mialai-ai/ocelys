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

    // Batterie (1.11.5) : cache processus de la liste des
    // applications, sans récepteur package permanent (il réveillait
    // le processus à chaque installation, écran éteint compris,
    // pour une liste seulement lue dans les sélecteurs). La
    // fraîcheur est vérifiée à l'usage : au-delà d'une minute, la
    // prochaine ouverture de sélecteur relit la liste, une fois.
    @Volatile
    private var installedCache: List<LaunchableApp>? = null

    @Volatile
    private var installedCacheAtMs = 0L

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

    /**
     * Toutes les applications lançables, Ocelys compris
     * (BUG-018, Ocelys absent de la liste des apps à ouvrir) :
     * l'action « ouvrir une application », les raccourcis, les
     * profils et la personnalisation par application doivent
     * pouvoir choisir Ocelys lui-même. Aucune auto-exclusion ici ;
     * les rares exclusions délibérées (portée d'une règle
     * d'automatisation visuelle, calculatrice) sont appliquées et
     * expliquées à leur point d'usage. Visibilité Android 13 :
     * l'intent MAIN/LAUNCHER est déclaré dans <queries> du
     * manifeste, et notre propre package nous est toujours visible.
     */
    fun installedApps(context: Context): List<LaunchableApp> {
        val cached = installedCache
        if (cached != null &&
            android.os.SystemClock.elapsedRealtime() - installedCacheAtMs < CACHE_TTL_MS
        ) return cached
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = context.packageManager.queryIntentActivities(launcherIntent, 0)
            .asSequence()
            .map { info ->
                LaunchableApp(
                    packageName = info.activityInfo.packageName,
                    label = info.loadLabel(context.packageManager).toString()
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
        installedCache = apps
        installedCacheAtMs = android.os.SystemClock.elapsedRealtime()
        return apps
    }

    fun shortcuts(
        context: Context,
        selectedPackages: List<String>,
        limit: Int = PinnedApps.MAX * 2
    ): List<LaunchableApp> {
        // 1.8.0 : seuls les paquets choisis sont résolus (selectedApps),
        // plus de queryIntentActivities complète à chaque allumage.
        // Applications récentes : suivi local opt-in (RecentAppsStore),
        // lues par la page Récents, pas ici. Aucun usage-stats.
        return selectedApps(context, selectedPackages).take(limit)
    }

    private const val CACHE_TTL_MS = 60_000L
}
