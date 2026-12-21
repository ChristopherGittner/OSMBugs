package org.gittner.osmbugs.data.net

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.OsmoseError
import org.gittner.osmbugs.model.OsmoseType
import org.gittner.osmbugs.model.Position
import org.json.JSONObject
import timber.log.Timber
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

/** https://wiki.openstreetmap.org/wiki/Osmose/api/0.3 */
class OsmoseApi(
    private val client: OkHttpClient,
    private val baseUrl: HttpUrl = "https://osmose.openstreetmap.fr/api/0.3/".toHttpUrl()
) {
    enum class Resolution(val path: String) {
        FIXED("done"),
        FALSE_POSITIVE("false")
    }

    /**
     * @param level 1 returns only the most important issues, 3 returns all of them
     * @param types The items to load, or null for all, including those this app does not know
     */
    suspend fun download(
        area: Area,
        level: Int,
        types: Set<OsmoseType>?,
        limit: Int,
        language: String
    ): List<OsmoseError> {
        if (types?.isEmpty() == true) return emptyList()

        val url = baseUrl.newBuilder()
            .addPathSegment("issues")
            .addQueryParameter("bbox", area.toBbox())
            .addQueryParameter("level", (1..level).joinToString(","))
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("full", "true")
            .addQueryParameter("langs", language)
            .apply { if (types != null) addQueryParameter("item", types.joinToString(",") { it.item.toString() }) }
            .build()

        return parse(client.fetch(Request.Builder().url(url).build()))
    }

    suspend fun resolve(error: OsmoseError, resolution: Resolution) {
        val url = baseUrl.newBuilder()
            .addPathSegment("issue")
            .addPathSegment(error.id)
            .addPathSegment(resolution.path)
            .build()

        client.fetch(Request.Builder().url(url).build())
    }

    companion object {
        private val dateFormat = DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd['T'][' ']HH:mm:ss")
            .optionalStart().appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true).optionalEnd()
            .appendPattern("[XXX][XX][X]")
            .toFormatter(Locale.ROOT)

        fun parse(data: String): List<OsmoseError> {
            val issues = JSONObject(data).getJSONArray("issues")
            return (0 until issues.length()).mapNotNull { i ->
                runCatching { parseIssue(issues.getJSONObject(i)) }
                    .onFailure { Timber.w(it, "Skipped an Osmose issue") }
                    .getOrNull()
            }
        }

        private fun parseIssue(issue: JSONObject): OsmoseError {
            val title = issue.text("title")
            val subtitle = issue.text("subtitle")
            // Some titles are templates such as "{{0.key}} should be a number". The subtitle is the finished text.
            val isTemplate = "{{" in title && subtitle.isNotBlank()

            return OsmoseError(
                id = issue.getString("id"),
                position = Position(issue.getDouble("lat"), issue.getDouble("lon")),
                item = issue.getInt("item"),
                title = if (isTemplate) subtitle else title,
                subtitle = if (isTemplate) "" else subtitle,
                elements = issue.elements(),
                date = runCatching { OffsetDateTime.parse(issue.optString("update"), dateFormat).toInstant() }
                    .getOrNull()
            )
        }

        /** Texts are either plain or an object with one entry per language, of which only one was requested */
        private fun JSONObject.text(name: String): String {
            if (isNull(name)) return ""
            val translations = optJSONObject(name) ?: return optString(name)
            return translations.keys().asSequence().firstOrNull()?.let { translations.optString(it) } ?: ""
        }

        private fun JSONObject.elements(): List<OsmElement> {
            val ids = optJSONObject("osm_ids") ?: return emptyList()
            return OsmElement.Type.entries.flatMap { type ->
                val list = ids.optJSONArray("${type.path}s") ?: return@flatMap emptyList()
                List(list.length()) { OsmElement(type, list.getLong(it)) }
            }
        }
    }
}
