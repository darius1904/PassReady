package com.example.passready.ui.requirements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.data.model.DestinationFacts
import com.example.passready.data.model.Registration
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.model.VisaRequirement
import com.example.passready.data.model.VisaRule
import com.example.passready.ui.components.BackBar
import com.example.passready.ui.components.ErrorState
import com.example.passready.ui.components.LinkButton
import com.example.passready.ui.components.LoadingState
import com.example.passready.ui.components.SectionCard
import com.example.passready.ui.components.StatusChip
import com.example.passready.ui.components.UnofficialDataNote
import com.example.passready.ui.components.colors
import com.example.passready.ui.theme.PassReadyTheme

@Composable
fun RequirementsRoute(
    onBack: () -> Unit,
    viewModel: RequirementsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RequirementsScreen(uiState = uiState, onBack = onBack, onRetry = viewModel::load)
}

@Composable
fun RequirementsScreen(
    uiState: RequirementsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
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
                .widthIn(max = 600.dp)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            BackBar(title = "Entry requirements", onBack = onBack)
            when (uiState) {
                RequirementsUiState.Loading -> LoadingState("Checking requirements…")
                is RequirementsUiState.Error -> ErrorState(uiState.message, onRetry)
                is RequirementsUiState.Success -> RequirementContent(uiState.requirement)
            }
        }
    }
}

@Composable
private fun RequirementContent(requirement: VisaRequirement) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TripHeader(requirement.passport, requirement.destination)
        StatusCard(requirement.primaryRule, requirement.secondaryRule)

        requirement.exceptions.takeIf { it.isNotEmpty() }?.let { exceptions ->
            SectionCard(emoji = "💡", title = "Exceptions") {
                exceptions.forEach { exception ->
                    RuleLine(
                        rule = exception.rule,
                        prefix = exception.condition,
                    )
                }
            }
        }

        if (requirement.registrations.isNotEmpty()) {
            ArrivalCardSection(requirement.registrations)
        }

        requirement.passportValidity?.let { validity ->
            SectionCard(emoji = "🛂", title = "Passport validity") {
                Text(
                    text = validity.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "How long your passport must still be valid when you travel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!requirement.facts.isEmpty) {
            DestinationFactsSection(requirement.destination, requirement.facts)
        }

        requirement.embassyUrl?.let { url ->
            LinkButton(text = "Find your embassy or consulate", url = url)
        }

        UnofficialDataNote(Modifier.padding(top = 4.dp))
    }
}

@Composable
internal fun TripHeader(passport: Country, destination: Country) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(
            text = "${passport.flag}  →  ${destination.flag}",
            fontSize = 34.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = destination.name,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "For holders of a ${passport.name} passport",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The big coloured card with the main rule, how long you can stay and the application link. */
@Composable
internal fun StatusCard(primary: VisaRule, secondary: VisaRule?) {
    val colors = primary.category.colors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.soft),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(
                Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(colors.accent)
            )
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusChip(primary.category)
                Text(
                    text = primary.name.trimEnd('*'),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                primary.duration?.let { StayDuration(it) }
                primary.note?.let { NoteText(it) }
                primary.link?.let { LinkButton(text = applyText(primary.category), url = it) }

                if (secondary != null) {
                    HorizontalDivider(color = colors.accent.copy(alpha = 0.25f))
                    Text(
                        text = "Another option",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    RuleLine(secondary)
                }
            }
        }
    }
}

@Composable
private fun StayDuration(duration: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("🗓", fontSize = 18.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            // API durations are "30 days"; the sources file has full sentences ("Up to 90 days in 180 days.").
            text = if (duration.first().isDigit()) "Stay up to $duration" else duration,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NoteText(note: String) {
    Text(
        text = note,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A smaller rule (secondary rule or exception): chip, duration, note and link — each only if present. */
@Composable
internal fun RuleLine(rule: VisaRule, prefix: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        prefix?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        StatusChip(rule.category, text = rule.name.trimEnd('*'))
        rule.duration?.let { StayDuration(it) }
        rule.note?.let { NoteText(it) }
        rule.link?.let { LinkButton(text = applyText(rule.category), url = it) }
    }
}

private fun applyText(category: VisaCategory) = when (category) {
    VisaCategory.EVisa -> "Apply for the eVisa"
    VisaCategory.Eta -> "Apply for the eTA"
    VisaCategory.VisaOnArrival -> "Visa on arrival info"
    else -> "Official website"
}

@Composable
private fun ArrivalCardSection(registrations: List<Registration>) {
    SectionCard(emoji = "📝", title = "Arrival card required") {
        Text(
            text = "Fill this in before you arrive. It's not a visa, and the official form is usually free.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        registrations.forEach { registration ->
            Spacer(Modifier.height(4.dp))
            Text(
                text = registration.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            registration.duration?.let { NoteText("Valid for $it") }
            registration.note?.let { NoteText(it) }
            registration.link?.let { LinkButton(text = "Open the official form", url = it) }
        }
    }
}

@Composable
private fun DestinationFactsSection(destination: Country, facts: DestinationFacts) {
    SectionCard(emoji = "🌍", title = "About ${destination.name}") {
        listOfNotNull(
            facts.continent?.let { "Continent" to it },
            facts.capital?.let { "Capital" to it },
            facts.currency?.let { "Currency" to it },
            facts.phoneCode?.let { "Phone code" to it },
            facts.timezone?.let { "Time zone" to it },
        ).forEach { (label, value) ->
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    modifier = Modifier.weight(1.4f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

// ---------- Previews (data shaped like real API answers) ----------

private val romania = Country("RO", "Romania")

private val chinaPreview = VisaRequirement(
    passport = romania,
    destination = Country("CN", "China"),
    primaryRule = VisaRule("Visa not required", VisaCategory.VisaFree, duration = "30 days"),
    registrations = listOf(Registration("Arrival Card", link = "https://s.nia.gov.cn/ArrivalCardFillingPC/")),
    passportValidity = "Valid for period of stay",
    facts = DestinationFacts("Asia", "Beijing", "Yuan (CNY)", "+86", "UTC+08:00"),
)

private val chadPreview = VisaRequirement(
    passport = Country("DE", "Germany"),
    destination = Country("TD", "Chad"),
    primaryRule = VisaRule("eVisa", VisaCategory.EVisa, duration = "90 days", link = "https://evisa.td/"),
    passportValidity = "Valid on arrival",
)

@Composable
private fun Preview(state: RequirementsUiState) {
    PassReadyTheme { RequirementsScreen(uiState = state, onBack = {}, onRetry = {}) }
}

@Preview(name = "Visa-free + arrival card", showBackground = true, heightDp = 1300)
@Composable
private fun RequirementsChinaPreview() = Preview(RequirementsUiState.Success(chinaPreview))

@Preview(
    name = "eVisa (dark)", showBackground = true, heightDp = 900,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun RequirementsChadDarkPreview() = Preview(RequirementsUiState.Success(chadPreview))

@Preview(name = "2x font", showBackground = true, heightDp = 1800, fontScale = 2f)
@Composable
private fun RequirementsLargeFontPreview() = Preview(RequirementsUiState.Success(chadPreview))

@Preview(name = "Error", showBackground = true)
@Composable
private fun RequirementsErrorPreview() =
    Preview(RequirementsUiState.Error("No internet connection. Check your network and try again."))
