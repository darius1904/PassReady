package com.example.passready.data.admin

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the admin is logged in, shared by every screen that needs it.
 *
 * The login itself is checked by [AdminAuth] (Firebase Authentication), so there is no
 * password in the app. The login survives closing the app.
 */
@Singleton
class AdminSession @Inject constructor(private val auth: AdminAuth) {
    private val _isAdmin = MutableStateFlow(auth.isAdminSignedIn())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    /** Logs in, or throws [AdminLoginException] with a message for the user. */
    suspend fun login(email: String, password: String) {
        auth.signIn(email.trim(), password)
        _isAdmin.value = true
    }

    fun logout() {
        auth.signOut()
        _isAdmin.value = false
    }
}
