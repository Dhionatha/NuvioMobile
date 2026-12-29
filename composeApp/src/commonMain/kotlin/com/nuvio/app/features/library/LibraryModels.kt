package com.nuvio.app.features.library

import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.PosterShape
import com.nuvio.app.features.tracking.TrackingAttributedItem
import com.nuvio.app.features.tracking.TrackingExternalIds
import com.nuvio.app.features.tracking.TrackingListStatus
import com.nuvio.app.features.tracking.parseTrackingExternalIds
import kotlinx.serialization.Serializable

@Serializable
data class LibraryItem(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val banner: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val imdbRating: String? = null,
    val genres: List<String> = emptyList(),
    val posterShape: PosterShape = PosterShape.Poster,
    val addonBaseUrl: String? = null,
    val listKeys: Set<String> = emptySet(),
    val traktRank: Int? = null,
    val listRanks: Map<String, Int> = emptyMap(),
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    val traktId: Int? = null,
    /** Original media category from the tracking provider (e.g. "anime").
     *  Used for UI filtering while [type] stays as "movie"/"series" for meta addon compatibility. */
    val mediaCategory: String? = null,
    val rawPosterUrl: String? = null,
    val landscapePoster: String? = null,
    override val trackingProviderId: String? = null,
    override val trackingProviderItemId: String? = null,
    override val trackingSourceUrl: String? = null,
    val savedAtEpochMs: Long,
    val status: TrackingListStatus? = null,
    val statusUpdatedAt: Long = 0L,
) : TrackingAttributedItem {
    override val trackingContentId: String
        get() = id

    val effectiveStatus: TrackingListStatus
        get() = status ?: TrackingListStatus.PLAN_TO_WATCH
}

/** All external identities this item is known by: parsed from [LibraryItem.id] plus the explicit fields. */
internal fun LibraryItem.externalIds(): TrackingExternalIds =
    parseTrackingExternalIds(id).mergeMissing(
        TrackingExternalIds(imdb = imdbId, tmdb = tmdbId?.toLong()),
    )

internal fun LibraryItem.membershipAliasKeys(): Set<String> =
    membershipAliasKeys(id, type, externalIds())

internal fun membershipAliasKeys(contentId: String, contentType: String): Set<String> =
    membershipAliasKeys(contentId, contentType, parseTrackingExternalIds(contentId))

internal fun membershipAliasKeys(
    contentId: String,
    contentType: String,
    ids: TrackingExternalIds,
): Set<String> {
    val keys = linkedSetOf<String>()
    val rawType = contentType.trim().lowercase()
    val normalizedType = if (rawType == "movie") "movie" else "series"
    fun add(alias: String) {
        keys += "$rawType|$alias"
        keys += "$normalizedType|$alias"
    }
    add(contentId.trim().lowercase())
    listOfNotNull(
        ids.imdb?.takeIf { it.isNotBlank() }?.let { "imdb:${it.lowercase()}" },
        ids.tmdb?.let { "tmdb:$it" },
        ids.tvdb?.takeIf { it.isNotBlank() }?.let { "tvdb:${it.lowercase()}" },
        ids.trakt?.let { "trakt:$it" },
        ids.simkl?.let { "simkl:$it" },
        ids.mal?.let { "mal:$it" },
        ids.anidb?.let { "anidb:$it" },
        ids.anilist?.let { "anilist:$it" },
        ids.kitsu?.let { "kitsu:$it" },
    ).forEach(::add)
    return keys
}

data class LibraryStatusChange(
    val contentId: String,
    val contentType: String,
    val status: TrackingListStatus,
    val statusUpdatedAt: Long,
)

data class LibrarySection(
    val type: String,
    val displayTitle: String,
    val items: List<LibraryItem>,
)

internal fun librarySectionItemKey(sectionType: String, item: LibraryItem): String =
    "$sectionType|${item.type}|${item.id}"

enum class LibrarySourceMode {
    LOCAL,
    TRAKT,
    SIMKL,
    MDBLIST,
}

data class LibraryUiState(
    val sourceMode: LibrarySourceMode = LibrarySourceMode.LOCAL,
    val items: List<LibraryItem> = emptyList(),
    val sections: List<LibrarySection> = emptyList(),
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

fun MetaDetails.toLibraryItem(savedAtEpochMs: Long): LibraryItem =
    LibraryItem(
        id = id,
        type = type,
        name = name,
        poster = poster,
        banner = background,
        logo = logo,
        description = description,
        releaseInfo = releaseInfo,
        imdbRating = imdbRating,
        genres = genres,
        posterShape = PosterShape.Poster,
        imdbId = id.takeIf { it.startsWith("tt") },
        tmdbId = parseTrackingExternalIds(id).tmdb?.toInt(),
        savedAtEpochMs = savedAtEpochMs,
    )

fun MetaPreview.toLibraryItem(savedAtEpochMs: Long): LibraryItem =
    LibraryItem(
        id = id,
        type = type,
        name = name,
        poster = poster,
        banner = banner,
        logo = logo,
        description = description,
        releaseInfo = releaseInfo,
        imdbRating = imdbRating,
        genres = genres,
        posterShape = posterShape,
        imdbId = id.takeIf { it.startsWith("tt") },
        tmdbId = parseTrackingExternalIds(id).tmdb?.toInt(),
        savedAtEpochMs = savedAtEpochMs,
    )

fun LibraryItem.toMetaPreview(): MetaPreview =
    MetaPreview(
        id = id,
        type = type,
        name = name,
        poster = poster,
        banner = banner,
        logo = logo,
        posterShape = posterShape,
        description = description,
        releaseInfo = releaseInfo,
        imdbRating = imdbRating,
        genres = genres,
        rawPosterUrl = rawPosterUrl,
        landscapePoster = landscapePoster,
    )
