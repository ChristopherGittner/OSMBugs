package org.gittner.osmbugs.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.gittner.osmbugs.data.net.AreaTooLargeException
import org.gittner.osmbugs.data.net.FixmeApi
import org.gittner.osmbugs.data.net.HttpException
import org.gittner.osmbugs.data.net.KeeprightApi
import org.gittner.osmbugs.data.net.OsmNotesApi
import org.gittner.osmbugs.data.net.OsmoseApi
import org.gittner.osmbugs.data.net.createHttpClient
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.KeeprightType
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseType
import org.gittner.osmbugs.model.Position
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/** The answers have the same structure as those of the real servers in December 2026 */
@RunWith(AndroidJUnit4::class)
class ApiTest {
    private val server = MockWebServer()
    private val client = createHttpClient()
    private val area = Area(south = 49.0, west = 8.4, north = 49.1, east = 8.5)

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse(code = code, body = body))

    private fun note(status: String, comments: String) =
        """{"type":"Feature","geometry":{"type":"Point","coordinates":[8.39,49.01]},
           "properties":{"id":42,"status":"$status","comments":[$comments]}}"""

    private val opened = """{"date":"2026-12-17 20:51:36 UTC","user":"mapper","action":"opened","text":"Shop is gone"}"""

    @Test
    fun `reads notes`() = runTest {
        val anonymous = """{"date":"2026-12-18 10:00:00 UTC","action":"closed","text":""}"""
        answer("""{"type":"FeatureCollection","features":[${note("closed", "$opened,$anonymous")},${note("open", "")}]}""")

        val notes = OsmNotesApi(client, server.url("/api/")).download(area, showClosed = true, limit = 100)

        val url = server.takeRequest().url
        assertEquals("/api/notes.json", url.encodedPath)
        assertEquals("8.400000,49.000000,8.500000,49.100000", url.queryParameter("bbox"))
        assertEquals("7", url.queryParameter("closed"))

        assertEquals(Position(49.01, 8.39), notes[0].position)
        assertFalse(notes[0].open)
        assertEquals(
            OsmNote.Comment(OsmNote.Action.OPENED, "Shop is gone", Instant.parse("2026-12-17T20:51:36Z"), "mapper"),
            notes[0].comments[0]
        )
        assertNull(notes[0].comments[1].user)
        // Moderators can hide all comments
        assertTrue(notes[1].comments.isEmpty())
    }

    @Test
    fun `sends note changes with the login`() = runTest {
        answer(note("closed", opened))

        val note = OsmNotesApi(client, server.url("/api/")).close(42, "done & gone", "secret")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/notes/42/close.json", request.url.encodedPath)
        assertEquals("Bearer secret", request.headers["Authorization"])
        assertEquals("text=done+%26+gone", request.body?.utf8())
        assertFalse(note.open)
    }

    @Test
    fun `adds anonymous notes`() = runTest {
        answer(note("open", opened))

        OsmNotesApi(client, server.url("/api/")).add(Position(49.01, 8.39), "Shop is gone", token = null)

        assertNull(server.takeRequest().headers["Authorization"])
    }

    @Test
    fun `identifies the app`() = runTest {
        answer("""{"features":[]}""")

        OsmNotesApi(client, server.url("/")).download(area, showClosed = false, limit = 1)

        assertTrue(server.takeRequest().headers["User-Agent"]!!.startsWith("OsmBugs/"))
    }

    @Test
    fun `reports server errors`() = runTest {
        answer("Not found", code = 404)

        val error = runCatching { OsmoseApi(client, server.url("/")).download(area, 1, null, 10, "en") }.exceptionOrNull()

        assertEquals(404, (error as HttpException).code)
    }

    @Test
    fun `does not ask for areas that the servers refuse`() = runTest {
        val large = Area(south = 40.0, west = 0.0, north = 50.0, east = 10.0)

        val notes = runCatching { OsmNotesApi(client, server.url("/")).download(large, false, 10) }
        val fixmes = runCatching { FixmeApi(client, server.url("/")).downloadNodesAndWays(large, 10) }

        assertTrue(notes.exceptionOrNull() is AreaTooLargeException)
        assertTrue(fixmes.exceptionOrNull() is AreaTooLargeException)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `reads Osmose issues`() = runTest {
        answer(
            """{"issues":[
              {"lat":49.01,"lon":8.40,"id":"399413fb-ecfb-c124-076e-54fcf4b3b6d7","item":"1070","subtitle":null,
               "title":{"auto":"Building intersection"},"level":3,"update":"2026-12-20 21:21:20+00:00",
               "osm_ids":{"nodes":[1],"ways":[2,3]}},
              {"id":"without a position"},
              {"lat":49.02,"lon":8.41,"id":"b","item":"99999","subtitle":{"auto":"levels should be a number"},
               "title":{"auto":"{{0.key}} should be a number"},
               "level":1,"update":"2026-12-20 21:21:20.123456+00:00","osm_ids":{}}
            ]}"""
        )

        val issues = OsmoseApi(client, server.url("/api/0.3/")).download(area, 2, null, 200, "de")

        val url = server.takeRequest().url
        assertEquals("/api/0.3/issues", url.encodedPath)
        // "Normal or higher" has to include the high ones
        assertEquals("1,2", url.queryParameter("level"))
        assertNull(url.queryParameter("item"))

        assertEquals(2, issues.size)
        assertEquals(OsmoseType._1070, issues[0].type)
        assertEquals("Building intersection", issues[0].title)
        assertEquals("", issues[0].subtitle)
        assertEquals(Instant.parse("2026-12-20T21:21:20Z"), issues[0].date)
        assertEquals(
            listOf(OsmElement.Type.NODE to 1L, OsmElement.Type.WAY to 2L, OsmElement.Type.WAY to 3L),
            issues[0].elements.map { it.type to it.id }
        )
        // Items that are newer than the app are still shown
        assertNull(issues[1].type)
        assertEquals("levels should be a number", issues[1].title)
        assertEquals("", issues[1].subtitle)
        assertEquals("2026-12-20T21:21:20.123456Z", issues[1].date.toString())
    }

    @Test
    fun `filters Osmose items`() = runTest {
        answer("""{"issues":[]}""")
        val api = OsmoseApi(client, server.url("/"))

        api.download(area, 1, setOf(OsmoseType._0, OsmoseType._1070), 200, "en")
        assertEquals("0,1070", server.takeRequest().url.queryParameter("item"))

        assertTrue(api.download(area, 1, emptySet(), 200, "en").isEmpty())
        assertEquals(1, server.requestCount)
    }

    private val keeprightHeader =
        "lat\tlon\terror_name\terror_type\tobject_type\tobject_type_EN\tobject_id\tobject_timestamp\tuser_name\t" +
            "schema\terror_id\tdescription\tcomment\tstate\ticon\ticonSize\ticonOffset\tpartner_objects"

    @Test
    fun `reads Keepright errors`() = runTest {
        answer(
            """
            $keeprightHeader
            48.2002	16.3694	Straße-Straße	201	Linie	way	1201	2023-12-29 15:39:01	x	139	1443	Text		new	i	24	1	w
            48.2002	16.3694	fehlende Tags	75	Punkt	node	1202	2023-12-29 15:39:01	x	139	1444	Text	why	ignore_t	i	24	1	
            broken line
            """.trimIndent() + "\n\n"
        )

        val errors = KeeprightApi(client, server.url("/"))
            .download(Position(48.2, 16.37), setOf(KeeprightType._70, KeeprightType._201), false, true, german = true)

        val url = server.takeRequest().url
        assertEquals("0,70,201", url.queryParameter("ch"))
        assertEquals("1", url.queryParameter("show_tmpign"))

        assertEquals(2, errors.size)
        assertEquals(KeeprightType._201, errors[0].type)
        assertEquals(OsmElement(OsmElement.Type.WAY, 1201), errors[0].element)
        assertEquals(KeeprightError.State.OPEN, errors[0].state)
        // Subtypes belong to the type that can be selected in the settings
        assertEquals(KeeprightType._70, errors[1].type)
        assertEquals(KeeprightError.State.IGNORED_TEMPORARILY, errors[1].state)
        assertEquals("why", errors[1].comment)
    }

    @Test
    fun `reads elements with a fixme`() = runTest {
        answer(
            """{"elements":[
              {"type":"node","id":1,"lat":49.01,"lon":8.4,"tags":{"fixme":"position","name":"Bakery"}},
              {"type":"way","id":2,"center":{"lat":49.02,"lon":8.41},"tags":{"FIXME":"continue"}}
            ]}"""
        )

        val errors = FixmeApi(client, server.url("/")).downloadNodesAndWays(area, 500)

        val request = server.takeRequest().body!!.utf8()
        assertTrue(request.contains("49.000000%2C8.400000%2C49.100000%2C8.500000"))
        // "out tags" would leave out the positions of nodes
        assertTrue(request.contains("node%5BFIXME%5D%3B%29%3Bout+500%3B"))
        assertFalse(request.contains("rel%5B"))
        assertEquals(listOf("position", "continue"), errors.map { it.text })
        assertEquals(listOf("Bakery", null), errors.map { it.name })
        assertEquals(Position(49.02, 8.41), errors[1].position)
    }

    @Test
    fun `reports Overpass timeouts`() {
        assertThrows(HttpException::class.java) {
            FixmeApi.parse("""{"elements":[],"remark":"runtime error: Query timed out"}""")
        }
    }

    @Test
    fun `does not hide elements without a position`() = runTest {
        val api = FixmeApi(client, server.url("/"))
        val withoutPosition = """{"elements":[{"type":"node","id":1,"tags":{"fixme":"position"}}]}"""

        answer("""{"elements":[]}""")
        assertEquals(0, api.downloadNodesAndWays(area, 500).size)

        answer(withoutPosition)
        assertTrue(runCatching { api.downloadNodesAndWays(area, 500) }.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `reads relations with a fixme`() = runTest {
        answer(
            """{"elements":[
              {"type":"relation","id":3,"center":{"lat":49.02,"lon":8.41},"tags":{"fixme":"incomplete"}},
              {"type":"relation","id":4,"tags":{"fixme":"only consists of relations"}}
            ]}"""
        )

        val errors = FixmeApi(client, server.url("/")).downloadRelations(area, 500)

        assertEquals(listOf(OsmElement.Type.RELATION to 3L), errors.map { it.elementType to it.elementId })
    }

    @Test
    fun `uses secure connections`() {
        // Android refuses anything else
        MapStyle.entries.forEach { style ->
            (style.tiles + listOfNotNull(style.overlay)).forEach { url ->
                assertTrue(url.replace(Regex("[{}]"), "").toHttpUrl().isHttps)
            }
        }
    }
}
