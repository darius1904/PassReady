package com.example.passready.ui.admin

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.model.Country
import com.example.passready.data.model.VisaCategory
import com.example.passready.data.sources.EditableCategories
import com.example.passready.data.sources.FormDraft
import com.example.passready.data.sources.PolicyDraft
import com.example.passready.data.sources.RuleDraft
import com.example.passready.ui.components.BackBar
import com.example.passready.ui.components.LoadingState
import com.example.passready.ui.components.SectionCard
import com.example.passready.ui.components.colors
import com.example.passready.ui.requirements.TripHeader
import com.example.passready.ui.theme.PassReadyTheme

@Composable
fun PolicyEditorRoute(
    onBack: () -> Unit,
    onPreview: (passportCode: String, destinationCode: String) -> Unit,
    viewModel: PolicyEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Leave only once, even if several reasons happen together (logged out + deleted).
    var left by remember { mutableStateOf(false) }
    val leave = { if (!left) { left = true; onBack() } }

    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.onMessageShown()
        }
    }
    LaunchedEffect(state.closed, isAdmin) { if (state.closed || !isAdmin) leave() }

    PolicyEditorScreen(
        state = state,
        actions = viewModel,
        onBack = leave,
        onPreview = { onPreview(state.passport.code, state.destination.code) },
    )
}

@Composable
fun PolicyEditorScreen(
    state: PolicyEditorState,
    actions: PolicyEditorActions,
    onBack: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val tryLeave = { if (state.hasChanges) confirmDiscard = true else onBack() }
    // System back gesture: ask before throwing away unsaved changes.
    BackHandler(enabled = state.hasChanges) { confirmDiscard = true }

    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BackBar(title = if (state.hasChanges) "Edit source  •  unsaved" else "Edit source", onBack = tryLeave)
            val draft = state.draft
            if (draft == null) {
                LoadingState("Loading…")
            } else {
                EditorContent(state, draft, actions, onPreview, onDelete = { confirmDelete = true })
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("Your edits for ${state.passport.name} → ${state.destination.name} haven't been saved.") },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; actions.discardChanges(); onBack() }) {
                    Text("Discard", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${state.destination.name}?") },
            text = { Text("All rules for every passport, the forms and the sources of ${state.destination.name} will be removed.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; actions.deleteDestination() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EditorContent(
    state: PolicyEditorState,
    draft: PolicyDraft,
    actions: PolicyEditorActions,
    onPreview: () -> Unit,
    onDelete: () -> Unit,
) {
    val destination = state.destination.name

    TripHeader(state.passport, state.destination)

    if (!draft.destinationExists) {
        InfoNote("➕ $destination isn't in the sources yet. Add at least one rule or source, then save to create it.")
    }

    // ----- Rules for this passport -----
    SectionCard(emoji = "🛂", title = "Rules for ${state.passport.name} passports") {
        Hint(
            "A passport can have several ways in (e.g. visa-free and eVisa). The easiest one is shown first. " +
                "Remove every rule to take this passport off $destination."
        )
        if (draft.rules.isEmpty()) {
            Hint("No rules: this passport isn't listed for $destination.")
        }
        draft.rules.forEachIndexed { i, rule ->
            RuleEditor(
                number = i + 1,
                rule = rule,
                onChange = { actions.updateRule(i, it) },
                onRemove = { actions.removeRule(i) },
            )
        }
        AddButton("Add rule", actions::addRule)
    }

    // ----- Entry / exit forms -----
    SectionCard(emoji = "📝", title = "Entry & exit forms") {
        Hint("Shared by every passport travelling to $destination.")
        draft.forms.forEachIndexed { i, form ->
            ItemBox(title = "Form ${i + 1}", onRemove = { actions.removeForm(i) }) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { actions.updateForm(i, form.copy(name = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Arrival card") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                UrlField(value = form.url, label = "Link", onChange = { actions.updateForm(i, form.copy(url = it)) })
            }
        }
        AddButton("Add form", actions::addForm)
    }

    // ----- Official sources -----
    SectionCard(emoji = "🏛", title = "Official sources") {
        Hint("Government pages for $destination. Shared by every passport.")
        draft.officialSources.forEachIndexed { i, url ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                UrlField(
                    value = url,
                    label = "Source ${i + 1}",
                    onChange = { actions.updateSource(i, it) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { actions.removeSource(i) }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove source ${i + 1}")
                }
            }
        }
        AddButton("Add source", actions::addSource)
    }

    // ----- Wikipedia -----
    SectionCard(emoji = "📖", title = "Wikipedia") {
        UrlField(value = draft.wikipedia, label = "Visa policy page (optional)", onChange = actions::updateWikipedia)
    }

    // ----- Problems + save -----
    if (state.problems.isNotEmpty()) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Fix before saving:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                state.problems.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }

    Button(
        onClick = actions::save,
        enabled = state.canSave,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        if (state.isSaving) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Text(if (state.hasChanges) "Save changes" else "No changes to save", style = MaterialTheme.typography.titleMedium)
        }
    }
    if (state.hasChanges) {
        TextButton(onClick = actions::discardChanges, modifier = Modifier.fillMaxWidth()) {
            Text("Undo all changes")
        }
    }
    OutlinedButton(
        onClick = onPreview,
        enabled = draft.destinationExists && !state.hasChanges,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
    ) {
        Text("Preview as a traveller")
    }

    if (draft.destinationExists) {
        OutlinedButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Delete $destination from the sources", color = MaterialTheme.colorScheme.error)
        }
    }
}

/** One rule: category chips (in the app's colours), stay and an optional label. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleEditor(number: Int, rule: RuleDraft, onChange: (RuleDraft) -> Unit, onRemove: () -> Unit) {
    ItemBox(title = "Rule $number", accent = rule.category.colors().accent, onRemove = onRemove) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditableCategories.forEach { category ->
                val colors = category.colors()
                FilterChip(
                    selected = rule.category == category,
                    onClick = { onChange(rule.copy(category = category)) },
                    label = { Text(category.label) },
                    leadingIcon = {
                        Box(Modifier.size(10.dp).background(colors.accent, CircleShape))
                    },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.soft),
                )
            }
        }
        OutlinedTextField(
            value = rule.duration,
            onValueChange = { onChange(rule.copy(duration = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Length of stay") },
            placeholder = { Text("e.g. Up to 90 days in 180 days.") },
            shape = MaterialTheme.shapes.medium,
        )
        OutlinedTextField(
            value = rule.name,
            onValueChange = { onChange(rule.copy(name = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Label (optional)") },
            placeholder = { Text("e.g. eVisitor only") },
            supportingText = { Text("Shown instead of “${rule.category.label}”.") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
    }
}

/** A bordered box with a title and a remove button, for one item in a list. */
@Composable
private fun ItemBox(
    title: String,
    onRemove: () -> Unit,
    accent: androidx.compose.ui.graphics.Color? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent ?: MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (accent != null) {
                    Box(Modifier.size(10.dp).background(accent, CircleShape))
                    Spacer(Modifier.size(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove $title")
                }
            }
            Column(Modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}

@Composable
private fun UrlField(value: String, label: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text("https://") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        shape = MaterialTheme.shapes.medium,
    )
}

@Composable
private fun AddButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(text)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun InfoNote(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text,
            modifier = Modifier.padding(14.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

// ---------- Preview ----------

private object NoActions : PolicyEditorActions {
    override fun updateRule(index: Int, rule: RuleDraft) {}
    override fun addRule() {}
    override fun removeRule(index: Int) {}
    override fun updateSource(index: Int, url: String) {}
    override fun addSource() {}
    override fun removeSource(index: Int) {}
    override fun updateForm(index: Int, form: FormDraft) {}
    override fun addForm() {}
    override fun removeForm(index: Int) {}
    override fun updateWikipedia(url: String) {}
    override fun save() {}
    override fun discardChanges() {}
    override fun deleteDestination() {}
}

@Preview(showBackground = true, heightDp = 1800)
@Composable
private fun PolicyEditorPreview() {
    val draft = PolicyDraft(
        rules = listOf(RuleDraft(VisaCategory.Eta, "eVisitor only", "Up to 3 months per visit.")),
        officialSources = listOf("https://immi.homeaffairs.gov.au/visas/getting-a-visa/visa-finder"),
        wikipedia = "https://en.wikipedia.org/wiki/Visa_policy_of_Australia",
        forms = listOf(FormDraft("Incoming Passenger Card", "https://www.abf.gov.au/")),
        destinationExists = true,
    )
    PassReadyTheme {
        PolicyEditorScreen(
            state = PolicyEditorState(
                passport = Country("RO", "Romania"),
                destination = Country("AU", "Australia"),
                draft = draft.copy(wikipedia = "en.wikipedia.org"),
                original = draft,
            ),
            actions = NoActions,
            onBack = {},
            onPreview = {},
        )
    }
}
