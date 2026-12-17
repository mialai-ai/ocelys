/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.sections

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ForkRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.BuildConfig
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.components.ClickableRowItem
import com.agupta07505.smartisland.ui.glass.Card
import com.agupta07505.smartisland.util.GitHubApiService
import com.agupta07505.smartisland.util.GitHubRepoStats
import com.agupta07505.smartisland.util.runCatchingLogged

private const val TAG = "AboutSection"

private fun viewIntent(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

private fun launchOrToast(context: Context, intent: Intent, failureLog: String, failureToast: String) {
    runCatchingLogged(TAG, failureLog) {
        context.startActivity(intent)
    } ?: context.showToast(failureToast)
}

private fun openLink(context: Context, url: String, failureLog: String) =
    launchOrToast(context, viewIntent(url), failureLog, "Cannot open link")

@Composable
fun AboutSection(
    settings: SmartIslandSettings = SmartIslandSettings.Default,
    repository: SmartIslandSettingsRepository? = null,
    onNavigateToUpdates: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentVersion = remember(context) { getAppVersion(context) }
    var showSecretRoadmap by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableStateOf(0) }
    var versionTapAtMs by remember { mutableStateOf(0L) }
    if (showSecretRoadmap) {
        SecretRoadmapDialog(onDismiss = { showSecretRoadmap = false })
    }
    var repoStats by remember { mutableStateOf<GitHubRepoStats?>(null) }

    LaunchedEffect(settings.allowNetworkChecks) {
        if (!settings.allowNetworkChecks) return@LaunchedEffect
        GitHubApiService.getRepoStats().onSuccess { repoStats = it }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Ocelys refonte: independence first, credits kept in full
        SettingsCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsGroupTitle(stringResource(R.string.orbit_independent_title))
                SettingsDescription(stringResource(R.string.orbit_ai_notice))
                SettingsDescription(stringResource(R.string.orbit_independent_body))
                SettingsDescription(stringResource(R.string.orbit_credits_body))
            }
        }
        AboutRepoCard(context = context, currentVersion = currentVersion, repoStats = repoStats, onVersionTap = {
            val now = System.currentTimeMillis()
            versionTapCount = if (now - versionTapAtMs > 3_000L) 1 else versionTapCount + 1
            versionTapAtMs = now
            if (versionTapCount >= 7) {
                versionTapCount = 0
                showSecretRoadmap = true
            }
        },
        onVersionLongPress = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("Version Ocelys", currentVersion))
            Toast.makeText(
                context,
                "Version $currentVersion copiée",
                Toast.LENGTH_SHORT
            ).show()
        })
        PrivacyShieldCard()
        AboutLinksCard(context = context, currentVersion = currentVersion)
        AboutFontsCard()
        DeveloperContactCard(context = context)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun AboutRepoCard(
    context: Context,
    currentVersion: String,
    repoStats: GitHubRepoStats?,
    onVersionTap: () -> Unit = {},
    onVersionLongPress: () -> Unit = {}
) {
    SettingsCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                SettingsGroupTitle("Ocelys")
                // 7 appuis : écran secret. Appui long : copie du numéro.
                Box(
                    modifier = Modifier.combinedClickable(
                        onClick = onVersionTap,
                        onLongClick = onVersionLongPress
                    )
                ) {
                    SettingsDescription("Version $currentVersion")
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RepoBadge(
                    icon = Icons.Rounded.Star,
                    label = "Stars",
                    value = repoStats?.stars?.toString() ?: "—",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { context.startActivity(viewIntent("https://github.com/mialai-ai/orbit-touch")) }
                )
                RepoBadge(
                    icon = Icons.Rounded.ForkRight,
                    label = "Forks",
                    value = repoStats?.forks?.toString() ?: "—",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { context.startActivity(viewIntent("https://github.com/mialai-ai/orbit-touch/fork")) }
                )
                RepoBadge(
                    icon = Icons.Rounded.BugReport,
                    label = "Issues",
                    value = repoStats?.openIssues?.toString() ?: "—",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { context.startActivity(viewIntent("https://github.com/mialai-ai/orbit-touch/issues")) }
                )
                RepoBadge(
                    icon = Icons.Rounded.Description,
                    label = "License",
                    value = repoStats?.licenseName ?: "GPL-3.0",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { context.startActivity(viewIntent("https://github.com/mialai-ai/orbit-touch/blob/refonte/LICENSE")) }
                )
            }
        }
    }
}

@Composable
private fun PrivacyShieldCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = "Privacy Shield",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.privacy_shield_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.privacy_shield_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun AboutLinksCard(
    context: Context,
    currentVersion: String
) {
    SettingsCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.about_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            ClickableRowItem(
                label = stringResource(R.string.version_title),
                value = currentVersion,
                icon = Icons.Rounded.Info,
                onClick = {}
            )
            SettingsDivider(alpha = 0.25f)

            ClickableRowItem(
                label = stringResource(R.string.privacy_policy_title),
                subtitle = stringResource(R.string.privacy_policy_desc),
                icon = Icons.Rounded.Lock,
                onClick = { openLink(context, "https://github.com/mialai-ai/orbit-touch/blob/refonte/docs/PRIVACY.md", "Failed to open Privacy Policy") }
            )
            SettingsDivider(alpha = 0.25f)

            ClickableRowItem(
                label = stringResource(R.string.terms_of_use_title),
                subtitle = stringResource(R.string.license_title),
                infoDescription = null,
                icon = Icons.Rounded.Description,
                onClick = { openLink(context, "https://github.com/mialai-ai/orbit-touch/blob/refonte/LICENSE", "Failed to open Terms of Use") }
            )
            SettingsDivider(alpha = 0.25f)

            ClickableRowItem(
                label = stringResource(R.string.about_orbit_repo),
                subtitle = stringResource(R.string.star_on_github),
                infoDescription = null,
                icon = Icons.Rounded.Code,
                onClick = { openLink(context, "https://github.com/mialai-ai/orbit-touch", "Failed to open Ocelys repository") }
            )
            SettingsDivider(alpha = 0.25f)

            // Credit link only: Ocelys is not affiliated with Smart Island
            ClickableRowItem(
                label = stringResource(R.string.about_smart_island_credit),
                subtitle = "© Animesh Gupta (agupta07505), GPL-3.0",
                infoDescription = null,
                icon = Icons.Rounded.Code,
                onClick = { openLink(context, "https://github.com/agupta07505/SmartIsland", "Failed to open Smart Island credit link") }
            )
        }
    }
}

@Composable
private fun AboutFontsCard() {
    SettingsCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsGroupTitle(stringResource(R.string.about_fonts_title))
            Text(
                text = stringResource(R.string.about_fonts_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeveloperContactCard(context: Context) {
    SettingsCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.developer_contact_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ContactButton(
                    icon = { GithubIcon(tint = MaterialTheme.colorScheme.onSurface) },
                    label = "Ocelys",
                    onClick = { openLink(context, "https://github.com/mialai-ai/orbit-touch", "Failed to open Ocelys repository") },
                    modifier = Modifier.weight(1f)
                )
                ContactButton(
                    icon = { GithubIcon(tint = MaterialTheme.colorScheme.onSurface) },
                    label = "Smart Island (crédit)",
                    onClick = { openLink(context, "https://github.com/agupta07505/SmartIsland", "Failed to open Smart Island credit link") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RepoBadge(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            HintText(label)
            Text(text = value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ContactButton(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun GithubIcon(tint: Color = Color.Black) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val scaleX = size.width / 24f
        val scaleY = size.height / 24f
        val path = Path().apply {
            moveTo(12f * scaleX, 2f * scaleY)
            cubicTo(6.477f * scaleX, 2f * scaleY, 2f * scaleX, 6.477f * scaleX, 2f * scaleX, 12f * scaleY)
            cubicTo(2f * scaleX, 16.42f * scaleY, 4.865f * scaleX, 20.166f * scaleY, 8.839f * scaleX, 21.489f * scaleY)
            cubicTo(9.339f * scaleX, 21.581f * scaleY, 9.521f * scaleX, 21.272f * scaleY, 9.521f * scaleX,
                21.007f * scaleY)
            cubicTo(9.521f * scaleX, 20.77f * scaleY, 9.513f * scaleX, 20.141f * scaleY, 9.508f * scaleX,
                19.307f * scaleY)
            cubicTo(6.726f * scaleX, 19.91f * scaleY, 6.139f * scaleX, 17.97f * scaleY, 6.139f * scaleX,
                17.97f * scaleY)
            cubicTo(5.685f * scaleX, 16.814f * scaleY, 5.029f * scaleX, 16.506f * scaleY, 5.029f * scaleX,
                16.506f * scaleY)
            cubicTo(4.121f * scaleX, 15.886f * scaleY, 5.098f * scaleX, 15.898f * scaleY, 5.098f * scaleX,
                15.898f * scaleY)
            cubicTo(6.101f * scaleX, 15.968f * scaleY, 6.629f * scaleX, 16.928f * scaleY, 6.629f * scaleX,
                16.928f * scaleY)
            cubicTo(7.521f * scaleX, 18.457f * scaleY, 8.97f * scaleX, 18.015f * scaleY, 9.539f * scaleX,
                17.759f * scaleY)
            cubicTo(9.631f * scaleX, 17.113f * scaleY, 9.889f * scaleX, 16.673f * scaleY, 10.175f * scaleX,
                16.423f * scaleY)
            cubicTo(7.955f * scaleX, 16.17f * scaleY, 5.62f * scaleX, 15.313f * scaleY, 5.62f * scaleX, 11.48f * scaleY)
            cubicTo(5.62f * scaleX, 10.389f * scaleY, 6.01f * scaleX, 9.496f * scaleY, 6.649f * scaleX, 8.797f * scaleY)
            cubicTo(6.546f * scaleX, 8.544f * scaleY, 6.203f * scaleX, 7.527f * scaleY, 6.747f * scaleX, 6.15f * scaleY)
            cubicTo(6.747f * scaleX, 6.15f * scaleY, 7.587f * scaleX, 5.881f * scaleY, 9.497f * scaleX, 7.175f * scaleY)
            cubicTo(10.295f * scaleX, 6.953f * scaleY, 11.15f * scaleX, 6.842f * scaleY, 12f * scaleX, 6.838f * scaleY)
            cubicTo(12.85f * scaleX, 6.842f * scaleY, 13.705f * scaleX, 6.953f * scaleY, 14.503f * scaleX,
                7.175f * scaleY)
            cubicTo(16.413f * scaleX, 5.881f * scaleY, 17.253f * scaleX, 6.15f * scaleY, 17.253f * scaleX,
                6.15f * scaleY)
            cubicTo(17.797f * scaleX, 7.527f * scaleY, 17.454f * scaleX, 8.544f * scaleY, 17.351f * scaleX,
                8.797f * scaleY)
            cubicTo(17.99f * scaleX, 9.496f * scaleY, 18.38f * scaleX, 10.389f * scaleY, 18.38f * scaleX,
                11.48f * scaleY)
            cubicTo(18.38f * scaleX, 15.323f * scaleY, 16.041f * scaleX, 16.168f * scaleY, 13.813f * scaleX,
                16.415f * scaleY)
            cubicTo(14.172f * scaleX, 16.724f * scaleY, 14.491f * scaleX, 17.334f * scaleY, 14.491f * scaleX,
                18.267f * scaleY)
            cubicTo(14.491f * scaleX, 19.603f * scaleY, 14.479f * scaleX, 20.682f * scaleY, 14.479f * scaleX,
                21.01f * scaleY)
            cubicTo(14.479f * scaleX, 21.277f * scaleY, 14.659f * scaleX, 21.589f * scaleY, 15.167f * scaleX,
                21.489f * scaleY)
            cubicTo(19.141f * scaleX, 20.16f * scaleY, 22f * scaleX, 12f * scaleY, 22f * scaleX, 12f * scaleY)
            cubicTo(22f * scaleX, 6.477f * scaleY, 17.523f * scaleX, 2f * scaleY, 12f * scaleX, 2f * scaleY)
            close()
        }
        drawPath(path, color = tint)
    }
}

private fun getAppVersion(context: Context): String {
    return runCatchingLogged(TAG, "Failed to get app version") {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName ?: BuildConfig.VERSION_NAME
    } ?: BuildConfig.VERSION_NAME
}
