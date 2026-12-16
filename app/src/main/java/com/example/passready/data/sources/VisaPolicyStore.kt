package com.example.passready.data.sources

import android.content.Context
import com.example.passready.data.CountryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Where a save ended up. */
enum class SaveResult {
    /** In Firebase: every device gets it. */
    SavedToCloud,

    /** No internet: Firebase sends it once the phone is back online. */
    WaitingForInternet,

    /** Firebase has no data yet, so it was saved on this phone only. */
    SavedOnPhone,
}

/**
 * Holds the official-sources data.
 *
 * - **Firebase first.** When the Firestore collection `destinations` has data, every screen shows it
 *   and the admin's saves go there, so all devices update live.
 * - **Local fallback.** Before the data is uploaded, or when Firebase can't be reached, the app uses
 *   assets/visa_policies.json, or the copy the admin edited on this phone (files/visa_policies_edited.json).
 */
@Singleton
class VisaPolicyStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val countryRepository: CountryRepository,
    private val cloud: CloudPolicySource,
) {
    /** Lives as long as the app, so the Firebase listener keeps running between screens. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()

    /** The bundled file or the edited copy; null until first read. */
    private val local = MutableStateFlow<List<DestinationPolicyDto>?>(null)

    /** Firebase's data, kept up to date by a snapshot listener. */
    val cloudState: StateFlow<CloudState> =
        cloud.observe().stateIn(scope, SharingStarted.Eagerly, CloudState.Connecting)

    private val _isEdited = MutableStateFlow(editedFile.exists())
    /** True when the admin saved changes on this phone (only used while Firebase has no data). */
    val isEdited: StateFlow<Boolean> = _isEdited.asStateFlow()

    /** Same layout as the original file: 2-space indent, empty lists kept, null fields left out. */
    @OptIn(ExperimentalSerializationApi::class)
    private val writer = Json(json) {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = true
        explicitNulls = false
    }

    private val editedFile: File get() = File(context.filesDir, EDITED_FILE)
    /** Destinations the admin deleted, so a newer bundled file doesn't bring them back. */
    private val deletedFile: File get() = File(context.filesDir, DELETED_FILE)

    /** The data to show, updated live: Firebase's when it has some, otherwise the local data. */
    fun observe(): Flow<List<DestinationPolicyDto>> =
        combine(cloudState, local.onStart { loadLocal() }.filterNotNull()) { cloudData, localData ->
            (cloudData as? CloudState.Live)?.destinations ?: localData
        }.distinctUntilChanged()

    /** The current data, once. Waits a few seconds for Firebase so the editor starts from its data. */
    suspend fun policies(): List<DestinationPolicyDto> {
        awaitCloud()
        return observe().first()
    }

    /** Applies [change] to the data and saves it: to Firebase when it has data, else on this phone. */
    suspend fun update(change: (List<DestinationPolicyDto>) -> List<DestinationPolicyDto>): SaveResult {
        val cloudData = (awaitCloud() as? CloudState.Live)?.destinations
        if (cloudData != null) {
            return if (cloud.save(cloudData, change(cloudData))) SaveResult.SavedToCloud else SaveResult.WaitingForInternet
        }
        saveLocally(change)
        return SaveResult.SavedOnPhone
    }

    /**
     * Copies this phone's data (the bundled file, plus any edits saved on this phone) to Firebase.
     * Anything already in Firebase is replaced. Returns false when it is waiting for internet.
     */
    suspend fun uploadToCloud(): Boolean {
        val current = (awaitCloud() as? CloudState.Live)?.destinations.orEmpty()
        return cloud.save(current, loadLocal())
    }

    /** Puts the data bundled with the app back into Firebase, undoing every edit. */
    suspend fun resetCloudToBundled(): Boolean {
        val current = (awaitCloud() as? CloudState.Live)?.destinations.orEmpty()
        return cloud.save(current, readBundled())
    }

    /** Throws away every change made on this phone. */
    suspend fun resetToBundled() = mutex.withLock {
        withContext(Dispatchers.IO) {
            editedFile.delete()
            deletedFile.delete()
        }
        _isEdited.value = false
        local.value = readFromDisk()
    }

    /** Writes the data on screen to a file that can be shared (see res/xml/file_paths.xml). */
    suspend fun exportFile(): File {
        val data = observe().first()
        return withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "export").apply { mkdirs() }
            File(dir, "visa_policies.json").apply { writeText(writer.encodeToString(data)) }
        }
    }

    /** Firebase's state, after waiting up to a few seconds for its first answer. */
    private suspend fun awaitCloud(): CloudState =
        withTimeoutOrNull(CLOUD_WAIT_MS) { cloudState.first { it != CloudState.Connecting } } ?: cloudState.value

    private suspend fun saveLocally(change: (List<DestinationPolicyDto>) -> List<DestinationPolicyDto>) = mutex.withLock {
        val before = local.value ?: readFromDisk()
        val updated = change(before)
        val matcher = CountryNameMatcher(countryRepository.getCountries())
        val keysBefore = before.map { destinationKey(it.country, matcher) }.toSet()
        val keysAfter = updated.map { destinationKey(it.country, matcher) }.toSet()
        withContext(Dispatchers.IO) {
            val deleted = readDeleted() + (keysBefore - keysAfter) - keysAfter
            deletedFile.writeText(json.encodeToString(deleted.sorted()))
            // Write to a temporary file first so a crash can't leave half a file behind.
            val tmp = File(context.filesDir, "$EDITED_FILE.tmp")
            tmp.writeText(writer.encodeToString(updated))
            if (!tmp.renameTo(editedFile)) throw IOException("Couldn't write $EDITED_FILE")
        }
        _isEdited.value = true
        local.value = updated
    }

    private suspend fun loadLocal(): List<DestinationPolicyDto> = mutex.withLock {
        local.value ?: readFromDisk().also { local.value = it }
    }

    private suspend fun readBundled(): List<DestinationPolicyDto> = withContext(Dispatchers.IO) {
        json.decodeFromString<List<DestinationPolicyDto>>(
            context.assets.open(ASSET).bufferedReader().use { it.readText() }
        )
    }

    private suspend fun readFromDisk(): List<DestinationPolicyDto> {
        val bundled = readBundled()
        return withContext(Dispatchers.IO) {
            if (editedFile.exists()) {
                json.decodeFromString<List<DestinationPolicyDto>>(editedFile.readText())
                    .withNewBundled(bundled, readDeleted(), countryRepository.getCountries())
            } else {
                bundled
            }
        }
    }

    private fun readDeleted(): Set<String> =
        if (deletedFile.exists()) json.decodeFromString<List<String>>(deletedFile.readText()).toSet() else emptySet()

    private companion object {
        const val ASSET = "visa_policies.json"
        const val EDITED_FILE = "visa_policies_edited.json"
        const val DELETED_FILE = "visa_policies_deleted.json"
        const val CLOUD_WAIT_MS = 5_000L
    }
}
