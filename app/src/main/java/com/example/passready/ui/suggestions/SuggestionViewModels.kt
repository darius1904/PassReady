package com.example.passready.ui.suggestions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passready.data.CountryRepository
import com.example.passready.data.admin.AdminSession
import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.SaveResult
import com.example.passready.data.sources.SourcedRequirement
import com.example.passready.data.sources.VisaPolicyRepository
import com.example.passready.data.sources.VisaPolicyStore
import com.example.passready.data.sources.draftFor
import com.example.passready.data.sources.withDraft
import com.example.passready.data.suggestions.CurrentUser
import com.example.passready.data.suggestions.Suggestion
import com.example.passready.data.suggestions.SuggestionDraft
import com.example.passready.data.suggestions.SuggestionRepository
import com.example.passready.data.suggestions.SuggestionStatus
import com.example.passready.data.suggestions.withSuggestion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** What the app currently says for the chosen trip. */
sealed interface CurrentInfo {
    /** No trip chosen yet, or still loading. */
    data object None : CurrentInfo
    data object NoData : CurrentInfo
    data class Known(val requirement: SourcedRequirement) : CurrentInfo
}

// ======================= Profile → Suggest a change =======================

data class SuggestUiState(
    val countries: List<Country> = emptyList(),
    val draft: SuggestionDraft = SuggestionDraft(),
    val current: CurrentInfo = CurrentInfo.None,
    /** The user's own suggestions, newest first. */
    val mine: List<Suggestion> = emptyList(),
    val isSending: Boolean = false,
    /** One-off message (shown as a toast). */
    val message: String? = null,
) {
    val passport: Country? get() = countries.find { it.code == draft.passportCode }
    val destination: Country? get() = countries.find { it.code == draft.destinationCode }
    val destinations: List<Country> get() = countries.filter { it.code != draft.passportCode }
    val problems: List<String> get() = draft.problems()
    val canSend: Boolean get() = problems.isEmpty() && !isSending
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SuggestViewModel @Inject constructor(
    countryRepository: CountryRepository,
    policies: VisaPolicyRepository,
    private val suggestions: SuggestionRepository,
    user: CurrentUser,
) : ViewModel() {

    private val countries = countryRepository.getCountries()
    private val draft = MutableStateFlow(SuggestionDraft())
    private val isSending = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    /** Follows the chosen trip: a new trip starts a new lookup. */
    private val current: Flow<CurrentInfo> = draft
        .map { it.passportCode to it.destinationCode }
        .flatMapLatest { (passport, destination) ->
            if (passport == null || destination == null) {
                flowOf(CurrentInfo.None)
            } else {
                policies.observeRequirement(passport, destination)
                    .map { requirement ->
                        if (requirement == null || requirement.options.isEmpty()) CurrentInfo.NoData
                        else CurrentInfo.Known(requirement)
                    }
                    .onStart { emit(CurrentInfo.None) }
            }
        }

    /** Live: the status changes as soon as the admin approves or rejects. */
    private val mine: Flow<List<Suggestion>> = user.observeUid()
        .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else suggestions.observeBy(uid) }
        .catch { emit(emptyList()) }

    val uiState: StateFlow<SuggestUiState> =
        combine(draft, current, mine, isSending, message) { draft, current, mine, sending, msg ->
            SuggestUiState(countries, draft, current, mine, sending, msg)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SuggestUiState(countries = countries))

    fun onPassportSelected(country: Country?) = draft.update {
        it.copy(
            passportCode = country?.code,
            destinationCode = it.destinationCode.takeIf { code -> code != country?.code },
        )
    }

    fun onDestinationSelected(country: Country?) = draft.update { it.copy(destinationCode = country?.code) }
    fun onCategorySelected(category: VisaCategory?) = draft.update { it.copy(category = category) }
    fun onDurationChanged(text: String) = draft.update { it.copy(duration = text) }
    fun onSourceChanged(text: String) = draft.update { it.copy(sourceUrl = text) }
    fun onCommentChanged(text: String) = draft.update { it.copy(comment = text.take(SuggestionDraft.MAX_COMMENT)) }

    fun send() {
        val toSend = draft.value
        if (toSend.problems().isNotEmpty() || isSending.value) return
        isSending.value = true
        viewModelScope.launch {
            try {
                suggestions.submit(toSend)
                // Keep the trip, clear what was suggested, so a second suggestion is quick.
                draft.value = SuggestionDraft(passportCode = toSend.passportCode, destinationCode = toSend.destinationCode)
                message.value = "Thanks! The admin will review your suggestion."
            } catch (e: IOException) {
                message.value = e.message ?: "Couldn't send it. Try again."
            } finally {
                isSending.value = false
            }
        }
    }

    fun onMessageShown() {
        message.value = null
    }
}

// ======================= More → Suggestions (admin) =======================

sealed interface ReviewUiState {
    data object Loading : ReviewUiState
    data class Error(val message: String) : ReviewUiState
    data class Loaded(val items: List<ReviewItem>) : ReviewUiState {
        val pendingCount: Int get() = items.count { it.suggestion.status == SuggestionStatus.Pending }
    }
}

/** One suggestion, with the countries resolved and what the data says now. */
data class ReviewItem(
    val suggestion: Suggestion,
    val passport: Country,
    val destination: Country,
    val current: SourcedRequirement?,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReviewSuggestionsViewModel @Inject constructor(
    countryRepository: CountryRepository,
    private val suggestions: SuggestionRepository,
    private val policies: VisaPolicyRepository,
    private val store: VisaPolicyStore,
    session: AdminSession,
) : ViewModel() {

    private val countries = countryRepository.getCountries()
    val isAdmin: StateFlow<Boolean> = session.isAdmin

    /** Ids being approved or rejected right now (their buttons show a spinner). */
    private val busy = MutableStateFlow<Set<String>>(emptySet())
    val busyIds: StateFlow<Set<String>> = busy

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val uiState: StateFlow<ReviewUiState> = session.isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf(ReviewUiState.Error("Log in as admin to review suggestions."))
            } else {
                suggestions.observeAll()
                    .flatMapLatest { list -> withCurrentData(list) }
                    .catch { emit(ReviewUiState.Error(it.message ?: "Couldn't load the suggestions.")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReviewUiState.Loading)

    /** Adds what the data says now for each trip; updates when the data changes (e.g. after approving). */
    private fun withCurrentData(list: List<Suggestion>): Flow<ReviewUiState> {
        if (list.isEmpty()) return flowOf(ReviewUiState.Loaded(emptyList()))
        val items = list.map { s ->
            policies.observeRequirement(s.passportCode, s.destinationCode).map { current ->
                ReviewItem(s, countryFor(s.passportCode), countryFor(s.destinationCode), current)
            }
        }
        return combine(items) { ReviewUiState.Loaded(it.toList()) }
    }

    /** Applies the suggestion to the data (for every phone), then marks it approved. */
    fun approve(suggestion: Suggestion) = act(suggestion) {
        val result = if (suggestion.changesData) {
            val passport = countryFor(suggestion.passportCode)
            val destination = countryFor(suggestion.destinationCode)
            store.update { data ->
                val draft = data.draftFor(destination.code, passport.code, countries).withSuggestion(suggestion)
                data.withDraft(destination, passport, draft, countries)
            }
        } else {
            null // only a comment: nothing to change in the data
        }
        suggestions.setStatus(suggestion.id, SuggestionStatus.Approved)
        when (result) {
            null, SaveResult.SavedToCloud -> "Approved."
            SaveResult.WaitingForInternet -> "Approved. The change is sent when the phone is back online."
            SaveResult.SavedOnPhone -> "Approved, but saved on this phone only (Firebase has no data yet)."
        }
    }

    /** Marks it approved without touching the data (after editing it by hand in the editor). */
    fun markApproved(suggestion: Suggestion) = act(suggestion) {
        suggestions.setStatus(suggestion.id, SuggestionStatus.Approved)
        "Marked as approved."
    }

    fun reject(suggestion: Suggestion) = act(suggestion) {
        suggestions.setStatus(suggestion.id, SuggestionStatus.Rejected)
        "Rejected."
    }

    private fun act(suggestion: Suggestion, action: suspend () -> String) {
        if (suggestion.id in busy.value) return
        busy.update { it + suggestion.id }
        viewModelScope.launch {
            _message.value = try {
                action()
            } catch (e: IOException) {
                e.message ?: "Something went wrong. Try again."
            } finally {
                busy.update { it - suggestion.id }
            }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    private fun countryFor(code: String) = countries.firstOrNull { it.code == code } ?: Country(code, code)
}
