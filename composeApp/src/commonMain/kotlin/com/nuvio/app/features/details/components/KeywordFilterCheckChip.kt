package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.details_keyword_filter_check
import nuvio.composeapp.generated.resources.details_keyword_filter_checking
import org.jetbrains.compose.resources.stringResource

/**
 * Compact icon-only action that asks the keyword filter to check the current title manually.
 *
 * The automatic check runs silently in the background; this chip is the explicit path that also
 * consults MDBList when the user enabled it in settings. It sits next to the Parents Guide badge
 * when the user picks that placement, so it stays visually aligned with the guide action.
 */
@Composable
internal fun KeywordFilterCheckChip(
    inProgress: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val accessibleName = stringResource(
        if (inProgress) {
            Res.string.details_keyword_filter_checking
        } else {
            Res.string.details_keyword_filter_check
        },
    )
    Row(
        modifier = modifier
            .clip(MetaBadgeShape)
            .background(tokens.colors.textPrimary.copy(alpha = tokens.opacity.hover))
            .clickable(enabled = !inProgress, role = Role.Button, onClick = onClick)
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
}
