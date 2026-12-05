package com.nuvio.app.features.mdblist

import com.nuvio.app.features.details.MetaDetails

object MdbListMetadataService {
    const val PROVIDER_IMDB = "imdb"
    const val PROVIDER_TMDB = "tmdb"
    const val PROVIDER_TOMATOES = "tomatoes"
    const val PROVIDER_METACRITIC = "metacritic"
    const val PROVIDER_TRAKT = "trakt"
    const val PROVIDER_LETTERBOXD = "letterboxd"
    const val PROVIDER_AUDIENCE = "audience"
    const val PROVIDER_MAL = "mal"

    val PROVIDER_PRIORITY_ORDER = listOf(
        PROVIDER_IMDB,
        PROVIDER_TMDB,
        PROVIDER_TOMATOES,
        PROVIDER_METACRITIC,
        PROVIDER_TRAKT,
        PROVIDER_LETTERBOXD,
        PROVIDER_AUDIENCE,
        PROVIDER_MAL,
    )

    private val ratingsRepository = lazy { MdbListRatingsRepository(MdbListTracker.ratings) }
    private val repository by ratingsRepository
    private val imdbRegex = Regex("tt\\d+")

    fun shouldFetchForMeta(
        meta: MetaDetails,
        fallbackItemId: String,
        settings: MdbListSettings,
    ): Boolean {
        if (!settings.isActive) return false
        if (settings.enabledProvidersInPriorityOrder().isEmpty()) return false
        return hasImdbId(meta = meta, fallbackItemId = fallbackItemId)
    }

    /**
     * Keyword source availability only depends on credentials and an IMDb id: ratings can stay
     * disabled while IMDb keywords are still fetched, so this must not require [MdbListSettings.isActive].
     */
    fun shouldFetchKeywordsForMeta(
        meta: MetaDetails,
        fallbackItemId: String,
        settings: MdbListSettings,
    ): Boolean = settings.hasCredentials && hasImdbId(meta = meta, fallbackItemId = fallbackItemId)

    suspend fun fetchKeywords(
        meta: MetaDetails,
        fallbackItemId: String,
        settings: MdbListSettings,
    ): List<String> {
        if (!shouldFetchKeywordsForMeta(meta, fallbackItemId, settings)) return emptyList()
        val credential = settings.credential ?: return emptyList()
        val imdbId = resolveImdbId(meta = meta, fallbackItemId = fallbackItemId) ?: return emptyList()
        return repository.getKeywords(
            imdbId = imdbId,
            mediaType = toMdbListMediaType(meta.type),
            credential = credential,
        )
    }

    suspend fun enrichMeta(
        meta: MetaDetails,
        fallbackItemId: String,
        settings: MdbListSettings,
    ): MetaDetails {
        if (!shouldFetchForMeta(meta, fallbackItemId, settings)) {
            return meta.copy(externalRatings = emptyList())
        }
        val credential = settings.credential ?: return meta.copy(externalRatings = emptyList())

        val imdbId = resolveImdbId(meta = meta, fallbackItemId = fallbackItemId)
            ?: return meta.copy(externalRatings = emptyList())
        val mediaType = toMdbListMediaType(meta.type)
        val enabledProviders = settings.enabledProvidersInPriorityOrder()

        val ratings = repository.getRatings(
            imdbId = imdbId,
            mediaType = mediaType,
            credential = credential,
            providers = enabledProviders,
        )

        return meta.copy(externalRatings = ratings)
    }

    fun clearCache() {
        if (ratingsRepository.isInitialized()) repository.clearCache()
    }

    private fun hasImdbId(
        meta: MetaDetails,
        fallbackItemId: String,
    ): Boolean =
        extractImdbId(meta.id) != null ||
            extractImdbId(fallbackItemId) != null ||
            extractImdbId(meta.imdbId) != null

    private fun resolveImdbId(
        meta: MetaDetails,
        fallbackItemId: String,
    ): String? =
        extractImdbId(meta.id)
            ?: extractImdbId(fallbackItemId)
            ?: extractImdbId(meta.imdbId)

    private fun extractImdbId(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return imdbRegex.find(value)?.value
    }

    private fun toMdbListMediaType(metaType: String): String {
        val normalized = metaType.trim().lowercase()
        return if (normalized == "movie") "movie" else "show"
    }
}
