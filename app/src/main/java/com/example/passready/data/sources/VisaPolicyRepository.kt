package com.example.passready.data.sources

import com.example.passready.data.CountryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The official-sources data, as live streams: each one sends a new value whenever the data
 * changes (an admin edit on this or any other phone), so the screens redraw by themselves.
 */
interface VisaPolicyRepository {
    /** Codes of the destinations that have data. */
    fun observeAvailableDestinations(): Flow<Set<String>>

    /**
     * Destination code -> easiest way in for this passport, for every destination with data.
     * Destinations without data, or that don't mention the passport, are left out.
     */
    fun observeEasiestOptionsFor(passportCode: String): Flow<Map<String, PolicyGroup>>

    /** null when there is no data for this destination yet. */
    fun observeRequirement(passportCode: String, destinationCode: String): Flow<SourcedRequirement?>
}

/** Reads the data from [VisaPolicyStore]: Firebase when it has data, otherwise the file on the phone. */
@Singleton
class DefaultVisaPolicyRepository @Inject constructor(
    private val store: VisaPolicyStore,
    private val countries: CountryRepository,
) : VisaPolicyRepository {

    /** The last list that was parsed and the result, so several screens don't parse the same data again. */
    @Volatile
    private var cache: Pair<List<DestinationPolicyDto>, Map<String, DestinationPolicy>>? = null

    private val policies: Flow<Map<String, DestinationPolicy>> = store.observe()
        .map { dtos ->
            cache?.takeIf { it.first === dtos }?.second
                ?: dtos.toPolicies(countries.getCountries()).also { cache = dtos to it }
        }
        .flowOn(Dispatchers.Default)

    override fun observeAvailableDestinations(): Flow<Set<String>> =
        policies.map { it.keys }.distinctUntilChanged()

    override fun observeEasiestOptionsFor(passportCode: String): Flow<Map<String, PolicyGroup>> =
        policies.map { all ->
            all.filterKeys { it != passportCode }
                .mapNotNull { (code, policy) -> policy.optionsFor(passportCode).firstOrNull()?.let { code to it } }
                .toMap()
        }.distinctUntilChanged()

    override fun observeRequirement(passportCode: String, destinationCode: String): Flow<SourcedRequirement?> =
        policies.map { all ->
            val policy = all[destinationCode] ?: return@map null
            SourcedRequirement(
                passport = countries.getCountries().first { it.code == passportCode },
                destination = policy.destination,
                options = policy.optionsFor(passportCode),
                officialSources = policy.officialSources,
                wikipedia = policy.wikipedia,
                forms = policy.forms,
            )
        }.distinctUntilChanged()
}
