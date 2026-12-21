package com.nuvio.app.features.collection

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.catalog.CatalogPage
import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.details.WatchProviderAccessType
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.PosterShape
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.TmdbWatchProvidersResponse
import com.nuvio.app.features.tmdb.buildTmdbUrl
import com.nuvio.app.features.tmdb.buildWatchProviders
import com.nuvio.app.features.tmdb.normalizeTmdbLanguage
import com.nuvio.app.features.tmdb.preferredWatchProviderRegion
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.collections_editor_tmdb_discover
import nuvio.composeapp.generated.resources.collections_tmdb_collection_not_found
import nuvio.composeapp.generated.resources.collections_tmdb_company_not_found
import nuvio.composeapp.generated.resources.collections_tmdb_discover_no_data
import nuvio.composeapp.generated.resources.collections_tmdb_list_not_found
import nuvio.composeapp.generated.resources.collections_tmdb_missing_collection_id
import nuvio.composeapp.generated.resources.collections_tmdb_missing_list_id
import nuvio.composeapp.generated.resources.collections_tmdb_missing_person_id
import nuvio.composeapp.generated.resources.collections_tmdb_network_not_found
import nuvio.composeapp.generated.resources.collections_tmdb_person_credits_not_found
import nuvio.composeapp.generated.resources.collections_tmdb_person_not_found
import org.jetbrains.compose.resources.getString
import kotlin.math.roundToInt

object TmdbCollectionSourceResolver {
    private val log = Logger.withTag("TmdbCollectionSource")
    private val json = Json { ignoreUnknownKeys = true }
    private val streamingGenreIdCache = mutableMapOf<String, Map<Int, String>>()
    private val tmdbFetchGate = Semaphore(3)

    suspend fun resolve(source: CollectionSource, page: Int = 1): CatalogPage = withContext(Dispatchers.Default) {
        val settings = TmdbSettingsRepository.snapshot()
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        val language = normalizeTmdbLanguage(settings.language)
        val sourceType = source.tmdbType()

        when (sourceType) {
            TmdbCollectionSourceType.LIST -> resolveList(source, apiKey, language, page)
            TmdbCollectionSourceType.COLLECTION -> resolveCollection(source, apiKey, language)
            TmdbCollectionSourceType.PERSON,
            TmdbCollectionSourceType.DIRECTOR -> resolvePersonCredits(source, apiKey, language)
            TmdbCollectionSourceType.COMPANY,
            TmdbCollectionSourceType.NETWORK,
            TmdbCollectionSourceType.DISCOVER -> resolveDiscover(source, apiKey, language, page)
        }
    }

    suspend fun importMetadata(sourceType: TmdbCollectionSourceType, id: Int): TmdbSourceImportMetadata =
        withContext(Dispatchers.Default) {
            val settings = TmdbSettingsRepository.snapshot()
            val apiKey = TmdbSettingsRepository.effectiveApiKey()
            val language = normalizeTmdbLanguage(settings.language)
            when (sourceType) {
                TmdbCollectionSourceType.LIST -> {
                    val body = fetch<TmdbListResponse>(
                        endpoint = "list/$id",
                        apiKey = apiKey,
                        query = mapOf("language" to language, "page" to "1"),
                    ) ?: error(getString(Res.string.collections_tmdb_list_not_found))
                    TmdbSourceImportMetadata(title = body.name?.takeIf { it.isNotBlank() })
                }

                TmdbCollectionSourceType.COLLECTION -> {
                    val body = fetch<TmdbCollectionResponse>(
                        endpoint = "collection/$id",
                        apiKey = apiKey,
                        query = mapOf("language" to language),
                    ) ?: error(getString(Res.string.collections_tmdb_collection_not_found))
                    TmdbSourceImportMetadata(
                        title = body.name?.takeIf { it.isNotBlank() },
                        coverImageUrl = imageUrl(body.posterPath, "w500") ?: imageUrl(body.backdropPath, "w1280"),
                    )
                }

                TmdbCollectionSourceType.COMPANY -> {
                    val body = fetch<TmdbCompanyResponse>(
                        endpoint = "company/$id",
                        apiKey = apiKey,
                    ) ?: error(getString(Res.string.collections_tmdb_company_not_found))
                    TmdbSourceImportMetadata(
                        title = body.name?.takeIf { it.isNotBlank() },
                        coverImageUrl = imageUrl(body.logoPath, "w500"),
                    )
                }

                TmdbCollectionSourceType.NETWORK -> {
                    val body = fetch<TmdbNetworkResponse>(
                        endpoint = "network/$id",
                        apiKey = apiKey,
                    ) ?: error(getString(Res.string.collections_tmdb_network_not_found))
                    TmdbSourceImportMetadata(
                        title = body.name?.takeIf { it.isNotBlank() },
                        coverImageUrl = imageUrl(body.logoPath, "w500"),
                    )
                }

                TmdbCollectionSourceType.PERSON,
                TmdbCollectionSourceType.DIRECTOR -> {
                    val body = fetch<TmdbPersonResponse>(
                        endpoint = "person/$id",
                        apiKey = apiKey,
                        query = mapOf("language" to language),
                    ) ?: error(getString(Res.string.collections_tmdb_person_not_found))
                    TmdbSourceImportMetadata(
                        title = body.name?.takeIf { it.isNotBlank() },
                        coverImageUrl = imageUrl(body.profilePath, "w500"),
                    )
                }

                TmdbCollectionSourceType.DISCOVER -> TmdbSourceImportMetadata(title = getString(Res.string.collections_editor_tmdb_discover))
            }
        }

    suspend fun searchCompanies(query: String): List<TmdbCompanySearchResult> = withContext(Dispatchers.Default) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        fetch<TmdbCompanySearchResponse>(
            endpoint = "search/company",
            apiKey = apiKey,
            query = mapOf("query" to trimmed),
        )?.results.orEmpty()
    }

    suspend fun searchCollections(query: String): List<TmdbCollectionSearchResult> = withContext(Dispatchers.Default) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val settings = TmdbSettingsRepository.snapshot()
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        val language = normalizeTmdbLanguage(settings.language)
        fetch<TmdbCollectionSearchResponse>(
            endpoint = "search/collection",
            apiKey = apiKey,
            query = mapOf("query" to trimmed, "language" to language),
        )?.results.orEmpty()
    }

    suspend fun searchKeywords(query: String): Map<Int, String> =
        TmdbService.searchKeywords(query).associate { it.id to it.name }

    suspend fun genres(mediaType: TmdbCollectionMediaType): Map<Int, String> = withContext(Dispatchers.Default) {
        val settings = TmdbSettingsRepository.snapshot()
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        val language = normalizeTmdbLanguage(settings.language)
        val endpoint = when (mediaType) {
            TmdbCollectionMediaType.MOVIE -> "genre/movie/list"
            TmdbCollectionMediaType.TV -> "genre/tv/list"
        }
        fetch<TmdbGenreResponse>(
            endpoint = endpoint,
            apiKey = apiKey,
            query = mapOf("language" to language),
        )?.genres.orEmpty().associate { it.id to it.name }
    }

    fun parseTmdbId(input: String): Int? {
        val trimmed = input.trim()
        trimmed.toIntOrNull()?.let { return it }
        return Regex("""(?:list|collection|company|network|person)/(\d+)""")
            .find(trimmed)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: Regex("""[?&]id=(\d+)""")
                .find(trimmed)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
    }

    fun presets(): List<TmdbPresetSource> = listOf(
        TmdbPresetSource("Marvel Studios", company("Marvel Studios", 420)),
        TmdbPresetSource("Walt Disney Pictures", company("Walt Disney Pictures", 2)),
        TmdbPresetSource("Pixar", company("Pixar", 3)),
        TmdbPresetSource("Lucasfilm", company("Lucasfilm", 1)),
        TmdbPresetSource("Warner Bros.", company("Warner Bros.", 174)),
        TmdbPresetSource("Netflix", network("Netflix", 213)),
        TmdbPresetSource("HBO", network("HBO", 49)),
        TmdbPresetSource("Disney+", network("Disney+", 2739)),
        TmdbPresetSource("Prime Video", network("Prime Video", 1024)),
        TmdbPresetSource("Hulu", network("Hulu", 453)),
        TmdbPresetSource("Apple TV+", network("Apple TV+", 2552)),
    )

    private suspend fun resolveList(
        source: CollectionSource,
        apiKey: String,
        language: String,
        page: Int,
    ): CatalogPage {
        val id = source.tmdbId ?: error(getString(Res.string.collections_tmdb_missing_list_id))
        val body = fetch<TmdbListResponse>(
            endpoint = "list/$id",
            apiKey = apiKey,
            query = mapOf("language" to language, "page" to page.toString()),
        ) ?: error(getString(Res.string.collections_tmdb_list_not_found))
        val items = body.items.orEmpty()
            .mapNotNull { it.toPreview() }
            .sortedFor(source.sortBy)
            .distinctBy { "${it.type}:${it.id}" }
        return CatalogPage(
            items = items,
            rawItemCount = items.size,
            nextSkip = if ((body.page ?: page) < (body.totalPages ?: page) && items.isNotEmpty()) page + 1 else null,
        )
    }

    private suspend fun resolveCollection(
        source: CollectionSource,
        apiKey: String,
        language: String,
    ): CatalogPage {
        val id = source.tmdbId ?: error(getString(Res.string.collections_tmdb_missing_collection_id))
        val body = fetch<TmdbCollectionResponse>(
            endpoint = "collection/$id",
            apiKey = apiKey,
            query = mapOf("language" to language),
        ) ?: error(getString(Res.string.collections_tmdb_collection_not_found))
        val items = body.parts.orEmpty()
            .mapNotNull { it.toPreview(TmdbCollectionMediaType.MOVIE) }
            .sortedFor(source.sortBy)
            .distinctBy { it.id }
        return CatalogPage(items = items, rawItemCount = items.size, nextSkip = null)
    }

    private suspend fun resolvePersonCredits(
        source: CollectionSource,
        apiKey: String,
        language: String,
    ): CatalogPage {
        val id = source.tmdbId ?: error(getString(Res.string.collections_tmdb_missing_person_id))
        val mediaType = source.tmdbMediaType()
        val body = fetch<TmdbPersonCreditsResponse>(
            endpoint = "person/$id/combined_credits",
            apiKey = apiKey,
            query = mapOf("language" to language),
        ) ?: error(getString(Res.string.collections_tmdb_person_credits_not_found))
        val items = when (source.tmdbType()) {
            TmdbCollectionSourceType.DIRECTOR -> body.crew.orEmpty()
                .filter { it.job.equals("Director", ignoreCase = true) }
                .mapNotNull { it.toPreview(mediaType) }
            else -> body.cast.orEmpty().mapNotNull { it.toPreview(mediaType) }
        }
            .distinctBy { "${it.type}:${it.id}" }
            .sortedFor(source.sortBy)
        return CatalogPage(items = items, rawItemCount = items.size, nextSkip = null)
    }

    private suspend fun resolveDiscover(
        source: CollectionSource,
        apiKey: String,
        language: String,
        page: Int,
    ): CatalogPage {
        val sourceType = source.tmdbType()
        val mediaType = if (sourceType == TmdbCollectionSourceType.NETWORK) {
            TmdbCollectionMediaType.TV
        } else {
            source.tmdbMediaType()
        }
        val filters = source.filters ?: TmdbCollectionFilters()
        val query = buildDiscoverQuery(
            source = source,
            sourceType = sourceType,
            mediaType = mediaType,
            language = language,
            page = page,
            filters = filters,
        )
        val endpoint = when (mediaType) {
            TmdbCollectionMediaType.MOVIE -> "discover/movie"
            TmdbCollectionMediaType.TV -> "discover/tv"
        }
        return fetchDiscoverPage(
            endpoint = endpoint,
            apiKey = apiKey,
            query = query,
            mediaType = mediaType,
            page = page,
        )
    }

    private suspend fun fetchDiscoverPage(
        endpoint: String,
        apiKey: String,
        query: Map<String, String>,
        mediaType: TmdbCollectionMediaType,
        page: Int,
    ): CatalogPage {
        val body = fetch<TmdbDiscoverResponse>(
            endpoint = endpoint,
            apiKey = apiKey,
            query = query,
        ) ?: error(getString(Res.string.collections_tmdb_discover_no_data))
        val items = body.results.orEmpty()
            .mapNotNull { it.toPreview(mediaType) }
            .distinctBy { it.id }
        return CatalogPage(
            items = items,
            rawItemCount = items.size,
            nextSkip = if ((body.page ?: page) < (body.totalPages ?: page) && items.isNotEmpty()) page + 1 else null,
        )
    }

    /**
     * TMDB-native discover filtered by streaming services and offer type, used by the Discover
     * streaming filter. Filtering runs server-side (`with_watch_providers` OR semantics), so
     * pagination is exact and complete. An empty [providerIds] means every provider in the
     * region (the query then carries only the monetization types plus `watch_region`).
     * [genreName] is a localized TMDB genre name; when it does not match the TMDB genre list,
     * the genre filter is dropped.
     */
    suspend fun resolveStreamingDiscover(
        mediaType: TmdbCollectionMediaType,
        providerIds: Set<Int>,
        offerFilter: StreamingOfferFilter,
        genreName: String?,
        page: Int,
    ): CatalogPage = withContext(Dispatchers.Default) {
        val settings = TmdbSettingsRepository.snapshot()
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        val language = normalizeTmdbLanguage(settings.language)
        val region = preferredWatchProviderRegion(language)
        val genreIds = streamingGenreIds(mediaType, language, genreName)
        val source = CollectionSource(
            provider = "tmdb",
            tmdbSourceType = TmdbCollectionSourceType.DISCOVER.name,
            mediaType = mediaType.name,
            sortBy = TmdbCollectionSort.POPULAR_DESC.value,
        )
        val filters = TmdbCollectionFilters(
            withGenres = genreIds,
            watchRegion = region,
            withWatchProviders = providerIds.takeIf { it.isNotEmpty() }
                ?.sorted()
                ?.joinToString("|"),
        )
        val query = buildDiscoverQuery(
            source = source,
            sourceType = TmdbCollectionSourceType.DISCOVER,
            mediaType = mediaType,
            language = language,
            page = page,
            filters = filters,
        ).toMutableMap()
        // buildDiscoverQuery only adds monetization types/region when providers are present;
        // the streaming discover always carries both, scoped by the selected offer facet.
        query["with_watch_monetization_types"] = streamingMonetizationTypes(offerFilter)
        query["watch_region"] = region
        val endpoint = when (mediaType) {
            TmdbCollectionMediaType.MOVIE -> "discover/movie"
            TmdbCollectionMediaType.TV -> "discover/tv"
        }
        fetchDiscoverPage(
            endpoint = endpoint,
            apiKey = apiKey,
            query = query,
            mediaType = mediaType,
            page = page,
        )
    }

    /**
     * Derives which providers offer each acquisition type in [region] by existence probes:
     * for every provider, TMDB discover is queried per monetization group and a positive
     * `total_results` proves the provider offers that type there. [onProgress] reports
     * completed providers; [onPartial] receives snapshots every [CLASSIFICATION_PERSIST_EVERY]
     * providers so partial progress can be persisted.
     */
    suspend fun deriveProviderOfferClassification(
        mediaType: TmdbCollectionMediaType,
        region: String,
        providerIds: List<Int>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        onPartial: (ProviderOfferClassification) -> Unit = {},
    ): ProviderOfferClassification = withContext(Dispatchers.Default) {
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        val language = normalizeTmdbLanguage(TmdbSettingsRepository.snapshot().language)
        val gate = Semaphore(6)
        val lock = SynchronizedObject()
        val subscriptionIds = mutableSetOf<Int>()
        val freeIds = mutableSetOf<Int>()
        val rentBuyIds = mutableSetOf<Int>()
        var done = 0
        val todayEpochDay = isoEpochDays(CurrentDateProvider.todayIsoDate()) ?: 0L

        fun snapshot(completed: Boolean) = ProviderOfferClassification(
            region = region,
            mediaType = mediaType.value,
            subscriptionIds = synchronized(lock) { subscriptionIds.toSet() },
            freeIds = synchronized(lock) { freeIds.toSet() },
            rentBuyIds = synchronized(lock) { rentBuyIds.toSet() },
            completed = completed,
            lastEpochDay = todayEpochDay,
        )

        coroutineScope {
            providerIds.map { providerId ->
                async {
                    gate.withPermit {
                        if (probeProviderOffer(apiKey, language, mediaType, region, providerId, "flatrate")) {
                            synchronized(lock) { subscriptionIds += providerId }
                        }
                        if (probeProviderOffer(apiKey, language, mediaType, region, providerId, "free|ads")) {
                            synchronized(lock) { freeIds += providerId }
                        }
                        if (probeProviderOffer(apiKey, language, mediaType, region, providerId, "rent|buy")) {
                            synchronized(lock) { rentBuyIds += providerId }
                        }
                    }
                    val completedCount = synchronized(lock) {
                        done += 1
                        done
                    }
                    onProgress(completedCount, providerIds.size)
                    if (completedCount % CLASSIFICATION_PERSIST_EVERY == 0) {
                        onPartial(snapshot(completed = false))
                    }
                }
            }.awaitAll()
        }
        snapshot(completed = true)
    }

    /**
     * Existence probe: discover must return titles for this provider+type in the region AND
     * at least one returned item's own provider buckets must list the provider under the
     * requested monetization types. The item-level check guards against TMDB ignoring the
     * monetization parameter, which would otherwise classify every provider into every type.
     */
    private suspend fun probeProviderOffer(
        apiKey: String,
        language: String,
        mediaType: TmdbCollectionMediaType,
        region: String,
        providerId: Int,
        monetizationTypes: String,
    ): Boolean {
        val body = fetch<TmdbDiscoverResponse>(
            endpoint = "discover/${mediaType.value}",
            apiKey = apiKey,
            query = mapOf(
                "language" to language,
                "page" to "1",
                "with_watch_providers" to providerId.toString(),
                "watch_region" to region,
                "with_watch_monetization_types" to monetizationTypes,
            ),
        ) ?: return false
        if ((body.totalResults ?: 0) <= 0) return false
        val wantedTypes = offerTypesForProbeGroup(monetizationTypes)
        val itemIds = body.results.orEmpty().map { item -> item.id }.filter { it > 0 }.take(5)
        if (itemIds.isEmpty()) return false
        for (itemId in itemIds) {
            val itemProviders = fetchItemWatchProviders(apiKey, mediaType, region, itemId) ?: continue
            if (providerOffersAnyType(itemProviders, providerId, wantedTypes)) return true
        }
        log.w {
            "TMDB probe mismatch provider=$providerId type=$mediaType monetization=$monetizationTypes " +
                "total=${body.totalResults} but no sampled item lists the bucket"
        }
        return false
    }

    private suspend fun fetchItemWatchProviders(
        apiKey: String,
        mediaType: TmdbCollectionMediaType,
        region: String,
        itemId: Int,
    ): List<MetaWatchProvider>? {
        val response = fetch<TmdbWatchProvidersResponse>(
            endpoint = "${mediaType.value}/$itemId/watch/providers",
            apiKey = apiKey,
            query = mapOf("watch_region" to region),
        ) ?: return null
        val regional = response.results?.get(region) ?: return emptyList()
        return buildWatchProviders(regional)
    }

    private suspend fun streamingGenreIds(
        mediaType: TmdbCollectionMediaType,
        language: String,
        genreName: String?,
    ): String? = genreName?.trim()?.takeIf { it.isNotBlank() }?.let { name ->
        val cacheKey = "${mediaType.value}:$language"
        val genresById = streamingGenreIdCache.getOrPut(cacheKey) { genres(mediaType) }
        tmdbGenreIdForName(genresById, name).also { genreId ->
            if (genreId == null) {
                log.w { "Streaming discover genre not found on TMDB: $name" }
            }
        }
    }

    internal fun buildDiscoverQuery(
        source: CollectionSource,
        sourceType: TmdbCollectionSourceType,
        mediaType: TmdbCollectionMediaType,
        language: String,
        page: Int,
        filters: TmdbCollectionFilters,
    ): Map<String, String> {
        val sortBy = when (mediaType) {
            TmdbCollectionMediaType.MOVIE -> movieSort(source.sortBy)
            TmdbCollectionMediaType.TV -> tvSort(source.sortBy)
        }
        return buildMap {
            put("language", language)
            put("page", page.toString())
            put("sort_by", sortBy)
            val companyId = source.tmdbId?.toString().takeIf { sourceType == TmdbCollectionSourceType.COMPANY }
            val networkId = source.tmdbId?.toString().takeIf { sourceType == TmdbCollectionSourceType.NETWORK }
            putIfNotBlank("with_companies", companyId ?: filters.withCompanies)
            putIfNotBlank("without_companies", filters.withoutCompanies)
            putIfNotBlank("with_networks", networkId ?: filters.withNetworks)
            putIfNotBlank("with_genres", filters.withGenres)
            putIfNotBlank("without_genres", filters.withoutGenres)
            putIfNotBlank("vote_count.gte", filters.voteCountGte?.toString())
            putIfNotBlank("vote_average.gte", filters.voteAverageGte?.toString())
            putIfNotBlank("vote_average.lte", filters.voteAverageLte?.toString())
            putIfNotBlank("with_original_language", filters.withOriginalLanguage)
            putIfNotBlank("with_origin_country", filters.withOriginCountry)
            putIfNotBlank("with_keywords", filters.withKeywords)
            putIfNotBlank("without_keywords", filters.withoutKeywords)
            val withWatchProviders = filters.withWatchProviders?.takeIf { it.isNotBlank() }
            val withoutWatchProviders = filters.withoutWatchProviders?.takeIf { it.isNotBlank() }
            if (withWatchProviders != null || withoutWatchProviders != null) {
                putIfNotBlank("with_watch_providers", withWatchProviders)
                putIfNotBlank("without_watch_providers", withoutWatchProviders)
                put("watch_region", filters.watchRegion?.takeIf { it.isNotBlank() } ?: "US")
                if (withWatchProviders != null) {
                    put("with_watch_monetization_types", "flatrate|free|ads|rent|buy")
                }
            }
            putIfNotBlank("year", filters.year?.takeIf { mediaType == TmdbCollectionMediaType.MOVIE }?.toString())
            putIfNotBlank("first_air_date_year", filters.year?.takeIf { mediaType == TmdbCollectionMediaType.TV }?.toString())
            putIfNotBlank(
                if (mediaType == TmdbCollectionMediaType.MOVIE) "primary_release_date.gte" else "first_air_date.gte",
                filters.releaseDateGte,
            )
            putIfNotBlank(
                if (mediaType == TmdbCollectionMediaType.MOVIE) "primary_release_date.lte" else "first_air_date.lte",
                filters.releaseDateLte,
            )
        }
    }

    private suspend inline fun <reified T> fetch(
        endpoint: String,
        apiKey: String,
        query: Map<String, String> = emptyMap(),
    ): T? {
        val url = buildTmdbUrl(endpoint = endpoint, apiKey = apiKey, query = query)
        // httpGetText is a blocking OkHttp execute() with 60s socket timeouts; bound the
        // coroutine wait so a stalled TMDB response settles as a failure instead of hanging,
        // and cap concurrent blocking calls so derivation cannot starve IO threads.
        val text = runCatching {
            tmdbFetchGate.withPermit {
                withTimeoutOrNull(TMDB_FETCH_TIMEOUT_MS) { httpGetText(url) }
            }
        }.onFailure { error -> log.w(error) { "TMDB source request failed for $endpoint" } }
            .getOrNull() ?: return null
        return runCatching {
            json.decodeFromString<T>(text)
        }.onFailure { error ->
            log.w(error) { "TMDB source request failed for $endpoint" }
        }.getOrNull()
    }

    private fun List<MetaPreview>.sortedFor(sortBy: String?): List<MetaPreview> =
        when (sortBy) {
            TmdbCollectionSort.ORIGINAL.value -> this
            TmdbCollectionSort.VOTE_AVERAGE_DESC.value -> sortedWith(
                compareByDescending<MetaPreview> { it.imdbRating?.toDoubleOrNull() ?: -1.0 }
                    .thenByDescending { it.rawReleaseDate ?: it.releaseInfo.orEmpty() },
            )
            TmdbCollectionSort.VOTE_COUNT_DESC.value -> sortedByDescending { it.voteCount ?: 0 }
            TmdbCollectionSort.RELEASE_DATE_DESC.value,
            TmdbCollectionSort.FIRST_AIR_DATE_DESC.value -> sortedByDescending { it.rawReleaseDate ?: it.releaseInfo.orEmpty() }
            TmdbCollectionSort.POPULAR_DESC.value,
            null,
            "" -> this
            else -> this
        }

    private fun TmdbListItem.toPreview(): MetaPreview? {
        val media = mediaType?.lowercase()
        val contentType = if (media == "tv") TmdbCollectionMediaType.TV else TmdbCollectionMediaType.MOVIE
        return toPreview(contentType)
    }

    private fun TmdbListItem.toPreview(mediaType: TmdbCollectionMediaType): MetaPreview? {
        val title = title?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: originalTitle?.takeIf { it.isNotBlank() }
            ?: originalName?.takeIf { it.isNotBlank() }
            ?: return null
        return MetaPreview(
            id = "tmdb:$id",
            type = if (mediaType == TmdbCollectionMediaType.TV) "series" else "movie",
            name = title,
            poster = imageUrl(posterPath, "w500") ?: imageUrl(backdropPath, "w780"),
            banner = imageUrl(backdropPath, "w1280"),
            posterShape = PosterShape.Poster,
            description = overview?.takeIf { it.isNotBlank() },
            releaseInfo = when (mediaType) {
                TmdbCollectionMediaType.MOVIE -> releaseDate?.take(4)
                TmdbCollectionMediaType.TV -> firstAirDate?.take(4)
            },
            rawReleaseDate = when (mediaType) {
                TmdbCollectionMediaType.MOVIE -> releaseDate
                TmdbCollectionMediaType.TV -> firstAirDate
            },
            popularity = popularity,
            voteCount = voteCount,
            imdbRating = voteAverage?.let { ((it * 10).roundToInt() / 10.0).toString() },
        )
    }

    private fun TmdbCollectionPart.toPreview(mediaType: TmdbCollectionMediaType): MetaPreview? {
        val title = title?.takeIf { it.isNotBlank() } ?: return null
        return MetaPreview(
            id = "tmdb:$id",
            type = if (mediaType == TmdbCollectionMediaType.TV) "series" else "movie",
            name = title,
            poster = imageUrl(posterPath, "w500") ?: imageUrl(backdropPath, "w780"),
            banner = imageUrl(backdropPath, "w1280"),
            posterShape = PosterShape.Poster,
            description = overview?.takeIf { it.isNotBlank() },
            releaseInfo = releaseDate?.take(4),
            rawReleaseDate = releaseDate,
            popularity = popularity,
            voteCount = voteCount,
            imdbRating = voteAverage?.let { ((it * 10).roundToInt() / 10.0).toString() },
        )
    }

    private fun TmdbPersonCreditCast.toPreview(mediaType: TmdbCollectionMediaType): MetaPreview? {
        if (!matchesMediaType(mediaType, this.mediaType)) return null
        val title = title?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: originalTitle?.takeIf { it.isNotBlank() }
            ?: originalName?.takeIf { it.isNotBlank() }
            ?: return null
        return MetaPreview(
            id = "tmdb:$id",
            type = if (mediaType == TmdbCollectionMediaType.TV) "series" else "movie",
            name = title,
            poster = imageUrl(posterPath, "w500") ?: imageUrl(backdropPath, "w780"),
            banner = imageUrl(backdropPath, "w1280"),
            posterShape = PosterShape.Poster,
            description = overview?.takeIf { it.isNotBlank() },
            releaseInfo = when (mediaType) {
                TmdbCollectionMediaType.MOVIE -> releaseDate?.take(4)
                TmdbCollectionMediaType.TV -> firstAirDate?.take(4)
            },
            rawReleaseDate = when (mediaType) {
                TmdbCollectionMediaType.MOVIE -> releaseDate
                TmdbCollectionMediaType.TV -> firstAirDate
            },
            popularity = popularity,
            voteCount = voteCount,
            imdbRating = voteAverage?.let { ((it * 10).roundToInt() / 10.0).toString() },
        )
    }

    private fun TmdbPersonCreditCrew.toPreview(mediaType: TmdbCollectionMediaType): MetaPreview? {
        if (!matchesMediaType(mediaType, this.mediaType)) return null
        val title = title?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: originalTitle?.takeIf { it.isNotBlank() }
            ?: originalName?.takeIf { it.isNotBlank() }
            ?: return null
        return MetaPreview(
            id = "tmdb:$id",
            type = if (mediaType == TmdbCollectionMediaType.TV) "series" else "movie",
            name = title,
            poster = imageUrl(posterPath, "w500") ?: imageUrl(backdropPath, "w780"),
            banner = imageUrl(backdropPath, "w1280"),
            posterShape = PosterShape.Poster,
            description = overview?.takeIf { it.isNotBlank() },
            releaseInfo = when (mediaType) {
                TmdbCollectionMediaType.MOVIE -> releaseDate?.take(4)
                TmdbCollectionMediaType.TV -> firstAirDate?.take(4)
            },
            rawReleaseDate = when (mediaType) {
                TmdbCollectionMediaType.MOVIE -> releaseDate
                TmdbCollectionMediaType.TV -> firstAirDate
            },
            popularity = popularity,
            voteCount = voteCount,
            imdbRating = voteAverage?.let { ((it * 10).roundToInt() / 10.0).toString() },
        )
    }

    private fun CollectionSource.tmdbType(): TmdbCollectionSourceType =
        tmdbSourceType
            ?.let { raw -> runCatching { TmdbCollectionSourceType.valueOf(raw.uppercase()) }.getOrNull() }
            ?: TmdbCollectionSourceType.DISCOVER

    private fun CollectionSource.tmdbMediaType(): TmdbCollectionMediaType =
        TmdbCollectionMediaType.fromString(mediaType)

    private fun matchesMediaType(expected: TmdbCollectionMediaType, actual: String?): Boolean =
        when (expected) {
            TmdbCollectionMediaType.MOVIE -> actual == "movie"
            TmdbCollectionMediaType.TV -> actual == "tv"
        }

    private fun company(title: String, id: Int) = CollectionSource(
        provider = "tmdb",
        tmdbSourceType = TmdbCollectionSourceType.COMPANY.name,
        title = title,
        tmdbId = id,
        mediaType = TmdbCollectionMediaType.MOVIE.name,
        sortBy = TmdbCollectionSort.POPULAR_DESC.value,
    )

    private fun network(title: String, id: Int) = CollectionSource(
        provider = "tmdb",
        tmdbSourceType = TmdbCollectionSourceType.NETWORK.name,
        title = title,
        tmdbId = id,
        mediaType = TmdbCollectionMediaType.TV.name,
        sortBy = TmdbCollectionSort.POPULAR_DESC.value,
    )

    private fun movieSort(sortBy: String?): String =
        when (sortBy) {
            TmdbCollectionSort.FIRST_AIR_DATE_DESC.value -> TmdbCollectionSort.RELEASE_DATE_DESC.value
            TmdbCollectionSort.ORIGINAL.value -> TmdbCollectionSort.POPULAR_DESC.value
            TmdbCollectionSort.VOTE_COUNT_DESC.value -> TmdbCollectionSort.VOTE_COUNT_DESC.value
            null, "" -> TmdbCollectionSort.POPULAR_DESC.value
            else -> sortBy
        }

    private fun tvSort(sortBy: String?): String =
        when (sortBy) {
            TmdbCollectionSort.RELEASE_DATE_DESC.value -> TmdbCollectionSort.FIRST_AIR_DATE_DESC.value
            TmdbCollectionSort.ORIGINAL.value -> TmdbCollectionSort.POPULAR_DESC.value
            TmdbCollectionSort.VOTE_COUNT_DESC.value -> TmdbCollectionSort.VOTE_COUNT_DESC.value
            null, "" -> TmdbCollectionSort.POPULAR_DESC.value
            else -> sortBy
        }
}

private const val TMDB_FETCH_TIMEOUT_MS = 25_000L
private const val CLASSIFICATION_PERSIST_EVERY = 25

/** Whether [providers] lists [providerId] under any of the [wantedTypes] offer buckets. */
internal fun providerOffersAnyType(
    providers: List<MetaWatchProvider>,
    providerId: Int,
    wantedTypes: Set<WatchProviderAccessType>,
): Boolean =
    providers.any { provider ->
        provider.id == providerId && provider.accessTypes.any { accessType -> accessType in wantedTypes }
    }

private fun offerTypesForProbeGroup(monetizationTypes: String): Set<WatchProviderAccessType> =
    when (monetizationTypes) {
        "flatrate" -> setOf(WatchProviderAccessType.SUBSCRIPTION)
        "free|ads" -> setOf(WatchProviderAccessType.FREE, WatchProviderAccessType.ADS)
        else -> setOf(WatchProviderAccessType.RENT, WatchProviderAccessType.BUY)
    }

/** Case-insensitive lookup of a TMDB genre name in an ID→name genre list. */
internal fun tmdbGenreIdForName(genresById: Map<Int, String>, name: String): String? {
    val normalizedName = name.trim().lowercase()
    if (normalizedName.isEmpty()) return null
    return genresById.entries
        .firstOrNull { (_, genreLabel) -> genreLabel.trim().lowercase() == normalizedName }
        ?.key
        ?.toString()
}

/** Epoch days for an ISO `yyyy-MM-dd` date; null when the input is not a valid date. */
internal fun isoEpochDays(isoDate: String): Long? {
    val parts = isoDate.split('-')
    if (parts.size != 3) return null
    val year = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null
    if (month !in 1..12 || day !in 1..31) return null

    val yearAdjusted = if (month <= 2) year - 1 else year
    val era = yearAdjusted.floorDiv(400)
    val yearOfEra = yearAdjusted - era * 400
    val monthPrime = if (month > 2) month - 3 else month + 9
    val dayOfYear = (153 * monthPrime + 2) / 5 + day - 1
    val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
    return era * 146097L + dayOfEra - 719468L
}

private fun MutableMap<String, String>.putIfNotBlank(key: String, value: String?) {
    if (!value.isNullOrBlank()) {
        put(key, value)
    }
}

private fun imageUrl(path: String?, size: String): String? {
    val clean = path?.takeIf { it.isNotBlank() } ?: return null
    return "https://image.tmdb.org/t/p/$size$clean"
}

@Serializable
private data class TmdbListResponse(
    val name: String? = null,
    val page: Int? = null,
    @SerialName("total_pages") val totalPages: Int? = null,
    val items: List<TmdbListItem>? = null,
)

@Serializable
private data class TmdbCollectionResponse(
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val parts: List<TmdbCollectionPart>? = null,
)

@Serializable
private data class TmdbDiscoverResponse(
    val page: Int? = null,
    @SerialName("total_pages") val totalPages: Int? = null,
    @SerialName("total_results") val totalResults: Int? = null,
    val results: List<TmdbListItem>? = null,
)

@Serializable
private data class TmdbCompanyResponse(
    val name: String? = null,
    @SerialName("logo_path") val logoPath: String? = null,
)

@Serializable
private data class TmdbNetworkResponse(
    val name: String? = null,
    @SerialName("logo_path") val logoPath: String? = null,
)

@Serializable
private data class TmdbPersonResponse(
    val name: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
)

@Serializable
data class TmdbCompanySearchResult(
    val id: Int,
    val name: String? = null,
    @SerialName("origin_country") val originCountry: String? = null,
)

@Serializable
private data class TmdbCompanySearchResponse(
    val results: List<TmdbCompanySearchResult>? = null,
)

@Serializable
data class TmdbCollectionSearchResult(
    val id: Int,
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
)

@Serializable
private data class TmdbCollectionSearchResponse(
    val results: List<TmdbCollectionSearchResult>? = null,
)

@Serializable
private data class TmdbGenreResponse(
    val genres: List<TmdbGenreItem>? = null,
)

@Serializable
private data class TmdbGenreItem(
    val id: Int,
    val name: String,
)

@Serializable
private data class TmdbPersonCreditsResponse(
    val cast: List<TmdbPersonCreditCast>? = null,
    val crew: List<TmdbPersonCreditCrew>? = null,
)

@Serializable
private data class TmdbPersonCreditCast(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val popularity: Double? = null,
)

@Serializable
private data class TmdbPersonCreditCrew(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val job: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val popularity: Double? = null,
)

@Serializable
private data class TmdbListItem(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val popularity: Double? = null,
)

@Serializable
private data class TmdbCollectionPart(
    val id: Int,
    val title: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val popularity: Double? = null,
)
