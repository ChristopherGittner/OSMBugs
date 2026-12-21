package org.gittner.osmbugs.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

data class Position(val latitude: Double, val longitude: Double)

/** The part of the map for which errors are requested */
data class Area(val south: Double, val west: Double, val north: Double, val east: Double) {
    val center get() = Position((south + north) / 2, (west + east) / 2)

    /** Size in square degrees */
    val size get() = (north - south) * (east - west)

    operator fun contains(position: Position) =
        position.latitude in south..north && position.longitude in west..east
}

enum class Platform {
    OSM_NOTES,
    KEEPRIGHT,
    OSMOSE,
    FIXME
}

data class OsmElement(val type: Type, val id: Long) {
    enum class Type(val path: String) {
        NODE("node"),
        WAY("way"),
        RELATION("relation");

        companion object {
            fun byName(name: String): Type? = entries.find { it.path == name }
        }
    }

    val url get() = "https://www.openstreetmap.org/${type.path}/$id"

    /** Opens the element in the web editor */
    val editUrl get() = "https://www.openstreetmap.org/edit?${type.path}=$id"
}

/** Anything that can be shown as a marker on the map */
sealed interface MapError {
    val platform: Platform
    val position: Position

    /** Identifies the error across all platforms */
    val key: String
}

@Entity
data class OsmNote(
    @PrimaryKey val id: Long,
    override val position: Position,
    val open: Boolean,
    /** The first entry is the text the note was created with */
    val comments: List<Comment>
) : MapError {
    override val platform get() = Platform.OSM_NOTES
    override val key get() = "note-$id"

    data class Comment(
        val action: Action,
        val text: String,
        val date: Instant?,
        /** null for anonymous comments */
        val user: String?
    )

    enum class Action { OPENED, COMMENTED, CLOSED, REOPENED, OTHER }
}

@Entity(primaryKeys = ["schema", "id"])
data class KeeprightError(
    val schema: Long,
    val id: Long,
    override val position: Position,
    val type: KeeprightType,
    val element: OsmElement,
    val title: String,
    /** Can contain HTML */
    val description: String,
    val comment: String,
    val state: State,
    val date: Instant?
) : MapError {
    override val platform get() = Platform.KEEPRIGHT
    override val key get() = "keepright-$schema-$id"

    enum class State(val apiValue: String) {
        OPEN(""),
        IGNORED("ignore"),
        IGNORED_TEMPORARILY("ignore_t")
    }
}

@Entity
data class OsmoseError(
    @PrimaryKey val id: String,
    override val position: Position,
    val item: Int,
    val title: String,
    val subtitle: String,
    val elements: List<OsmElement>,
    val date: Instant?
) : MapError {
    override val platform get() = Platform.OSMOSE
    override val key get() = "osmose-$id"

    val type get() = OsmoseType.byItem(item)
}

/** An OpenStreetMap element that has a fixme tag */
@Entity(primaryKeys = ["elementType", "elementId"])
data class FixmeError(
    val elementType: OsmElement.Type,
    val elementId: Long,
    override val position: Position,
    val text: String,
    val name: String?
) : MapError {
    override val platform get() = Platform.FIXME
    override val key get() = "fixme-${elementType.path}-$elementId"

    val element get() = OsmElement(elementType, elementId)
}
