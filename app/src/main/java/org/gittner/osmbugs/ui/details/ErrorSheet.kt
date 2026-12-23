package org.gittner.osmbugs.ui.details

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import org.gittner.osmbugs.R
import org.gittner.osmbugs.data.net.OsmoseApi
import org.gittner.osmbugs.model.FixmeError
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.MapError
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseError
import org.gittner.osmbugs.ui.MainState
import org.gittner.osmbugs.ui.MainViewModel
import org.gittner.osmbugs.ui.Panel
import org.gittner.osmbugs.ui.format
import org.gittner.osmbugs.ui.headline
import org.gittner.osmbugs.ui.icon
import org.gittner.osmbugs.ui.label
import org.gittner.osmbugs.ui.title

/** What the user can do with an error */
interface ErrorActions {
    fun commentNote(note: OsmNote, text: String)
    fun closeNote(note: OsmNote, text: String)
    fun reopenNote(note: OsmNote, text: String)
    fun updateKeepright(error: KeeprightError, comment: String, state: KeeprightError.State)
    fun resolveOsmose(error: OsmoseError, resolution: OsmoseApi.Resolution)
    fun login()

    /** Opens a link or a position in another app */
    fun open(uri: String)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrorSheet(state: MainState, viewModel: MainViewModel, onLogin: () -> Unit) {
    val panel = state.panel
    if (panel == null || panel == Panel.AddNote) return

    val context = LocalContext.current
    val actions = remember(viewModel, onLogin, context) {
        object : ErrorActions {
            override fun commentNote(note: OsmNote, text: String) = viewModel.commentNote(note, text)
            override fun closeNote(note: OsmNote, text: String) = viewModel.closeNote(note, text)
            override fun reopenNote(note: OsmNote, text: String) = viewModel.reopenNote(note, text)
            override fun updateKeepright(error: KeeprightError, comment: String, state: KeeprightError.State) =
                viewModel.updateKeepright(error, comment, state)

            override fun resolveOsmose(error: OsmoseError, resolution: OsmoseApi.Resolution) =
                viewModel.resolveOsmose(error, resolution)

            override fun login() = onLogin()

            override fun open(uri: String) {
                if (!context.open(uri)) viewModel.showMessage(R.string.error_no_app)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = viewModel::closePanel,
        // Keeps the marker visible
        scrimColor = Color.Transparent
    ) {
        when (panel) {
            is Panel.Choice -> ErrorChoice(panel.errors) { viewModel.select(listOf(it.key)) }
            is Panel.Details -> ErrorDetails(panel.error, state.loggedIn, state.sending, actions)
            Panel.AddNote -> Unit
        }
    }
}

private fun Context.open(uri: String): Boolean =
    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

@Composable
fun ErrorChoice(errors: List<MapError>, onSelect: (MapError) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(
            stringResource(R.string.several_errors),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        errors.forEach { error ->
            ListItem(
                supportingContent = { Text(stringResource(error.platform.title)) },
                leadingContent = { Image(painterResource(error.icon), null, Modifier.size(32.dp)) },
                modifier = Modifier.clickable { onSelect(error) }
            ) {
                Text(error.headline(), maxLines = 2)
            }
        }
    }
}

@Composable
fun ErrorDetails(error: MapError, loggedIn: Boolean, sending: Boolean, actions: ErrorActions) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        if (sending) LinearProgressIndicator(Modifier.fillMaxWidth())

        when (error) {
            is OsmNote -> NoteDetails(error, loggedIn, sending, actions)
            is KeeprightError -> KeeprightDetails(error, sending, actions)
            is OsmoseError -> OsmoseDetails(error, sending, actions)
            is FixmeError -> FixmeDetails(error, actions)
        }

        HorizontalDivider()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val position = "${error.position.latitude},${error.position.longitude}"
            TextButton({ actions.open("geo:$position?q=$position&z=18") }) {
                Text(stringResource(R.string.open_in_app))
            }
            if (error is OsmNote) {
                TextButton({ actions.open("https://www.openstreetmap.org/note/${error.id}") }) {
                    Text(stringResource(R.string.open_on_website))
                }
            }
        }
    }
}

@Composable
private fun Header(error: MapError, title: String, details: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(error.icon), contentDescription = null, Modifier.size(40.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull(stringResource(error.platform.title), details).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ColumnScope.NoteDetails(note: OsmNote, loggedIn: Boolean, sending: Boolean, actions: ErrorActions) {
    var text by rememberSaveable(note.key) { mutableStateOf("") }

    Header(
        note,
        stringResource(if (note.open) R.string.note_open else R.string.note_is_closed),
        "#${note.id}"
    )

    note.comments.forEach { comment ->
        Column {
            val author = comment.user ?: stringResource(R.string.anonymous)
            val action = when (comment.action) {
                OsmNote.Action.CLOSED -> stringResource(R.string.action_closed)
                OsmNote.Action.REOPENED -> stringResource(R.string.action_reopened)
                else -> null
            }
            Text(
                listOfNotNull(author, action, comment.date?.format()).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (comment.text.isNotBlank()) {
                SelectionContainer { Text(comment.text, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }

    if (!loggedIn) {
        Text(stringResource(R.string.note_login_hint), style = MaterialTheme.typography.bodyMedium)
        Button(actions::login) { Text(stringResource(R.string.login)) }
        return
    }

    OutlinedTextField(
        text,
        onValueChange = { text = it },
        enabled = !sending,
        label = { Text(stringResource(R.string.comment)) },
        maxLines = 5,
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        modifier = Modifier.fillMaxWidth()
    ) {
        val comment = text.trim()
        if (note.open) {
            OutlinedButton({ actions.closeNote(note, comment) }, enabled = !sending) {
                Text(stringResource(R.string.close_note))
            }
            Button({ actions.commentNote(note, comment) }, enabled = !sending && comment.isNotEmpty()) {
                Text(stringResource(R.string.add_comment))
            }
        } else {
            Button({ actions.reopenNote(note, comment) }, enabled = !sending) {
                Text(stringResource(R.string.reopen_note))
            }
        }
    }
}

@Composable
private fun ColumnScope.KeeprightDetails(error: KeeprightError, sending: Boolean, actions: ErrorActions) {
    var comment by rememberSaveable(error.key) { mutableStateOf(error.comment) }
    var state by rememberSaveable(error.key) { mutableStateOf(error.state) }

    Header(error, error.headline(), error.date?.format())
    Text(remember(error) { AnnotatedString.fromHtml(error.description) })
    ElementRow(error.element, actions)

    Column(Modifier.selectableGroup()) {
        KeeprightError.State.entries.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(state == option, enabled = !sending, role = Role.RadioButton) { state = option }
                    .padding(vertical = 8.dp)
            ) {
                RadioButton(selected = state == option, onClick = null, enabled = !sending)
                Text(
                    stringResource(
                        when (option) {
                            KeeprightError.State.OPEN -> R.string.keepright_state_open
                            KeeprightError.State.IGNORED -> R.string.keepright_state_ignored
                            KeeprightError.State.IGNORED_TEMPORARILY -> R.string.keepright_state_ignored_temporarily
                        }
                    )
                )
            }
        }
    }
    OutlinedTextField(
        comment,
        onValueChange = { comment = it },
        enabled = !sending,
        label = { Text(stringResource(R.string.comment)) },
        maxLines = 5,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        { actions.updateKeepright(error, comment.trim(), state) },
        enabled = !sending && (comment.trim() != error.comment || state != error.state),
        modifier = Modifier.align(Alignment.End)
    ) {
        Text(stringResource(R.string.save))
    }
}

@Composable
private fun OsmoseDetails(error: OsmoseError, sending: Boolean, actions: ErrorActions) {
    Header(error, error.headline(), error.date?.format())
    if (error.subtitle.isNotBlank()) Text(error.subtitle)
    error.elements.forEach { ElementRow(it, actions) }

    Text(stringResource(R.string.osmose_resolve_help), style = MaterialTheme.typography.bodySmall)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedButton(
            { actions.resolveOsmose(error, OsmoseApi.Resolution.FALSE_POSITIVE) },
            enabled = !sending
        ) {
            Text(stringResource(R.string.osmose_false_positive))
        }
        Button({ actions.resolveOsmose(error, OsmoseApi.Resolution.FIXED) }, enabled = !sending) {
            Text(stringResource(R.string.osmose_fixed))
        }
    }
}

@Composable
private fun FixmeDetails(error: FixmeError, actions: ErrorActions) {
    Header(error, error.name ?: error.element.label(), null)
    SelectionContainer { Text(error.text, style = MaterialTheme.typography.bodyLarge) }
    ElementRow(error.element, actions)
    Text(stringResource(R.string.fixme_help), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ElementRow(element: OsmElement, actions: ErrorActions) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(element.label(), Modifier.weight(1f))
        TextButton({ actions.open(element.url) }) { Text(stringResource(R.string.view)) }
        TextButton({ actions.open(element.editUrl) }) { Text(stringResource(R.string.edit)) }
    }
}
