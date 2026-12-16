package com.example.passready.data.map

import com.example.passready.data.AllCountries
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorldMapTest {

    @Test
    fun `projection puts 0,0 in the middle and the edges at the edges`() {
        val (cx, cy) = EqualEarth.project(0.0, 0.0)
        assertEquals(WorldMap.WIDTH / 2, cx, 1e-4f)
        assertEquals(0.5f, cy, 1e-4f)

        assertEquals(0f, EqualEarth.project(-180.0, 0.0).first, 1e-4f)
        assertEquals(WorldMap.WIDTH, EqualEarth.project(180.0, 0.0).first, 1e-4f)
        assertEquals(0f, EqualEarth.project(0.0, 90.0).second, 1e-4f)   // north pole at the top
    }

    @Test
    fun `every destination of the visa API is on the map`() {
        // Unit tests run from the module folder, so the asset can be read as a plain file.
        val text = File("src/main/assets/world_map.json").readText()
        val countries = Json.decodeFromString<List<MapCountryDto>>(text)
        val codes = countries.map { it.code }.toSet()

        val missing = AllCountries.map { it.code }.filter { it !in codes }
        assertTrue("Missing on map: $missing", missing.isEmpty())

        // Tiny states have no visible shape, so they must be marked for a circle.
        val small = countries.filter { it.small }.map { it.code }.toSet()
        assertTrue(listOf("VA", "MC", "SM", "SG", "MV").all { it in small })
    }
}

class WorldMapHitTest {

    private val map: WorldMap by lazy {
        val text = File("src/main/assets/world_map.json").readText()
        WorldMap(Json.decodeFromString<List<MapCountryDto>>(text).map { it.toMapCountry() })
    }

    private fun countryAtLonLat(lon: Double, lat: Double): String? {
        val (x, y) = EqualEarth.project(lon, lat)
        return map.countryAt(x, y)?.code
    }

    @Test
    fun `tapping a city finds the right country`() {
        assertEquals("RO", countryAtLonLat(26.10, 44.43))   // Bucharest
        assertEquals("FR", countryAtLonLat(2.35, 48.86))    // Paris
        assertEquals("BR", countryAtLonLat(-47.88, -15.79)) // Brasília
        assertEquals(null, countryAtLonLat(-30.0, 30.0))    // middle of the Atlantic
    }
}
