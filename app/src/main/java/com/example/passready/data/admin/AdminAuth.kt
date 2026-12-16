package com.example.passready.data.admin

import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/** Thrown when the admin can't log in. [message] is ready to show to the user. */
class AdminLoginException(message: String) : Exception(message)

/**
 * Signs the admin in and out. An interface so tests can use a fake instead of Firebase.
 */
interface AdminAuth {
    /** True when an admin (email account, not an anonymous user) is signed in. */
    fun isAdminSignedIn(): Boolean

    /** Throws [AdminLoginException] when the login fails. */
    suspend fun signIn(email: String, password: String)

    fun signOut()
}

/**
 * Admin login with Firebase Authentication (email + password).
 * The admin account is created by hand in the Firebase Console, so no password lives in the app.
 * Firebase remembers the login, so the admin stays logged in after the app is closed.
 */
class FirebaseAdminAuth @Inject constructor(private val auth: FirebaseAuth) : AdminAuth {

    override fun isAdminSignedIn(): Boolean = auth.currentUser?.isAnonymous == false

    override suspend fun signIn(email: String, password: String) {
        try {
            auth.signInWithEmailAndPassword(email, password).await()
        } catch (e: FirebaseNetworkException) {
            throw AdminLoginException("No internet connection. Check it and try again.")
        } catch (e: FirebaseTooManyRequestsException) {
            throw AdminLoginException("Too many attempts. Wait a few minutes and try again.")
        } catch (e: FirebaseAuthException) {
            throw AdminLoginException("Wrong email or password.")
        } catch (e: FirebaseException) {
            throw AdminLoginException("Couldn't log in. Try again later.")
        }
    }

    override fun signOut() = auth.signOut()
}
