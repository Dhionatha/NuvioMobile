package com.nuvio.app.features.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.nuvio
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.ui.NuvioDropdownChip
import com.nuvio.app.core.ui.NuvioDropdownOption
import com.nuvio.app.core.ui.NuvioNetworkOfflineCard
import com.nuvio.app.features.collection.StreamingOfferFilter
import com.nuvio.app.features.collection.providerVisibleForFacet
import com.nuvio.app.features.settings.StreamingServicesLayout
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.components.PosterGridRow
import com.nuvio.app.features.home.components.PosterGridSkeletonRow
import com.nuvio.app.features.home.components.HomeEmptyStateCard
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.discoverContent(
    state: DiscoverUiState,
    isSourceLoading: Boolean,
    columns: Int,
    networkCondition: NetworkCondition,
    onTypeSelected: (String) -> Unit,
    onCatalogSelected: (String) -> Unit,
    onGenreSelected: (String?) -> Unit,
    onStreamingProviderToggled: (Int) -> Unit = {},
    onStreamingOfferFilterSelected: (StreamingOfferFilter) -> Unit = {},
    onStreamingProvidersCleared: () -> Unit = {},
    streamingFiltersExpanded: Boolean = true,
    onStreamingFiltersExpandedChange: (Boolean) -> Unit = {},
    onRetry: (() -> Unit)? = null,
    watchedKeys: Set<String> = emptySet(),
    fullyWatchedSeriesKeys: Set<String> = emptySet(),
    onPosterClick: ((MetaPreview) -> Unit)? = null,
    onPosterLongClick: ((MetaPreview) -> Unit)? = null,
) {
    item {
        var showStreamingSheet by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DiscoverSectionHeader(modifier = Modifier.weight(1f))
                if (state.streamingServicesEnabled) {
                    StreamingFiltersToggleButton(
                        state = state,
                        expanded = streamingFiltersExpanded,
                        onClick = {
                            if (state.streamingServicesLayout == StreamingServicesLayout.SHEET) {
                                showStreamingSheet = true
                            } else {
                                onStreamingFiltersExpandedChange(!streamingFiltersExpanded)
                            }
                        },
                    )
                }
            }
            if (state.streamingServicesEnabled && state.selectedStreamingProviders.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onStreamingProvidersCleared) {
                        Text(text = stringResource(Res.string.action_clear))
                    }
                }
            }
        }
        StreamingServicesSheetHost(
            visible = showStreamingSheet && state.streamingServicesLayout == StreamingServicesLayout.SHEET,
            options = state.streamingProviderOptions,
            selectedIds = state.selectedStreamingProviders,
            myServices = state.myStreamingProviders,
            available = state.streamingProvidersAvailable,
            offerFilter = state.streamingOfferFilter,
            classifiedSubscriptionProviders = state.classifiedSubscriptionProviders,
            classifiedFreeProviders = state.classifiedFreeProviders,
            classifiedRentBuyProviders = state.classifiedRentBuyProviders,
            availableProviderIdsForType = state.typeStreamingProviderIds,
            onToggle = onStreamingProviderToggled,
            onOfferFilterSelected = onStreamingOfferFilterSelected,
            onClear = onStreamingProvidersCleared,
            onDismiss = { showStreamingSheet = false },
        )
    }
    item {
        DiscoverFilterRow(
            state = state,
            modifier = Modifier.padding(horizontal = 16.dp),
            onTypeSelected = onTypeSelected,
            onCatalogSelected = onCatalogSelected,
            onGenreSelected = onGenreSelected,
        )
    }
    if (
        streamingFiltersExpanded &&
        state.streamingServicesEnabled &&
        state.streamingServicesLayout == StreamingServicesLayout.RAIL
    ) {
        item {
            StreamingProviderFilterRow(
                options = state.streamingProviderOptions,
                selectedIds = state.selectedStreamingProviders,
                myServices = state.myStreamingProviders,
                available = state.streamingProvidersAvailable,
                offerFilter = state.streamingOfferFilter,
                classifiedSubscriptionProviders = state.classifiedSubscriptionProviders,
                classifiedFreeProviders = state.classifiedFreeProviders,
                classifiedRentBuyProviders = state.classifiedRentBuyProviders,
                availableProviderIdsForType = state.typeStreamingProviderIds,
                onToggle = onStreamingProviderToggled,
                onOfferFilterSelected = onStreamingOfferFilterSelected,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
    if (state.isTmdbDiscoverActive || state.selectedCatalog != null) {
        item {
            val contextSource = if (state.isTmdbDiscoverActive) {
                stringResource(Res.string.discover_catalog_streaming_services)
            } else {
                state.selectedCatalog?.addonName.orEmpty()
            }
            Text(
                text = stringResource(
                    Res.string.discover_catalog_context,
                    contextSource,
                    (state.selectedType ?: state.selectedCatalog?.type.orEmpty()).displayTypeLabel(),
                ),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    when {
        (state.isLoading || isSourceLoading) && state.items.isEmpty() -> {
            items(2) {
                PosterGridSkeletonRow(
                    columns = columns,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        state.items.isEmpty() -> {
            item {
                DiscoverEmptyStateCard(
                    reason = state.emptyStateReason,
                    errorMessage = state.errorMessage,
                    networkCondition = networkCondition,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        else -> {
            items(count = (state.items.size + columns - 1) / columns) { rowIndex ->
                val firstIndex = rowIndex * columns
                PosterGridRow(
                    items = state.items.subList(firstIndex, minOf(firstIndex + columns, state.items.size)),
                    columns = columns,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    watchedKeys = watchedKeys,
                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                    onPosterClick = onPosterClick,
                    onPosterLongClick = onPosterLongClick,
                )
            }
            if (state.isLoading) {
                item {
                    CatalogLoadingFooter(
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverSectionHeader(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.compose_search_discover_title),
        modifier = modifier,
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun DiscoverFilterRow(
    state: DiscoverUiState,
    onTypeSelected: (String) -> Unit,
    onCatalogSelected: (String) -> Unit,
    onGenreSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NuvioDropdownChip(
            title = stringResource(Res.string.discover_select_type),
            label = state.selectedType?.displayTypeLabel() ?: stringResource(Res.string.discover_type),
            selectedKey = state.selectedType,
            options = state.typeOptions.map { NuvioDropdownOption(key = it, label = it.displayTypeLabel()) },
            enabled = state.typeOptions.isNotEmpty(),
            onSelected = { onTypeSelected(it.key) },
        )
        val catalogDropdownOptions = buildList {
            if (state.streamingServicesEnabled) {
                add(
                    NuvioDropdownOption(
                        key = STREAMING_CATALOG_KEY,
                        label = stringResource(Res.string.discover_catalog_streaming_services),
                    ),
                )
            }
            addAll(
                state.catalogOptions.map { option ->
                    NuvioDropdownOption(key = option.key, label = option.catalogName)
                },
            )
        }
        NuvioDropdownChip(
            title = stringResource(Res.string.discover_select_catalog),
            label = if (state.isTmdbDiscoverActive) {
                stringResource(Res.string.discover_catalog_streaming_services)
            } else {
                state.selectedCatalog?.catalogName ?: stringResource(Res.string.discover_catalog)
            },
            selectedKey = if (state.isTmdbDiscoverActive) STREAMING_CATALOG_KEY else state.selectedCatalogKey,
            options = catalogDropdownOptions,
            enabled = state.catalogOptions.isNotEmpty() || state.streamingServicesEnabled,
            onSelected = { onCatalogSelected(it.key) },
        )

        val selectedCatalog = state.selectedCatalog
        val genreRequired = !state.isTmdbDiscoverActive && selectedCatalog?.genreRequired == true
        val genreOptions = buildList {
            if (!genreRequired) {
                add(NuvioDropdownOption(key = "", label = stringResource(Res.string.discover_all_genres)))
            }
            addAll(state.genreOptions.map { genre -> NuvioDropdownOption(key = genre, label = genre) })
        }
        NuvioDropdownChip(
            title = stringResource(Res.string.discover_select_genre),
            label = state.selectedGenre ?: stringResource(Res.string.discover_all_genres),
            selectedKey = state.selectedGenre ?: "",
            options = genreOptions,
            enabled = genreOptions.size > 1 || genreRequired,
            onSelected = { option ->
                onGenreSelected(option.key.ifBlank { null })
            },
        )
    }
}

/**
 * JustWatch-style pill that collapses/expands the streaming filters. With a selection it
 * shows up to 5 overlapped provider logos plus the selected count; without one it previews
 * the first 5 catalog services with the catalog total as badge.
 */
@Composable
private fun StreamingFiltersToggleButton(
    state: DiscoverUiState,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val selectedProviders = state.streamingProviderOptions
        .filter { provider -> provider.id in state.selectedStreamingProviders }
    val previewProviders = if (selectedProviders.isNotEmpty()) {
        selectedProviders
    } else {
        state.streamingProviderOptions.filter { provider ->
            providerVisibleForFacet(
                offer = state.streamingOfferFilter,
                providerId = provider.id,
                myServices = state.myStreamingProviders,
                subscriptionIds = state.classifiedSubscriptionProviders,
                freeIds = state.classifiedFreeProviders,
                rentBuyIds = state.classifiedRentBuyProviders,
                availableProviderIdsForType = state.typeStreamingProviderIds,
            )
        }
    }
    val badgeCount = if (selectedProviders.isNotEmpty()) {
        selectedProviders.size
    } else {
        previewProviders.size
    }
    val toggleDescription = stringResource(
        if (expanded) Res.string.discover_streaming_filters_hide else Res.string.discover_streaming_filters_show,
    )
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(tokens.colors.surface)
                .clickable(onClick = onClick)
                .padding(horizontal = NuvioTokens.Space.s12, vertical = tokens.components.chipVerticalPadding),
            horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        if (previewProviders.isNotEmpty()) {
            val visibleCount = minOf(previewProviders.size, 5)
            Box(
                modifier = Modifier
                    .width(24.dp + 14.dp * (visibleCount - 1))
                    .size(24.dp),
            ) {
                previewProviders.take(visibleCount).forEachIndexed { index, provider ->
                    Box(
                        modifier = Modifier
                            .offset(x = (14 * index).dp)
                            .size(24.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (provider.logo != null) {
                            AsyncImage(
                                model = provider.logo,
                                contentDescription = provider.name,
                                modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Text(
                                text = provider.name.take(1).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.colors.textPrimary,
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(tokens.colors.surface),
                            )
                        }
                    }
                }
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.FilterList,
                contentDescription = toggleDescription,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(NuvioTokens.Icon.sm + NuvioTokens.Space.s2),
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = tokens.colors.textMuted,
            modifier = Modifier.size(NuvioTokens.Icon.sm + NuvioTokens.Space.s2),
        )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-6).dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(tokens.colors.accent)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = tokens.colors.onAccent,
                )
            }
        }
    }
}

@Composable
private fun CatalogLoadingFooter(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        NuvioLoadingIndicator(
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun DiscoverEmptyStateCard(
    reason: DiscoverEmptyStateReason?,
    errorMessage: String?,
    networkCondition: NetworkCondition,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (
        reason == DiscoverEmptyStateReason.RequestFailed &&
        (networkCondition == NetworkCondition.NoInternet || networkCondition == NetworkCondition.ServersUnreachable)
    ) {
        NuvioNetworkOfflineCard(
            condition = networkCondition,
            modifier = modifier,
            onRetry = onRetry,
        )
        return
    }

    val title: String
    val message: String

    when (reason) {
        DiscoverEmptyStateReason.NoActiveAddons -> {
            title = stringResource(Res.string.home_empty_no_sources_title)
            message = stringResource(Res.string.search_empty_no_sources_message)
        }

        DiscoverEmptyStateReason.NoDiscoverCatalogs -> {
            title = stringResource(Res.string.discover_empty_no_catalogs_title)
            message = stringResource(Res.string.discover_empty_no_catalogs_message)
        }

        DiscoverEmptyStateReason.RequestFailed -> {
            title = stringResource(Res.string.discover_empty_load_failed_title)
            message = errorMessage ?: stringResource(Res.string.discover_empty_load_failed_message)
        }

        DiscoverEmptyStateReason.StreamingFilterNoResults -> {
            title = stringResource(Res.string.discover_empty_streaming_filter_title)
            message = stringResource(Res.string.discover_empty_streaming_filter_message)
        }

        DiscoverEmptyStateReason.NoResults, null -> {
            title = stringResource(Res.string.discover_empty_no_results_title)
            message = stringResource(Res.string.discover_empty_no_results_message)
        }
    }

    HomeEmptyStateCard(
        modifier = modifier,
        title = title,
        message = message,
        actionLabel = if (reason == DiscoverEmptyStateReason.RequestFailed) {
            stringResource(Res.string.action_retry)
        } else {
            null
        },
        onActionClick = if (reason == DiscoverEmptyStateReason.RequestFailed) onRetry else null,
    )
}

@Composable
private fun String.displayTypeLabel(): String =
    when (lowercase()) {
        "movie" -> stringResource(Res.string.media_movies)
        "series" -> stringResource(Res.string.media_series)
        "anime" -> stringResource(Res.string.media_anime)
        "channel" -> stringResource(Res.string.media_channels)
        "tv" -> stringResource(Res.string.media_tv)
        else -> replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
