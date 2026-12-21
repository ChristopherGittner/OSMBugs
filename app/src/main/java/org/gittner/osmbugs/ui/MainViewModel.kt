package org.gittner.osmbugs.ui

import android.content.Intent
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.gittner.osmbugs.R
import org.gittner.osmbugs.data.ErrorRepository
import org.gittner.osmbugs.data.LoginRequiredException
import org.gittner.osmbugs.data.MapStyle
import org.gittner.osmbugs.data.OsmLogin
import org.gittner.osmbugs.data.Settings
import org.gittner.osmbugs.data.SettingsStore
import org.gittner.osmbugs.data.net.AreaTooLargeException
import org.gittner.osmbugs.data.net.HttpException
import org.gittner.osmbugs.data.net.OsmoseApi
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.MapError
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseError
import org.gittner.osmbugs.model.Platform
import org.gittner.osmbugs.model.Position
import timber.log.Timber
import java.io.IOException
import kotlin.math.abs

/** A short message for the user. The platform is put in front of the text. */
data class Message(@param:StringRes val text: Int, val platform: Platform? = null, val argument: String? = null)

/** What is open on top of the map */
sealed interface Panel {
    data class Details(val error: MapError) : Panel

    /** Several errors are in the same place */
    data class Choice(val errors: List<MapError>) : Panel

    data object AddNote : Panel
}

data class MainState(
    val settings: Settings,
    val errors: Map<Platform, List<MapError>> = emptyMap(),
    /** The number of errors in the visible part of the map. Keepright also returns errors that are far away. */
    val counts: Map<Platform, Int> = emptyMap(),
    val loading: Set<Platform> = emptySet(),
    /** Platforms whose last download failed */
    val failed: Set<Platform> = emptySet(),
    /** Platforms whose errors are up to date in the visible part of the map, so that no errors means there are none */
    val upToDate: Set<Platform> = emptySet(),
    val panel: Panel? = null,
    /** A change is being sent */
    val sending: Boolean = false,
    /** The map shows a place for which no errors have been loaded yet */
    val canLoad: Boolean = false,
    val loggedIn: Boolean = false
) {
    val visibleErrors: List<MapError> = errors.filterKeys { it in settings.enabledPlatforms }.values.flatten()
}

class MainViewModel(
    private val repository: ErrorRepository,
    private val store: SettingsStore,
    private val login: OsmLogin
) : ViewModel() {
    private data class Local(
        val loading: Set<Platform> = emptySet(),
        val failed: Set<Platform> = emptySet(),
        val loadedAreas: Map<Platform, Area> = emptyMap(),
        val panel: Panel? = null,
        val sending: Boolean = false,
        val area: Area? = null,
        val loadedArea: Area? = null
    )

    private val local = MutableStateFlow(Local())

    private val messageChannel = Channel<Message>(Channel.BUFFERED)
    val messages: Flow<Message> = messageChannel.receiveAsFlow()

    val state: StateFlow<MainState> = combine(
        repository.errors, store.settings, local, login.loggedIn
    ) { errors, settings, local, loggedIn ->
        MainState(
            settings = settings,
            errors = errors,
            counts = errors.mapValues { (_, list) -> list.count { local.area?.contains(it.position) == true } },
            loading = local.loading,
            failed = local.failed,
            upToDate = local.loadedAreas.filterValues { local.area != null && !local.area.isNew(it) }.keys,
            panel = local.panel?.refresh(errors),
            sending = local.sending,
            canLoad = settings.enabledPlatforms.isNotEmpty() && local.area.isNew(local.loadedArea),
            loggedIn = loggedIn
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MainState(store.settings.value))

    private val loadJobs = mutableMapOf<Platform, Job>()

    init {
        // Offer to load again after a change that affects what is downloaded
        viewModelScope.launch {
            store.settings
                .map { it.copy(mapStyle = MapStyle.STANDARD, enabledPlatforms = emptySet(), cacheSizeMb = 0) }
                .distinctUntilChanged()
                .drop(1)
                .collect { local.update { it.copy(loadedArea = null, loadedAreas = emptyMap()) } }
        }
    }

    val initialPosition: Position get() = store.mapPosition ?: DEFAULT_POSITION
    val initialZoom: Double get() = store.mapZoom

    /** On the very first start there is no better place to begin than where the user is */
    val hasMapPosition: Boolean get() = store.mapPosition != null

    fun onMapMoved(area: Area, zoom: Double) {
        store.mapPosition = area.center
        store.mapZoom = zoom
        local.update { it.copy(area = area) }
    }

    fun load() {
        val area = local.value.area ?: return
        local.update { it.copy(loadedArea = area) }
        store.settings.value.enabledPlatforms.forEach { load(it, area) }
    }

    fun setPlatformEnabled(platform: Platform, enabled: Boolean) {
        store.setPlatformEnabled(platform, enabled)

        if (enabled) {
            local.value.area?.let { load(platform, it) }
        } else {
            loadJobs[platform]?.cancel()
        }
    }

    private fun load(platform: Platform, area: Area) {
        loadJobs[platform]?.cancel()
        loadJobs[platform] = viewModelScope.launch {
            val job = coroutineContext[Job]
            local.update {
                it.copy(
                    loading = it.loading + platform,
                    failed = it.failed - platform,
                    loadedAreas = it.loadedAreas - platform
                )
            }
            try {
                repository.reload(platform, area)
                local.update { it.copy(loadedAreas = it.loadedAreas + (platform to area)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Loading %s failed", platform)
                local.update { it.copy(loadedArea = null, failed = it.failed + platform) }
                messageChannel.send(e.toMessage(platform))
            } finally {
                // A newer job for the same platform is still loading
                if (loadJobs[platform] == job) local.update { it.copy(loading = it.loading - platform) }
            }
        }
    }

    fun select(keys: List<String>) {
        val errors = keys.mapNotNull { key -> state.value.visibleErrors.find { it.key == key } }
        local.update {
            it.copy(
                panel = when (errors.size) {
                    0 -> null
                    1 -> Panel.Details(errors[0])
                    else -> Panel.Choice(errors)
                }
            )
        }
    }

    fun startAddNote() = local.update { it.copy(panel = Panel.AddNote) }

    fun closePanel() = local.update { it.copy(panel = null) }

    fun addNote(position: Position, text: String) = send(R.string.note_added, Platform.OSM_NOTES) {
        repository.addNote(position, text)
        // Otherwise the new note would not be visible
        store.setPlatformEnabled(Platform.OSM_NOTES, true)
    }

    fun commentNote(note: OsmNote, text: String) = send(R.string.comment_added, Platform.OSM_NOTES) {
        repository.commentNote(note, text)
    }

    fun closeNote(note: OsmNote, text: String) = send(R.string.note_closed, Platform.OSM_NOTES) {
        repository.closeNote(note, text)
    }

    fun reopenNote(note: OsmNote, text: String) = send(R.string.note_reopened, Platform.OSM_NOTES) {
        repository.reopenNote(note, text)
    }

    fun updateKeepright(error: KeeprightError, comment: String, state: KeeprightError.State) =
        send(R.string.changes_saved, Platform.KEEPRIGHT) { repository.updateKeepright(error, comment, state) }

    fun resolveOsmose(error: OsmoseError, resolution: OsmoseApi.Resolution) =
        send(R.string.osmose_resolved, Platform.OSMOSE) { repository.resolveOsmose(error, resolution) }

    /** Runs a change. The panel, and with it the text of the user, stays open until the change has succeeded. */
    private fun send(@StringRes success: Int, platform: Platform, change: suspend () -> Unit) {
        if (local.value.sending) return

        local.update { it.copy(sending = true) }
        viewModelScope.launch {
            try {
                change()
                local.update { it.copy(panel = null) }
                messageChannel.send(Message(success))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Sending a change to %s failed", platform)
                messageChannel.send(e.toMessage(platform))
            } finally {
                local.update { it.copy(sending = false) }
            }
        }
    }

    fun createLoginIntent(): Intent = login.createIntent()

    fun completeLogin(data: Intent?) {
        viewModelScope.launch {
            try {
                if (login.complete(data)) messageChannel.send(Message(R.string.login_succeeded))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Login failed")
                messageChannel.send(Message(R.string.login_failed))
            }
        }
    }

    fun logout() = login.logout()

    fun showMessage(@StringRes text: Int) {
        messageChannel.trySend(Message(text))
    }

    private companion object {
        val DEFAULT_POSITION = Position(51.0, 8.0)
    }
}

/** Replaces the errors in the panel with their current version */
private fun Panel.refresh(errors: Map<Platform, List<MapError>>): Panel = when (this) {
    is Panel.Details -> errors[error.platform]?.find { it.key == error.key }?.let { Panel.Details(it) } ?: this
    is Panel.Choice, Panel.AddNote -> this
}

/** Whether the map has been moved or zoomed out far enough to make loading again worthwhile */
internal fun Area?.isNew(loaded: Area?): Boolean {
    if (this == null) return false
    if (loaded == null) return true

    val height = loaded.north - loaded.south
    val width = loaded.east - loaded.west
    return abs(center.latitude - loaded.center.latitude) > height / 4 ||
        abs(center.longitude - loaded.center.longitude) > width / 4 ||
        north - south > height * 1.3
}

internal fun Exception.toMessage(platform: Platform): Message = when (this) {
    is AreaTooLargeException -> Message(R.string.error_area_too_large, platform)
    is LoginRequiredException -> Message(R.string.error_login_required, platform)
    is HttpException -> when (code) {
        401, 403 -> Message(R.string.error_denied, platform, code.toString())
        429, 503, 504 -> Message(R.string.error_busy, platform, code.toString())
        else -> Message(R.string.error_server, platform, code.toString())
    }
    is IOException -> Message(R.string.error_connection, platform)
    else -> Message(R.string.error_unexpected, platform)
}
