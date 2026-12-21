package org.gittner.osmbugs.data.db

import androidx.room.TypeConverter
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.Position
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** Room stores enums by itself. This handles the remaining types. */
class Converters {
    @TypeConverter
    fun toPosition(data: String): Position = data.split("|").let { Position(it[0].toDouble(), it[1].toDouble()) }

    @TypeConverter
    fun fromPosition(position: Position): String = "${position.latitude}|${position.longitude}"

    @TypeConverter
    fun toInstant(data: Long?): Instant? = data?.let(Instant::ofEpochSecond)

    @TypeConverter
    fun fromInstant(instant: Instant?): Long? = instant?.epochSecond

    @TypeConverter
    fun toElement(data: String): OsmElement =
        data.split("/").let { OsmElement(OsmElement.Type.valueOf(it[0]), it[1].toLong()) }

    @TypeConverter
    fun fromElement(element: OsmElement): String = "${element.type.name}/${element.id}"

    @TypeConverter
    fun toElements(data: String): List<OsmElement> = data.split(",").filter { it.isNotEmpty() }.map(::toElement)

    @TypeConverter
    fun fromElements(elements: List<OsmElement>): String = elements.joinToString(",", transform = ::fromElement)

    @TypeConverter
    fun toComments(data: String): List<OsmNote.Comment> {
        val json = JSONArray(data)
        return List(json.length()) { i ->
            val comment = json.getJSONObject(i)
            OsmNote.Comment(
                action = OsmNote.Action.valueOf(comment.getString("action")),
                text = comment.getString("text"),
                date = if (comment.has("date")) Instant.ofEpochSecond(comment.getLong("date")) else null,
                user = if (comment.has("user")) comment.getString("user") else null
            )
        }
    }

    @TypeConverter
    fun fromComments(comments: List<OsmNote.Comment>): String =
        JSONArray(comments.map {
            // put() leaves out keys whose value is null
            JSONObject()
                .put("action", it.action.name)
                .put("text", it.text)
                .put("date", it.date?.epochSecond)
                .put("user", it.user)
        }).toString()
}
