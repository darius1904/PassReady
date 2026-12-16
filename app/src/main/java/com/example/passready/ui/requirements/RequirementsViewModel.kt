package com.example.passready.ui.requirements

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passready.data.VisaRepository
import com.example.passready.data.model.VisaRequirement
import com.example.passready.data.toUserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RequirementsUiState {
    data object Loading : RequirementsUiState
    data class Error(val message: String) : RequirementsUiState
    data class Success(val requirement: VisaRequirement) : RequirementsUiState
}

@HiltViewModel
class RequirementsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: VisaRepository,
) : ViewModel() {

    // Navigation puts the route's arguments into SavedStateHandle under their property names.
    private val passportCode: String = checkNotNull(savedStateHandle["passportCode"])
    private val destinationCode: String = checkNotNull(savedStateHandle["destinationCode"])

    private val _uiState = MutableStateFlow<RequirementsUiState>(RequirementsUiState.Loading)
    val uiState: StateFlow<RequirementsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = RequirementsUiState.Loading
        viewModelScope.launch {
            _uiState.value = try {
                RequirementsUiState.Success(repository.getRequirement(passportCode, destinationCode))
            } catch (e: Exception) {
                RequirementsUiState.Error(e.toUserMessage())
            }
        }
    }
}
