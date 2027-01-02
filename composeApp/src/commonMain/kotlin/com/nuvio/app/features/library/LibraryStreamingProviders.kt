package com.nuvio.app.features.library

import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.normalizeTmdbLanguage
import com.nuvio.app.features.tmdb.preferredWatchProviderRegion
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

data class LibraryStreamingProvidersUiState(
    val providersByKey: Map<String, List<MetaWatchProvider>> = emptyMap(),
    val pendingKeys: Set<String> = emptySet(),
    val settledKeys: Set<String> = emptySet(),
)

/**
 * Enriches saved library items with their TMDB watch providers so the Library streaming
 * filter can match them client-side. Fetches are launched lazily by [ensureProviders] for
 * items that were neither settled nor already in flight, with a bounded concurrency. A
 * failed or unresolvable item settles with no entry in [LibraryStreamingProvidersUiState.providersByKey]
 * (unknown: the filter keeps it visible); an answered-but-empty result is stored as an
 * empty list (proven: no offers in the region).
 *
 * Cached results are scoped to the watch-provider region derived from the TMDB language;
 * changing the language clears the cache on the next [ensureProviders] call.
 */
object LibraryStreamingProvidersRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val semaphore = Semaphore(permits = 5)
    private val lock = SynchronizedObject()

    private val _uiState = MutableStateFlow(LibraryStreamingProvidersUiState())
    val uiState: StateFlow<LibraryStreamingProvidersUiState> = _uiState.asStateFlow()

    private var cachedRegion: String? = null

    fun ensureProviders(items: List<LibraryItem>) {
        if (!TmdbMetadataService.streamingProviderFilterAvailable()) return
        if (items.isEmpty()) return
        val language = TmdbSettingsRepository.snapshot().language
        val region = preferredWatchProviderRegion(normalizeTmdbLanguage(language))
        val missing = synchronized(lock) {
            if (cachedRegion != region) {
                cachedRegion = region
                _uiState.value = LibraryStreamingProvidersUiState()
            }
            val state = _uiState.value
            val toFetch = items.filter { item ->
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
                val providers = semaphore.withPermit {
                    fetchProviders(item, language)
                }
                synchronized(lock) {
                    // Discard results from a previous region after a language change.
                    if (cachedRegion != region) return@launch
                    val key = libraryDisplayItemKey(item)
                    _uiState.update { current ->
                        current.copy(
                            // Null means nothing was proven (no TMDB id / failed request): settle
                            // without a providers row so the filter keeps the item visible.
                            providersByKey = if (providers == null) {
                                current.providersByKey
                            } else {
                                current.providersByKey + (key to providers)
                            },
                            pendingKeys = current.pendingKeys - key,
                            settledKeys = current.settledKeys + key,
                        )
                    }
                }
            }
        }
    }

    private suspend fun fetchProviders(item: LibraryItem, language: String): List<MetaWatchProvider>? {
        val mediaType = libraryItemTmdbMediaType(item) ?: return null
        val tmdbId = resolveLibraryItemTmdbId(item, mediaType) ?: return null
        return try {
            TmdbMetadataService.fetchItemWatchProviders(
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

/** TMDB media type for a library item, or null when TMDB has no watch providers for it. */
internal fun libraryItemTmdbMediaType(item: LibraryItem): String? =
    // Type wins over mediaCategory: an anime movie has type "movie" with category "anime".
    when (item.type.trim().lowercase()) {
        "movie" -> "movie"
        "series", "tv", "show", "anime" -> "tv"
        else -> when (item.mediaCategory?.trim()?.lowercase()) {
            "movie" -> "movie"
            "series", "tv", "show", "anime" -> "tv"
            else -> null
        }
    }

/**
 * Resolves the TMDB id for a library item. A plain numeric [LibraryItem.id] is never assumed
 * to be a TMDB id (remote trackers also use numeric ids); only an explicit `tmdbId`, a
 * `tmdb:`/`movie:`/`series:` prefixed id, or an IMDb id resolution counts.
 */
internal suspend fun resolveLibraryItemTmdbId(item: LibraryItem, mediaType: String): Int? {
    item.tmdbId?.takeIf { it > 0 }?.let { return it }
    parsePrefixedTmdbId(item.id)?.let { return it }
    val imdbId = item.imdbId?.trim()?.takeIf { it.startsWith("tt", ignoreCase = true) }
        ?: item.id.trim().takeIf { it.startsWith("tt", ignoreCase = true) }
        ?: return null
    return TmdbService.ensureTmdbId(imdbId, mediaType)?.toIntOrNull()
}

/**
 * Items whose watch providers the streaming filter should fetch: every rail item in
 * horizontal layout, or the selected section's items in vertical layout (remote sources
 * fall back to the first section, matching the projection). The selected section is the
 * display-settings selection the user actually tapped — a stale local copy here once
 * silently scoped fetches to the first section, leaving the visible section's items
 * unsettled and permanently visible under the filter.
 */
internal fun libraryStreamingScopeItems(
    sections: List<LibrarySection>,
    sortedSections: List<LibrarySection>,
    isSavedViewMode: Boolean,
    layoutMode: LibraryLayoutMode,
    sourceMode: LibrarySourceMode,
    selectedSectionKey: String?,
): List<LibraryItem> {
    if (!isSavedViewMode) return emptyList()
    val scoped = if (layoutMode == LibraryLayoutMode.HORIZONTAL) {
        sortedSections.flatMap { section -> section.items }
    } else {
        val selectedSection = if (sourceMode.isRemoteTrackingSource) {
            sections.firstOrNull { it.type == selectedSectionKey } ?: sections.firstOrNull()
        } else {
            sections.firstOrNull { it.type == selectedSectionKey }
        }
        selectedSection?.items ?: sections.flatMap { section -> section.items }
    }
    return scoped.distinctBy(::libraryDisplayItemKey)
}

private fun parsePrefixedTmdbId(id: String): Int? {
    val trimmed = id.trim()
    val numeric = when {
        trimmed.startsWith("tmdb:", ignoreCase = true) -> trimmed.substringAfter(':')
        trimmed.startsWith("movie:", ignoreCase = true) -> trimmed.substringAfter(':')
        trimmed.startsWith("series:", ignoreCase = true) -> trimmed.substringAfter(':')
        else -> return null
    }
    return numeric.substringBefore(':').substringBefore('/').trim().toIntOrNull()?.takeIf { it > 0 }
}
