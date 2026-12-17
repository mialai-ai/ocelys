/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Icônes vectorielles des intégrations locales (demande de Miai,
 * 2026-12-17) : soleil/nuage pour Breezy Weather (LGPL-3.0),
 * liste avec coches pour Tasks.org (GPL-3.0), au lieu des lettres
 * B et T du repli générique. Aucun emoji, aucune ressource
 * propriétaire, crédits conservés, projet indépendant non affilié.
 */
package com.agupta07505.smartisland.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector

internal const val BREEZY_PACKAGE = "org.breezyweather"
internal const val TASKSORG_PACKAGE = "org.tasks"

/** Icône parlante d'une intégration locale, ou null hors intégrations. */
internal fun integrationIcon(packageName: String?): ImageVector? = when (packageName) {
    BREEZY_PACKAGE -> Icons.Rounded.WbSunny
    TASKSORG_PACKAGE -> Icons.Rounded.Checklist
    else -> null
}
