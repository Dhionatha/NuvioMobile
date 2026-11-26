package com.nuvio.app.features.details

import android.app.Application
import android.content.Context
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class EpisodeGuideImdbIdsTest {
    @BeforeTest
    fun initialize() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        ParentsGuideIndicatorStorage.initialize(context)
        EpisodeGuideImdbIds.reload()
    }

    @Test
    fun keysCombineTheMetaIdWithTheSeasonAndEpisode() {
        assertEquals(
            "tt1234567:2:5",
            EpisodeGuideImdbIds.key(metaId = "tt1234567", seasonNumber = 2, episodeNumber = 5),
        )
    }

    @Test
    fun unknownEpisodesHaveNoCachedId() {
        assertNull(EpisodeGuideImdbIds.get(EpisodeGuideImdbIds.key("tt0000001", 1, 1)))
    }

    @Test
    fun resolvedIdsAreCachedAndPersisted() {
        val key = EpisodeGuideImdbIds.key("tt1234567", 1, 2)

        EpisodeGuideImdbIds.put(key, "tt7654321")

        assertEquals("tt7654321", EpisodeGuideImdbIds.get(key))

        // The cache survives a reload, so the button and the artwork badge keep working after
        // an app restart.
        EpisodeGuideImdbIds.reload()
        assertEquals("tt7654321", EpisodeGuideImdbIds.get(key))
    }

    @Test
    fun blankIdsAreIgnored() {
        val key = EpisodeGuideImdbIds.key("tt1234567", 1, 3)

        EpisodeGuideImdbIds.put(key, "   ")

        assertNull(EpisodeGuideImdbIds.get(key))
    }
}
