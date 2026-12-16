package com.example.passready.ui.home

import androidx.lifecycle.SavedStateHandle
import com.example.passready.data.CountryRepository
import com.example.passready.data.model.Country
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeCountryRepository(private val countries: List<Country>) : CountryRepository {
    override fun getCountries(): List<Country> = countries
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val romania = Country("RO", "Romania")
    private val thailand = Country("TH", "Thailand")
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel(apiKey: String = "test-key") = HomeViewModel(
        repository = FakeCountryRepository(listOf(romania, thailand)),
        savedStateHandle = SavedStateHandle(),
        apiKey = apiKey,
    )

    @Test
    fun `picking the passport as destination clears the destination`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        viewModel.onPassportSelected(romania)
        viewModel.onDestinationSelected(thailand)
        assertEquals(romania, viewModel.uiState.value.passport)
        assertEquals(thailand, viewModel.uiState.value.destination)
        assertEquals(listOf(thailand), viewModel.uiState.value.destinations)

        viewModel.onPassportSelected(thailand)
        assertEquals(thailand, viewModel.uiState.value.passport)
        assertNull(viewModel.uiState.value.destination)
    }

    @Test
    fun `without an API key the button shows a dialog instead of navigating`() = runTest(dispatcher) {
        val viewModel = createViewModel(apiKey = "")
        backgroundScope.launch { viewModel.uiState.collect {} }
        viewModel.onPassportSelected(romania)

        var navigated = false
        viewModel.onViewRequirements { _, _ -> navigated = true }

        assertFalse(navigated)
        assertTrue(viewModel.uiState.value.showMissingKeyDialog)
    }

    @Test
    fun `with an API key the button navigates with the chosen codes`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        viewModel.onPassportSelected(romania)
        viewModel.onDestinationSelected(thailand)

        var route: Pair<String, String?>? = null
        viewModel.onViewRequirements { passport, destination -> route = passport to destination }

        assertEquals("RO" to "TH", route)
    }
}
