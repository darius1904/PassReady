package com.example.passready.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passready.data.CountryRepository
import com.example.passready.data.location.LocationException
import com.example.passready.data.location.LocationRepository
import com.example.passready.data.VisaRepository
import com.example.passready.data.map.WorldMap
import com.example.passready.data.map.WorldMapRepository
import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.VisaPolicyRepository
import com.example.passready.data.toUserMessage
import com.example.passready.di.RAPIDAPI_KEY
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

sealed interface MapUiState {
    data object Loading : MapUiState
    data class Error(val message: String) : MapUiState
    data class Success(
        val map: WorldMap,
        /** The tapped country, or null when nothing is selected. */
        val selected: Country? = null,
    ) : MapUiState
}

/**
 * What the map shows for one country. Colours follow the app's visa colours:
 * green visa-free, blue eTA, light blue eVisa, yellow visa on arrival, red visa required.
 */
enum class MapStatus(val label: String, val category: VisaCategory) {
    VisaFree("Visa-free", VisaCategory.VisaFree),
    Eta("eTA", VisaCategory.Eta),
    EVisa("eVisa", VisaCategory.EVisa),
    VisaOnArrival("Visa on arrival", VisaCategory.VisaOnArrival),
    /** The visa API's "blue" mixes both, so it can't be split. */
    EVisaOrOnArrival("eVisa / on arrival", VisaCategory.EVisa),
    VisaRequired("Visa required", VisaCategory.VisaRequired);

    companion object {
        /** The visa map API's four colours. */
        fun fromApiColor(name: String): MapStatus? = when (name) {
            "green" -> VisaFree
            "yellow" -> Eta
            "blue" -> EVisaOrOnArrival
            "red" -> VisaRequired
            else -> null
        }

        /** A category from the official-sources file. */
        fun fromCategory(category: VisaCategory): MapStatus? = when (category) {
            VisaCategory.VisaFree -> VisaFree
            VisaCategory.Eta -> Eta
            VisaCategory.EVisa -> EVisa
            VisaCategory.VisaOnArrival -> VisaOnArrival
            VisaCategory.VisaRequired, VisaCategory.NotAdmitted -> VisaRequired
            VisaCategory.Other -> null
        }
    }
}

/** The "use my location" pin next to the passport field. */
sealed interface LocateState {
    data object Idle : LocateState
    data object Locating : LocateState
    /** [canOpenSettings]: the permission was refused, so offer a shortcut to the app's settings. */
    data class Failed(val message: String, val canOpenSettings: Boolean = false) : LocateState
}

/** Where the map's colours come from. */
enum class ColorSource { VisaApi, Sources }

sealed interface ColoringState {
    /** Plain gray map. */
    data object None : ColoringState
    data class Loading(val source: ColorSource) : ColoringState
    data class Colored(
        val source: ColorSource,
        val passportCode: String,
        val colors: Map<String, MapStatus>,
        /** Finer labels for some countries, e.g. Australia: "eVisitor only". */
        val labels: Map<String, String> = emptyMap(),
    ) : ColoringState
    data class Message(val text: String) : ColoringState
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val repository: WorldMapRepository,
    countryRepository: CountryRepository,
    private val visaRepository: VisaRepository,
    private val policyRepository: VisaPolicyRepository,
    private val locationRepository: LocationRepository,
    @Named(RAPIDAPI_KEY) private val apiKey: String,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Countries you can pick as your passport (bundled list, no API call). */
    val countries: List<Country> = countryRepository.getCountries()
    private val apiCountries = countries.associateBy { it.code }

    /** null while loading, then the map or the error. */
    private val mapResult = MutableStateFlow<Result<WorldMap>?>(null)
    private val selectedCode = savedStateHandle.getStateFlow<String?>(KEY_SELECTED, null)
    private val passportCode = savedStateHandle.getStateFlow<String?>(KEY_PASSPORT, null)

    /** The passport added on the map screen. */
    val passport: StateFlow<Country?> = passportCode
        .map { code -> code?.let { apiCountries[it] } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), passportCode.value?.let { apiCountries[it] })

    private val _coloring = MutableStateFlow<ColoringState>(ColoringState.None)
    val coloring: StateFlow<ColoringState> = _coloring.asStateFlow()
    private var coloringJob: Job? = null

    private val _locate = MutableStateFlow<LocateState>(LocateState.Idle)
    val locate: StateFlow<LocateState> = _locate.asStateFlow()

    val uiState: StateFlow<MapUiState> = combine(mapResult, selectedCode) { result, code ->
        when {
            result == null -> MapUiState.Loading
            result.isFailure -> MapUiState.Error("Couldn't load the map.")
            else -> {
                val map = result.getOrThrow()
                MapUiState.Success(map, selected = code?.let { countryFor(map, it) })
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState.Loading)

    init {
        load()
    }

    fun load() {
        mapResult.value = null
        viewModelScope.launch {
            mapResult.value = runCatching { repository.getWorldMap() }
        }
    }

    /** Tapping the same country again, or the sea (null), clears the selection. */
    fun onCountryTapped(code: String?) {
        savedStateHandle[KEY_SELECTED] = if (code == null || code == selectedCode.value) null else code
    }

    fun onPassportSelected(country: Country?) {
        _locate.value = LocateState.Idle
        if (country?.code == passportCode.value) return
        savedStateHandle[KEY_PASSPORT] = country?.code
        // Colours belong to the old passport, so go back to a gray map.
        coloringJob?.cancel()
        _coloring.value = ColoringState.None
    }

    /** One request to the visa map API, then colour the map. */
    fun colorWithVisaApi() {
        val passport = passportCode.value ?: return
        if (apiKey.isBlank()) {
            _coloring.value = ColoringState.Message("Add RAPIDAPI_KEY to local.properties to colour the map.")
            return
        }
        coloringJob?.cancel()
        _coloring.value = ColoringState.Loading(ColorSource.VisaApi)
        coloringJob = viewModelScope.launch {
            _coloring.value = try {
                val colors = visaRepository.getVisaColors(passport)
                    .mapNotNull { (code, name) -> MapStatus.fromApiColor(name)?.let { code to it } }
                    .toMap()
                ColoringState.Colored(ColorSource.VisaApi, passport, colors)
            } catch (e: Exception) {
                ColoringState.Message(e.toUserMessage())
            }
        }
    }

    /** Colour from the sources data (Firebase, or the bundled file offline). No API key. Missing destinations stay gray. */
    fun colorWithSources() {
        val passport = passportCode.value ?: return
        coloringJob?.cancel()
        _coloring.value = ColoringState.Loading(ColorSource.Sources)
        coloringJob = viewModelScope.launch {
            // Keeps listening, so the colours change by themselves when the admin edits the data.
            policyRepository.observeEasiestOptionsFor(passport).collect { options ->
                val colors = options
                    .mapNotNull { (code, group) -> MapStatus.fromCategory(group.category)?.let { code to it } }
                    .toMap()
                val labels = options.mapNotNull { (code, group) -> group.name?.let { code to it } }.toMap()
                _coloring.value = if (colors.isEmpty()) {
                    ColoringState.Message("The sources don't mention this passport yet.")
                } else {
                    ColoringState.Colored(ColorSource.Sources, passport, colors, labels)
                }
            }
        }
    }

    /** Called once the location permission is granted: pick the country you're in as your passport. */
    fun locateMe() {
        if (_locate.value == LocateState.Locating) return
        _locate.value = LocateState.Locating
        viewModelScope.launch {
            _locate.value = try {
                val code = locationRepository.currentCountryCode()
                val country = apiCountries[code] ?: throw LocationException("Your country isn't in the passport list.")
                onPassportSelected(country)
                savedStateHandle[KEY_SELECTED] = code // also highlight it on the map
                LocateState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: LocationException) {
                LocateState.Failed(e.message ?: "Couldn't find your location.")
            } catch (e: Exception) {
                LocateState.Failed("Couldn't find your location. Try again.")
            }
        }
    }

    fun onLocationPermissionDenied() {
        _locate.value = LocateState.Failed(
            "Location permission denied. Allow it in Settings, or pick your passport from the list.",
            canOpenSettings = true,
        )
    }

    fun clearColors() {
        coloringJob?.cancel()
        _coloring.value = ColoringState.None
    }

    fun clearSelection() {
        savedStateHandle[KEY_SELECTED] = null
    }

    /** Prefer the visa API's name (same as the rest of the app); fall back to the map's name. */
    private fun countryFor(map: WorldMap, code: String): Country =
        apiCountries[code] ?: Country(code, map.countries.firstOrNull { it.code == code }?.name ?: code)

    private companion object {
        const val KEY_SELECTED = "selectedCountry"
        const val KEY_PASSPORT = "mapPassport"
    }
}
