package com.example.passready.ui.admin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passready.data.CountryRepository
import com.example.passready.data.admin.AdminSession
import com.example.passready.data.model.Country
import com.example.passready.data.sources.CloudState
import com.example.passready.data.sources.FormDraft
import com.example.passready.data.sources.PolicyDraft
import com.example.passready.data.sources.RuleDraft
import com.example.passready.data.sources.SaveResult
import com.example.passready.data.sources.VisaPolicyRepository
import com.example.passready.data.sources.VisaPolicyStore
import com.example.passready.data.sources.draftFor
import com.example.passready.data.sources.withDraft
import com.example.passready.data.sources.withoutDestination
import com.example.passready.data.suggestions.SuggestionRepository
import com.example.passready.data.suggestions.SuggestionStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import javax.inject.Inject

// ======================= Admin panel (More tab) =======================

data class AdminPanelState(
    val isAdmin: Boolean = false,
    val countries: List<Country> = emptyList(),
    val passport: Country? = null,
    val destination: Country? = null,
    /** Destinations that already have data. */
    val withData: List<Country> = emptyList(),
    /** true when the data was edited on this phone (not the bundled file). */
    val isEdited: Boolean = false,
    /** What Firebase holds. */
    val cloud: CloudState = CloudState.Connecting,
    /** true while uploading to Firebase. */
    val isUploading: Boolean = false,
    /** One-off message (shown as a toast). */
    val message: String? = null,
    /** Users' suggestions waiting for review. */
    val pendingSuggestions: Int = 0,
) {
    val isLive: Boolean get() = cloud is CloudState.Live
    val destinations: List<Country> get() = countries.filter { it.code != passport?.code }
    val canEdit: Boolean get() = passport != null && destination != null
    val destinationHasData: Boolean get() = destination != null && withData.any { it.code == destination.code }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AdminPanelViewModel @Inject constructor(
    private val session: AdminSession,
    countryRepository: CountryRepository,
    private val store: VisaPolicyStore,
    private val policies: VisaPolicyRepository,
    suggestions: SuggestionRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val countries = countryRepository.getCountries()
    private val passportCode = savedStateHandle.getStateFlow<String?>(KEY_PASSPORT, null)
    private val destinationCode = savedStateHandle.getStateFlow<String?>(KEY_DESTINATION, null)
    private val isUploading = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    /** The data's state, updated live (also by edits made on other phones). */
    private val dataInfo = combine(
        policies.observeAvailableDestinations()
            .map { codes -> countries.filter { it.code in codes } }
            .onStart { emit(emptyList()) },
        store.isEdited,
        store.cloudState,
        isUploading,
        message,
    ) { withData, edited, cloud, uploading, msg ->
        AdminPanelState(withData = withData, isEdited = edited, cloud = cloud, isUploading = uploading, message = msg)
    }

    /** Live count; only the admin may read suggestions. */
    private val pendingSuggestions = session.isAdmin.flatMapLatest { admin ->
        if (!admin) {
            flowOf(0)
        } else {
            suggestions.observeAll()
                .map { list -> list.count { it.status == SuggestionStatus.Pending } }
                .catch { emit(0) }
        }
    }

    val uiState: StateFlow<AdminPanelState> =
        combine(session.isAdmin, passportCode, destinationCode, dataInfo, pendingSuggestions) { isAdmin, passport, destination, data, pending ->
            data.copy(
                pendingSuggestions = pending,
                isAdmin = isAdmin,
                countries = countries,
                passport = countries.find { it.code == passport },
                destination = countries.find { it.code == destination && it.code != passport },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminPanelState(countries = countries))

    fun onPassportSelected(country: Country?) {
        savedStateHandle[KEY_PASSPORT] = country?.code
        if (country?.code == destinationCode.value) savedStateHandle[KEY_DESTINATION] = null
    }

    fun onDestinationSelected(country: Country?) {
        savedStateHandle[KEY_DESTINATION] = country?.code
    }

    fun logout() = session.logout()

    /** Without Firebase data: drops this phone's edits. With it: puts the bundled data back in Firebase. */
    fun resetToOriginal() {
        if (uiState.value.isLive) {
            sendToCloud("Original data restored for every phone.") { store.resetCloudToBundled() }
        } else {
            viewModelScope.launch { store.resetToBundled() }
        }
    }

    /** Copies this phone's data to Firebase, so every phone reads it from there. */
    fun uploadToCloud() = sendToCloud("Uploaded. Every phone now reads the data from Firebase.") { store.uploadToCloud() }

    private fun sendToCloud(doneMessage: String, send: suspend () -> Boolean) {
        if (isUploading.value) return
        isUploading.value = true
        viewModelScope.launch {
            message.value = try {
                if (send()) doneMessage else "Not confirmed by Firebase yet (no internet?). It is sent automatically when the connection is back."
            } catch (e: IOException) {
                e.message ?: "Couldn't reach Firebase."
            } finally {
                isUploading.value = false
            }
        }
    }

    fun onMessageShown() {
        message.value = null
    }

    /** Writes the data to a file, then hands it to [onReady] (the screen shares it). */
    fun export(onReady: (File) -> Unit) {
        viewModelScope.launch { onReady(store.exportFile()) }
    }

    private companion object {
        const val KEY_PASSPORT = "adminPassport"
        const val KEY_DESTINATION = "adminDestination"
    }
}

// ======================= Editor for one passport + destination =======================

data class PolicyEditorState(
    val passport: Country,
    val destination: Country,
    /** null while loading. */
    val draft: PolicyDraft? = null,
    /** What's saved, to know if there are unsaved changes. */
    val original: PolicyDraft? = null,
    val isSaving: Boolean = false,
    /** One-off message (shown as a toast). */
    val message: String? = null,
    /** true after the destination was deleted: the screen should close. */
    val closed: Boolean = false,
) {
    val hasChanges: Boolean get() = draft != null && draft != original
    val problems: List<String> get() = draft?.problems().orEmpty()
    val canSave: Boolean get() = hasChanges && problems.isEmpty() && !isSaving
}

/** Everything the editor screen can do. The ViewModel implements it; previews use a no-op. */
interface PolicyEditorActions {
    fun updateRule(index: Int, rule: RuleDraft)
    fun addRule()
    fun removeRule(index: Int)
    fun updateSource(index: Int, url: String)
    fun addSource()
    fun removeSource(index: Int)
    fun updateForm(index: Int, form: FormDraft)
    fun addForm()
    fun removeForm(index: Int)
    fun updateWikipedia(url: String)
    fun save()
    fun discardChanges()
    fun deleteDestination()
}

@HiltViewModel
class PolicyEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    countryRepository: CountryRepository,
    private val store: VisaPolicyStore,
    session: AdminSession,
) : ViewModel(), PolicyEditorActions {

    private val countries = countryRepository.getCountries()
    // Navigation puts the route's arguments into SavedStateHandle under their property names.
    private val passportCode: String = checkNotNull(savedStateHandle["passportCode"])
    private val destinationCode: String = checkNotNull(savedStateHandle["destinationCode"])

    val isAdmin: StateFlow<Boolean> = session.isAdmin

    private val _uiState = MutableStateFlow(
        PolicyEditorState(passport = countryFor(passportCode), destination = countryFor(destinationCode))
    )
    val uiState: StateFlow<PolicyEditorState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val draft = store.policies().draftFor(destinationCode, passportCode, countries)
        _uiState.update { it.copy(draft = draft, original = draft) }
    }

    private fun edit(change: (PolicyDraft) -> PolicyDraft) =
        _uiState.update { state -> state.draft?.let { state.copy(draft = change(it)) } ?: state }

    override fun updateRule(index: Int, rule: RuleDraft) = edit { it.copy(rules = it.rules.replaced(index, rule)) }
    override fun addRule() = edit { it.copy(rules = it.rules + RuleDraft()) }
    override fun removeRule(index: Int) = edit { it.copy(rules = it.rules.without(index)) }

    override fun updateSource(index: Int, url: String) = edit { it.copy(officialSources = it.officialSources.replaced(index, url)) }
    override fun addSource() = edit { it.copy(officialSources = it.officialSources + "https://") }
    override fun removeSource(index: Int) = edit { it.copy(officialSources = it.officialSources.without(index)) }

    override fun updateForm(index: Int, form: FormDraft) = edit { it.copy(forms = it.forms.replaced(index, form)) }
    override fun addForm() = edit { it.copy(forms = it.forms + FormDraft(url = "https://")) }
    override fun removeForm(index: Int) = edit { it.copy(forms = it.forms.without(index)) }

    override fun updateWikipedia(url: String) = edit { it.copy(wikipedia = url) }

    override fun discardChanges() = _uiState.update { it.copy(draft = it.original) }

    override fun save() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (!state.canSave) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val result = store.update { it.withDraft(state.destination, state.passport, draft, countries) }
                load() // re-read so the form shows exactly what was stored
                _uiState.update { it.copy(isSaving = false, message = result.toMessage("Saved")) }
            } catch (e: IOException) {
                _uiState.update { it.copy(isSaving = false, message = "Couldn't save: ${e.message}") }
            }
        }
    }

    override fun deleteDestination() {
        viewModelScope.launch {
            try {
                val result = store.update { it.withoutDestination(destinationCode, countries) }
                _uiState.update { it.copy(message = result.toMessage("${it.destination.name} removed"), closed = true) }
            } catch (e: IOException) {
                _uiState.update { it.copy(message = "Couldn't delete: ${e.message}") }
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }

    private fun countryFor(code: String) = countries.firstOrNull { it.code == code } ?: Country(code, code)
}

private fun SaveResult.toMessage(done: String): String = when (this) {
    SaveResult.SavedToCloud -> "$done. Every phone gets the change."
    SaveResult.WaitingForInternet -> "$done on this phone. It is sent to Firebase automatically when the connection is back."
    SaveResult.SavedOnPhone -> "$done on this phone only. Upload to Firebase from the More tab to share it."
}

private fun <T> List<T>.replaced(index: Int, value: T): List<T> = toMutableList().also { it[index] = value }
private fun <T> List<T>.without(index: Int): List<T> = filterIndexed { i, _ -> i != index }
