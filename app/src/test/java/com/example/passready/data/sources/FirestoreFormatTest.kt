package com.example.passready.data.sources

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The data must come back unchanged after being turned into Firestore documents and read again. */
class FirestoreFormatTest {

    private val json = firestoreJson(Json { ignoreUnknownKeys = true })
    private val data: List<DestinationPolicyDto> =
        json.decodeFromString(File("src/main/assets/visa_policies.json").readText())

    @Test
    fun `every destination survives the trip to Firestore and back`() {
        data.forEach { dto ->
            assertEquals(dto.country, dto, dto.toFirestoreMap(json).toDestinationDto(json))
        }
    }

    @Test
    fun `documents use the same field names as the JSON file`() {
        val australia = data.first { it.country == "Australia" }.toFirestoreMap(json)
        assertTrue("visa_free" in australia && "entry_exit_forms" in australia && "official_sources" in australia)
        @Suppress("UNCHECKED_CAST")
        val eta = australia["eta"] as List<Map<String, Any?>>
        assertEquals(listOf("eVisitor only", "ETA only", "eVisitor or ETA"), eta.map { it["name"] })
    }

    @Test
    fun `fields added in the Console are ignored`() {
        val doc = data.first().toFirestoreMap(json) + ("note" to "checked by admin")
        assertEquals(data.first(), doc.toDestinationDto(json))
    }
}
