package com.example.passready.ui.map

import androidx.lifecycle.SavedStateHandle
import com.example.passready.data.CountryRepository
import com.example.passready.data.VisaRepository
import com.example.passready.data.location.LocationRepository
import com.example.passready.data.map.WorldMap
import com.example.passready.data.map.WorldMapRepository
import com.example.passready.data.model.Country
import com.example.passready.data.model.OverviewGroup
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.model.VisaRequirement
import com.example.passready.data.sources.PolicyGroup
import com.example.passready.data.sources.SourcedRequirement
import com.example.passready.data.sources.VisaPolicyRepository
import com.example.passready.data.remote.VisaMapResponse
import com.example.passready.data.toColorMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The real answer for a Vietnamese passport, as returned by /v2/visa/map. */
private val VIETNAM_MAP_JSON = """
{"data":{"passport":"VN","colors":{
"red":"AD,AE,AO,AR,AT,AU,AW,BA,BD,BE,BG,BL,BM,BO,BR,BS,BZ,CA,CF,CG,CH,CM,CN,CR,CV,CW,CY,CZ,DE,DK,DO,DZ,EC,EE,ER,ES,FI,FJ,FR,GB,GD,GI,GM,GP,GR,GT,GY,HN,HR,HU,IE,IL,IS,IT,JM,KI,KP,KR,KW,KY,LB,LI,LS,LT,LU,LV,MC,MD,ME,MF,MK,ML,MO,MQ,MT,MX,NE,NL,NO,NR,OM,PE,PL,PT,RO,RS,SA,SD,SE,SI,SK,SM,SN,SO,SX,SY,SZ,TC,TN,TO,TW,UA,US,UY,VA,VE,VG,VN,XK,YE,ZA",
"blue":"AF,AG,AI,AL,AM,AZ,BF,BH,BI,BJ,BT,BW,CD,CO,CU,DJ,EG,ET,GA,GE,GH,GN,GQ,GW,HK,IN,IQ,JO,JP,KM,KN,LC,LR,LY,MA,MG,MH,MR,MS,MU,MV,MW,MZ,NA,NG,NI,NP,NZ,PG,PK,PW,PY,QA,SB,SL,SS,ST,SV,TD,TG,TJ,TL,TM,TR,TT,TV,TZ,UG,UZ,VU,WS,ZM,ZW",
"green":"BB,BN,BY,CL,DM,FM,HT,ID,IR,KG,KH,KZ,LA,MM,MN,MY,PA,PH,PS,RU,RW,SG,SR,TH,VC",
"yellow":"CI,KE,LK,SC"}},
"meta":{"version":"2.0","language":"en","generated_at":"2026-11-17T23:03:37+00:00"}}
"""

private class FakeVisaRepository : VisaRepository {
    var colorRequests = 0
    override suspend fun getRequirement(passportCode: String, destinationCode: String): VisaRequirement = error("unused")
    override suspend fun getOverview(passportCode: String): List<OverviewGroup> = emptyList()
    override suspend fun getVisaColors(passportCode: String): Map<String, String> {
        colorRequests++
        return Json { ignoreUnknownKeys = true }.decodeFromString<VisaMapResponse>(VIETNAM_MAP_JSON).data!!.toColorMap()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {

    private val vietnam = Country("VN", "Viet Nam")
    private val visa = FakeVisaRepository()
    private val policies = object : VisaPolicyRepository {
        override fun observeAvailableDestinations() = flowOf(setOf("AF", "AL", "AU"))
        override fun observeEasiestOptionsFor(passportCode: String) = flowOf(mapOf(
            "AF" to PolicyGroup(VisaCategory.EVisa, durationOfStay = null, passportCodes = setOf("VN")),
            "AL" to PolicyGroup(VisaCategory.VisaFree, durationOfStay = null, passportCodes = setOf("VN")),
            "AU" to PolicyGroup(VisaCategory.Eta, name = "eVisitor only", durationOfStay = null, passportCodes = setOf("VN")),
        ))
        override fun observeRequirement(passportCode: String, destinationCode: String) = flowOf<SourcedRequirement?>(null)
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel(apiKey: String = "test-key", handle: SavedStateHandle = SavedStateHandle()) = MapViewModel(
        repository = object : WorldMapRepository {
            override suspend fun getWorldMap() = WorldMap(emptyList())
        },
        countryRepository = object : CountryRepository {
            override fun getCountries() = listOf(vietnam, Country("TH", "Thailand"))
        },
        visaRepository = visa,
        policyRepository = policies,
        locationRepository = object : LocationRepository {
            override suspend fun currentCountryCode() = "TH"
        },
        apiKey = apiKey,
        savedStateHandle = handle,
    )

    @Test
    fun `Visa API button colours every country from one request`() {
        val viewModel = createViewModel()
        viewModel.onPassportSelected(vietnam)
        viewModel.colorWithVisaApi()

        val state = viewModel.coloring.value as ColoringState.Colored
        assertEquals(1, visa.colorRequests)
        assertEquals(MapStatus.VisaFree, state.colors["TH"])
        assertEquals(MapStatus.Eta, state.colors["KE"])
        assertEquals(MapStatus.EVisaOrOnArrival, state.colors["JP"])
        assertEquals(MapStatus.VisaRequired, state.colors["DE"])
        assertEquals(213, state.colors.size)
    }

    @Test
    fun `Sources button colours only the destinations in the file, with the app colours`() {
        val viewModel = createViewModel(apiKey = "")   // no key needed
        viewModel.onPassportSelected(vietnam)
        viewModel.colorWithSources()

        val state = viewModel.coloring.value as ColoringState.Colored
        assertEquals(ColorSource.Sources, state.source)
        assertEquals(MapStatus.EVisa, state.colors["AF"])
        assertEquals(MapStatus.VisaFree, state.colors["AL"])
        assertEquals(MapStatus.Eta, state.colors["AU"])
        assertEquals("eVisitor only", state.labels["AU"])
        assertEquals(null, state.colors["DE"])          // not in the file -> stays gray
        assertEquals(0, visa.colorRequests)              // never touches the API
    }

    @Test
    fun `location pin picks the country you are in as passport`() {
        val handle = SavedStateHandle()
        val viewModel = createViewModel(handle = handle)
        viewModel.locateMe()

        assertEquals("TH", handle.get<String>("mapPassport"))      // passport set
        assertEquals("TH", handle.get<String>("selectedCountry"))  // and highlighted on the map
        assertEquals(LocateState.Idle, viewModel.locate.value)
    }

    @Test
    fun `without an API key no request is made`() {
        val viewModel = createViewModel(apiKey = "")
        viewModel.onPassportSelected(vietnam)
        viewModel.colorWithVisaApi()

        assertEquals(0, visa.colorRequests)
        assertTrue(viewModel.coloring.value is ColoringState.Message)
    }

    @Test
    fun `changing passport clears the old colours`() {
        val viewModel = createViewModel()
        viewModel.onPassportSelected(vietnam)
        viewModel.colorWithVisaApi()
        viewModel.onPassportSelected(Country("TH", "Thailand"))

        assertEquals(ColoringState.None, viewModel.coloring.value)
    }
}
