package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.studioeaglestone.freelift.content.PendingContentUpdate
import com.studioeaglestone.freelift.i18n.AppStrings
import java.util.Locale
import kotlin.math.roundToInt

/** Consent dialog for new achievements or extra programs found on GitHub. */
@Composable
fun ContentUpdateDialog(
    pending: PendingContentUpdate,
    strings: AppStrings,
    busy: Boolean,
    failed: Boolean,
    onDownload: () -> Unit,
    onLater: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onLater() },
        title = { Text(strings["content.update_title"]) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    strings.format(
                        "content.update_body",
                        "achievements" to pending.catalog.achievements.size.toString(),
                        "programs" to pending.catalog.programs.size.toString(),
                        "size" to formatContentSize(pending.sizeBytes),
                    ),
                )
                if (failed) {
                    Text(
                        text = strings["content.update_failed"],
                        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (busy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDownload, enabled = !busy) {
                Text(strings["content.update_download"])
            }
        },
        dismissButton = {
            TextButton(onClick = onLater, enabled = !busy) {
                Text(strings["content.update_later"])
            }
        },
    )
}

private fun formatContentSize(bytes: Long): String {
    val kb = (bytes / 1024.0).coerceAtLeast(1.0)
    return if (kb >= 1024.0) {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        "${kb.roundToInt()} KB"
    }
}
