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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.i18n.AppStrings
import com.studioeaglestone.freelift.i18n.CatalogueOutcome
import com.studioeaglestone.freelift.i18n.DownloadOutcome
import com.studioeaglestone.freelift.i18n.LanguageOption
import com.studioeaglestone.freelift.i18n.LanguageOptionStatus
import com.studioeaglestone.freelift.i18n.LanguageRepository
import com.studioeaglestone.freelift.i18n.PackOperationError
import com.studioeaglestone.freelift.i18n.buildLanguageOptions
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Searchable language picker modeled after Android per-app language settings.
 * Search stays local. Network actions run only after the user confirms a dialog.
 */
@Composable
fun LanguagePickerDialog(
    strings: AppStrings,
    languageRepository: LanguageRepository,
    currentLocale: String,
    followSystem: Boolean,
    systemLocale: String,
    onSelectLocale: (String) -> Unit,
    onFollowSystem: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state by languageRepository.state.collectAsState()
    val options = remember(state) { buildLanguageOptions(state) }
    var query by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var pendingSearch by remember { mutableStateOf(false) }
    var searchMetered by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<LanguageOption?>(null) }
    var downloadMetered by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<LanguageOption?>(null) }
    var updateMetered by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<LanguageOption?>(null) }

    fun showMessage(text: String, isError: Boolean) {
        message = text
        messageIsError = isError
    }

    val trimmedQuery = query.trim()
    val normalizedQuery = normalizeSearch(trimmedQuery)
    val filtered = if (trimmedQuery.isEmpty()) {
        options
    } else {
        options.filter { option ->
            listOf(option.name, option.englishName, option.locale).any { value ->
                value.contains(trimmedQuery, ignoreCase = true) ||
                    normalizeSearch(value).contains(normalizedQuery)
            }
        }
    }
    val systemLabel = strings["settings.language_system"]
    val systemName = options.firstOrNull { it.locale == systemLocale }?.name ?: systemLocale
    val showSystem = trimmedQuery.isEmpty() ||
        systemLabel.contains(trimmedQuery, ignoreCase = true) ||
        normalizeSearch(systemLabel).contains(normalizedQuery) ||
        "system".startsWith(normalizedQuery) ||
        "follow system".contains(normalizedQuery)

    fun requestSearch() {
        if (busy) return
        message = null
        val status = languageRepository.networkStatus()
        if (!status.validated) {
            showMessage(strings["settings.language_offline"], isError = true)
            return
        }
        searchMetered = status.metered
        pendingSearch = true
    }

    fun onOptionClick(option: LanguageOption) {
        if (busy) return
        message = null
        if (option.status == LanguageOptionStatus.NOT_DOWNLOADED) {
            val status = languageRepository.networkStatus()
            if (!status.validated) {
                showMessage(strings["settings.language_offline"], isError = true)
                return
            }
            downloadMetered = status.metered
            pendingDownload = option
        } else {
            onSelectLocale(option.locale)
            onDismiss()
        }
    }

    fun requestUpdate(option: LanguageOption) {
        if (busy) return
        message = null
        val status = languageRepository.networkStatus()
        if (!status.validated) {
            showMessage(strings["settings.language_offline"], isError = true)
            return
        }
        updateMetered = status.metered
        pendingUpdate = option
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(strings["settings.language_picker_title"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(strings["settings.language_search"]) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                state.lastCheckedAt?.let { checkedAt ->
                    Text(
                        text = strings.format(
                            "settings.language_last_checked",
                            "date" to formatDateWithYear(checkedAt, currentLocale, true),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    if (showSystem) {
                        item(key = "system") {
                            LanguageRow(
                                label = systemLabel,
                                detail = strings.format("settings.language_system_current", "language" to systemName),
                                selected = followSystem,
                                enabled = !busy,
                                onClick = {
                                    onFollowSystem()
                                    onDismiss()
                                },
                            )
                        }
                    }
                    items(filtered, key = { it.locale }) { option ->
                        LanguageOptionRow(
                            option = option,
                            strings = strings,
                            currentLocale = currentLocale,
                            selected = !followSystem && option.locale == currentLocale,
                            enabled = !busy,
                            detail = optionDetail(option, strings, currentLocale),
                            onClick = { onOptionClick(option) },
                            onUpdate = { requestUpdate(option) },
                            onRemove = { pendingRemove = option },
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
                message?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (messageIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                OutlinedButton(
                    onClick = { requestSearch() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings["settings.language_search_online"])
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(strings["common.close"])
            }
        },
    )

    if (pendingSearch) {
        val bodyKey = if (searchMetered) {
            "settings.language_search_dialog_body_metered"
        } else {
            "settings.language_search_dialog_body"
        }
        AlertDialog(
            onDismissRequest = { if (!busy) pendingSearch = false },
            title = { Text(strings["settings.language_search_dialog_title"]) },
            text = { Text(strings[bodyKey]) },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        pendingSearch = false
                        busy = true
                        scope.launch {
                            when (val result = languageRepository.refreshCatalogue()) {
                                is CatalogueOutcome.Updated -> {
                                    if (result.newCount > 0) {
                                        showMessage(
                                            strings.format(
                                                "settings.language_new_found",
                                                "count" to result.newCount.toString(),
                                            ),
                                            isError = false,
                                        )
                                    } else {
                                        showMessage(strings["settings.language_up_to_date"], isError = false)
                                    }
                                }
                                is CatalogueOutcome.Failed -> showMessage(
                                    operationErrorText(strings, result.error, result.retryAtMillis, currentLocale),
                                    isError = true,
                                )
                            }
                            busy = false
                        }
                    },
                ) {
                    Text(strings["settings.language_search_action"])
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSearch = false }, enabled = !busy) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    pendingDownload?.let { option ->
        val bodyKey = if (downloadMetered) {
            "settings.language_download_dialog_body_metered"
        } else {
            "settings.language_download_dialog_body"
        }
        AlertDialog(
            onDismissRequest = { if (!busy) pendingDownload = null },
            title = {
                Text(
                    strings.format(
                        "settings.language_download_dialog_title",
                        "language" to option.name,
                    ),
                )
            },
            text = {
                Text(
                    strings.format(
                        bodyKey,
                        "size" to formatSize(option.sizeBytes ?: 0L),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        pendingDownload = null
                        busy = true
                        scope.launch {
                            when (val result = languageRepository.downloadPack(option.locale)) {
                                DownloadOutcome.Success -> {
                                    busy = false
                                    onSelectLocale(option.locale)
                                    onDismiss()
                                }
                                is DownloadOutcome.Failed -> {
                                    showMessage(
                                        operationErrorText(strings, result.error, result.retryAtMillis, currentLocale),
                                        isError = true,
                                    )
                                    busy = false
                                }
                            }
                        }
                    },
                ) {
                    Text(strings["settings.language_download_action"])
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDownload = null }, enabled = !busy) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    pendingUpdate?.let { option ->
        val bodyKey = if (updateMetered) {
            "settings.language_download_dialog_body_metered"
        } else {
            "settings.language_download_dialog_body"
        }
        AlertDialog(
            onDismissRequest = { if (!busy) pendingUpdate = null },
            title = {
                Text(
                    strings.format(
                        "settings.language_update_dialog_title",
                        "language" to option.name,
                    ),
                )
            },
            text = {
                Text(
                    strings.format(
                        bodyKey,
                        "size" to formatSize(option.sizeBytes ?: 0L),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        pendingUpdate = null
                        busy = true
                        scope.launch {
                            when (val result = languageRepository.downloadPack(option.locale)) {
                                DownloadOutcome.Success -> {
                                    showMessage(strings["settings.language_updated"], isError = false)
                                }
                                is DownloadOutcome.Failed -> showMessage(
                                    operationErrorText(strings, result.error, result.retryAtMillis, currentLocale),
                                    isError = true,
                                )
                            }
                            busy = false
                        }
                    },
                ) {
                    Text(strings["settings.language_update_action"])
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUpdate = null }, enabled = !busy) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    pendingRemove?.let { option ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(strings["settings.language_remove_dialog_title"]) },
            text = {
                Text(
                    strings.format(
                        "settings.language_remove_dialog_body",
                        "language" to option.name,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRemove = null
                        val removedActive = (!followSystem && option.locale == currentLocale) ||
                            (followSystem && option.locale == systemLocale)
                        if (languageRepository.removeDownloaded(option.locale)) {
                            if (removedActive) {
                                onFollowSystem()
                                onDismiss()
                            }
                        } else {
                            showMessage(strings["settings.language_save_failed"], isError = true)
                        }
                    },
                ) {
                    Text(strings["settings.language_remove_action"])
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }
}

private fun optionDetail(option: LanguageOption, strings: AppStrings, displayLocale: String): String {
    val status = when (option.status) {
        LanguageOptionStatus.BUILT_IN -> strings["settings.language_status_builtin"]
        LanguageOptionStatus.DOWNLOADED -> strings["settings.language_status_downloaded"]
        LanguageOptionStatus.UPDATE_AVAILABLE -> strings["settings.language_status_update"]
        LanguageOptionStatus.NOT_DOWNLOADED -> strings["settings.language_status_not_downloaded"]
        LanguageOptionStatus.NO_LONGER_LISTED -> strings["settings.language_status_unlisted"]
    }
    val parts = mutableListOf(option.locale.uppercase(Locale.ROOT), status)
    option.sizeBytes?.let { parts += formatSize(it) }
    option.updatedAt?.let { parts += formatDateWithYear(it, displayLocale, true) }
    return parts.joinToString(" · ")
}

private fun formatSize(bytes: Long): String {
    val kb = (bytes / 1024.0).coerceAtLeast(1.0)
    return if (kb >= 1024.0) {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        "${kb.roundToInt()} KB"
    }
}

private fun operationErrorText(
    strings: AppStrings,
    error: PackOperationError,
    retryAtMillis: Long?,
    locale: String,
): String = when (error) {
    PackOperationError.RATE_LIMITED -> if (retryAtMillis != null) {
        strings.format(
            "settings.language_rate_limited",
            "time" to formatShortTime(retryAtMillis, locale),
        )
    } else {
        strings["settings.language_rate_limited_no_time"]
    }
    PackOperationError.NETWORK -> strings["settings.language_network_error"]
    PackOperationError.INVALID_PACK -> strings["settings.language_invalid_pack"]
    PackOperationError.STORAGE -> strings["settings.language_save_failed"]
}

private fun normalizeSearch(text: String): String {
    val lowered = text.lowercase().replace('đ', 'd')
    return Normalizer.normalize(lowered, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
}

@Composable
private fun LanguageOptionRow(
    option: LanguageOption,
    strings: AppStrings,
    currentLocale: String,
    selected: Boolean,
    enabled: Boolean,
    detail: String,
    onClick: () -> Unit,
    onUpdate: () -> Unit,
    onRemove: () -> Unit,
) {
    val removable = option.status == LanguageOptionStatus.DOWNLOADED ||
        option.status == LanguageOptionStatus.UPDATE_AVAILABLE ||
        option.status == LanguageOptionStatus.NO_LONGER_LISTED
    val updatable = option.status == LanguageOptionStatus.UPDATE_AVAILABLE
    Column(modifier = Modifier.fillMaxWidth()) {
        LanguageRow(
            label = option.name,
            detail = detail,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
        )
        if (updatable || removable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (updatable) {
                    TextButton(onClick = onUpdate, enabled = enabled) {
                        Text(strings["settings.language_update_action"])
                    }
                }
                if (removable) {
                    TextButton(onClick = onRemove, enabled = enabled) {
                        Text(strings["settings.language_remove_action"])
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageRow(
    label: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = enabled,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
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
