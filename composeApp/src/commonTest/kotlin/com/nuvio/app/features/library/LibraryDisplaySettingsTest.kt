package com.nuvio.app.features.library

import com.nuvio.app.features.collection.StreamingOfferFilter
import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.details.WatchProviderAccessType
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryDisplaySettingsTest {

    @Test
    fun `local default resolves to recently added while remote trackers preserve provider order`() {
        assertEquals(
            LibrarySortOption.ADDED_DESC,
            effectiveLibrarySortOption(LibrarySortOption.DEFAULT, LibrarySourceMode.LOCAL),
        )
        assertEquals(
            LibrarySortOption.DEFAULT,
            effectiveLibrarySortOption(LibrarySortOption.DEFAULT, LibrarySourceMode.TRAKT),
        )
        assertEquals(
            LibrarySortOption.DEFAULT,
            effectiveLibrarySortOption(LibrarySortOption.DEFAULT, LibrarySourceMode.SIMKL),
        )
        assertEquals(
            LibrarySortOption.DEFAULT,
            effectiveLibrarySortOption(LibrarySortOption.DEFAULT, LibrarySourceMode.MDBLIST),
        )

        val input = listOf(
            item("ranked-second", savedAt = 3L, traktRank = 2),
            item("unranked", savedAt = 4L),
            item("ranked-first", savedAt = 1L, traktRank = 1),
            item("ranked-first-newer", savedAt = 2L, traktRank = 1),
        )
        assertEquals(
            listOf("ranked-first-newer", "ranked-first", "ranked-second", "unranked"),
            sortLibraryItems(input, LibrarySortOption.DEFAULT, LibrarySourceMode.TRAKT).map { it.id },
        )
        assertEquals(
            listOf("unranked", "ranked-second", "ranked-first-newer", "ranked-first"),
            sortLibraryItems(input, LibrarySortOption.DEFAULT, LibrarySourceMode.LOCAL).map { it.id },
        )
    }

    @Test
    fun `MDBList provider order follows the saved list order rather than added dates`() {
        val listKey = "mdblist:list:1"
        val items = listOf(
            item("alpha", name = "The Alpha", savedAt = 2L, releaseInfo = "2024").copy(listRanks = mapOf(listKey to 2)),
            item("zulu", name = "Zulu", savedAt = 3L, releaseInfo = "1999").copy(listRanks = mapOf(listKey to 0)),
            item("bravo", name = "Bravo", savedAt = 1L, releaseInfo = "2010").copy(listRanks = mapOf(listKey to 1)),
        )
        val expected = mapOf(
            LibrarySortOption.DEFAULT to listOf("zulu", "bravo", "alpha"),
            LibrarySortOption.ADDED_DESC to listOf("zulu", "alpha", "bravo"),
            LibrarySortOption.ADDED_ASC to listOf("bravo", "alpha", "zulu"),
            LibrarySortOption.RELEASED_DESC to listOf("alpha", "bravo", "zulu"),
            LibrarySortOption.RELEASED_ASC to listOf("zulu", "bravo", "alpha"),
            LibrarySortOption.TITLE_ASC to listOf("alpha", "bravo", "zulu"),
            LibrarySortOption.TITLE_DESC to listOf("zulu", "bravo", "alpha"),
        )
        assertEquals(LibrarySortOption.entries.toSet(), expected.keys)
        for ((option, ids) in expected) {
            assertEquals(ids, sortLibraryItems(items, option, LibrarySourceMode.MDBLIST, listKey).map { it.id }, option.name)
        }
    }

    @Test
    fun `release year sorting keeps items without a year last in both directions`() {
        val items = listOf(
            item("unknown"),
            item("old", releaseInfo = "1994"),
            item("range", releaseInfo = "2008-2013"),
        )
        assertEquals(
            listOf("range", "old", "unknown"),
            sortLibraryItems(items, LibrarySortOption.RELEASED_DESC, LibrarySourceMode.MDBLIST).map { it.id },
        )
        assertEquals(
            listOf("old", "range", "unknown"),
            sortLibraryItems(items, LibrarySortOption.RELEASED_ASC, LibrarySourceMode.MDBLIST).map { it.id },
        )
    }

    @Test
    fun `release sorts are offered only for MDBList and fall back elsewhere`() {
        val released = setOf(LibrarySortOption.RELEASED_DESC, LibrarySortOption.RELEASED_ASC)
        assertEquals(released, availableLibrarySortOptions(LibrarySourceMode.MDBLIST).toSet() intersect released)
        for (source in listOf(LibrarySourceMode.LOCAL, LibrarySourceMode.TRAKT, LibrarySourceMode.SIMKL)) {
            assertEquals(emptySet(), availableLibrarySortOptions(source).toSet() intersect released)
        }
        assertEquals(
            LibrarySortOption.RELEASED_ASC,
            effectiveLibrarySortOption(LibrarySortOption.RELEASED_ASC, LibrarySourceMode.MDBLIST),
        )
        assertEquals(
            LibrarySortOption.DEFAULT,
            effectiveLibrarySortOption(LibrarySortOption.RELEASED_DESC, LibrarySourceMode.TRAKT),
        )
        assertEquals(
            LibrarySortOption.ADDED_DESC,
            effectiveLibrarySortOption(LibrarySortOption.RELEASED_DESC, LibrarySourceMode.LOCAL),
        )
    }

    @Test
    fun `added sorting works in both directions`() {
        val input = listOf(
            item("middle", savedAt = 2L),
            item("oldest", savedAt = 1L),
            item("newest", savedAt = 3L),
        )

        assertEquals(
            listOf("newest", "middle", "oldest"),
            sortLibraryItems(input, LibrarySortOption.ADDED_DESC, LibrarySourceMode.LOCAL).map { it.id },
        )
        assertEquals(
            listOf("oldest", "middle", "newest"),
            sortLibraryItems(input, LibrarySortOption.ADDED_ASC, LibrarySourceMode.TRAKT).map { it.id },
        )
    }

    @Test
    fun `title sorting ignores leading English articles`() {
        val input = listOf(
            item("batman", name = "The Batman"),
            item("arrival", name = "Arrival"),
            item("quiet", name = "A Quiet Place"),
        )

        assertEquals(
            listOf("arrival", "batman", "quiet"),
            sortLibraryItems(input, LibrarySortOption.TITLE_ASC, LibrarySourceMode.LOCAL).map { it.id },
        )
        assertEquals(
            listOf("quiet", "batman", "arrival"),
            sortLibraryItems(input, LibrarySortOption.TITLE_DESC, LibrarySourceMode.LOCAL).map { it.id },
        )
    }

    @Test
    fun `horizontal sections sort independently without changing section order`() {
        val sections = listOf(
            LibrarySection(
                type = "movie",
                displayTitle = "Movies",
                items = listOf(item("z", name = "Zulu"), item("a", name = "Alpha")),
            ),
            LibrarySection(
                type = "series",
                displayTitle = "Series",
                items = listOf(item("y", type = "series", name = "Yellow"), item("b", type = "series", name = "Beta")),
            ),
        )

        val sorted = sortLibrarySections(sections, LibrarySortOption.TITLE_ASC, LibrarySourceMode.LOCAL)

        assertEquals(listOf("movie", "series"), sorted.map { it.type })
        assertEquals(listOf("a", "z"), sorted[0].items.map { it.id })
        assertEquals(listOf("b", "y"), sorted[1].items.map { it.id })
    }

    @Test
    fun `vertical tracker projection selects one list then filters and sorts its items`() {
        val watchlist = LibrarySection(
            type = "watchlist",
            displayTitle = "Watchlist",
            items = listOf(
                item("z", name = "Zulu"),
                item("series", type = "series", name = "Series"),
                item("a", name = "Alpha"),
            ),
        )
        val personal = LibrarySection(
            type = "personal:1",
            displayTitle = "Favorites",
            items = listOf(item("favorite", name = "Favorite")),
        )

        val projection = buildLibraryVerticalProjection(
            sections = listOf(watchlist, personal),
            sourceMode = LibrarySourceMode.TRAKT,
            selectedSectionKey = "missing",
            selectedType = "movie",
            sortOption = LibrarySortOption.TITLE_ASC,
        )

        assertEquals("watchlist", projection.selectedSectionKey)
        assertEquals(listOf("movie", "series"), projection.availableTypes)
        assertEquals("movie", projection.selectedType)
        assertEquals(listOf("a", "z"), projection.entries.map { it.item.id })
        assertEquals(listOf("watchlist", "watchlist"), projection.entries.map { it.section.type })

        val simklProjection = buildLibraryVerticalProjection(
            sections = listOf(watchlist),
            sourceMode = LibrarySourceMode.SIMKL,
            selectedSectionKey = null,
            selectedType = null,
            sortOption = LibrarySortOption.DEFAULT,
        )
        assertEquals(listOf("watchlist"), simklProjection.availableSections.map { it.type })
        assertEquals("watchlist", simklProjection.selectedSectionKey)
    }

    @Test
    fun `vertical projection filters by streaming providers and offer facets`() {
        val netflix = item("a-netflix")
        val rentOnly = item("b-rent")
        val otherService = item("c-other")
        val unknown = item("d-unknown")
        val section = LibrarySection(
            type = "local",
            displayTitle = "Library",
            items = listOf(netflix, rentOnly, otherService, unknown),
        )
        val providersByKey = mapOf(
            libraryDisplayItemKey(netflix) to listOf(
                MetaWatchProvider(8, "Netflix", accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION)),
            ),
            libraryDisplayItemKey(rentOnly) to listOf(
                MetaWatchProvider(8, "Netflix", accessTypes = listOf(WatchProviderAccessType.RENT)),
            ),
            libraryDisplayItemKey(otherService) to listOf(
                MetaWatchProvider(99, "Other", accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION)),
            ),
            // Proven-empty: TMDB answered with zero offers in the region.
            libraryDisplayItemKey(unknown) to emptyList(),
        )
        fun projectionFor(
            selected: Set<Int>,
            offer: StreamingOfferFilter,
            myServices: Set<Int> = emptySet(),
            pendingKeys: Set<String> = emptySet(),
        ) = buildLibraryVerticalProjection(
            sections = listOf(section),
            sourceMode = LibrarySourceMode.LOCAL,
            selectedSectionKey = null,
            selectedType = null,
            sortOption = LibrarySortOption.TITLE_ASC,
            selectedStreamingProviders = selected,
            streamingOfferFilter = offer,
            myStreamingProviders = myServices,
            streamingProvidersByKey = providersByKey,
            streamingPendingKeys = pendingKeys,
        ).entries.map { it.item.id }

        // Settled items without provider data (d-unknown) no longer match once settled.
        assertEquals(listOf("a-netflix", "b-rent"), projectionFor(setOf(8), StreamingOfferFilter.ALL))
        // Pending items stay visible while their providers are being fetched.
        assertEquals(
            listOf("a-netflix", "b-rent", "d-unknown"),
            projectionFor(setOf(8), StreamingOfferFilter.ALL, pendingKeys = setOf(libraryDisplayItemKey(unknown))),
        )
        // Facet-only filtering matches the offer type across every provider.
        assertEquals(listOf("a-netflix", "c-other"), projectionFor(emptySet(), StreamingOfferFilter.SUBSCRIPTION))
        assertEquals(listOf("b-rent"), projectionFor(setOf(8), StreamingOfferFilter.RENT_BUY))
        // My services scopes to the user's services; empty my-services falls back to no filtering.
        assertEquals(listOf("c-other"), projectionFor(emptySet(), StreamingOfferFilter.MY_SERVICES, myServices = setOf(99)))
        assertEquals(
            listOf("a-netflix", "b-rent", "c-other", "d-unknown"),
            projectionFor(emptySet(), StreamingOfferFilter.MY_SERVICES),
        )
    }

    @Test
    fun `vertical type facets follow streaming only after provider data settles`() {
        val netflix = item("a-netflix", releaseInfo = "2020")
        val rentOnly = item("b-rent", releaseInfo = "2020")
        val otherService = item("c-other", releaseInfo = "2019")
        val unknown = item("d-unknown", releaseInfo = "2018")
        val unmatchedSeries = item("e-series", type = "series", releaseInfo = "2019")
        val section = LibrarySection(
            type = "local",
            displayTitle = "Library",
            items = listOf(netflix, rentOnly, otherService, unknown, unmatchedSeries),
        )
        val providersByKey = mapOf(
            libraryDisplayItemKey(netflix) to listOf(
                MetaWatchProvider(8, "Netflix", accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION)),
            ),
            libraryDisplayItemKey(rentOnly) to listOf(
                MetaWatchProvider(8, "Netflix", accessTypes = listOf(WatchProviderAccessType.RENT)),
            ),
            libraryDisplayItemKey(otherService) to listOf(
                MetaWatchProvider(99, "Other", accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION)),
            ),
            libraryDisplayItemKey(unknown) to emptyList(),
            libraryDisplayItemKey(unmatchedSeries) to emptyList(),
        )
        val allKeys = listOf(netflix, rentOnly, otherService, unknown, unmatchedSeries)
            .map(::libraryDisplayItemKey)
            .toSet()
        fun projectionFor(
            pendingKeys: Set<String>,
            selectedType: String? = null,
        ) = buildLibraryVerticalProjection(
            sections = listOf(section),
            sourceMode = LibrarySourceMode.LOCAL,
            selectedSectionKey = null,
            selectedType = selectedType,
            sortOption = LibrarySortOption.TITLE_ASC,
            selectedStreamingProviders = setOf(8),
            streamingOfferFilter = StreamingOfferFilter.ALL,
            streamingProvidersByKey = providersByKey,
            streamingPendingKeys = pendingKeys,
        )

        // While providers are still loading, the type options keep their pre-streaming shape.
        val pending = projectionFor(pendingKeys = allKeys)
        assertEquals(listOf("movie", "series"), pending.availableTypes)
        assertEquals(
            listOf("a-netflix", "b-rent", "c-other", "d-unknown", "e-series"),
            pending.entries.map { it.item.id },
        )

        // Once settled, the type options only advertise types present on the selected service.
        val settled = projectionFor(pendingKeys = emptySet())
        assertEquals(listOf("movie"), settled.availableTypes)
        assertEquals(listOf("a-netflix", "b-rent"), settled.entries.map { it.item.id })

        // A type with no settled match resets to All instead of yielding an empty grid.
        val resetType = projectionFor(pendingKeys = emptySet(), selectedType = "series")
        assertEquals(null, resetType.selectedType)
        assertEquals(listOf("a-netflix", "b-rent"), resetType.entries.map { it.item.id })
    }

    @Test
    fun `engaged Todos hides proven-empty items but never unknown ones`() {
        val netflix = item("a-netflix")
        val provenEmpty = item("b-unreleased")
        val unknown = item("c-unknown")
        val section = LibrarySection(
            type = "local",
            displayTitle = "Library",
            items = listOf(netflix, provenEmpty, unknown),
        )
        // No entry for unknown: no TMDB id / failed fetch settled without proving anything.
        val providersByKey = mapOf(
            libraryDisplayItemKey(netflix) to listOf(
                MetaWatchProvider(8, "Netflix", accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION)),
            ),
            libraryDisplayItemKey(provenEmpty) to emptyList(),
        )
        fun projectionFor(engaged: Boolean, selected: Set<Int> = emptySet()) = buildLibraryVerticalProjection(
            sections = listOf(section),
            sourceMode = LibrarySourceMode.LOCAL,
            selectedSectionKey = null,
            selectedType = null,
            sortOption = LibrarySortOption.TITLE_ASC,
            selectedStreamingProviders = selected,
            streamingOfferFilter = StreamingOfferFilter.ALL,
            streamingEngaged = engaged,
            streamingProvidersByKey = providersByKey,
        ).entries.map { it.item.id }

        // Disengaged Todos is the untouched library: everything shows.
        assertEquals(listOf("a-netflix", "b-unreleased", "c-unknown"), projectionFor(engaged = false))
        // Engaged Todos (no provider picked) means "available somewhere": the proven-empty
        // item leaves the filtered grid, the unknown one stays because nothing was proven.
        assertEquals(listOf("a-netflix", "c-unknown"), projectionFor(engaged = true))
        // With a provider picked, unknown items still stay visible.
        assertEquals(listOf("a-netflix", "c-unknown"), projectionFor(engaged = false, selected = setOf(8)))

        val horizontal = filterLibrarySectionsByStreaming(
            sections = listOf(section),
            selectedProviders = emptySet(),
            offerFilter = StreamingOfferFilter.ALL,
            myServices = emptySet(),
            providersByKey = providersByKey,
            pendingKeys = emptySet(),
            engaged = true,
        )
        assertEquals(listOf("a-netflix", "c-unknown"), horizontal.single().items.map { it.id })
    }

    @Test
    fun `horizontal section streaming filter drops empty sections`() {
        val netflix = item("a-netflix")
        val otherService = item("c-other")
        val rentOnly = item("b-rent", type = "series")
        val providersByKey = mapOf(
            libraryDisplayItemKey(netflix) to listOf(
                MetaWatchProvider(8, "Netflix", accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION)),
            ),
            libraryDisplayItemKey(otherService) to listOf(
                MetaWatchProvider(99, "Other", accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION)),
            ),
            libraryDisplayItemKey(rentOnly) to listOf(
                MetaWatchProvider(8, "Netflix", accessTypes = listOf(WatchProviderAccessType.RENT)),
            ),
        )
        val sections = listOf(
            LibrarySection(type = "movie", displayTitle = "Movies", items = listOf(netflix, otherService)),
            LibrarySection(type = "series", displayTitle = "Series", items = listOf(rentOnly)),
        )

        val filtered = filterLibrarySectionsByStreaming(
            sections = sections,
            selectedProviders = setOf(8),
            offerFilter = StreamingOfferFilter.ALL,
            myServices = emptySet(),
            providersByKey = providersByKey,
            pendingKeys = emptySet(),
        )
        assertEquals(listOf("movie", "series"), filtered.map { it.type })
        assertEquals(listOf("a-netflix"), filtered.first().items.map { it.id })

        val subscriptionsOnly = filterLibrarySectionsByStreaming(
            sections = sections,
            selectedProviders = setOf(8),
            offerFilter = StreamingOfferFilter.SUBSCRIPTION,
            myServices = emptySet(),
            providersByKey = providersByKey,
            pendingKeys = emptySet(),
        )
        assertEquals(listOf("movie"), subscriptionsOnly.map { it.type })
        assertEquals(listOf("a-netflix"), subscriptionsOnly.first().items.map { it.id })
    }
    @Test
    fun `vertical projection keeps only watched or unwatched items for the watched filter`() {
        val section = LibrarySection(
            type = "local",
            displayTitle = "Library",
            items = listOf(
                item("seen", name = "Seen"),
                item("unseen", name = "Unseen"),
                item("show", type = "series", name = "Show"),
            ),
        )
        val watchedIds = setOf("seen", "show")
        fun projectionFor(filter: LibraryWatchedFilter) = buildLibraryVerticalProjection(
            sections = listOf(section),
            sourceMode = LibrarySourceMode.LOCAL,
            selectedSectionKey = null,
            selectedType = null,
            sortOption = LibrarySortOption.TITLE_ASC,
            watchedFilter = filter,
            isWatched = { it.id in watchedIds },
        ).entries.map { it.item.id }

        assertEquals(listOf("seen", "show", "unseen"), projectionFor(LibraryWatchedFilter.ALL))
        assertEquals(listOf("seen", "show"), projectionFor(LibraryWatchedFilter.WATCHED))
        assertEquals(listOf("unseen"), projectionFor(LibraryWatchedFilter.UNWATCHED))
    }

    @Test
    fun `vertical projection filters by genre and year with faceted counts`() {
        val section = LibrarySection(
            type = "local",
            displayTitle = "Library",
            items = listOf(
                item("a", name = "A", releaseInfo = "2020").copy(genres = listOf("Drama", "Comedy")),
                item("b", name = "B", releaseInfo = "2020").copy(genres = listOf("Drama")),
                item("c", name = "C", releaseInfo = "2018-2021").copy(genres = listOf("Comedy")),
                item("d", name = "D"),
            ),
        )
        fun projectionFor(genre: String?, year: String?) = buildLibraryVerticalProjection(
            sections = listOf(section),
            sourceMode = LibrarySourceMode.LOCAL,
            selectedSectionKey = null,
            selectedType = null,
            sortOption = LibrarySortOption.TITLE_ASC,
            selectedGenre = genre,
            selectedYear = year,
        )

        val all = projectionFor(genre = null, year = null)
        assertEquals(listOf("Comedy" to 2, "Drama" to 2), all.availableGenres.map { it.key to it.count })
        assertEquals(listOf("2020" to 2, "2018" to 1), all.availableYears.map { it.key to it.count })

        val comedy = projectionFor(genre = "comedy", year = null)
        assertEquals(listOf("a", "c"), comedy.entries.map { it.item.id })
        assertEquals(listOf("2020" to 1, "2018" to 1), comedy.availableYears.map { it.key to it.count })

        assertEquals(4, all.allTypesCount)
        assertEquals(mapOf("movie" to 2), comedy.typeCounts)
        assertEquals(2, comedy.allTypesCount)

        val drama2020 = projectionFor(genre = "Drama", year = "2020")
        assertEquals(listOf("a", "b"), drama2020.entries.map { it.item.id })
        assertEquals(listOf("Comedy" to 1, "Drama" to 2), drama2020.availableGenres.map { it.key to it.count })

        val missing = projectionFor(genre = "Horror", year = "1999")
        assertEquals(null, missing.selectedGenre)
        assertEquals(null, missing.selectedYear)
        assertEquals(listOf("a", "b", "c", "d"), missing.entries.map { it.item.id })
    }

    @Test
    fun `display settings payload round trips and invalid values fall back safely`() {
        val state = LibraryDisplaySettingsUiState(
            layoutMode = LibraryLayoutMode.VERTICAL,
            sortOption = LibrarySortOption.TITLE_DESC,
            selectedSectionKey = "personal:1",
            selectedType = "series",
        )

        assertEquals(state, decodeLibraryDisplaySettings(encodeLibraryDisplaySettings(state)))
        assertEquals(
            LibraryDisplaySettingsUiState(),
            decodeLibraryDisplaySettings("""{"layout_mode":"unknown","sort_option":"unknown"}"""),
        )
    }

    @Test
    fun `streaming scope follows the display-selected section for remote sources`() {
        val watching = LibrarySection("simkl:status:watching", "Watching", listOf(item("w1")))
        val planToWatch = LibrarySection("simkl:status:plantowatch", "Plan to Watch", listOf(item("p1")))
        val sections = listOf(watching, planToWatch)

        fun scope(selectedSectionKey: String?) = libraryStreamingScopeItems(
            sections = sections,
            sortedSections = emptyList(),
            isSavedViewMode = true,
            layoutMode = LibraryLayoutMode.VERTICAL,
            sourceMode = LibrarySourceMode.SIMKL,
            selectedSectionKey = selectedSectionKey,
        ).map { it.id }

        // Regression: the scope used to read a stale local section key (always null after
        // the controls moved to display-settings), so it always fetched the first section
        // and the visible section's items never settled under the streaming filter.
        assertEquals(listOf("p1"), scope("simkl:status:plantowatch"))
        assertEquals(listOf("w1"), scope("simkl:status:watching"))
        assertEquals(listOf("w1"), scope(null))
        assertEquals(listOf("w1"), scope("missing"))
    }

    @Test
    fun `streaming scope covers sorted rails horizontally and all local sections without a selection`() {
        val sections = listOf(
            LibrarySection("a", "A", listOf(item("a1"), item("a2"))),
            LibrarySection("b", "B", listOf(item("b1"))),
        )
        val sorted = listOf(
            LibrarySection("b", "B", listOf(item("b1"), item("b1"))),
            LibrarySection("a", "A", listOf(item("a2"), item("a1"))),
        )

        val horizontal = libraryStreamingScopeItems(
            sections = sections,
            sortedSections = sorted,
            isSavedViewMode = true,
            layoutMode = LibraryLayoutMode.HORIZONTAL,
            sourceMode = LibrarySourceMode.SIMKL,
            selectedSectionKey = "a",
        ).map { it.id }
        assertEquals(listOf("b1", "a2", "a1"), horizontal)

        val localUnknown = libraryStreamingScopeItems(
            sections = sections,
            sortedSections = emptyList(),
            isSavedViewMode = true,
            layoutMode = LibraryLayoutMode.VERTICAL,
            sourceMode = LibrarySourceMode.LOCAL,
            selectedSectionKey = "missing",
        ).map { it.id }
        assertEquals(listOf("a1", "a2", "b1"), localUnknown)

        val notSaved = libraryStreamingScopeItems(
            sections = sections,
            sortedSections = sorted,
            isSavedViewMode = false,
            layoutMode = LibraryLayoutMode.HORIZONTAL,
            sourceMode = LibrarySourceMode.SIMKL,
            selectedSectionKey = "a",
        )
        assertEquals(emptyList(), notSaved.map { it.id })
    }

    private fun item(
        id: String,
        type: String = "movie",
        name: String = id,
        savedAt: Long = 0L,
        traktRank: Int? = null,
        releaseInfo: String? = null,
    ): LibraryItem =
        LibraryItem(
            id = id,
            type = type,
            name = name,
            releaseInfo = releaseInfo,
            savedAtEpochMs = savedAt,
            traktRank = traktRank,
        )
}
