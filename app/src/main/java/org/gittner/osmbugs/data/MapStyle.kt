package org.gittner.osmbugs.data

import androidx.annotation.StringRes
import org.gittner.osmbugs.R

/**
 * The available background maps
 * @param id Stored in the settings. Do not change or reuse. 2, 4 and 5 belonged to maps that have been removed.
 * @param overlay Drawn on top of the standard map, for sources that only consist of an additional layer
 */
enum class MapStyle(
    val id: Int,
    @param:StringRes val title: Int,
    val tiles: List<String>,
    val maxZoom: Int,
    val attribution: String,
    val overlay: String? = null
) {
    STANDARD(1, R.string.map_style_standard, OSM_TILES, 19, OSM_ATTRIBUTION),
    TOPO(
        7,
        R.string.map_style_topo,
        listOf("a", "b", "c").map { "https://$it.tile.opentopomap.org/{z}/{x}/{y}.png" },
        17,
        "$OSM_ATTRIBUTION, SRTM | © <a href=\"https://opentopomap.org\">OpenTopoMap</a> (CC-BY-SA)"
    ),
    CYCLOSM(
        8,
        R.string.map_style_cyclosm,
        listOf("a", "b", "c").map { "https://$it.tile-cyclosm.openstreetmap.fr/cyclosm/{z}/{x}/{y}.png" },
        20,
        "$OSM_ATTRIBUTION | <a href=\"https://www.cyclosm.org\">CyclOSM</a>, <a href=\"https://www.openstreetmap.fr\">OpenStreetMap France</a>"
    ),
    HUMANITARIAN(
        9,
        R.string.map_style_humanitarian,
        listOf("a", "b", "c").map { "https://$it.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png" },
        20,
        "$OSM_ATTRIBUTION | <a href=\"https://www.hotosm.org\">HOT</a>, <a href=\"https://www.openstreetmap.fr\">OpenStreetMap France</a>"
    ),
    SEA(
        6,
        R.string.map_style_sea,
        OSM_TILES,
        19,
        "$OSM_ATTRIBUTION | © <a href=\"https://www.openseamap.org\">OpenSeaMap</a>",
        overlay = "https://tiles.openseamap.org/seamark/{z}/{x}/{y}.png"
    );

    companion object {
        fun byId(id: Int?): MapStyle = entries.find { it.id == id } ?: STANDARD
    }
}

private const val OSM_ATTRIBUTION = "© <a href=\"https://www.openstreetmap.org/copyright\">OpenStreetMap</a>"

private val OSM_TILES = listOf("https://tile.openstreetmap.org/{z}/{x}/{y}.png")
