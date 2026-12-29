package com.nuvio.app.features.tracking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TrackingReadsTest {
    @Test
    fun `selection group keeps one provider status selected`() {
        val tabs = listOf(
            tab("local", providerId = null),
            tab("simkl:watching", selectionGroup = "simkl:status"),
            tab("simkl:completed", selectionGroup = "simkl:status"),
        )
        val current = mapOf(
            "local" to true,
            "simkl:watching" to true,
            "simkl:completed" to false,
        )

        val updated = toggleTrackingLibraryMembership(
            tabs = tabs,
            membership = current,
            key = "simkl:completed",
        )

        assertEquals(true, updated["local"])
        assertEquals(false, updated["simkl:watching"])
        assertEquals(true, updated["simkl:completed"])
    }

    @Test
    fun `unknown selection key leaves membership unchanged`() {
        val current = mapOf("local" to true)

        val updated = toggleTrackingLibraryMembership(
            tabs = listOf(tab("local", providerId = null)),
            membership = current,
            key = "missing",
        )

        assertSame(current, updated)
    }

    @Test
    fun `content type support filters provider specific statuses`() {
        val seriesOnly = tab("simkl:watching").copy(supportedContentTypes = setOf("series"))

        assertTrue(seriesOnly.supportsContentType("SERIES"))
        assertFalse(seriesOnly.supportsContentType("movie"))
        assertTrue(tab("trakt:watchlist").supportsContentType("movie"))
    }

    @Test
    fun `non destination status stays in selection group without appearing in picker`() {
        val watching = tab("simkl:watching", selectionGroup = "simkl:status")
        val completed = tab("simkl:completed", selectionGroup = "simkl:status")
            .copy(isMembershipDestination = false)
        val tabs = listOf(watching, completed)

        assertEquals(listOf(watching), trackingMembershipDestinations(tabs))

        val updated = toggleTrackingLibraryMembership(
            tabs = tabs,
            membership = mapOf(watching.key to false, completed.key to true),
            key = watching.key,
        )

        assertEquals(true, updated[watching.key])
        assertEquals(false, updated[completed.key])
    }

    @Test
    fun `mirrored toggle flips only the watchlist and keeps personal lists`() {
        val tabs = listOf(
            tab("trakt:watchlist", TrackingProviderId.TRAKT, kind = TrackingLibraryTabKind.WATCHLIST),
            tab("trakt:list:7", TrackingProviderId.TRAKT),
        )
        val current = mapOf("trakt:watchlist" to false, "trakt:list:7" to true)

        val added = mirroredWatchlistMembership(TrackingProviderId.TRAKT, tabs, current, adding = true)
        assertEquals(true, added?.get("trakt:watchlist"))
        assertEquals(true, added?.get("trakt:list:7"))

        val removed = mirroredWatchlistMembership(
            TrackingProviderId.TRAKT,
            tabs,
            mapOf("trakt:watchlist" to true, "trakt:list:7" to true),
            adding = false,
        )
        assertEquals(false, removed?.get("trakt:watchlist"))
        assertEquals(true, removed?.get("trakt:list:7"))

        assertNull(mirroredWatchlistMembership(TrackingProviderId.TRAKT, tabs, current, adding = false))
    }

    @Test
    fun `mirrored Simkl toggle never downgrades or clears a non-plan status`() {
        val tabs = listOf(
            tab("simkl:plantowatch", kind = TrackingLibraryTabKind.WATCHLIST, selectionGroup = "simkl:status"),
            tab("simkl:watching", selectionGroup = "simkl:status"),
            tab("simkl:completed", selectionGroup = "simkl:status"),
        )
        val untracked = mapOf(
            "simkl:plantowatch" to false,
            "simkl:watching" to false,
            "simkl:completed" to false,
        )
        val completed = untracked + ("simkl:completed" to true)
        val planned = untracked + ("simkl:plantowatch" to true)

        assertEquals(
            true,
            mirroredWatchlistMembership(TrackingProviderId.SIMKL, tabs, untracked, adding = true)
                ?.get("simkl:plantowatch"),
        )
        assertNull(mirroredWatchlistMembership(TrackingProviderId.SIMKL, tabs, completed, adding = true))
        assertNull(mirroredWatchlistMembership(TrackingProviderId.SIMKL, tabs, completed, adding = false))
        assertEquals(
            untracked,
            mirroredWatchlistMembership(TrackingProviderId.SIMKL, tabs, planned, adding = false),
        )
    }

    @Test
    fun `mirrored toggle direction follows the effective source watchlist marker`() {
        val traktTabs = listOf(
            tab("trakt:watchlist", TrackingProviderId.TRAKT, kind = TrackingLibraryTabKind.WATCHLIST),
        )
        assertTrue(
            mirroredToggleAdding(
                TrackingProviderId.TRAKT,
                traktTabs,
                mapOf("trakt:watchlist" to false),
                contains = true,
            ),
        )
        assertFalse(
            mirroredToggleAdding(
                TrackingProviderId.TRAKT,
                traktTabs,
                mapOf("trakt:watchlist" to true),
                contains = true,
            ),
        )
        assertFalse(
            mirroredToggleAdding(
                TrackingProviderId.SIMKL,
                emptyList(),
                mapOf("simkl:completed" to true),
                contains = true,
            ),
        )
        assertTrue(
            mirroredToggleAdding(
                TrackingProviderId.SIMKL,
                emptyList(),
                mapOf("simkl:completed" to false),
                contains = false,
            ),
        )
    }

    private fun tab(
        key: String,
        providerId: TrackingProviderId? = TrackingProviderId.SIMKL,
        selectionGroup: String? = null,
        kind: TrackingLibraryTabKind = TrackingLibraryTabKind.STATUS,
    ) = TrackingLibraryTab(
        key = key,
        title = key,
        providerId = providerId,
        kind = kind,
        selectionGroup = selectionGroup,
    )
}
