package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.DialogOption
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.NuvioBottomSheetActionRow
import com.nuvio.app.core.ui.NuvioBottomSheetDivider
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import com.nuvio.app.features.details.imdbParentsGuideUrl
import com.nuvio.app.features.player.ParentalGuideCategoryDetail
import com.nuvio.app.features.player.ParentalGuideCategoryKey
import com.nuvio.app.features.player.ParentalGuideDetails
import com.nuvio.app.features.player.ParentalGuideRepository
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val ImdbTitleIdPattern = Regex("tt\\d+")

/**
 * In-app Parents Guide: every category with its dominant severity and descriptions (spoilers
 * hidden until revealed), plus the manually chosen compatibility indicator for this title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ParentsGuideSheet(
    imdbId: String,
    onOpenExternalUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    guideLoader: suspend (String) -> ParentalGuideDetails? = ParentalGuideRepository::getGuideDetails,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    // Indicator keys are always bare `tt...` ids, matching MetaDetails.imdbTitleId().
    val normalizedImdbId = remember(imdbId) { ImdbTitleIdPattern.find(imdbId)?.value ?: imdbId.trim() }
    var guide by remember(normalizedImdbId) { mutableStateOf<ParentalGuideDetails?>(null) }
    var isLoading by remember(normalizedImdbId) { mutableStateOf(true) }
    var showIndicatorPicker by remember(normalizedImdbId) { mutableStateOf(false) }
    var revealedSpoilers by remember(normalizedImdbId) { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(normalizedImdbId) {
        isLoading = true
        guide = runCatching { guideLoader(normalizedImdbId) }.getOrNull()
        isLoading = false
    }

    val indicatorState by ParentsGuideIndicatorRepository.uiState.collectAsStateWithLifecycle()
    val indicator = indicatorState.indicators[normalizedImdbId]
    val guideUrl = remember(normalizedImdbId) { imdbParentsGuideUrl(normalizedImdbId) }

    if (showIndicatorPicker) {
        ParentsGuideIndicatorPickerDialog(
            current = indicator,
            onSelect = { state ->
                ParentsGuideIndicatorRepository.setIndicator(normalizedImdbId, state)
                showIndicatorPicker = false
            },
            onClear = {
                ParentsGuideIndicatorRepository.setIndicator(normalizedImdbId, null)
                showIndicatorPicker = false
            },
            onDismiss = { showIndicatorPicker = false },
        )
    }

    NuvioModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title ?: stringResource(Res.string.details_parents_guide_button),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (title != null) {
                        Text(
                            text = stringResource(Res.string.details_parents_guide_button),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                ParentsGuideIndicatorButton(
                    indicator = indicator,
                    onClick = { showIndicatorPicker = true },
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            NuvioBottomSheetDivider()

            when {
                isLoading -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    NuvioLoadingIndicator(size = 32.dp)
                }

                guide == null -> Text(
                    text = stringResource(Res.string.parents_guide_sheet_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                )

                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ParentalGuideCategoryKey.entries.forEach { categoryKey ->
                        val detail = guide?.categories?.firstOrNull { it.key == categoryKey }
                        ParentsGuideCategoryEntry(
                            categoryKey = categoryKey,
                            detail = detail,
                            revealedSpoilers = revealedSpoilers,
                            onReveal = { reviewKey ->
                                revealedSpoilers = revealedSpoilers + reviewKey
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            if (guideUrl != null) {
                NuvioBottomSheetDivider()
                NuvioBottomSheetActionRow(
                    title = stringResource(Res.string.parents_guide_open_imdb),
                    icon = Icons.Rounded.OpenInNew,
                    onClick = { onOpenExternalUrl(guideUrl) },
                )
            }
        }
    }
}

@Composable
private fun ParentsGuideIndicatorButton(
    indicator: ParentsGuideCompatibility?,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val containerColor = if (indicator != null) {
        parentsGuideCompatibilityColor(indicator).copy(alpha = 0.14f)
    } else {
        tokens.colors.textPrimary.copy(alpha = tokens.opacity.hover)
    }
    Row(
        modifier = Modifier
            .widthIn(max = 170.dp)
            .clip(MetaBadgeShape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (indicator != null) {
            ParentsGuideCompatibilityIcon(state = indicator, contentDescription = null, iconSize = 16.dp)
            Text(
                text = parentsGuideCompatibilityLabel(indicator),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(Res.string.parents_guide_indicator_evaluate),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.colors.textMuted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ParentsGuideCategoryEntry(
    categoryKey: ParentalGuideCategoryKey,
    detail: ParentalGuideCategoryDetail?,
    revealedSpoilers: Set<String>,
    onReveal: (String) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = categoryLabel(categoryKey),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
            )
            SeverityChip(text = severityLabel(detail))
        }
        if (detail != null && detail.totalVotes > 0) {
            val dominantVotes = detail.severityVotes
                .firstOrNull { it.level == detail.dominantSeverity }
                ?.votes
            if (dominantVotes != null) {
                Text(
                    text = stringResource(
                        Res.string.parents_guide_votes_summary,
                        dominantVotes,
                        detail.totalVotes,
                        severityLabel(detail),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
            }
            if (detail.severityVotes.isNotEmpty()) {
                Text(
                    text = severityBreakdownText(detail),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.colors.textMuted,
                )
            }
        }
        detail?.reviews?.forEachIndexed { index, review ->
            val reviewKey = "${categoryKey}_$index"
            if (review.isSpoiler && reviewKey !in revealedSpoilers) {
                Text(
                    text = stringResource(Res.string.parents_guide_spoiler_hidden),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.warning,
                    modifier = Modifier.clickable { onReveal(reviewKey) },
                )
            } else {
                Text(
                    text = review.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textSecondary,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}

@Composable
private fun SeverityChip(text: String) {
    Box(
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(999.dp),
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun categoryLabel(key: ParentalGuideCategoryKey): String = stringResource(
    when (key) {
        ParentalGuideCategoryKey.NUDITY -> Res.string.parental_nudity
        ParentalGuideCategoryKey.VIOLENCE -> Res.string.parental_violence
        ParentalGuideCategoryKey.PROFANITY -> Res.string.parental_profanity
        ParentalGuideCategoryKey.ALCOHOL -> Res.string.parental_alcohol
        ParentalGuideCategoryKey.FRIGHTENING -> Res.string.parental_frightening
    },
)

@Composable
private fun severityLabel(detail: ParentalGuideCategoryDetail?): String =
    severityLevelLabel(detail?.dominantSeverity)

@Composable
private fun severityBreakdownText(detail: ParentalGuideCategoryDetail): String {
    val parts = mutableListOf<String>()
    for (vote in detail.severityVotes) {
        parts += stringResource(
            Res.string.parents_guide_entry_pair,
            severityLevelLabel(vote.level),
            vote.votes,
        )
    }
    return parts.joinToString(" · ")
}

@Composable
private fun severityLevelLabel(level: String?): String = when (level) {
    null -> stringResource(Res.string.parental_severity_unknown)
    "none" -> stringResource(Res.string.parental_severity_none)
    "mild" -> stringResource(Res.string.parental_severity_mild)
    "moderate" -> stringResource(Res.string.parental_severity_moderate)
    "severe" -> stringResource(Res.string.parental_severity_severe)
    else -> level
}

@Composable
private fun ParentsGuideIndicatorPickerDialog(
    current: ParentsGuideCompatibility?,
    onSelect: (ParentsGuideCompatibility) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    DialogSurface(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.parents_guide_indicator_picker_title),
    ) {
        ParentsGuideCompatibility.entries.forEach { state ->
            DialogOption(
                text = parentsGuideCompatibilityLabel(state),
                description = parentsGuideCompatibilityDescription(state),
                selected = current == state,
                onClick = { onSelect(state) },
                leading = {
                    ParentsGuideCompatibilityIcon(
                        state = state,
                        contentDescription = null,
                        iconSize = 20.dp,
                    )
                },
            )
        }
        if (current != null) {
            DialogOption(
                text = stringResource(Res.string.parents_guide_indicator_clear),
                selected = false,
                onClick = onClear,
                role = Role.Button,
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.nuvio.colors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun parentsGuideCompatibilityDescription(state: ParentsGuideCompatibility): String =
    stringResource(
        when (state) {
            ParentsGuideCompatibility.NO_INCOMPATIBILITY ->
                Res.string.parents_guide_indicator_none_description
            ParentsGuideCompatibility.POSSIBLE ->
                Res.string.parents_guide_indicator_possible_description
            ParentsGuideCompatibility.IDENTIFIED ->
                Res.string.parents_guide_indicator_identified_description
            ParentsGuideCompatibility.UNCONFIRMED ->
                Res.string.parents_guide_indicator_unconfirmed_description
        },
    )
