package com.example.passready.ui.suggestions

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.EditableCategories
import com.example.passready.data.sources.PolicyGroup
import com.example.passready.data.sources.isWebUrl
import com.example.passready.data.suggestions.Suggestion
import com.example.passready.data.suggestions.SuggestionDraft
import com.example.passready.data.suggestions.SuggestionStatus
import com.example.passready.ui.components.BackBar
import com.example.passready.ui.components.CountryPickerField
import com.example.passready.ui.components.SectionCard
import com.example.passready.ui.components.StatusChip
import com.example.passready.ui.components.colors
import com.example.passready.ui.theme.PassReadyTheme
import java.text.DateFormat
import java.util.Date

@Composable
fun SuggestRoute(onBack: () -> Unit, viewModel: SuggestViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.onMessageShown()
        }
    }
    SuggestScreen(
        state = state,
        onBack = onBack,
        onPassportSelected = viewModel::onPassportSelected,
        onDestinationSelected = viewModel::onDestinationSelected,
        onCategorySelected = viewModel::onCategorySelected,
        onDurationChanged = viewModel::onDurationChanged,
        onSourceChanged = viewModel::onSourceChanged,
        onCommentChanged = viewModel::onCommentChanged,
        onSend = viewModel::send,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuggestScreen(
    state: SuggestUiState,
    onBack: () -> Unit,
    onPassportSelected: (Country?) -> Unit,
    onDestinationSelected: (Country?) -> Unit,
    onCategorySelected: (VisaCategory?) -> Unit,
    onDurationChanged: (String) -> Unit,
    onSourceChanged: (String) -> Unit,
    onCommentChanged: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BackBar(title = "Suggest a change", onBack = onBack)
            Text(
                text = "Spotted a wrong or outdated rule? Tell us what it should be. The admin checks every suggestion " +
                    "before it changes the data for everyone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // 1. The trip
            SectionCard(emoji = "✈️", title = "Which trip?") {
                CountryPickerField(
                    label = "Passport",
                    countries = state.countries,
                    selected = state.passport,
                    onSelected = onPassportSelected,
                    placeholder = "Search a passport…",
                    clearable = true,
                )
                CountryPickerField(
                    label = "Destination",
                    countries = state.destinations,
                    selected = state.destination,
                    onSelected = onDestinationSelected,
                    placeholder = "Search a destination…",
                    clearable = true,
                )
                when (val current = state.current) {
                    CurrentInfo.None -> Unit
                    CurrentInfo.NoData -> Hint("The app has no data for this trip yet. Your suggestion can add it.")
                    is CurrentInfo.Known -> {
                        Text(
                            "The app says now:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RuleList(current.requirement.options)
                    }
                }
            }

            // 2. The suggestion
            SectionCard(emoji = "✏️", title = "What should it say?") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    EditableCategories.forEach { category ->
                        CategoryChip(
                            label = category.label,
                            dot = category.colors().accent,
                            selectedColor = category.colors().soft,
                            selected = state.draft.category == category,
                            onClick = { onCategorySelected(category) },
                        )
                    }
                    CategoryChip(
                        label = "Not sure, just a comment",
                        dot = MaterialTheme.colorScheme.outline,
                        selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                        selected = state.draft.category == null,
                        onClick = { onCategorySelected(null) },
                    )
                }
                if (state.draft.category != null) {
                    OutlinedTextField(
                        value = state.draft.duration,
                        onValueChange = onDurationChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Length of stay (optional)") },
                        placeholder = { Text("e.g. Up to 90 days in 180 days.") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                }
                OutlinedTextField(
                    value = state.draft.sourceUrl,
                    onValueChange = onSourceChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Official link (optional)") },
                    placeholder = { Text("https://…") },
                    singleLine = true,
                    isError = state.draft.sourceUrl.isNotBlank() && !state.draft.sourceUrl.isWebUrl(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    supportingText = { Text("A government or embassy page helps the admin approve it faster.") },
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = state.draft.comment,
                    onValueChange = onCommentChanged,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                    label = { Text(if (state.draft.category == null) "Comment" else "Comment (optional)") },
                    placeholder = { Text("What's wrong, and how do you know?") },
                    supportingText = { Text("${state.draft.comment.length} / ${SuggestionDraft.MAX_COMMENT}") },
                    shape = MaterialTheme.shapes.medium,
                )
            }

            state.problems.firstOrNull()?.let { Hint(it) }
            Button(
                onClick = onSend,
                enabled = state.canSend,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (state.isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Send suggestion", style = MaterialTheme.typography.titleMedium)
                }
            }

            // 3. What the user sent before
            if (state.mine.isNotEmpty()) {
                SectionCard(emoji = "📬", title = "Your suggestions (${state.mine.size})") {
                    state.mine.forEachIndexed { index, suggestion ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MySuggestionRow(suggestion, state.countries)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(label: String, dot: Color, selectedColor: Color, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Box(Modifier.size(10.dp).background(dot, CircleShape)) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = selectedColor),
    )
}

@Composable
private fun MySuggestionRow(suggestion: Suggestion, countries: List<Country>) {
    fun nameOf(code: String) = countries.firstOrNull { it.code == code } ?: Country(code, code)
    val passport = nameOf(suggestion.passportCode)
    val destination = nameOf(suggestion.destinationCode)
    Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${passport.flag} ${passport.name} → ${destination.flag} ${destination.name}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            StatusBadge(suggestion.status)
        }
        SuggestionSummary(suggestion)
        Text(
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(suggestion.createdAt)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------- Pieces shared with the admin's review screen ----------

/** The rules for a trip as coloured chips, each with its length of stay. */
@Composable
internal fun RuleList(options: List<PolicyGroup>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(option.category, text = option.name ?: option.category.label)
                option.durationOfStay?.let {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** What the suggestion proposes: rule, stay, link and comment. */
@Composable
internal fun SuggestionSummary(suggestion: Suggestion) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        suggestion.category?.let { category ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(category)
                if (suggestion.duration.isNotBlank()) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        suggestion.duration,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (suggestion.comment.isNotBlank()) {
            Text("“${suggestion.comment}”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        if (suggestion.sourceUrl.isNotBlank()) {
            Text(
                "🔗 ${suggestion.sourceUrl}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
internal fun StatusBadge(status: SuggestionStatus) {
    val (container, content) = when (status) {
        SuggestionStatus.Pending -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        SuggestionStatus.Approved -> VisaCategory.VisaFree.colors().let { it.accent to it.onAccent }
        SuggestionStatus.Rejected -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Text(
        text = status.label,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        modifier = Modifier.background(container, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
}

@Preview(showBackground = true, heightDp = 1300)
@Composable
private fun SuggestPreview() {
    val ro = Country("RO", "Romania")
    val au = Country("AU", "Australia")
    PassReadyTheme {
        SuggestScreen(
            state = SuggestUiState(
                countries = listOf(ro, au),
                draft = SuggestionDraft("RO", "AU", VisaCategory.Eta, "Up to 3 months.", "", "The eVisitor is free."),
                mine = listOf(
                    Suggestion("1", "RO", "AU", VisaCategory.Eta, "Up to 3 months.", "", "Free eVisitor.", "u", SuggestionStatus.Pending, 0L),
                    Suggestion("2", "RO", "DZ", null, "", "https://example.org", "Only for tours.", "u", SuggestionStatus.Approved, 0L),
                ),
            ),
            onBack = {}, onPassportSelected = {}, onDestinationSelected = {}, onCategorySelected = {},
            onDurationChanged = {}, onSourceChanged = {}, onCommentChanged = {}, onSend = {},
        )
    }
}
