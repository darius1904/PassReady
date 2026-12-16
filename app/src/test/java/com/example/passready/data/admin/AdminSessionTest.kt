package com.example.passready.data.admin

import com.example.passready.ui.profile.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Stands in for Firebase: one known admin account. */
private class FakeAdminAuth(signedIn: Boolean = false) : AdminAuth {
    var signedIn = signedIn
        private set
    var lastEmail: String? = null

    override fun isAdminSignedIn() = signedIn

    override suspend fun signIn(email: String, password: String) {
        lastEmail = email
        if (email != "admin@example.com" || password != "secret") throw AdminLoginException("Wrong email or password.")
        signedIn = true
    }

    override fun signOut() {
        signedIn = false
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AdminSessionTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `login, wrong password and logout`() = runTest {
        val auth = FakeAdminAuth()
        val session = AdminSession(auth)

        val error = runCatching { session.login("admin@example.com", "nope") }.exceptionOrNull()
        assertTrue(error is AdminLoginException)
        assertFalse(session.isAdmin.value)

        session.login("  admin@example.com ", "secret")
        assertEquals("admin@example.com", auth.lastEmail) // spaces trimmed
        assertTrue(session.isAdmin.value)

        session.logout()
        assertFalse(session.isAdmin.value)
        assertFalse(auth.signedIn)
    }

    @Test
    fun `an earlier login is remembered`() {
        assertTrue(AdminSession(FakeAdminAuth(signedIn = true)).isAdmin.value)
    }

    @Test
    fun `view model shows loading, then the error message`() = runTest(dispatcher) {
        val viewModel = ProfileViewModel(AdminSession(FakeAdminAuth()))

        viewModel.login("admin@example.com", "nope")
        assertTrue(viewModel.loginState.value.isLoading)
        advanceUntilIdle()
        assertEquals("Wrong email or password.", viewModel.loginState.value.error)

        viewModel.onInputChanged()
        assertNull(viewModel.loginState.value.error)

        viewModel.login("admin@example.com", "secret")
        advanceUntilIdle()
        assertTrue(viewModel.isAdmin.value)
        assertFalse(viewModel.loginState.value.isLoading)
    }
}
