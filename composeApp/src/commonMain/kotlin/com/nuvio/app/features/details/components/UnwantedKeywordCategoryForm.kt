package com.nuvio.app.features.details.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.MaxUnwantedKeywordCategoryNameLength
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_inappropriate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_possible
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_name
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_name_duplicate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_name_hint
import org.jetbrains.compose.resources.stringResource

/**
 * Inputs shared by the category editor dialog in Settings and by the category picker shown in the
 * details keyword sheet, so both validate names and kinds the same way.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnwantedKeywordCategoryForm(
    name: String,
    onNameChange: (String) -> Unit,
    kind: UnwantedKeywordCategoryKind,
    onKindChange: (UnwantedKeywordCategoryKind) -> Unit,
    isDuplicateName: Boolean,
    showKind: Boolean = true,
) {
    val tokens = MaterialTheme.nuvio
    OutlinedTextField(
        value = name,
        onValueChange = {
            if (it.length <= MaxUnwantedKeywordCategoryNameLength) onNameChange(it)
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = {
            Text(stringResource(Res.string.settings_meta_unwanted_keyword_category_name))
        },
        placeholder = {
            Text(stringResource(Res.string.settings_meta_unwanted_keyword_category_name_hint))
        },
        isError = isDuplicateName,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = tokens.colors.borderFocus.copy(alpha = tokens.opacity.strong),
            unfocusedBorderColor = tokens.colors.borderDefault.copy(alpha = tokens.opacity.medium),
            focusedContainerColor = tokens.colors.surface,
            unfocusedContainerColor = tokens.colors.surface,
            disabledContainerColor = tokens.colors.surface,
        ),
    )
    if (isDuplicateName) {
        Text(
            text = stringResource(
                Res.string.settings_meta_unwanted_keyword_category_name_duplicate,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.danger,
        )
    }
    // Subcategories inherit the indicator from their root, so only roots pick one here.
    if (showKind) {
        Text(
            text = stringResource(Res.string.settings_meta_unwanted_keyword_category_kind),
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.Medium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UnwantedKeywordCategoryKind.entries.forEach { option ->
                Chip(
                    label = stringResource(
                        when (option) {
                            UnwantedKeywordCategoryKind.INAPPROPRIATE ->
                                Res.string.settings_meta_unwanted_keyword_category_kind_inappropriate
                            UnwantedKeywordCategoryKind.POSSIBLE ->
                                Res.string.settings_meta_unwanted_keyword_category_kind_possible
                        },
                    ),
                    selected = kind == option,
                    onClick = { onKindChange(option) },
                    leadingIcon = {
                        ParentsGuideCompatibilityIcon(
                            state = option.indicator,
                            contentDescription = null,
                        )
                    },
                )
            }
        }
        Text(
            text = stringResource(Res.string.settings_meta_unwanted_keyword_category_kind_description),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textMuted,
        )
    }
}
