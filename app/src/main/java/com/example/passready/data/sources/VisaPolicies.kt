package com.example.passready.data.sources

import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ---------- Shape of assets/visa_policies.json ----------
// One object per DESTINATION, listing which passports get which kind of entry.

@Serializable
data class DestinationPolicyDto(
    val country: String,
    @SerialName("visa_free") val visaFree: List<PolicyGroupDto> = emptyList(),
    @SerialName("visa_on_arrival") val visaOnArrival: List<PolicyGroupDto> = emptyList(),
    val evisa: List<PolicyGroupDto> = emptyList(),
    val eta: List<PolicyGroupDto> = emptyList(),
    @SerialName("visa_required") val visaRequired: List<PolicyGroupDto> = emptyList(),
    @SerialName("official_sources") val officialSources: List<String> = emptyList(),
    val wikipedia: String? = null,
    @SerialName("entry_exit_forms") val entryExitForms: List<EntryFormDto> = emptyList(),
)

/** A group of passports (by country name) that share the same rule and length of stay. */
@Serializable
data class PolicyGroupDto(
    /** Optional label, e.g. "eVisitor only". Shown instead of the plain category name. */
    val name: String? = null,
    val countries: List<String> = emptyList(),
    @SerialName("duration_of_stay") val durationOfStay: String? = null,
)

@Serializable
data class EntryFormDto(val name: String, val url: String)

// ---------- App models ----------

data class PolicyGroup(
    val category: VisaCategory,
    /** e.g. "eVisitor or ETA"; null means just use the category name. */
    val name: String? = null,
    val durationOfStay: String?,
    val passportCodes: Set<String>,
)

data class EntryForm(val name: String, val url: String)

data class DestinationPolicy(
    val destination: Country,
    val groups: List<PolicyGroup>,
    val officialSources: List<String>,
    val wikipedia: String?,
    val forms: List<EntryForm>,
) {
    /** Every way in for this passport, easiest first (a passport can be in several lists). */
    fun optionsFor(passportCode: String): List<PolicyGroup> =
        groups.filter { passportCode in it.passportCodes }
            .sortedBy { EASIEST_FIRST.indexOf(it.category) }

    private companion object {
        val EASIEST_FIRST = listOf(
            VisaCategory.VisaFree,
            VisaCategory.Eta,
            VisaCategory.VisaOnArrival,
            VisaCategory.EVisa,
            VisaCategory.VisaRequired,
        )
    }
}

/** What one passport needs for one destination, ready for the screen. */
data class SourcedRequirement(
    val passport: Country,
    val destination: Country,
    /** Easiest first. Empty when the file doesn't mention this passport. */
    val options: List<PolicyGroup>,
    val officialSources: List<String>,
    val wikipedia: String?,
    val forms: List<EntryForm>,
)

// ---------- Parsing ----------

/** The file uses some different country names than the app's list. */
private val NAME_ALIASES = mapOf(
    "Czechia" to "CZ",
    "DR Congo" to "CD",
    "Republic of the Congo" to "CG",
    "Palestine" to "PS",
    "Russia" to "RU",
    "Saint Vincent and the Grenadines" to "VC",
    "Turkey" to "TR",
    "United States" to "US",
    "Vietnam" to "VN",
)

/**
 * Turns the JSON file into policies keyed by destination code.
 * Names we can't match (e.g. Niue, which the app doesn't list) are skipped.
 */
fun parseVisaPolicies(text: String, countries: List<Country>, json: Json): Map<String, DestinationPolicy> =
    json.decodeFromString<List<DestinationPolicyDto>>(text).toPolicies(countries)

/** Matches the file's country names (including its aliases) to the app's country codes. */
class CountryNameMatcher(countries: List<Country>) {
    private val byName = countries.associateBy { it.name.lowercase() }

    fun codeOf(name: String): String? =
        NAME_ALIASES[name.trim()] ?: byName[name.trim().lowercase()]?.code
}

fun List<DestinationPolicyDto>.toPolicies(countries: List<Country>): Map<String, DestinationPolicy> {
    val matcher = CountryNameMatcher(countries)
    fun codeOf(name: String): String? = matcher.codeOf(name)

    return mapNotNull { dto ->
        val code = codeOf(dto.country) ?: return@mapNotNull null
        fun groups(list: List<PolicyGroupDto>, category: VisaCategory) = list.map { group ->
            PolicyGroup(
                category = category,
                name = group.name?.trim()?.ifBlank { null },
                durationOfStay = group.durationOfStay?.trim()?.ifBlank { null },
                passportCodes = group.countries.mapNotNull(::codeOf).toSet(),
            )
        }
        code to DestinationPolicy(
            destination = countries.first { it.code == code },
            groups = groups(dto.visaFree, VisaCategory.VisaFree) +
                groups(dto.eta, VisaCategory.Eta) +
                groups(dto.visaOnArrival, VisaCategory.VisaOnArrival) +
                groups(dto.evisa, VisaCategory.EVisa) +
                groups(dto.visaRequired, VisaCategory.VisaRequired),
            officialSources = dto.officialSources.filter { it.isNotBlank() },
            wikipedia = dto.wikipedia?.ifBlank { null },
            forms = dto.entryExitForms.map { EntryForm(it.name, it.url) },
        )
    }.toMap()
}
