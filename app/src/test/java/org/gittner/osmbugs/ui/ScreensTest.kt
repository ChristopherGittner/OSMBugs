package org.gittner.osmbugs.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.gittner.osmbugs.data.SettingsStore
import org.gittner.osmbugs.data.net.AreaTooLargeException
import org.gittner.osmbugs.data.net.HttpException
import org.gittner.osmbugs.data.net.OsmoseApi
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.MapError
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseError
import org.gittner.osmbugs.model.Platform
import org.gittner.osmbugs.model.Position
import org.gittner.osmbugs.ui.details.ErrorActions
import org.gittner.osmbugs.ui.details.ErrorDetails
import org.gittner.osmbugs.ui.map.MapScreenContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp-xhdpi")
class ScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings =
        SettingsStore(context.getSharedPreferences("test", Context.MODE_PRIVATE)).settings.value
    private val position = Position(49.0, 8.4)
    private val calls = mutableListOf<String>()

    private fun showMap(state: MainState) = compose.setContent {
        MapScreenContent(
            state = state,
            following = false,
            snackbar = SnackbarHostState(),
            map = { Box(it) },
            onPlatformEnabled = { platform, enabled -> calls += "$platform $enabled" },
            onLoad = { calls += "load" },
            onFollow = {},
            onAddNote = { calls += "add" },
            onSendNote = { calls += "send $it" },
            onClosePanel = {},
            onLogin = {},
            onOpenSettings = { calls += "settings" }
        )
    }

    private fun showDetails(error: MapError, loggedIn: Boolean) = compose.setContent {
        ErrorDetails(error, loggedIn, sending = false, actions = object : ErrorActions {
            override fun commentNote(note: OsmNote, text: String) = run { calls += "comment $text" }
            override fun closeNote(note: OsmNote, text: String) = run { calls += "close $text" }
            override fun reopenNote(note: OsmNote, text: String) = run { calls += "reopen $text" }
            override fun updateKeepright(error: KeeprightError, comment: String, state: KeeprightError.State) = Unit
            override fun resolveOsmose(error: OsmoseError, resolution: OsmoseApi.Resolution) =
                run { calls += "resolve $resolution" }
            override fun login() = run { calls += "login" }
            override fun open(uri: String) = run { calls += uri }
        })
    }

    private fun note(open: Boolean) =
        OsmNote(1, position, open, listOf(OsmNote.Comment(OsmNote.Action.OPENED, "Shop is gone", null, null)))

    @Test
    fun `layers are visible and can be switched on the map`() {
        showMap(MainState(settings, counts = mapOf(Platform.OSM_NOTES to 1), canLoad = true))

        compose.onNodeWithText("Notes 1").assertIsSelected()
        compose.onNodeWithText("Osmose").performClick()
        compose.onNodeWithText("Load errors here").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()

        assertEquals(listOf("OSMOSE true", "load", "settings"), calls)
    }

    @Test
    fun `explains why there is nothing to see`() {
        showMap(MainState(settings.copy(enabledPlatforms = emptySet())))

        compose.onNodeWithText("Switch on at least one layer above to see errors.").assertExists()
    }

    @Test
    fun `tells whether nothing was found or loading failed`() {
        showMap(
            MainState(
                settings.copy(enabledPlatforms = setOf(Platform.OSMOSE, Platform.FIXME)),
                failed = setOf(Platform.OSMOSE),
                upToDate = setOf(Platform.FIXME)
            )
        )

        compose.onNodeWithText("Fixme 0").assertExists()
        compose.onNodeWithText("Osmose").assertExists()
        compose.onNodeWithContentDescription("Loading failed", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `a note needs a text`() {
        showMap(MainState(settings, panel = Panel.AddNote))

        compose.onNodeWithText("Send").assertIsNotEnabled()
        compose.onNodeWithText("What is wrong or missing here?").performTextInput(" Shop is gone ")
        compose.onNodeWithText("Send").assertIsEnabled().performClick()

        assertEquals(listOf("send Shop is gone"), calls)
    }

    @Test
    fun `changing a note needs a login`() {
        showDetails(note(true), loggedIn = false)

        compose.onNodeWithText("Close note").assertDoesNotExist()
        compose.onNodeWithText("Log in").performScrollTo().performClick()

        assertEquals(listOf("login"), calls)
    }

    @Test
    fun `an open note can be closed`() {
        showDetails(note(true), loggedIn = true)

        compose.onNodeWithText("Reopen note").assertDoesNotExist()
        compose.onNodeWithText("Close note").performScrollTo().performClick()

        assertEquals(listOf("close "), calls)
    }

    @Test
    fun `an Osmose issue can be resolved`() {
        val element = OsmElement(OsmElement.Type.WAY, 5)
        showDetails(OsmoseError("a", position, 99999, "Title", "", listOf(element), null), loggedIn = false)

        compose.onNodeWithText("Edit").performScrollTo().performClick()
        compose.onNodeWithText("Not an error").performScrollTo().performClick()

        assertEquals(listOf("https://www.openstreetmap.org/edit?way=5", "resolve FALSE_POSITIVE"), calls)
    }

    @Test
    fun `knows which errors are visible`() {
        val area = Area(south = 48.9, west = 8.3, north = 49.1, east = 8.5)

        assertTrue(position in area)
        assertFalse(Position(49.3, 8.4) in area)
        assertFalse(Position(49.0, 8.6) in area)
    }

    @Test
    fun `offers to load after the map was moved`() {
        val loaded = Area(south = 49.0, west = 8.0, north = 49.1, east = 8.1)

        assertTrue(loaded.isNew(null))
        assertFalse(loaded.isNew(loaded))
        assertFalse(Area(49.01, 8.01, 49.11, 8.11).isNew(loaded))
        assertTrue(Area(49.05, 8.0, 49.15, 8.1).isNew(loaded))
        // Zoomed in, then out
        assertFalse(Area(49.04, 8.04, 49.06, 8.06).isNew(loaded))
        assertTrue(Area(48.9, 7.9, 49.2, 8.2).isNew(loaded))
    }

    @Test
    fun `explains errors`() {
        fun text(error: Exception) = error.toMessage(Platform.OSMOSE).let { context.getString(it.text, it.argument) }

        assertEquals("no connection to the server.", text(IOException()))
        assertEquals("the server is busy (504). Try again later.", text(HttpException(504, "")))
        assertEquals("the visible area is too large. Zoom in and try again.", text(AreaTooLargeException()))
    }
}
