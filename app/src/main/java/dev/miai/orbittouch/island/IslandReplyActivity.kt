// Attention : Code généré par IA
package dev.miai.orbittouch.island

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Saisie de réponse rapide à une notification depuis la Smart Island.
 * Le texte n'est jamais stocké : il part directement dans l'action
 * RemoteInput de la notification, en mémoire seulement.
 */
class IslandReplyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = intent.getStringExtra(EXTRA_KEY).orEmpty()
        val notification = IslandRuntime.notifications.firstOrNull { it.key == key }
        setContent {
            MaterialTheme {
                var text by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { finish() },
                    title = {
                        Text(
                            notification?.let {
                                "Répondre à ${it.appLabel}"
                            } ?: "Répondre",
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            notification?.title?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedTextField(
                                value = text,
                                onValueChange = { text = it.take(2000) },
                                label = { Text("Votre réponse") },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val sent = text.isNotBlank() &&
                                    IslandRuntime.sendReply(
                                        this@IslandReplyActivity, key, text.trim(),
                                    )
                                Toast.makeText(
                                    this@IslandReplyActivity,
                                    if (sent) {
                                        "Réponse envoyée"
                                    } else {
                                        "Réponse impossible : action expirée"
                                    },
                                    Toast.LENGTH_SHORT,
                                ).show()
                                finish()
                            },
                            enabled = text.isNotBlank(),
                        ) { Text("Envoyer") }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { finish() }) {
                            Text("Annuler")
                        }
                    },
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }

    companion object {
        const val EXTRA_KEY = "notification_key"
    }
}
