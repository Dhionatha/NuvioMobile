package com.nuvio.app.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.shuffle.EpisodeShuffleRepository
import com.nuvio.app.core.ui.NuvioToastController
import nuvio.composeapp.generated.resources.random_episode_title
import nuvio.composeapp.generated.resources.layout_random_episode_sub
import nuvio.composeapp.generated.resources.shuffle_save_failed
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.build.TrailerPlaybackMode
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.NuvioActionLabel
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.MetaEpisodeCardStyle
import com.nuvio.app.features.details.MetaKeywordSource
import com.nuvio.app.features.details.MetaScreenBackgroundMode
import com.nuvio.app.features.details.MetaScreenSectionItem
import com.nuvio.app.features.details.MetaScreenSectionKey
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.ParentsGuideIndicatorPlacement
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import com.nuvio.app.features.details.ParentsGuideOverlay
import com.nuvio.app.features.details.UnwantedKeywordsCheckPlacement
import com.nuvio.app.features.details.UnwantedKeywordsScope
import com.nuvio.app.features.details.WatchProviderOfferCategory
import com.nuvio.app.features.details.filterKeywordSuggestions
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.tmdb.TmdbConfig
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.supportsPosterNavigationMotion
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_reorder
import nuvio.composeapp.generated.resources.action_reset
import nuvio.composeapp.generated.resources.detail_watch_provider_buy
import nuvio.composeapp.generated.resources.detail_watch_provider_free
import nuvio.composeapp.generated.resources.detail_watch_provider_free_ads
import nuvio.composeapp.generated.resources.detail_watch_provider_rent
import nuvio.composeapp.generated.resources.detail_watch_provider_subscription
import nuvio.composeapp.generated.resources.detail_watch_provider_subscription_ads
import nuvio.composeapp.generated.resources.settings_homescreen_hidden
import nuvio.composeapp.generated.resources.settings_homescreen_visible
import nuvio.composeapp.generated.resources.settings_meta_actions
import nuvio.composeapp.generated.resources.settings_meta_actions_description
import nuvio.composeapp.generated.resources.settings_meta_cast
import nuvio.composeapp.generated.resources.settings_meta_cast_description
import nuvio.composeapp.generated.resources.settings_meta_collection
import nuvio.composeapp.generated.resources.settings_meta_collection_description
import nuvio.composeapp.generated.resources.settings_meta_comments
import nuvio.composeapp.generated.resources.settings_meta_comments_description
import nuvio.composeapp.generated.resources.settings_meta_details
import nuvio.composeapp.generated.resources.settings_meta_details_description
import nuvio.composeapp.generated.resources.settings_meta_hero_trailer_playback
import nuvio.composeapp.generated.resources.settings_meta_hero_trailer_playback_description
import nuvio.composeapp.generated.resources.settings_meta_keyword_source_imdb
import nuvio.composeapp.generated.resources.settings_meta_keyword_source_imdb_description
import nuvio.composeapp.generated.resources.settings_meta_keyword_source_imdb_unavailable
import nuvio.composeapp.generated.resources.settings_meta_keyword_source_tmdb
import nuvio.composeapp.generated.resources.settings_meta_keyword_source_tmdb_description
import nuvio.composeapp.generated.resources.settings_meta_keyword_source_tmdb_unavailable
import nuvio.composeapp.generated.resources.settings_meta_keyword_sources
import nuvio.composeapp.generated.resources.settings_meta_keyword_sources_description
import nuvio.composeapp.generated.resources.settings_meta_keywords
import nuvio.composeapp.generated.resources.settings_meta_keywords_description
import nuvio.composeapp.generated.resources.settings_meta_keywords_no_sources_hint
import nuvio.composeapp.generated.resources.settings_meta_keywords_section_hidden_hint
import nuvio.composeapp.generated.resources.settings_meta_hero_trailer_playback_description_direct_only
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_add
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_add_action
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_add_hint
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_auto_note
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_check_mdblist
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_check_mdblist_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_check_placement
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_check_placement_beside
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_check_placement_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_check_placement_footer
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_check_placement_indicator
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_empty
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_list
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_list_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_scope_active
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_scope_global
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_scope_profile
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_remove
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_searching
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_suggestions
import nuvio.composeapp.generated.resources.settings_meta_episode_cards
import nuvio.composeapp.generated.resources.settings_meta_episode_cards_description
import nuvio.composeapp.generated.resources.settings_meta_episode_style_horizontal
import nuvio.composeapp.generated.resources.settings_meta_episode_style_horizontal_description
import nuvio.composeapp.generated.resources.settings_meta_episode_style_list
import nuvio.composeapp.generated.resources.settings_meta_episode_style_list_description
import nuvio.composeapp.generated.resources.settings_meta_episodes
import nuvio.composeapp.generated.resources.settings_meta_episodes_description
import nuvio.composeapp.generated.resources.settings_meta_blur_unwatched_episodes
import nuvio.composeapp.generated.resources.settings_meta_blur_unwatched_episodes_description
import nuvio.composeapp.generated.resources.settings_meta_background_mode
import nuvio.composeapp.generated.resources.settings_meta_background_mode_cinematic
import nuvio.composeapp.generated.resources.settings_meta_background_mode_cinematic_description
import nuvio.composeapp.generated.resources.settings_meta_background_mode_description
import nuvio.composeapp.generated.resources.settings_meta_background_mode_dominant
import nuvio.composeapp.generated.resources.settings_meta_background_mode_dominant_description
import nuvio.composeapp.generated.resources.settings_meta_background_mode_normal
import nuvio.composeapp.generated.resources.settings_meta_background_mode_normal_description
import nuvio.composeapp.generated.resources.settings_meta_group_label
import nuvio.composeapp.generated.resources.settings_meta_more_like_this
import nuvio.composeapp.generated.resources.settings_meta_more_like_this_description
import nuvio.composeapp.generated.resources.settings_meta_none
import nuvio.composeapp.generated.resources.settings_meta_overview
import nuvio.composeapp.generated.resources.settings_meta_overview_description
import nuvio.composeapp.generated.resources.settings_meta_parents_guide
import nuvio.composeapp.generated.resources.settings_meta_parents_guide_description
import nuvio.composeapp.generated.resources.settings_meta_production
import nuvio.composeapp.generated.resources.settings_meta_production_description
import nuvio.composeapp.generated.resources.settings_meta_poster_transition
import nuvio.composeapp.generated.resources.settings_meta_poster_transition_description
import nuvio.composeapp.generated.resources.settings_meta_section_appearance
import nuvio.composeapp.generated.resources.settings_meta_section_keywords
import nuvio.composeapp.generated.resources.settings_meta_section_sections
import nuvio.composeapp.generated.resources.settings_meta_section_watch_providers
import nuvio.composeapp.generated.resources.settings_meta_tab_group_format
import nuvio.composeapp.generated.resources.settings_meta_tab_layout
import nuvio.composeapp.generated.resources.settings_meta_tab_layout_description
import nuvio.composeapp.generated.resources.settings_meta_trailers
import nuvio.composeapp.generated.resources.settings_meta_trailers_description
import nuvio.composeapp.generated.resources.settings_meta_watch_provider_order
import nuvio.composeapp.generated.resources.settings_meta_watch_provider_order_description
import nuvio.composeapp.generated.resources.settings_meta_where_to_watch
import nuvio.composeapp.generated.resources.settings_meta_where_to_watch_description
import nuvio.composeapp.generated.resources.settings_parents_guide_floating_button
import nuvio.composeapp.generated.resources.settings_parents_guide_floating_button_description
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_placement
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_placement_beside
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_placement_description
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_placement_on_button
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

internal fun LazyListScope.metaScreenSettingsContent(
    isTablet: Boolean,
    uiState: MetaScreenSettingsUiState,
) {
    val showHeroTrailerPlaybackSetting = AppFeaturePolicy.heroTrailerPlaybackSupported &&
        AppFeaturePolicy.trailerPlaybackMode == TrailerPlaybackMode.IN_APP
    item {
        SettingsSection(
            title = stringResource(Res.string.settings_meta_section_appearance),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsChipRow(
                    title = stringResource(Res.string.settings_meta_background_mode),
                    description = stringResource(Res.string.settings_meta_background_mode_description),
                    isTablet = isTablet,
                    footer = stringResource(uiState.backgroundMode.descriptionRes),
                ) {
                    MetaScreenBackgroundMode.entries.forEach { mode ->
                        Chip(
                            label = stringResource(mode.labelRes),
                            selected = uiState.backgroundMode == mode,
                            onClick = { MetaScreenSettingsRepository.setBackgroundMode(mode) },
                        )
                    }
                }
                if (supportsPosterNavigationMotion) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_meta_poster_transition),
                        description = stringResource(Res.string.settings_meta_poster_transition_description),
                        checked = uiState.posterTransitionEnabled,
                        isTablet = isTablet,
                        onCheckedChange = MetaScreenSettingsRepository::setPosterTransitionEnabled,
                    )
                }
                if (showHeroTrailerPlaybackSetting) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_meta_hero_trailer_playback),
                        description = stringResource(
                            if (AppFeaturePolicy.youTubeTrailerPlaybackEnabled) {
                                Res.string.settings_meta_hero_trailer_playback_description
                            } else {
                                Res.string.settings_meta_hero_trailer_playback_description_direct_only
                            },
                        ),
                        checked = uiState.heroTrailerPlayback,
                        isTablet = isTablet,
                        onCheckedChange = { MetaScreenSettingsRepository.setHeroTrailerPlayback(it) },
                    )
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_meta_tab_layout),
                    description = stringResource(Res.string.settings_meta_tab_layout_description),
                    checked = uiState.tabLayout,
                    isTablet = isTablet,
                    onCheckedChange = { MetaScreenSettingsRepository.setTabLayout(it) },
                )
                SettingsGroupDivider(isTablet = isTablet)
                OverallRatingsSettings(isTablet = isTablet, uiState = uiState)
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_meta_parents_guide),
                    description = stringResource(Res.string.settings_meta_parents_guide_description),
                    checked = uiState.showParentsGuide,
                    isTablet = isTablet,
                    onCheckedChange = MetaScreenSettingsRepository::setShowParentsGuide,
                )
                SettingsGroupDivider(isTablet = isTablet)
                val guideIndicatorState by remember {
                    ParentsGuideIndicatorRepository.ensureLoaded()
                    ParentsGuideIndicatorRepository.uiState
                }.collectAsStateWithLifecycle()
                SettingsChipRow(
                    title = stringResource(Res.string.settings_parents_guide_indicator_placement),
                    description = stringResource(Res.string.settings_parents_guide_indicator_placement_description),
                    isTablet = isTablet,
                    footer = stringResource(
                        when (guideIndicatorState.placement) {
                            ParentsGuideIndicatorPlacement.ON_BUTTON ->
                                Res.string.settings_parents_guide_indicator_placement_on_button
                            ParentsGuideIndicatorPlacement.BESIDE ->
                                Res.string.settings_parents_guide_indicator_placement_beside
                        },
                    ),
                ) {
                    ParentsGuideIndicatorPlacement.entries.forEach { placement ->
                        Chip(
                            label = stringResource(
                                when (placement) {
                                    ParentsGuideIndicatorPlacement.ON_BUTTON ->
                                        Res.string.settings_parents_guide_indicator_placement_on_button
                                    ParentsGuideIndicatorPlacement.BESIDE ->
                                        Res.string.settings_parents_guide_indicator_placement_beside
                                },
                            ),
                            selected = guideIndicatorState.placement == placement,
                            onClick = { ParentsGuideIndicatorRepository.setPlacement(placement) },
                        )
                    }
                }
                if (ParentsGuideOverlay.isSupported()) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_parents_guide_floating_button),
                        description = stringResource(Res.string.settings_parents_guide_floating_button_description),
                        checked = guideIndicatorState.floatingButton,
                        isTablet = isTablet,
                        onCheckedChange = { enabled ->
                            ParentsGuideIndicatorRepository.setFloatingButton(enabled)
                            ParentsGuideOverlay.onFloatingButtonChanged(enabled)
                        },
                    )
                }
                SettingsGroupDivider(isTablet = isTablet)
                EpisodeRatingsSettings(isTablet = isTablet, uiState = uiState)
                SettingsGroupDivider(isTablet = isTablet)
                val shuffleProfile by remember {
                    EpisodeShuffleRepository.ensureLoaded()
                    EpisodeShuffleRepository.uiState
                }.collectAsStateWithLifecycle()
                val shuffleSaveFailed = stringResource(Res.string.shuffle_save_failed)
                SettingsSwitchRow(
                    title = stringResource(Res.string.random_episode_title),
                    description = stringResource(Res.string.layout_random_episode_sub),
                    checked = shuffleProfile.available,
                    isTablet = isTablet,
                    onCheckedChange = {
                        if (!EpisodeShuffleRepository.setAvailable(it)) NuvioToastController.show(shuffleSaveFailed)
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                MetaEpisodeCardStyleSelector(
                    isTablet = isTablet,
                    selectedStyle = uiState.episodeCardStyle,
                    onStyleSelected = MetaScreenSettingsRepository::setEpisodeCardStyle,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_meta_blur_unwatched_episodes),
                    description = stringResource(Res.string.settings_meta_blur_unwatched_episodes_description),
                    checked = uiState.blurUnwatchedEpisodes,
                    isTablet = isTablet,
                    onCheckedChange = { MetaScreenSettingsRepository.setBlurUnwatchedEpisodes(it) },
                )
            }
        }
    }
    item {
        SettingsSection(
            title = stringResource(Res.string.settings_meta_section_sections),
            isTablet = isTablet,
            actions = {
                NuvioActionLabel(
                    text = stringResource(Res.string.action_reset),
                    onClick = MetaScreenSettingsRepository::resetToDefaults,
                )
            },
        ) {
            SettingsGroup(isTablet = isTablet) {
                MetaSectionReorderableList(
                    items = uiState.items,
                    isTablet = isTablet,
                    tabLayout = uiState.tabLayout,
                )
            }
        }
    }
    item {
        KeywordsSourcesSettings(
            isTablet = isTablet,
            uiState = uiState,
        )
    }
    item {
        SettingsSection(
            title = stringResource(Res.string.settings_meta_section_watch_providers),
            isTablet = isTablet,
            actions = {
                NuvioActionLabel(
                    text = stringResource(Res.string.action_reset),
                    onClick = MetaScreenSettingsRepository::resetWatchProviderOrder,
                )
            },
        ) {
            SettingsGroup(isTablet = isTablet) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isTablet) 20.dp else 16.dp,
                            vertical = if (isTablet) 16.dp else 14.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.settings_meta_watch_provider_order),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(Res.string.settings_meta_watch_provider_order_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SettingsGroupDivider(isTablet = isTablet)
                WatchProviderOrderReorderableList(
                    order = uiState.watchProviderOrder,
                    isTablet = isTablet,
                )
            }
        }
    }
}

@Composable
private fun KeywordsSourcesSettings(
    isTablet: Boolean,
    uiState: MetaScreenSettingsUiState,
) {
    val tmdbSettings by remember {
        TmdbSettingsRepository.ensureLoaded()
        TmdbSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val mdbListSettings by remember {
        MdbListSettingsRepository.ensureLoaded()
        MdbListSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val keywordsSectionEnabled = uiState.items
        .firstOrNull { it.key == MetaScreenSectionKey.KEYWORDS }
        ?.enabled == true
    val tmdbAvailable = tmdbSettings.apiKey.ifBlank { TmdbConfig.API_KEY }.isNotBlank()
    val imdbAvailable = mdbListSettings.hasCredentials

    SettingsSection(
        title = stringResource(Res.string.settings_meta_section_keywords),
        isTablet = isTablet,
    ) {
        SettingsGroup(isTablet = isTablet) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isTablet) 20.dp else 16.dp,
                        vertical = if (isTablet) 16.dp else 14.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(Res.string.settings_meta_keyword_sources),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = stringResource(Res.string.settings_meta_keyword_sources_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!keywordsSectionEnabled) {
                    Text(
                        text = stringResource(Res.string.settings_meta_keywords_section_hidden_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (uiState.keywordSources.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.settings_meta_keywords_no_sources_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            SettingsGroupDivider(isTablet = isTablet)
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_meta_keyword_source_tmdb),
                description = stringResource(
                    if (tmdbAvailable) {
                        Res.string.settings_meta_keyword_source_tmdb_description
                    } else {
                        Res.string.settings_meta_keyword_source_tmdb_unavailable
                    },
                ),
                checked = MetaKeywordSource.TMDB in uiState.keywordSources,
                enabled = tmdbAvailable,
                isTablet = isTablet,
                onCheckedChange = { enabled ->
                    MetaScreenSettingsRepository.setKeywordSourceEnabled(MetaKeywordSource.TMDB, enabled)
                },
            )
            SettingsGroupDivider(isTablet = isTablet)
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_meta_keyword_source_imdb),
                description = stringResource(
                    if (imdbAvailable) {
                        Res.string.settings_meta_keyword_source_imdb_description
                    } else {
                        Res.string.settings_meta_keyword_source_imdb_unavailable
                    },
                ),
                checked = MetaKeywordSource.IMDB in uiState.keywordSources,
                enabled = imdbAvailable,
                isTablet = isTablet,
                onCheckedChange = { enabled ->
                    MetaScreenSettingsRepository.setKeywordSourceEnabled(MetaKeywordSource.IMDB, enabled)
                },
            )
            SettingsGroupDivider(isTablet = isTablet)
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_meta_unwanted_keywords),
                description = stringResource(Res.string.settings_meta_unwanted_keywords_description),
                checked = uiState.unwantedKeywordsEnabled,
                isTablet = isTablet,
                onCheckedChange = MetaScreenSettingsRepository::setUnwantedKeywordsEnabled,
            )
            AnimatedVisibility(visible = uiState.unwantedKeywordsEnabled) {
                Column {
                    SettingsGroupDivider(isTablet = isTablet)
                    UnwantedKeywordsEditor(
                        isTablet = isTablet,
                        keywords = uiState.unwantedKeywords,
                        scope = uiState.unwantedKeywordsScope,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_meta_unwanted_keywords_check_mdblist),
                        description = stringResource(
                            if (imdbAvailable) {
                                Res.string.settings_meta_unwanted_keywords_check_mdblist_description
                            } else {
                                Res.string.settings_meta_keyword_source_imdb_unavailable
                            },
                        ),
                        checked = uiState.unwantedKeywordsCheckMdbList,
                        enabled = imdbAvailable,
                        isTablet = isTablet,
                        onCheckedChange = MetaScreenSettingsRepository::setUnwantedKeywordsCheckMdbList,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsChipRow(
                        title = stringResource(
                            Res.string.settings_meta_unwanted_keywords_check_placement,
                        ),
                        description = stringResource(
                            Res.string.settings_meta_unwanted_keywords_check_placement_description,
                        ),
                        isTablet = isTablet,
                        footer = stringResource(
                            Res.string.settings_meta_unwanted_keywords_check_placement_footer,
                        ),
                    ) {
                        UnwantedKeywordsCheckPlacement.entries.forEach { placement ->
                            Chip(
                                label = stringResource(
                                    when (placement) {
                                        UnwantedKeywordsCheckPlacement.INDICATOR_PICKER ->
                                            Res.string.settings_meta_unwanted_keywords_check_placement_indicator
                                        UnwantedKeywordsCheckPlacement.BESIDE_GUIDE ->
                                            Res.string.settings_meta_unwanted_keywords_check_placement_beside
                                    },
                                ),
                                selected = uiState.unwantedKeywordsCheckPlacement == placement,
                                onClick = {
                                    MetaScreenSettingsRepository.setUnwantedKeywordsCheckPlacement(placement)
                                },
                            )
                        }
                    }
                    Text(
                        text = stringResource(Res.string.settings_meta_unwanted_keywords_auto_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            horizontal = if (isTablet) 20.dp else 16.dp,
                            vertical = 10.dp,
                        ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnwantedKeywordsEditor(
    isTablet: Boolean,
    keywords: List<String>,
    scope: UnwantedKeywordsScope,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    val tokens = MaterialTheme.nuvio

    LaunchedEffect(draft) {
        val query = draft.trim()
        if (query.length < KeywordSuggestionMinChars) {
            searching = false
            suggestions = emptyList()
            return@LaunchedEffect
        }
        searching = true
        suggestions = emptyList()
        delay(KeywordSuggestionDebounceMillis)
        suggestions = filterKeywordSuggestions(
            query = query,
            results = TmdbService.searchKeywords(query).map { it.name },
            existing = keywords,
        )
        searching = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isTablet) 20.dp else 16.dp,
                vertical = if (isTablet) 16.dp else 14.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.settings_meta_unwanted_keywords_list),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(Res.string.settings_meta_unwanted_keywords_list_description),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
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
        }
        if (keywords.isEmpty()) {
            Text(
                text = stringResource(Res.string.settings_meta_unwanted_keywords_empty),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                keywords.forEach { keyword ->
                    UnwantedKeywordChip(
                        keyword = keyword,
                        onRemove = { MetaScreenSettingsRepository.removeUnwantedKeyword(keyword) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text(stringResource(Res.string.settings_meta_unwanted_keywords_add)) },
                placeholder = { Text(stringResource(Res.string.settings_meta_unwanted_keywords_add_hint)) },
                trailingIcon = if (searching) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = tokens.colors.textMuted,
                        )
                    }
                } else {
                    null
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.colors.borderFocus.copy(alpha = tokens.opacity.strong),
                    unfocusedBorderColor = tokens.colors.borderDefault.copy(alpha = tokens.opacity.medium),
                    focusedContainerColor = tokens.colors.surface,
                    unfocusedContainerColor = tokens.colors.surface,
                    disabledContainerColor = tokens.colors.surface,
                ),
            )
            TextButton(
                enabled = draft.isNotBlank(),
                onClick = {
                    MetaScreenSettingsRepository.addUnwantedKeyword(draft)
                    draft = ""
                },
            ) {
                Text(stringResource(Res.string.settings_meta_unwanted_keywords_add_action))
            }
        }
        if (searching && suggestions.isEmpty()) {
            Text(
                text = stringResource(Res.string.settings_meta_unwanted_keywords_searching),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )
        }
        if (suggestions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(Res.string.settings_meta_unwanted_keywords_suggestions),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.colors.textMuted,
                )
                suggestions.forEach { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) {
                                MetaScreenSettingsRepository.addUnwantedKeyword(suggestion)
                                draft = ""
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = tokens.colors.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private const val KeywordSuggestionMinChars = 2
private const val KeywordSuggestionDebounceMillis = 350L

@Composable
private fun UnwantedKeywordChip(
    keyword: String,
    onRemove: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val removeDescription = stringResource(
        Res.string.settings_meta_unwanted_keywords_remove,
        keyword,
    )
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onRemove)
            .semantics { contentDescription = removeDescription },
        shape = RoundedCornerShape(8.dp),
        color = tokens.colors.overlaySelected,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, tokens.colors.borderStrong),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = keyword,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun MetaSectionReorderableList(
    items: List<MetaScreenSectionItem>,
    isTablet: Boolean,
    tabLayout: Boolean,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val lazyListState = rememberLazyListState()
    val reorderableLazyListState = rememberReorderableLazyListState(
        lazyListState = lazyListState,
    ) { from, to ->
        MetaScreenSettingsRepository.moveByIndex(from.index, to.index)
        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // Count members per group for enforcing max 3
    val groupCounts: Map<Int, Int> = if (tabLayout) {
        items.filter { it.tabGroup != null }.groupBy { it.tabGroup!! }.mapValues { it.value.size }
    } else {
        emptyMap()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = if (isTablet) 820.dp else 640.dp),
        state = lazyListState,
    ) {
        itemsIndexed(items, key = { _, item -> item.key.name }) { index, item ->
            ReorderableItem(reorderableLazyListState, key = item.key.name) { isDragging ->
                val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp)

                Surface(shadowElevation = elevation) {
                    Column {
                        if (index > 0) {
                            SettingsGroupDivider(isTablet = isTablet)
                        }
                        MetaSectionRow(
                            item = item,
                            isTablet = isTablet,
                            tabLayout = tabLayout,
                            groupCounts = groupCounts,
                            onEnabledChange = { MetaScreenSettingsRepository.setEnabled(item.key, it) },
                            onTabGroupChange = { MetaScreenSettingsRepository.setTabGroup(item.key, it) },
                            dragHandleScope = this@ReorderableItem,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchProviderOrderReorderableList(
    order: List<WatchProviderOfferCategory>,
    isTablet: Boolean,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val lazyListState = rememberLazyListState()
    val reorderableLazyListState = rememberReorderableLazyListState(
        lazyListState = lazyListState,
    ) { from, to ->
        MetaScreenSettingsRepository.moveWatchProviderOrder(from.index, to.index)
        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = if (isTablet) 480.dp else 420.dp),
        state = lazyListState,
    ) {
        itemsIndexed(order, key = { _, category -> category.name }) { index, category ->
            ReorderableItem(reorderableLazyListState, key = category.name) { isDragging ->
                val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp)
                Surface(shadowElevation = elevation) {
                    Column {
                        if (index > 0) {
                            SettingsGroupDivider(isTablet = isTablet)
                        }
                        WatchProviderOrderRow(
                            category = category,
                            isTablet = isTablet,
                            dragHandleScope = this@ReorderableItem,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchProviderOrderRow(
    category: WatchProviderOfferCategory,
    isTablet: Boolean,
    dragHandleScope: ReorderableCollectionItemScope,
) {
    val hapticFeedback = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isTablet) 20.dp else 16.dp,
                vertical = if (isTablet) 16.dp else 14.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(category.labelRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            modifier = with(dragHandleScope) {
                Modifier.draggableHandle(
                    onDragStarted = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragStopped = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                )
            },
            onClick = {},
        ) {
            Icon(
                Icons.Rounded.Menu,
                contentDescription = stringResource(Res.string.action_reorder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaSectionRow(
    item: MetaScreenSectionItem,
    isTablet: Boolean,
    tabLayout: Boolean,
    groupCounts: Map<Int, Int>,
    onEnabledChange: (Boolean) -> Unit,
    onTabGroupChange: (Int?) -> Unit,
    dragHandleScope: ReorderableCollectionItemScope,
) {
    val horizontalPadding = if (isTablet) 20.dp else 16.dp
    val verticalPadding = if (isTablet) 18.dp else 16.dp
    val hapticFeedback = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(item.key.titleRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(item.key.descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (item.enabled) {
                            stringResource(Res.string.settings_homescreen_visible)
                        } else {
                            stringResource(Res.string.settings_homescreen_hidden)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (tabLayout && item.tabGroup != null) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                        )
                        Text(
                            text = stringResource(Res.string.settings_meta_tab_group_format, item.tabGroup ?: 0),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            Switch(
                checked = item.enabled,
                onCheckedChange = onEnabledChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
            IconButton(
                modifier = with(dragHandleScope) {
                    Modifier.draggableHandle(
                        onDragStarted = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragStopped = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                    )
                },
                onClick = {},
            ) {
                Icon(
                    Icons.Rounded.Menu,
                    contentDescription = stringResource(Res.string.action_reorder),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        
        AnimatedVisibility(
            visible = tabLayout && item.enabled && item.key.canBeTabbed,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Chip(
                    label = stringResource(Res.string.settings_meta_none),
                    selected = item.tabGroup == null,
                    onClick = { onTabGroupChange(null) },
                )
                for (groupId in 1..3) {
                    val currentCount = groupCounts[groupId] ?: 0
                    val isSelected = item.tabGroup == groupId
                    val isFull = currentCount >= 3 && !isSelected
                    Chip(
                        label = stringResource(Res.string.settings_meta_group_label, groupId),
                        selected = isSelected,
                        enabled = !isFull,
                        onClick = { onTabGroupChange(groupId) },
                    )
                }
            }
        }
    }
}

private val MetaScreenBackgroundMode.labelRes: StringResource
    get() = when (this) {
        MetaScreenBackgroundMode.Normal -> Res.string.settings_meta_background_mode_normal
        MetaScreenBackgroundMode.Cinematic -> Res.string.settings_meta_background_mode_cinematic
        MetaScreenBackgroundMode.DominantColor -> Res.string.settings_meta_background_mode_dominant
    }

private val MetaScreenBackgroundMode.descriptionRes: StringResource
    get() = when (this) {
        MetaScreenBackgroundMode.Normal -> Res.string.settings_meta_background_mode_normal_description
        MetaScreenBackgroundMode.Cinematic -> Res.string.settings_meta_background_mode_cinematic_description
        MetaScreenBackgroundMode.DominantColor -> Res.string.settings_meta_background_mode_dominant_description
    }

@Composable
private fun MetaEpisodeCardStyleSelector(
    isTablet: Boolean,
    selectedStyle: MetaEpisodeCardStyle,
    onStyleSelected: (MetaEpisodeCardStyle) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = if (isTablet) 18.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.settings_meta_episode_cards),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(Res.string.settings_meta_episode_cards_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetaEpisodeCardStyle.entries.forEach { style ->
                Box(modifier = Modifier.weight(1f)) {
                    MetaEpisodeCardStyleOption(
                        style = style,
                        selected = selectedStyle == style,
                        isTablet = isTablet,
                        onClick = { onStyleSelected(style) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaEpisodeCardStyleOption(
    style: MetaEpisodeCardStyle,
    selected: Boolean,
    isTablet: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                contentAlignment = Alignment.Center,
            ) {
                MetaEpisodeCardStylePreview(style = style)
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).size(if (isTablet) 24.dp else 18.dp),
                    )
                }
            }
            Text(
                text = stringResource(style.labelRes),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(style.descriptionRes),
                style = if (isTablet) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val MetaEpisodeCardStyle.labelRes: StringResource
    get() = when (this) {
        MetaEpisodeCardStyle.Horizontal -> Res.string.settings_meta_episode_style_horizontal
        MetaEpisodeCardStyle.List -> Res.string.settings_meta_episode_style_list
    }

private val MetaEpisodeCardStyle.descriptionRes: StringResource
    get() = when (this) {
        MetaEpisodeCardStyle.Horizontal -> Res.string.settings_meta_episode_style_horizontal_description
        MetaEpisodeCardStyle.List -> Res.string.settings_meta_episode_style_list_description
    }

private val MetaScreenSectionKey.titleRes: StringResource
    get() = when (this) {
        MetaScreenSectionKey.ACTIONS -> Res.string.settings_meta_actions
        MetaScreenSectionKey.OVERVIEW -> Res.string.settings_meta_overview
        MetaScreenSectionKey.WHERE_TO_WATCH -> Res.string.settings_meta_where_to_watch
        MetaScreenSectionKey.PRODUCTION -> Res.string.settings_meta_production
        MetaScreenSectionKey.CAST -> Res.string.settings_meta_cast
        MetaScreenSectionKey.COMMENTS -> Res.string.settings_meta_comments
        MetaScreenSectionKey.TRAILERS -> Res.string.settings_meta_trailers
        MetaScreenSectionKey.EPISODES -> Res.string.settings_meta_episodes
        MetaScreenSectionKey.DETAILS -> Res.string.settings_meta_details
        MetaScreenSectionKey.COLLECTION -> Res.string.settings_meta_collection
        MetaScreenSectionKey.MORE_LIKE_THIS -> Res.string.settings_meta_more_like_this
        MetaScreenSectionKey.KEYWORDS -> Res.string.settings_meta_keywords
    }

private val MetaScreenSectionKey.descriptionRes: StringResource
    get() = when (this) {
        MetaScreenSectionKey.ACTIONS -> Res.string.settings_meta_actions_description
        MetaScreenSectionKey.OVERVIEW -> Res.string.settings_meta_overview_description
        MetaScreenSectionKey.WHERE_TO_WATCH -> Res.string.settings_meta_where_to_watch_description
        MetaScreenSectionKey.PRODUCTION -> Res.string.settings_meta_production_description
        MetaScreenSectionKey.CAST -> Res.string.settings_meta_cast_description
        MetaScreenSectionKey.COMMENTS -> Res.string.settings_meta_comments_description
        MetaScreenSectionKey.TRAILERS -> Res.string.settings_meta_trailers_description
        MetaScreenSectionKey.EPISODES -> Res.string.settings_meta_episodes_description
        MetaScreenSectionKey.DETAILS -> Res.string.settings_meta_details_description
        MetaScreenSectionKey.COLLECTION -> Res.string.settings_meta_collection_description
        MetaScreenSectionKey.MORE_LIKE_THIS -> Res.string.settings_meta_more_like_this_description
        MetaScreenSectionKey.KEYWORDS -> Res.string.settings_meta_keywords_description
    }

@Composable
private fun MetaEpisodeCardStylePreview(
    style: MetaEpisodeCardStyle,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (style) {
            MetaEpisodeCardStyle.Horizontal -> {
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .height(80.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .align(Alignment.BottomCenter)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.36f)),
                    )
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(7.dp)
                            .align(Alignment.TopStart)
                            .padding(start = 6.dp, top = 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.26f)),
                    )
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .height(6.dp)
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                    )
                }
            }

            MetaEpisodeCardStyle.List -> {
                Row(
                    modifier = Modifier
                        .width(132.dp)
                        .height(78.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)),
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(78.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.52f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        )
                    }
                }
            }
        }
    }
}

private val WatchProviderOfferCategory.labelRes: StringResource
    get() = when (this) {
        WatchProviderOfferCategory.SUBSCRIPTION -> Res.string.detail_watch_provider_subscription
        WatchProviderOfferCategory.SUBSCRIPTION_WITH_ADS -> Res.string.detail_watch_provider_subscription_ads
        WatchProviderOfferCategory.RENT -> Res.string.detail_watch_provider_rent
        WatchProviderOfferCategory.BUY -> Res.string.detail_watch_provider_buy
        WatchProviderOfferCategory.FREE -> Res.string.detail_watch_provider_free
        WatchProviderOfferCategory.FREE_WITH_ADS -> Res.string.detail_watch_provider_free_ads
    }
