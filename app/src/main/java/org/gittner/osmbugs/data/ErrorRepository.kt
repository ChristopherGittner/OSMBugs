package org.gittner.osmbugs.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.gittner.osmbugs.data.db.AppDatabase
import org.gittner.osmbugs.data.net.FixmeApi
import org.gittner.osmbugs.data.net.KeeprightApi
import org.gittner.osmbugs.data.net.OsmNotesApi
import org.gittner.osmbugs.data.net.OsmoseApi
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.MapError
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseError
import org.gittner.osmbugs.model.OsmoseType
import org.gittner.osmbugs.model.Platform
import org.gittner.osmbugs.model.Position
import java.util.Locale

/** A change needs a login, but there is none */
class LoginRequiredException : Exception()

/** Downloads errors, sends changes and keeps the local copy up to date */
class ErrorRepository(
    private val notesApi: OsmNotesApi,
    private val keeprightApi: KeeprightApi,
    private val osmoseApi: OsmoseApi,
    private val fixmeApi: FixmeApi,
    private val database: AppDatabase,
    private val store: SettingsStore,
    private val token: () -> String?
) {
    val errors: Flow<Map<Platform, List<MapError>>> = combine(
        database.osmNotes().observeAll(),
        database.keepright().observeAll(),
        database.osmose().observeAll(),
        database.fixme().observeAll()
    ) { notes, keepright, osmose, fixme ->
        mapOf(
            Platform.OSM_NOTES to notes,
            Platform.KEEPRIGHT to keepright,
            Platform.OSMOSE to osmose,
            Platform.FIXME to fixme
        )
    }

    /** Replaces the errors of the platform with those in the area. If that fails, the old ones are kept. */
    suspend fun reload(platform: Platform, area: Area) {
        val settings = store.settings.value
        val locale = Locale.getDefault()

        when (platform) {
            Platform.OSM_NOTES -> database.osmNotes().replaceAll(
                notesApi.download(area, settings.showClosedNotes, settings.noteLimit)
            )

            Platform.KEEPRIGHT -> database.keepright().replaceAll(
                keeprightApi.download(
                    area.center,
                    settings.keeprightTypes,
                    settings.keeprightShowIgnored,
                    settings.keeprightShowTemporarilyIgnored,
                    german = locale.language == Locale.GERMAN.language
                )
            )

            Platform.OSMOSE -> database.osmose().replaceAll(
                osmoseApi.download(
                    area,
                    settings.osmoseLevel,
                    // Without a filter Osmose also returns items that are newer than this app
                    settings.osmoseTypes.takeIf { it.size < OsmoseType.entries.size },
                    settings.osmoseLimit,
                    locale.language
                )
            )

            Platform.FIXME -> {
                database.fixme().replaceAll(fixmeApi.downloadNodesAndWays(area, FIXME_LIMIT))
                // Added later, so that the others are visible as early as possible
                database.fixme().insert(fixmeApi.downloadRelations(area, FIXME_LIMIT))
            }
        }
    }

    /** Anonymous when not logged in */
    suspend fun addNote(position: Position, text: String): OsmNote =
        notesApi.add(position, text, token()).also { save(it) }

    suspend fun commentNote(note: OsmNote, text: String) = save(notesApi.comment(note.id, text, requireToken()))

    suspend fun closeNote(note: OsmNote, text: String) = save(notesApi.close(note.id, text, requireToken()))

    suspend fun reopenNote(note: OsmNote, text: String) = save(notesApi.reopen(note.id, text, requireToken()))

    suspend fun updateKeepright(error: KeeprightError, comment: String, state: KeeprightError.State) {
        keeprightApi.update(error, comment, state)
        database.keepright().insert(listOf(error.copy(comment = comment, state = state)))
    }

    suspend fun resolveOsmose(error: OsmoseError, resolution: OsmoseApi.Resolution) {
        osmoseApi.resolve(error, resolution)
        database.osmose().delete(error)
    }

    private suspend fun save(note: OsmNote) = database.osmNotes().insert(listOf(note))

    private fun requireToken() = token() ?: throw LoginRequiredException()

    private companion object {
        const val FIXME_LIMIT = 500
    }
}
