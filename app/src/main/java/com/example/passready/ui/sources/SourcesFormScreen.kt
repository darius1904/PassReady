package com.example.passready.ui.sources

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

@Composable
fun SourcesFormRoute(
    onGetRequirements: (passportCode: String, destinationCode: String) -> Unit,
    viewModel: SourcesFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SourcesFormScreen(
        state = state,
        onPassportSelected = viewModel::onPassportSelected,
        onDestinationSelected = viewModel::onDestinationSelected,
        onGetRequirements = {
            val passport = state.passport ?: return@SourcesFormScreen
            val destination = state.destination ?: return@SourcesFormScreen
            onGetRequirements(passport.code, destination.code)
        },
    )
}

@Composable
fun SourcesFormScreen(
    state: SourcesFormState,
    onPassportSelected: (Country) -> Unit,
    onDestinationSelected: (Country?) -> Unit,
    onGetRequirements: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            Header()
            Spacer(Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        text = "Plan your trip",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Pick your passport and where you're going. We'll show the rules with links to the official sources.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(24.dp))

                    CountryPickerField(
                        label = "Your passport",
                        countries = state.countries,
                        selected = state.passport,
                        onSelected = { it?.let(onPassportSelected) },
                        placeholder = "Search your passport…",
                    )
                    Spacer(Modifier.height(24.dp))

                    CountryPickerField(
                        label = "Destination",
                        countries = state.destinations,
                        selected = state.destination,
                        onSelected = onDestinationSelected,
                        placeholder = "Search a destination…",
                        clearable = true,
                    )
                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = onGetRequirements,
                        enabled = state.canSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            text = if (state.canSubmit) "Get requirements  →" else "Choose a destination",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (state.availableDestinations.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                AvailableDestinations(
                    destinations = state.availableDestinations.filter { it.code != state.passport?.code },
                    selectedCode = state.destination?.code,
                    onClick = onDestinationSelected,
                )
            }
        }
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Public, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.size(10.dp))
        Text(
            text = "Official sources",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
    Spacer(Modifier.height(28.dp))
    Text(
        text = "Check the rules at the source",
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = buildAnnotatedString {
            append("Entry rules gathered from ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("government websites") }
            append(", with length of stay and entry forms.")
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Quick picks: the destinations the data file already covers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvailableDestinations(
    destinations: List<Country>,
    selectedCode: String?,
    onClick: (Country) -> Unit,
) {
    Text(
        text = "Destinations with data so far (${destinations.size})",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(10.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        destinations.forEach { country ->
            val selected = country.code == selectedCode
            Row(
                modifier = Modifier
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        CircleShape,
                    )
                    .clickable { onClick(country) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(country.flag, fontSize = 16.sp)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = country.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun SourcesFormPreview() {
    val ro = Country("RO", "Romania")
    val al = Country("AL", "Albania")
    PassReadyTheme {
        SourcesFormScreen(
            state = SourcesFormState(
                countries = listOf(al, ro),
                passport = ro,
                destination = al,
                availableDestinations = listOf(Country("AF", "Afghanistan"), al, Country("DZ", "Algeria")),
            ),
            onPassportSelected = {},
            onDestinationSelected = {},
            onGetRequirements = {},
        )
    }
}
