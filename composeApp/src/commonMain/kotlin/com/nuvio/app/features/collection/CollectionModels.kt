package com.nuvio.app.features.collection

import androidx.compose.runtime.Immutable
import com.nuvio.app.features.home.PosterShape
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class FolderViewMode {
    TABBED_GRID,
    ROWS,
    FOLLOW_LAYOUT;

    companion object {
        fun fromString(value: String): FolderViewMode =
            when {
                value.equals(FOLLOW_LAYOUT.name, ignoreCase = true) -> FOLLOW_LAYOUT
                value.equals(ROWS.name, ignoreCase = true) -> ROWS
                value.equals(TABBED_GRID.name, ignoreCase = true) -> TABBED_GRID
                else -> TABBED_GRID
            }
    }
}

@Immutable
@Serializable
data class CollectionCatalogSource(
    val addonId: String,
    val type: String,
    val catalogId: String,
    val genre: String? = null,
)

@Immutable
@Serializable
data class CollectionSource(
    val provider: String = "addon",
    val addonId: String? = null,
    val type: String? = null,
    val catalogId: String? = null,
    val genre: String? = null,
    val tmdbSourceType: String? = null,
    val title: String? = null,
    val tmdbId: Int? = null,
    val traktListId: Long? = null,
    val mediaType: String? = null,
    val sortBy: String? = null,
    val sortHow: String? = null,
    val filters: TmdbCollectionFilters? = null,
) {
    val isTmdb: Boolean
        get() = provider.equals("tmdb", ignoreCase = true)

    val isTrakt: Boolean
        get() = provider.equals("trakt", ignoreCase = true)

    fun addonCatalogSource(): CollectionCatalogSource? {
        if (isTmdb || isTrakt) return null
        val sourceAddonId = addonId?.takeIf { it.isNotBlank() } ?: return null
        val sourceType = type?.takeIf { it.isNotBlank() } ?: return null
        val sourceCatalogId = catalogId?.takeIf { it.isNotBlank() } ?: return null
        return CollectionCatalogSource(
            addonId = sourceAddonId,
            type = sourceType,
            catalogId = sourceCatalogId,
            genre = genre.normalizedOptionalGenre(),
        )
    }
}

internal fun CollectionSource.catalogRouteKey(): String =
    when {
        isTmdb -> {
            "tmdb_${tmdbSourceType}_${tmdbId}_${mediaType}_${sortBy}_${filters.hashCode()}"
        }

        isTrakt -> {
            "trakt_${traktListId}_${mediaType}_${TraktListSort.normalize(sortBy)}_${TraktSortHow.normalize(sortHow)}"
        }

        else -> {
            "addon_${addonId}_${type}_${catalogId}_${genre.orEmpty()}"
        }
    }

internal fun CollectionSource.hasInvalidTraktListId(): Boolean =
    isTrakt && (traktListId == null || traktListId <= 0L)

@Serializable
enum class TmdbCollectionSourceType {
    LIST,
    COLLECTION,
    COMPANY,
    NETWORK,
    DISCOVER,
    PERSON,
    DIRECTOR,
}

@Serializable
enum class TmdbCollectionMediaType(val value: String) {
    MOVIE("movie"),
    TV("tv");

    companion object {
        fun fromString(value: String?): TmdbCollectionMediaType =
            when (value?.trim()?.lowercase()) {
                "tv", "series" -> TV
                else -> MOVIE
            }
    }
}

enum class TmdbCollectionSort(val value: String) {
    ORIGINAL("original"),
    POPULAR_DESC("popularity.desc"),
    VOTE_AVERAGE_DESC("vote_average.desc"),
    VOTE_COUNT_DESC("vote_count.desc"),
    RELEASE_DATE_DESC("primary_release_date.desc"),
    FIRST_AIR_DATE_DESC("first_air_date.desc"),
}

enum class TraktListSort(val value: String) {
    RANK("rank"),
    ADDED("added"),
    TITLE("title"),
    RELEASED("released"),
    RUNTIME("runtime"),
    POPULARITY("popularity"),
    PERCENTAGE("percentage"),
    VOTES("votes");

    companion object {
        fun normalize(value: String?): String {
            val raw = value?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.value == raw }?.value ?: RANK.value
        }
    }
}

enum class TraktSortHow(val value: String) {
    ASC("asc"),
    DESC("desc");

    companion object {
        fun normalize(value: String?): String {
            val raw = value?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.value == raw }?.value ?: ASC.value
        }
    }
}

@Immutable
@Serializable
data class TmdbCollectionFilters(
    val withGenres: String? = null,
    val withoutGenres: String? = null,
    val releaseDateGte: String? = null,
    val releaseDateLte: String? = null,
    val voteAverageGte: Double? = null,
    val voteAverageLte: Double? = null,
    val voteCountGte: Int? = null,
    val withOriginalLanguage: String? = null,
    val withOriginCountry: String? = null,
    val withKeywords: String? = null,
    val withoutKeywords: String? = null,
    val withCompanies: String? = null,
    val withoutCompanies: String? = null,
    val withNetworks: String? = null,
    val year: Int? = null,
    val watchRegion: String? = null,
    val withWatchProviders: String? = null,
    val withoutWatchProviders: String? = null,
)

data class TmdbSourceImportMetadata(
    val title: String? = null,
    val coverImageUrl: String? = null,
)

/** Offer-type facet of the Discover streaming filter. */
enum class StreamingOfferFilter {
    ALL,
    MY_SERVICES,
    SUBSCRIPTION,
    RENT_BUY,
    FREE,
}

/** TMDB `with_watch_monetization_types` value for an offer facet. */
internal fun streamingMonetizationTypes(offer: StreamingOfferFilter): String =
    when (offer) {
        StreamingOfferFilter.ALL -> "flatrate|free|ads|rent|buy"
        StreamingOfferFilter.MY_SERVICES, StreamingOfferFilter.SUBSCRIPTION -> "flatrate|free|ads"
        StreamingOfferFilter.RENT_BUY -> "rent|buy"
        StreamingOfferFilter.FREE -> "free|ads"
    }

/**
 * Result of probing TMDB per provider and offer type for one region and media type.
 * A provider is in a set only when TMDB discover returned at least one title for that
 * provider+type+region combination.
 */
data class ProviderOfferClassification(
    val region: String,
    val mediaType: String,
    val subscriptionIds: Set<Int> = emptySet(),
    val freeIds: Set<Int> = emptySet(),
    val rentBuyIds: Set<Int> = emptySet(),
    val completed: Boolean = false,
    val lastEpochDay: Long = 0L,
) {
    fun hasAnyProvider(providerId: Int): Boolean =
        providerId in subscriptionIds || providerId in freeIds || providerId in rentBuyIds
}

internal fun encodeProviderClassification(classification: ProviderOfferClassification): String =
    listOf(
        classification.region,
        classification.mediaType,
        classification.lastEpochDay.toString(),
        if (classification.completed) "1" else "0",
        classification.subscriptionIds.sorted().joinToString(","),
        classification.freeIds.sorted().joinToString(","),
        classification.rentBuyIds.sorted().joinToString(","),
    ).joinToString("|")

internal fun decodeProviderClassification(
    value: String?,
    mediaType: String,
    region: String,
): ProviderOfferClassification? {
    val parts = value?.split("|") ?: return null
    if (parts.size != 7 || parts[0] != region || parts[1] != mediaType) return null
    val lastEpochDay = parts[2].toLongOrNull() ?: return null
    fun ids(csv: String): Set<Int> = csv.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    return ProviderOfferClassification(
        region = region,
        mediaType = mediaType,
        subscriptionIds = ids(parts[4]),
        freeIds = ids(parts[5]),
        rentBuyIds = ids(parts[6]),
        completed = parts[3] == "1",
        lastEpochDay = lastEpochDay,
    )
}

/** Whether a persisted classification is due for re-derivation under an auto-update interval. */
internal fun providerClassificationDue(
    lastEpochDay: Long?,
    todayEpochDay: Long,
    intervalDays: Int,
): Boolean {
    if (intervalDays <= 0) return false
    if (lastEpochDay == null) return true
    return todayEpochDay - lastEpochDay >= intervalDays
}

/**
 * Whether a provider tile is shown for an offer facet. Classification always runs, so tiles
 * appear only when TMDB proved the provider offers something for that facet and media type.
 */
internal fun providerVisibleForFacet(
    offer: StreamingOfferFilter,
    providerId: Int,
    myServices: Set<Int>,
    subscriptionIds: Set<Int>,
    freeIds: Set<Int>,
    rentBuyIds: Set<Int>,
    availableProviderIdsForType: Set<Int> = emptySet(),
): Boolean =
    when (offer) {
        StreamingOfferFilter.ALL ->
            providerId in subscriptionIds || providerId in freeIds || providerId in rentBuyIds
        StreamingOfferFilter.MY_SERVICES ->
            providerId in myServices &&
                (availableProviderIdsForType.isEmpty() || providerId in availableProviderIdsForType)
        StreamingOfferFilter.SUBSCRIPTION -> providerId in subscriptionIds
        StreamingOfferFilter.FREE -> providerId in freeIds
        StreamingOfferFilter.RENT_BUY -> providerId in rentBuyIds
    }

data class TmdbPresetSource(
    val label: String,
    val source: CollectionSource,
)

@Immutable
@Serializable
data class CollectionFolder(
    val id: String,
    val title: String,
    val coverImageUrl: String? = null,
    val focusGifUrl: String? = null,
    val focusGifEnabled: Boolean = true,
    @Transient
    val mobileFocusGifEnabled: Boolean = true,
    val coverEmoji: String? = null,
    val tileShape: String = "poster",
    val hideTitle: Boolean = false,
    val sources: List<CollectionSource> = emptyList(),
    val catalogSources: List<CollectionCatalogSource> = emptyList(),
    val heroBackdropUrl: String? = null,
    val heroVideoUrl: String? = null,
    val titleLogoUrl: String? = null,
) {
    val posterShape: PosterShape
        get() = when (tileShape.lowercase()) {
            "poster" -> PosterShape.Poster
            "landscape", "wide" -> PosterShape.Landscape
            "square" -> PosterShape.Square
            else -> PosterShape.Poster
        }

    val resolvedSources: List<CollectionSource>
        get() = sources.ifEmpty {
            catalogSources.map { source ->
                CollectionSource(
                    provider = "addon",
                    addonId = source.addonId,
                    type = source.type,
                    catalogId = source.catalogId,
                    genre = source.genre.normalizedOptionalGenre(),
                )
            }
        }

    val resolvedCatalogSources: List<CollectionCatalogSource>
        get() = resolvedSources.mapNotNull { it.addonCatalogSource() }
}

@Immutable
@Serializable
data class Collection(
    val id: String,
    val title: String,
    val backdropImageUrl: String? = null,
    val pinToTop: Boolean = false,
    val viewMode: String = "TABBED_GRID",
    val showAllTab: Boolean = true,
    val folders: List<CollectionFolder> = emptyList(),
) {
    val folderViewMode: FolderViewMode
        get() = FolderViewMode.fromString(viewMode)
}

private fun String?.normalizedOptionalGenre(): String? =
    this
        ?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) }

data class AvailableCatalog(
    val addonId: String,
    val addonName: String,
    val type: String,
    val catalogId: String,
    val catalogName: String,
    val genreOptions: List<String> = emptyList(),
    val genreRequired: Boolean = false,
    val defaultGenre: String? = null,
)

@Serializable
data class SupabaseCollectionBlob(
    @SerialName("profile_id") val profileId: Int = 1,
    @SerialName("collections_json") val collectionsJson: kotlinx.serialization.json.JsonElement = kotlinx.serialization.json.JsonArray(emptyList()),
    @SerialName("updated_at") val updatedAt: String? = null,
)

data class ValidationResult(
    val valid: Boolean,
    val error: String? = null,
    val collectionCount: Int = 0,
    val folderCount: Int = 0,
)
