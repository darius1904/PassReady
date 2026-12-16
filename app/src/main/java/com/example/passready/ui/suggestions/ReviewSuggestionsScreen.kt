package com.example.passready.ui.suggestions

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.PolicyGroup
import com.example.passready.data.sources.SourcedRequirement
import com.example.passready.data.suggestions.Suggestion
import com.example.passready.data.suggestions.SuggestionStatus
import com.example.passready.ui.components.BackBar
import com.example.passready.ui.components.LoadingState
import com.example.passready.ui.components.SectionCard
import com.example.passready.ui.components.openUrl
import com.example.passready.ui.theme.PassReadyTheme

@Composable
fun ReviewSuggestionsRoute(
    onBack: () -> Unit,
    onOpenEditor: (passportCode: String, destinationCode: String) -> Unit,
    viewModel: ReviewSuggestionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busy by viewModel.busyIds.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.onMessageShown()
        }
    }
    ReviewSuggestionsScreen(
        state = state,
        busyIds = busy,
        onBack = onBack,
        onApprove = viewModel::approve,
        onMarkApproved = viewModel::markApproved,
        onReject = viewModel::reject,
        onOpenEditor = { onOpenEditor(it.passportCode, it.destinationCode) },
        onOpenLink = { context.openUrl(it) },
    )
}

@Composable
fun ReviewSuggestionsScreen(
    state: ReviewUiState,
    busyIds: Set<String>,
    onBack: () -> Unit,
    onApprove: (Suggestion) -> Unit,
    onMarkApproved: (Suggestion) -> Unit,
    onReject: (Suggestion) -> Unit,
    onOpenEditor: (Suggestion) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 560.dp).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 16.dp)) {
            BackBar(title = "Suggestions", onBack = onBack)
            when (state) {
                ReviewUiState.Loading -> LoadingState("Loading suggestions…")
                is ReviewUiState.Error -> CenterText(state.message)
                is ReviewUiState.Loaded -> if (state.items.isEmpty()) {
                    CenterText("No suggestions yet. When users send one from their Profile, it appears here straight away.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        item {
                            Text(
                                "${state.pendingCount} waiting for review",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        items(state.items, key = { it.suggestion.id }) { item ->
                            ReviewCard(
                                item = item,
                                busy = item.suggestion.id in busyIds,
                                onApprove = { onApprove(item.suggestion) },
                                onMarkApproved = { onMarkApproved(item.suggestion) },
                                onReject = { onReject(item.suggestion) },
                                onOpenEditor = { onOpenEditor(item.suggestion) },
                                onOpenLink = onOpenLink,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(
    item: ReviewItem,
    busy: Boolean,
    onApprove: () -> Unit,
    onMarkApproved: () -> Unit,
    onReject: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val suggestion = item.suggestion
    SectionCard(
        emoji = item.destination.flag,
        title = "${item.passport.flag} ${item.passport.name} → ${item.destination.name}",
    ) {
        StatusBadge(suggestion.status)

        Label("The app says now")
        val options = item.current?.options.orEmpty()
        if (options.isEmpty()) {
            Text("No data for this trip.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            RuleList(options)
        }

        Label("Suggested")
        SuggestionSummary(suggestion)
        if (suggestion.sourceUrl.isNotBlank()) {
            TextButton(onClick = { onOpenLink(suggestion.sourceUrl) }) { Text("Open the link") }
        }

        if (suggestion.status == SuggestionStatus.Pending) {
            Spacer(Modifier.size(4.dp))
            if (busy) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                }
            } else {
                Button(
                    onClick = if (suggestion.changesData) onApprove else onMarkApproved,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(if (suggestion.changesData) "Approve and update the data" else "Approve (comment only)")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenEditor, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Open editor")
                    }
                    OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.size(6.dp))
                        Text("Reject", color = MaterialTheme.colorScheme.error)
                    }
                }
                if (suggestion.changesData) {
                    TextButton(onClick = onMarkApproved, modifier = Modifier.fillMaxWidth()) {
                        Text("Edited it by hand? Mark as approved without changing the data")
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CenterText(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ReviewPreview() {
    val ro = Country("RO", "Romania")
    val au = Country("AU", "Australia")
    val current = SourcedRequirement(
        passport = ro, destination = au,
        options = listOf(PolicyGroup(VisaCategory.EVisa, durationOfStay = "Up to 3 months.", passportCodes = setOf("RO"))),
        officialSources = emptyList(), wikipedia = null, forms = emptyList(),
    )
    PassReadyTheme {
        ReviewSuggestionsScreen(
            state = ReviewUiState.Loaded(
                listOf(
                    ReviewItem(
                        Suggestion("1", "RO", "AU", VisaCategory.Eta, "Up to 3 months.", "https://immi.homeaffairs.gov.au",
                            "It's the free eVisitor.", "u", SuggestionStatus.Pending, 0L),
                        ro, au, current,
                    ),
                )
            ),
            busyIds = emptySet(),
            onBack = {}, onApprove = {}, onMarkApproved = {}, onReject = {}, onOpenEditor = {}, onOpenLink = {},
        )
    }
}
