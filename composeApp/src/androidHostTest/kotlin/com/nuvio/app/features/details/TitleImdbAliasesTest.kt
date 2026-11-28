package com.nuvio.app.features.details

import android.app.Application
import android.content.Context
import com.nuvio.app.features.home.MetaPreview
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
class TitleImdbAliasesTest {
    @BeforeTest
    fun initialize() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        ParentsGuideIndicatorStorage.initialize(context)
        TitleImdbAliases.reload()
    }

    @Test
    fun unknownContentIdsHaveNoAlias() {
        assertNull(TitleImdbAliases.get("tmdb:987654"))
        assertNull(TitleImdbAliases.get(null))
        assertNull(TitleImdbAliases.get("   "))
    }

    @Test
    fun aliasesAreCachedAndPersisted() {
        TitleImdbAliases.put(contentId = "tmdb:987654", imdbId = "tt0133093")

        assertEquals("tt0133093", TitleImdbAliases.get("tmdb:987654"))

        // The alias survives an app restart, so the artwork badge keeps working without waiting
        // for the next details load.
        TitleImdbAliases.reload()
        assertEquals("tt0133093", TitleImdbAliases.get("tmdb:987654"))
    }

    @Test
    fun aliasesAreKeyedByThePreviewContentId() {
        val preview = MetaPreview(id = "tmdb:987654", type = "movie", name = "Movie")

        TitleImdbAliases.put(contentId = preview.id, imdbId = "tt0133093")

        assertEquals("tt0133093", TitleImdbAliases.get(preview.id))
    }

    @Test
    fun detailsResolveTheirImdbIdThroughTheAlias() {
        val meta = MetaDetails(id = "tmdb:987654", type = "movie", name = "Movie")
        assertNull(meta.imdbTitleId())

        TitleImdbAliases.put(contentId = "tmdb:987654", imdbId = "tt0133093")

        assertEquals("tt0133093", meta.imdbTitleId())
    }

    @Test
    fun nonImdbValuesAreIgnored() {
        TitleImdbAliases.put(contentId = "tmdb:987654", imdbId = "987654")
        TitleImdbAliases.put(contentId = "tmdb:987655", imdbId = "   ")

        assertNull(TitleImdbAliases.get("tmdb:987654"))
        assertNull(TitleImdbAliases.get("tmdb:987655"))
    }

    @Test
    fun imdbIdsAreNotAliasedToThemselves() {
        TitleImdbAliases.put(contentId = "tt0133093", imdbId = "tt0133093")

        assertNull(TitleImdbAliases.get("tt0133093"))
    }

    @Test
    fun blankContentIdsAreIgnored() {
        TitleImdbAliases.put(contentId = "   ", imdbId = "tt0133093")

        assertNull(TitleImdbAliases.get("   "))
    }
}
