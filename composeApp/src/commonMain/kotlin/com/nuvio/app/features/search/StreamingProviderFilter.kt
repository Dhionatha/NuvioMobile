package com.nuvio.app.features.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioBottomSheetDivider
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.collection.StreamingOfferFilter
import com.nuvio.app.features.collection.providerVisibleForFacet
import com.nuvio.app.features.details.MetaWatchProvider
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_clear
import nuvio.composeapp.generated.resources.action_close
import nuvio.composeapp.generated.resources.action_done
import nuvio.composeapp.generated.resources.discover_offer_all
import nuvio.composeapp.generated.resources.discover_offer_free
import nuvio.composeapp.generated.resources.discover_offer_my_services
import nuvio.composeapp.generated.resources.discover_offer_rent_buy
import nuvio.composeapp.generated.resources.discover_offer_subscription
import nuvio.composeapp.generated.resources.discover_streaming_filters_hide
import nuvio.composeapp.generated.resources.discover_streaming_filters_show
import nuvio.composeapp.generated.resources.discover_streaming_services_sheet_title
import org.jetbrains.compose.resources.stringResource

/**
 * Streaming-service filter for Discover, JustWatch-style: an offer-type segmented row
 * (Todos / Meus Serviços / Assinaturas / Comprar-Alugar / Grátis) above a horizontal rail of
 * provider logos. The classified facets only exist while provider offer classification is
 * enabled in TMDB settings, and the rail then shows only providers proven against TMDB for
 * the active facet and media type.
 */
@Composable
internal fun StreamingProviderFilterRow(
    options: List<MetaWatchProvider>,
    selectedIds: Set<Int>,
    myServices: Set<Int>,
    available: Boolean,
    offerFilter: StreamingOfferFilter,
    classifiedSubscriptionProviders: Set<Int>,
    classifiedFreeProviders: Set<Int>,
    classifiedRentBuyProviders: Set<Int>,
    availableProviderIdsForType: Set<Int>,
    onToggle: (Int) -> Unit,
    onOfferFilterSelected: (StreamingOfferFilter) -> Unit,
    modifier: Modifier = Modifier,
    highlightedOfferFilter: StreamingOfferFilter? = offerFilter,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s8),
    ) {
        StreamingOfferPillsRow(
            offerFilter = offerFilter,
            highlightedOfferFilter = highlightedOfferFilter,
            myServices = myServices,
            available = available,
            onOfferFilterSelected = onOfferFilterSelected,
        )

        val visibleOptions = visibleStreamingOptions(
            options = options,
            offerFilter = offerFilter,
            myServices = myServices,
            classifiedSubscriptionProviders = classifiedSubscriptionProviders,
            classifiedFreeProviders = classifiedFreeProviders,
            classifiedRentBuyProviders = classifiedRentBuyProviders,
            availableProviderIdsForType = availableProviderIdsForType,
        )
        val tilesInteractive = available
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (visibleOptions.isEmpty() && available) {
                Box(
                    modifier = Modifier.size(52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NuvioLoadingIndicator(size = 28.dp)
                }
            }
            visibleOptions.forEach { provider ->
                StreamingProviderTile(
                    provider = provider,
                    selected = provider.id in selectedIds,
                    interactive = tilesInteractive,
                    dimmed = !available,
                    onClick = { onToggle(provider.id) },
                )
            }
        }
    }
}

@Composable
private fun StreamingOfferPillsRow(
    offerFilter: StreamingOfferFilter,
    highlightedOfferFilter: StreamingOfferFilter?,
    myServices: Set<Int>,
    available: Boolean,
    onOfferFilterSelected: (StreamingOfferFilter) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StreamingOfferFilter.entries
            .filter { offer ->
                offer != StreamingOfferFilter.MY_SERVICES || myServices.isNotEmpty()
            }
            .forEach { offer ->
                StreamingOfferPill(
                    label = stringResource(
                        when (offer) {
                            StreamingOfferFilter.ALL -> Res.string.discover_offer_all
                            StreamingOfferFilter.MY_SERVICES -> Res.string.discover_offer_my_services
                            StreamingOfferFilter.SUBSCRIPTION -> Res.string.discover_offer_subscription
                            StreamingOfferFilter.RENT_BUY -> Res.string.discover_offer_rent_buy
                            StreamingOfferFilter.FREE -> Res.string.discover_offer_free
                        },
                    ),
                    selected = offer == highlightedOfferFilter,
                    enabled = available,
                    onClick = { onOfferFilterSelected(offer) },
                )
            }
    }
}

private fun visibleStreamingOptions(
    options: List<MetaWatchProvider>,
    offerFilter: StreamingOfferFilter,
    myServices: Set<Int>,
    classifiedSubscriptionProviders: Set<Int>,
    classifiedFreeProviders: Set<Int>,
    classifiedRentBuyProviders: Set<Int>,
    availableProviderIdsForType: Set<Int>,
): List<MetaWatchProvider> = options.filter { provider ->
    providerVisibleForFacet(
        offer = offerFilter,
        providerId = provider.id,
        myServices = myServices,
        subscriptionIds = classifiedSubscriptionProviders,
        freeIds = classifiedFreeProviders,
        rentBuyIds = classifiedRentBuyProviders,
        availableProviderIdsForType = availableProviderIdsForType,
    )
}

/**
 * Bottom-sheet variant of the streaming filter (layout setting): offer tabs on top, a logo
 * grid below. Driven by the same facet/selection state as the inline rail.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StreamingServicesSheetHost(
    visible: Boolean,
    options: List<MetaWatchProvider>,
    selectedIds: Set<Int>,
    myServices: Set<Int>,
    available: Boolean,
    offerFilter: StreamingOfferFilter,
    classifiedSubscriptionProviders: Set<Int>,
    classifiedFreeProviders: Set<Int>,
    classifiedRentBuyProviders: Set<Int>,
    availableProviderIdsForType: Set<Int>,
    onToggle: (Int) -> Unit,
    onOfferFilterSelected: (StreamingOfferFilter) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    highlightedOfferFilter: StreamingOfferFilter? = offerFilter,
) {
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    StreamingServicesSheet(
        sheetState = sheetState,
        onDismiss = {
            scope.launch {
                dismissNuvioBottomSheet(sheetState, onDismiss)
            }
        },
        options = options,
        selectedIds = selectedIds,
        myServices = myServices,
        available = available,
        offerFilter = offerFilter,
        classifiedSubscriptionProviders = classifiedSubscriptionProviders,
        classifiedFreeProviders = classifiedFreeProviders,
        classifiedRentBuyProviders = classifiedRentBuyProviders,
        availableProviderIdsForType = availableProviderIdsForType,
        onToggle = onToggle,
        onOfferFilterSelected = onOfferFilterSelected,
        onClear = onClear,
        highlightedOfferFilter = highlightedOfferFilter,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StreamingServicesSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    options: List<MetaWatchProvider>,
    selectedIds: Set<Int>,
    myServices: Set<Int>,
    available: Boolean,
    offerFilter: StreamingOfferFilter,
    classifiedSubscriptionProviders: Set<Int>,
    classifiedFreeProviders: Set<Int>,
    classifiedRentBuyProviders: Set<Int>,
    availableProviderIdsForType: Set<Int>,
    onToggle: (Int) -> Unit,
    onOfferFilterSelected: (StreamingOfferFilter) -> Unit,
    onClear: () -> Unit,
    highlightedOfferFilter: StreamingOfferFilter?,
) {
    val tokens = MaterialTheme.nuvio
    val visibleOptions = visibleStreamingOptions(
        options = options,
        offerFilter = offerFilter,
        myServices = myServices,
        classifiedSubscriptionProviders = classifiedSubscriptionProviders,
        classifiedFreeProviders = classifiedFreeProviders,
        classifiedRentBuyProviders = classifiedRentBuyProviders,
        availableProviderIdsForType = availableProviderIdsForType,
    )
    NuvioModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = nuvioSafeBottomPadding(tokens.spacing.screenHorizontal)),
            verticalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s8),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = tokens.spacing.screenHorizontal),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.discover_streaming_services_sheet_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.colors.textPrimary,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        tint = tokens.colors.textMuted,
                    )
                }
            }
            Box(modifier = Modifier.padding(horizontal = tokens.spacing.screenHorizontal)) {
                StreamingOfferPillsRow(
                    offerFilter = offerFilter,
                    highlightedOfferFilter = highlightedOfferFilter,
                    myServices = myServices,
                    available = available,
                    onOfferFilterSelected = onOfferFilterSelected,
                )
            }
            NuvioBottomSheetDivider()
            if (visibleOptions.isEmpty() && available) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(NuvioTokens.Space.s28),
                    contentAlignment = Alignment.Center,
                ) {
                    NuvioLoadingIndicator(size = 28.dp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = tokens.breakpoints.largePhone),
                    contentPadding = PaddingValues(NuvioTokens.Space.s16),
                    horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s12),
                    verticalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s16),
                ) {
                    items(visibleOptions, key = { provider -> provider.id }) { provider ->
                        StreamingProviderTile(
                            provider = provider,
                            selected = provider.id in selectedIds,
                            interactive = available,
                            dimmed = !available,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            onClick = { onToggle(provider.id) },
                        )
                    }
                }
            }
            NuvioBottomSheetDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = tokens.spacing.screenHorizontal, vertical = NuvioTokens.Space.s12),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onClear,
                    enabled = selectedIds.isNotEmpty(),
                ) {
                    Text(text = stringResource(Res.string.action_clear))
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(Res.string.action_done))
                }
            }
        }
    }
}

@Composable
private fun StreamingOfferPill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (selected) {
                    tokens.colors.accent.copy(alpha = tokens.opacity.selected)
                } else {
                    tokens.colors.surface
                },
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = NuvioTokens.Space.s12, vertical = NuvioTokens.Space.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> tokens.colors.textDisabled
                selected -> tokens.colors.accent
                else -> tokens.colors.textMuted
            },
            fontWeight = if (selected) FontWeight.SemiBold else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StreamingProviderTile(
    provider: MetaWatchProvider,
    selected: Boolean,
    interactive: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(52.dp),
) {
    val tokens = MaterialTheme.nuvio
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .then(if (interactive) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (dimmed) 0.45f else 1f),
        contentAlignment = Alignment.Center,
    ) {
        if (provider.logo != null) {
            AsyncImage(
                model = provider.logo,
                contentDescription = provider.name,
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape),
                contentScale = ContentScale.Fit,
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(tokens.colors.surface),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = provider.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textPrimary,
                )
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(NuvioTokens.Space.s6)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(tokens.colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = tokens.colors.onAccent,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

/**
 * JustWatch-style pill that collapses/expands the streaming filters (shared by Discover and
 * Library). With a selection it shows up to 5 overlapped provider logos plus the selected
 * count; without one it previews the first 5 facet-visible catalog services with the total
 * as badge.
 */
@Composable
internal fun StreamingFiltersToggleButton(
    options: List<MetaWatchProvider>,
    selectedIds: Set<Int>,
    myServices: Set<Int>,
    offerFilter: StreamingOfferFilter,
    classifiedSubscriptionProviders: Set<Int>,
    classifiedFreeProviders: Set<Int>,
    classifiedRentBuyProviders: Set<Int>,
    availableProviderIdsForType: Set<Int>,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    engaged: Boolean = false,
    showExpansionArrow: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val tokens = MaterialTheme.nuvio
    val selectedProviders = options.filter { provider -> provider.id in selectedIds }
    val previewProviders = if (selectedProviders.isNotEmpty()) {
        selectedProviders
    } else {
        options.filter { provider ->
            providerVisibleForFacet(
                offer = offerFilter,
                providerId = provider.id,
                myServices = myServices,
                subscriptionIds = classifiedSubscriptionProviders,
                freeIds = classifiedFreeProviders,
                rentBuyIds = classifiedRentBuyProviders,
                availableProviderIdsForType = availableProviderIdsForType,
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
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(
                    if (engaged) {
                        tokens.colors.accent.copy(alpha = tokens.opacity.selected)
                    } else {
                        tokens.colors.surface
                    },
                )
                .then(
                    if (engaged) {
                        Modifier.border(1.dp, tokens.colors.accent, RoundedCornerShape(percent = 50))
                    } else {
                        Modifier
                    },
                )
                .then(
                    when {
                        onLongClick == null -> Modifier.clickable(onClick = onClick)
                        onLongClickLabel != null -> Modifier.combinedClickable(
                            onClick = onClick,
                            onLongClick = onLongClick,
                            onLongClickLabel = onLongClickLabel,
                        )
                        else -> Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    },
                )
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
            if (showExpansionArrow) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = tokens.colors.textMuted,
                    modifier = Modifier.size(NuvioTokens.Icon.sm + NuvioTokens.Space.s2),
                )
            }
        }
        if (engaged && offerFilter != StreamingOfferFilter.ALL) {
            val facetIcon = when (offerFilter) {
                StreamingOfferFilter.SUBSCRIPTION -> Icons.Rounded.Subscriptions
                StreamingOfferFilter.RENT_BUY -> Icons.Rounded.ShoppingCart
                StreamingOfferFilter.FREE -> Icons.Rounded.CardGiftcard
                StreamingOfferFilter.MY_SERVICES -> Icons.Rounded.Star
                StreamingOfferFilter.ALL -> null
            }
            if (facetIcon != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-4).dp, y = 4.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = facetIcon,
                        contentDescription = stringResource(
                            when (offerFilter) {
                                StreamingOfferFilter.SUBSCRIPTION -> Res.string.discover_offer_subscription
                                StreamingOfferFilter.RENT_BUY -> Res.string.discover_offer_rent_buy
                                StreamingOfferFilter.FREE -> Res.string.discover_offer_free
                                StreamingOfferFilter.MY_SERVICES -> Res.string.discover_offer_my_services
                                StreamingOfferFilter.ALL -> Res.string.discover_offer_all
                            },
                        ),
                        tint = tokens.colors.onAccent,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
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
