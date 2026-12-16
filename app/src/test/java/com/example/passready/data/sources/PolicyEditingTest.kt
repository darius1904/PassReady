package com.example.passready.data.sources

import com.example.passready.data.AllCountries
import com.example.passready.data.model.VisaCategory
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The admin editor's save logic, run on the real bundled data. */
class PolicyEditingTest {

    private val data: List<DestinationPolicyDto> = Json { ignoreUnknownKeys = true }
        .decodeFromString(File("src/main/assets/visa_policies.json").readText())

    private fun country(code: String) = AllCountries.first { it.code == code }
    private fun List<DestinationPolicyDto>.optionsFor(passport: String, destination: String) =
        toPolicies(AllCountries).getValue(destination).optionsFor(passport)

    @Test
    fun `draft shows the current rules for one passport`() {
        val draft = data.draftFor("DZ", "RO", AllCountries)
        assertTrue(draft.destinationExists)
        assertEquals(VisaCategory.VisaRequired, draft.rules.single().category)
        assertTrue(draft.officialSources.isNotEmpty())
    }

    @Test
    fun `changing one passport leaves the others alone`() {
        val before = data.optionsFor("DE", "AL").map { it.category to it.durationOfStay }
        val draft = data.draftFor("AL", "RO", AllCountries)
            .copy(rules = listOf(RuleDraft(VisaCategory.EVisa, name = "", duration = "Up to 30 days.")))

        val edited = data.withDraft(country("AL"), country("RO"), draft, AllCountries)

        val romania = edited.optionsFor("RO", "AL").single()
        assertEquals(VisaCategory.EVisa, romania.category)
        assertEquals("Up to 30 days.", romania.durationOfStay)
        assertEquals(before, edited.optionsFor("DE", "AL").map { it.category to it.durationOfStay })
    }

    @Test
    fun `adding a new destination with forms and sources`() {
        val draft = PolicyDraft(
            rules = listOf(RuleDraft(VisaCategory.VisaFree, duration = "Up to 90 days.")),
            officialSources = listOf("https://www.vietnam.travel/", "  "),
            forms = listOf(FormDraft("Arrival card", "https://example.org/form"), FormDraft("", "")),
        )
        val edited = data.withDraft(country("VN"), country("RO"), draft, AllCountries)

        val vietnam = edited.toPolicies(AllCountries).getValue("VN")
        assertEquals(VisaCategory.VisaFree, vietnam.optionsFor("RO").single().category)
        assertEquals(listOf("https://www.vietnam.travel/"), vietnam.officialSources) // blank one dropped
        assertEquals("Arrival card", vietnam.forms.single().name)
        assertEquals(data.size + 1, edited.size)
        assertEquals(edited.sortedBy { it.country.lowercase() }, edited) // still alphabetical
    }

    @Test
    fun `removing every rule takes the passport off, deleting removes the destination`() {
        val noRules = data.draftFor("AL", "RO", AllCountries).copy(rules = emptyList())
        val edited = data.withDraft(country("AL"), country("RO"), noRules, AllCountries)
        assertTrue(edited.optionsFor("RO", "AL").isEmpty())

        val deleted = data.withoutDestination("AL", AllCountries)
        assertFalse("AL" in deleted.toPolicies(AllCountries))
    }

    @Test
    fun `new bundled destinations reach an edited copy, deleted ones stay deleted`() {
        val oldEdited = data.filterNot { it.country == "Canada" || it.country == "Chile" }
        val merged = oldEdited.withNewBundled(bundled = data, deletedKeys = setOf("CL"), countries = AllCountries)

        val codes = merged.toPolicies(AllCountries).keys
        assertTrue("CA" in codes)   // new in the app update -> added
        assertFalse("CL" in codes)  // the admin deleted it -> stays gone
        assertEquals(data.size - 1, merged.size)
    }

    @Test
    fun `bad links block saving`() {
        val draft = PolicyDraft(
            officialSources = listOf("gov.example"),
            forms = listOf(FormDraft("Arrival card", "not a link")),
            wikipedia = "https://en.wikipedia.org/wiki/Visa_policy_of_France",
        )
        assertEquals(2, draft.problems().size)
        assertTrue(PolicyDraft(officialSources = listOf("https://ok.example")).problems().isEmpty())
    }
}
