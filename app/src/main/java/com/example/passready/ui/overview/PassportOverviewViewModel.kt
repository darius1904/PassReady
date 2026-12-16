package com.example.passready.ui.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passready.data.CountryRepository
import com.example.passready.data.VisaRepository
import com.example.passready.data.model.Country
import com.example.passready.data.model.OverviewGroup
import com.example.passready.data.toUserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface OverviewUiState {
    data object Loading : OverviewUiState
    data class Error(val message: String) : OverviewUiState
    data class Success(val groups: List<OverviewGroup>) : OverviewUiState
}

@HiltViewModel
class PassportOverviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    countries: CountryRepository,
    private val repository: VisaRepository,
) : ViewModel() {

    private val passportCode: String = checkNotNull(savedStateHandle["passportCode"])
    val passport: Country = countries.getCountries().find { it.code == passportCode }
        ?: Country(passportCode, passportCode)

    private val _uiState = MutableStateFlow<OverviewUiState>(OverviewUiState.Loading)
    val uiState: StateFlow<OverviewUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = OverviewUiState.Loading
        viewModelScope.launch {
            _uiState.value = try {
                OverviewUiState.Success(repository.getOverview(passportCode))
            } catch (e: Exception) {
                OverviewUiState.Error(e.toUserMessage())
            }
        }
    }
}
