package com.example.passready.data.map

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One country of the world map, already projected into "map space":
 * x goes from 0 to [WorldMap.WIDTH], y from 0 (north) to 1 (south).
 */
class MapCountry(
    val code: String,
    val name: String,
    /** Each ring is a flat list x0, y0, x1, y1, … of one outline. */
    val rings: List<FloatArray>,
    /** A point inside the country, used for the small-country circle. */
    val labelX: Float,
    val labelY: Float,
    /** Too small to see on the map, so it gets a circle marker. */
    val isSmall: Boolean,
) {
    // Bounding box, so most countries can be skipped quickly when hit-testing a tap.
    private val minX = rings.minOfOrNull { r -> (r.indices step 2).minOf { r[it] } } ?: labelX
    private val maxX = rings.maxOfOrNull { r -> (r.indices step 2).maxOf { r[it] } } ?: labelX
    private val minY = rings.minOfOrNull { r -> (1 until r.size step 2).minOf { r[it] } } ?: labelY
    private val maxY = rings.maxOfOrNull { r -> (1 until r.size step 2).maxOf { r[it] } } ?: labelY

    /** Is the map-space point inside this country? (even-odd rule, so lakes/holes are excluded) */
    fun contains(x: Float, y: Float): Boolean {
        if (x < minX || x > maxX || y < minY || y > maxY) return false
        var inside = false
        for (ring in rings) {
            var j = ring.size - 2
            for (i in 0 until ring.size step 2) {
                val xi = ring[i]; val yi = ring[i + 1]
                val xj = ring[j]; val yj = ring[j + 1]
                if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
                j = i
            }
        }
        return inside
    }
}

class WorldMap(val countries: List<MapCountry>) {
    /** The country whose outline contains this map-space point, if any. */
    fun countryAt(x: Float, y: Float): MapCountry? = countries.firstOrNull { it.contains(x, y) }

    companion object {
        /** Width of map space (height is 1). Equal Earth maps are ~2.05 times wider than tall. */
        val WIDTH: Float = EqualEarth.ASPECT_RATIO.toFloat()
    }
}

/** Shape of world_map.json in assets (built from Natural Earth 1:50m, public domain). */
@Serializable
data class MapCountryDto(
    val code: String,
    val name: String,
    val lon: Double,
    val lat: Double,
    val small: Boolean = false,
    /** Each ring: lon0, lat0, lon1, lat1, … */
    val rings: List<List<Float>> = emptyList(),
)

fun MapCountryDto.toMapCountry(): MapCountry {
    val (lx, ly) = EqualEarth.project(lon, lat)
    return MapCountry(
        code = code,
        name = name,
        rings = rings.map { ring ->
            FloatArray(ring.size).also { out ->
                for (i in ring.indices step 2) {
                    val (x, y) = EqualEarth.project(ring[i].toDouble(), ring[i + 1].toDouble())
                    out[i] = x
                    out[i + 1] = y
                }
            }
        },
        labelX = lx,
        labelY = ly,
        isSmall = small,
    )
}

/**
 * Equal Earth projection (Šavrič, Patterson & Jenny, 2018): a good-looking world map where
 * countries keep their true relative size. Output is normalised to x in 0..ASPECT_RATIO, y in 0..1.
 */
object EqualEarth {
    private const val A1 = 1.340264
    private const val A2 = -0.081106
    private const val A3 = 0.000893
    private const val A4 = 0.003796
    private val M = sqrt(3.0) / 2

    private val MAX_X = raw(PI, 0.0).first
    private val MAX_Y = raw(0.0, PI / 2).second
    val ASPECT_RATIO = MAX_X / MAX_Y

    private fun raw(lambda: Double, phi: Double): Pair<Double, Double> {
        val theta = asin(M * sin(phi))
        val t2 = theta * theta
        val t6 = t2 * t2 * t2
        val x = 2 * sqrt(3.0) * lambda * cos(theta) / (3 * (9 * A4 * t6 * t2 + 7 * A3 * t6 + 3 * A2 * t2 + A1))
        val y = theta * (A4 * t6 * t2 + A3 * t6 + A2 * t2 + A1)
        return x to y
    }

    /** Longitude/latitude in degrees → map space. */
    fun project(lonDeg: Double, latDeg: Double): Pair<Float, Float> {
        val (x, y) = raw(lonDeg * PI / 180, latDeg * PI / 180)
        val nx = (x + MAX_X) / (2 * MAX_Y)   // 0..ASPECT_RATIO
        val ny = (MAX_Y - y) / (2 * MAX_Y)   // 0 (north) .. 1 (south)
        return nx.toFloat() to ny.toFloat()
    }
}
