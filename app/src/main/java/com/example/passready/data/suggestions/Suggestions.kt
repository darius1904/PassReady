package com.example.passready.data.suggestions

import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.EditableCategories
import com.example.passready.data.sources.PolicyDraft
import com.example.passready.data.sources.RuleDraft
import com.example.passready.data.sources.isWebUrl

// Users suggest a change for one trip (passport + destination); the admin approves or rejects it.

enum class SuggestionStatus(val label: String) {
    Pending("Waiting for review"),
    Approved("Approved"),
    Rejected("Rejected");

    /** How it's stored in Firestore. The security rules check for "pending". */
    val key: String get() = name.lowercase()

    companion object {
        fun fromKey(key: String?): SuggestionStatus = entries.firstOrNull { it.key == key } ?: Pending
    }
}

/** What the user fills in. */
data class SuggestionDraft(
    val passportCode: String? = null,
    val destinationCode: String? = null,
    /** The rule the user thinks is right; null = "not sure", only a comment. */
    val category: VisaCategory? = null,
    val duration: String = "",
    val sourceUrl: String = "",
    val comment: String = "",
) {
    /** Reasons it can't be sent yet; empty when it's fine. */
    fun problems(): List<String> = buildList {
        if (passportCode == null || destinationCode == null) add("Choose a passport and a destination.")
        if (category == null && comment.isBlank()) add("Pick the right rule or write a comment.")
        if (sourceUrl.isNotBlank() && !sourceUrl.isWebUrl()) add("The link must start with https://")
        if (comment.length > MAX_COMMENT) add("The comment is too long (max $MAX_COMMENT characters).")
    }

    companion object {
        const val MAX_COMMENT = 1000
    }
}

/** A suggestion as stored in Firestore. */
data class Suggestion(
    val id: String,
    val passportCode: String,
    val destinationCode: String,
    val category: VisaCategory?,
    val duration: String,
    val sourceUrl: String,
    val comment: String,
    val authorUid: String,
    val status: SuggestionStatus,
    /** Milliseconds since 1970, from the phone that sent it. */
    val createdAt: Long,
) {
    /** True when approving changes the data (and isn't only a comment). */
    val changesData: Boolean get() = category != null || sourceUrl.isNotBlank()
}

/**
 * The editor's draft after applying [suggestion]: its rule replaces this passport's rules,
 * and its link is added to the official sources.
 */
fun PolicyDraft.withSuggestion(suggestion: Suggestion): PolicyDraft {
    val link = suggestion.sourceUrl.trim()
    return copy(
        rules = suggestion.category
            ?.let { listOf(RuleDraft(it, duration = suggestion.duration.trim())) }
            ?: rules,
        officialSources = if (link.isNotEmpty() && link !in officialSources) officialSources + link else officialSources,
    )
}

/** Pending first (oldest first, so nothing waits forever), then the reviewed ones, newest first. */
fun List<Suggestion>.forReview(): List<Suggestion> {
    val (pending, reviewed) = partition { it.status == SuggestionStatus.Pending }
    return pending.sortedBy { it.createdAt } + reviewed.sortedByDescending { it.createdAt }
}

// ---------- Firestore format ----------

fun SuggestionDraft.toFirestoreMap(authorUid: String, now: Long): Map<String, Any?> = mapOf(
    "passport" to checkNotNull(passportCode),
    "destination" to checkNotNull(destinationCode),
    "category" to category?.name,
    "duration" to duration.trim(),
    "source_url" to sourceUrl.trim(),
    "comment" to comment.trim(),
    "authorUid" to authorUid,
    "status" to SuggestionStatus.Pending.key,
    "createdAt" to now,
)

/** null when the document is missing required fields. */
fun Map<String, Any?>.toSuggestion(id: String): Suggestion? {
    val passport = this["passport"] as? String ?: return null
    val destination = this["destination"] as? String ?: return null
    return Suggestion(
        id = id,
        passportCode = passport,
        destinationCode = destination,
        category = (this["category"] as? String)?.let { name -> EditableCategories.firstOrNull { it.name == name } },
        duration = this["duration"] as? String ?: "",
        sourceUrl = this["source_url"] as? String ?: "",
        comment = this["comment"] as? String ?: "",
        authorUid = this["authorUid"] as? String ?: "",
        status = SuggestionStatus.fromKey(this["status"] as? String),
        createdAt = (this["createdAt"] as? Number)?.toLong() ?: 0L,
    )
}
