package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.i18n.AppStrings
import com.studioeaglestone.freelift.i18n.LanguagePack
import java.text.Normalizer

/**
 * Searchable language picker modeled after Android per-app language settings:
 * "Follow system language" stays at the top, languages use their native names,
 * and the search field filters the list as it grows.
 */
@Composable
fun LanguagePickerDialog(
    strings: AppStrings,
    languages: List<LanguagePack>,
    currentLocale: String,
    followSystem: Boolean,
    systemLocale: String,
    onSelectLocale: (String) -> Unit,
    onFollowSystem: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val sorted = remember(languages) { languages.sortedBy { it.name.lowercase() } }
    val trimmedQuery = query.trim()
    val normalizedQuery = normalizeSearch(trimmedQuery)
    val filtered = if (trimmedQuery.isEmpty()) {
        sorted
    } else {
        sorted.filter { pack ->
            listOf(pack.name, pack.englishName, pack.locale).any { value ->
                value.contains(trimmedQuery, ignoreCase = true) ||
                    normalizeSearch(value).contains(normalizedQuery)
            }
        }
    }
    val systemLabel = strings["settings.language_system"]
    val systemName = sorted.firstOrNull { it.locale == systemLocale }?.name ?: systemLocale
    val showSystem = trimmedQuery.isEmpty() ||
        systemLabel.contains(trimmedQuery, ignoreCase = true) ||
        normalizeSearch(systemLabel).contains(normalizedQuery) ||
        "system".startsWith(normalizedQuery) ||
        "follow system".contains(normalizedQuery)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings["settings.language_picker_title"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(strings["settings.language_search"]) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    if (showSystem) {
                        item(key = "system") {
                            LanguageRow(
                                label = systemLabel,
                                detail = strings.format("settings.language_system_current", "language" to systemName),
                                selected = followSystem,
                                onClick = {
                                    onFollowSystem()
                                    onDismiss()
                                },
                            )
                        }
                    }
                    items(filtered, key = { it.locale }) { pack ->
                        LanguageRow(
                            label = pack.name,
                            detail = pack.locale.uppercase(),
                            selected = !followSystem && pack.locale == currentLocale,
                            onClick = {
                                onSelectLocale(pack.locale)
                                onDismiss()
                            },
                        )
                    }
                    if (filtered.isEmpty() && !showSystem) {
                        item(key = "empty") {
                            Text(
                                text = strings["settings.language_no_results"],
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.close"])
            }
        },
    )
}

private fun normalizeSearch(text: String): String {
    val lowered = text.lowercase().replace('đ', 'd')
    return Normalizer.normalize(lowered, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
}

@Composable
private fun LanguageRow(
    label: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
