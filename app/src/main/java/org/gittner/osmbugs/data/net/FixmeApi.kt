package org.gittner.osmbugs.data.net

import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.FixmeError
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.Position
import org.json.JSONObject
import java.util.Locale

/** Finds elements with a fixme tag. OpenStreetMap itself cannot be searched by tag, but the Overpass API can. */
class FixmeApi(
    private val client: OkHttpClient,
    private val url: HttpUrl = "https://overpass-api.de/api/interpreter".toHttpUrl()
) {
    suspend fun download(area: Area, limit: Int): List<FixmeError> {
        if (area.size > MAX_AREA) throw AreaTooLargeException()

        val body = FormBody.Builder().add("data", query(area, limit)).build()

        return parse(client.fetch(Request.Builder().url(url).post(body).build()))
    }

    companion object {
        /** About 50 x 80 km. Overpass is a shared service, so larger searches are not sent at all. */
        private const val MAX_AREA = 0.5

        internal fun query(area: Area, limit: Int): String {
            val bbox = String.format(
                Locale.ROOT, "%.6f,%.6f,%.6f,%.6f", area.south, area.west, area.north, area.east
            )
            // Not "out tags", because that leaves out the positions of nodes
            return "[out:json][timeout:25][bbox:$bbox];(nwr[fixme];nwr[FIXME];);out center $limit;"
        }

        fun parse(data: String): List<FixmeError> {
            val json = JSONObject(data)
            val elements = json.getJSONArray("elements")

            // Overpass reports timeouts in an otherwise successful answer
            val remark = json.optString("remark")
            if (elements.length() == 0 && remark.isNotEmpty()) throw HttpException(200, remark)

            val errors = (0 until elements.length()).mapNotNull { parseElement(elements.getJSONObject(it)) }
            // An empty map would look as if there was nothing to fix
            check(errors.isNotEmpty() || elements.length() == 0) { "None of the elements could be read" }
            return errors
        }

        private fun parseElement(element: JSONObject): FixmeError? {
            val type = OsmElement.Type.byName(element.getString("type")) ?: return null
            // Nodes have a position. Ways and relations have a center.
            val position = element.optJSONObject("center") ?: element
            if (!position.has("lat")) return null
            val tags = element.optJSONObject("tags") ?: return null

            return FixmeError(
                elementType = type,
                elementId = element.getLong("id"),
                position = Position(position.getDouble("lat"), position.getDouble("lon")),
                text = tags.optString("fixme").ifEmpty { tags.optString("FIXME") },
                name = tags.optString("name").ifEmpty { null }
            )
        }
    }
}
