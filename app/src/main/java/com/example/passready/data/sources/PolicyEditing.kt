package com.example.passready.data.sources

import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory

// Everything the admin panel needs to read and change the sources data.
// Pure functions on the JSON objects, so they're easy to unit-test.

/** The categories the admin can pick, easiest first. */
val EditableCategories = listOf(
    VisaCategory.VisaFree,
    VisaCategory.Eta,
    VisaCategory.VisaOnArrival,
    VisaCategory.EVisa,
    VisaCategory.VisaRequired,
)

/** One way in for the passport being edited. */
data class RuleDraft(
    val category: VisaCategory = VisaCategory.VisaFree,
    /** Optional label such as "eVisitor only". */
    val name: String = "",
    val duration: String = "",
)

data class FormDraft(val name: String = "", val url: String = "")

/** What the editor shows for one passport + destination. */
data class PolicyDraft(
    /** Rules for this passport only. Empty = the passport isn't listed. */
    val rules: List<RuleDraft> = emptyList(),
    /** The next three are shared by every passport going to this destination. */
    val officialSources: List<String> = emptyList(),
    val wikipedia: String = "",
    val forms: List<FormDraft> = emptyList(),
    /** false when the destination isn't in the data yet; saving adds it. */
    val destinationExists: Boolean = false,
) {
    /** Reasons the draft can't be saved; empty when it's fine. */
    fun problems(): List<String> = buildList {
        officialSources.filter { it.isNotBlank() && !it.isWebUrl() }
            .forEach { add("Source isn't a web link: $it") }
        if (wikipedia.isNotBlank() && !wikipedia.isWebUrl()) add("The Wikipedia link must start with https://")
        forms.forEachIndexed { i, form ->
            if (form.name.isBlank() && form.url.isNotBlank()) add("Form ${i + 1} needs a name")
            if (form.name.isNotBlank() && !form.url.isWebUrl()) add("The link for \"${form.name.trim()}\" must start with https://")
        }
    }
}

fun String.isWebUrl(): Boolean {
    val url = trim()
    return (url.startsWith("https://") || url.startsWith("http://")) && url.length > "https://".length && ' ' !in url
}

/** Reads the current data for one passport + destination into an editable draft. */
fun List<DestinationPolicyDto>.draftFor(
    destinationCode: String,
    passportCode: String,
    countries: List<Country>,
): PolicyDraft {
    val matcher = CountryNameMatcher(countries)
    val dto = firstOrNull { matcher.codeOf(it.country) == destinationCode } ?: return PolicyDraft()
    val rules = EditableCategories.flatMap { category ->
        dto.groupsOf(category)
            .filter { group -> group.countries.any { matcher.codeOf(it) == passportCode } }
            .map { RuleDraft(category, it.name.orEmpty(), it.durationOfStay.orEmpty()) }
    }
    return PolicyDraft(
        rules = rules,
        officialSources = dto.officialSources,
        wikipedia = dto.wikipedia.orEmpty(),
        forms = dto.entryExitForms.map { FormDraft(it.name, it.url) },
        destinationExists = true,
    )
}

/**
 * Saves a draft back into the data:
 * 1. the passport is taken out of every group of this destination,
 * 2. then added to the group matching each rule (same category, label and stay), or a new group.
 * Sources, forms and Wikipedia are replaced for the whole destination.
 * A destination that isn't in the data yet is added (the list stays in alphabetical order).
 */
fun List<DestinationPolicyDto>.withDraft(
    destination: Country,
    passport: Country,
    draft: PolicyDraft,
    countries: List<Country>,
): List<DestinationPolicyDto> {
    val matcher = CountryNameMatcher(countries)
    val index = indexOfFirst { matcher.codeOf(it.country) == destination.code }
    var dto = if (index >= 0) this[index] else DestinationPolicyDto(country = destination.name)

    // 1. Take the passport out everywhere. Groups left with no countries are dropped.
    EditableCategories.forEach { category ->
        val cleaned = dto.groupsOf(category).mapNotNull { group ->
            val left = group.countries.filter { matcher.codeOf(it) != passport.code }
            when {
                left.size == group.countries.size -> group
                left.isEmpty() -> null
                else -> group.copy(countries = left)
            }
        }
        dto = dto.withGroups(category, cleaned)
    }

    // 2. Put it back where the draft says.
    draft.rules
        .map { RuleDraft(it.category, it.name.trim(), it.duration.trim()) }
        .distinct()
        .forEach { rule ->
            val name = rule.name.ifBlank { null }
            val duration = rule.duration.ifBlank { null }
            val groups = dto.groupsOf(rule.category)
            val match = groups.indexOfFirst {
                it.name?.trim()?.ifBlank { null } == name && it.durationOfStay?.trim()?.ifBlank { null } == duration
            }
            val updated = if (match >= 0) {
                groups.toMutableList().also { it[match] = groups[match].copy(countries = groups[match].countries + passport.name) }
            } else {
                groups + PolicyGroupDto(name = name, countries = listOf(passport.name), durationOfStay = duration)
            }
            dto = dto.withGroups(rule.category, updated)
        }

    // 3. Destination-wide details.
    dto = dto.copy(
        officialSources = draft.officialSources.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        wikipedia = draft.wikipedia.trim().ifBlank { null },
        entryExitForms = draft.forms
            .filter { it.name.isNotBlank() && it.url.isNotBlank() }
            .map { EntryFormDto(it.name.trim(), it.url.trim()) },
    )

    return if (index >= 0) {
        toMutableList().also { it[index] = dto }
    } else {
        (this + dto).sortedBy { it.country.lowercase() }
    }
}

/** A stable key for a destination: its country code, or its name when the app doesn't know it. */
fun destinationKey(name: String, matcher: CountryNameMatcher): String = matcher.codeOf(name) ?: name.trim().lowercase()

/**
 * Brings destinations that are new in the bundled file into the admin's edited copy,
 * so app updates with more data still show up. Destinations the admin deleted stay deleted.
 */
fun List<DestinationPolicyDto>.withNewBundled(
    bundled: List<DestinationPolicyDto>,
    deletedKeys: Set<String>,
    countries: List<Country>,
): List<DestinationPolicyDto> {
    val matcher = CountryNameMatcher(countries)
    val have = map { destinationKey(it.country, matcher) }.toSet()
    val missing = bundled.filter { destinationKey(it.country, matcher).let { key -> key !in have && key !in deletedKeys } }
    return this + missing
}

/** Removes a destination (and all its rules) from the data. */
fun List<DestinationPolicyDto>.withoutDestination(destinationCode: String, countries: List<Country>): List<DestinationPolicyDto> {
    val matcher = CountryNameMatcher(countries)
    return filterNot { matcher.codeOf(it.country) == destinationCode }
}

private fun DestinationPolicyDto.groupsOf(category: VisaCategory): List<PolicyGroupDto> = when (category) {
    VisaCategory.VisaFree -> visaFree
    VisaCategory.Eta -> eta
    VisaCategory.EVisa -> evisa
    VisaCategory.VisaOnArrival -> visaOnArrival
    else -> visaRequired
}

private fun DestinationPolicyDto.withGroups(category: VisaCategory, groups: List<PolicyGroupDto>) = when (category) {
    VisaCategory.VisaFree -> copy(visaFree = groups)
    VisaCategory.Eta -> copy(eta = groups)
    VisaCategory.EVisa -> copy(evisa = groups)
    VisaCategory.VisaOnArrival -> copy(visaOnArrival = groups)
    else -> copy(visaRequired = groups)
}
