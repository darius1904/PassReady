package com.example.passready.ui.sources

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passready.data.CountryRepository
import com.example.passready.data.model.Country
import com.example.passready.data.sources.SourcedRequirement
import com.example.passready.data.sources.VisaPolicyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import javax.inject.Inject

// ---------- Form screen: pick passport + destination ----------

data class SourcesFormState(
    val countries: List<Country> = emptyList(),
    val passport: Country? = null,
    val destination: Country? = null,
    /** Destinations the JSON file has data for (shown as a hint). */
    val availableDestinations: List<Country> = emptyList(),
) {
    val destinations: List<Country> get() = countries.filter { it.code != passport?.code }
    val canSubmit: Boolean get() = passport != null && destination != null
}

@HiltViewModel
class SourcesFormViewModel @Inject constructor(
    countryRepository: CountryRepository,
    private val policies: VisaPolicyRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val countries = countryRepository.getCountries()
    private val passportCode = savedStateHandle.getStateFlow<String?>(KEY_PASSPORT, null)
    private val destinationCode = savedStateHandle.getStateFlow<String?>(KEY_DESTINATION, null)
    /** Updates live when the admin adds or deletes a destination. */
    private val available = policies.observeAvailableDestinations()
        .map { codes -> countries.filter { it.code in codes } }
        .onStart { emit(emptyList()) }

    val uiState: StateFlow<SourcesFormState> =
        combine(passportCode, destinationCode, available) { passport, destination, availableList ->
            val selectedPassport = countries.find { it.code == passport }
                ?: countries.find { it.code == Locale.getDefault().country }
            SourcesFormState(
                countries = countries,
                passport = selectedPassport,
                destination = countries.find { it.code == destination && it.code != selectedPassport?.code },
                availableDestinations = availableList,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SourcesFormState(countries = countries))

    fun onPassportSelected(country: Country) {
        savedStateHandle[KEY_PASSPORT] = country.code
        if (destinationCode.value == country.code) savedStateHandle[KEY_DESTINATION] = null
    }

    fun onDestinationSelected(country: Country?) {
        savedStateHandle[KEY_DESTINATION] = country?.code
    }

    private companion object {
        const val KEY_PASSPORT = "sourcesPassport"
        const val KEY_DESTINATION = "sourcesDestination"
    }
}

// ---------- Result screen ----------

sealed interface SourcesResultState {
    data object Loading : SourcesResultState
    /** The file has no data for this destination yet. */
    data class NoData(val destination: Country, val available: List<Country>) : SourcesResultState
    data class Success(val requirement: SourcedRequirement) : SourcesResultState
}

@HiltViewModel
class SourcesResultViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    countryRepository: CountryRepository,
    private val policies: VisaPolicyRepository,
) : ViewModel() {

    // Navigation puts the route's arguments into SavedStateHandle under their property names.
    private val passportCode: String = checkNotNull(savedStateHandle["passportCode"])
    private val destinationCode: String = checkNotNull(savedStateHandle["destinationCode"])
    private val countries = countryRepository.getCountries()

    /** Redraws by itself when the data changes (e.g. the admin edits this trip on another phone). */
    val uiState: StateFlow<SourcesResultState> =
        combine(
            policies.observeRequirement(passportCode, destinationCode),
            policies.observeAvailableDestinations(),
        ) { requirement, codes ->
            if (requirement != null) {
                SourcesResultState.Success(requirement)
            } else {
                SourcesResultState.NoData(
                    destination = countries.first { it.code == destinationCode },
                    available = countries.filter { it.code in codes },
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SourcesResultState.Loading)
}
