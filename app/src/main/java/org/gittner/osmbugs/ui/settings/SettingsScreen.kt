package org.gittner.osmbugs.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.gittner.osmbugs.BuildConfig
import org.gittner.osmbugs.R
import org.gittner.osmbugs.data.MapStyle
import org.gittner.osmbugs.data.Settings
import org.gittner.osmbugs.data.SettingsStore
import org.gittner.osmbugs.model.KeeprightType
import org.gittner.osmbugs.model.OsmoseType
import org.gittner.osmbugs.ui.map.clearMapCache
import org.gittner.osmbugs.ui.map.setMapCacheSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    store: SettingsStore,
    loggedIn: Boolean,
    snackbar: SnackbarHostState,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onMessage: (Int) -> Unit,
    onSelectKeeprightTypes: () -> Unit,
    onSelectOsmoseTypes: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.settings)) }, navigationIcon = { BackButton(onBack) })
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(padding)) {
            Text(
                stringResource(R.string.settings_hint),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp)
            )

            Section(R.string.map)
            ChoiceItem(R.string.map_style, settings.mapStyle, MapStyle.entries, { stringResource(it.title) }) {
                store.setMapStyle(it)
            }

            Section(R.string.notes)
            ListItem(
                supportingContent = {
                    Text(stringResource(if (loggedIn) R.string.logged_in else R.string.logged_out))
                },
                trailingContent = {
                    TextButton(if (loggedIn) onLogout else onLogin) {
                        Text(stringResource(if (loggedIn) R.string.logout else R.string.login))
                    }
                }
            ) {
                Text(stringResource(R.string.account))
            }
            SwitchItem(R.string.show_closed_notes, settings.showClosedNotes, store::setShowClosedNotes)
            LimitItem(settings.noteLimit, listOf(100, 200, 500, 1000), store::setNoteLimit)

            Section(R.string.keepright)
            LinkItem(
                R.string.error_types,
                stringResource(R.string.selected_of, settings.keeprightTypes.size, KeeprightType.entries.size),
                onSelectKeeprightTypes
            )
            SwitchItem(R.string.show_ignored, settings.keeprightShowIgnored, store::setKeeprightShowIgnored)
            SwitchItem(
                R.string.show_temporarily_ignored,
                settings.keeprightShowTemporarilyIgnored,
                store::setKeeprightShowTemporarilyIgnored
            )

            Section(R.string.osmose)
            ChoiceItem(
                R.string.osmose_level,
                settings.osmoseLevel,
                listOf(1, 2, 3),
                {
                    stringResource(
                        when (it) {
                            1 -> R.string.osmose_error_level_1
                            2 -> R.string.osmose_error_level_2
                            else -> R.string.osmose_error_level_3
                        }
                    )
                },
                store::setOsmoseLevel
            )
            LinkItem(
                R.string.error_types,
                stringResource(R.string.selected_of, settings.osmoseTypes.size, OsmoseType.entries.size),
                onSelectOsmoseTypes
            )
            LimitItem(settings.osmoseLimit, listOf(100, 200, 500), store::setOsmoseLimit)

            Section(R.string.storage)
            ChoiceItem(
                R.string.cache_size,
                settings.cacheSizeMb,
                listOf(50, 100, 200, 500, 1000),
                { stringResource(R.string.megabytes, it) }
            ) {
                store.setCacheSizeMb(it)
                setMapCacheSize(context, it)
            }
            ListItem(
                modifier = Modifier.clickable {
                    clearMapCache(context) { success ->
                        onMessage(if (success) R.string.cache_cleared else R.string.cache_not_cleared)
                    }
                }
            ) {
                Text(stringResource(R.string.clear_cache))
            }

            Section(R.string.about)
            ListItem(supportingContent = { Text(BuildConfig.VERSION_NAME) }) {
                Text(stringResource(R.string.version))
            }
        }
    }
}

@Composable
internal fun BackButton(onBack: () -> Unit) {
    IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
}

@Composable
private fun Section(@StringRes title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)
    )
}

@Composable
private fun SwitchItem(@StringRes title: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        trailingContent = { Switch(checked, onCheckedChange = null) },
        modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)
    ) {
        Text(stringResource(title))
    }
}

@Composable
private fun LinkItem(@StringRes title: Int, summary: String, onClick: () -> Unit) {
    ListItem(
        supportingContent = { Text(summary) },
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(stringResource(title))
    }
}

@Composable
private fun LimitItem(limit: Int, options: List<Int>, onChange: (Int) -> Unit) =
    ChoiceItem(R.string.limit, limit, options, { it.toString() }, onChange)

/** Shows the current value and opens a dialog to pick another one */
@Composable
private fun <T> ChoiceItem(
    @StringRes title: Int,
    value: T,
    options: List<T>,
    name: @Composable (T) -> String,
    onChange: (T) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    LinkItem(title, name(value)) { open = true }

    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(option == value, role = Role.RadioButton) {
                                open = false
                                onChange(option)
                            }
                            .padding(vertical = 12.dp)
                    ) {
                        RadioButton(selected = option == value, onClick = null)
                        Text(name(option), Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text(stringResource(R.string.cancel)) } }
    )
}
