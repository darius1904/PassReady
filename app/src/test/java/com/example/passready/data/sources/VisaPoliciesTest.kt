package com.example.passready.data.sources

import com.example.passready.data.AllCountries
import com.example.passready.data.model.VisaCategory
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Reads the real bundled file (unit tests run from the module folder). */
class VisaPoliciesTest {

    private val policies by lazy {
        parseVisaPolicies(
            text = File("src/main/assets/visa_policies.json").readText(),
            countries = AllCountries,
            json = Json { ignoreUnknownKeys = true },
        )
    }

    @Test
    fun `all 122 destinations are loaded`() {
        assertEquals(122, policies.size)
        assertTrue("AF" in policies && "IN" in policies && "CR" in policies && "SG" in policies)
    }

    @Test
    fun `Romania to Afghanistan is an eVisa with official sources`() {
        val afghanistan = policies.getValue("AF")
        val options = afghanistan.optionsFor("RO")
        assertEquals(VisaCategory.EVisa, options.first().category)
        assertTrue(afghanistan.officialSources.isNotEmpty())
    }

    @Test
    fun `different country names in the file still match`() {
        // The file says "United States"; the app calls it "United States of America".
        val anyGroupHasUs = policies.values.any { policy -> policy.groups.any { "US" in it.passportCodes } }
        assertTrue(anyGroupHasUs)
    }

    @Test
    fun `easiest option comes first and entry forms are read`() {
        val antigua = policies.getValue("AG")
        assertEquals("Entry/Exit Form (Arrive Antigua)", antigua.forms.single().name)
        antigua.optionsFor("RO").firstOrNull()?.let { assertEquals(VisaCategory.VisaFree, it.category) }
    }

    @Test
    fun `new destinations from the 30-country file are there`() {
        listOf("BO", "BA", "BW", "BR", "BN", "BG", "BF", "BI", "KH", "CM").forEach {
            assertTrue("$it missing", it in policies)
        }
    }

    @Test
    fun `Algeria is visa required, its on-arrival visa is only for pre-arranged tours`() {
        val options = policies.getValue("DZ").optionsFor("RO")
        assertEquals(VisaCategory.VisaRequired, options.single().category)
        assertTrue(options.single().durationOfStay!!.contains("pre-arranged tour"))
    }

    @Test
    fun `Australia tells eVisitor only, ETA only and both apart`() {
        val australia = policies.getValue("AU")
        fun easiest(code: String) = australia.optionsFor(code).first()
        assertEquals("eVisitor only", easiest("RO").name)
        assertEquals("ETA only", easiest("US").name)
        assertEquals("eVisitor or ETA", easiest("DE").name)
        assertEquals(VisaCategory.Eta, easiest("RO").category)
        assertEquals(1, australia.optionsFor("DE").size) // one group, not two
    }

    @Test
    fun `destinations 31 to 40 are there`() {
        listOf("CA", "CV", "CF", "TD", "CL", "CN", "CO", "KM", "CG", "CD").forEach {
            assertTrue("$it missing", it in policies)
        }
    }

    @Test
    fun `destinations 41 to 50 are there`() {
        listOf("DK", "DJ", "DM", "DO", "EC", "EG", "SV", "GQ", "ER", "EE").forEach {
            assertTrue("$it missing", it in policies)
        }
    }

    @Test
    fun `destinations 51 to 70 are there`() {
        listOf("SZ", "ET", "FJ", "FI", "FR", "GA", "GM", "GE", "DE", "GH", "GD", "GT", "GN", "GW", "GY", "HT", "HN", "HU", "IS", "IN").forEach {
            assertTrue("$it missing", it in policies)
        }
    }

    @Test
    fun `Costa Rica and Singapore apply nationality groups and forms`() {
        val costaRica = policies.getValue("CR")
        assertEquals("Up to 180 days.", costaRica.optionsFor("RO").single().durationOfStay)
        assertEquals("Up to 30 days.", costaRica.optionsFor("BO").single().durationOfStay)
        assertEquals(VisaCategory.VisaRequired, costaRica.optionsFor("IN").single().category)

        val singapore = policies.getValue("SG")
        assertEquals("Up to 90 days.", singapore.optionsFor("RO").single().durationOfStay)
        assertEquals("Up to 30 days.", singapore.optionsFor("CA").single().durationOfStay)
        assertEquals(VisaCategory.EVisa, singapore.optionsFor("IN").single().category)
        assertEquals(VisaCategory.EVisa, singapore.optionsFor("PS").single().category)
        assertEquals("https://eservices.ica.gov.sg/sgarrivalcard/", singapore.forms.single().url)
    }

    @Test
    fun `additional Schengen and Cyprus policies apply common exemptions`() {
        listOf("HR", "CY", "CZ", "GR", "IT", "LV", "LI", "LT", "LU", "MT", "NL", "NO",
            "PL", "PT", "RO", "SK", "SI", "ES", "SE", "CH").forEach { code ->
            val policy = policies.getValue(code)
            assertEquals(VisaCategory.VisaFree, policy.optionsFor("NI").single().category)
            assertEquals(VisaCategory.VisaFree, policy.optionsFor("XK").single().category)
            assertEquals(VisaCategory.VisaRequired, policy.optionsFor("VU").single().category)
        }
    }

    @Test
    fun `additional destinations apply nationality rules and forms`() {
        listOf("CI", "CU", "ID", "JP", "KE", "KI", "XK", "MW", "FM", "MD", "NP", "NZ", "NI", "MK", "SC").forEach {
            assertTrue("$it missing", it in policies)
        }
        assertEquals(VisaCategory.VisaFree, policies.getValue("CU").optionsFor("MY").single().category)
        assertEquals(VisaCategory.EVisa, policies.getValue("CU").optionsFor("DE").single().category)
        assertEquals("Up to 15 days; Indonesia requires prior registration.", policies.getValue("JP").optionsFor("TH").single().durationOfStay)
        assertEquals(VisaCategory.Eta, policies.getValue("KE").optionsFor("DE").single().category)
        assertEquals(VisaCategory.Eta, policies.getValue("SC").optionsFor("DE").single().category)
        assertEquals(VisaCategory.VisaOnArrival, policies.getValue("NP").optionsFor("DE").single().category)
        assertEquals("https://ecd.beacukai.go.id/", policies.getValue("ID").forms.single().url)
    }

    @Test
    fun `fifteen further destinations apply visa categories and entry forms`() {
        listOf("LA", "MV", "MH", "MA", "NE", "PA", "PY", "PH", "RW", "VC", "WS", "SN", "ZA", "TO", "TV").forEach {
            assertTrue("$it missing", it in policies)
        }
        assertEquals(VisaCategory.VisaOnArrival, policies.getValue("LA").optionsFor("RO").first().category)
        assertEquals(VisaCategory.VisaRequired, policies.getValue("LA").optionsFor("NG").single().category)
        assertEquals(VisaCategory.VisaOnArrival, policies.getValue("MV").optionsFor("DE").single().category)
        assertEquals(VisaCategory.VisaRequired, policies.getValue("MV").optionsFor("IL").single().category)
        assertEquals("Up to 180 days.", policies.getValue("PA").optionsFor("US").single().durationOfStay)
        assertEquals(VisaCategory.Eta, policies.getValue("ZA").optionsFor("IN").first().category)
        assertEquals("https://etravel.gov.ph/", policies.getValue("PH").forms.single().url)
        assertEquals(VisaCategory.VisaFree, policies.getValue("TV").optionsFor("RO").single().category)
    }

    @Test
    fun `Guyana applies nationality-specific rules instead of a blanket EU exemption`() {
        val guyana = policies.getValue("GY")
        listOf("RO", "PL", "CY", "CU").forEach {
            assertEquals(VisaCategory.EVisa, guyana.optionsFor(it).single().category)
        }
        assertEquals(VisaCategory.VisaFree, guyana.optionsFor("DE").single().category)
        assertEquals("Up to 90 days in 180 days.", guyana.optionsFor("CO").single().durationOfStay)
        assertEquals("Up to 30 days.", guyana.optionsFor("QA").single().durationOfStay)
        assertEquals("Online Embarkation/Disembarkation Form", guyana.forms.single().name)
        assertTrue(guyana.officialSources.contains("https://eservices.iss.gov.gy/visitor-visa"))
    }

    @Test
    fun `no data for a destination outside the file`() {
        assertNull(policies["VU"])
    }
}
