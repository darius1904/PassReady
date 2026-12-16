package com.example.passready.data.suggestions

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Who is using the app. Normal users get a silent anonymous account, so suggestions have an author. */
interface CurrentUser {
    /** The signed-in user's id, live; null while nobody is signed in. */
    fun observeUid(): Flow<String?>

    /** Signs in anonymously if needed and returns the id. Throws [IOException] when it can't. */
    suspend fun ensureSignedIn(): String
}

class FirebaseCurrentUser @Inject constructor(private val auth: FirebaseAuth) : CurrentUser {

    override fun observeUid(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener) // also sends the current state straight away
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun ensureSignedIn(): String {
        auth.currentUser?.let { return it.uid }
        return try {
            checkNotNull(auth.signInAnonymously().await().user).uid
        } catch (e: FirebaseNetworkException) {
            throw IOException("No internet connection. Check it and try again.", e)
        } catch (e: Exception) {
            throw IOException("Couldn't connect to the server. Try again later.", e)
        }
    }
}

interface SuggestionRepository {
    /** Sends a new suggestion (status pending). Throws [IOException] with a message for the user. */
    suspend fun submit(draft: SuggestionDraft)

    /** The suggestions [uid] sent, newest first, updated live. */
    fun observeBy(uid: String): Flow<List<Suggestion>>

    /** Every suggestion, pending first. Admin only (the security rules refuse everyone else). */
    fun observeAll(): Flow<List<Suggestion>>

    /** Admin only. Throws [IOException] with a message for the user. */
    suspend fun setStatus(id: String, status: SuggestionStatus)
}

/** Firestore collection `suggestions`, one document per suggestion. */
@Singleton
class FirestoreSuggestionRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val user: CurrentUser,
) : SuggestionRepository {

    private val collection get() = db.collection(COLLECTION)

    override suspend fun submit(draft: SuggestionDraft) {
        val uid = user.ensureSignedIn()
        // Offline, Firestore keeps the write and sends it later; it shows up in the list straight away.
        collection.document().set(draft.toFirestoreMap(uid, System.currentTimeMillis()))
            .addOnFailureListener { /* refused by the rules: it disappears from the list again */ }
    }

    // Sorting happens on the phone: ordering by another field than the filter would need a Firestore index.
    override fun observeBy(uid: String): Flow<List<Suggestion>> =
        listen(collection.whereEqualTo("authorUid", uid)) { list -> list.sortedByDescending { it.createdAt } }

    override fun observeAll(): Flow<List<Suggestion>> = listen(collection) { it.forReview() }

    override suspend fun setStatus(id: String, status: SuggestionStatus) {
        try {
            collection.document(id).update("status", status.key).await()
        } catch (e: FirebaseFirestoreException) {
            throw IOException(
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) "Only the admin can review suggestions."
                else "Couldn't update the suggestion: ${e.message}",
                e,
            )
        }
    }

    private fun listen(
        query: com.google.firebase.firestore.Query,
        order: (List<Suggestion>) -> List<Suggestion>,
    ): Flow<List<Suggestion>> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(IOException("Couldn't load the suggestions.", error))
                return@addSnapshotListener
            }
            val list = snapshot?.documents.orEmpty().mapNotNull { doc -> doc.data?.toSuggestion(doc.id) }
            trySend(order(list))
        }
        awaitClose { registration.remove() }
    }

    private companion object {
        const val COLLECTION = "suggestions"
    }
}
