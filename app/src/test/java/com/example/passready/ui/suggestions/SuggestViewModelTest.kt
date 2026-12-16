package com.example.passready.ui.suggestions

import com.example.passready.data.CountryRepository
import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.PolicyGroup
import com.example.passready.data.sources.SourcedRequirement
import com.example.passready.data.sources.VisaPolicyRepository
import com.example.passready.data.suggestions.CurrentUser
import com.example.passready.data.suggestions.Suggestion
import com.example.passready.data.suggestions.SuggestionDraft
import com.example.passready.data.suggestions.SuggestionRepository
import com.example.passready.data.suggestions.SuggestionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SuggestViewModelTest {

    private val ro = Country("RO", "Romania")
    private val au = Country("AU", "Australia")

    /** An in-memory Firestore: submitted suggestions show up in the user's list. */
    private class FakeSuggestions : SuggestionRepository {
        val all = MutableStateFlow<List<Suggestion>>(emptyList())
        override suspend fun submit(draft: SuggestionDraft) {
            all.value = all.value + Suggestion(
                "id${all.value.size}", draft.passportCode!!, draft.destinationCode!!, draft.category,
                draft.duration, draft.sourceUrl, draft.comment, "me", SuggestionStatus.Pending, 0L,
            )
        }
        override fun observeBy(uid: String): Flow<List<Suggestion>> = all.map { list -> list.filter { it.authorUid == uid } }
        override fun observeAll(): Flow<List<Suggestion>> = all
        override suspend fun setStatus(id: String, status: SuggestionStatus) {
            all.value = all.value.map { if (it.id == id) it.copy(status = status) else it }
        }
    }

    private val fake = FakeSuggestions()

    private val policies = object : VisaPolicyRepository {
        override fun observeAvailableDestinations() = flowOf(setOf("AU"))
        override fun observeEasiestOptionsFor(passportCode: String) = flowOf(emptyMap<String, PolicyGroup>())
        override fun observeRequirement(passportCode: String, destinationCode: String) = flowOf<SourcedRequirement?>(
            if (destinationCode == "AU") {
                SourcedRequirement(
                    ro, au, listOf(PolicyGroup(VisaCategory.Eta, "eVisitor only", null, setOf("RO"))),
                    emptyList(), null, emptyList(),
                )
            } else {
                null
            }
        )
    }

    private fun viewModel() = SuggestViewModel(
        countryRepository = object : CountryRepository {
            override fun getCountries() = listOf(ro, au)
        },
        policies = policies,
        suggestions = fake,
        user = object : CurrentUser {
            override fun observeUid() = flowOf<String?>("me")
            override suspend fun ensureSignedIn() = "me"
        },
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `choosing a trip shows what the app says now, sending adds it to my list`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertFalse(vm.uiState.value.canSend)
        vm.onPassportSelected(ro)
        vm.onDestinationSelected(au)
        val current = vm.uiState.value.current as CurrentInfo.Known
        assertEquals("eVisitor only", current.requirement.options.single().name)

        vm.onCategorySelected(VisaCategory.VisaFree)
        assertTrue(vm.uiState.value.canSend)
        vm.send()

        val state = vm.uiState.value
        assertEquals(1, state.mine.size)
        assertEquals(SuggestionStatus.Pending, state.mine.single().status)
        assertEquals(null, state.draft.category)        // form cleared…
        assertEquals("AU", state.draft.destinationCode) // …but the trip is kept
        assertTrue(state.message!!.startsWith("Thanks"))
    }

    @Test
    fun `my list updates live when the admin approves`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onPassportSelected(ro)
        vm.onDestinationSelected(au)
        vm.onCommentChanged("It's free.")
        vm.send()

        fake.setStatus(fake.all.value.single().id, SuggestionStatus.Approved)
        assertEquals(SuggestionStatus.Approved, vm.uiState.value.mine.single().status)
    }
}
