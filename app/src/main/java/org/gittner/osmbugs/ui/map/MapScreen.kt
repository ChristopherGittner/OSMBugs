package org.gittner.osmbugs.ui.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedFilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import okhttp3.OkHttpClient
import org.gittner.osmbugs.R
import org.gittner.osmbugs.data.MapStyle
import org.gittner.osmbugs.model.Platform
import org.gittner.osmbugs.ui.MainState
import org.gittner.osmbugs.ui.MainViewModel
import org.gittner.osmbugs.ui.Panel
import org.gittner.osmbugs.ui.details.AddNotePanel
import org.gittner.osmbugs.ui.details.ErrorSheet
import org.gittner.osmbugs.ui.title
import org.koin.compose.koinInject

private val locationPermissions =
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

private fun Context.mayUseLocation() = locationPermissions.any {
    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun MapScreen(
    state: MainState,
    viewModel: MainViewModel,
    snackbar: SnackbarHostState,
    onLogin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val mapState = remember { ErrorMapState() }
    val client: OkHttpClient = koinInject()
    val initialPosition = remember { viewModel.initialPosition }
    val initialZoom = remember { viewModel.initialZoom }
    val firstStart = remember { !viewModel.hasMapPosition }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.any { granted -> granted }) {
            mapState.showLocation(context, follow = true)
        } else {
            viewModel.showMessage(R.string.location_denied)
        }
    }

    // Changing the map style removes everything from the map, including the location
    LaunchedEffect(mapState.style) {
        if (mapState.style != null && context.mayUseLocation()) {
            mapState.showLocation(context, follow = firstStart || mapState.following)
        }
    }

    LaunchedEffect(Unit) { setMapCacheSize(context, state.settings.cacheSizeMb) }

    val selected = (state.panel as? Panel.Details)?.error
    LaunchedEffect(selected?.key) {
        if (selected != null) {
            mapState.stopFollowing()
            mapState.moveAbovePanel(selected.position)
        }
    }

    MapScreenContent(
        state = state,
        following = mapState.following,
        snackbar = snackbar,
        map = { modifier ->
            ErrorMap(
                state = mapState,
                client = client,
                mapStyle = state.settings.mapStyle,
                errors = state.visibleErrors,
                selected = selected,
                initialPosition = initialPosition,
                initialZoom = initialZoom,
                onMoved = viewModel::onMapMoved,
                onClick = { if (state.panel != Panel.AddNote) viewModel.select(it) },
                onLongClick = {
                    mapState.stopFollowing()
                    mapState.moveTo(it)
                    viewModel.startAddNote()
                },
                modifier = modifier
            )
        },
        onPlatformEnabled = viewModel::setPlatformEnabled,
        onLoad = viewModel::load,
        onFollow = {
            when {
                mapState.following -> mapState.stopFollowing()
                context.mayUseLocation() -> mapState.showLocation(context, follow = true)
                else -> permission.launch(locationPermissions)
            }
        },
        onAddNote = {
            mapState.stopFollowing()
            viewModel.startAddNote()
        },
        onSendNote = { text -> mapState.center?.let { viewModel.addNote(it, text) } },
        onClosePanel = viewModel::closePanel,
        onLogin = onLogin,
        onOpenSettings = onOpenSettings
    )

    ErrorSheet(state, viewModel, onLogin)
}

/** The screen without the map itself, which needs a graphics driver and is therefore passed in */
@Composable
fun MapScreenContent(
    state: MainState,
    following: Boolean,
    snackbar: SnackbarHostState,
    map: @Composable (Modifier) -> Unit,
    onPlatformEnabled: (Platform, Boolean) -> Unit,
    onLoad: () -> Unit,
    onFollow: () -> Unit,
    onAddNote: () -> Unit,
    onSendNote: (String) -> Unit,
    onClosePanel: () -> Unit,
    onLogin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val addingNote = state.panel == Panel.AddNote
    BackHandler(enabled = addingNote, onBack = onClosePanel)

    Box(Modifier.fillMaxSize()) {
        map(Modifier.fillMaxSize())

        if (addingNote) {
            // The tip of the marker is at the center of the map
            Icon(
                painterResource(R.drawable.ic_place),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center).padding(bottom = 44.dp).size(48.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                PlatformChips(state, onPlatformEnabled, Modifier.weight(1f))
                FilledTonalIconButton(onOpenSettings, Modifier.padding(horizontal = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
                }
            }

            AnimatedVisibility(visible = !addingNote && (state.canLoad || state.loading.isNotEmpty())) {
                LoadButton(loading = state.loading.isNotEmpty(), onLoad)
            }
            AnimatedVisibility(visible = !addingNote && state.settings.enabledPlatforms.isEmpty()) {
                Hint(stringResource(R.string.hint_no_platform))
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                )
        ) {
            if (!addingNote) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.align(Alignment.End).padding(16.dp)
                ) {
                    SmallFloatingActionButton(onFollow) {
                        Icon(
                            painterResource(if (following) R.drawable.ic_my_location else R.drawable.ic_location),
                            stringResource(R.string.my_location)
                        )
                    }
                    FloatingActionButton(onAddNote) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_note))
                    }
                }
            }
            SnackbarHost(snackbar)
            Attribution(state.settings.mapStyle, Modifier.align(Alignment.Start))
            if (addingNote) {
                AddNotePanel(
                    loggedIn = state.loggedIn,
                    sending = state.sending,
                    onSend = onSendNote,
                    onCancel = onClosePanel,
                    onLogin = onLogin
                )
            }
        }
    }
}

@Composable
private fun PlatformChips(state: MainState, onEnabled: (Platform, Boolean) -> Unit, modifier: Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp)
    ) {
        Platform.entries.forEach { platform ->
            val enabled = platform in state.settings.enabledPlatforms
            val count = state.counts[platform] ?: 0
            val name = stringResource(platform.title)

            ElevatedFilterChip(
                selected = enabled,
                onClick = { onEnabled(platform, !enabled) },
                label = {
                    // "0" tells that the search has worked and found nothing
                    Text(if (enabled && (count > 0 || platform in state.upToDate)) "$name $count" else name)
                },
                leadingIcon = when {
                    platform in state.loading -> {
                        { CircularProgressIndicator(Modifier.size(FilterChipDefaults.IconSize), strokeWidth = 2.dp) }
                    }
                    enabled && platform in state.failed -> {
                        {
                            Icon(
                                painterResource(R.drawable.ic_warning),
                                stringResource(R.string.loading_failed),
                                Modifier.size(FilterChipDefaults.IconSize),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    enabled -> {
                        {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                Modifier.size(FilterChipDefaults.IconSize)
                            )
                        }
                    }
                    else -> null
                }
            )
        }
    }
}

@Composable
private fun LoadButton(loading: Boolean, onLoad: () -> Unit) {
    Button(
        onLoad,
        enabled = !loading,
        elevation = ButtonDefaults.elevatedButtonElevation(),
        colors = ButtonDefaults.buttonColors(
            // The default is transparent and hard to read on a map
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Text(stringResource(if (loading) R.string.loading else R.string.load_here))
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium)
            .padding(12.dp)
    )
}

@Composable
private fun Attribution(style: MapStyle, modifier: Modifier) {
    Text(
        remember(style) { AnnotatedString.fromHtml(style.attribution) },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = .75f))
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}
