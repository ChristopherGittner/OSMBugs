package org.gittner.osmbugs.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import androidx.annotation.DrawableRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import okhttp3.OkHttpClient
import org.gittner.osmbugs.data.MapStyle
import org.gittner.osmbugs.model.Area
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.MapError
import org.gittner.osmbugs.model.Position
import org.gittner.osmbugs.ui.icon
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.OnCameraTrackingChangedListener
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import kotlin.math.hypot

private const val ERRORS = "errors"
private const val CLUSTERS = "clusters"
private const val SELECTION = "selection"

private const val KEY = "key"
private const val ICON = "icon"
private const val ANCHOR = "anchor"

private const val CLUSTER_IMAGE = "cluster-"

/**
 * The labels of the clusters by the number of errors from which on they are used. The labels are images, because the
 * map would have to download a font to write them itself. Therefore there cannot be one for every number.
 */
private val clusterLabels: Map<Int, String> =
    (2..9).associateWith { "$it" } + listOf(10, 20, 50, 100, 200, 500).associateWith { "$it+" }

/** Lets the screen control the map */
@Stable
class ErrorMapState {
    internal var map: MapLibreMap? = null
    internal var style by mutableStateOf<Style?>(null)

    /** The map is moved along with the user */
    var following by mutableStateOf(false)
        internal set

    val center: Position? get() = map?.cameraPosition?.target?.let { Position(it.latitude, it.longitude) }

    fun moveTo(position: Position) {
        map?.animateCamera(CameraUpdateFactory.newLatLng(position.toLatLng()))
    }

    /** Moves the position into the upper half, so that a panel at the bottom does not cover it */
    fun moveAbovePanel(position: Position) {
        val map = map ?: return
        val point = map.projection.toScreenLocation(position.toLatLng())
        val target = map.projection.fromScreenLocation(PointF(point.x, point.y + map.height / 4f))
        map.animateCamera(CameraUpdateFactory.newLatLng(target))
    }

    /** Shows the location of the user. Must only be called with the permission to do so. */
    @SuppressLint("MissingPermission")
    fun showLocation(context: Context, follow: Boolean) {
        val component = map?.locationComponent ?: return
        val style = style?.takeIf { it.isFullyLoaded } ?: return

        component.activateLocationComponent(LocationComponentActivationOptions.builder(context, style).build())
        component.isLocationComponentEnabled = true
        component.renderMode = RenderMode.NORMAL
        if (follow) {
            component.setCameraMode(CameraMode.TRACKING, 750L, maxOf(map!!.cameraPosition.zoom, 15.0), null, null, null)
            following = true
        }
    }

    fun stopFollowing() {
        map?.locationComponent?.takeIf { it.isLocationComponentActivated }?.cameraMode = CameraMode.NONE
        following = false
    }
}

@Composable
fun ErrorMap(
    state: ErrorMapState,
    client: OkHttpClient,
    mapStyle: MapStyle,
    errors: List<MapError>,
    selected: MapError?,
    initialPosition: Position,
    initialZoom: Double,
    onMoved: (Area, Double) -> Unit,
    /** The keys of the errors at the place that was touched, which can be none */
    onClick: (List<String>) -> Unit,
    onLongClick: (Position) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnMoved by rememberUpdatedState(onMoved)
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val clusterColor = MaterialTheme.colorScheme.primary.toArgb()
    val clusterTextColor = MaterialTheme.colorScheme.onPrimary.toArgb()

    val mapView = remember {
        MapLibre.getInstance(context)
        // Lets the map identify the app to the tile servers in the same way as all other requests
        HttpRequestUtil.setOkHttpClient(client)

        val options = MapLibreMapOptions.createFromAttributes(context)
            .camera(CameraPosition.Builder().target(initialPosition.toLatLng()).zoom(initialZoom).build())
            // The screen shows the attribution as text
            .attributionEnabled(false)
            .logoEnabled(false)
            .compassEnabled(false)
            .tiltGesturesEnabled(false)
            .rotateGesturesEnabled(false)
        MapView(context, options).also { view ->
            view.onCreate(null)
            view.getMapAsync { map ->
                state.map = map

                fun notifyMoved() {
                    val bounds = map.projection.visibleRegion.latLngBounds
                    currentOnMoved(
                        Area(bounds.latitudeSouth, bounds.longitudeWest, bounds.latitudeNorth, bounds.longitudeEast),
                        map.cameraPosition.zoom
                    )
                }

                map.addOnCameraIdleListener { notifyMoved() }
                map.addOnMapLongClickListener {
                    currentOnLongClick(Position(it.latitude, it.longitude))
                    true
                }
                map.addOnMapClickListener { position ->
                    val clicked = map.findErrors(context, position)
                    if (clicked != null) currentOnClick(clicked)
                    true
                }
                map.locationComponent.addOnCameraTrackingChangedListener(object : OnCameraTrackingChangedListener {
                    override fun onCameraTrackingDismissed() {
                        state.following = false
                    }

                    override fun onCameraTrackingChanged(currentMode: Int) = Unit
                })
                view.post { notifyMoved() }
            }
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        // The observer is told about every state that was reached before it was added
        lifecycle.addObserver(observer)

        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            state.map = null
            state.style = null
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView, mapStyle) {
        state.style = null
        mapView.getMapAsync { map ->
            map.setMaxZoomPreference(mapStyle.maxZoom + 2.0)
            map.setStyle(Style.Builder().fromJson(mapStyle.toStyleJson())) { style ->
                style.addErrorLayers(context, clusterColor, clusterTextColor)
                state.style = style
            }
        }
    }

    LaunchedEffect(state.style, errors) {
        val style = state.style ?: return@LaunchedEffect
        // The images have to be there before the markers that use them
        errors.map { it.icon }.distinct().forEach { style.addMarkerImage(context, it) }
        style.getSourceAs<GeoJsonSource>(ERRORS)
            ?.setGeoJson(FeatureCollection.fromFeatures(errors.sortedWith(drawingOrder).map { it.toFeature() }))
    }

    LaunchedEffect(state.style, selected) {
        val feature = listOfNotNull(selected?.let { Feature.fromGeometry(it.position.toPoint()) })
        state.style?.getSourceAs<GeoJsonSource>(SELECTION)?.setGeoJson(FeatureCollection.fromFeatures(feature))
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun Style.addErrorLayers(context: Context, color: Int, textColor: Int) {
    clusterLabels.values.forEach { addImage(CLUSTER_IMAGE + it, clusterImage(context, it, color, textColor)) }

    val none = FeatureCollection.fromFeatures(emptyList<Feature>())
    addSource(GeoJsonSource(SELECTION, none))
    addSource(
        GeoJsonSource(ERRORS, none, GeoJsonOptions().withCluster(true).withClusterRadius(36).withClusterMaxZoom(13))
    )

    addLayer(
        CircleLayer(SELECTION, SELECTION).withProperties(
            PropertyFactory.circleRadius(22f),
            PropertyFactory.circleColor(color),
            PropertyFactory.circleOpacity(.3f),
            PropertyFactory.circleStrokeColor(color),
            PropertyFactory.circleStrokeWidth(2f)
        )
    )
    addLayer(
        SymbolLayer(ERRORS, ERRORS)
            .withFilter(Expression.not(Expression.has("point_count")))
            .withProperties(
                PropertyFactory.iconImage(Expression.get(ICON)),
                PropertyFactory.iconAnchor(Expression.get(ANCHOR)),
                PropertyFactory.iconSize(1.25f),
                PropertyFactory.symbolZOrder(Property.SYMBOL_Z_ORDER_SOURCE),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
    )
    addLayer(
        SymbolLayer(CLUSTERS, ERRORS)
            .withFilter(Expression.has("point_count"))
            .withProperties(
                PropertyFactory.iconImage(
                    Expression.step(
                        Expression.get("point_count"),
                        Expression.literal(CLUSTER_IMAGE + clusterLabels.values.first()),
                        *clusterLabels.map { (count, label) -> Expression.stop(count, CLUSTER_IMAGE + label) }
                            .toTypedArray()
                    )
                ),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
    )
}

/** Later markers cover earlier ones. Notes come last, because people wrote them and there are far fewer of them. */
private val drawingOrder =
    compareByDescending<MapError> { it.platform }.thenByDescending { it.position.latitude }

/** Returns null when a cluster was touched. In that case the map zooms in on it. */
private fun MapLibreMap.findErrors(context: Context, position: LatLng): List<String>? {
    val density = context.resources.displayMetrics.density
    val touched = projection.toScreenLocation(position)
    // Markers are above the point that they mark
    val center = PointF(touched.x, touched.y + 12 * density)
    val reach = 24 * density
    val area = RectF(touched.x - reach, touched.y - reach, touched.x + reach, touched.y + reach)

    val hits = queryRenderedFeatures(area, ERRORS, CLUSTERS)
        .mapNotNull { feature -> (feature.geometry() as? Point)?.let { feature to it } }
        .map { (feature, point) ->
            val screen = projection.toScreenLocation(LatLng(point.latitude(), point.longitude()))
            Hit(feature, point, screen, hypot(screen.x - center.x, screen.y - center.y))
        }
        .sortedBy { it.distance }
    val nearest = hits.firstOrNull() ?: return emptyList()

    if (nearest.feature.hasProperty("point_count")) {
        val zoom = style?.getSourceAs<GeoJsonSource>(ERRORS)?.getClusterExpansionZoom(nearest.feature)
            ?: (cameraPosition.zoom.toInt() + 2)
        val target = LatLng(nearest.point.latitude(), nearest.point.longitude())
        animateCamera(CameraUpdateFactory.newLatLngZoom(target, zoom + .5))
        return null
    }

    return hits
        .filter { it.feature.hasProperty(KEY) }
        .filter {
            hypot(it.screen.x - nearest.screen.x, it.screen.y - nearest.screen.y) < 10 * density
        }
        .map { it.feature.getStringProperty(KEY) }
        .distinct()
}

private class Hit(val feature: Feature, val point: Point, val screen: PointF, val distance: Float)

private fun MapError.toFeature(): Feature =
    Feature.fromGeometry(position.toPoint()).apply {
        addStringProperty(KEY, key)
        addStringProperty(ICON, imageName(icon))
        // The tip of the Keepright icon is in the corner
        addStringProperty(
            ANCHOR,
            if (this@toFeature is KeeprightError) Property.ICON_ANCHOR_BOTTOM_LEFT else Property.ICON_ANCHOR_BOTTOM
        )
    }

private fun Position.toPoint(): Point = Point.fromLngLat(longitude, latitude)

private fun Position.toLatLng() = LatLng(latitude, longitude)

private fun Style.addMarkerImage(context: Context, @DrawableRes icon: Int) {
    val bitmap = ContextCompat.getDrawable(context, icon)?.toBitmap() ?: return
    bitmap.density = context.resources.displayMetrics.densityDpi
    addImage(imageName(icon), bitmap)
}

private fun imageName(@DrawableRes icon: Int) = "marker-$icon"

/** A circle with the number of errors that are too close to each other to be shown separately */
private fun clusterImage(context: Context, label: String, color: Int, textColor: Int): Bitmap {
    val metrics = context.resources.displayMetrics
    val size = ((if (label.length > 2) 44 else 36) * metrics.density).toInt()
    val bitmap = createBitmap(size, size).also { it.density = metrics.densityDpi }
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val center = size / 2f

    paint.color = textColor
    canvas.drawCircle(center, center, center, paint)
    paint.color = color
    canvas.drawCircle(center, center, center - 2 * metrics.density, paint)

    paint.color = textColor
    paint.textSize = 14 * metrics.density
    paint.textAlign = Paint.Align.CENTER
    paint.isFakeBoldText = true
    canvas.drawText(label, center, center - (paint.ascent() + paint.descent()) / 2, paint)

    return bitmap
}
