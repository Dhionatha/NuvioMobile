package com.nuvio.app.features.details.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.features.details.EpisodeGuideImdbIds
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import com.nuvio.app.features.details.TitleImdbAliases
import com.nuvio.app.features.details.imdbTitleId
import com.nuvio.app.features.home.MetaPreview

/**
 * Height of the artwork badge (icon only — it has no pill background) at the default icon size.
 *
 * Used by artwork overlays to keep titles and logos clear of the badge.
 */
internal val ParentsGuideArtworkBadgeHeight = 14.dp

/**
 * Inset that keeps the badge's icons clear of the artwork's rounded corner.
 *
 * Covers are clipped to a rounded rectangle (12dp radius by default), and that arc slices
 * through the bottom-left corner where the badge sits flush. A few dp on each edge moves the
 * icons just outside the arc without visibly detaching them from the corner.
 */
internal val ParentsGuideArtworkBadgeCornerInset = 4.dp

/**
 * Test handle for the badge row.
 *
 * The badge row carries no semantics of its own — only the icons inside it do — so layout tests
 * that care about the row's exact placement would otherwise resolve to a single icon.
 */
internal const val ParentsGuideArtworkBadgeTag = "parents-guide-artwork-badge"

/**
 * Compact artwork badge that pairs the Parents Guide icon with the user's content indicator.
 *
 * It is only rendered for evaluated items: the indicator is never inferred from the guide data,
 * so a title without a stored choice shows no badge at all.
 *
 * Like `HeroGuideIndicator`, the icons sit directly on the artwork with no pill background.
 */
@Composable
internal fun ParentsGuideArtworkBadge(
    indicator: ParentsGuideCompatibility,
    modifier: Modifier = Modifier,
    iconSize: Dp = 14.dp,
) {
    Row(
        modifier = modifier.testTag(ParentsGuideArtworkBadgeTag),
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

/**
 * Content indicator chosen for [item], or `null` when the title was never evaluated.
 *
 * Previews often carry a content id (`tmdb:603`) instead of the IMDb id the indicators are keyed
 * by, so the resolved id falls back to [TitleImdbAliases]. Collecting the alias map here is what
 * makes the badge appear as soon as the pair is recorded — the id resolution happens in this
 * scope, so a newly cached alias recomposes the badge without waiting for another change.
 */
@Composable
internal fun parentsGuideIndicatorFor(item: MetaPreview): ParentsGuideCompatibility? {
    val aliases by remember {
        TitleImdbAliases.ensureLoaded()
        TitleImdbAliases.aliases
    }.collectAsState()
    val indicators by remember {
        ParentsGuideIndicatorRepository.ensureLoaded()
        ParentsGuideIndicatorRepository.indicators
    }.collectAsState()
    val badgeEnabled = rememberArtworkBadgeEnabled()
    if (!badgeEnabled) return null
    val imdbId = item.imdbTitleId() ?: aliases[item.id]
    return imdbId?.takeIf { it.isNotBlank() }?.let { indicators[it] }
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
 * Independent of [rememberArtworkBadgeEnabled]: the artwork toggle hides the whole badge, this
 * one only hides the `FamilyRestroom` icon inside it so the content indicator can stand alone.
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
