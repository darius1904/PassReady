package com.example.passready.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.passready.data.map.WorldMap
import kotlin.math.max
import kotlin.math.min

/** Zoom limits: 1 = whole world fits the screen. */
const val MIN_ZOOM = 1f
const val MAX_ZOOM = 24f

/** Zoom level + pan, hoisted so buttons outside the map can change it. Survives rotation. */
@Stable
class MapViewState(zoom: Float = MIN_ZOOM, panX: Float = 0f, panY: Float = 0f, initialized: Boolean = false) {
    var zoom by mutableFloatStateOf(zoom)
        private set
    var pan by androidx.compose.runtime.mutableStateOf(Offset(panX, panY))
        private set

    /** Canvas size in px, set by the map when it's laid out. */
    internal var viewport: Size = Size.Zero
        set(value) {
            field = value
            // First layout: zoom in until the map fills the height (on a phone the whole
            // world is a thin strip). Pinch out or "Show whole world" goes back to zoom 1.
            if (!initialized && value.width > 0f && value.height > 0f) {
                initialized = true
                zoom = (value.height / fitScale).coerceIn(MIN_ZOOM, 4f)
            }
        }
    internal var initialized = initialized
        private set

    /** Scale from map space (width WorldMap.WIDTH, height 1) to px at zoom 1. */
    internal val fitScale: Float
        get() = min(viewport.width / WorldMap.WIDTH, viewport.height)

    /** Zoom by [factor] keeping the point [focus] (px, relative to the canvas) still. */
    fun zoomBy(factor: Float, focus: Offset = viewport.center, panBy: Offset = Offset.Zero) {
        val newZoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val applied = newZoom / zoom
        val fromCenter = focus - viewport.center
        zoom = newZoom
        pan = clampPan(fromCenter - (fromCenter - pan) * applied + panBy)
    }

    /** Pixels per map-space unit right now. */
    internal val scale: Float get() = fitScale * zoom

    /** Where map-space (0,0) lands on the canvas. */
    internal val origin: Offset
        get() = Offset(
            x = viewport.width / 2 + pan.x - WorldMap.WIDTH / 2 * scale,
            y = viewport.height / 2 + pan.y - 0.5f * scale,
        )

    internal fun toScreen(x: Float, y: Float) = Offset(origin.x + x * scale, origin.y + y * scale)

    internal fun toMap(screen: Offset) = Offset((screen.x - origin.x) / scale, (screen.y - origin.y) / scale)

    fun reset() {
        zoom = MIN_ZOOM
        pan = Offset.Zero
    }

    /** Keep the map on screen: you can't drag past its edges. */
    private fun clampPan(p: Offset): Offset {
        val k = fitScale * zoom
        val maxX = max(0f, (WorldMap.WIDTH * k - viewport.width) / 2)
        val maxY = max(0f, (1f * k - viewport.height) / 2)
        return Offset(p.x.coerceIn(-maxX, maxX), p.y.coerceIn(-maxY, maxY))
    }

    companion object {
        val Saver: Saver<MapViewState, Any> = listSaver(
            save = { listOf(it.zoom, it.pan.x, it.pan.y) },
            restore = { MapViewState(it[0], it[1], it[2], initialized = true) },
        )
    }
}

private val Size.center get() = Offset(width / 2, height / 2)

@Composable
fun rememberMapViewState(): MapViewState = rememberSaveable(saver = MapViewState.Saver) { MapViewState() }

/** Colours of the map, so the screen can theme it. */
data class MapColors(
    val ocean: Color,
    val land: Color,
    val border: Color,
    val marker: Color,
    val selected: Color,
    val selectedBorder: Color,
)

@Composable
fun WorldMapCanvas(
    map: WorldMap,
    state: MapViewState,
    colors: MapColors,
    selectedCode: String?,
    onCountryTap: (code: String?) -> Unit,
    modifier: Modifier = Modifier,
    /** Country code -> fill colour. Countries not in here stay gray. */
    fills: Map<String, Color> = emptyMap(),
) {
    val density = LocalDensity.current
    // Fingers are bigger than the 4dp circles, so small countries get a generous touch area.
    val markerTouchRadius = with(density) { 18.dp.toPx() }
    // The gesture block lives across recompositions, so always call the latest callback.
    val currentOnCountryTap by rememberUpdatedState(onCountryTap)
    // Build each country's outline once; drawing then only scales it.
    val paths = remember(map) {
        map.countries.map { country ->
            Path().apply {
                country.rings.forEach { ring ->
                    moveTo(ring[0], ring[1])
                    for (i in 2 until ring.size step 2) lineTo(ring[i], ring[i + 1])
                    close()
                }
            }
        }
    }
    val smallCountries = remember(map) { map.countries.filter { it.isSmall } }

    Canvas(
        modifier = modifier
            .pointerInput(state) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    state.zoomBy(zoom, focus = centroid, panBy = pan)
                }
            }
            .pointerInput(state, map) {
                detectTapGestures(
                    onTap = { tap ->
                        // 1) the nearest small-country circle under the finger, 2) the outline under it, 3) the sea.
                        val marker = smallCountries
                            .map { it to (state.toScreen(it.labelX, it.labelY) - tap).getDistance() }
                            .filter { it.second <= markerTouchRadius }
                            .minByOrNull { it.second }
                            ?.first
                        val point = state.toMap(tap)
                        val hit = marker ?: map.countryAt(point.x, point.y)
                        currentOnCountryTap(hit?.code?.takeIf { it.isNotEmpty() })
                    },
                    onDoubleTap = { tap ->
                        if (state.zoom >= MAX_ZOOM) state.reset() else state.zoomBy(2f, focus = tap)
                    },
                )
            },
    ) {
        state.viewport = size
        val k = state.scale
        val origin = state.origin

        drawRect(colors.ocean)

        withTransform({
            translate(origin.x, origin.y)
            scale(k, k, pivot = Offset.Zero)
        }) {
            // Border width stays the same on screen at any zoom.
            val border = Stroke(width = 0.6.dp.toPx() / k)
            paths.forEachIndexed { i, path ->
                val code = map.countries[i].code
                val fill = fills[code]
                // On a coloured map keep the visa colour and only outline the selection.
                val color = when {
                    fill != null -> fill
                    selectedCode != null && code == selectedCode -> colors.selected
                    else -> colors.land
                }
                drawPath(path, color, style = Fill)
                drawPath(path, colors.border, style = border)
            }
            // Outline the selected country again on top, so its border isn't hidden by neighbours.
            val selectedBorder = Stroke(width = (if (fills.isEmpty()) 1.5 else 2.5).dp.toPx() / k)
            paths.forEachIndexed { i, path ->
                if (selectedCode != null && map.countries[i].code == selectedCode) {
                    drawPath(path, colors.selectedBorder, style = selectedBorder)
                }
            }
        }

        // Small countries: a little ring drawn in screen space, so it never grows with zoom
        // and never hides the country when you zoom in on it.
        val radius = 4.dp.toPx()
        val ring = Stroke(width = 1.2.dp.toPx())
        smallCountries.forEach { country ->
            val center = Offset(origin.x + country.labelX * k, origin.y + country.labelY * k)
            if (center.x in -radius..size.width + radius && center.y in -radius..size.height + radius) {
                val isSelected = country.code == selectedCode
                val fill = fills[country.code] ?: if (isSelected) colors.selected else colors.land
                drawCircle(fill, radius, center)
                drawCircle(if (isSelected) colors.selectedBorder else colors.marker, radius, center, style = ring)
            }
        }
    }
}
