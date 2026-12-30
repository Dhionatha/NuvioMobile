package com.nuvio.app.features.library

import com.nuvio.app.features.tmdb.TmdbLocalizedTitlePoster
import com.nuvio.app.features.tracking.TrackingProviderId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LibraryLocalizedArtworkTest {

    @Test
    fun `trakt items take localized title and poster with per-field fallback`() {
        val traktItem = item("tt0111161", name = "The Shawshank Redemption", poster = "trakt-poster")
        val posterOnly = item("tt0068646", name = "The Godfather", poster = "trakt-poster-2")
        val sections = listOf(section("watchlist", traktItem, posterOnly))
        val localizations = mapOf(
            libraryDisplayItemKey(traktItem) to TmdbLocalizedTitlePoster("Um Sonho de Liberdade", "tmdb-poster"),
            libraryDisplayItemKey(posterOnly) to TmdbLocalizedTitlePoster(null, "tmdb-poster-2"),
        )

        val result = applyLibraryLocalizedArtwork(sections, localizations).single().items

        assertEquals("Um Sonho de Liberdade", result[0].name)
        assertEquals("tmdb-poster", result[0].poster)
        // A localization without a title keeps the tracker's name.
        assertEquals("The Godfather", result[1].name)
        assertEquals("tmdb-poster-2", result[1].poster)
    }

    @Test
    fun `simkl items take the localized title and poster over the profile-language ones`() {
        val simklItem = item(
            "tt0903747",
            name = "Breaking Bad",
            poster = "simkl-poster",
            providerId = TrackingProviderId.SIMKL.storageId,
        )
        val sections = listOf(section("simkl:status:watching", simklItem))
        val localizations = mapOf(
            libraryDisplayItemKey(simklItem) to TmdbLocalizedTitlePoster("Breaking Bad (pt)", "tmdb-poster"),
        )

        val result = applyLibraryLocalizedArtwork(sections, localizations).single().items.single()

        assertEquals("Breaking Bad (pt)", result.name)
        assertEquals("tmdb-poster", result.poster)
    }

    @Test
    fun `mdblist items and items without a localization stay untouched`() {
        val mdbListItem = item(
            "tt0111161",
            name = "Um Sonho de Liberdade",
            poster = "mdblist-poster",
            providerId = TrackingProviderId.MDBLIST.storageId,
        )
        val unlocalized = item("tt0109830", name = "Forrest Gump", poster = "trakt-poster")
        val sections = listOf(section("mdblist:watchlist", mdbListItem, unlocalized))
        val localizations = mapOf(
            libraryDisplayItemKey(mdbListItem) to TmdbLocalizedTitlePoster("Outro Título", "tmdb-poster"),
        )

        val result = applyLibraryLocalizedArtwork(sections, localizations).single().items

        assertEquals(mdbListItem, result[0])
        assertEquals(unlocalized, result[1])
        assertSame(sections, applyLibraryLocalizedArtwork(sections, emptyMap()))
    }

    @Test
    fun `horizontal scope is the rail previews unless sorting by title`() {
        val sections = listOf(
            section("a", item("a1"), item("a2"), item("a3")),
            section("b", item("b1"), item("b2")),
        )

        val previews = libraryLocalizedArtworkScopeItems(
            sections = sections,
            layoutMode = LibraryLayoutMode.HORIZONTAL,
            selectedSectionKey = null,
            sortOption = LibrarySortOption.DEFAULT,
            previewLimit = 2,
        )
        val titleSorted = libraryLocalizedArtworkScopeItems(
            sections = sections,
            layoutMode = LibraryLayoutMode.HORIZONTAL,
            selectedSectionKey = null,
            sortOption = LibrarySortOption.TITLE_ASC,
            previewLimit = 2,
        )

        assertEquals(listOf("a1", "a2", "b1", "b2"), previews.map { it.id })
        assertEquals(listOf("a1", "a2", "a3", "b1", "b2"), titleSorted.map { it.id })
    }

    @Test
    fun `vertical scope is the selected section with first-section fallback`() {
        val sections = listOf(
            section("a", item("a1")),
            section("b", item("b1"), item("b2")),
        )

        val selected = libraryLocalizedArtworkScopeItems(
            sections = sections,
            layoutMode = LibraryLayoutMode.VERTICAL,
            selectedSectionKey = "b",
            sortOption = LibrarySortOption.DEFAULT,
            previewLimit = 2,
        )
        val fallback = libraryLocalizedArtworkScopeItems(
            sections = sections,
            layoutMode = LibraryLayoutMode.VERTICAL,
            selectedSectionKey = "missing",
            sortOption = LibrarySortOption.TITLE_DESC,
            previewLimit = 2,
        )

        assertEquals(listOf("b1", "b2"), selected.map { it.id })
        assertEquals(listOf("a1"), fallback.map { it.id })
    }

    private fun item(
        id: String,
        name: String = id,
        poster: String? = null,
        providerId: String? = null,
    ): LibraryItem =
        LibraryItem(
            id = id,
            type = "movie",
            name = name,
            poster = poster,
            savedAtEpochMs = 0L,
            trackingProviderId = providerId,
        )

    private fun section(type: String, vararg items: LibraryItem): LibrarySection =
        LibrarySection(type = type, displayTitle = type, items = items.toList())
}
