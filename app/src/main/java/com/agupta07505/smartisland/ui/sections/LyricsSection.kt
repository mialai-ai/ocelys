/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Réglages paroles défilantes (#40) : dossier local SAF (.lrc +
 * MP3 à tags embarqués) et import manuel .lrc prioritaire.
 * Aucune permission nouvelle, aucun réseau ; la récupération en
 * ligne via Downloader est dite reportée, pas promise.
 */

package com.agupta07505.smartisland.ui.sections

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.util.MusicLyricsRepository

@Composable
internal fun LyricsCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val imported = remember(refresh) {
        MusicLyricsRepository.importedCount(context)
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            MusicLyricsRepository.invalidate()
            update(tools.copy(lyricsFolderUri = uri.toString()))
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        var done = 0
        for (uri in uris) {
            val name = displayName(context, uri) ?: "paroles.lrc"
            if (MusicLyricsRepository.importLrc(context, uri, name)) {
                done++
            }
        }
        refresh++
        Toast.makeText(
            context,
            if (done > 0) R.string.lyrics_import_done
            else R.string.lyrics_import_failed,
            Toast.LENGTH_SHORT
        ).show()
    }

    CollapsibleCard(
        title = stringResource(R.string.lyrics_title),
        stateKey = "tools.lyrics",
        searchKeyPrefix = "tools.lyrics",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsDescription(stringResource(R.string.lyrics_desc))
            SettingsDescription(
                stringResource(
                    if (tools.lyricsFolderUri.isBlank()) {
                        R.string.lyrics_folder_none
                    } else {
                        R.string.lyrics_folder_set
                    }
                )
            )
            OutlinedButton(
                onClick = { folderLauncher.launch(null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.lyrics_folder_choose))
            }
            if (MusicLyricsRepository.lastDiagnostic.isNotBlank()) {
                SettingsDescription(MusicLyricsRepository.lastDiagnostic)
            }
            if (tools.lyricsFolderUri.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        MusicLyricsRepository.rescan()
                        refresh++
                        Toast.makeText(
                            context,
                            R.string.lyrics_rescan_done,
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.lyrics_rescan))
                }
                OutlinedButton(
                    onClick = {
                        MusicLyricsRepository.invalidate()
                        update(tools.copy(lyricsFolderUri = ""))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.lyrics_folder_clear))
                }
            }
            SettingsDescription(
                stringResource(R.string.lyrics_import_desc, imported)
            )
            OutlinedButton(
                onClick = {
                    importLauncher.launch(
                        arrayOf("text/*", "application/octet-stream")
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.lyrics_import))
            }
            if (imported > 0) {
                OutlinedButton(
                    onClick = {
                        MusicLyricsRepository.clearImports(context)
                        refresh++
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.lyrics_import_clear))
                }
            }
            SettingsDescription(
                stringResource(R.string.lyrics_downloader_note)
            )
        }
    }
}

private fun displayName(
    context: android.content.Context,
    uri: Uri
): String? = runCatching {
    context.contentResolver.query(
        uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()
