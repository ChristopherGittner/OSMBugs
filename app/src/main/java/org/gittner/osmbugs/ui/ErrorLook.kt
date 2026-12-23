package org.gittner.osmbugs.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.gittner.osmbugs.R
import org.gittner.osmbugs.model.FixmeError
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.MapError
import org.gittner.osmbugs.model.OsmElement
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseError
import org.gittner.osmbugs.model.Platform
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@get:StringRes
val Platform.title
    get() = when (this) {
        Platform.OSM_NOTES -> R.string.notes
        Platform.KEEPRIGHT -> R.string.keepright
        Platform.OSMOSE -> R.string.osmose
        Platform.FIXME -> R.string.fixme
    }

@get:DrawableRes
val MapError.icon
    get() = when (this) {
        is OsmNote -> if (open) R.drawable.osm_note_open else R.drawable.osm_note_closed
        is KeeprightError -> when (state) {
            KeeprightError.State.OPEN -> type.icon
            KeeprightError.State.IGNORED -> R.drawable.keepright_zap_ignored
            KeeprightError.State.IGNORED_TEMPORARILY -> R.drawable.keepright_zap_tmp_ignored
        }
        is OsmoseError -> type?.icon ?: R.drawable.osmose_marker_b_0
        is FixmeError -> R.drawable.fixme_marker
    }

/** One line that describes the error */
@Composable
fun MapError.headline(): String = when (this) {
    is OsmNote -> comments.firstOrNull()?.text?.ifBlank { null } ?: stringResource(R.string.note_without_text)
    is KeeprightError -> title.ifBlank { stringResource(type.title) }
    is OsmoseError -> title.ifBlank { type?.let { stringResource(it.title) } ?: stringResource(R.string.osmose) }
    is FixmeError -> text
}

@Composable
fun OsmElement.label(): String = stringResource(
    when (type) {
        OsmElement.Type.NODE -> R.string.node
        OsmElement.Type.WAY -> R.string.way
        OsmElement.Type.RELATION -> R.string.relation
    }
) + " $id"

fun Instant.format(): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(this)
