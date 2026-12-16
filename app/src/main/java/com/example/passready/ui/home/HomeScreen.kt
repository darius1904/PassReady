package com.example.passready.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.ui.components.CountryPickerField
import com.example.passready.ui.theme.PassReadyTheme

/** Stateful entry point: gets the ViewModel from Hilt and hands plain state down. */
@Composable
fun HomeRoute(
    onViewRequirements: (passportCode: String, destinationCode: String?) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        uiState = uiState,
        onPassportSelected = viewModel::onPassportSelected,
        onDestinationSelected = viewModel::onDestinationSelected,
        onViewRequirements = { viewModel.onViewRequirements(onViewRequirements) },
        onDismissMissingKeyDialog = viewModel::onDismissMissingKeyDialog,
    )
}

/** Stateless screen — easy to preview and test. */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onPassportSelected: (Country) -> Unit,
    onDestinationSelected: (Country?) -> Unit,
    onViewRequirements: () -> Unit,
    onDismissMissingKeyDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.showMissingKeyDialog) {
        MissingApiKeyDialog(onDismiss = onDismissMissingKeyDialog)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            BrandBar()
            Spacer(Modifier.height(28.dp))
            HeroHeader()
            Spacer(Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(Modifier.padding(24.dp)) {
                    PassportForm(
                        state = uiState,
                        onPassportSelected = onPassportSelected,
                        onDestinationSelected = onDestinationSelected,
                        onViewRequirements = onViewRequirements,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Disclaimer()
        }
    }
}

@Composable
private fun BrandBar() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("✈", color = MaterialTheme.colorScheme.onPrimary, fontSize = 18.sp)
        }
        Spacer(Modifier.size(10.dp))
        Text(
            text = "PassReady",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun HeroHeader() {
    Text(
        text = "Where can you travel?",
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Visa requirements for every passport, with links to the official application sites.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PassportForm(
    state: HomeUiState,
    onPassportSelected: (Country) -> Unit,
    onDestinationSelected: (Country?) -> Unit,
    onViewRequirements: () -> Unit,
) {
    Text(
        text = "Select your main passport",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Choose the passport you'll be traveling with. We'll show you visa requirements for every destination.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(24.dp))

    CountryPickerField(
        label = "Your main passport",
        countries = state.countries,
        selected = state.passport,
        onSelected = { country -> country?.let(onPassportSelected) },
        placeholder = "Search your passport…",
    )
    Spacer(Modifier.height(24.dp))

    CountryPickerField(
        label = "Destination (optional)",
        countries = state.destinations,
        selected = state.destination,
        onSelected = onDestinationSelected,
        placeholder = "Search a destination…",
        clearable = true,
    )
    Spacer(Modifier.height(24.dp))

    val passport = state.passport
    Text(
        text = buildAnnotatedString {
            if (passport == null) {
                append("Pick a passport to get started.")
            } else {
                append("Showing visa requirements for ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(passport.name)
                }
                append(".")
            }
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(14.dp))

    Button(
        onClick = onViewRequirements,
        enabled = passport != null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(
            text = when {
                passport == null -> "Choose a passport"
                state.destination != null -> "Check ${passport.name} → ${state.destination.name}"
                else -> "View ${passport.name} requirements  →"
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MissingApiKeyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("🔑", fontSize = 28.sp) },
        title = { Text("API key needed") },
        text = {
            Text(
                "Visa requirements come from the RapidAPI Visa Requirement API. Add your key to " +
                    "local.properties as RAPIDAPI_KEY=your_key, then rebuild the app.",
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        },
    )
}

@Composable
private fun Disclaimer() {
    Text(
        text = "Visa data comes from the Travel Buddy API and is unofficial. Always confirm with the " +
            "destination's official immigration authority before you travel.",
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

// ---------- Previews ----------

private val previewCountries = listOf(
    Country("FR", "France"),
    Country("JP", "Japan"),
    Country("RO", "Romania"),
    Country("TH", "Thailand"),
)

private val previewState = HomeUiState(
    countries = previewCountries,
    passport = previewCountries[2],
    destination = null,
)

@Composable
private fun HomePreview(state: HomeUiState) {
    PassReadyTheme {
        HomeScreen(
            uiState = state,
            onPassportSelected = {},
            onDestinationSelected = {},
            onViewRequirements = {},
            onDismissMissingKeyDialog = {},
        )
    }
}

@Preview(name = "Light", showBackground = true, heightDp = 900)
@Composable
private fun HomeLightPreview() = HomePreview(previewState)

@Preview(name = "Dark", showBackground = true, heightDp = 900, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeDarkPreview() = HomePreview(previewState.copy(destination = previewCountries[3]))

@Preview(name = "2x font", showBackground = true, heightDp = 1400, fontScale = 2f)
@Composable
private fun HomeLargeFontPreview() = HomePreview(previewState)

@Preview(name = "Missing key dialog", showBackground = true, heightDp = 900)
@Composable
private fun HomeMissingKeyPreview() = HomePreview(previewState.copy(showMissingKeyDialog = true))
