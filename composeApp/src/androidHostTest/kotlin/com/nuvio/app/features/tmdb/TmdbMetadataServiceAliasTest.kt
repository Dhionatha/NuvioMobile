package com.nuvio.app.features.tmdb

import android.app.Application
import android.content.Context
import com.nuvio.app.features.details.ParentsGuideIndicatorStorage
import com.nuvio.app.features.details.TitleImdbAliases
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TmdbMetadataServiceAliasTest {
    @BeforeTest
    fun initialize() {
        clearAliasCache()
    }

    @AfterTest
    fun clearState() {
        clearAliasCache()
    }

    private fun clearAliasCache() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        ParentsGuideIndicatorStorage.initialize(context)
        TitleImdbAliases.reload()
    }

    @Test
    fun enrichmentRecordsTheTmdbPairDiscoveredForTheMeta() {
        TmdbMetadataService.recordTitleAlias(contentId = "tmdb:987654", imdbId = "tt0944947")

        assertEquals("tt0944947", TitleImdbAliases.get("tmdb:987654"))
    }

    @Test
    fun unusableImdbIdsAreNotRecorded() {
        TmdbMetadataService.recordTitleAlias(contentId = "tmdb:987654", imdbId = null)
        TmdbMetadataService.recordTitleAlias(contentId = "tmdb:987654", imdbId = "   ")
        TmdbMetadataService.recordTitleAlias(contentId = "tmdb:987654", imdbId = "987654")
        TmdbMetadataService.recordTitleAlias(contentId = "tmdb:987654", imdbId = "nm0000001")

        assertNull(TitleImdbAliases.get("tmdb:987654"))
    }

    @Test
    fun imdbContentIdsNeedNoAlias() {
        TmdbMetadataService.recordTitleAlias(contentId = "tt0944947", imdbId = "tt0944947")

        assertNull(TitleImdbAliases.get("tt0944947"))
    }

    @Test
    fun recordedAliasesSurviveAReloadFromStorage() {
        TmdbMetadataService.recordTitleAlias(contentId = "tmdb:987654", imdbId = "tt0944947")

        TitleImdbAliases.reload()

        assertEquals("tt0944947", TitleImdbAliases.get("tmdb:987654"))
    }
}
