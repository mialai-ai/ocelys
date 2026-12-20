/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License.
 *
 * Idée 64 : raccourcis internes des applications. Android réserve
 * les raccourcis dynamiques (LauncherApps.getShortcuts /
 * startShortcut) au lanceur par défaut ou au service vocal actif
 * (hasShortcutHostPermission) : Ocelys n'est ni l'un ni l'autre et
 * ne le deviendra pas pour ça. En revanche les raccourcis statiques
 * déclarés dans le manifeste (meta-data android.app.shortcuts) sont
 * lisibles localement via PackageManager et les ressources de
 * l'application ; on les montre et on tente leur intention, avec
 * repli propre sur l'ouverture normale si l'application refuse
 * (activité non exportée, par exemple). Si un jour Ocelys a le
 * droit d'hôte, les dynamiques s'ajoutent par la même liste.
 * Aucune permission nouvelle, aucun réseau, lecture à l'ouverture
 * du panneau seulement.
 */

package com.agupta07505.smartisland.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import android.util.Xml
import org.xmlpull.v1.XmlPullParser

data class InternalShortcut(
    val packageName: String,
    val appLabel: String,
    val shortcutId: String,
    val label: String,
    /** Intention statique lue dans le manifeste, si présente. */
    val intent: Intent? = null,
    /** Raccourci dynamique via LauncherApps, seulement si hôte. */
    val dynamic: Boolean = false
)

object InternalShortcuts {

    fun hasHostPermission(context: Context): Boolean = runCatching {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE)
            as LauncherApps
        launcherApps.hasShortcutHostPermission()
    }.getOrDefault(false)

    /** Raccourcis lisibles des paquets choisis, bornés, triés par app. */
    fun load(context: Context, packages: List<String>): List<InternalShortcut> {
        val result = mutableListOf<InternalShortcut>()
        for (pkg in packages.distinct().take(24)) {
            result += staticShortcuts(context, pkg)
            if (result.size >= 80) break
        }
        if (hasHostPermission(context)) {
            result += dynamicShortcuts(context, packages)
        }
        return result.distinctBy { it.packageName to it.shortcutId }
            .sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
            .take(80)
    }

    private fun dynamicShortcuts(
        context: Context,
        packages: List<String>
    ): List<InternalShortcut> = runCatching {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE)
            as LauncherApps
        val pm = context.packageManager
        packages.distinct().take(24).flatMap { pkg ->
            val query = LauncherApps.ShortcutQuery()
                .setPackage(pkg)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                )
            val infos = launcherApps.getShortcuts(query, Process.myUserHandle())
                .orEmpty()
            val appLabel = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
            infos.filter { it.isEnabled }.map { info ->
                InternalShortcut(
                    packageName = pkg,
                    appLabel = appLabel,
                    shortcutId = info.id,
                    label = (info.shortLabel ?: info.longLabel ?: info.id).toString(),
                    dynamic = true
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun staticShortcuts(
        context: Context,
        pkg: String
    ): List<InternalShortcut> = runCatching {
        val pm = context.packageManager
        val appInfo = pm.getApplicationInfo(pkg, 0)
        val appLabel = pm.getApplicationLabel(appInfo).toString()
        val resources = pm.getResourcesForApplication(appInfo)
        val launchIntent = pm.getLaunchIntentForPackage(pkg)
        val mainComponent = launchIntent?.component
        // Activités du paquet portant la meta-data des raccourcis.
        val pkgInfo = pm.getPackageInfo(
            pkg,
            PackageManager.GET_ACTIVITIES or PackageManager.GET_META_DATA
        )
        val result = mutableListOf<InternalShortcut>()
        for (activity in pkgInfo.activities.orEmpty()) {
            val resId = activity.metaData
                ?.getInt("android.app.shortcuts", 0) ?: 0
            if (resId == 0) continue
            val parser = resources.getXml(resId)
            try {
                result += parseShortcuts(
                    parser, resources, pkg, appLabel,
                    ComponentName(pkg, activity.name), mainComponent
                )
            } finally {
                parser.close()
            }
            if (result.size >= 12) break
        }
        result
    }.getOrDefault(emptyList())

    private fun parseShortcuts(
        parser: XmlPullParser,
        resources: android.content.res.Resources,
        pkg: String,
        appLabel: String,
        activityComponent: ComponentName,
        mainComponent: ComponentName?
    ): List<InternalShortcut> {
        val androidNs = "http://schemas.android.com/apk/res/android"
        fun attr(name: String): String? =
            parser.getAttributeValue(androidNs, name)
        fun labelOf(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            if (raw.startsWith("@")) {
                val id = raw.substring(1).toIntOrNull() ?: return null
                return runCatching { resources.getString(id) }.getOrNull()
            }
            return raw
        }
        val result = mutableListOf<InternalShortcut>()
        var currentId: String? = null
        var currentLabel: String? = null
        var currentIntent: Intent? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "shortcut" -> {
                        currentId = attr("shortcutId")
                        currentLabel = labelOf(attr("shortcutShortLabel"))
                            ?: labelOf(attr("shortcutLongLabel"))
                        currentIntent = null
                    }
                    "intent" -> if (currentId != null && currentIntent == null) {
                        val action = attr("action")
                        val targetPackage = attr("targetPackage") ?: pkg
                        val targetClass = attr("targetClass")
                        currentIntent = Intent(action).apply {
                            if (targetClass != null) {
                                component = ComponentName(targetPackage, targetClass)
                            } else {
                                setPackage(targetPackage)
                            }
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                }
            } else if (event == XmlPullParser.END_TAG && parser.name == "shortcut") {
                val id = currentId
                val label = currentLabel
                if (!id.isNullOrBlank() && !label.isNullOrBlank()) {
                    result += InternalShortcut(
                        packageName = pkg,
                        appLabel = appLabel,
                        shortcutId = id,
                        label = label.take(80),
                        intent = currentIntent ?: Intent().apply {
                            component = mainComponent ?: activityComponent
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
                currentId = null
                currentLabel = null
                currentIntent = null
                if (result.size >= 12) break
            }
            event = parser.next()
        }
        return result
    }

    /**
     * Lance le raccourci ; true si parti, false si refusé (l'appelant
     * ouvre alors l'application normalement et le dit).
     */
    fun launch(context: Context, shortcut: InternalShortcut): Boolean {
        if (shortcut.dynamic && hasHostPermission(context)) {
            val ok = runCatching {
                val launcherApps = context.getSystemService(
                    Context.LAUNCHER_APPS_SERVICE
                ) as LauncherApps
                launcherApps.startShortcut(
                    shortcut.packageName, shortcut.shortcutId, null, null,
                    Process.myUserHandle()
                )
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        val intent = shortcut.intent ?: return false
        return runCatching {
            context.startActivity(
                Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    /** Repli : ouverture normale de l'application. */
    fun launchApp(context: Context, pkg: String): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
