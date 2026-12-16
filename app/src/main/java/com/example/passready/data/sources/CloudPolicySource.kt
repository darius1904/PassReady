package com.example.passready.data.sources

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.passready.data.CountryRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** What Firebase currently holds for the sources data. */
sealed interface CloudState {
    /** Waiting for the first answer from Firebase (or offline with nothing cached). */
    data object Connecting : CloudState

    /** Firebase answered, but no data was uploaded yet. */
    data object Empty : CloudState

    /** Firebase can't be used, e.g. the security rules refused the read. */
    data class Unavailable(val reason: String) : CloudState

    /** The data in Firebase, alphabetical. Every device sees the same list. */
    data class Live(val destinations: List<DestinationPolicyDto>) : CloudState
}

/**
 * The sources data in the cloud. An interface so the store doesn't depend on Firebase directly.
 */
interface CloudPolicySource {
    /** Live updates: a new value every time the data changes on any device. */
    fun observe(): Flow<CloudState>

    /**
     * Writes only what differs between [before] and [after] (changed destinations are set,
     * missing ones deleted). Returns true when the server confirmed, false when there was no
     * internet: Firebase keeps the change and sends it once the phone is back online.
     * Throws [IOException] with a message for the user when the write is refused.
     */
    suspend fun save(before: List<DestinationPolicyDto>, after: List<DestinationPolicyDto>): Boolean
}

/**
 * Firestore collection `destinations`: one document per destination, with the same fields as
 * visa_policies.json. The document id is the country code (e.g. "AU").
 */
@Singleton
class FirestorePolicySource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: FirebaseFirestore,
    json: Json,
    private val countryRepository: CountryRepository,
) : CloudPolicySource {

    private val json = firestoreJson(json)

    private val collection get() = db.collection(COLLECTION)

    override fun observe(): Flow<CloudState> = callbackFlow {
        // INCLUDE: also tells us when an empty answer stops being "from the cache", i.e. the server confirmed it.
        // The listener runs off the main thread because turning 122 documents into objects takes a moment.
        val registration = collection.addSnapshotListener(
            Dispatchers.Default.asExecutor(),
            MetadataChanges.INCLUDE,
        ) { snapshot, error ->
            if (error != null) {
                trySend(CloudState.Unavailable(error.toUserMessage()))
                close()
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            val state = when {
                !snapshot.isEmpty -> CloudState.Live(
                    snapshot.documents
                        .mapNotNull { doc -> doc.data?.let { runCatching { it.toDestinationDto(json) }.getOrNull() } }
                        .sortedBy { it.country.lowercase() }
                )
                snapshot.metadata.isFromCache -> CloudState.Connecting
                else -> CloudState.Empty
            }
            trySend(state)
        }
        awaitClose { registration.remove() } // stops listening when nobody collects
    }

    override suspend fun save(before: List<DestinationPolicyDto>, after: List<DestinationPolicyDto>): Boolean {
        val matcher = CountryNameMatcher(countryRepository.getCountries())
        val old = before.associateBy { destinationKey(it.country, matcher) }
        val new = after.associateBy { destinationKey(it.country, matcher) }
        val changed = new.filter { (key, dto) -> old[key] != dto }
        val removed = old.keys - new.keys
        if (changed.isEmpty() && removed.isEmpty()) return true

        // A batch is all-or-nothing, and can hold up to 500 writes.
        val writes: List<Pair<String, DestinationPolicyDto?>> =
            changed.map { (key, dto) -> key to dto } + removed.map { it to null }
        // Offline, commit() only finishes once the phone is back online. Firestore keeps the change
        // and sends it later, so we don't wait for it then. Online, we wait for the server's answer:
        // a big upload (all 122 destinations) can take a while on mobile data.
        val online = isOnline()
        var confirmed = online
        try {
            writes.chunked(MAX_BATCH).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (key, dto) ->
                    val doc = collection.document(key)
                    if (dto == null) batch.delete(doc) else batch.set(doc, dto.toFirestoreMap(json))
                }
                val commit = batch.commit()
                if (online && withTimeoutOrNull(SERVER_TIMEOUT_MS) { commit.await() } == null) confirmed = false
            }
        } catch (e: FirebaseFirestoreException) {
            throw IOException(e.toUserMessage(), e)
        }
        return confirmed
    }

    /** True when the phone has a network that offers internet (Wi-Fi or mobile data). */
    private fun isOnline(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun FirebaseFirestoreException.toUserMessage(): String = when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Firebase refused it. Check the security rules and that your account's UID is in admins/."
        FirebaseFirestoreException.Code.UNAVAILABLE -> "Firebase can't be reached right now."
        else -> "Firebase error: ${message ?: code.name}"
    }

    private companion object {
        const val COLLECTION = "destinations"
        const val MAX_BATCH = 450
        /** Only a safety net, so the spinner can't turn forever. */
        const val SERVER_TIMEOUT_MS = 120_000L
    }
}

// ---------- JSON <-> Firestore ----------
// Firestore stores maps, lists, strings, numbers and booleans. Going through JsonElement lets us
// reuse the @Serializable classes instead of copying every field by hand.

/** Writes every list (even empty ones) so all documents have the same fields in the Firebase Console. */
@OptIn(ExperimentalSerializationApi::class)
fun firestoreJson(base: Json): Json = Json(base) {
    encodeDefaults = true
    explicitNulls = false
}

fun DestinationPolicyDto.toFirestoreMap(json: Json): Map<String, Any?> {
    @Suppress("UNCHECKED_CAST")
    return json.encodeToJsonElement(DestinationPolicyDto.serializer(), this).toPlainValue() as Map<String, Any?>
}

fun Map<String, Any?>.toDestinationDto(json: Json): DestinationPolicyDto =
    json.decodeFromJsonElement(DestinationPolicyDto.serializer(), toJsonElement())

private fun JsonElement.toPlainValue(): Any? = when (this) {
    JsonNull -> null
    is JsonPrimitive -> if (isString) content else booleanOrNull ?: longOrNull ?: doubleOrNull ?: content
    is JsonArray -> map { it.toPlainValue() }
    is JsonObject -> mapValues { it.value.toPlainValue() }
}

private fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is String -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is List<*> -> JsonArray(map { it.toJsonElement() })
    is Map<*, *> -> JsonObject(entries.associate { (key, value) -> key.toString() to value.toJsonElement() })
    else -> JsonPrimitive(toString()) // e.g. a timestamp someone added in the Console
}
