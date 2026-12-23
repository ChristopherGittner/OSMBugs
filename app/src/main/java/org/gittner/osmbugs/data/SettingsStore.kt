package org.gittner.osmbugs.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.gittner.osmbugs.model.KeeprightType
import org.gittner.osmbugs.model.OsmoseType
import org.gittner.osmbugs.model.Platform
import org.gittner.osmbugs.model.Position

data class Settings(
    val mapStyle: MapStyle,
    val enabledPlatforms: Set<Platform>,
    val showClosedNotes: Boolean,
    val noteLimit: Int,
    val keeprightTypes: Set<KeeprightType>,
    val keeprightShowIgnored: Boolean,
    val keeprightShowTemporarilyIgnored: Boolean,
    /** 1 = only the most important issues, 3 = all */
    val osmoseLevel: Int,
    val osmoseTypes: Set<OsmoseType>,
    val osmoseLimit: Int,
    val cacheSizeMb: Int
)

/** Reads and writes the settings. The keys are those of version 1, so that an update keeps what was set there. */
class SettingsStore(private val preferences: SharedPreferences) {
    private val mSettings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = mSettings.asStateFlow()

    fun setMapStyle(style: MapStyle) = change { putString(MAP_STYLE, style.id.toString()) }

    fun setPlatformEnabled(platform: Platform, enabled: Boolean) = change { putBoolean(platform.key, enabled) }

    fun setShowClosedNotes(show: Boolean) = change { putBoolean(NOTES_SHOW_CLOSED, show) }

    fun setNoteLimit(limit: Int) = change { putString(NOTES_LIMIT, limit.toString()) }

    fun setKeeprightTypes(types: Set<KeeprightType>) = change {
        KeeprightType.entries.forEach { putBoolean(it.key, it in types) }
    }

    fun setKeeprightShowIgnored(show: Boolean) = change { putBoolean(KEEPRIGHT_SHOW_IGNORED, show) }

    fun setKeeprightShowTemporarilyIgnored(show: Boolean) = change {
        putBoolean(KEEPRIGHT_SHOW_TEMPORARILY_IGNORED, show)
    }

    fun setOsmoseLevel(level: Int) = change { putString(OSMOSE_LEVEL, level.toString()) }

    fun setOsmoseTypes(types: Set<OsmoseType>) = change {
        OsmoseType.entries.forEach { putBoolean(it.key, it in types) }
    }

    fun setOsmoseLimit(limit: Int) = change { putString(OSMOSE_LIMIT, limit.toString()) }

    fun setCacheSizeMb(size: Int) = change { putString(CACHE_SIZE, size.toString()) }

    /** The serialized login. Not part of [Settings], because it must never end up in the user interface or a log. */
    var login: String?
        get() = preferences.getString(LOGIN, null)?.ifEmpty { null }
        set(value) = preferences.edit { putString(LOGIN, value) }

    /** null until the map has been moved for the first time */
    var mapPosition: Position?
        get() {
            if (!preferences.contains(MAP_LATITUDE)) return null
            return Position(preferences.getLong(MAP_LATITUDE, 0) / 1e6, preferences.getLong(MAP_LONGITUDE, 0) / 1e6)
        }
        set(value) {
            if (value == null) return
            preferences.edit {
                putLong(MAP_LATITUDE, (value.latitude * 1e6).toLong())
                putLong(MAP_LONGITUDE, (value.longitude * 1e6).toLong())
            }
        }

    var mapZoom: Double
        // Version 1 stored an Int
        get() = when (val zoom = preferences.all[MAP_ZOOM]) {
            is Int -> zoom.toDouble()
            is Float -> zoom.toDouble()
            else -> 15.0
        }
        set(value) = preferences.edit {
            remove(MAP_ZOOM)
            putFloat(MAP_ZOOM, value.toFloat())
        }

    private fun change(edit: SharedPreferences.Editor.() -> Unit) {
        preferences.edit(action = edit)
        mSettings.value = read()
    }

    private fun read() = Settings(
        mapStyle = MapStyle.byId(preferences.getString(MAP_STYLE, null)?.toIntOrNull()),
        enabledPlatforms = Platform.entries
            .filter { preferences.getBoolean(it.key, it == Platform.OSM_NOTES) }
            .toSet(),
        showClosedNotes = preferences.getBoolean(NOTES_SHOW_CLOSED, false),
        noteLimit = number(NOTES_LIMIT, 200, 1..10_000),
        keeprightTypes = KeeprightType.entries
            .filter { preferences.getBoolean(it.key, it.enabledByDefault) }
            .toSet(),
        keeprightShowIgnored = preferences.getBoolean(KEEPRIGHT_SHOW_IGNORED, false),
        keeprightShowTemporarilyIgnored = preferences.getBoolean(KEEPRIGHT_SHOW_TEMPORARILY_IGNORED, false),
        osmoseLevel = number(OSMOSE_LEVEL, 1, 1..3),
        osmoseTypes = OsmoseType.entries.filter { preferences.getBoolean(it.key, true) }.toSet(),
        osmoseLimit = number(OSMOSE_LIMIT, 200, 1..500),
        cacheSizeMb = number(CACHE_SIZE, 200, 0..10_000)
    )

    /** Numbers are stored as text. Version 1 accepted any text, so it can be empty or far too large. */
    private fun number(key: String, default: Int, range: IntRange): Int =
        preferences.getString(key, null)?.toLongOrNull()?.coerceIn(range.first.toLong(), range.last.toLong())?.toInt()
            ?: default

    private val Platform.key
        get() = when (this) {
            Platform.OSM_NOTES -> "pref_openstreetmap_notes_enabled"
            Platform.KEEPRIGHT -> "pref_keepright_enabled"
            Platform.OSMOSE -> "pref_osmose_enabled"
            Platform.FIXME -> "pref_fixme_enabled"
        }

    private val KeeprightType.key get() = "pref_keepright_enabled_$number"

    private val OsmoseType.key get() = "pref_osmose_type_enabled_$item"

    private companion object {
        const val MAP_STYLE = "pref_map_style"
        const val NOTES_SHOW_CLOSED = "pref_openstreetmap_notes_show_closed"

        // The settings screen of version 1 wrote this key, but the download read another one
        const val NOTES_LIMIT = "pref_openstreetmap_notes_bug_limit"
        const val LOGIN = "pref_openstreetmap_notes_oauth2"
        const val KEEPRIGHT_SHOW_IGNORED = "pref_keepright_enabled_show_ign"
        const val KEEPRIGHT_SHOW_TEMPORARILY_IGNORED = "pref_keepright_enabled_show_tmp_ign"
        const val OSMOSE_LEVEL = "pref_osmose_error_level"
        const val OSMOSE_LIMIT = "pref_osmose_bug_limit"
        const val CACHE_SIZE = "pref_cache_size"
        const val MAP_LATITUDE = "last_map_center_lat"
        const val MAP_LONGITUDE = "last_map_center_lon"
        const val MAP_ZOOM = "last_map_zoom"
    }
}
