package com.example.passready.ui.admin

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.data.sources.CloudState
import com.example.passready.ui.components.CountryPickerField
import com.example.passready.ui.components.SectionCard
import com.example.passready.ui.theme.PassReadyTheme
import java.io.File

/** The More tab: locked for normal users, the admin panel once logged in. */
@Composable
fun AdminPanelRoute(
    onEdit: (passportCode: String, destinationCode: String) -> Unit,
    onGoToProfile: () -> Unit,
    onReviewSuggestions: () -> Unit,
    viewModel: AdminPanelViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.onMessageShown()
        }
    }

    if (!state.isAdmin) {
        LockedScreen(onGoToProfile)
    } else {
        AdminPanelScreen(
            state = state,
            onPassportSelected = viewModel::onPassportSelected,
            onDestinationSelected = viewModel::onDestinationSelected,
            onEdit = {
                val passport = state.passport ?: return@AdminPanelScreen
                val destination = state.destination ?: return@AdminPanelScreen
                onEdit(passport.code, destination.code)
            },
            onExport = { viewModel.export { file -> context.shareJsonFile(file) } },
            onReset = viewModel::resetToOriginal,
            onUpload = viewModel::uploadToCloud,
            onReviewSuggestions = onReviewSuggestions,
            onLogout = viewModel::logout,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    state: AdminPanelState,
    onPassportSelected: (Country?) -> Unit,
    onDestinationSelected: (Country?) -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onReset: () -> Unit,
    onUpload: () -> Unit,
    onReviewSuggestions: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var confirmUpload by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    "Admin panel",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onLogout) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Log out")
                }
            }
            Text("Edit the sources", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)

            // Users' suggestions
            SectionCard(emoji = "📬", title = "Suggestions") {
                Text(
                    text = when (state.pendingSuggestions) {
                        0 -> "No suggestions waiting. New ones from users appear here straight away."
                        1 -> "1 suggestion is waiting for your review."
                        else -> "${state.pendingSuggestions} suggestions are waiting for your review."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.pendingSuggestions > 0) {
                    Button(onClick = onReviewSuggestions, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                        Icon(Icons.Filled.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Review suggestions (${state.pendingSuggestions})")
                    }
                } else {
                    OutlinedButton(onClick = onReviewSuggestions, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                        Icon(Icons.Filled.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("See all suggestions")
                    }
                }
            }

            // Pick what to edit
            SectionCard(emoji = "✏️", title = "Choose a trip") {
                Text(
                    text = "Pick a passport and a destination to edit their rules, length of stay, forms and sources. " +
                        "Pick a destination without data to add it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                CountryPickerField(
                    label = "Passport",
                    countries = state.countries,
                    selected = state.passport,
                    onSelected = onPassportSelected,
                    placeholder = "Search a passport…",
                    clearable = true,
                )
                Spacer(Modifier.height(8.dp))
                CountryPickerField(
                    label = "Destination",
                    countries = state.destinations,
                    selected = state.destination,
                    onSelected = onDestinationSelected,
                    placeholder = "Search a destination…",
                    clearable = true,
                )
                if (state.destination != null && !state.destinationHasData) {
                    Text(
                        text = "➕ ${state.destination.name} has no data yet. Saving will add it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onEdit,
                    enabled = state.canEdit,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = when {
                            !state.canEdit -> "Choose a passport and destination"
                            state.destinationHasData -> "Edit requirements"
                            else -> "Add requirements"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            // Quick picks
            if (state.withData.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Destinations with data (${state.withData.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.withData.filter { it.code != state.passport?.code }.forEach { country ->
                            val selected = country.code == state.destination?.code
                            Row(
                                modifier = Modifier
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        CircleShape,
                                    )
                                    .clickable { onDestinationSelected(country) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(country.flag, fontSize = 16.sp)
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    country.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Firebase
            SectionCard(emoji = "☁️", title = "Firebase") {
                Text(
                    text = when (val cloud = state.cloud) {
                        CloudState.Connecting -> "Connecting to Firebase… (no internet?) The app uses the data on this phone meanwhile."
                        CloudState.Empty -> "Firebase has no data yet. Upload it once, then every phone reads it from Firebase " +
                            "and your edits reach everyone."
                        is CloudState.Unavailable -> "Firebase can't be used: ${cloud.reason} The app uses the data on this phone."
                        is CloudState.Live -> "Live: ${cloud.destinations.size} destinations in Firebase. " +
                            "Your edits reach every phone within seconds."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.cloud == CloudState.Empty) {
                    Button(
                        onClick = { confirmUpload = true },
                        enabled = !state.isUploading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        if (state.isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.size(8.dp))
                        Text(if (state.isUploading) "Uploading…" else "Upload data to Firebase")
                    }
                }
            }

            // Data file
            SectionCard(emoji = "🗂", title = "Data file") {
                Text(
                    text = when {
                        state.isLive -> "Every phone reads the data from Firebase. Export saves it as a JSON file."
                        state.isEdited -> "Using your edited copy, saved on this phone."
                        else -> "Using the original data bundled with the app."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Export JSON")
                }
                if (state.isEdited || state.isLive) {
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        enabled = !state.isUploading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Reset to original data")
                    }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all changes?") },
            text = {
                Text(
                    if (state.isLive) {
                        "The data in Firebase is replaced with the original data bundled with the app, on every phone. " +
                            "Every edit is lost. Export first if you want to keep a copy."
                    } else {
                        "Every edit made on this phone will be lost and the original data comes back. Export first if you want to keep a copy."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onReset() }) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }

    if (confirmUpload) {
        AlertDialog(
            onDismissRequest = { confirmUpload = false },
            title = { Text("Upload to Firebase?") },
            text = {
                Text(
                    "The ${state.withData.size} destinations on this phone are copied to Firebase. " +
                        "From then on every phone shows them, and your edits are saved in Firebase."
                )
            },
            confirmButton = { TextButton(onClick = { confirmUpload = false; onUpload() }) { Text("Upload") } },
            dismissButton = { TextButton(onClick = { confirmUpload = false }) { Text("Cancel") } },
        )
    }
}

/** What a normal user sees in the More tab. */
@Composable
private fun LockedScreen(onGoToProfile: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp),
                )
            }
            Text("Admin tools", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                text = "Log in as admin from your Profile to edit the official sources.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            OutlinedButton(onClick = onGoToProfile, shape = MaterialTheme.shapes.medium) {
                Text("Go to Profile")
            }
        }
    }
}

/** Opens the share sheet with the JSON file (via FileProvider, see AndroidManifest.xml). */
private fun Context.shareJsonFile(file: File) {
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, file.name)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        startActivity(Intent.createChooser(send, "Export sources JSON"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No app found to share the file", Toast.LENGTH_SHORT).show()
    }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun AdminPanelPreview() {
    val ro = Country("RO", "Romania")
    PassReadyTheme {
        AdminPanelScreen(
            state = AdminPanelState(
                isAdmin = true,
                countries = listOf(ro, Country("FR", "France")),
                passport = ro,
                destination = Country("FR", "France"),
                withData = listOf(Country("AF", "Afghanistan"), Country("AL", "Albania")),
                isEdited = true,
                cloud = CloudState.Empty,
                pendingSuggestions = 2,
            ),
            onPassportSelected = {}, onDestinationSelected = {}, onEdit = {}, onExport = {}, onReset = {}, onUpload = {},
            onReviewSuggestions = {}, onLogout = {},
        )
    }
}
