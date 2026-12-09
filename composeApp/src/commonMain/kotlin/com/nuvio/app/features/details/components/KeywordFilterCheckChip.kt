package com.nuvio.app.features.details.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.UnwantedKeywordsScope
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.details_keyword_filter_check
import nuvio.composeapp.generated.resources.details_keyword_filter_checking
import nuvio.composeapp.generated.resources.details_keyword_filter_show_keywords
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_empty
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_list
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_scope_active
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_scope_global
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_scope_profile
import org.jetbrains.compose.resources.stringResource

/**
 * Compact icon-only action that asks the keyword filter to check the current title manually.
 *
 * The automatic check runs silently in the background; this chip is the explicit path that also
 * consults MDBList when the user enabled it in settings. It sits next to the Parents Guide badge
 * when the user picks that placement, so it stays visually aligned with the guide action. Holding
 * the chip reveals the active keyword list, which makes it easy to review what is being checked
 * without leaving the details screen.
 */
@Composable
internal fun KeywordFilterCheckChip(
    inProgress: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    var showKeywords by remember { mutableStateOf(false) }
    val settings by MetaScreenSettingsRepository.uiState.collectAsStateWithLifecycle()
    val accessibleName = stringResource(
        if (inProgress) {
            Res.string.details_keyword_filter_checking
        } else {
            Res.string.details_keyword_filter_check
        },
    )
    val showKeywordsLabel = stringResource(Res.string.details_keyword_filter_show_keywords)
    Row(
        modifier = modifier
            .clip(MetaBadgeShape)
            .background(tokens.colors.textPrimary.copy(alpha = tokens.opacity.hover))
            .combinedClickable(
                enabled = !inProgress,
                role = Role.Button,
                onClickLabel = accessibleName,
                onLongClickLabel = showKeywordsLabel,
                onLongClick = { showKeywords = true },
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) { contentDescription = accessibleName }
            .padding(MetaBadgePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Tag,
            contentDescription = null,
            tint = tokens.colors.textMuted,
            modifier = Modifier.size(14.dp),
        )
        if (inProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = tokens.colors.textMuted,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(14.dp),
            )
        }
    }

    if (showKeywords) {
        KeywordFilterKeywordsSheet(
            keywords = settings.unwantedKeywords,
            scope = settings.unwantedKeywordsScope,
            onDismiss = { showKeywords = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun KeywordFilterKeywordsSheet(
    keywords: List<String>,
    scope: UnwantedKeywordsScope,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val tokens = MaterialTheme.nuvio
    val dismiss: () -> Unit = {
        coroutineScope.launch {
            dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
        }
    }

    NuvioModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = nuvioSafeBottomPadding(20.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.settings_meta_unwanted_keywords_list),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.colors.textPrimary,
            )
            Text(
                text = stringResource(
                    Res.string.settings_meta_unwanted_keywords_scope_active,
                    stringResource(
                        when (scope) {
                            UnwantedKeywordsScope.PROFILE ->
                                Res.string.settings_parents_guide_indicator_scope_profile
                            UnwantedKeywordsScope.GLOBAL ->
                                Res.string.settings_parents_guide_indicator_scope_global
                        },
                    ),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )
            if (keywords.isEmpty()) {
                Text(
                    text = stringResource(Res.string.settings_meta_unwanted_keywords_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textMuted,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    keywords.forEach { keyword ->
                        KeywordPreviewChip(keyword)
                    }
                }
            }
        }
    }
}

@Composable
private fun KeywordPreviewChip(keyword: String) {
    val tokens = MaterialTheme.nuvio
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tokens.colors.overlaySelected,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, tokens.colors.borderStrong),
    ) {
        Text(
            text = keyword,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
