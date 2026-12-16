package com.example.passready.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.data.model.OverviewGroup
import com.example.passready.data.model.VisaCategory
import com.example.passready.ui.components.BackBar
import com.example.passready.ui.components.ErrorState
import com.example.passready.ui.components.LoadingState
import com.example.passready.ui.components.StatusChip
import com.example.passready.ui.components.UnofficialDataNote
import com.example.passready.ui.components.colors
import com.example.passready.ui.theme.PassReadyTheme

@Composable
fun PassportOverviewRoute(
    onBack: () -> Unit,
    onDestinationClick: (passportCode: String, destinationCode: String) -> Unit,
    viewModel: PassportOverviewViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    PassportOverviewScreen(
        passport = viewModel.passport,
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::load,
        onDestinationClick = { onDestinationClick(viewModel.passport.code, it.code) },
    )
}

/** Every destination for one passport, grouped by status. Tap one for the full requirements. */
@Composable
fun PassportOverviewScreen(
    passport: Country,
    uiState: OverviewUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onDestinationClick: (Country) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .safeDrawingPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item { BackBar(title = "Where can I go?", onBack = onBack) }
            item { Header(passport) }

            when (uiState) {
                OverviewUiState.Loading -> item { LoadingState("Loading destinations…") }
                is OverviewUiState.Error -> item { ErrorState(uiState.message, onRetry) }
                is OverviewUiState.Success -> {
                    item { Summary(uiState.groups) }
                    uiState.groups.forEach { group ->
                        item(key = group.category.name) { GroupHeader(group) }
                        items(group.countries, key = { "${group.category.name}-${it.code}" }) { country ->
                            CountryRow(country, group.category, onClick = { onDestinationClick(country) })
                        }
                    }
                    item { UnofficialDataNote(Modifier.padding(top = 24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun Header(passport: Country) {
    Column(Modifier.padding(top = 4.dp, bottom = 16.dp)) {
        Text(passport.flag, fontSize = 40.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${passport.name} passport",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Tap a destination to see its full entry requirements.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(groups: List<OverviewGroup>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEach { StatusChip(it.category, text = "${it.title} · ${it.countries.size}") }
    }
}

@Composable
private fun GroupHeader(group: OverviewGroup) {
    Row(
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(12.dp)
                .background(group.category.colors().accent, CircleShape)
        )
        Spacer(Modifier.size(10.dp))
        Text(
            text = "${group.title} (${group.countries.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun CountryRow(country: Country, category: VisaCategory, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(country.flag, fontSize = 22.sp)
        Spacer(Modifier.size(12.dp))
        Text(
            text = country.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Box(
            Modifier
                .size(10.dp)
                .background(category.colors().accent, CircleShape)
        )
        Spacer(Modifier.size(12.dp))
        Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun PassportOverviewPreview() {
    PassReadyTheme {
        PassportOverviewScreen(
            passport = Country("RO", "Romania"),
            uiState = OverviewUiState.Success(
                listOf(
                    OverviewGroup(VisaCategory.VisaFree, "Visa-free", listOf(Country("RS", "Serbia"), Country("CN", "China"))),
                    OverviewGroup(VisaCategory.VisaOnArrival, "Visa on arrival or eVisa", listOf(Country("LB", "Lebanon"))),
                    OverviewGroup(VisaCategory.VisaRequired, "Visa required", listOf(Country("RU", "Russia"))),
                )
            ),
            onBack = {},
            onRetry = {},
            onDestinationClick = {},
        )
    }
}
