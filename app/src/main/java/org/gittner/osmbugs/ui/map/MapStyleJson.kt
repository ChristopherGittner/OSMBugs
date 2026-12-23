package org.gittner.osmbugs.ui.map

import org.gittner.osmbugs.data.MapStyle
import org.json.JSONArray
import org.json.JSONObject

/** https://maplibre.org/maplibre-style-spec/ */
internal fun MapStyle.toStyleJson(): String {
    val sources = JSONObject().put("base", rasterSource(tiles, maxZoom))
    val layers = JSONArray().put(rasterLayer("base"))

    if (overlay != null) {
        sources.put("overlay", rasterSource(listOf(overlay), maxZoom))
        layers.put(rasterLayer("overlay"))
    }

    return JSONObject()
        .put("version", 8)
        .put("sources", sources)
        .put("layers", layers)
        .toString()
}

private fun rasterSource(tiles: List<String>, maxZoom: Int) = JSONObject()
    .put("type", "raster")
    .put("tiles", JSONArray(tiles))
    .put("tileSize", 256)
    .put("maxzoom", maxZoom)

private fun rasterLayer(source: String) = JSONObject()
    .put("id", source)
    .put("type", "raster")
    .put("source", source)
