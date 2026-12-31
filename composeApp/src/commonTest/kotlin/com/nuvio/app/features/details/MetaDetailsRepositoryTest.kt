package com.nuvio.app.features.details

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MetaDetailsRepositoryTest {
    private val preferred = MetaDetails("id", "series", "Localized", poster = "poster", description = "Localized description")
    private val episode = MetaVideo("episode", "Pilot", season = 1, episode = 1)
    private val source = preferred.copy(
        name = "Original",
        poster = "other",
        description = "Original description",
        background = "background",
        seasonPosters = mapOf(1 to "season poster"),
        videos = listOf(episode),
    )

    @Test
    fun fillsMissingEpisodesAndPreservesPreferredMetadata() = runTest {
        for (videos in listOf(emptyList(), listOf(MetaVideo("extra", "Extra")))) {
            val first = preferred.copy(videos = videos)
            val result = MetaDetailsRepository.resolveMetaFromManifests("series", listOf(null, first, source)) { it }
            assertEquals(mapOf(1 to listOf(episode)), result?.groupedEpisodesForDisplay())
            assertEquals(preferred.copy(videos = source.videos, seasonPosters = source.seasonPosters, background = source.background), result)
        }
    }

    @Test
    fun stopsAtFirstUsableResponse() = runTest {
        for (first in listOf(source, preferred.copy(type = "movie"))) {
            val result = MetaDetailsRepository.resolveMetaFromManifests(first.type, listOf(1, 2)) {
                assertEquals(1, it)
                first
            }
            assertSame(first, result)
        }
    }

    @Test
    fun simklSourceRunsThePipelineEvenWhenTmdbAlreadyFilledTheList() {
        // Regression: TMDB enrichment pre-fills moreLikeThis attributed to TMDB, so without
        // the Simkl check the gate returned false and the Simkl relatedTitles never loaded.
        assertTrue(
            MetaDetailsRepository.shouldApplyMoreLikeThisSourceFor(
                useSimklSource = true,
                useTraktSource = false,
                tmdbEnabled = true,
                tmdbUseMoreLikeThis = true,
                hasUnattributedMoreLikeThis = false,
            ),
        )
    }

    @Test
    fun moreLikeThisGateKeepsExistingTriggersAndFastPath() {
        fun gate(
            useSimklSource: Boolean = false,
            useTraktSource: Boolean = false,
            tmdbEnabled: Boolean = true,
            tmdbUseMoreLikeThis: Boolean = true,
            hasUnattributedMoreLikeThis: Boolean = false,
        ) = MetaDetailsRepository.shouldApplyMoreLikeThisSourceFor(
            useSimklSource = useSimklSource,
            useTraktSource = useTraktSource,
            tmdbEnabled = tmdbEnabled,
            tmdbUseMoreLikeThis = tmdbUseMoreLikeThis,
            hasUnattributedMoreLikeThis = hasUnattributedMoreLikeThis,
        )

        assertFalse(gate())
        assertTrue(gate(useTraktSource = true))
        assertTrue(gate(tmdbEnabled = false))
        assertTrue(gate(tmdbUseMoreLikeThis = false))
        assertTrue(gate(hasUnattributedMoreLikeThis = true))
    }

    @Test
    fun returnsFirstAvailableResponseWhenNoEpisodesExist() = runTest {
        val result = MetaDetailsRepository.resolveMetaFromManifests("series", listOf(preferred, preferred.copy(name = "Other"))) { it }
        assertSame(preferred, result)
        assertNull(MetaDetailsRepository.resolveMetaFromManifests("series", listOf(1, 2)) { null })
    }
}
