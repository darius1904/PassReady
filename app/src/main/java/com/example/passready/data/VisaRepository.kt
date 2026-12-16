package com.example.passready.data

import com.example.passready.data.model.Country
import com.example.passready.data.model.DestinationFacts
import com.example.passready.data.model.OverviewGroup
import com.example.passready.data.model.Registration
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.model.VisaException
import com.example.passready.data.model.VisaRequirement
import com.example.passready.data.model.VisaRule
import com.example.passready.data.remote.RuleDto
import com.example.passready.data.remote.VisaApi
import com.example.passready.data.remote.VisaCheckData
import com.example.passready.data.remote.VisaCheckRequest
import com.example.passready.data.remote.VisaMapData
import com.example.passready.data.remote.VisaMapRequest
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface VisaRepository {
    suspend fun getRequirement(passportCode: String, destinationCode: String): VisaRequirement
    suspend fun getOverview(passportCode: String): List<OverviewGroup>

    /** Country code -> API colour ("green", "yellow", "blue", "red") for one passport. */
    suspend fun getVisaColors(passportCode: String): Map<String, String>
}

/** Thrown when the API answers with `"error": true`. */
class VisaApiException(message: String) : Exception(message)

/**
 * Calls the API and turns its answers into app models.
 * Answers are kept in memory, so going back and forth doesn't spend the free plan's 120 requests.
 */
@Singleton
class RemoteVisaRepository @Inject constructor(
    private val api: VisaApi,
    private val countries: CountryRepository,
) : VisaRepository {

    private val requirementCache = mutableMapOf<String, VisaRequirement>()
    private val overviewCache = mutableMapOf<String, List<OverviewGroup>>()
    private val colorsCache = mutableMapOf<String, Map<String, String>>()

    override suspend fun getRequirement(passportCode: String, destinationCode: String): VisaRequirement {
        val key = "$passportCode-$destinationCode"
        requirementCache[key]?.let { return it }
        val response = api.checkVisa(VisaCheckRequest(passportCode, destinationCode))
        val data = response.data
        if (response.error || data == null) {
            throw VisaApiException(response.message ?: "No visa information found for this trip.")
        }
        return data.toRequirement(countries.getCountries()).also { requirementCache[key] = it }
    }

    override suspend fun getVisaColors(passportCode: String): Map<String, String> {
        colorsCache[passportCode]?.let { return it }
        val response = api.visaMap(VisaMapRequest(passportCode))
        val data = response.data
        if (response.error || data == null) {
            throw VisaApiException(response.message ?: "No visa information found for this passport.")
        }
        return data.toColorMap().also { colorsCache[passportCode] = it }
    }

    override suspend fun getOverview(passportCode: String): List<OverviewGroup> {
        overviewCache[passportCode]?.let { return it }
        val response = api.visaMap(VisaMapRequest(passportCode))
        val data = response.data
        if (response.error || data == null) {
            throw VisaApiException(response.message ?: "No visa information found for this passport.")
        }
        return data.toOverview(countries.getCountries()).also { overviewCache[passportCode] = it }
    }
}

// ---------- Mapping from API objects to app models ----------

private fun List<Country>.named(code: String, fallback: String?) =
    find { it.code == code } ?: Country(code, fallback ?: code)

private fun RuleDto.toRule() = VisaRule(
    name = name,
    category = VisaCategory.from(name, color),
    duration = duration,
    link = link,
    note = (note ?: comment)?.cleanHtml(),
)

fun VisaCheckData.toRequirement(allCountries: List<Country>) = VisaRequirement(
    passport = allCountries.named(passport.code, passport.name),
    destination = allCountries.named(destination.code, destination.name),
    primaryRule = visaRules.primaryRule.toRule(),
    secondaryRule = visaRules.secondaryRule?.toRule(),
    exceptions = visaRules.exceptionRules.map {
        VisaException(
            rule = VisaRule(
                name = it.name,
                category = VisaCategory.from(it.name, it.color),
                duration = it.duration,
                link = it.link,
                note = it.note?.cleanHtml(),
            ),
            condition = it.exceptionTypeName,
        )
    },
    registrations = mandatoryRegistrations.map {
        Registration(
            name = it.name,
            link = it.link,
            duration = it.duration,
            note = (it.note ?: it.comment)?.cleanHtml(),
        )
    },
    passportValidity = destination.passportValidity,
    embassyUrl = destination.embassyUrl,
    facts = DestinationFacts(
        continent = destination.continent,
        capital = destination.capital,
        currency = listOfNotNull(destination.currency, destination.currencyCode?.let { "($it)" })
            .joinToString(" ").ifBlank { null },
        phoneCode = destination.phoneCode,
        timezone = destination.timezone?.let { "UTC${it.replace('−', '-')}" },
    ),
)

/** {"red": "AD,AE", "green": "BB"} -> {"AD": "red", "AE": "red", "BB": "green"} */
fun VisaMapData.toColorMap(): Map<String, String> =
    colors.flatMap { (color, codes) ->
        codes.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { it to color }
    }.toMap()

/** The map endpoint only has 4 colours, so eVisa and visa on arrival share a group. */
fun VisaMapData.toOverview(allCountries: List<Country>): List<OverviewGroup> {
    fun group(color: String, category: VisaCategory, title: String) = OverviewGroup(
        category = category,
        title = title,
        countries = colors[color].orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != passport }
            .map { allCountries.named(it, null) }
            .sortedBy { it.name },
    )
    return listOf(
        group("green", VisaCategory.VisaFree, "Visa-free"),
        group("yellow", VisaCategory.Eta, "eTA / online registration"),
        group("blue", VisaCategory.VisaOnArrival, "Visa on arrival or eVisa"),
        group("red", VisaCategory.VisaRequired, "Visa required"),
    ).filter { it.countries.isNotEmpty() }
}

/** API text fields are HTML-escaped and may hold a tag or two: show them as plain text. */
fun String.cleanHtml(): String? = this
    .replace(Regex("<[^>]*>"), "")
    .replace("&quot;", "\"")
    .replace("&#039;", "'")
    .replace("&#39;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")
    .replace("&amp;", "&")
    .trim()
    .ifBlank { null }

/** A short, friendly message for any error from the network or the API. */
fun Throwable.toUserMessage(): String = when (this) {
    is VisaApiException -> message ?: "No visa information found."
    is IOException -> "No internet connection. Check your network and try again."
    is HttpException -> when (code()) {
        401, 403 -> "The API key is missing or invalid. Check RAPIDAPI_KEY in local.properties."
        429 -> "The monthly API limit has been reached. Try again later."
        else -> "The server returned an error (${code()}). Try again."
    }
    else -> "Something went wrong. Try again."
}
