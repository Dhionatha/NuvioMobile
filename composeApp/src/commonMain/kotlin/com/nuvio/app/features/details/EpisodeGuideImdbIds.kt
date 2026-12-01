package com.nuvio.app.features.details

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Device-wide cache of episode keys -> episode IMDb ids.
 *
 * Episodes carry their own IMDb id (`tt...`) and only TMDB can resolve it, so the id is cached
 * as soon as it is known. Keeping the cache persistent lets the Parents Guide button and the
 * artwork badge survive an app restart instead of waiting for the next network round trip.
 *
 * The cache is device-wide (not profile-scoped): the id identifies the episode itself, not a
 * user choice.
 */
object EpisodeGuideImdbIds {
    /** Upper bound for the persisted payload, so the cache cannot grow without bound. */
    private const val maxEntries = 500

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private var hasLoaded = false
    private var cachedIds: Map<String, String> = emptyMap()

    private val _ids = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Cached episode ids, published so artwork can react to newly resolved entries. */
    val ids: StateFlow<Map<String, String>> = _ids.asStateFlow()

    /** Stable key for an episode: `<meta id>:<season>:<episode>`. */
    fun key(metaId: String, seasonNumber: Int, episodeNumber: Int): String =
        "$metaId:$seasonNumber:$episodeNumber"

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        cachedIds = decode(ParentsGuideIndicatorStorage.loadEpisodeImdbIdsPayload())
        _ids.value = cachedIds
    }

    /** Drops the in-memory copy and reads the persisted cache again. */
    fun reload() {
        hasLoaded = false
        ensureLoaded()
    }

    /** Cached IMDb id for [key], or `null` when the episode was never resolved. */
    fun get(key: String): String? {
        ensureLoaded()
        return cachedIds[key]
    }

    /** Stores the resolved IMDb id for [key] and persists the cache. */
    fun put(key: String, imdbId: String) {
        ensureLoaded()
        val normalizedId = imdbId.trim().takeIf { it.isNotEmpty() } ?: return
        if (cachedIds[key] == normalizedId) return
        val merged = LinkedHashMap(cachedIds)
        merged[key] = normalizedId
        val updated = merged.entries
            .toList()
            .takeLast(maxEntries)
            .associate { it.key to it.value }
        cachedIds = updated
        _ids.value = updated
        ParentsGuideIndicatorStorage.saveEpisodeImdbIdsPayload(encode(updated))
    }

    /**
     * Merges the episode ids received from account sync into the local cache.
     *
     * The merge is additive: remote entries are only added for keys this device does not know
     * yet, so a conflict never overwrites a locally resolved id and an empty or undecodable
     * payload is a no-op. An account blob written by a version that never stored these ids (or
     * one that failed to decode) must not wipe what was resolved here.
     */
    fun mergeFromSync(payload: String?) {
        val remote = decode(payload)
        if (remote.isEmpty()) return
        ensureLoaded()
        val merged = LinkedHashMap(cachedIds)
        var changed = false
        for ((key, imdbId) in remote) {
            if (merged.containsKey(key)) continue
            merged[key] = imdbId
            changed = true
        }
        if (!changed) return
        val updated = merged.entries
            .toList()
            .takeLast(maxEntries)
            .associate { it.key to it.value }
        cachedIds = updated
        _ids.value = updated
        ParentsGuideIndicatorStorage.saveEpisodeImdbIdsPayload(encode(updated))
    }

    /**
     * Encodes only the episode ids whose IMDb id has a stored indicator — what account sync
     * uploads.
     *
     * The local cache keeps every resolved episode (the badge needs it as soon as an indicator is
     * chosen), but a remote device can only ever show a badge for an id that carries an indicator,
     * so entries pointing at ids without one are dead weight in the account blob.
     */
    fun payloadForSync(indicatorIds: Set<String>): String {
        ensureLoaded()
        return encode(cachedIds.filterValues { it in indicatorIds })
    }

    private fun decode(payload: String?): Map<String, String> {
        if (payload.isNullOrBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, String>>(payload)
        }.getOrDefault(emptyMap())
            .filterKeys { it.isNotBlank() }
            .filterValues { it.isNotBlank() }
    }

    private fun encode(ids: Map<String, String>): String = json.encodeToString(ids)
}
