package com.example.passready.data

import com.example.passready.data.model.VisaCategory
import com.example.passready.data.model.VisaRequirement
import com.example.passready.data.remote.VisaCheckResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parses real API answers saved in src/test/resources/visa — no network needed. */
class VisaMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun load(pair: String): VisaRequirement {
        val text = javaClass.getResource("/visa/$pair.json")!!.readText()
        val response = json.decodeFromString<VisaCheckResponse>(text)
        return response.data!!.toRequirement(AllCountries)
    }

    @Test
    fun `Germany to Chad is an eVisa with its link`() {
        val r = load("DE-TD")
        assertEquals(VisaCategory.EVisa, r.primaryRule.category)
        assertEquals("90 days", r.primaryRule.duration)
        assertEquals("https://evisa.td/", r.primaryRule.link)
        assertTrue(r.registrations.isEmpty())
    }

    @Test
    fun `Romania to China is visa-free with an arrival card`() {
        val r = load("RO-CN")
        assertEquals(VisaCategory.VisaFree, r.primaryRule.category)
        assertEquals("30 days", r.primaryRule.duration)
        assertNull(r.primaryRule.link)
        assertEquals("Arrival Card", r.registrations.single().name)
        assertEquals("Valid for period of stay", r.passportValidity)
    }

    @Test
    fun `Austria to Lebanon is visa on arrival even though the API colour is blue`() {
        val r = load("AT-LB")
        assertEquals(VisaCategory.VisaOnArrival, r.primaryRule.category)
        assertNull(r.secondaryRule)
        assertEquals("1 month longer than the duration of stay", r.passportValidity)
    }

    @Test
    fun `rule names map to the right category`() {
        assertEquals(VisaCategory.VisaFree, VisaCategory.from("Visa not required", "green"))
        assertEquals(VisaCategory.VisaRequired, VisaCategory.from("Visa required", "red"))
        assertEquals(VisaCategory.Eta, VisaCategory.from("eTA*", "yellow"))
        assertEquals(VisaCategory.EVisa, VisaCategory.from("eVisa", "blue"))
        assertEquals(VisaCategory.VisaOnArrival, VisaCategory.from("Visa on arrival", "blue"))
        assertEquals(VisaCategory.VisaRequired, VisaCategory.from("Something new", "red"))
    }
}
