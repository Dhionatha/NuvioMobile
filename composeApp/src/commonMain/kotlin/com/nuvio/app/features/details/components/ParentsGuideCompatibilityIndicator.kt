package com.nuvio.app.features.details.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.ParentsGuideCompatibility
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.parents_guide_indicator_identified
import nuvio.composeapp.generated.resources.parents_guide_indicator_none
import nuvio.composeapp.generated.resources.parents_guide_indicator_possible
import nuvio.composeapp.generated.resources.parents_guide_indicator_unconfirmed
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun parentsGuideCompatibilityIcon(state: ParentsGuideCompatibility): ImageVector =
    when (state) {
        ParentsGuideCompatibility.NO_INCOMPATIBILITY -> Icons.Rounded.CheckCircle
        ParentsGuideCompatibility.POSSIBLE -> Icons.Rounded.Warning
        ParentsGuideCompatibility.IDENTIFIED -> Icons.Rounded.Cancel
        ParentsGuideCompatibility.UNCONFIRMED -> Icons.Rounded.HelpOutline
    }

internal fun parentsGuideCompatibilityLabelResource(state: ParentsGuideCompatibility): StringResource =
    when (state) {
        ParentsGuideCompatibility.NO_INCOMPATIBILITY -> Res.string.parents_guide_indicator_none
        ParentsGuideCompatibility.POSSIBLE -> Res.string.parents_guide_indicator_possible
        ParentsGuideCompatibility.IDENTIFIED -> Res.string.parents_guide_indicator_identified
        ParentsGuideCompatibility.UNCONFIRMED -> Res.string.parents_guide_indicator_unconfirmed
    }

@Composable
internal fun parentsGuideCompatibilityLabel(state: ParentsGuideCompatibility): String =
    stringResource(parentsGuideCompatibilityLabelResource(state))

@Composable
internal fun parentsGuideCompatibilityColor(state: ParentsGuideCompatibility): Color {
    val colors = MaterialTheme.nuvio.colors
    return when (state) {
        ParentsGuideCompatibility.NO_INCOMPATIBILITY -> colors.success
        ParentsGuideCompatibility.POSSIBLE -> colors.warning
        ParentsGuideCompatibility.IDENTIFIED -> colors.danger
        ParentsGuideCompatibility.UNCONFIRMED -> colors.textMuted
    }
}

/**
 * Colored icon for a compatibility state. Pass [contentDescription] (usually the state label) when
 * the icon stands alone, or `null` when it sits inside a semantics-merged chip.
 */
@Composable
internal fun ParentsGuideCompatibilityIcon(
    state: ParentsGuideCompatibility,
    modifier: Modifier = Modifier,
    contentDescription: String? = parentsGuideCompatibilityLabel(state),
    iconSize: Dp = 14.dp,
) {
    Icon(
        imageVector = parentsGuideCompatibilityIcon(state),
        contentDescription = contentDescription,
        tint = parentsGuideCompatibilityColor(state),
        modifier = modifier.size(iconSize),
    )
}
