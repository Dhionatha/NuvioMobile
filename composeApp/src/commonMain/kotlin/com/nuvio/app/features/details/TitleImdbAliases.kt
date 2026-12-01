package com.nuvio.app.features.details

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val ImdbTitleIdPattern = Regex("tt\\d+")

/**
 * Device-wide cache of content id -> IMDb title id.
 *
 * Rails and catalogs often show a title under a Stremio-style content id (`tmdb:603`,
 * `trakt:12`) while the Parents Guide indicators are keyed by IMDb title id (`tt...`), and only
 * the details screen resolves the pair (TMDB `external_ids`). The mapping is cached as soon as
 * it is known so artwork can find the indicator the user stored under the IMDb id even when the
 * preview itself carries no IMDb id.
 *
 * The cache is device-wide (not profile-scoped): the id identifies the title itself, not a
 * user choice.
 */
object TitleImdbAliases {
    /** Upper bound for the persisted payload, so the cache cannot grow without bound. */
    private const val maxEntries = 500

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private var hasLoaded = false
    private var cachedAliases: Map<String, String> = emptyMap()

    private val _aliases = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Cached aliases, published so artwork can react to newly resolved entries. */
    val aliases: StateFlow<Map<String, String>> = _aliases.asStateFlow()

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        cachedAliases = decode(ParentsGuideIndicatorStorage.loadTitleImdbAliasesPayload())
        _aliases.value = cachedAliases
    }

    /** Drops the in-memory copy and reads the persisted cache again. */
    fun reload() {
        hasLoaded = false
        ensureLoaded()
    }

    /** Cached IMDb title id for [contentId], or `null` when the id was never resolved. */
    fun get(contentId: String?): String? {
        if (contentId.isNullOrBlank()) return null
        ensureLoaded()
        return cachedAliases[contentId]
    }

    /** Stores the resolved IMDb title id for [contentId] and persists the cache. */
    fun put(contentId: String, imdbId: String) {
        val normalizedContentId = contentId.trim().takeIf { it.isNotEmpty() } ?: return
        val normalizedImdbId = ImdbTitleIdPattern.matchEntire(imdbId.trim())?.value ?: return
        // An IMDb id is already its own lookup key, so there is nothing to alias.
        if (ImdbTitleIdPattern.matches(normalizedContentId)) return
        ensureLoaded()
        if (cachedAliases[normalizedContentId] == normalizedImdbId) return
        val merged = LinkedHashMap(cachedAliases)
        merged[normalizedContentId] = normalizedImdbId
        val updated = merged.entries
            .toList()
            .takeLast(maxEntries)
            .associate { it.key to it.value }
        cachedAliases = updated
        _aliases.value = updated
        ParentsGuideIndicatorStorage.saveTitleImdbAliasesPayload(encode(updated))
    }

    /**
     * Merges the aliases received from account sync into the local cache.
     *
     * The merge is additive: remote entries are only added for content ids this device does not
     * know yet, so a conflict never overwrites a locally resolved id and an empty, undecodable
     * or fully-known payload is a no-op. An account blob written by a version that never stored
     * these aliases (or one that failed to decode) must not wipe what was resolved here.
     */
    fun mergeFromSync(payload: String?) {
        val remote = decode(payload)
        if (remote.isEmpty()) return
        ensureLoaded()
        val merged = LinkedHashMap(cachedAliases)
        var changed = false
        for ((contentId, imdbId) in remote) {
            if (merged.containsKey(contentId)) continue
            merged[contentId] = imdbId
            changed = true
        }
        if (!changed) return
        val updated = merged.entries
            .toList()
            .takeLast(maxEntries)
            .associate { it.key to it.value }
        cachedAliases = updated
        _aliases.value = updated
        ParentsGuideIndicatorStorage.saveTitleImdbAliasesPayload(encode(updated))
    }

    /**
     * Encodes only the aliases whose target IMDb id has a stored indicator — what account sync
     * uploads.
     *
     * The local cache keeps every resolved pair (the badge needs them as soon as an indicator is
     * chosen), but a remote device can only ever show a badge for an id that carries an indicator,
     * so entries pointing at ids without one are dead weight in the account blob.
     */
    fun payloadForSync(indicatorIds: Set<String>): String {
        ensureLoaded()
        return encode(cachedAliases.filterValues { it in indicatorIds })
    }

    private fun decode(payload: String?): Map<String, String> {
        if (payload.isNullOrBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, String>>(payload)
        }.getOrDefault(emptyMap())
            .filterKeys { it.isNotBlank() }
            // An IMDb id is already its own lookup key, so it never aliases to another id.
            .filterKeys { !ImdbTitleIdPattern.matches(it) }
            .filterValues { ImdbTitleIdPattern.matches(it) }
    }

    private fun encode(aliases: Map<String, String>): String = json.encodeToString(aliases)
}
