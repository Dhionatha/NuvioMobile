package com.nuvio.app.features.search

import com.nuvio.app.features.addons.AddonCatalog
import com.nuvio.app.features.addons.AddonExtraProperty
import com.nuvio.app.features.addons.AddonManifest
import com.nuvio.app.features.addons.AddonResource
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.collection.StreamingOfferFilter
import com.nuvio.app.features.collection.TmdbCollectionMediaType
import com.nuvio.app.features.settings.StreamingServicesLayout
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StreamingProviderFilterTest {

    // Streaming filters now also require TMDB enrichment to be enabled.
    @BeforeTest
    fun enableTmdbEnrichment() {
        TmdbSettingsRepository.setEnabled(true)
        ThemeSettingsRepository.setStreamingServicesMasterEnabled(true)
    }

    @AfterTest
    fun disableTmdbEnrichment() {
        TmdbSettingsRepository.setEnabled(false)
        ThemeSettingsRepository.setStreamingServicesMasterEnabled(false)
    }

    @Test
    fun `toggle and clear update the discover streaming selection`() {
        try {
            SearchRepository.reset()

            SearchRepository.toggleStreamingProvider(8)
            assertEquals(setOf(8), SearchRepository.discoverUiState.value.selectedStreamingProviders)

            SearchRepository.toggleStreamingProvider(531)
            assertEquals(setOf(8, 531), SearchRepository.discoverUiState.value.selectedStreamingProviders)

            SearchRepository.toggleStreamingProvider(8)
            assertEquals(setOf(531), SearchRepository.discoverUiState.value.selectedStreamingProviders)

            SearchRepository.clearStreamingProviders()
            assertTrue(SearchRepository.discoverUiState.value.selectedStreamingProviders.isEmpty())
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `offer filter selection is reflected in discover state`() {
        try {
            SearchRepository.reset()

            SearchRepository.toggleMyStreamingService(8)
            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.MY_SERVICES)
            assertEquals(
                StreamingOfferFilter.MY_SERVICES,
                SearchRepository.discoverUiState.value.streamingOfferFilter,
            )

            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.ALL)
            assertEquals(
                StreamingOfferFilter.ALL,
                SearchRepository.discoverUiState.value.streamingOfferFilter,
            )
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `my services toggle updates state and emptying them resets the my services facet`() {
        try {
            SearchRepository.reset()

            SearchRepository.toggleMyStreamingService(8)
            assertEquals(setOf(8), SearchRepository.myStreamingServices.value)
            assertEquals(setOf(8), SearchRepository.discoverUiState.value.myStreamingProviders)

            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.MY_SERVICES)
            assertEquals(
                StreamingOfferFilter.MY_SERVICES,
                SearchRepository.discoverUiState.value.streamingOfferFilter,
            )

            SearchRepository.toggleMyStreamingService(8)
            assertTrue(SearchRepository.myStreamingServices.value.isEmpty())
            assertEquals(
                StreamingOfferFilter.ALL,
                SearchRepository.discoverUiState.value.streamingOfferFilter,
            )
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `streaming selection does not seed my services`() {
        try {
            SearchRepository.reset()

            SearchRepository.toggleStreamingProvider(8)

            assertTrue(SearchRepository.myStreamingServices.value.isEmpty())
            assertTrue(SearchRepository.discoverUiState.value.myStreamingProviders.isEmpty())
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `classified facet selection is kept in discover state`() {
        try {
            SearchRepository.reset()

            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.SUBSCRIPTION)

            assertEquals(
                StreamingOfferFilter.SUBSCRIPTION,
                SearchRepository.discoverUiState.value.streamingOfferFilter,
            )
            assertTrue(SearchRepository.discoverUiState.value.streamingServicesEnabled)
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `streaming disabled gate blocks tmdb discover activation`() {
        assertEquals(
            null,
            resolveStreamingDiscoverMediaType(
                selectedType = "movie",
                isServerCatalog = false,
                providerIds = setOf(8),
                offerFilter = StreamingOfferFilter.ALL,
                streamingEngaged = true,
                streamingEnabled = false,
            ),
        )
    }

    @Test
    fun `reselecting same catalog while streaming filter is active clears the filter`() {
        val addon = ManagedAddon(
            manifestUrl = "https://example.com/manifest.json",
            manifest = AddonManifest(
                id = "testaddon",
                name = "Test",
                description = "",
                version = "1.0.0",
                resources = listOf(AddonResource(name = "catalog", types = listOf("movie"))),
                types = listOf("movie"),
                catalogs = listOf(
                    AddonCatalog(
                        type = "movie",
                        id = "cat1",
                        name = "Catalog One",
                        extra = listOf(
                            AddonExtraProperty(
                                name = "genre",
                                options = listOf("Action", "Drama"),
                            ),
                        ),
                    ),
                ),
                transportUrl = "https://example.com/",
            ),
        )

        try {
            SearchRepository.reset()
            SearchRepository.refreshDiscover(addons = listOf(addon))
            val catalogKey = SearchRepository.discoverUiState.value.selectedCatalogKey
            assertEquals("testaddon:movie:cat1", catalogKey)
            assertTrue(!SearchRepository.discoverUiState.value.isTmdbDiscoverActive)

            SearchRepository.toggleStreamingProvider(8)
            assertEquals(setOf(8), SearchRepository.discoverUiState.value.selectedStreamingProviders)
            assertTrue(SearchRepository.discoverUiState.value.isTmdbDiscoverActive)

            SearchRepository.selectDiscoverCatalog(requireNotNull(catalogKey))

            assertTrue(SearchRepository.discoverUiState.value.selectedStreamingProviders.isEmpty())
            assertEquals(
                StreamingOfferFilter.ALL,
                SearchRepository.discoverUiState.value.streamingOfferFilter,
            )
            assertTrue(!SearchRepository.discoverUiState.value.isTmdbDiscoverActive)
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `offer facet selection is remembered when returning to the facet`() {
        try {
            SearchRepository.reset()

            SearchRepository.toggleMyStreamingService(8)
            SearchRepository.toggleStreamingProvider(8)
            assertEquals(setOf(8), SearchRepository.discoverUiState.value.selectedStreamingProviders)

            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.SUBSCRIPTION)
            assertTrue(SearchRepository.discoverUiState.value.selectedStreamingProviders.isEmpty())

            SearchRepository.toggleStreamingProvider(337)
            assertEquals(setOf(337), SearchRepository.discoverUiState.value.selectedStreamingProviders)

            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.ALL)
            assertEquals(setOf(8), SearchRepository.discoverUiState.value.selectedStreamingProviders)

            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.SUBSCRIPTION)
            assertEquals(setOf(337), SearchRepository.discoverUiState.value.selectedStreamingProviders)

            // Clearing only affects the current facet.
            SearchRepository.clearStreamingProviders()
            assertTrue(SearchRepository.discoverUiState.value.selectedStreamingProviders.isEmpty())

            SearchRepository.setStreamingOfferFilter(StreamingOfferFilter.ALL)
            assertEquals(setOf(8), SearchRepository.discoverUiState.value.selectedStreamingProviders)
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `streaming selections by facet encode and decode round trip`() {
        val selections = mapOf(
            StreamingOfferFilter.ALL to setOf(8, 337),
            StreamingOfferFilter.SUBSCRIPTION to setOf(8),
        )

        assertEquals(
            selections,
            decodeStreamingSelectionsByFacet(encodeStreamingSelectionsByFacet(selections)),
        )
        assertEquals(emptyMap(), decodeStreamingSelectionsByFacet(null))
        assertEquals(emptyMap(), decodeStreamingSelectionsByFacet("garbage;NOPE=1"))
    }

    @Test
    fun `engaged streaming mode activates tmdb discover without selection`() {
        assertEquals(
            TmdbCollectionMediaType.MOVIE,
            resolveStreamingDiscoverMediaType(
                selectedType = "movie",
                isServerCatalog = false,
                providerIds = emptySet(),
                offerFilter = StreamingOfferFilter.ALL,
                streamingEngaged = true,
            ),
        )
        assertEquals(
            null,
            resolveStreamingDiscoverMediaType(
                selectedType = "movie",
                isServerCatalog = true,
                providerIds = emptySet(),
                offerFilter = StreamingOfferFilter.ALL,
                streamingEngaged = true,
            ),
        )
    }

    @Test
    fun `my services facet narrows the selection to my services`() {
        val mine = setOf(8, 531)

        assertEquals(
            mine,
            effectiveStreamingProviderIds(
                offerFilter = StreamingOfferFilter.MY_SERVICES,
                selectedProviders = emptySet(),
                myServices = mine,
            ),
        )
        assertEquals(
            mine,
            effectiveStreamingProviderIds(
                offerFilter = StreamingOfferFilter.MY_SERVICES,
                selectedProviders = setOf(337),
                myServices = mine,
            ),
        )
        assertEquals(
            setOf(8),
            effectiveStreamingProviderIds(
                offerFilter = StreamingOfferFilter.MY_SERVICES,
                selectedProviders = setOf(8, 337),
                myServices = mine,
            ),
        )
        assertEquals(
            setOf(337),
            effectiveStreamingProviderIds(
                offerFilter = StreamingOfferFilter.SUBSCRIPTION,
                selectedProviders = setOf(337),
                myServices = mine,
            ),
        )
    }

    @Test
    fun `streaming catalog entry engages tmdb discover`() {
        val addon = ManagedAddon(
            manifestUrl = "https://example.com/manifest.json",
            manifest = AddonManifest(
                id = "testaddon",
                name = "Test",
                description = "",
                version = "1.0.0",
                resources = listOf(AddonResource(name = "catalog", types = listOf("movie"))),
                types = listOf("movie"),
                catalogs = listOf(
                    AddonCatalog(
                        type = "movie",
                        id = "cat1",
                        name = "Catalog One",
                        extra = listOf(
                            AddonExtraProperty(
                                name = "genre",
                                options = listOf("Action", "Drama"),
                            ),
                        ),
                    ),
                ),
                transportUrl = "https://example.com/",
            ),
        )

        try {
            SearchRepository.reset()
            SearchRepository.refreshDiscover(addons = listOf(addon))
            assertTrue(!SearchRepository.discoverUiState.value.isTmdbDiscoverActive)

            SearchRepository.selectDiscoverCatalog(STREAMING_CATALOG_KEY)

            assertTrue(SearchRepository.discoverUiState.value.isTmdbDiscoverActive)
        } finally {
            SearchRepository.reset()
        }
    }

    @Test
    fun `streaming services layout defaults to sheet`() {
        assertEquals(StreamingServicesLayout.SHEET, StreamingServicesLayout.fromKey(null))
        assertEquals(StreamingServicesLayout.SHEET, StreamingServicesLayout.fromKey("sheet"))
        assertEquals(StreamingServicesLayout.RAIL, StreamingServicesLayout.fromKey("rail"))
    }

    @Test
    fun `media type for discover type maps tabs including anime`() {
        assertEquals(TmdbCollectionMediaType.MOVIE, mediaTypeForDiscoverType("movie"))
        assertEquals(TmdbCollectionMediaType.TV, mediaTypeForDiscoverType("series"))
        assertEquals(TmdbCollectionMediaType.TV, mediaTypeForDiscoverType("tv"))
        assertEquals(TmdbCollectionMediaType.TV, mediaTypeForDiscoverType("anime"))
        assertEquals(TmdbCollectionMediaType.TV, mediaTypeForDiscoverType(" Anime "))
        assertEquals(null, mediaTypeForDiscoverType("channel"))
        assertEquals(null, mediaTypeForDiscoverType(null))
    }

    @Test
    fun `tmdb discover activates by selected type with providers or offer facet`() {
        assertEquals(
            TmdbCollectionMediaType.MOVIE,
            resolveStreamingDiscoverMediaType(
                selectedType = "movie",
                isServerCatalog = false,
                providerIds = setOf(8),
                offerFilter = StreamingOfferFilter.ALL,
            ),
        )
        assertEquals(
            TmdbCollectionMediaType.TV,
            resolveStreamingDiscoverMediaType(
                selectedType = "series",
                isServerCatalog = false,
                providerIds = emptySet(),
                offerFilter = StreamingOfferFilter.SUBSCRIPTION,
            ),
        )
        assertEquals(
            TmdbCollectionMediaType.TV,
            resolveStreamingDiscoverMediaType(
                selectedType = "anime",
                isServerCatalog = false,
                providerIds = setOf(2),
                offerFilter = StreamingOfferFilter.ALL,
            ),
        )
    }

    @Test
    fun `tmdb discover stays off without selection on server catalogs and other types`() {
        assertNull(
            resolveStreamingDiscoverMediaType(
                selectedType = "movie",
                isServerCatalog = false,
                providerIds = emptySet(),
                offerFilter = StreamingOfferFilter.ALL,
            ),
        )
        assertNull(
            resolveStreamingDiscoverMediaType(
                selectedType = "series",
                isServerCatalog = true,
                providerIds = setOf(8),
                offerFilter = StreamingOfferFilter.ALL,
            ),
        )
        assertNull(
            resolveStreamingDiscoverMediaType(
                selectedType = "channel",
                isServerCatalog = false,
                providerIds = setOf(8),
                offerFilter = StreamingOfferFilter.ALL,
            ),
        )
        assertNull(
            resolveStreamingDiscoverMediaType(
                selectedType = null,
                isServerCatalog = false,
                providerIds = setOf(8),
                offerFilter = StreamingOfferFilter.ALL,
            ),
        )
    }
}
