package org.gittner.osmbugs.data

import android.content.Context
import androidx.core.content.edit
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.gittner.osmbugs.data.db.AppDatabase
import org.gittner.osmbugs.model.FixmeError
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.KeeprightType
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseError
import org.gittner.osmbugs.model.Platform
import org.gittner.osmbugs.model.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class StorageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("test", Context.MODE_PRIVATE)
    private val position = Position(49.123456, -8.5)

    @Test
    fun `starts with defaults`() {
        val store = SettingsStore(preferences)

        assertEquals(setOf(Platform.OSM_NOTES), store.settings.value.enabledPlatforms)
        assertEquals(MapStyle.STANDARD, store.settings.value.mapStyle)
        assertFalse(KeeprightType._20 in store.settings.value.keeprightTypes)
        assertNull(store.mapPosition)
        assertNull(store.login)
    }

    @Test
    fun `keeps the settings of version 1`() {
        preferences.edit {
            putBoolean("pref_osmose_enabled", true)
            putString("pref_osmose_error_level", "2")
            putBoolean("pref_osmose_type_enabled_1070", false)
            putBoolean("pref_keepright_enabled_90", false)
            putLong("last_map_center_lat", 48_200_000)
            putLong("last_map_center_lon", 16_370_000)
            putInt("last_map_zoom", 17)
        }

        val store = SettingsStore(preferences)
        val settings = store.settings.value

        assertEquals(setOf(Platform.OSM_NOTES, Platform.OSMOSE), settings.enabledPlatforms)
        assertEquals(2, settings.osmoseLevel)
        assertFalse(settings.osmoseTypes.any { it.item == 1070 })
        assertFalse(KeeprightType._90 in settings.keeprightTypes)
        assertEquals(Position(48.2, 16.37), store.mapPosition)
        assertEquals(17.0, store.mapZoom, 0.0)

        store.mapZoom = 12.5
        assertEquals(12.5, store.mapZoom, 0.0)
    }

    @Test
    fun `survives values that crashed version 1`() {
        preferences.edit {
            putString("pref_openstreetmap_notes_bug_limit", "")
            putString("pref_osmose_bug_limit", "99999999999999999999")
            putString("pref_cache_size", "9999999999")
            // Belonged to a map that is gone
            putString("pref_map_style", "2")
        }

        val settings = SettingsStore(preferences).settings.value

        assertEquals(200, settings.noteLimit)
        assertEquals(200, settings.osmoseLimit)
        assertEquals(10_000, settings.cacheSizeMb)
        assertEquals(MapStyle.STANDARD, settings.mapStyle)
    }

    @Test
    fun `stores all kinds of errors`() = runTest {
        val date = Instant.ofEpochSecond(1_700_000_000)
        val note = OsmNote(
            1, position, true,
            listOf(
                OsmNote.Comment(OsmNote.Action.OPENED, "a \"quoted\" text", date, "user"),
                OsmNote.Comment(OsmNote.Action.COMMENTED, "", null, null)
            )
        )
        val elements = listOf(OsmElement(OsmElement.Type.NODE, 1), OsmElement(OsmElement.Type.RELATION, 2))
        val keepright = KeeprightError(
            139, 2, position, KeeprightType._201, elements[0], "title", "text", "", KeeprightError.State.IGNORED, date
        )
        val osmose = OsmoseError("uuid", position, 1070, "title", "", elements, null)
        val fixme = FixmeError(OsmElement.Type.WAY, 3, position, "text", null)

        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            database.osmNotes().replaceAll(listOf(note))
            database.keepright().replaceAll(listOf(keepright))
            // Servers sometimes return the same error twice
            database.osmose().replaceAll(listOf(osmose, osmose.copy(elements = emptyList()), osmose))
            database.fixme().replaceAll(listOf(fixme))

            assertEquals(listOf(note), database.osmNotes().observeAll().first())
            assertEquals(listOf(keepright), database.keepright().observeAll().first())
            assertEquals(listOf(osmose), database.osmose().observeAll().first())
            assertEquals(listOf(fixme), database.fixme().observeAll().first())

            database.osmose().delete(osmose)
            assertEquals(emptyList<OsmoseError>(), database.osmose().observeAll().first())
        } finally {
            database.close()
        }
    }
}
