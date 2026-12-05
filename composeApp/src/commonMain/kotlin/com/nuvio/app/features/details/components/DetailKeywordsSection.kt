package com.nuvio.app.features.details.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.nuvio
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.details_keywords
import nuvio.composeapp.generated.resources.details_keywords_show_less
import nuvio.composeapp.generated.resources.details_keywords_show_more
import org.jetbrains.compose.resources.stringResource

private const val MaxVisibleKeywords = 24

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailKeywordsSection(
    keywords: List<String>,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
) {
    if (keywords.isEmpty()) return

    var expanded by remember(keywords) { mutableStateOf(false) }
    val visibleKeywords = if (expanded) keywords else keywords.take(MaxVisibleKeywords)
    val hiddenCount = keywords.size - visibleKeywords.size

    DetailSection(
        title = stringResource(Res.string.details_keywords),
        modifier = modifier,
        showHeader = showHeader,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s8),
            verticalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s8),
        ) {
            visibleKeywords.forEach { keyword ->
                KeywordChip(label = keyword)
            }
            when {
                hiddenCount > 0 -> {
                    KeywordChip(
                        label = stringResource(Res.string.details_keywords_show_more, hiddenCount),
                        onClick = { expanded = true },
                    )
                }

                expanded -> {
                    KeywordChip(
                        label = stringResource(Res.string.details_keywords_show_less),
                        onClick = { expanded = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun KeywordChip(
    label: String,
    onClick: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    val border = BorderStroke(
        width = tokens.borders.thin,
        color = if (onClick != null) tokens.colors.borderStrong else tokens.colors.borderDefault,
    )
    val content: @Composable () -> Unit = {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = NuvioTokens.Space.s12,
                vertical = tokens.components.chipVerticalPadding,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = if (onClick != null) tokens.colors.textPrimary else tokens.colors.textSecondary,
        )
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(NuvioTokens.Radius.md),
            color = tokens.colors.overlaySelected,
            contentColor = tokens.colors.textPrimary,
            border = border,
            content = content,
        )
    } else {
        Surface(
            shape = RoundedCornerShape(NuvioTokens.Radius.md),
            color = Color.Transparent,
            contentColor = tokens.colors.textSecondary,
            border = border,
            content = content,
        )
    }
}
