package com.nuvio.app.features.library

import com.nuvio.app.features.collection.StreamingOfferFilter
import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.details.WatchProviderAccessType
import com.nuvio.app.features.search.effectiveStreamingProviderIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class LibraryLayoutMode {
    HORIZONTAL,
    VERTICAL,
}

enum class LibrarySortOption {
    DEFAULT,
    ADDED_DESC,
    ADDED_ASC,
    RELEASED_DESC,
    RELEASED_ASC,
    TITLE_ASC,
    TITLE_DESC,
}

enum class LibraryWatchedFilter {
    ALL,
    WATCHED,
    UNWATCHED,
}

data class LibraryDisplaySettingsUiState(
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.HORIZONTAL,
    val sortOption: LibrarySortOption = LibrarySortOption.DEFAULT,
    val selectedSectionKey: String? = null,
    val selectedType: String? = null,
)

object LibraryDisplaySettingsRepository {
    private val _uiState = MutableStateFlow(LibraryDisplaySettingsUiState())
    val uiState: StateFlow<LibraryDisplaySettingsUiState> = _uiState.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded() {
        if (hasLoaded) return
        loadFromDisk()
    }

    fun onProfileChanged() {
        loadFromDisk()
    }

    fun clearLocalState() {
        hasLoaded = false
        _uiState.value = LibraryDisplaySettingsUiState()
    }

    fun setLayoutMode(layoutMode: LibraryLayoutMode) {
        ensureLoaded()
        if (_uiState.value.layoutMode == layoutMode) return
        _uiState.value = _uiState.value.copy(layoutMode = layoutMode)
        persist()
    }

    fun setSortOption(sortOption: LibrarySortOption) {
        ensureLoaded()
        if (_uiState.value.sortOption == sortOption) return
        _uiState.value = _uiState.value.copy(sortOption = sortOption)
        persist()
    }

    fun setSelectedSection(sectionKey: String) {
        ensureLoaded()
        val current = _uiState.value
        if (current.selectedSectionKey == sectionKey && current.selectedType == null) return
        _uiState.value = current.copy(selectedSectionKey = sectionKey, selectedType = null)
        persist()
    }

    fun setSelectedType(type: String?) {
        ensureLoaded()
        if (_uiState.value.selectedType == type) return
        _uiState.value = _uiState.value.copy(selectedType = type)
        persist()
    }

    private fun loadFromDisk() {
        hasLoaded = true
        _uiState.value = decodeLibraryDisplaySettings(LibraryDisplaySettingsStorage.loadPayload())
    }

    private fun persist() {
        LibraryDisplaySettingsStorage.savePayload(encodeLibraryDisplaySettings(_uiState.value))
    }
}

internal data class LibraryVerticalEntry(
    val item: LibraryItem,
    val section: LibrarySection,
)

internal data class LibraryFilterOption(
    val key: String,
    val count: Int,
)

internal data class LibraryVerticalProjection(
    val availableSections: List<LibrarySection>,
    val selectedSectionKey: String?,
    val availableTypes: List<String>,
    val selectedType: String?,
    val entries: List<LibraryVerticalEntry>,
    val typeCounts: Map<String, Int> = emptyMap(),
    val allTypesCount: Int = 0,
    val availableGenres: List<LibraryFilterOption> = emptyList(),
    val selectedGenre: String? = null,
    val availableYears: List<LibraryFilterOption> = emptyList(),
    val selectedYear: String? = null,
)

private val ReleaseSortOptions = setOf(LibrarySortOption.RELEASED_DESC, LibrarySortOption.RELEASED_ASC)

internal fun availableLibrarySortOptions(sourceMode: LibrarySourceMode): List<LibrarySortOption> =
    when {
        sourceMode == LibrarySourceMode.MDBLIST -> LibrarySortOption.entries
        sourceMode.isRemoteTrackingSource -> LibrarySortOption.entries.filterNot { it in ReleaseSortOptions }
        else -> LibrarySortOption.entries.filterNot { it == LibrarySortOption.DEFAULT || it in ReleaseSortOptions }
    }

// The sort option is shared by all sources, so one a source does not offer falls back to its default.
internal fun effectiveLibrarySortOption(
    selected: LibrarySortOption,
    sourceMode: LibrarySourceMode,
): LibrarySortOption =
    when {
        selected in availableLibrarySortOptions(sourceMode) -> selected
        sourceMode.isRemoteTrackingSource -> LibrarySortOption.DEFAULT
        else -> LibrarySortOption.ADDED_DESC
    }

internal fun sortLibraryItems(
    items: List<LibraryItem>,
    selected: LibrarySortOption,
    sourceMode: LibrarySourceMode,
    listKey: String? = null,
    providerOrder: Map<String, Int>? = null,
): List<LibraryItem> =
    when (effectiveLibrarySortOption(selected, sourceMode)) {
        LibrarySortOption.DEFAULT -> items.sortedWith(
            compareBy<LibraryItem> { it.listRanks[listKey] ?: it.traktRank ?: Int.MAX_VALUE }
                .thenByDescending { it.savedAtEpochMs }
                .thenBy { libraryTitleTieBreakKey(it) }
                .thenBy { it.id },
        )
        LibrarySortOption.ADDED_DESC -> items.sortedWith(
            providerOrder?.let(::libraryProviderOrderComparator) ?: compareByDescending<LibraryItem> { it.savedAtEpochMs }
                .thenBy { libraryTitleTieBreakKey(it) }
                .thenBy { it.id },
        )
        LibrarySortOption.ADDED_ASC -> items.sortedWith(
            providerOrder?.let(::libraryProviderOrderComparator) ?: compareBy<LibraryItem> { it.savedAtEpochMs }
                .thenBy { libraryTitleTieBreakKey(it) }
                .thenBy { it.id },
        )
        LibrarySortOption.RELEASED_DESC -> items.sortedWith(
            providerOrder?.let(::libraryProviderOrderComparator) ?: compareByDescending<LibraryItem> { libraryReleaseYear(it) }
                .thenBy { libraryTitleTieBreakKey(it) }
                .thenBy { it.id },
        )
        LibrarySortOption.RELEASED_ASC -> items.sortedWith(
            providerOrder?.let(::libraryProviderOrderComparator)
                ?: compareBy<LibraryItem, Int?>(nullsLast()) { libraryReleaseYear(it) }
                    .thenBy { libraryTitleTieBreakKey(it) }
                    .thenBy { it.id },
        )
        LibrarySortOption.TITLE_ASC -> items.sortedWith(
            compareBy<LibraryItem> { libraryTitleSortKey(it) }
                .thenBy { it.id },
        )
        LibrarySortOption.TITLE_DESC -> items.sortedWith(
            compareByDescending<LibraryItem> { libraryTitleSortKey(it) }
                .thenBy { it.id },
        )
    }

internal fun sortLibrarySections(
    sections: List<LibrarySection>,
    selected: LibrarySortOption,
    sourceMode: LibrarySourceMode,
    providerOrders: Map<String, Map<String, Int>> = emptyMap(),
): List<LibrarySection> =
    sections.map { section ->
        section.copy(items = sortLibraryItems(section.items, selected, sourceMode, section.type, providerOrders[section.type]))
    }

internal fun buildLibraryVerticalProjection(
    sections: List<LibrarySection>,
    sourceMode: LibrarySourceMode,
    selectedSectionKey: String?,
    selectedType: String?,
    sortOption: LibrarySortOption,
    providerOrders: Map<String, Map<String, Int>> = emptyMap(),
    selectedGenre: String? = null,
    selectedYear: String? = null,
    watchedFilter: LibraryWatchedFilter = LibraryWatchedFilter.ALL,
    isWatched: (LibraryItem) -> Boolean = { false },
    selectedStreamingProviders: Set<Int> = emptySet(),
    streamingOfferFilter: StreamingOfferFilter = StreamingOfferFilter.ALL,
    streamingEngaged: Boolean = false,
    myStreamingProviders: Set<Int> = emptySet(),
    streamingProvidersByKey: Map<String, List<MetaWatchProvider>> = emptyMap(),
    streamingPendingKeys: Set<String> = emptySet(),
): LibraryVerticalProjection {
    val availableSections = if (sourceMode.isRemoteTrackingSource) {
        sections
    } else {
        listOf(LibrarySection(LOCAL_LIBRARY_ALL_KEY, "All", sections.flatMap(LibrarySection::items))) + sections
    }
    val selectedSection = if (sourceMode.isRemoteTrackingSource) {
        sections.firstOrNull { it.type == selectedSectionKey } ?: sections.firstOrNull()
    } else {
        sections.firstOrNull { it.type == selectedSectionKey }
    }
    val baseEntries = if (selectedSection != null) {
        selectedSection.items.map { item -> LibraryVerticalEntry(item, selectedSection) }
    } else {
        sections.flatMap { section ->
            section.items.map { item -> LibraryVerticalEntry(item, section) }
        }
    }
    val deduplicatedEntries = LinkedHashMap<String, LibraryVerticalEntry>()
    baseEntries.forEach { entry ->
        val key = libraryDisplayItemKey(entry.item)
        if (key !in deduplicatedEntries) {
            deduplicatedEntries[key] = entry
        }
    }
    // Faceting basis for type/genre/year options. While any in-scope item is still pending
    // provider enrichment the options keep their pre-streaming shape; once every in-scope
    // item settled, they are computed only over items matching the streaming filter, so an
    // option never advertises a type/genre/year with no item on the selected services. A
    // selected facet with no settled match therefore resets to All, like any invalid facet.
    val streamingMatches: (LibraryVerticalEntry) -> Boolean = { entry ->
        libraryItemMatchesStreamingFilter(
            item = entry.item,
            selectedProviders = selectedStreamingProviders,
            offerFilter = streamingOfferFilter,
            myServices = myStreamingProviders,
            providersByKey = streamingProvidersByKey,
            pendingKeys = streamingPendingKeys,
            engaged = streamingEngaged,
        )
    }
    val streamingActive = isLibraryStreamingFilterActive(
        selectedProviders = selectedStreamingProviders,
        offerFilter = streamingOfferFilter,
        myServices = myStreamingProviders,
        engaged = streamingEngaged,
    )
    val streamingSettled = !streamingActive ||
        deduplicatedEntries.values.none { entry -> libraryDisplayItemKey(entry.item) in streamingPendingKeys }
    val facetedBaseEntries = if (streamingActive && streamingSettled) {
        deduplicatedEntries.values.filter(streamingMatches)
    } else {
        deduplicatedEntries.values
    }
    val availableTypes = facetedBaseEntries
        .map { entry -> (entry.item.mediaCategory ?: entry.item.type).normalizedLibraryType() }
        .filter { it.isNotBlank() }
        .distinct()
        .sortedWith(compareBy<String> { type -> LibraryTypeOrder.indexOf(type).takeIf { it >= 0 } ?: LibraryTypeOrder.size }.thenBy { it })
    val effectiveType = selectedType
        ?.normalizedLibraryType()
        ?.takeIf { it in availableTypes }
    val typeFilteredEntries = deduplicatedEntries.values.filter { entry ->
        effectiveType == null || (entry.item.mediaCategory ?: entry.item.type).normalizedLibraryType() == effectiveType
    }
    val facetedEntries = if (streamingActive && streamingSettled) {
        typeFilteredEntries.filter(streamingMatches)
    } else {
        typeFilteredEntries
    }
    val effectiveGenre = selectedGenre?.takeIf { genre ->
        facetedEntries.any { entry -> entry.item.hasLibraryGenre(genre) }
    }
    val effectiveYear = selectedYear?.takeIf { year ->
        facetedEntries.any { entry -> libraryReleaseYear(entry.item)?.toString() == year }
    }
    val genreOptions = facetedEntries
        .filter { entry -> effectiveYear == null || libraryReleaseYear(entry.item)?.toString() == effectiveYear }
        .flatMap { entry -> entry.item.genres.map(String::trim).filter(String::isNotBlank) }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedBy { it.key.lowercase() }
        .map { (genre, count) -> LibraryFilterOption(key = genre, count = count) }
    val yearOptions = facetedEntries
        .filter { entry -> effectiveGenre == null || entry.item.hasLibraryGenre(effectiveGenre) }
        .mapNotNull { entry -> libraryReleaseYear(entry.item)?.toString() }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.key }
        .map { (year, count) -> LibraryFilterOption(key = year, count = count) }
    val entriesForTypeCounts = facetedBaseEntries.filter { entry ->
        (effectiveGenre == null || entry.item.hasLibraryGenre(effectiveGenre)) &&
            (effectiveYear == null || libraryReleaseYear(entry.item)?.toString() == effectiveYear)
    }
    val typeCounts = entriesForTypeCounts
        .groupingBy { entry -> (entry.item.mediaCategory ?: entry.item.type).normalizedLibraryType() }
        .eachCount()
    // Streaming is still applied last to the entries themselves below (pending items stay
    // visible while their providers load); only the facet options above wait for settling.
    val filteredEntries = typeFilteredEntries.filter { entry ->
        (effectiveGenre == null || entry.item.hasLibraryGenre(effectiveGenre)) &&
            (effectiveYear == null || libraryReleaseYear(entry.item)?.toString() == effectiveYear) &&
            when (watchedFilter) {
                LibraryWatchedFilter.ALL -> true
                LibraryWatchedFilter.WATCHED -> isWatched(entry.item)
                LibraryWatchedFilter.UNWATCHED -> !isWatched(entry.item)
            } &&
            streamingMatches(entry)
    }
    val entryByKey = filteredEntries.associateBy { entry -> libraryDisplayItemKey(entry.item) }
    val sortedEntries = sortLibraryItems(
        items = filteredEntries.map { entry -> entry.item },
        selected = sortOption,
        sourceMode = sourceMode,
        listKey = selectedSection?.type,
        providerOrder = providerOrders[selectedSection?.type],
    ).mapNotNull { item -> entryByKey[libraryDisplayItemKey(item)] }

    return LibraryVerticalProjection(
        availableSections = availableSections,
        selectedSectionKey = selectedSection?.type ?: LOCAL_LIBRARY_ALL_KEY.takeUnless { sourceMode.isRemoteTrackingSource },
        availableTypes = availableTypes,
        selectedType = effectiveType,
        entries = sortedEntries,
        typeCounts = typeCounts,
        allTypesCount = entriesForTypeCounts.size,
        availableGenres = genreOptions,
        selectedGenre = effectiveGenre,
        availableYears = yearOptions,
        selectedYear = effectiveYear,
    )
}

/** Offer facet actually in effect for the Library streaming filter. */
internal fun effectiveLibraryStreamingOffer(
    offerFilter: StreamingOfferFilter,
    myServices: Set<Int>,
): StreamingOfferFilter =
    if (offerFilter == StreamingOfferFilter.MY_SERVICES && myServices.isEmpty()) {
        StreamingOfferFilter.ALL
    } else {
        offerFilter
    }

/**
 * Facet-pill tap transition for the Library streaming filter: tapping the already-active
 * facet deselects it (disengaged, back to Todos — remembered per-facet selections are kept);
 * any other tap engages that facet.
 */
internal fun libraryStreamingFacetTap(
    engaged: Boolean,
    currentFacet: StreamingOfferFilter,
    tapped: StreamingOfferFilter,
): Pair<Boolean, StreamingOfferFilter> =
    if (engaged && tapped == currentFacet) {
        false to StreamingOfferFilter.ALL
    } else {
        true to tapped
    }

/** Whether the Library streaming filter should restrict anything at all. */
internal fun isLibraryStreamingFilterActive(
    selectedProviders: Set<Int>,
    offerFilter: StreamingOfferFilter,
    myServices: Set<Int>,
    engaged: Boolean = false,
): Boolean =
    engaged ||
        effectiveLibraryStreamingOffer(offerFilter, myServices) != StreamingOfferFilter.ALL ||
        selectedProviders.isNotEmpty()

/**
 * Whether [item] passes the Library streaming filter. Pending items and items with no
 * provider data row (no TMDB id, failed fetch — nothing was proven) always stay visible:
 * the filter never hides what it could not prove. An item the TMDB answered with zero
 * offers (stored as an empty list) only matches an inactive filter. Offer matching uses
 * the item-level provider access types, mirroring the monetization buckets Discover sends
 * to TMDB.
 */
internal fun libraryItemMatchesStreamingFilter(
    item: LibraryItem,
    selectedProviders: Set<Int>,
    offerFilter: StreamingOfferFilter,
    myServices: Set<Int>,
    providersByKey: Map<String, List<MetaWatchProvider>>,
    pendingKeys: Set<String>,
    engaged: Boolean = false,
): Boolean {
    val effectiveOffer = effectiveLibraryStreamingOffer(offerFilter, myServices)
    if (!isLibraryStreamingFilterActive(selectedProviders, offerFilter, myServices, engaged)) return true
    val key = libraryDisplayItemKey(item)
    if (key in pendingKeys) return true
    val providers = providersByKey[key] ?: return true
    val required = effectiveStreamingProviderIds(effectiveOffer, selectedProviders, myServices)
    val candidates = if (required.isEmpty()) providers else providers.filter { it.id in required }
    return candidates.any { provider -> provider.accessTypesMatchLibraryOffer(effectiveOffer) }
}

private fun MetaWatchProvider.accessTypesMatchLibraryOffer(offer: StreamingOfferFilter): Boolean =
    when (offer) {
        StreamingOfferFilter.ALL -> true
        StreamingOfferFilter.MY_SERVICES, StreamingOfferFilter.SUBSCRIPTION ->
            accessTypes.any {
                it == WatchProviderAccessType.SUBSCRIPTION ||
                    it == WatchProviderAccessType.FREE ||
                    it == WatchProviderAccessType.ADS
            }
        StreamingOfferFilter.RENT_BUY ->
            accessTypes.any {
                it == WatchProviderAccessType.RENT || it == WatchProviderAccessType.BUY
            }
        StreamingOfferFilter.FREE ->
            accessTypes.any {
                it == WatchProviderAccessType.FREE || it == WatchProviderAccessType.ADS
            }
    }

/** Applies the Library streaming filter to Horizontal-layout sections, dropping empty ones. */
internal fun filterLibrarySectionsByStreaming(
    sections: List<LibrarySection>,
    selectedProviders: Set<Int>,
    offerFilter: StreamingOfferFilter,
    myServices: Set<Int>,
    providersByKey: Map<String, List<MetaWatchProvider>>,
    pendingKeys: Set<String>,
    engaged: Boolean = false,
): List<LibrarySection> {
    if (!isLibraryStreamingFilterActive(selectedProviders, offerFilter, myServices, engaged)) return sections
    return sections
        .map { section ->
            section.copy(
                items = section.items.filter { item ->
                    libraryItemMatchesStreamingFilter(
                        item = item,
                        selectedProviders = selectedProviders,
                        offerFilter = offerFilter,
                        myServices = myServices,
                        providersByKey = providersByKey,
                        pendingKeys = pendingKeys,
                        engaged = engaged,
                    )
                },
            )
        }
        .filter { section -> section.items.isNotEmpty() }
}

private val LibraryTypeOrder = listOf("movie", "series", "tv", "show", "anime")

private fun LibraryItem.hasLibraryGenre(genre: String): Boolean =
    genres.any { it.trim().equals(genre, ignoreCase = true) }

internal fun encodeLibraryDisplaySettings(state: LibraryDisplaySettingsUiState): String =
    LibraryDisplaySettingsJson.encodeToString(
        StoredLibraryDisplaySettings(
            layoutMode = state.layoutMode.name,
            sortOption = state.sortOption.name,
            selectedSectionKey = state.selectedSectionKey,
            selectedType = state.selectedType,
        ),
    )

internal fun decodeLibraryDisplaySettings(payload: String?): LibraryDisplaySettingsUiState {
    val stored = payload
        ?.takeIf { it.isNotBlank() }
        ?.let { value ->
            runCatching {
                LibraryDisplaySettingsJson.decodeFromString<StoredLibraryDisplaySettings>(value)
            }.getOrNull()
        }
    return LibraryDisplaySettingsUiState(
        layoutMode = stored?.layoutMode
            ?.let { value -> LibraryLayoutMode.entries.firstOrNull { it.name == value } }
            ?: LibraryLayoutMode.HORIZONTAL,
        sortOption = stored?.sortOption
            ?.let { value -> LibrarySortOption.entries.firstOrNull { it.name == value } }
            ?: LibrarySortOption.DEFAULT,
        selectedSectionKey = stored?.selectedSectionKey,
        selectedType = stored?.selectedType,
    )
}

private val LibraryDisplaySettingsJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private val LeadingLibraryTitleArticle = Regex("^(the|an|a)\\s+", RegexOption.IGNORE_CASE)

private fun libraryTitleSortKey(item: LibraryItem): String =
    libraryTitleTieBreakKey(item)
        .trim()
        .replace(LeadingLibraryTitleArticle, "")

private val LibraryReleaseYear = Regex("""\d{4}""")

private fun libraryReleaseYear(item: LibraryItem): Int? =
    item.releaseInfo?.let { LibraryReleaseYear.find(it)?.value?.toIntOrNull() }

private fun libraryTitleTieBreakKey(item: LibraryItem): String =
    item.name
        .ifBlank { item.id }
        .lowercase()

internal fun libraryDisplayItemKey(item: LibraryItem): String =
    "${item.type.normalizedLibraryType()}:${item.id.trim()}"

private fun String.normalizedLibraryType(): String = trim().lowercase()

internal val LibrarySourceMode.isRemoteTrackingSource: Boolean
    get() = this != LibrarySourceMode.LOCAL

@Serializable
private data class StoredLibraryDisplaySettings(
    @SerialName("layout_mode") val layoutMode: String = LibraryLayoutMode.HORIZONTAL.name,
    @SerialName("sort_option") val sortOption: String = LibrarySortOption.DEFAULT.name,
    @SerialName("selected_section_key") val selectedSectionKey: String? = null,
    @SerialName("selected_type") val selectedType: String? = null,
)

private fun libraryProviderOrderComparator(ranks: Map<String, Int>): Comparator<LibraryItem> =
    compareBy<LibraryItem> { ranks[libraryDisplayItemKey(it)] ?: Int.MAX_VALUE }.thenBy { it.id }
