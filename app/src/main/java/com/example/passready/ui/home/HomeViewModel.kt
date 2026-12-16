package com.example.passready.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passready.data.CountryRepository
import com.example.passready.data.model.Country
import com.example.passready.di.RAPIDAPI_KEY
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import javax.inject.Inject
import javax.inject.Named

data class HomeUiState(
    val countries: List<Country> = emptyList(),
    val passport: Country? = null,
    val destination: Country? = null,
    val showMissingKeyDialog: Boolean = false,
) {
    /** A destination can't be the same country as the passport. */
    val destinations: List<Country> get() = countries.filter { it.code != passport?.code }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: CountryRepository,
    private val savedStateHandle: SavedStateHandle,
    @Named(RAPIDAPI_KEY) private val apiKey: String,
) : ViewModel() {

    private val countries = repository.getCountries()

    // Stored in SavedStateHandle so the choice survives rotation and process death.
    private val passportCode = savedStateHandle.getStateFlow<String?>(KEY_PASSPORT, null)
    private val destinationCode = savedStateHandle.getStateFlow<String?>(KEY_DESTINATION, null)
    private val showMissingKeyDialog = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> =
        combine(passportCode, destinationCode, showMissingKeyDialog) { passport, destination, dialog ->
            buildState(passport, destination, dialog)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildState(passportCode.value, destinationCode.value, false),
        )

    private fun buildState(passport: String?, destination: String?, dialog: Boolean): HomeUiState {
        // No choice yet? Pre-select the country the phone is set to.
        val selectedPassport = countries.find { it.code == passport }
            ?: countries.find { it.code == Locale.getDefault().country }
        return HomeUiState(
            countries = countries,
            passport = selectedPassport,
            destination = countries.find { it.code == destination && it.code != selectedPassport?.code },
            showMissingKeyDialog = dialog,
        )
    }

    fun onPassportSelected(country: Country) {
        savedStateHandle[KEY_PASSPORT] = country.code
        if (destinationCode.value == country.code) savedStateHandle[KEY_DESTINATION] = null
    }

    fun onDestinationSelected(country: Country?) {
        savedStateHandle[KEY_DESTINATION] = country?.code
    }

    /** The API key is only needed here: without it we explain how to add one instead of navigating. */
    fun onViewRequirements(navigate: (passportCode: String, destinationCode: String?) -> Unit) {
        val state = uiState.value
        val passport = state.passport ?: return
        if (apiKey.isBlank()) {
            showMissingKeyDialog.value = true
        } else {
            navigate(passport.code, state.destination?.code)
        }
    }

    fun onDismissMissingKeyDialog() {
        showMissingKeyDialog.value = false
    }

    private companion object {
        const val KEY_PASSPORT = "passport"
        const val KEY_DESTINATION = "destination"
    }
}
