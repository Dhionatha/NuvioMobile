package com.nuvio.app.features.library

import com.nuvio.app.features.tmdb.TmdbLocalizedTitlePoster
import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.normalizeTmdbLanguage
import com.nuvio.app.features.tracking.TrackingProviderId
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal data class LibraryLocalizedArtworkUiState(
    val localizationsByKey: Map<String, TmdbLocalizedTitlePoster> = emptyMap(),
    val pendingKeys: Set<String> = emptySet(),
    val settledKeys: Set<String> = emptySet(),
)

/**
 * Overlays tracker library items with TMDB titles/posters in the configured TMDB language.
 * Tracker reads are English-first (Trakt has no bulk localization and Simkl posters have no
 * localized variants), so the Library enriches the items it is about to show from TMDB —
 * one details request per item, launched lazily by [ensureItems] for items that were neither
 * settled nor already in flight, with bounded concurrency. A failed or unresolvable item
 * settles with no entry in [LibraryLocalizedArtworkUiState.localizationsByKey], so the
 * tracker title/poster it already carries stays on screen.
 *
 * Cached results are scoped to the normalized TMDB language; changing the language clears
 * the cache on the next [ensureItems] call. English needs no overlay (tracker artwork is
 * already English) and MDBList items are skipped entirely: their sync already reads titles
 * and posters localized through the `lang` parameter.
 */
internal object LibraryLocalizedArtworkRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val semaphore = Semaphore(permits = 4)
    private val lock = SynchronizedObject()

    private val _uiState = MutableStateFlow(LibraryLocalizedArtworkUiState())
    val uiState: StateFlow<LibraryLocalizedArtworkUiState> = _uiState.asStateFlow()

    private var cachedLanguage: String? = null

    fun ensureItems(items: List<LibraryItem>) {
        if (!TmdbMetadataService.localizedTitlePosterAvailable()) return
        if (items.isEmpty()) return
        val language = normalizeTmdbLanguage(TmdbSettingsRepository.snapshot().language)
        if (language.startsWith("en")) return
        val eligible = items.filter { item ->
            !item.trackingProviderId.equals(TrackingProviderId.MDBLIST.storageId, ignoreCase = true)
        }
        if (eligible.isEmpty()) return
        val missing = synchronized(lock) {
            if (cachedLanguage != language) {
                cachedLanguage = language
                _uiState.value = LibraryLocalizedArtworkUiState()
            }
            val state = _uiState.value
            val toFetch = eligible.filter { item ->
                val key = libraryDisplayItemKey(item)
                key !in state.settledKeys && key !in state.pendingKeys
            }
            if (toFetch.isNotEmpty()) {
                _uiState.update { current ->
                    current.copy(
                        pendingKeys = current.pendingKeys + toFetch.map(::libraryDisplayItemKey),
                    )
                }
            }
            toFetch
        }
        missing.forEach { item ->
            scope.launch {
                val localized = semaphore.withPermit {
                    fetchLocalized(item, language)
                }
                synchronized(lock) {
                    // Discard results from a previous language after a language change.
                    if (cachedLanguage != language) return@launch
                    val key = libraryDisplayItemKey(item)
                    _uiState.update { current ->
                        current.copy(
                            localizationsByKey = if (localized == null) {
                                current.localizationsByKey
                            } else {
                                current.localizationsByKey + (key to localized)
                            },
                            pendingKeys = current.pendingKeys - key,
                            settledKeys = current.settledKeys + key,
                        )
                    }
                }
            }
        }
    }

    private suspend fun fetchLocalized(item: LibraryItem, language: String): TmdbLocalizedTitlePoster? {
        val mediaType = libraryItemTmdbMediaType(item) ?: return null
        val tmdbId = resolveLibraryItemTmdbId(item, mediaType) ?: return null
        return try {
            TmdbMetadataService.fetchLocalizedTitlePoster(
                tmdbId = tmdbId,
                mediaType = mediaType,
                language = language,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * The items worth localizing for the current Library presentation: the rail previews in
 * horizontal layout, the selected section in vertical layout. Sorting by title expands the
 * scope to whole sections, because ordering only the previews by localized titles would
 * mix languages and pick the wrong preview items.
 */
internal fun libraryLocalizedArtworkScopeItems(
    sections: List<LibrarySection>,
    layoutMode: LibraryLayoutMode,
    selectedSectionKey: String?,
    sortOption: LibrarySortOption,
    previewLimit: Int,
): List<LibraryItem> {
    val scoped = when (layoutMode) {
        LibraryLayoutMode.HORIZONTAL ->
            if (sortOption == LibrarySortOption.TITLE_ASC || sortOption == LibrarySortOption.TITLE_DESC) {
                sections.flatMap { section -> section.items }
            } else {
                sections.flatMap { section -> section.items.take(previewLimit) }
            }
        LibraryLayoutMode.VERTICAL -> {
            val selectedSection = sections.firstOrNull { section -> section.type == selectedSectionKey }
                ?: sections.firstOrNull()
            selectedSection?.items ?: sections.flatMap { section -> section.items }
        }
    }
    return scoped.distinctBy(::libraryDisplayItemKey)
}

/**
 * Applies localized titles/posters over tracker items. Simkl keeps its own title (read in
 * the account's profile language by the sync) and only takes the poster; MDBList items are
 * never overlaid (their sync is already localized). A missing title or poster in the
 * localization leaves the tracker's value in place.
 */
internal fun applyLibraryLocalizedArtwork(
    sections: List<LibrarySection>,
    localizationsByKey: Map<String, TmdbLocalizedTitlePoster>,
): List<LibrarySection> {
    if (localizationsByKey.isEmpty()) return sections
    return sections.map { section ->
        val items = section.items.map { item ->
            if (item.trackingProviderId.equals(TrackingProviderId.MDBLIST.storageId, ignoreCase = true)) {
                item
            } else {
                val localized = localizationsByKey[libraryDisplayItemKey(item)] ?: return@map item
                val replaceTitle = !item.trackingProviderId.equals(
                    TrackingProviderId.SIMKL.storageId,
                    ignoreCase = true,
                )
                item.copy(
                    name = if (replaceTitle) localized.title ?: item.name else item.name,
                    poster = localized.poster ?: item.poster,
                )
            }
        }
        if (items == section.items) section else section.copy(items = items)
    }
}
