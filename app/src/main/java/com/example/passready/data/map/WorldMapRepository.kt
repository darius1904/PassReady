package com.example.passready.data.map

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

interface WorldMapRepository {
    suspend fun getWorldMap(): WorldMap
}

/** Reads the bundled map file once (off the main thread) and keeps it in memory. */
@Singleton
class AssetWorldMapRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) : WorldMapRepository {

    private var cached: WorldMap? = null

    override suspend fun getWorldMap(): WorldMap = cached ?: withContext(Dispatchers.Default) {
        val text = context.assets.open(ASSET).bufferedReader().use { it.readText() }
        val countries = json.decodeFromString<List<MapCountryDto>>(text).map { it.toMapCountry() }
        WorldMap(countries).also { cached = it }
    }

    private companion object {
        const val ASSET = "world_map.json"
    }
}
