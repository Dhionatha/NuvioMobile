package com.nuvio.app.features.details

import com.nuvio.app.core.storage.ProfileScopedKey
import platform.Foundation.NSUserDefaults

internal actual object ParentsGuideIndicatorStorage {
    private const val scopeKey = "parents_guide_indicator_scope"
    private const val placementKey = "parents_guide_indicator_placement"
    private const val floatingButtonKey = "parents_guide_indicator_floating"
    private const val artworkBadgeKey = "parents_guide_indicator_artwork_badge"
    private const val artworkGuideIconKey = "parents_guide_indicator_artwork_guide_icon"
    private const val payloadKey = "parents_guide_indicators"
    private const val keywordFilterKey = "parents_guide_keyword_filter"
    private const val episodeImdbIdsKey = "episode_guide_imdb_ids"
    private const val titleImdbAliasesKey = "title_imdb_aliases"

    actual fun loadScope(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(scopeKey)

    actual fun saveScope(scope: String) {
        NSUserDefaults.standardUserDefaults.setObject(scope, forKey = scopeKey)
    }

    actual fun loadPlacement(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(placementKey)

    actual fun savePlacement(placement: String) {
        NSUserDefaults.standardUserDefaults.setObject(placement, forKey = placementKey)
    }

    actual fun loadFloatingButton(): Boolean =
        NSUserDefaults.standardUserDefaults.boolForKey(floatingButtonKey)

    actual fun saveFloatingButton(enabled: Boolean) {
        NSUserDefaults.standardUserDefaults.setBool(enabled, forKey = floatingButtonKey)
    }

    actual fun loadArtworkBadge(): Boolean {
        val stored = NSUserDefaults.standardUserDefaults.objectForKey(artworkBadgeKey)
        if (stored == null) return true
        return NSUserDefaults.standardUserDefaults.boolForKey(artworkBadgeKey)
    }

    actual fun saveArtworkBadge(enabled: Boolean) {
        NSUserDefaults.standardUserDefaults.setBool(enabled, forKey = artworkBadgeKey)
    }

    actual fun loadArtworkGuideIcon(): Boolean {
        val stored = NSUserDefaults.standardUserDefaults.objectForKey(artworkGuideIconKey)
        if (stored == null) return true
        return NSUserDefaults.standardUserDefaults.boolForKey(artworkGuideIconKey)
    }

    actual fun saveArtworkGuideIcon(enabled: Boolean) {
        NSUserDefaults.standardUserDefaults.setBool(enabled, forKey = artworkGuideIconKey)
    }

    actual fun loadGlobalPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(payloadKey)

    actual fun saveGlobalPayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = payloadKey)
    }

    actual fun loadProfilePayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(payloadKey))

    actual fun saveProfilePayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            payload,
            forKey = ProfileScopedKey.of(payloadKey),
        )
    }

    actual fun loadKeywordFilterPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(keywordFilterKey))

    actual fun saveKeywordFilterPayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            payload,
            forKey = ProfileScopedKey.of(keywordFilterKey),
        )
    }

    actual fun loadEpisodeImdbIdsPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(episodeImdbIdsKey)

    actual fun saveEpisodeImdbIdsPayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = episodeImdbIdsKey)
    }

    actual fun loadTitleImdbAliasesPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(titleImdbAliasesKey)

    actual fun saveTitleImdbAliasesPayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = titleImdbAliasesKey)
    }
}
