package com.example.passready.ui.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.model.VisaRule
import com.example.passready.data.sources.EntryForm
import com.example.passready.data.sources.PolicyGroup
import com.example.passready.data.sources.SourcedRequirement
import com.example.passready.ui.components.BackBar
import com.example.passready.ui.components.LinkButton
import com.example.passready.ui.components.LoadingState
import com.example.passready.ui.components.SectionCard
import com.example.passready.ui.requirements.RuleLine
import com.example.passready.ui.requirements.StatusCard
import com.example.passready.ui.requirements.TripHeader
import com.example.passready.ui.theme.PassReadyTheme

@Composable
fun SourcesResultRoute(
    onBack: () -> Unit,
    viewModel: SourcesResultViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SourcesResultScreen(state = state, onBack = onBack)
}

@Composable
fun SourcesResultScreen(state: SourcesResultState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            BackBar(title = "Requirements from official sources", onBack = onBack)
            when (state) {
                SourcesResultState.Loading -> LoadingState("Reading the sources…")
                is SourcesResultState.NoData -> NoDataContent(state.destination, state.available)
                is SourcesResultState.Success -> RequirementContent(state.requirement)
            }
        }
    }
}

@Composable
private fun RequirementContent(requirement: SourcedRequirement) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TripHeader(requirement.passport, requirement.destination)

        val main = requirement.options.firstOrNull()
        if (main != null) {
            StatusCard(primary = main.toRule(), secondary = null)
        } else {
            SectionCard(emoji = "🔎", title = "Your passport isn't listed") {
                Text(
                    text = "The data for ${requirement.destination.name} doesn't mention the " +
                        "${requirement.passport.name} passport yet. Check the official sources below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // A passport can be in several lists, e.g. visa-free by land and eVisa by air.
        val others = requirement.options.drop(1)
        if (others.isNotEmpty()) {
            SectionCard(emoji = "🔀", title = "Other ways in") {
                others.forEach { RuleLine(it.toRule()) }
            }
        }

        if (requirement.forms.isNotEmpty()) {
            FormsSection(requirement.forms)
        }

        if (requirement.officialSources.isNotEmpty()) {
            SectionCard(emoji = "🏛", title = "Official sources") {
                Text(
                    text = "Government pages these rules come from. Check them before you travel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                requirement.officialSources.forEach { url ->
                    LinkButton(text = url.hostLabel(), url = url)
                }
            }
        }

        requirement.wikipedia?.let { url ->
            SectionCard(emoji = "📖", title = "Read more") {
                LinkButton(text = "Visa policy of ${requirement.destination.name} on Wikipedia", url = url)
            }
        }

        Text(
            text = "Rules change: confirm with the destination's official immigration authority, " +
                "embassy or consulate before you travel.",
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FormsSection(forms: List<EntryForm>) {
    SectionCard(emoji = "📝", title = if (forms.size == 1) "Entry form required" else "Entry & exit forms") {
        Text(
            text = "Fill these in on the official website before you travel.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        forms.forEach { form ->
            Text(
                text = form.name,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            LinkButton(text = "Open the official form", url = form.url)
        }
    }
}

@Composable
private fun NoDataContent(destination: Country, available: List<Country>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(destination.flag, fontSize = 48.sp)
        Text(
            text = "No data for ${destination.name} yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "We're still collecting official sources. So far we have: " +
                available.joinToString { it.name } + ".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** "Free movement" in the stay text means EU-style freedom of movement, so say that instead of "Visa-free". */
private fun PolicyGroup.toRule() = VisaRule(
    name = name ?: if (category == VisaCategory.VisaFree && durationOfStay?.contains("free movement", ignoreCase = true) == true) {
        "Freedom of movement"
    } else {
        category.label
    },
    category = category,
    duration = durationOfStay,
)

/** "https://www.gov.uk/foreign-travel-advice" → "gov.uk" */
private fun String.hostLabel(): String =
    runCatching { toUri().host?.removePrefix("www.") }.getOrNull() ?: this

// ---------- Previews ----------

@Preview(showBackground = true, heightDp = 1500)
@Composable
private fun SourcesResultPreview() {
    PassReadyTheme {
        SourcesResultScreen(
            state = SourcesResultState.Success(
                SourcedRequirement(
                    passport = Country("RO", "Romania"),
                    destination = Country("AG", "Antigua and Barbuda"),
                    options = listOf(
                        PolicyGroup(VisaCategory.VisaFree, durationOfStay = "Usually up to 180 days.", passportCodes = setOf("RO")),
                    ),
                    officialSources = listOf("https://immigration.gov.ag/visa-requirements/"),
                    wikipedia = "https://en.wikipedia.org/wiki/Visa_policy_of_Antigua_and_Barbuda",
                    forms = listOf(EntryForm("Entry/Exit Form (Arrive Antigua)", "https://arriveantigua.com/")),
                )
            ),
            onBack = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SourcesNoDataPreview() {
    PassReadyTheme {
        SourcesResultScreen(
            state = SourcesResultState.NoData(Country("FR", "France"), listOf(Country("AF", "Afghanistan"), Country("AL", "Albania"))),
            onBack = {},
        )
    }
}
