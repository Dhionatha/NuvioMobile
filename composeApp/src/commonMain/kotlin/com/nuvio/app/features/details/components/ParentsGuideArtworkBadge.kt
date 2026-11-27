package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.features.details.EpisodeGuideImdbIds
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository

/**
 * Height of the artwork badge (icon plus vertical padding) at the default icon size.
 *
 * Used by artwork overlays to keep titles and logos clear of the badge.
 */
internal val ParentsGuideArtworkBadgeHeight = 20.dp

/**
 * Compact artwork badge that pairs the Parents Guide icon with the user's content indicator.
 *
 * It is only rendered for evaluated items: the indicator is never inferred from the guide data,
 * so a title without a stored choice shows no badge at all.
 */
@Composable
internal fun ParentsGuideArtworkBadge(
    indicator: ParentsGuideCompatibility,
    modifier: Modifier = Modifier,
    iconSize: Dp = 14.dp,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 5.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rememberArtworkGuideIconEnabled()) {
            Icon(
                imageVector = Icons.Rounded.FamilyRestroom,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(iconSize),
            )
        }
        ParentsGuideCompatibilityIcon(
            state = indicator,
            contentDescription = parentsGuideCompatibilityLabel(indicator),
            iconSize = iconSize,
        )
    }
}

/** Content indicator chosen for [imdbId], or `null` when the title was never evaluated. */
@Composable
internal fun parentsGuideIndicatorFor(imdbId: String?): ParentsGuideCompatibility? {
    val indicators by remember {
        ParentsGuideIndicatorRepository.ensureLoaded()
        ParentsGuideIndicatorRepository.indicators
    }.collectAsState()
    val badgeEnabled = rememberArtworkBadgeEnabled()
    return if (!badgeEnabled) {
        null
    } else {
        imdbId?.takeIf { it.isNotBlank() }?.let { indicators[it] }
    }
}

/**
 * Whether the content indicator may be shown on artwork.
 *
 * Two switches gate the badge: the Parents Guide master toggle
 * ([MetaScreenSettingsRepository.uiState]) and the artwork badge toggle
 * ([ParentsGuideIndicatorRepository.artworkBadgeEnabled]). Disabling the Parents Guide hides the
 * indicator everywhere, and the artwork toggle hides it on artwork alone.
 */
@Composable
internal fun rememberArtworkBadgeEnabled(): Boolean {
    val guideState by remember {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.uiState
    }.collectAsState()
    val badgeEnabled by remember {
        ParentsGuideIndicatorRepository.ensureLoaded()
        ParentsGuideIndicatorRepository.artworkBadgeEnabled
    }.collectAsState()
    return guideState.showParentsGuide && badgeEnabled
}

/**
 * Whether the Parents Guide icon accompanies the indicator on artwork badges.
 *
 * Independent of [rememberArtworkBadgeEnabled]: the artwork toggle hides the whole pill, this one
 * only hides the `FamilyRestroom` icon inside it so the content indicator can stand alone.
 */
@Composable
internal fun rememberArtworkGuideIconEnabled(): Boolean {
    val iconEnabled by remember {
        ParentsGuideIndicatorRepository.ensureLoaded()
        ParentsGuideIndicatorRepository.artworkGuideIconEnabled
    }.collectAsState()
    return iconEnabled
}

/**
 * Content indicator chosen for an episode, or `null` when the episode was never evaluated.
 *
 * Episodes are keyed by their own IMDb id, which is only known after TMDB resolved it once.
 */
@Composable
internal fun parentsGuideIndicatorForEpisode(
    metaId: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
): ParentsGuideCompatibility? {
    val episodeIds by remember {
        EpisodeGuideImdbIds.ensureLoaded()
        EpisodeGuideImdbIds.ids
    }.collectAsState()
    val indicators by remember {
        ParentsGuideIndicatorRepository.ensureLoaded()
        ParentsGuideIndicatorRepository.indicators
    }.collectAsState()
    val badgeEnabled = rememberArtworkBadgeEnabled()
    return remember(episodeIds, indicators, badgeEnabled, metaId, seasonNumber, episodeNumber) {
        if (!badgeEnabled) return@remember null
        val season = seasonNumber ?: return@remember null
        val episode = episodeNumber ?: return@remember null
        val imdbId = episodeIds[EpisodeGuideImdbIds.key(metaId, season, episode)] ?: return@remember null
        indicators[imdbId]
    }
}

/**
 * Content indicators of every evaluated episode of [meta], keyed by season and episode number.
 *
 * Episodes without a resolved IMDb id are skipped: the user can only pick an indicator for an
 * episode whose Parents Guide was opened at least once.
 */
@Composable
internal fun rememberEpisodeGuideIndicators(
    meta: MetaDetails,
): Map<Pair<Int, Int>, ParentsGuideCompatibility> {
    val episodeIds by remember {
        EpisodeGuideImdbIds.ensureLoaded()
        EpisodeGuideImdbIds.ids
    }.collectAsState()
    val indicators by remember {
        ParentsGuideIndicatorRepository.ensureLoaded()
        ParentsGuideIndicatorRepository.indicators
    }.collectAsState()
    val badgeEnabled = rememberArtworkBadgeEnabled()
    return remember(episodeIds, indicators, badgeEnabled, meta) {
        if (!badgeEnabled) return@remember emptyMap()
        buildMap {
            meta.videos.forEach { episode ->
                val season = episode.season ?: return@forEach
                val episodeNumber = episode.episode ?: return@forEach
                val imdbId = episodeIds[EpisodeGuideImdbIds.key(meta.id, season, episodeNumber)]
                    ?: return@forEach
                val indicator = indicators[imdbId] ?: return@forEach
                put(season to episodeNumber, indicator)
            }
        }
    }
}
