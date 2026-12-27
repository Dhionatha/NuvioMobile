package com.nuvio.app.features.search

import co.touchlab.kermit.Logger
import com.nuvio.app.core.i18n.localizedMediaTypeLabel
import com.nuvio.app.features.addons.AddonCatalog
import com.nuvio.app.features.addons.AddonExtraProperty
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.addons.firstEnabledManifestError
import com.nuvio.app.features.addons.hasPendingEnabledManifests
import com.nuvio.app.features.collection.ProviderOfferClassification
import com.nuvio.app.features.collection.StreamingOfferFilter
import com.nuvio.app.features.collection.TmdbCollectionMediaType
import com.nuvio.app.features.collection.TmdbCollectionSourceResolver
import com.nuvio.app.features.collection.decodeProviderClassification
import com.nuvio.app.features.collection.encodeProviderClassification
import com.nuvio.app.features.collection.isoEpochDays
import com.nuvio.app.features.collection.providerClassificationDue
import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.servers.ServerCatalog
import com.nuvio.app.features.servers.ServerMediaKind
import com.nuvio.app.features.servers.serverMessage
import com.nuvio.app.features.servers.ServerRepository
import com.nuvio.app.features.tmdb.ProviderOfferAutoUpdate
import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.mergeProviderCatalogs
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.normalizeTmdbLanguage
import com.nuvio.app.features.tmdb.preferredWatchProviderRegion
import com.nuvio.app.features.catalog.CATALOG_PAGE_SIZE
import com.nuvio.app.features.catalog.CatalogPage
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.catalog.buildCatalogUrl
import com.nuvio.app.features.catalog.fetchCatalogPage
import com.nuvio.app.features.catalog.mergeCatalogItems
import com.nuvio.app.features.catalog.nextCatalogPaginationState
import com.nuvio.app.features.catalog.supportsPagination
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.filterReleasedItems
import com.nuvio.app.core.poster.withCustomPosterUrls
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString

internal fun <T> canReuseRequestState(
    forceRefresh: Boolean,
    requestKey: T,
    cachedRequestKey: T?,
): Boolean = !forceRefresh && requestKey == cachedRequestKey

private const val STREAMING_RELOAD_DEBOUNCE_MS = 250L
private const val TMDB_DISCOVER_TIMEOUT_MS = 30_000L

/** Synthetic catalog key representing the TMDB streaming-services feed in the catalog picker. */
internal const val STREAMING_CATALOG_KEY = "__streaming_services__"

internal fun encodeStreamingSelectionsByFacet(
    selections: Map<StreamingOfferFilter, Set<Int>>,
): String =
    selections.entries
        .filter { (_, ids) -> ids.isNotEmpty() }
        .joinToString(";") { (facet, ids) -> "${facet.name}=${ids.sorted().joinToString(",")}" }

internal fun decodeStreamingSelectionsByFacet(
    value: String?,
): MutableMap<StreamingOfferFilter, Set<Int>> {
    val result = mutableMapOf<StreamingOfferFilter, Set<Int>>()
    value?.split(';')?.forEach { entry ->
        val parts = entry.split('=', limit = 2)
        if (parts.size != 2) return@forEach
        val facet = runCatching { StreamingOfferFilter.valueOf(parts[0].trim()) }.getOrNull() ?: return@forEach
        val ids = parts[1].split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
        if (ids.isNotEmpty()) {
            result[facet] = ids
        }
    }
    return result
}

/** TMDB media type for a Discover tab type, or null for non movie/series tabs. */
internal fun mediaTypeForDiscoverType(selectedType: String?): TmdbCollectionMediaType? =
    when (selectedType?.trim()?.lowercase()) {
        "movie" -> TmdbCollectionMediaType.MOVIE
        "series", "tv", "anime" -> TmdbCollectionMediaType.TV
        else -> null
    }

/**
 * Providers actually queried for an offer facet: the temporary selection, narrowed to the
 * facet scope. MY_SERVICES scopes to the user's services, defaulting to all of them when
 * the selection does not intersect them (same defaulting as the other facets).
 */
internal fun effectiveStreamingProviderIds(
    offerFilter: StreamingOfferFilter,
    selectedProviders: Set<Int>,
    myServices: Set<Int>,
): Set<Int> =
    if (offerFilter == StreamingOfferFilter.MY_SERVICES) {
        selectedProviders.intersect(myServices).ifEmpty { myServices }
    } else {
        selectedProviders
    }

/**
 * TMDB media type for the streaming-filtered Discover feed, or null when it does not apply.
 * Server catalogs never switch to TMDB; anime catalogs count as TV.
 */
internal fun resolveStreamingDiscoverMediaType(
    selectedType: String?,
    isServerCatalog: Boolean,
    providerIds: Set<Int>,
    offerFilter: StreamingOfferFilter,
    streamingEngaged: Boolean = false,
    streamingEnabled: Boolean = true,
): TmdbCollectionMediaType? {
    if (!streamingEnabled || isServerCatalog) return null
    val filtersActive = streamingEngaged ||
        providerIds.isNotEmpty() ||
        offerFilter != StreamingOfferFilter.ALL
    if (!filtersActive) return null
    return mediaTypeForDiscoverType(selectedType)
}

internal fun resolveDiscoverCatalog(
    sources: List<DiscoverCatalogOption>,
    preferredCatalogKey: String?,
    currentCatalogKey: String?,
): DiscoverCatalogOption? =
    sources.firstOrNull { it.key == preferredCatalogKey }
        ?: sources.firstOrNull { it.key == currentCatalogKey }
        ?: sources.firstOrNull()

private data class DiscoverRequestKey(
    val sources: List<DiscoverCatalogOption>,
    val hideUnreleasedContent: Boolean,
    val hasPendingAddonManifests: Boolean,
    val selectedStreamingProviders: Set<Int> = emptySet(),
    val streamingOfferFilter: StreamingOfferFilter = StreamingOfferFilter.ALL,
)

object SearchRepository {
    private val log = Logger.withTag("SearchRepository")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()
    private val _discoverUiState = MutableStateFlow(DiscoverUiState())
    val discoverUiState: StateFlow<DiscoverUiState> = _discoverUiState.asStateFlow()

    private var activeJob: Job? = null
    private var activeDiscoverJob: Job? = null
    private var lastRequestKey: String? = null
    private var discoverSources: List<DiscoverCatalogOption> = emptyList()
    private var lastDiscoverRequestKey: DiscoverRequestKey? = null
    private var selectedStreamingProviderIds: Set<Int> = emptySet()
    private var streamingProviderSelectionLoaded = false
    private var streamingProviderOptionsState: List<MetaWatchProvider> = emptyList()
    private var movieProviderIdsState: Set<Int> = emptySet()
    private var tvProviderIdsState: Set<Int> = emptySet()
    private var streamingProvidersAvailableState = false
    private var streamingOptionsLoadStarted = false
    private var streamingOfferFilterState: StreamingOfferFilter = StreamingOfferFilter.ALL
    private var myStreamingProviderIds: Set<Int> = emptySet()
    private var streamingModeEngagedState = false
    private val streamingSelectionsByFacet = mutableMapOf<StreamingOfferFilter, Set<Int>>()

    private val _streamingSyncVersion = MutableStateFlow(0L)
    val streamingSyncVersion: StateFlow<Long> = _streamingSyncVersion.asStateFlow()

    private fun bumpStreamingSync() {
        _streamingSyncVersion.value += 1
    }
    private val tmdbGenreOptionsCache = mutableMapOf<TmdbCollectionMediaType, List<String>>()
    private val tmdbGenreOptionsLoadStarted = mutableSetOf<TmdbCollectionMediaType>()
    private var discoverRequestSequence = 0
    private var streamingReloadJob: Job? = null
    private val providerClassifications = mutableMapOf<TmdbCollectionMediaType, ProviderOfferClassification>()
    private var providerClassificationDerivationJob: Job? = null

    private val _providerClassificationProgress = MutableStateFlow<ProviderClassificationProgress?>(null)
    val providerClassificationProgress: StateFlow<ProviderClassificationProgress?> =
        _providerClassificationProgress.asStateFlow()

    private val _myStreamingServicesState = MutableStateFlow<Set<Int>>(emptySet())
    val myStreamingServices: StateFlow<Set<Int>> = _myStreamingServicesState.asStateFlow()

    // Read-only mirror of the in-memory classifications so other surfaces (Library) can scope
    // their streaming rail by both media types without touching DiscoverUiState, whose
    // classification sets follow only the selected Discover tab.
    private val _streamingProviderClassifications =
        MutableStateFlow<Map<TmdbCollectionMediaType, ProviderOfferClassification>>(emptyMap())
    val streamingProviderClassifications: StateFlow<Map<TmdbCollectionMediaType, ProviderOfferClassification>> =
        _streamingProviderClassifications.asStateFlow()

    private val _streamingProviderOptionsState = MutableStateFlow<List<MetaWatchProvider>>(emptyList())
    val streamingProviderOptions: StateFlow<List<MetaWatchProvider>> = _streamingProviderOptionsState.asStateFlow()

    private fun ensureStreamingSelectionLoaded() {
        if (streamingProviderSelectionLoaded) return
        streamingProviderSelectionLoaded = true
        selectedStreamingProviderIds = DiscoverSelectionStorage.loadStreamingProviderIds()
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.toSet()
            .orEmpty()
        streamingOfferFilterState = DiscoverSelectionStorage.loadStreamingOfferFilter()
            ?.let { raw -> runCatching { StreamingOfferFilter.valueOf(raw) }.getOrNull() }
            ?: StreamingOfferFilter.ALL
        val storedMyServices = DiscoverSelectionStorage.loadMyStreamingProviderIds()
        myStreamingProviderIds = storedMyServices
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.toSet()
            .orEmpty()
        _myStreamingServicesState.value = myStreamingProviderIds
        loadPersistedClassifications()
        if (streamingOfferFilterState == StreamingOfferFilter.MY_SERVICES && myStreamingProviderIds.isEmpty()) {
            streamingOfferFilterState = StreamingOfferFilter.ALL
        }
        streamingSelectionsByFacet.clear()
        streamingSelectionsByFacet.putAll(
            decodeStreamingSelectionsByFacet(DiscoverSelectionStorage.loadStreamingSelectionsByFacet()),
        )
        if (streamingSelectionsByFacet.isEmpty() && selectedStreamingProviderIds.isNotEmpty()) {
            streamingSelectionsByFacet[streamingOfferFilterState] = selectedStreamingProviderIds
        }
        selectedStreamingProviderIds = streamingSelectionsByFacet[streamingOfferFilterState].orEmpty()
        streamingModeEngagedState = DiscoverSelectionStorage.loadStreamingModeEngaged()
            ?: (selectedStreamingProviderIds.isNotEmpty() || streamingOfferFilterState != StreamingOfferFilter.ALL)
    }

    private fun engageStreamingMode() {
        if (streamingModeEngagedState) return
        streamingModeEngagedState = true
        DiscoverSelectionStorage.saveStreamingModeEngaged(true)
        bumpStreamingSync()
    }

    private fun clearStreamingMode() {
        if (!streamingModeEngagedState) return
        streamingModeEngagedState = false
        DiscoverSelectionStorage.saveStreamingModeEngaged(false)
        bumpStreamingSync()
    }

    /**
     * Offer facet actually in effect: MY_SERVICES without any service chosen falls back to ALL.
     */
    private fun effectiveStreamingOfferFilter(): StreamingOfferFilter {
        val offer = streamingOfferFilterState
        return if (offer == StreamingOfferFilter.MY_SERVICES && myStreamingProviderIds.isEmpty()) {
            StreamingOfferFilter.ALL
        } else {
            offer
        }
    }

    private fun classificationRegion(language: String): String =
        preferredWatchProviderRegion(normalizeTmdbLanguage(language))

    private fun currentEpochDay(): Long = isoEpochDays(CurrentDateProvider.todayIsoDate()) ?: 0L

    private fun loadPersistedClassifications() {
        val region = classificationRegion(TmdbSettingsRepository.snapshot().language)
        TmdbCollectionMediaType.entries.forEach { mediaType ->
            if (providerClassifications[mediaType] == null) {
                decodeProviderClassification(
                    DiscoverSelectionStorage.loadProviderClassification(mediaType.value),
                    mediaType.value,
                    region,
                )?.let { providerClassifications[mediaType] = it }
            }
        }
    }

    fun onProviderClassificationSettingChanged() {
        ensureStreamingSelectionLoaded()
        publishStreamingFilterStates()
        ensureProviderClassificationDerivation(force = false)
    }

    /** Discover streaming is shown only while both the per-screen toggle and the TMDB master switch are on. */
    private fun effectiveStreamingServicesEnabled(): Boolean =
        TmdbSettingsRepository.snapshot().enabled &&
            ThemeSettingsRepository.streamingServicesMasterEnabled.value &&
            ThemeSettingsRepository.streamingServicesEnabled.value

    fun onStreamingServicesEnabledChanged() {
        ensureStreamingSelectionLoaded()
        ThemeSettingsRepository.ensureLoaded()
        if (!effectiveStreamingServicesEnabled()) {
            providerClassificationDerivationJob?.cancel()
            providerClassificationDerivationJob = null
            _providerClassificationProgress.value = null
        }
        publishStreamingFilterStates()
        ensureProviderClassificationDerivation(force = false)
    }

    fun refreshProviderClassification() {
        ensureStreamingSelectionLoaded()
        ensureProviderClassificationDerivation(force = true)
    }

    private fun ensureProviderClassificationDerivation(force: Boolean) {
        ThemeSettingsRepository.ensureLoaded()
        if (!force && !effectiveStreamingServicesEnabled()) return
        if (!TmdbMetadataService.streamingProviderFilterAvailable()) return
        val settings = TmdbSettingsRepository.snapshot()
        if (providerClassificationDerivationJob?.isActive == true && !force) return
        loadPersistedClassifications()
        val region = classificationRegion(settings.language)
        val intervalDays = when (settings.providerOfferAutoUpdate) {
            ProviderOfferAutoUpdate.MANUAL -> 0
            ProviderOfferAutoUpdate.DAILY -> 1
            ProviderOfferAutoUpdate.WEEKLY -> 7
        }
        val today = currentEpochDay()
        val dueTypes = TmdbCollectionMediaType.entries.filter { mediaType ->
            val existing = providerClassifications[mediaType]
            force || existing == null || !existing.completed ||
                providerClassificationDue(existing.lastEpochDay, today, intervalDays)
        }
        if (dueTypes.isEmpty()) return
        providerClassificationDerivationJob?.cancel()
        providerClassificationDerivationJob = scope.launch {
            for (mediaType in dueTypes) {
                val catalog = TmdbMetadataService.fetchWatchProviderCatalog(settings.language, mediaType.value)
                val classification = TmdbCollectionSourceResolver.deriveProviderOfferClassification(
                    mediaType = mediaType,
                    region = region,
                    providerIds = catalog.map { provider -> provider.id },
                    onProgress = { done, total ->
                        _providerClassificationProgress.value =
                            ProviderClassificationProgress(done = done, total = total, running = true)
                    },
                    onPartial = { partial ->
                        providerClassifications[mediaType] = partial
                        DiscoverSelectionStorage.saveProviderClassification(
                            mediaType.value,
                            encodeProviderClassification(partial),
                        )
                        publishStreamingFilterStates()
                    },
                )
                providerClassifications[mediaType] = classification
                DiscoverSelectionStorage.saveProviderClassification(
                    mediaType.value,
                    encodeProviderClassification(classification),
                )
                publishStreamingFilterStates()
            }
            _providerClassificationProgress.value = null
        }
    }

    private fun persistStreamingSelection() {
        if (selectedStreamingProviderIds.isEmpty()) {
            streamingSelectionsByFacet.remove(streamingOfferFilterState)
        } else {
            streamingSelectionsByFacet[streamingOfferFilterState] = selectedStreamingProviderIds
        }
        DiscoverSelectionStorage.saveStreamingSelectionsByFacet(
            encodeStreamingSelectionsByFacet(streamingSelectionsByFacet),
        )
        DiscoverSelectionStorage.saveStreamingProviderIds(
            selectedStreamingProviderIds.sorted().joinToString(","),
        )
    }

    private fun DiscoverUiState.withStreamingFilterState(): DiscoverUiState {
        ThemeSettingsRepository.ensureLoaded()
        val servicesEnabled = effectiveStreamingServicesEnabled()
        val servicesLayout = ThemeSettingsRepository.streamingServicesLayout.value
        val effectiveOffer = effectiveStreamingOfferFilter()
        val mediaType = resolveStreamingDiscoverMediaType(
            selectedType = selectedType,
            isServerCatalog = selectedCatalog?.server != null,
            providerIds = selectedStreamingProviderIds,
            offerFilter = effectiveOffer,
            streamingEngaged = streamingModeEngagedState,
            streamingEnabled = servicesEnabled,
        )
        val tmdbGenres = mediaType?.let { tmdbGenreOptionsCache[it] }.orEmpty()
        // Classification sets follow the selected tab's media type even when no streaming
        // filter is active yet, so the ALL facet can scope its rail by proven providers.
        val tabMediaType = mediaTypeForDiscoverType(selectedType)
        val classification = tabMediaType?.let { providerClassifications[it] }
        return copy(
            selectedStreamingProviders = selectedStreamingProviderIds,
            myStreamingProviders = myStreamingProviderIds,
            streamingProviderOptions = streamingProviderOptionsState,
            streamingProvidersAvailable = streamingProvidersAvailableState,
            streamingOfferFilter = effectiveOffer,
            classifiedSubscriptionProviders = classification?.subscriptionIds.orEmpty(),
            classifiedFreeProviders = classification?.freeIds.orEmpty(),
            classifiedRentBuyProviders = classification?.rentBuyIds.orEmpty(),
            streamingServicesEnabled = servicesEnabled,
            streamingServicesLayout = servicesLayout,
            typeStreamingProviderIds = when (tabMediaType) {
                TmdbCollectionMediaType.MOVIE -> movieProviderIdsState
                TmdbCollectionMediaType.TV -> tvProviderIdsState
                null -> emptySet()
            },
            tmdbGenreOptions = tmdbGenres,
            isTmdbDiscoverActive = mediaType != null,
            selectedGenre = if (
                mediaType != null &&
                tmdbGenres.isNotEmpty() &&
                selectedGenre != null &&
                selectedGenre !in tmdbGenres
            ) {
                null
            } else {
                selectedGenre
            },
        )
    }

    private fun publishStreamingFilterStates() {
        _streamingProviderClassifications.value = providerClassifications.toMap()
        _discoverUiState.value = _discoverUiState.value.withStreamingFilterState()
        ensureTmdbGenreOptionsLoaded()
        ensureProviderClassificationDerivation(force = false)
    }

    private fun ensureTmdbGenreOptionsLoaded() {
        val state = _discoverUiState.value
        if (!state.isTmdbDiscoverActive) return
        val mediaType = resolveStreamingDiscoverMediaType(
            selectedType = state.selectedType,
            isServerCatalog = state.selectedCatalog?.server != null,
            providerIds = state.selectedStreamingProviders,
            offerFilter = state.streamingOfferFilter,
            streamingEngaged = streamingModeEngagedState,
            streamingEnabled = state.streamingServicesEnabled,
        ) ?: return
        if (tmdbGenreOptionsCache.containsKey(mediaType) || !tmdbGenreOptionsLoadStarted.add(mediaType)) return
        scope.launch {
            tmdbGenreOptionsCache[mediaType] = TmdbCollectionSourceResolver.genres(mediaType).values.toList()
            val genreBefore = _discoverUiState.value.selectedGenre
            publishStreamingFilterStates()
            val after = _discoverUiState.value
            if (after.isTmdbDiscoverActive && after.selectedGenre != genreBefore) {
                loadDiscoverFeed(
                    reset = true,
                    forceRefresh = false,
                )
            }
        }
    }

    fun ensureStreamingProviderOptions() {
        ensureStreamingSelectionLoaded()
        streamingProvidersAvailableState = TmdbMetadataService.streamingProviderFilterAvailable()
        if (!streamingProvidersAvailableState || streamingProviderOptionsState.isNotEmpty() || streamingOptionsLoadStarted) {
            publishStreamingFilterStates()
            return
        }
        streamingOptionsLoadStarted = true
        scope.launch {
            val language = TmdbSettingsRepository.snapshot().language
            val movieCatalog = TmdbMetadataService.fetchWatchProviderCatalog(language, "movie")
            val tvCatalog = TmdbMetadataService.fetchWatchProviderCatalog(language, "tv")
            movieProviderIdsState = movieCatalog.map { provider -> provider.id }.toSet()
            tvProviderIdsState = tvCatalog.map { provider -> provider.id }.toSet()
            streamingProviderOptionsState = mergeProviderCatalogs(movieCatalog, tvCatalog)
            _streamingProviderOptionsState.value = streamingProviderOptionsState
            publishStreamingFilterStates()
        }
    }

    fun toggleStreamingProvider(providerId: Int) {
        ensureStreamingSelectionLoaded()
        selectedStreamingProviderIds = if (providerId in selectedStreamingProviderIds) {
            selectedStreamingProviderIds - providerId
        } else {
            selectedStreamingProviderIds + providerId
        }
        persistStreamingSelection()
        engageStreamingMode()
        bumpStreamingSync()
        onStreamingSelectionChanged()
    }

    fun clearStreamingProviders() {
        ensureStreamingSelectionLoaded()
        if (selectedStreamingProviderIds.isEmpty()) return
        selectedStreamingProviderIds = emptySet()
        persistStreamingSelection()
        bumpStreamingSync()
        onStreamingSelectionChanged()
    }

    fun setStreamingOfferFilter(offerFilter: StreamingOfferFilter) {
        ensureStreamingSelectionLoaded()
        if (streamingOfferFilterState == offerFilter) return
        // Remember the outgoing facet's selection and restore the incoming facet's own.
        if (selectedStreamingProviderIds.isEmpty()) {
            streamingSelectionsByFacet.remove(streamingOfferFilterState)
        } else {
            streamingSelectionsByFacet[streamingOfferFilterState] = selectedStreamingProviderIds
        }
        streamingOfferFilterState = offerFilter
        DiscoverSelectionStorage.saveStreamingOfferFilter(offerFilter.name)
        selectedStreamingProviderIds = streamingSelectionsByFacet[offerFilter].orEmpty()
        persistStreamingSelection()
        engageStreamingMode()
        bumpStreamingSync()
        onStreamingSelectionChanged()
    }

    fun onStreamingSettingsReplaced() {
        streamingProviderSelectionLoaded = false
        streamingModeEngagedState = false
        streamingSelectionsByFacet.clear()
        ensureStreamingSelectionLoaded()
        publishStreamingFilterStates()
        val state = _discoverUiState.value
        if (state.selectedCatalog != null || state.isTmdbDiscoverActive) {
            loadDiscoverFeed(
                reset = true,
                forceRefresh = false,
            )
        }
    }

    fun toggleMyStreamingService(providerId: Int) {
        ensureStreamingSelectionLoaded()
        val wasMyServicesFacet = streamingOfferFilterState == StreamingOfferFilter.MY_SERVICES
        myStreamingProviderIds = if (providerId in myStreamingProviderIds) {
            myStreamingProviderIds - providerId
        } else {
            myStreamingProviderIds + providerId
        }
        DiscoverSelectionStorage.saveMyStreamingProviderIds(
            myStreamingProviderIds.sorted().joinToString(","),
        )
        _myStreamingServicesState.value = myStreamingProviderIds
        if (myStreamingProviderIds.isEmpty() && streamingOfferFilterState == StreamingOfferFilter.MY_SERVICES) {
            streamingOfferFilterState = StreamingOfferFilter.ALL
            DiscoverSelectionStorage.saveStreamingOfferFilter(StreamingOfferFilter.ALL.name)
        }
        bumpStreamingSync()
        publishStreamingFilterStates()
        if (wasMyServicesFacet) {
            scheduleStreamingReload()
        }
    }

    private fun onStreamingSelectionChanged() {
        publishStreamingFilterStates()
        scheduleStreamingReload()
    }

    /**
     * Debounced feed reload for streaming toggles: rapid taps coalesce into one request
     * instead of stacking blocking TMDB calls behind each other.
     */
    private fun scheduleStreamingReload() {
        streamingReloadJob?.cancel()
        streamingReloadJob = scope.launch {
            delay(STREAMING_RELOAD_DEBOUNCE_MS)
            val state = _discoverUiState.value
            if (state.selectedCatalog != null || state.isTmdbDiscoverActive) {
                loadDiscoverFeed(
                    reset = true,
                    forceRefresh = false,
                )
            }
        }
    }

    fun search(
        query: String,
        addons: List<ManagedAddon>,
        forceRefresh: Boolean = false,
    ) {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isBlank()) {
            clear()
            return
        }

        val enabledAddons = addons.enabledAddons()
        val hasPendingAddonManifests = enabledAddons.hasPendingEnabledManifests()
        val addonManifestErrorMessage = enabledAddons.firstEnabledManifestError()
        val activeAddons = enabledAddons.filter { it.manifest != null }
        val serverSearches = ServerCatalog.searchTargets()
        if (activeAddons.isEmpty() && serverSearches.isEmpty()) {
            activeJob?.cancel()
            lastRequestKey = null
            _uiState.value = SearchUiState(
                isLoading = hasPendingAddonManifests,
                emptyStateReason = when {
                    hasPendingAddonManifests -> null
                    addonManifestErrorMessage != null -> SearchEmptyStateReason.RequestFailed
                    else -> SearchEmptyStateReason.NoActiveAddons
                },
                errorMessage = addonManifestErrorMessage,
            )
            return
        }

        val requests = buildSearchRequests(
            addons = activeAddons,
            query = normalizedQuery,
        )
        if (requests.isEmpty() && serverSearches.isEmpty()) {
            activeJob?.cancel()
            lastRequestKey = null
            _uiState.value = SearchUiState(
                isLoading = hasPendingAddonManifests,
                emptyStateReason = if (hasPendingAddonManifests) null else SearchEmptyStateReason.NoSearchCatalogs,
            )
            return
        }

        val requestKey = buildString {
            append(normalizedQuery.lowercase())
            append('|')
            append(HomeCatalogSettingsRepository.snapshot().hideUnreleasedContent)
            append('|')
            append(hasPendingAddonManifests)
            append('|')
            append(
                requests.joinToString(separator = "|") { request ->
                    "${request.addon.manifestUrl}:${request.type}:${request.catalogId}"
                },
            )
            serverSearches.forEach { ref ->
                append("|server:${ref.connection.id}:${ref.kind.contentType}:")
                append(ref.connection.selectedLibraries(ref.kind).joinToString(",") { it.id })
            }
        }
        val loaders: List<suspend () -> HomeCatalogSection> =
            requests.map { request -> suspend { request.toSection(forceRefresh = forceRefresh) } } +
                serverSearches.map { ref ->
                    suspend {
                        ServerCatalog.searchSection(ref, normalizedQuery).also { section ->
                            require(section.items.isNotEmpty()) {
                                getString(Res.string.search_error_no_results_for_catalog, section.title)
                            }
                        }
                    }
                }
        if (canReuseRequestState(forceRefresh, requestKey, lastRequestKey)) return
        lastRequestKey = requestKey

        activeJob?.cancel()
        _uiState.value = SearchUiState(isLoading = true)

        activeJob = scope.launch {
            val resultChannel = Channel<IndexedSearchResult>(Channel.UNLIMITED)
            val jobs = loaders.mapIndexed { index, load ->
                launch {
                    runCatching { load() }
                        .fold(
                            onSuccess = { section ->
                                resultChannel.trySend(
                                    IndexedSearchResult(
                                        index = index,
                                        section = section,
                                    ),
                                )
                            },
                            onFailure = { error ->
                                if (error is CancellationException) throw error
                                resultChannel.trySend(
                                    IndexedSearchResult(
                                        index = index,
                                        error = error,
                                    ),
                                )
                            },
                        )
                }
            }
            val closeChannelJob = launch {
                jobs.joinAll()
                resultChannel.close()
            }
            val results = arrayOfNulls<IndexedSearchResult>(loaders.size)

            try {
                for (result in resultChannel) {
                    results[result.index] = result
                    val sections = results.orderedSections()
                    if (sections.isNotEmpty()) {
                        _uiState.value = SearchUiState(
                            isLoading = true,
                            sections = sections,
                        )
                    }
                }
            } finally {
                closeChannelJob.cancel()
                resultChannel.close()
            }

            val completedResults = results.filterNotNull()
            val sections = results.orderedSections()
            val firstFailure = completedResults.firstNotNullOfOrNull { result -> result.error?.let { it.serverMessage() ?: it.message } }
            val allFailed = completedResults.isNotEmpty() && completedResults.all { it.error != null }

            _uiState.value = SearchUiState(
                isLoading = sections.isEmpty() && hasPendingAddonManifests,
                sections = sections,
                emptyStateReason = when {
                    sections.isNotEmpty() -> null
                    hasPendingAddonManifests -> null
                    allFailed -> SearchEmptyStateReason.RequestFailed
                    else -> SearchEmptyStateReason.NoResults
                },
                errorMessage = if (allFailed) firstFailure else null,
            )
        }
    }

    fun clear() {
        activeJob?.cancel()
        lastRequestKey = null
        _uiState.value = SearchUiState()
    }

    fun reset() {
        activeJob?.cancel()
        activeDiscoverJob?.cancel()
        lastRequestKey = null
        discoverSources = emptyList()
        lastDiscoverRequestKey = null
        streamingProviderSelectionLoaded = false
        selectedStreamingProviderIds = emptySet()
        streamingOfferFilterState = StreamingOfferFilter.ALL
        streamingModeEngagedState = false
        streamingSelectionsByFacet.clear()
        myStreamingProviderIds = emptySet()
        _myStreamingServicesState.value = emptySet()
        streamingReloadJob?.cancel()
        streamingReloadJob = null
        providerClassificationDerivationJob?.cancel()
        providerClassificationDerivationJob = null
        _providerClassificationProgress.value = null
        providerClassifications.clear()
        _streamingProviderClassifications.value = emptyMap()
        _uiState.value = SearchUiState()
        _discoverUiState.value = DiscoverUiState().withStreamingFilterState()
    }

    fun refreshDiscover(
        addons: List<ManagedAddon>,
        forceRefresh: Boolean = false,
    ) {
        ensureStreamingSelectionLoaded()
        ensureStreamingProviderOptions()
        val enabledAddons = addons.enabledAddons()
        val hasPendingAddonManifests = enabledAddons.hasPendingEnabledManifests()
        val addonManifestErrorMessage = enabledAddons.firstEnabledManifestError()
        val activeAddons = enabledAddons.filter { it.manifest != null }
        val serverLibraries = ServerCatalog.titleLibraries()
        if (activeAddons.isEmpty() && serverLibraries.isEmpty()) {
            activeDiscoverJob?.cancel()
            discoverSources = emptyList()
            lastDiscoverRequestKey = null
            log.d { "Discover refresh aborted: no active addons" }
            _discoverUiState.value = DiscoverUiState(
                isLoading = hasPendingAddonManifests,
                emptyStateReason = when {
                    hasPendingAddonManifests -> null
                    addonManifestErrorMessage != null -> DiscoverEmptyStateReason.RequestFailed
                    else -> DiscoverEmptyStateReason.NoActiveAddons
                },
                errorMessage = addonManifestErrorMessage,
            ).withStreamingFilterState()
            return
        }

        val sources = buildDiscoverSources(activeAddons) + serverLibraries.filter { it.library.kind != ServerMediaKind.MIXED }.map { ref ->
            DiscoverCatalogOption(
                key = ref.target.let { "server:${it.connectionId}:${it.libraryId}" },
                addonName = ServerRepository.sourceLabel(ref.connection),
                manifestUrl = "",
                type = ref.library.kind.contentType,
                catalogId = ref.library.id,
                catalogName = ref.title,
                supportsPagination = true,
                server = ref.target,
            )
        }
        val current = _discoverUiState.value
        val hideUnreleasedContent = HomeCatalogSettingsRepository.snapshot().hideUnreleasedContent
        val requestKey = DiscoverRequestKey(
            sources = sources,
            hideUnreleasedContent = hideUnreleasedContent,
            hasPendingAddonManifests = hasPendingAddonManifests,
            selectedStreamingProviders = selectedStreamingProviderIds,
            streamingOfferFilter = streamingOfferFilterState,
        )
        if (canReuseRequestState(forceRefresh, requestKey, lastDiscoverRequestKey)) {
            log.d {
                "Reusing discover state type=${current.selectedType} catalog=${current.selectedCatalogKey} " +
                    "genre=${current.selectedGenre ?: "<all>"} items=${current.items.size} nextSkip=${current.nextSkip}"
            }
            return
        }

        // A pending-manifests flip alone must not restart an in-flight feed load: the
        // running request's result remains valid for the same sources/filters.
        val previousKey = lastDiscoverRequestKey
        if (
            previousKey != null &&
            activeDiscoverJob?.isActive == true &&
            previousKey.sources == sources &&
            previousKey.hideUnreleasedContent == hideUnreleasedContent &&
            previousKey.selectedStreamingProviders == selectedStreamingProviderIds &&
            previousKey.streamingOfferFilter == streamingOfferFilterState
        ) {
            lastDiscoverRequestKey = requestKey
            return
        }

        discoverSources = sources
        lastDiscoverRequestKey = requestKey
        if (sources.isEmpty()) {
            activeDiscoverJob?.cancel()
            log.d { "Discover refresh found no compatible discover catalogs" }
            _discoverUiState.value = DiscoverUiState(
                isLoading = hasPendingAddonManifests,
                emptyStateReason = if (hasPendingAddonManifests) null else DiscoverEmptyStateReason.NoDiscoverCatalogs,
            ).withStreamingFilterState()
            return
        }

        val preferredCatalogKey = DiscoverSelectionStorage.loadCatalogKey()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val selectedCatalog = requireNotNull(
            resolveDiscoverCatalog(
                sources = sources,
                preferredCatalogKey = preferredCatalogKey,
                currentCatalogKey = current.selectedCatalogKey,
            ),
        )
        val typeOptions = sources.map { it.type }.distinct()
        val selectedType = selectedCatalog.type
        val catalogOptions = sources.filter { it.type == selectedType }
        val selectedGenre = selectedCatalog.resolveGenreSelection(current.selectedGenre)

        _discoverUiState.value = DiscoverUiState(
            typeOptions = typeOptions,
            selectedType = selectedType,
            catalogOptions = catalogOptions,
            selectedCatalogKey = selectedCatalog.key,
            selectedGenre = selectedGenre,
            items = emptyList(),
            isLoading = false,
            nextSkip = null,
            emptyStateReason = null,
            errorMessage = null,
        ).withStreamingFilterState()

        log.d {
            "Discover refresh prepared type=$selectedType catalog=${selectedCatalog.key} " +
                "genre=${selectedGenre ?: "<all>"} sources=${sources.size}"
        }

        loadDiscoverFeed(
            reset = true,
            forceRefresh = forceRefresh,
        )
    }

    fun selectDiscoverType(type: String) {
        val current = _discoverUiState.value
        if (current.selectedType == type) return

        val catalogOptions = discoverSources.filter { it.type == type }
        val selectedCatalog = catalogOptions.firstOrNull() ?: run {
            _discoverUiState.value = current.copy(
                selectedType = type,
                catalogOptions = emptyList(),
                selectedCatalogKey = null,
                selectedGenre = null,
                items = emptyList(),
                isLoading = false,
                nextSkip = null,
                emptyStateReason = DiscoverEmptyStateReason.NoDiscoverCatalogs,
                errorMessage = null,
            )
            publishStreamingFilterStates()
            if (_discoverUiState.value.isTmdbDiscoverActive) {
                loadDiscoverFeed(
                    reset = true,
                    forceRefresh = false,
                )
            }
            return
        }

        _discoverUiState.value = current.copy(
            selectedType = type,
            catalogOptions = catalogOptions,
            selectedCatalogKey = selectedCatalog.key,
            selectedGenre = selectedCatalog.resolveGenreSelection(null),
            items = emptyList(),
            isLoading = false,
            nextSkip = null,
            emptyStateReason = null,
            errorMessage = null,
        )
        publishStreamingFilterStates()
        DiscoverSelectionStorage.saveCatalogKey(selectedCatalog.key)
        loadDiscoverFeed(
            reset = true,
            forceRefresh = false,
        )
    }

    fun selectDiscoverCatalog(catalogKey: String) {
        val current = _discoverUiState.value
        if (catalogKey == STREAMING_CATALOG_KEY) {
            val wasActive = streamingDiscoverMediaType(current) != null
            engageStreamingMode()
            publishStreamingFilterStates()
            if (!wasActive) {
                loadDiscoverFeed(
                    reset = true,
                    forceRefresh = false,
                )
            }
            return
        }
        val selectedCatalog = current.catalogOptions.firstOrNull { it.key == catalogKey } ?: return

        // Picking an addon catalog switches back to the addon feed: drop the streaming
        // filter that was driving the TMDB-native discover feed. This also applies when
        // re-picking the already selected catalog while the TMDB feed is showing.
        val tmdbActive = streamingDiscoverMediaType(current) != null
        if (current.selectedCatalogKey == catalogKey && !tmdbActive) return
        if (tmdbActive) {
            selectedStreamingProviderIds = emptySet()
            streamingOfferFilterState = StreamingOfferFilter.ALL
            streamingSelectionsByFacet.clear()
            persistStreamingSelection()
            DiscoverSelectionStorage.saveStreamingOfferFilter(StreamingOfferFilter.ALL.name)
            clearStreamingMode()
            bumpStreamingSync()
        }
        _discoverUiState.value = current.copy(
            selectedCatalogKey = selectedCatalog.key,
            selectedGenre = selectedCatalog.resolveGenreSelection(null),
            items = emptyList(),
            isLoading = false,
            nextSkip = null,
            emptyStateReason = null,
            errorMessage = null,
        )
        publishStreamingFilterStates()
        DiscoverSelectionStorage.saveCatalogKey(selectedCatalog.key)
        loadDiscoverFeed(
            reset = true,
            forceRefresh = false,
        )
    }

    fun selectDiscoverGenre(genre: String?) {
        val current = _discoverUiState.value
        val selectedCatalog = current.selectedCatalog
        if (selectedCatalog == null && !current.isTmdbDiscoverActive) return
        val normalizedGenre = if (current.isTmdbDiscoverActive) {
            genre?.takeIf { it in current.tmdbGenreOptions }
        } else {
            selectedCatalog?.resolveGenreSelection(genre)
        }
        if (current.selectedGenre == normalizedGenre) return

        _discoverUiState.value = current.copy(
            selectedGenre = normalizedGenre,
            items = emptyList(),
            isLoading = false,
            nextSkip = null,
            emptyStateReason = null,
            errorMessage = null,
        )
        loadDiscoverFeed(
            reset = true,
            forceRefresh = false,
        )
    }

    fun loadMoreDiscover() {
        val current = _discoverUiState.value
        if (current.isLoading || current.nextSkip == null) return
        loadDiscoverFeed(
            reset = false,
            forceRefresh = false,
        )
    }

    private fun buildSearchRequests(
        addons: List<ManagedAddon>,
        query: String,
    ): List<SearchCatalogRequest> =
        addons.mapNotNull { addon ->
            val manifest = addon.manifest ?: return@mapNotNull null
            addon to manifest
        }.flatMap { (addon, manifest) ->
            manifest.catalogs
                .filter { catalog -> catalog.supportsSearch() }
                .map { catalog ->
                    SearchCatalogRequest(
                        addon = addon,
                        catalogId = catalog.id,
                        catalogName = catalog.name,
                        type = catalog.type,
                        query = query,
                        supportsPagination = catalog.supportsPagination(),
                    )
                }
        }

    private fun buildDiscoverSources(addons: List<ManagedAddon>): List<DiscoverCatalogOption> =
        addons.mapNotNull { addon ->
            val manifest = addon.manifest ?: return@mapNotNull null
            addon to manifest
        }.flatMap { (addon, manifest) ->
            manifest.catalogs
                .filter { catalog -> catalog.supportsDiscover() }
                .map { catalog ->
                    val genreExtra = catalog.genreExtra()
                    DiscoverCatalogOption(
                        key = "${manifest.id}:${catalog.type}:${catalog.id}",
                        addonName = addon.displayTitle,
                        manifestUrl = addon.manifestUrl,
                        type = catalog.type,
                        catalogId = catalog.id,
                        catalogName = catalog.name,
                        genreOptions = genreExtra?.options.orEmpty(),
                        genreRequired = genreExtra?.isRequired == true,
                        supportsPagination = catalog.supportsPagination(),
                    )
                }
        }

    private suspend fun SearchCatalogRequest.toSection(forceRefresh: Boolean): HomeCatalogSection {
        val manifest = requireNotNull(addon.manifest)
        val page = fetchCatalogPage(
            manifestUrl = manifest.transportUrl,
            type = type,
            catalogId = catalogId,
            search = query,
            forceRefresh = forceRefresh,
        ).withUnreleasedFilter()
        val posterPattern = com.nuvio.app.core.poster.CustomPosterUrlRepository.let {
            it.ensureLoaded()
            it.patternForScreen(com.nuvio.app.core.poster.CustomPosterScreen.SEARCH)
        }
        val items = page.items.withCustomPosterUrls(posterPattern)
        require(items.isNotEmpty()) {
            getString(Res.string.search_error_no_results_for_catalog, catalogName)
        }

        return HomeCatalogSection(
            key = "${manifest.id}:search:$type:$catalogId:${query.lowercase()}",
            title = getString(Res.string.discover_catalog_context, catalogName, type.displayLabel()),
            subtitle = addon.displayTitle,
            addonName = addon.displayTitle,
            target = CatalogTarget.Addon(
                manifestUrl = manifest.transportUrl,
                contentType = type,
                catalogId = catalogId,
                supportsPagination = supportsPagination,
            ),
            items = items,
            availableItemCount = page.rawItemCount,
            hasMore = supportsPagination && page.nextSkip != null,
        )
    }

    private fun streamingDiscoverMediaType(state: DiscoverUiState): TmdbCollectionMediaType? {
        ThemeSettingsRepository.ensureLoaded()
        return resolveStreamingDiscoverMediaType(
            selectedType = state.selectedType,
            isServerCatalog = state.selectedCatalog?.server != null,
            providerIds = state.selectedStreamingProviders,
            offerFilter = state.streamingOfferFilter,
            streamingEngaged = streamingModeEngagedState,
            streamingEnabled = effectiveStreamingServicesEnabled(),
        )
    }

    private fun loadDiscoverFeed(
        reset: Boolean,
        forceRefresh: Boolean,
    ) {
        activeDiscoverJob?.cancel()
        val sequence = ++discoverRequestSequence
        val current = _discoverUiState.value
        val selectedCatalog = current.selectedCatalog
        val requestedSkip = if (reset) 0 else current.nextSkip ?: return
        // With streaming filtering active, Discover switches to TMDB-native discover
        // (server-side provider filtering) instead of the addon catalog. Server catalogs
        // and non movie/series tabs keep the addon/server feed.
        val streamingMediaType = streamingDiscoverMediaType(current)
        if (selectedCatalog == null && streamingMediaType == null) return
        val effectiveStreamingProviderIds = effectiveStreamingProviderIds(
            offerFilter = current.streamingOfferFilter,
            selectedProviders = current.selectedStreamingProviders,
            myServices = current.myStreamingProviders,
        )
        val requestUrl = when {
            streamingMediaType != null -> "tmdb-discover:${streamingMediaType.value}:" +
                "providers=${effectiveStreamingProviderIds.sorted().joinToString("|")}:" +
                "offer=${current.streamingOfferFilter.name}:" +
                "page=${requestedSkip.coerceAtLeast(1)}"
            selectedCatalog?.server != null -> selectedCatalog.key
            else -> {
                val catalog = checkNotNull(selectedCatalog)
                buildCatalogUrl(
                    manifestUrl = catalog.manifestUrl,
                    type = catalog.type,
                    catalogId = catalog.catalogId,
                    genre = current.selectedGenre,
                    search = null,
                    skip = requestedSkip.takeIf { it > 0 },
                )
            }
        }

        log.d {
            "Discover request reset=$reset addon=${selectedCatalog?.addonName ?: "tmdb"} type=${selectedCatalog?.type ?: streamingMediaType?.value} " +
                "catalogId=${selectedCatalog?.catalogId.orEmpty()} catalogKey=${selectedCatalog?.key ?: "tmdb-discover"} " +
                "genre=${current.selectedGenre ?: "<all>"} skip=$requestedSkip url=$requestUrl"
        }

        _discoverUiState.value = current.copy(
            isLoading = true,
            items = if (reset) emptyList() else current.items,
            nextSkip = if (reset) null else current.nextSkip,
            consecutiveDuplicatePages = if (reset) 0 else current.consecutiveDuplicatePages,
            emptyStateReason = null,
            errorMessage = null,
        )

        activeDiscoverJob = scope.launch {
            runCatching {
                val server = selectedCatalog?.server
                if (streamingMediaType != null) {
                    withTimeoutOrNull(TMDB_DISCOVER_TIMEOUT_MS) {
                        TmdbCollectionSourceResolver.resolveStreamingDiscover(
                            mediaType = streamingMediaType,
                            providerIds = effectiveStreamingProviderIds,
                            offerFilter = current.streamingOfferFilter,
                            genreName = current.selectedGenre,
                            page = requestedSkip.coerceAtLeast(1),
                        )
                    } ?: error("TMDB streaming discover timed out")
                } else if (server != null) {
                    ServerCatalog.page(server, skip = requestedSkip)
                } else {
                    val catalog = checkNotNull(selectedCatalog)
                    fetchCatalogPage(
                        manifestUrl = catalog.manifestUrl,
                        type = catalog.type,
                        catalogId = catalog.catalogId,
                        genre = current.selectedGenre,
                        skip = requestedSkip.takeIf { it > 0 },
                        forceRefresh = forceRefresh,
                    )
                }.withUnreleasedFilter()
            }.fold(
                onSuccess = { page ->
                    val latest = _discoverUiState.value
                    if (sequence != discoverRequestSequence ||
                        latest.selectedCatalogKey != selectedCatalog?.key ||
                        latest.selectedGenre != current.selectedGenre ||
                        latest.selectedStreamingProviders != current.selectedStreamingProviders ||
                        latest.myStreamingProviders != current.myStreamingProviders ||
                        latest.streamingOfferFilter != current.streamingOfferFilter
                    ) {
                        return@fold
                    }
                    val mergedItems = if (reset) {
                        page.items
                    } else {
                        mergeCatalogItems(latest.items, page.items)
                    }.let { items ->
                        val pattern = com.nuvio.app.core.poster.CustomPosterUrlRepository.let { repo ->
                            repo.ensureLoaded()
                            repo.patternForScreen(com.nuvio.app.core.poster.CustomPosterScreen.SEARCH)
                        }
                        items.withCustomPosterUrls(pattern)
                    }
                    val supportsPagination = streamingMediaType != null ||
                        selectedCatalog?.supportsPagination == true ||
                        page.rawItemCount >= CATALOG_PAGE_SIZE
                    val loadedNewItems = reset || mergedItems.size > latest.items.size
                    val paginationState = nextCatalogPaginationState(
                        supportsPagination = supportsPagination,
                        requestedSkip = requestedSkip,
                        page = page,
                        loadedNewItems = loadedNewItems,
                        consecutiveDuplicatePages = if (reset) 0 else latest.consecutiveDuplicatePages,
                    )
                    log.d {
                        "Discover response catalogKey=${selectedCatalog?.key ?: "tmdb-discover"} returned=${page.items.size} " +
                            "merged=${mergedItems.size} rawItemCount=${page.rawItemCount} nextSkip=${page.nextSkip} " +
                            "sample=${page.items.previewNames()}"
                    }
                    _discoverUiState.value = latest.copy(
                        items = mergedItems,
                        isLoading = false,
                        nextSkip = if (reset && mergedItems.isEmpty()) null else paginationState.nextSkip,
                        consecutiveDuplicatePages = paginationState.consecutiveDuplicatePages,
                        emptyStateReason = if (mergedItems.isEmpty()) {
                            if (streamingMediaType != null) {
                                DiscoverEmptyStateReason.StreamingFilterNoResults
                            } else {
                                DiscoverEmptyStateReason.NoResults
                            }
                        } else {
                            null
                        },
                        errorMessage = null,
                    )
                },
                onFailure = { error ->
                    if (error is CancellationException) {
                        log.d {
                            "Discover request cancelled catalogKey=${selectedCatalog?.key ?: "tmdb-discover"} addon=${selectedCatalog?.addonName ?: "tmdb"} " +
                                "type=${selectedCatalog?.type ?: streamingMediaType?.value} catalogId=${selectedCatalog?.catalogId.orEmpty()} " +
                                "genre=${current.selectedGenre ?: "<all>"} skip=$requestedSkip"
                        }
                        if (sequence == discoverRequestSequence) {
                            // No replacement request owns the state: settle the spinner
                            // instead of leaving the grid loading forever.
                            _discoverUiState.value = _discoverUiState.value.copy(isLoading = false)
                        }
                        return@fold
                    }

                    val latest = _discoverUiState.value
                    if (sequence != discoverRequestSequence ||
                        latest.selectedCatalogKey != selectedCatalog?.key ||
                        latest.selectedGenre != current.selectedGenre ||
                        latest.selectedStreamingProviders != current.selectedStreamingProviders ||
                        latest.myStreamingProviders != current.myStreamingProviders ||
                        latest.streamingOfferFilter != current.streamingOfferFilter
                    ) {
                        return@fold
                    }
                    log.e(error) {
                        "Discover request failed catalogKey=${selectedCatalog?.key ?: "tmdb-discover"} addon=${selectedCatalog?.addonName ?: "tmdb"} " +
                            "type=${selectedCatalog?.type ?: streamingMediaType?.value} catalogId=${selectedCatalog?.catalogId.orEmpty()} " +
                            "genre=${current.selectedGenre ?: "<all>"} skip=$requestedSkip url=$requestUrl"
                    }
                    _discoverUiState.value = latest.copy(
                        items = if (reset) emptyList() else latest.items,
                        isLoading = false,
                        nextSkip = null,
                        emptyStateReason = DiscoverEmptyStateReason.RequestFailed,
                        errorMessage = error.message ?: getString(Res.string.discover_empty_load_failed_message),
                    )
                },
            )
        }
    }
}

private data class IndexedSearchResult(
    val index: Int,
    val section: HomeCatalogSection? = null,
    val error: Throwable? = null,
)

private fun Array<IndexedSearchResult?>.orderedSections(): List<HomeCatalogSection> =
    mapNotNull { result -> result?.section }

private fun CatalogPage.withUnreleasedFilter(): CatalogPage {
    if (!HomeCatalogSettingsRepository.snapshot().hideUnreleasedContent) return this
    val filteredItems = items.filterReleasedItems(CurrentDateProvider.todayIsoDate())
    return if (filteredItems.size == items.size) this else copy(items = filteredItems)
}

private data class SearchCatalogRequest(
    val addon: ManagedAddon,
    val catalogId: String,
    val catalogName: String,
    val type: String,
    val query: String,
    val supportsPagination: Boolean,
)

private fun AddonCatalog.supportsSearch(): Boolean =
    extra.any { property -> property.name == "search" } &&
        extra.none { property -> property.isRequired && property.name != "search" }

private fun AddonCatalog.supportsDiscover(): Boolean {
    if (extra.any { property -> property.name == "search" && property.isRequired }) {
        return false
    }

    return extra.none { property ->
        when (property.name) {
            "genre" -> property.isRequired && property.options.isEmpty()
            "skip" -> false
            "search" -> false
            else -> property.isRequired
        }
    }
}

private fun AddonCatalog.genreExtra(): AddonExtraProperty? =
    extra.firstOrNull { property -> property.name == "genre" }

private fun DiscoverCatalogOption.resolveGenreSelection(requestedGenre: String?): String? =
    when {
        genreOptions.isEmpty() -> null
        requestedGenre != null && genreOptions.contains(requestedGenre) -> requestedGenre
        genreRequired -> genreOptions.firstOrNull()
        else -> null
    }

private fun List<MetaPreview>.previewNames(limit: Int = 5): String {
    if (isEmpty()) return "[]"
    return take(limit).joinToString(prefix = "[", postfix = if (size > limit) ", ...]" else "]") { item ->
        item.name
    }
}

private fun String.displayLabel(): String =
    localizedMediaTypeLabel(this)

private fun String.typeSortKey(): String =
    when (lowercase()) {
        "movie" -> "0_movie"
        "series" -> "1_series"
        "anime" -> "2_anime"
        else -> "9_$this"
    }
