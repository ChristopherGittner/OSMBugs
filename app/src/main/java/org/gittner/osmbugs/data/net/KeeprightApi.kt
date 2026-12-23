package org.gittner.osmbugs.data.net

import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.KeeprightType
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.Position
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class KeeprightApi(
    private val client: OkHttpClient,
    private val baseUrl: HttpUrl = "https://keepright.at/".toHttpUrl()
) {
    /** Returns the errors that are closest to [center]. Keepright decides how many. */
    suspend fun download(
        center: Position,
        types: Set<KeeprightType>,
        showIgnored: Boolean,
        showTemporarilyIgnored: Boolean,
        german: Boolean
    ): List<KeeprightError> {
        if (types.isEmpty()) return emptyList()

        val url = baseUrl.newBuilder()
            .addPathSegment("points.php")
            .addQueryParameter("show_ign", if (showIgnored) "1" else "0")
            .addQueryParameter("show_tmpign", if (showTemporarilyIgnored) "1" else "0")
            // The website sends the leading 0 as well
            .addQueryParameter("ch", (listOf(0) + types.map { it.number }).joinToString(","))
            .addQueryParameter("lat", center.latitude.toString())
            .addQueryParameter("lon", center.longitude.toString())
            .addQueryParameter("lang", if (german) "de" else "en")
            .build()

        return parse(client.fetch(Request.Builder().url(url).build()))
    }

    suspend fun update(error: KeeprightError, comment: String, state: KeeprightError.State) {
        val url = baseUrl.newBuilder()
            .addPathSegment("comment.php")
            .addQueryParameter("st", state.apiValue)
            .addQueryParameter("co", comment)
            .addQueryParameter("schema", error.schema.toString())
            .addQueryParameter("id", error.id.toString())
            .build()

        client.fetch(Request.Builder().url(url).post(FormBody.Builder().build()).build())
    }

    companion object {
        private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

        /** Parses the tab separated list. The first line holds the column names. */
        fun parse(data: String): List<KeeprightError> =
            data.lineSequence()
                .drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    runCatching { parseLine(line) }
                        .onFailure { Timber.w(it, "Skipped a Keepright error") }
                        .getOrNull()
                }
                .toList()

        private fun parseLine(line: String): KeeprightError {
            val columns = line.split("\t")
            require(columns.size >= 14) { "Not enough columns" }

            return KeeprightError(
                schema = columns[9].toLong(),
                id = columns[10].toLong(),
                position = Position(columns[0].toDouble(), columns[1].toDouble()),
                type = requireNotNull(KeeprightType.byNumber(columns[3].toInt())) { "Unknown type ${columns[3]}" },
                element = OsmElement(
                    // Column 4 has the same in the requested language
                    requireNotNull(OsmElement.Type.byName(columns[5])) { "Unknown element ${columns[5]}" },
                    columns[6].toLong()
                ),
                title = columns[2],
                description = columns[11],
                comment = columns[12],
                state = KeeprightError.State.entries.find { it.apiValue == columns[13].trim() }
                    ?: KeeprightError.State.OPEN,
                date = parseDate(columns[7])
            )
        }

        private fun parseDate(text: String): Instant? =
            runCatching { LocalDateTime.parse(text, dateFormat).toInstant(ZoneOffset.UTC) }.getOrNull()
    }
}
