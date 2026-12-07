package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.DialogOption
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val IndicatorImdbIdPattern = Regex("tt\\d+")

/**
 * Chip that opens the manual compatibility indicator picker for one title.
 *
 * Sits right next to the Parents Guide badge (which opens the IMDb page in the browser) so the
 * guide link and the user's own evaluation stay two separate actions. Renders nothing when
 * [imdbId] is not a valid IMDb title id, since indicators are keyed by the bare `tt...` id.
 *
 * Shows an edit icon plus the "Evaluate" label while no state was chosen, or the state's colored
 * icon and label afterwards. The accessible name is the picker title with the chosen state
 * appended, so screen readers can tell the two apart without relying on color.
 */
@Composable
internal fun ParentsGuideIndicatorButton(
    imdbId: String?,
    indicator: ParentsGuideCompatibility?,
    modifier: Modifier = Modifier,
    onCheckKeywords: (() -> Unit)? = null,
    checkInProgress: Boolean = false,
) {
    if (imdbId == null) return
    val normalizedImdbId = remember(imdbId) {
        IndicatorImdbIdPattern.find(imdbId)?.value ?: imdbId.trim()
    }
    var showIndicatorPicker by remember(normalizedImdbId) { mutableStateOf(false) }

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
            onCheckKeywords = onCheckKeywords,
            checkInProgress = checkInProgress,
        )
    }

    val tokens = MaterialTheme.nuvio
    val containerColor = if (indicator != null) {
        parentsGuideCompatibilityColor(indicator).copy(alpha = 0.14f)
    } else {
        tokens.colors.textPrimary.copy(alpha = tokens.opacity.hover)
    }
    val stateLabel = indicator?.let { parentsGuideCompatibilityLabel(it) }
    val pickerTitle = stringResource(Res.string.parents_guide_indicator_picker_title)
    val accessibleName = if (stateLabel != null) {
        "$pickerTitle, $stateLabel"
    } else {
        pickerTitle
    }
    Row(
        modifier = modifier
            .widthIn(max = 170.dp)
            .clip(MetaBadgeShape)
            .background(containerColor)
            .clickable(role = Role.Button) { showIndicatorPicker = true }
            .semantics(mergeDescendants = true) { contentDescription = accessibleName }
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
private fun ParentsGuideIndicatorPickerDialog(
    current: ParentsGuideCompatibility?,
    onSelect: (ParentsGuideCompatibility) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    onCheckKeywords: (() -> Unit)? = null,
    checkInProgress: Boolean = false,
) {
    DialogSurface(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.parents_guide_indicator_picker_title),
    ) {
        ParentsGuideIndicatorPickerContent(
            current = current,
            onSelect = onSelect,
            onClear = onClear,
            onCheckKeywords = onCheckKeywords,
            checkInProgress = checkInProgress,
        )
    }
}

/**
 * Standalone indicator picker dialog for hosts that render the Parents Guide badge themselves
 * (e.g. the details meta row when the indicator sits on the button). Normalizes [imdbId] the same
 * way [ParentsGuideIndicatorButton] does and writes through [ParentsGuideIndicatorRepository].
 */
@Composable
internal fun ParentsGuideIndicatorPicker(
    imdbId: String?,
    indicator: ParentsGuideCompatibility?,
    onDismiss: () -> Unit,
    onCheckKeywords: (() -> Unit)? = null,
    checkInProgress: Boolean = false,
) {
    if (imdbId == null) return
    val normalizedImdbId = remember(imdbId) {
        IndicatorImdbIdPattern.find(imdbId)?.value ?: imdbId.trim()
    }
    ParentsGuideIndicatorPickerDialog(
        current = indicator,
        onSelect = { state ->
            ParentsGuideIndicatorRepository.setIndicator(normalizedImdbId, state)
            onDismiss()
        },
        onClear = {
            ParentsGuideIndicatorRepository.setIndicator(normalizedImdbId, null)
            onDismiss()
        },
        onDismiss = onDismiss,
        onCheckKeywords = onCheckKeywords,
        checkInProgress = checkInProgress,
    )
}

/**
 * Indicator rows shared by the dialog picker and the Android floating overlay panel, so both
 * surfaces offer the same states and clear action. Hosts that can run a manual keyword check may
 * pass [onCheckKeywords]; the overlay does not, so its panel stays unchanged.
 */
@Composable
internal fun ParentsGuideIndicatorPickerContent(
    current: ParentsGuideCompatibility?,
    onSelect: (ParentsGuideCompatibility) -> Unit,
    onClear: () -> Unit,
    onCheckKeywords: (() -> Unit)? = null,
    checkInProgress: Boolean = false,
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
    if (onCheckKeywords != null) {
        DialogOption(
            text = stringResource(
                if (checkInProgress) {
                    Res.string.details_keyword_filter_checking
                } else {
                    Res.string.details_keyword_filter_check
                },
            ),
            description = stringResource(Res.string.parents_guide_indicator_check_keywords_description),
            selected = false,
            enabled = !checkInProgress,
            onClick = onCheckKeywords,
            role = Role.Button,
            leading = {
                if (checkInProgress) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.nuvio.colors.textMuted,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.nuvio.colors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )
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
