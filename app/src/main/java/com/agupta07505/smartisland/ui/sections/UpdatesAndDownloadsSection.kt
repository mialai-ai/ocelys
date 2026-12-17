/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * BUG-015 : Ocelys n'a aucune autorisation réseau, donc aucune
 * recherche de mises à jour dans l'app. Cet écran ne promet plus
 * que ce qui est vrai : la version installée, et les crédits avec
 * liens externes explicites ouverts dans le navigateur au choix
 * de l'utilisateur.
 */

package com.agupta07505.smartisland.ui.sections

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.BuildConfig
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.util.GitHubContributor
import com.agupta07505.smartisland.util.runCatchingLogged

private const val TAG = "UpdatesAndDownloads"

@Composable
fun UpdatesAndDownloadsSection(
    settings: SmartIslandSettings = SmartIslandSettings.Default,
    repository: SmartIslandSettingsRepository? = null
) {
    val context = LocalContext.current
    val currentVersion = remember(context) { getAppVersion(context) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.current_version_title))
                Text(
                    text = "v$currentVersion",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SettingsDescription(stringResource(R.string.card_updates_downloads_desc))
            }
        }

        TopContributorsCard(
            contributors = emptyList(),
            onContributeClick = {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/agupta07505/SmartIsland/blob/main/CONTRIBUTING.md")
                )
                runCatchingLogged(TAG, "Failed to open Contributing link") {
                    context.startActivity(intent)
                }
            },
            onContributorClick = { contributor: GitHubContributor ->
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(contributor.htmlUrl))
                runCatchingLogged(TAG, "Failed to open Contributor profile") {
                    context.startActivity(intent)
                }
            }
        )
    }
}

private fun getAppVersion(context: Context): String {
    return runCatchingLogged(TAG, "Failed to get app version") {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName ?: BuildConfig.VERSION_NAME
    } ?: BuildConfig.VERSION_NAME
}
