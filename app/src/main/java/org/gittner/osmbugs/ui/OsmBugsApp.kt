package org.gittner.osmbugs.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.gittner.osmbugs.R
import org.gittner.osmbugs.data.SettingsStore
import org.gittner.osmbugs.ui.map.MapScreen
import org.gittner.osmbugs.ui.settings.KeeprightTypesScreen
import org.gittner.osmbugs.ui.settings.OsmoseTypesScreen
import org.gittner.osmbugs.ui.settings.SettingsScreen
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private enum class Screen { MAP, SETTINGS, KEEPRIGHT_TYPES, OSMOSE_TYPES }

@Composable
fun OsmBugsApp(viewModel: MainViewModel = koinViewModel(), store: SettingsStore = koinInject()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.MAP) }

    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            val text = message.argument
                ?.let { resources.getString(message.text, it) }
                ?: resources.getString(message.text)
            snackbar.showSnackbar(
                message.platform?.let { "${resources.getString(it.title)}: $text" } ?: text
            )
        }
    }

    val login = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.completeLogin(it.data)
    }
    val onLogin = {
        try {
            login.launch(viewModel.createLoginIntent())
        } catch (_: android.content.ActivityNotFoundException) {
            viewModel.showMessage(R.string.error_no_app)
        }
    }

    BackHandler(enabled = screen != Screen.MAP) {
        screen = if (screen == Screen.SETTINGS) Screen.MAP else Screen.SETTINGS
    }

    when (screen) {
        Screen.MAP -> MapScreen(
            state = state,
            viewModel = viewModel,
            snackbar = snackbar,
            onLogin = onLogin,
            onOpenSettings = { screen = Screen.SETTINGS }
        )

        Screen.SETTINGS -> SettingsScreen(
            settings = state.settings,
            store = store,
            loggedIn = state.loggedIn,
            snackbar = snackbar,
            onLogin = onLogin,
            onLogout = viewModel::logout,
            onMessage = viewModel::showMessage,
            onSelectKeeprightTypes = { screen = Screen.KEEPRIGHT_TYPES },
            onSelectOsmoseTypes = { screen = Screen.OSMOSE_TYPES },
            onBack = { screen = Screen.MAP }
        )

        Screen.KEEPRIGHT_TYPES -> KeeprightTypesScreen(state.settings, store) { screen = Screen.SETTINGS }

        Screen.OSMOSE_TYPES -> OsmoseTypesScreen(state.settings, store) { screen = Screen.SETTINGS }
    }
}
