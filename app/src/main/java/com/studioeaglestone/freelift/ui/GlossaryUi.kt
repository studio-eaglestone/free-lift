package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.i18n.AppStrings

/** Matches `{term_<id>}` markers inside language-pack strings. */
val GLOSSARY_TERM_MARKER = Regex("\\{term_([a-z0-9_]+)\\}")

/** Glossary ids shown in the training style help dialog. */
val STYLE_GLOSSARY_IDS = listOf("5x5", "set", "rep", "increase", "deload", "cycle")

/**
 * Renders text with clickable glossary terms. Each `{term_<id>}` marker becomes
 * `glossary.<id>.term` from the language pack and opens [GlossaryDialog].
 */
@Composable
fun GlossaryText(
    text: String,
    strings: AppStrings,
    onTermClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
) {
    val linkColor = MaterialTheme.colorScheme.primary
    Text(
        text = glossaryAnnotatedString(text, strings, linkColor, onTermClick),
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        textAlign = textAlign,
    )
}

private fun glossaryAnnotatedString(
    text: String,
    strings: AppStrings,
    linkColor: Color,
    onTermClick: (String) -> Unit,
) = buildAnnotatedString {
    var cursor = 0
    var index = 0
    for (match in GLOSSARY_TERM_MARKER.findAll(text)) {
        append(text, cursor, match.range.first)
        val termId = match.groupValues[1]
        val label = strings["glossary.$termId.term"]
        val tag = "glossary:$termId:${index++}"
        withLink(
            LinkAnnotation.Clickable(
                tag = tag,
                styles = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                    ),
                ),
                linkInteractionListener = { onTermClick(termId) },
            ),
        ) {
            append(label)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) append(text, cursor, text.length)
}

/** Plain-language definition dialog for one glossary term. */
@Composable
fun GlossaryDialog(
    termId: String,
    strings: AppStrings,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings["glossary.$termId.term"]) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = strings["glossary.$termId.short"],
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = strings["glossary.$termId.body"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["glossary.close"])
            }
        },
    )
}
