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

    @Test
    fun mergeFromSyncImportsRemoteIdsWithoutReplacingLocalOnes() {
        val localKey = EpisodeGuideImdbIds.key("tt1234567", 1, 2)
        val remoteKey = EpisodeGuideImdbIds.key("tt7654321", 3, 4)
        EpisodeGuideImdbIds.put(localKey, "tt1111111")

        EpisodeGuideImdbIds.mergeFromSync(
            """{"$localKey":"tt2222222","$remoteKey":"tt3333333"}""",
        )

        // An id resolved on this device wins over the account's conflicting value.
        assertEquals("tt1111111", EpisodeGuideImdbIds.get(localKey))
        // The episode this device never opened is imported and published for the chip.
        assertEquals("tt3333333", EpisodeGuideImdbIds.get(remoteKey))
        assertEquals("tt3333333", EpisodeGuideImdbIds.ids.value[remoteKey])

        // The merged cache is persisted, so it survives an app restart on this device.
        EpisodeGuideImdbIds.reload()
        assertEquals("tt1111111", EpisodeGuideImdbIds.get(localKey))
        assertEquals("tt3333333", EpisodeGuideImdbIds.get(remoteKey))
    }

    @Test
    fun payloadForSyncKeepsOnlyEpisodesWhoseIdHasAnIndicator() {
        val flagged = EpisodeGuideImdbIds.key("tt1234567", 1, 2)
        val unflagged = EpisodeGuideImdbIds.key("tt1234567", 1, 3)
        EpisodeGuideImdbIds.put(flagged, "tt7654321")
        EpisodeGuideImdbIds.put(unflagged, "tt7654322")

        val payload = EpisodeGuideImdbIds.payloadForSync(setOf("tt7654321"))

        // Only the episode whose own IMDb id carries an indicator goes to the account — the
        // series' id is irrelevant here, episodes are keyed independently.
        assertEquals("""{"$flagged":"tt7654321"}""", payload)
        // The local cache keeps both, so the badge appears the moment an indicator is chosen.
        assertEquals("tt7654322", EpisodeGuideImdbIds.get(unflagged))
    }

    @Test
    fun payloadForSyncIsEmptyWhenNoIdHasAnIndicator() {
        val key = EpisodeGuideImdbIds.key("tt1234567", 1, 2)
        EpisodeGuideImdbIds.put(key, "tt7654321")

        assertEquals("{}", EpisodeGuideImdbIds.payloadForSync(emptySet()))
    }

    @Test
    fun mergeFromSyncNeverWipesTheLocalCacheWithUnusablePayloads() {
        val key = EpisodeGuideImdbIds.key("tt1234567", 1, 2)
        EpisodeGuideImdbIds.put(key, "tt1111111")
        val persistedBefore = ParentsGuideIndicatorStorage.loadEpisodeImdbIdsPayload()

        EpisodeGuideImdbIds.mergeFromSync(null)
        EpisodeGuideImdbIds.mergeFromSync("")
        EpisodeGuideImdbIds.mergeFromSync("   ")
        EpisodeGuideImdbIds.mergeFromSync("{}")
        EpisodeGuideImdbIds.mergeFromSync("not-json")
        // A blank remote value is unusable, so the entry never enters the cache.
        EpisodeGuideImdbIds.mergeFromSync("""{"tt9999999:1:1":"   "}""")

        assertEquals("tt1111111", EpisodeGuideImdbIds.get(key))
        assertNull(EpisodeGuideImdbIds.get("tt9999999:1:1"))
        assertEquals(persistedBefore, ParentsGuideIndicatorStorage.loadEpisodeImdbIdsPayload())
    }
}
