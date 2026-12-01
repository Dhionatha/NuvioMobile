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

    @Test
    fun mergeFromSyncImportsRemoteAliasesWithoutReplacingLocalOnes() {
        TitleImdbAliases.put(contentId = "tmdb:100", imdbId = "tt0133093")

        TitleImdbAliases.mergeFromSync(
            """{"tmdb:100":"tt0111161","tmdb:200":"tt0068646"}""",
        )

        // An alias resolved on this device wins over the account's conflicting value.
        assertEquals("tt0133093", TitleImdbAliases.get("tmdb:100"))
        // The alias this device never saw is imported and published for the artwork badge.
        assertEquals("tt0068646", TitleImdbAliases.get("tmdb:200"))
        assertEquals("tt0068646", TitleImdbAliases.aliases.value["tmdb:200"])

        // The merged cache is persisted, so it survives an app restart on this device.
        TitleImdbAliases.reload()
        assertEquals("tt0133093", TitleImdbAliases.get("tmdb:100"))
        assertEquals("tt0068646", TitleImdbAliases.get("tmdb:200"))
    }

    @Test
    fun payloadForSyncKeepsOnlyAliasesPointingAtAnIndicator() {
        TitleImdbAliases.put(contentId = "tmdb:100", imdbId = "tt0133093")
        TitleImdbAliases.put(contentId = "tmdb:200", imdbId = "tt0068646")

        val payload = TitleImdbAliases.payloadForSync(setOf("tt0133093"))

        // Only the alias whose target carries an indicator goes to the account…
        assertEquals("""{"tmdb:100":"tt0133093"}""", payload)
        // …while the local cache keeps everything: the badge needs the pair as soon as the user
        // picks an indicator for the other title too.
        assertEquals("tt0068646", TitleImdbAliases.get("tmdb:200"))
    }

    @Test
    fun payloadForSyncIsEmptyWhenNoIdHasAnIndicator() {
        TitleImdbAliases.put(contentId = "tmdb:100", imdbId = "tt0133093")

        assertEquals("{}", TitleImdbAliases.payloadForSync(emptySet()))
    }

    @Test
    fun mergeFromSyncNeverWipesTheLocalCacheWithUnusablePayloads() {
        TitleImdbAliases.put(contentId = "tmdb:100", imdbId = "tt0133093")
        val persistedBefore = ParentsGuideIndicatorStorage.loadTitleImdbAliasesPayload()

        TitleImdbAliases.mergeFromSync(null)
        TitleImdbAliases.mergeFromSync("")
        TitleImdbAliases.mergeFromSync("   ")
        TitleImdbAliases.mergeFromSync("{}")
        TitleImdbAliases.mergeFromSync("not-json")
        // Unusable remote entries (bad value, IMDb id as key) never enter the cache.
        TitleImdbAliases.mergeFromSync("""{"tmdb:200":"987654","tt0133093":"tt0944947"}""")

        assertEquals("tt0133093", TitleImdbAliases.get("tmdb:100"))
        assertNull(TitleImdbAliases.get("tmdb:200"))
        assertNull(TitleImdbAliases.get("tt0133093"))
        assertEquals(persistedBefore, ParentsGuideIndicatorStorage.loadTitleImdbAliasesPayload())
    }
}
