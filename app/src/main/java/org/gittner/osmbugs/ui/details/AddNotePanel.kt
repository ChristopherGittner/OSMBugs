package org.gittner.osmbugs.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.gittner.osmbugs.R

/** Asks for the text of a new note, while the position can still be changed by moving the map */
@Composable
fun AddNotePanel(
    loggedIn: Boolean,
    sending: Boolean,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onLogin: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf("") }

    Card(
        elevation = CardDefaults.elevatedCardElevation(),
        modifier = Modifier.fillMaxWidth().padding(8.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.add_note), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.add_note_help), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                text,
                onValueChange = { text = it },
                enabled = !sending,
                label = { Text(stringResource(R.string.add_note_text)) },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            if (!loggedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.add_note_anonymous),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onLogin) { Text(stringResource(R.string.login)) }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onCancel, enabled = !sending) { Text(stringResource(R.string.cancel)) }
                Button({ onSend(text.trim()) }, enabled = !sending && text.isNotBlank()) {
                    Text(stringResource(if (sending) R.string.sending else R.string.send))
                }
            }
        }
    }
}
