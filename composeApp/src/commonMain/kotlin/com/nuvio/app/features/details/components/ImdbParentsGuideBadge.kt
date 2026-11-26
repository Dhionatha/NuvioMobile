package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.ParentsGuideCompatibility

/**
 * Shortcut to the IMDb Parents Guide shown next to the certification badge.
 *
 * Matches the RatingChip button on the same row: same shape, container tint, padding, icon size and
 * label style, so it reads as a regular action instead of a metadata badge. The accessible name is
 * [contentDescription] and [label] stays visible next to the icon.
 *
 * When the user chose the default "on button" indicator placement, [indicator] renders its colored
 * icon as a trailing element and the state label is appended to the accessible name, so the current
 * evaluation is visible without opening anything. A tap still opens the IMDb guide; a long tap (only
 * when [onLongClick] is provided) opens the indicator picker instead.
 */
@Composable
internal fun ImdbParentsGuideBadge(
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    indicator: ParentsGuideCompatibility? = null,
    onLongClick: (() -> Unit)? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val tokens = MaterialTheme.nuvio
    val stateLabel = indicator?.let { parentsGuideCompatibilityLabel(it) }
    val accessibleName = if (stateLabel != null) {
        "$contentDescription, $stateLabel"
    } else {
        contentDescription
    }
    Row(
        modifier = modifier
            .clip(MetaBadgeShape)
            .background(tokens.colors.textPrimary.copy(alpha = 0.08f))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                role = Role.Button,
            )
            .semantics(mergeDescendants = true) { this.contentDescription = accessibleName }
            .padding(MetaBadgePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.FamilyRestroom,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
        )
        if (indicator != null) {
            ParentsGuideCompatibilityIcon(
                state = indicator,
                contentDescription = null,
                iconSize = 14.dp,
            )
        }
    }
}
