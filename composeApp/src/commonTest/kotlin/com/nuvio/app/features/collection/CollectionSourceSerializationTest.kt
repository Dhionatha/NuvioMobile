package com.nuvio.app.features.collection

import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.details.WatchProviderAccessType
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CollectionSourceSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    @Test
    fun traktSourceRoundTripsWithPublicListShape() {
        val collection = Collection(
            id = "collection-1",
            title = "Favorites",
            folders = listOf(
                CollectionFolder(
                    id = "folder-1",
                    title = "Lists",
                    sources = listOf(
                        CollectionSource(
                            provider = "trakt",
                            title = "Criterion Movies",
                            traktListId = 123456L,
                            mediaType = TmdbCollectionMediaType.MOVIE.name,
                            sortBy = TraktListSort.ADDED.value,
                            sortHow = TraktSortHow.DESC.value,
                        ),
                    ),
                ),
            ),
        )

        val encoded = json.encodeToString(listOf(collection))
        assertTrue(encoded.contains(""""provider":"trakt""""))
        assertTrue(encoded.contains(""""traktListId":123456"""))
        assertTrue(encoded.contains(""""sortHow":"desc""""))

        val decoded = json.decodeFromString<List<Collection>>(encoded)
        val source = decoded.single().folders.single().resolvedSources.single()
        assertTrue(source.isTrakt)
        assertEquals(123456L, source.traktListId)
        assertEquals(TmdbCollectionMediaType.MOVIE.name, source.mediaType)
        assertEquals(TraktListSort.ADDED.value, source.sortBy)
        assertEquals(TraktSortHow.DESC.value, source.sortHow)
    }

    @Test
    fun tmdbExclusionFiltersRoundTripAndBuildDiscoverQuery() {
        val filters = TmdbCollectionFilters(
            withoutGenres = "16",
            withoutKeywords = "9715|818",
            withoutCompanies = "420",
            withoutWatchProviders = "8|337",
        )
        val collection = Collection(
            id = "collection-1",
            title = "Live Action",
            folders = listOf(
                CollectionFolder(
                    id = "folder-1",
                    title = "Movies",
                    sources = listOf(
                        CollectionSource(
                            provider = "tmdb",
                            tmdbSourceType = TmdbCollectionSourceType.DISCOVER.name,
                            title = "Without Animation",
                            mediaType = TmdbCollectionMediaType.MOVIE.name,
                            filters = filters,
                        ),
                    ),
                ),
            ),
        )

        val encoded = json.encodeToString(listOf(collection))
        val decodedSource = json.decodeFromString<List<Collection>>(encoded)
            .single()
            .folders
            .single()
            .resolvedSources
            .single()
        assertEquals(filters, decodedSource.filters)

        val query = TmdbCollectionSourceResolver.buildDiscoverQuery(
            source = decodedSource,
            sourceType = TmdbCollectionSourceType.DISCOVER,
            mediaType = TmdbCollectionMediaType.MOVIE,
            language = "en-US",
            page = 1,
            filters = decodedSource.filters ?: TmdbCollectionFilters(),
        )
        assertEquals("16", query["without_genres"])
        assertEquals("9715|818", query["without_keywords"])
        assertEquals("420", query["without_companies"])
        assertEquals("8|337", query["without_watch_providers"])
        assertEquals("US", query["watch_region"])
        assertFalse("with_watch_monetization_types" in query)
    }

    @Test
    fun streamingOfferFilterMapsToMonetizationTypes() {
        assertEquals("flatrate|free|ads|rent|buy", streamingMonetizationTypes(StreamingOfferFilter.ALL))
        assertEquals("flatrate|free|ads", streamingMonetizationTypes(StreamingOfferFilter.MY_SERVICES))
        assertEquals("flatrate|free|ads", streamingMonetizationTypes(StreamingOfferFilter.SUBSCRIPTION))
        assertEquals("rent|buy", streamingMonetizationTypes(StreamingOfferFilter.RENT_BUY))
        assertEquals("free|ads", streamingMonetizationTypes(StreamingOfferFilter.FREE))
    }

    @Test
    fun providerClassificationScopesRailByOfferFacet() {
        val myServices = setOf(8, 531)
        val subscription = setOf(8, 337, 531)
        val free = setOf(73)
        val rentBuy = setOf(2, 10)

        fun visible(
            offer: StreamingOfferFilter,
            providerId: Int,
            typeProviderIds: Set<Int> = emptySet(),
        ): Boolean = providerVisibleForFacet(
            offer = offer,
            providerId = providerId,
            myServices = myServices,
            subscriptionIds = subscription,
            freeIds = free,
            rentBuyIds = rentBuy,
            availableProviderIdsForType = typeProviderIds,
        )

        assertFalse(visible(StreamingOfferFilter.ALL, 9999))
        assertTrue(visible(StreamingOfferFilter.ALL, 73))
        assertTrue(visible(StreamingOfferFilter.MY_SERVICES, 8))
        assertFalse(visible(StreamingOfferFilter.MY_SERVICES, 337))
        assertTrue(
            visible(StreamingOfferFilter.MY_SERVICES, 8, typeProviderIds = setOf(8, 337)),
        )
        assertFalse(
            visible(StreamingOfferFilter.MY_SERVICES, 531, typeProviderIds = setOf(8, 337)),
        )
        assertTrue(visible(StreamingOfferFilter.SUBSCRIPTION, 337))
        assertFalse(visible(StreamingOfferFilter.SUBSCRIPTION, 2))
        assertFalse(visible(StreamingOfferFilter.SUBSCRIPTION, 9999))
        assertTrue(visible(StreamingOfferFilter.RENT_BUY, 2))
        assertFalse(visible(StreamingOfferFilter.RENT_BUY, 8))
        assertTrue(visible(StreamingOfferFilter.FREE, 73))
        assertFalse(visible(StreamingOfferFilter.FREE, 8))
    }

    @Test
    fun providerOffersAnyTypeMatchesBucketMembership() {
        val providers = listOf(
            MetaWatchProvider(
                id = 8,
                name = "Netflix",
                accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION),
            ),
            MetaWatchProvider(
                id = 2,
                name = "Apple TV Store",
                accessTypes = listOf(WatchProviderAccessType.RENT, WatchProviderAccessType.BUY),
            ),
        )

        assertTrue(
            providerOffersAnyType(
                providers,
                providerId = 8,
                wantedTypes = setOf(WatchProviderAccessType.SUBSCRIPTION),
            ),
        )
        assertFalse(
            providerOffersAnyType(
                providers,
                providerId = 8,
                wantedTypes = setOf(WatchProviderAccessType.RENT, WatchProviderAccessType.BUY),
            ),
        )
        assertTrue(
            providerOffersAnyType(
                providers,
                providerId = 2,
                wantedTypes = setOf(WatchProviderAccessType.RENT, WatchProviderAccessType.BUY),
            ),
        )
        assertFalse(
            providerOffersAnyType(
                providers,
                providerId = 9999,
                wantedTypes = setOf(WatchProviderAccessType.SUBSCRIPTION),
            ),
        )
    }

    @Test
    fun providerClassificationEncodingRoundTrips() {
        val classification = ProviderOfferClassification(
            region = "BR",
            mediaType = "movie",
            subscriptionIds = setOf(8, 337),
            freeIds = setOf(73),
            rentBuyIds = setOf(2),
            completed = true,
            lastEpochDay = 20_000L,
        )

        val encoded = encodeProviderClassification(classification)

        assertEquals(classification, decodeProviderClassification(encoded, "movie", "BR"))
        assertEquals(null, decodeProviderClassification(encoded, "tv", "BR"))
        assertEquals(null, decodeProviderClassification(encoded, "movie", "US"))
        assertEquals(null, decodeProviderClassification("garbage", "movie", "BR"))
    }

    @Test
    fun providerClassificationDueFollowsInterval() {
        assertFalse(providerClassificationDue(100L, 100L, intervalDays = 1))
        assertTrue(providerClassificationDue(100L, 101L, intervalDays = 1))
        assertFalse(providerClassificationDue(100L, 106L, intervalDays = 7))
        assertTrue(providerClassificationDue(100L, 107L, intervalDays = 7))
        assertTrue(providerClassificationDue(null, 100L, intervalDays = 1))
        assertFalse(providerClassificationDue(0L, 100_000L, intervalDays = 0))
    }

    @Test
    fun isoEpochDaysHandlesLeapYearsAndEpoch() {
        assertEquals(0L, isoEpochDays("1970-01-01"))
        assertEquals(
            45L,
            isoEpochDays("2026-12-18")!! - isoEpochDays("2026-11-03")!!,
        )
        assertEquals(
            15L,
            isoEpochDays("2024-03-15")!! - isoEpochDays("2024-02-29")!!,
        )
        assertEquals(null, isoEpochDays("not-a-date"))
        assertEquals(null, isoEpochDays("2026-13-01"))
    }

    @Test
    fun tmdbGenreIdLookupIgnoresCaseAndSurroundingSpaces() {
        val genres = mapOf(28 to "Action", 18 to "Drama", 878 to "Science Fiction")

        assertEquals("28", tmdbGenreIdForName(genres, " action "))
        assertEquals("878", tmdbGenreIdForName(genres, "SCIENCE FICTION"))
        assertEquals(null, tmdbGenreIdForName(genres, "Comedy"))
        assertEquals(null, tmdbGenreIdForName(genres, "   "))
    }

    @Test
    fun streamingDiscoverQueryIncludesProvidersRegionAndMonetization() {
        val filters = TmdbCollectionFilters(
            withGenres = "28",
            watchRegion = "BR",
            withWatchProviders = "531|8",
        )
        val source = CollectionSource(
            provider = "tmdb",
            tmdbSourceType = TmdbCollectionSourceType.DISCOVER.name,
            mediaType = TmdbCollectionMediaType.MOVIE.name,
            sortBy = TmdbCollectionSort.POPULAR_DESC.value,
            filters = filters,
        )

        val query = TmdbCollectionSourceResolver.buildDiscoverQuery(
            source = source,
            sourceType = TmdbCollectionSourceType.DISCOVER,
            mediaType = TmdbCollectionMediaType.MOVIE,
            language = "pt-BR",
            page = 2,
            filters = filters,
        )

        assertEquals("531|8", query["with_watch_providers"])
        assertEquals("BR", query["watch_region"])
        assertEquals("flatrate|free|ads|rent|buy", query["with_watch_monetization_types"])
        assertEquals("28", query["with_genres"])
        assertEquals("2", query["page"])
    }

    @Test
    fun importedTraktSourceWithoutListIdIsRejected() {
        val payload = """
            [
              {
                "id": "collection-1",
                "title": "Favorites",
                "folders": [
                  {
                    "id": "folder-1",
                    "title": "Lists",
                    "sources": [
                      {
                        "provider": "trakt",
                        "title": "Missing List",
                        "mediaType": "MOVIE",
                        "sortBy": "rank",
                        "sortHow": "asc"
                      }
                    ]
                  }
                ]
              }
            ]
        """.trimIndent()

        val source = json.decodeFromString<List<Collection>>(payload)
            .single()
            .folders
            .single()
            .resolvedSources
            .single()

        assertTrue(source.hasInvalidTraktListId())
    }

    @Test
    fun importModelRejectsDuplicateCollectionIds() {
        val collections = listOf(
            Collection(id = "collection-1", title = "One"),
            Collection(id = "collection-1", title = "Two"),
        )

        assertEquals(
            CollectionImportModelError.DuplicateCollectionId("collection-1"),
            validateImportModel(collections),
        )
    }

    @Test
    fun importModelRejectsDuplicateFolderIdsWithinCollection() {
        val collections = listOf(
            Collection(
                id = "collection-1",
                title = "Favorites",
                folders = listOf(
                    CollectionFolder(id = "folder-1", title = "One"),
                    CollectionFolder(id = "folder-1", title = "Two"),
                ),
            ),
        )

        assertEquals(
            CollectionImportModelError.DuplicateFolderId(
                folderId = "folder-1",
                collectionTitle = "Favorites",
            ),
            validateImportModel(collections),
        )
    }

    @Test
    fun legacyAddonCatalogSourcesRemainCompatible() {
        val payload = """
            [
              {
                "id": "collection-1",
                "title": "Favorites",
                "folders": [
                  {
                    "id": "folder-1",
                    "title": "Movies",
                    "catalogSources": [
                      {
                        "addonId": "addon-1",
                        "type": "movie",
                        "catalogId": "top",
                        "genre": "Action"
                      }
                    ]
                  }
                ]
              }
            ]
        """.trimIndent()

        val collection = json.decodeFromString<List<Collection>>(payload).single()
        val source = collection.folders.single().resolvedSources.single()
        val addonSource = source.addonCatalogSource()

        assertNotNull(addonSource)
        assertEquals("addon-1", addonSource.addonId)
        assertEquals("movie", addonSource.type)
        assertEquals("top", addonSource.catalogId)
        assertEquals("Action", addonSource.genre)
    }

    @Test
    fun sourceKeyPreservationKeepsUnknownTraktFields() {
        val raw = json.parseToJsonElement(
            """
                [
                  {
                    "id": "collection-1",
                    "title": "Favorites",
                    "folders": [
                      {
                        "id": "folder-1",
                        "title": "Lists",
                        "sources": [
                          {
                            "provider": "trakt",
                            "title": "Criterion Movies",
                            "traktListId": 123456,
                            "mediaType": "MOVIE",
                            "sortBy": "rank",
                            "sortHow": "asc",
                            "customField": "keep-me"
                          }
                        ]
                      }
                    ]
                  }
                ]
            """.trimIndent(),
        )
        val collection = Collection(
            id = "collection-1",
            title = "Favorites",
            folders = listOf(
                CollectionFolder(
                    id = "folder-1",
                    title = "Lists",
                    sources = listOf(
                        CollectionSource(
                            provider = "trakt",
                            title = "Criterion Movies",
                            traktListId = 123456L,
                            mediaType = TmdbCollectionMediaType.MOVIE.name,
                            sortBy = TraktListSort.RANK.value,
                            sortHow = TraktSortHow.ASC.value,
                        ),
                    ),
                ),
            ),
        )

        val merged = CollectionJsonPreserver.merge(json, raw, listOf(collection)).toString()
        assertTrue(merged.contains(""""customField":"keep-me""""))
        assertTrue(merged.contains(""""traktListId":123456"""))
    }

    @Test
    fun mobileGifToggleDoesNotEnterCollectionJsonOrOverwriteTvGifToggle() {
        val raw = json.parseToJsonElement(
            """
                [
                  {
                    "id": "collection-1",
                    "title": "Favorites",
                    "folders": [
                      {
                        "id": "folder-1",
                        "title": "Movies",
                        "coverImageUrl": "https://example.com/poster.jpg",
                        "focusGifUrl": "https://example.com/focus.gif",
                        "focusGifEnabled": true
                      }
                    ]
                  }
                ]
            """.trimIndent(),
        )
        val collection = json.decodeFromString<List<Collection>>(raw.toString()).single()
        val mobileDisabled = collection.copy(
            folders = collection.folders.map { folder ->
                folder.copy(mobileFocusGifEnabled = false)
            },
        )

        val merged = CollectionJsonPreserver.merge(json, raw, listOf(mobileDisabled))
        val mergedFolder = merged
            .single()
            .jsonObject["folders"]!!
            .jsonArray
            .single()
            .jsonObject

        assertTrue(mergedFolder["focusGifEnabled"]!!.jsonPrimitive.boolean)
        assertTrue(mergedFolder["mobileFocusGifEnabled"] == null)
    }

    @Test
    fun mobileGifToggleDefaultsIndependentOfTvGifToggle() {
        val payload = """
            [
              {
                "id": "collection-1",
                "title": "Favorites",
                "folders": [
                  {
                    "id": "folder-1",
                    "title": "Movies",
                    "focusGifUrl": "https://example.com/focus.gif",
                    "focusGifEnabled": false
                  }
                ]
              }
            ]
        """.trimIndent()

        val folder = json.decodeFromString<List<Collection>>(payload).single().folders.single()

        assertFalse(folder.focusGifEnabled)
        assertTrue(folder.mobileFocusGifEnabled)
    }
}
