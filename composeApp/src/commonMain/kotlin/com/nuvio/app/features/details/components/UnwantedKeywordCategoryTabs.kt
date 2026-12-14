package com.nuvio.app.features.details.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_inappropriate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_possible
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Short indicator label used by the category tabs and their section header. */
internal val UnwantedKeywordCategoryKind.kindLabelResource: StringResource
    get() = when (this) {
        UnwantedKeywordCategoryKind.INAPPROPRIATE ->
            Res.string.settings_meta_unwanted_keyword_category_kind_inappropriate
        UnwantedKeywordCategoryKind.POSSIBLE ->
            Res.string.settings_meta_unwanted_keyword_category_kind_possible
    }

/**
 * Stable tag per tab. Tests must select tabs by tag because the card chips use the same labels.
 */
internal val UnwantedKeywordCategoryKind.tabTestTag: String
    get() = when (this) {
        UnwantedKeywordCategoryKind.INAPPROPRIATE -> "unwanted-keyword-kind-tab-inappropriate"
        UnwantedKeywordCategoryKind.POSSIBLE -> "unwanted-keyword-kind-tab-possible"
    }

/**
 * Two-tab selector that splits the keyword categories by the indicator they write on a match.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnwantedKeywordCategoryTabs(
    selectedKind: UnwantedKeywordCategoryKind,
    onKindSelected: (UnwantedKeywordCategoryKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    PrimaryTabRow(
        selectedTabIndex = UnwantedKeywordCategoryKind.entries.indexOf(selectedKind),
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = tokens.colors.textPrimary,
        divider = {},
    ) {
        UnwantedKeywordCategoryKind.entries.forEach { kind ->
            Tab(
                selected = selectedKind == kind,
                onClick = { onKindSelected(kind) },
                modifier = Modifier.testTag(kind.tabTestTag),
                selectedContentColor = tokens.colors.textPrimary,
                unselectedContentColor = tokens.colors.textMuted,
                text = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ParentsGuideCompatibilityIcon(
                            state = kind.indicator,
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(kind.kindLabelResource),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
    }
}
