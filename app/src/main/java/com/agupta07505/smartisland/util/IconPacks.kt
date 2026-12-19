/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Lecture locale des packs d'icônes Android installés (idée 45),
 * Cuscon compris : Cuscon est un pack standard compatible lanceurs
 * (com.froxot.cuscon / com.froxot.cuscon.foss), pas un format
 * propriétaire. Ocelys est indépendant, non affilié à Cuscon ni aux
 * autres packs ; aucune image de pack n'est copiée ni exportée, les
 * drawables sont lus sur place dans le paquet installé.
 *
 * Règles : aucune autorisation nouvelle (visibilité déclarée en
 * <queries> dans le manifeste), lecture paresseuse à l'ouverture
 * d'un panneau ou des réglages, aucun polling, aucun travail écran
 * éteint, caches bornés, repli propre (null) si pack désinstallé,
 * appfilter illisible ou icône absente — l'appelant garde alors
 * l'icône par défaut. Limites franches : pas de masque/fond/échelle
 * du pack (iconback/iconmask/iconupon/scale ignorés, Cuscon n'en a
 * pas besoin), pas d'icônes calendrier dynamiques.
 */

package com.agupta07505.smartisland.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.drawable.Drawable
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.BuiltInIcon
import com.agupta07505.smartisland.model.CustomIconChoice
import com.agupta07505.smartisland.model.CustomIconKind
import com.agupta07505.smartisland.model.ToolsSettings
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** Un pack d'icônes installé et lisible localement. */
data class IconPackInfo(
    val packageName: String,
    val label: String
)

object IconPacks {

    /** Paquets Cuscon connus (Play et F-Droid), toujours sondés. */
    private val KNOWN_PACKAGES = listOf(
        "com.froxot.cuscon",
        "com.froxot.cuscon.foss"
    )

    /**
     * Intentions standard des packs d'icônes (celles que les
     * lanceurs interrogent), déclarées aussi en <queries>.
     */
    private fun packIntents(): List<Intent> = listOf(
        Intent("org.adw.launcher.THEMES"),
        Intent("com.gau.go.launcherex.theme"),
        Intent("com.dlto.atom.launcher.THEME"),
        Intent("com.teslacoilsw.launcher.THEME"),
        Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME"),
        Intent(Intent.ACTION_MAIN).addCategory("com.sonymobile.home.ICON_PACK")
    )

    private const val MAX_PACKS = 64
    private const val MAX_APPFILTER_ENTRIES = 20_000
    private const val MAX_DRAWABLE_NAMES = 8_000
    private const val MAX_CACHED_PACKS = 4

    /** Correspondances lues d'un appfilter : composant et paquet. */
    private class AppFilter(
        val byComponent: Map<String, String>,
        val byPackage: Map<String, String>,
        val drawableNames: List<String>,
        val packLastUpdateMs: Long
    )

    // Cache mémoire borné, protégé par synchronized(this). Aucune
    // invalidation par minuteur : revalidation explicite à
    // l'ouverture d'un panneau ou des réglages (invalidateIfChanged).
    private val appFilters = LinkedHashMap<String, AppFilter>()
    private val drawableIds = LinkedHashMap<String, Int>()

    /**
     * Packs installés visibles, Cuscon en tête s'il est là.
     * Un paquet n'est retenu que si son appfilter est lisible :
     * pas de pack fantôme dans les réglages.
     */
    fun installedPacks(context: Context): List<IconPackInfo> {
        val pm = context.packageManager
        val candidates = LinkedHashSet<String>()
        candidates.addAll(KNOWN_PACKAGES)
        packIntents().forEach { intent ->
            quietly {
                pm.queryIntentActivities(intent, 0)
                    .forEach { candidates.add(it.activityInfo.packageName) }
            }
        }
        candidates.remove(context.packageName)
        return candidates
            .take(MAX_PACKS * 2)
            .mapNotNull { packageName ->
                val label = quietly {
                    pm.getApplicationLabel(
                        pm.getApplicationInfo(packageName, 0)
                    ).toString()
                } ?: return@mapNotNull null
                if (appFilter(context, packageName) == null) {
                    null
                } else {
                    IconPackInfo(packageName, label)
                }
            }
            .sortedWith(
                compareByDescending<IconPackInfo> {
                    it.packageName in KNOWN_PACKAGES
                }.thenBy { it.label.lowercase() }
            )
            .take(MAX_PACKS)
    }

    fun isInstalled(context: Context, packageName: String): Boolean =
        packageName.isNotBlank() && quietly {
            context.packageManager.getApplicationInfo(packageName, 0)
        } != null

    /**
     * Revalide le cache d'un pack si le paquet a été mis à jour ou
     * désinstallé depuis la lecture. Appelé une fois à l'ouverture
     * d'un panneau/des réglages, jamais en boucle.
     */
    fun invalidateIfChanged(context: Context, packageName: String) {
        if (packageName.isBlank()) return
        val cached = synchronized(this) { appFilters[packageName] } ?: return
        val current = quietly {
            context.packageManager.getPackageInfo(packageName, 0).lastUpdateTime
        }
        if (current == null || current != cached.packLastUpdateMs) {
            synchronized(this) {
                appFilters.remove(packageName)
                drawableIds.keys.removeAll { it.startsWith("$packageName/") }
            }
        }
    }

    /** Noms de drawables du pack (pour le sélecteur), bornés et triés. */
    fun drawableNames(context: Context, packPackage: String): List<String> =
        appFilter(context, packPackage)?.drawableNames ?: emptyList()

    /**
     * Icône personnalisée d'une application, ou null = icône par
     * défaut. Priorité : choix explicite par application, sinon
     * pack global. Tout échec (pack absent, icône absente) = null.
     */
    fun appIcon(
        context: Context,
        tools: ToolsSettings,
        packageName: String
    ): Drawable? {
        if (!tools.customIconsEnabled || packageName.isBlank()) return null
        val choice = tools.appIconChoices[packageName]
            ?.let { CustomIconChoice.decode(it) }
        if (choice != null) return choiceIcon(context, choice)
        val pack = tools.customIconPackPackage
        if (pack.isBlank()) return null
        val drawableName = drawableNameForApp(context, pack, packageName)
            ?: return null
        return packDrawable(context, pack, drawableName)
    }

    /** Icône personnalisée d'une action du catalogue, ou null. */
    fun actionIcon(
        context: Context,
        tools: ToolsSettings,
        actionName: String
    ): Drawable? {
        if (!tools.customIconsEnabled) return null
        // DEMANDE-009 : exception d'icône posée sur l'ancienne
        // action récentes vaut pour le panneau Applications.
        val encoded = tools.actionIconChoices[actionName]
            ?: when (actionName) {
                "APP_DRAWER_PANEL" -> tools.actionIconChoices["RECENTS_PANEL"]
                "RECENTS_PANEL" -> tools.actionIconChoices["APP_DRAWER_PANEL"]
                else -> null
            }
        val choice = encoded?.let { CustomIconChoice.decode(it) } ?: return null
        return choiceIcon(context, choice)
    }

    /** Icône de pack choisie pour un élément flottant, ou null. */
    fun elementIcon(
        context: Context,
        tools: ToolsSettings,
        packPackage: String,
        drawableName: String
    ): Drawable? {
        if (!tools.customIconsEnabled ||
            packPackage.isBlank() || drawableName.isBlank()
        ) {
            return null
        }
        return packDrawable(context, packPackage, drawableName)
    }

    private fun choiceIcon(
        context: Context,
        choice: CustomIconChoice
    ): Drawable? = when (choice.kind) {
        CustomIconKind.Default -> null
        CustomIconKind.BuiltIn -> quietly {
            context.getDrawable(builtInDrawableRes(choice.builtIn))
        }
        CustomIconKind.PackDrawable ->
            packDrawable(context, choice.packPackage, choice.drawableName)
    }

    fun builtInDrawableRes(icon: BuiltInIcon): Int = when (icon) {
        BuiltInIcon.Star -> R.drawable.ic_star
        BuiltInIcon.Pin -> R.drawable.ic_pin
        BuiltInIcon.Apps -> R.drawable.ic_app_drawer
        BuiltInIcon.History -> R.drawable.ic_history
        BuiltInIcon.Reminder -> R.drawable.ic_reminder
        BuiltInIcon.Translate -> R.drawable.ic_translate
        BuiltInIcon.CopyText -> R.drawable.ic_copy_text
        BuiltInIcon.OneHand -> R.drawable.ic_one_hand
        BuiltInIcon.Check -> R.drawable.ic_task_check
    }

    /**
     * Nom du drawable du pack pour une application : composant de
     * lancement d'abord (clé appfilter exacte), sinon première
     * correspondance du paquet.
     */
    fun drawableNameForApp(
        context: Context,
        packPackage: String,
        packageName: String
    ): String? {
        val filter = appFilter(context, packPackage) ?: return null
        val component = quietly {
            context.packageManager.getLaunchIntentForPackage(packageName)
                ?.component
        }
        if (component != null) {
            filter.byComponent[componentKey(component)]?.let { return it }
            // Certains packs écrivent le paquet seul comme composant.
            filter.byComponent[packageName]?.let { return it }
        }
        return filter.byPackage[packageName]
    }

    /** Drawable lu dans le paquet du pack, jamais copié. */
    fun packDrawable(
        context: Context,
        packPackage: String,
        drawableName: String
    ): Drawable? {
        if (!CustomIconChoice.isValidPackageName(packPackage) ||
            !CustomIconChoice.isValidDrawableName(drawableName)
        ) {
            return null
        }
        val resources = quietly {
            context.packageManager.getResourcesForApplication(packPackage)
        } ?: return null
        val id = drawableId(resources, packPackage, drawableName)
        if (id == 0) return null
        return quietly { resources.getDrawable(id, null)?.mutate() }
    }

    private fun drawableId(
        resources: Resources,
        packPackage: String,
        drawableName: String
    ): Int {
        val key = "$packPackage/$drawableName"
        synchronized(this) { drawableIds[key]?.let { return it } }
        val id = quietly {
            resources.getIdentifier(drawableName, "drawable", packPackage)
        } ?: 0
        if (id != 0) {
            synchronized(this) {
                if (drawableIds.size >= 512) drawableIds.clear()
                drawableIds[key] = id
            }
        }
        return id
    }

    private fun componentKey(component: ComponentName): String =
        "${component.packageName}/${component.className}"

    private fun appFilter(context: Context, packPackage: String): AppFilter? {
        synchronized(this) { appFilters[packPackage]?.let { return it } }
        val parsed = parseAppFilter(context, packPackage) ?: return null
        synchronized(this) {
            if (appFilters.size >= MAX_CACHED_PACKS) {
                // Éjecte le plus ancien (ordre d'insertion).
                appFilters.keys.firstOrNull()?.let { appFilters.remove(it) }
            }
            appFilters[packPackage] = parsed
        }
        return parsed
    }

    /**
     * Lit appfilter.xml : ressource xml du pack d'abord, sinon
     * fichier assets (les deux emplacements standards). Borné en
     * nombre d'entrées ; toute erreur = null, jamais d'exception.
     */
    private fun parseAppFilter(
        context: Context,
        packPackage: String
    ): AppFilter? {
        val pm = context.packageManager
        val resources = quietly {
            pm.getResourcesForApplication(packPackage)
        } ?: return null
        val lastUpdate = quietly {
            pm.getPackageInfo(packPackage, 0).lastUpdateTime
        } ?: 0L

        val byComponent = HashMap<String, String>()
        val byPackage = HashMap<String, String>()
        val names = LinkedHashSet<String>()

        fun record(component: String, drawable: String) {
            if (!CustomIconChoice.isValidDrawableName(drawable)) return
            // Clé appfilter : ComponentInfo{paquet/classe} ou paquet/classe.
            val key = component
                .removePrefix("ComponentInfo{")
                .removeSuffix("}")
                .trim()
            if (key.isBlank() || key.length > 400) return
            if (byComponent.size < MAX_APPFILTER_ENTRIES) {
                byComponent.putIfAbsent(key, drawable)
            }
            val pkg = key.substringBefore('/')
            if (pkg.isNotBlank() && byPackage.size < MAX_APPFILTER_ENTRIES) {
                byPackage.putIfAbsent(pkg, drawable)
            }
            if (names.size < MAX_DRAWABLE_NAMES) names.add(drawable)
        }

        fun consume(parser: XmlPullParser) {
            var entries = 0
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT &&
                entries < MAX_APPFILTER_ENTRIES
            ) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val component = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (component != null && drawable != null) {
                        record(component, drawable)
                        entries++
                    }
                }
                event = parser.next()
            }
        }

        val xmlId = quietly {
            resources.getIdentifier("appfilter", "xml", packPackage)
        } ?: 0
        var read = false
        if (xmlId != 0) {
            val parser: XmlResourceParser? = quietly {
                resources.getXml(xmlId)
            }
            if (parser != null) {
                read = quietly { consume(parser); true } == true
                quietly { parser.close() }
            }
        }
        if (!read || byComponent.isEmpty()) {
            // Repli assets/appfilter.xml (autre emplacement standard).
            quietly {
                resources.assets.open("appfilter.xml").use { input ->
                    val parser = XmlPullParserFactory.newInstance()
                        .newPullParser()
                    parser.setInput(input, "UTF-8")
                    consume(parser)
                }
                read = true
            }
        }
        if (!read || byComponent.isEmpty()) return null
        return AppFilter(
            byComponent = byComponent,
            byPackage = byPackage,
            drawableNames = names.sorted(),
            packLastUpdateMs = lastUpdate
        )
    }
}
