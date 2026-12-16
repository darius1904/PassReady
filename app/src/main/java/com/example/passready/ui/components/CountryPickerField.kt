package com.example.passready.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.passready.data.model.Country
import com.example.passready.ui.theme.PassReadyTheme

/**
 * A labelled text field that opens a searchable list of countries.
 * Tapping it clears the text so the user can type to filter; dismissing restores the selection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryPickerField(
    label: String,
    countries: List<Country>,
    selected: Country?,
    onSelected: (Country?) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search a country…",
    clearable: Boolean = false,
) {
    val focusManager = LocalFocusManager.current
    var expanded by remember { mutableStateOf(false) }
    // Keyed on the selection, so picking a country resets the text to its name.
    var query by rememberSaveable(selected?.code) { mutableStateOf(selected?.name.orEmpty()) }

    val isSearching = query.isNotBlank() && query != selected?.name
    val options = remember(query, countries) {
        if (!isSearching) countries
        else countries.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    fun close() {
        expanded = false
        query = selected?.name.orEmpty()
        focusManager.clearFocus()
    }

    Column(modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    expanded = true
                },
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused && query == selected?.name) query = "" },
                placeholder = {
                    Text(
                        text = selected?.name ?: placeholder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = selected?.let { country -> { Text(country.flag, fontSize = 22.sp) } },
                trailingIcon = {
                    if (clearable && selected != null && !expanded) {
                        IconButton(
                            onClick = { onSelected(null) },
                            modifier = Modifier.semantics { contentDescription = "Clear $label" },
                        ) {
                            Text("✕", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { close() },
                modifier = Modifier.heightIn(max = 320.dp),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                if (options.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No country matches \"$query\"") },
                        onClick = {},
                        enabled = false,
                    )
                }
                options.forEach { country ->
                    DropdownMenuItem(
                        text = { Text(country.name, style = MaterialTheme.typography.bodyLarge) },
                        leadingIcon = { Text(country.flag, fontSize = 20.sp) },
                        onClick = {
                            onSelected(country)
                            close()
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CountryPickerFieldPreview() {
    PassReadyTheme {
        CountryPickerField(
            label = "Your main passport",
            countries = listOf(Country("RO", "Romania"), Country("TH", "Thailand")),
            selected = Country("RO", "Romania"),
            onSelected = {},
        )
    }
}
