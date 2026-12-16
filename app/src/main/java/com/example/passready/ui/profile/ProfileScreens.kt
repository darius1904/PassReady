package com.example.passready.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewModelScope
import com.example.passready.data.admin.AdminLoginException
import com.example.passready.data.admin.AdminSession
import com.example.passready.ui.components.BackBar
import com.example.passready.ui.components.SectionCard
import com.example.passready.ui.theme.PassReadyTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the admin login form. */
data class LoginUiState(val isLoading: Boolean = false, val error: String? = null)

@HiltViewModel
class ProfileViewModel @Inject constructor(private val session: AdminSession) : ViewModel() {
    val isAdmin: StateFlow<Boolean> = session.isAdmin

    private val _loginState = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

    /** Checks the account with Firebase. On success [isAdmin] becomes true. */
    fun login(email: String, password: String) {
        if (_loginState.value.isLoading) return
        _loginState.value = LoginUiState(isLoading = true)
        viewModelScope.launch {
            _loginState.value = try {
                session.login(email, password)
                LoginUiState()
            } catch (e: AdminLoginException) {
                LoginUiState(error = e.message)
            }
        }
    }

    /** Hides the error once the user starts typing again. */
    fun onInputChanged() = _loginState.update { it.copy(error = null) }

    fun logout() = session.logout()
}

// ---------- Profile home ----------

@Composable
fun ProfileRoute(
    onAdminLogin: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSuggestChange: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    ProfileScreen(
        isAdmin = isAdmin,
        onAdminLogin = onAdminLogin,
        onOpenAdminPanel = onOpenAdminPanel,
        onSuggestChange = onSuggestChange,
        onLogout = viewModel::logout,
    )
}

@Composable
fun ProfileScreen(
    isAdmin: Boolean,
    onAdminLogin: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSuggestChange: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenColumn(modifier) {
        Text("Profile", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isAdmin) Icons.Filled.AdminPanelSettings else Icons.Outlined.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.size(16.dp))
            Column {
                Text(
                    text = if (isAdmin) "Administrator" else "Guest traveller",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (isAdmin) "You can edit the official sources." else "Accounts are coming soon.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(24.dp))

        SectionCard(emoji = "💬", title = "Suggest a change") {
            Text(
                text = "Found a wrong or outdated rule? Send a suggestion. The admin reviews it, and once approved " +
                    "it updates the app for everyone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onSuggestChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Filled.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Suggest a change")
            }
        }
        Spacer(Modifier.height(16.dp))

        SectionCard(emoji = "🛠", title = "Admin") {
            if (isAdmin) {
                Text(
                    text = "✓ Logged in. The More tab is now your admin panel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onOpenAdminPanel,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Open admin panel")
                }
                OutlinedButton(
                    onClick = onLogout,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Log out")
                }
            } else {
                Text(
                    text = "Manage the official sources: visa rules, length of stay, entry forms and links.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onAdminLogin,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Admin login")
                }
            }
        }
    }
}

// ---------- Admin login ----------

@Composable
fun AdminLoginRoute(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val state by viewModel.loginState.collectAsStateWithLifecycle()
    LaunchedEffect(isAdmin) { if (isAdmin) onLoggedIn() }
    AdminLoginScreen(
        state = state,
        onBack = onBack,
        onSubmit = viewModel::login,
        onInputChanged = viewModel::onInputChanged,
    )
}

@Composable
fun AdminLoginScreen(
    state: LoginUiState,
    onBack: () -> Unit,
    onSubmit: (email: String, password: String) -> Unit,
    onInputChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable { mutableStateOf("") }
    // Kept in plain remember (not rememberSaveable) so the password is never written to saved state.
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val canSubmit = email.isNotBlank() && password.isNotEmpty() && !state.isLoading
    val submit = { if (canSubmit) onSubmit(email, password) }

    ScreenColumn(modifier, horizontalPadding = 16.dp) {
        BackBar(title = "Admin login", onBack = onBack)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(80.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                )
            }
            Text("Admin access", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                text = "Log in with the admin account to edit the official sources.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; onInputChanged() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Email") },
                singleLine = true,
                enabled = !state.isLoading,
                isError = state.error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; onInputChanged() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Password") },
                singleLine = true,
                enabled = !state.isLoading,
                isError = state.error != null,
                supportingText = state.error?.let { { Text(it) } },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (visible) "Hide password" else "Show password",
                        )
                    }
                },
                shape = MaterialTheme.shapes.medium,
            )
            Button(
                onClick = submit,
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Log in", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Scrollable, centred column used by the profile screens. */
@Composable
private fun ScreenColumn(
    modifier: Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = 16.dp),
        ) { content() }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfilePreview() {
    PassReadyTheme { ProfileScreen(isAdmin = false, onAdminLogin = {}, onOpenAdminPanel = {}, onSuggestChange = {}, onLogout = {}) }
}

@Preview(showBackground = true)
@Composable
private fun AdminLoginPreview() {
    PassReadyTheme { AdminLoginScreen(state = LoginUiState(), onBack = {}, onSubmit = { _, _ -> }, onInputChanged = {}) }
}

@Preview(showBackground = true)
@Composable
private fun AdminLoginErrorPreview() {
    PassReadyTheme {
        AdminLoginScreen(
            state = LoginUiState(error = "Wrong email or password."),
            onBack = {},
            onSubmit = { _, _ -> },
            onInputChanged = {},
        )
    }
}
