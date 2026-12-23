package org.gittner.osmbugs.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.gittner.osmbugs.R
import org.gittner.osmbugs.data.Settings
import org.gittner.osmbugs.data.SettingsStore
import org.gittner.osmbugs.model.KeeprightType
import org.gittner.osmbugs.model.OsmoseType

@Composable
fun KeeprightTypesScreen(settings: Settings, store: SettingsStore, onBack: () -> Unit) = TypesScreen(
    title = R.string.keepright,
    types = KeeprightType.entries,
    selected = settings.keeprightTypes,
    name = { it.title },
    icon = { it.icon },
    onChange = store::setKeeprightTypes,
    onBack = onBack
)

@Composable
fun OsmoseTypesScreen(settings: Settings, store: SettingsStore, onBack: () -> Unit) = TypesScreen(
    title = R.string.osmose,
    types = OsmoseType.entries,
    selected = settings.osmoseTypes,
    name = { it.title },
    icon = { it.icon },
    onChange = store::setOsmoseTypes,
    onBack = onBack
)

/** Selects which of the error types of a platform are loaded */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TypesScreen(
    @StringRes title: Int,
    types: List<T>,
    selected: Set<T>,
    @StringRes name: (T) -> Int,
    @DrawableRes icon: (T) -> Int,
    onChange: (Set<T>) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    Row {
                        TextButton({ onChange(types.toSet()) }) { Text(stringResource(R.string.all)) }
                        TextButton({ onChange(emptySet()) }) { Text(stringResource(R.string.none)) }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            items(types) { type ->
                val checked = type in selected
                ListItem(
                    leadingContent = { Image(painterResource(icon(type)), null, Modifier.size(28.dp)) },
                    trailingContent = { Checkbox(checked, onCheckedChange = null, Modifier.padding(8.dp)) },
                    modifier = Modifier.toggleable(checked, role = Role.Checkbox) {
                        onChange(if (it) selected + type else selected - type)
                    }
                ) {
                    Text(stringResource(name(type)).replaceFirstChar { it.uppercase() })
                }
            }
        }
    }
}
