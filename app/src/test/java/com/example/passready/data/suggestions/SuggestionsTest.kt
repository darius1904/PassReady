package com.example.passready.data.suggestions

import com.example.passready.data.AllCountries
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.DestinationPolicyDto
import com.example.passready.data.sources.draftFor
import com.example.passready.data.sources.toPolicies
import com.example.passready.data.sources.withDraft
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SuggestionsTest {

    private val data: List<DestinationPolicyDto> = Json { ignoreUnknownKeys = true }
        .decodeFromString(File("src/main/assets/visa_policies.json").readText())

    private fun suggestion(
        category: VisaCategory? = VisaCategory.VisaFree,
        duration: String = "Up to 30 days.",
        source: String = "",
        status: SuggestionStatus = SuggestionStatus.Pending,
        createdAt: Long = 0L,
        id: String = "s1",
    ) = Suggestion(id, "RO", "DZ", category, duration, source, "comment", "user-1", status, createdAt)

    @Test
    fun `a draft needs a trip and a rule or a comment`() {
        assertEquals(2, SuggestionDraft().problems().size)
        assertTrue(SuggestionDraft("RO", "DZ", category = VisaCategory.VisaFree).problems().isEmpty())
        assertTrue(SuggestionDraft("RO", "DZ", comment = "Only for tours").problems().isEmpty())
        assertEquals(1, SuggestionDraft("RO", "DZ", comment = "x", sourceUrl = "gov.dz").problems().size)
    }

    @Test
    fun `approving puts the suggested rule and link into the data`() {
        val countries = AllCountries
        val ro = countries.first { it.code == "RO" }
        val dz = countries.first { it.code == "DZ" }
        val s = suggestion(source = "https://www.mfa.gov.dz/new-page")

        val draft = data.draftFor("DZ", "RO", countries).withSuggestion(s)
        val updated = data.withDraft(dz, ro, draft, countries).toPolicies(countries).getValue("DZ")

        val option = updated.optionsFor("RO").single()
        assertEquals(VisaCategory.VisaFree, option.category)
        assertEquals("Up to 30 days.", option.durationOfStay)
        assertTrue("https://www.mfa.gov.dz/new-page" in updated.officialSources)
        // Other passports are unchanged.
        assertEquals(VisaCategory.VisaRequired, updated.optionsFor("DE").single().category)
    }

    @Test
    fun `a comment-only suggestion keeps the rules`() {
        val before = data.draftFor("DZ", "RO", AllCountries)
        val after = before.withSuggestion(suggestion(category = null, duration = ""))
        assertEquals(before, after)
    }

    @Test
    fun `review order is oldest pending first, then newest reviewed`() {
        val list = listOf(
            suggestion(id = "old-approved", status = SuggestionStatus.Approved, createdAt = 1),
            suggestion(id = "new-pending", createdAt = 30),
            suggestion(id = "new-rejected", status = SuggestionStatus.Rejected, createdAt = 20),
            suggestion(id = "old-pending", createdAt = 10),
        )
        assertEquals(listOf("old-pending", "new-pending", "new-rejected", "old-approved"), list.forReview().map { it.id })
    }

    @Test
    fun `firestore format round trip, status starts as pending`() {
        val draft = SuggestionDraft("RO", "AU", VisaCategory.Eta, " Up to 3 months. ", "https://immi.gov.au", " Free eVisitor ")
        val map = draft.toFirestoreMap(authorUid = "user-1", now = 42L)
        assertEquals("pending", map["status"])
        assertEquals("user-1", map["authorUid"])

        val back = map.toSuggestion("id-1")!!
        assertEquals(VisaCategory.Eta, back.category)
        assertEquals("Up to 3 months.", back.duration)
        assertEquals("Free eVisitor", back.comment)
        assertEquals(42L, back.createdAt)
        assertNull(mapOf<String, Any?>("comment" to "no trip").toSuggestion("bad"))
    }
}
