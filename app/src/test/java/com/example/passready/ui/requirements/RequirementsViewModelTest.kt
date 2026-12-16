package com.example.passready.ui.requirements

import androidx.lifecycle.SavedStateHandle
import com.example.passready.data.VisaApiException
import com.example.passready.data.VisaRepository
import com.example.passready.data.model.Country
import com.example.passready.data.model.OverviewGroup
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.model.VisaRequirement
import com.example.passready.data.model.VisaRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeVisaRepository(private val error: Exception? = null) : VisaRepository {
    override suspend fun getRequirement(passportCode: String, destinationCode: String): VisaRequirement {
        error?.let { throw it }
        return VisaRequirement(
            passport = Country(passportCode, "Romania"),
            destination = Country(destinationCode, "Serbia"),
            primaryRule = VisaRule("Visa not required", VisaCategory.VisaFree, duration = "90 days"),
        )
    }

    override suspend fun getOverview(passportCode: String): List<OverviewGroup> = emptyList()

    override suspend fun getVisaColors(passportCode: String): Map<String, String> = emptyMap()
}

@OptIn(ExperimentalCoroutinesApi::class)
class RequirementsViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel(repository: VisaRepository) = RequirementsViewModel(
        savedStateHandle = SavedStateHandle(mapOf("passportCode" to "RO", "destinationCode" to "RS")),
        repository = repository,
    )

    @Test
    fun `loads the requirement for the route's countries`() {
        val state = createViewModel(FakeVisaRepository()).uiState.value

        assertTrue(state is RequirementsUiState.Success)
        val requirement = (state as RequirementsUiState.Success).requirement
        assertEquals("RS", requirement.destination.code)
        assertEquals(VisaCategory.VisaFree, requirement.primaryRule.category)
    }

    @Test
    fun `API error message is shown to the user`() {
        val repository = FakeVisaRepository(VisaApiException("No visa information found for the requested combination."))
        val state = createViewModel(repository).uiState.value

        assertEquals(
            RequirementsUiState.Error("No visa information found for the requested combination."),
            state,
        )
    }
}
