package org.gittner.osmbugs.data.net

import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.Position
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** https://wiki.openstreetmap.org/wiki/API_v0.6#Map_Notes_API */
class OsmNotesApi(
    private val client: OkHttpClient,
    private val baseUrl: HttpUrl = "https://api.openstreetmap.org/api/0.6/".toHttpUrl()
) {
    suspend fun download(area: Area, showClosed: Boolean, limit: Int): List<OsmNote> {
        if (area.size > MAX_AREA) throw AreaTooLargeException()

        val url = baseUrl.newBuilder()
            .addPathSegment("notes.json")
            .addQueryParameter("bbox", area.toBbox())
            .addQueryParameter("closed", if (showClosed) CLOSED_SINCE_DAYS else "0")
            .addQueryParameter("limit", limit.toString())
            .build()

        return parseNotes(client.fetch(Request.Builder().url(url).build()))
    }

    suspend fun add(position: Position, text: String, token: String?): OsmNote {
        val body = FormBody.Builder()
            .add("lat", position.latitude.toString())
            .add("lon", position.longitude.toString())
            .add("text", text)
            .build()

        return post("notes.json", body, token)
    }

    suspend fun comment(id: Long, text: String, token: String) = action(id, "comment", text, token)

    suspend fun close(id: Long, text: String, token: String) = action(id, "close", text, token)

    suspend fun reopen(id: Long, text: String, token: String) = action(id, "reopen", text, token)

    private suspend fun action(id: Long, action: String, text: String, token: String): OsmNote =
        post("notes/$id/$action.json", FormBody.Builder().add("text", text).build(), token)

    /** The server answers every change with the updated note */
    private suspend fun post(path: String, body: FormBody, token: String?): OsmNote {
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments(path).build())
            .post(body)
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()

        return parseNote(JSONObject(client.fetch(request)))
    }

    companion object {
        /** Limit of the server in square degrees */
        private const val MAX_AREA = 25.0

        private const val CLOSED_SINCE_DAYS = "7"

        private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.ROOT)

        fun parseNotes(data: String): List<OsmNote> {
            val features = JSONObject(data).getJSONArray("features")
            return List(features.length()) { parseNote(features.getJSONObject(it)) }
        }

        fun parseNote(feature: JSONObject): OsmNote {
            val coordinates = feature.getJSONObject("geometry").getJSONArray("coordinates")
            val properties = feature.getJSONObject("properties")
            val comments = properties.getJSONArray("comments")

            return OsmNote(
                id = properties.getLong("id"),
                position = Position(coordinates.getDouble(1), coordinates.getDouble(0)),
                open = properties.getString("status") == "open",
                comments = List(comments.length()) { i ->
                    val comment = comments.getJSONObject(i)
                    OsmNote.Comment(
                        action = when (comment.optString("action")) {
                            "opened" -> OsmNote.Action.OPENED
                            "commented" -> OsmNote.Action.COMMENTED
                            "closed" -> OsmNote.Action.CLOSED
                            "reopened" -> OsmNote.Action.REOPENED
                            else -> OsmNote.Action.OTHER
                        },
                        text = comment.optString("text"),
                        date = parseDate(comment.optString("date")),
                        user = comment.optString("user").ifEmpty { null }
                    )
                }
            )
        }

        private fun parseDate(text: String): Instant? =
            runCatching { LocalDateTime.parse(text, dateFormat).toInstant(ZoneOffset.UTC) }.getOrNull()
    }
}

/** west,south,east,north as it is used by the OpenStreetMap API and Osmose */
internal fun Area.toBbox(): String = String.format(Locale.ROOT, "%.6f,%.6f,%.6f,%.6f", west, south, east, north)
