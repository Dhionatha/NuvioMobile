package com.nuvio.app.features.details

import android.content.Context
import android.content.SharedPreferences
import com.nuvio.app.core.storage.ProfileScopedKey

internal actual object ParentsGuideIndicatorStorage {
    private const val preferencesName = "nuvio_parents_guide_indicators"
    private const val scopeKey = "parents_guide_indicator_scope"
    private const val placementKey = "parents_guide_indicator_placement"
    private const val floatingButtonKey = "parents_guide_indicator_floating"
    private const val artworkBadgeKey = "parents_guide_indicator_artwork_badge"
    private const val artworkGuideIconKey = "parents_guide_indicator_artwork_guide_icon"
    private const val payloadKey = "parents_guide_indicators"
    private const val keywordFilterKey = "parents_guide_keyword_filter"
    private const val episodeImdbIdsKey = "episode_guide_imdb_ids"
    private const val titleImdbAliasesKey = "title_imdb_aliases"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadScope(): String? =
        preferences?.getString(scopeKey, null)

    actual fun saveScope(scope: String) {
        preferences
            ?.edit()
            ?.putString(scopeKey, scope)
            ?.apply()
    }

    actual fun loadPlacement(): String? =
        preferences?.getString(placementKey, null)

    actual fun savePlacement(placement: String) {
        preferences
            ?.edit()
            ?.putString(placementKey, placement)
            ?.apply()
    }

    actual fun loadFloatingButton(): Boolean =
        preferences?.getBoolean(floatingButtonKey, false) ?: false

    actual fun saveFloatingButton(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(floatingButtonKey, enabled)
            ?.apply()
    }

    actual fun loadArtworkBadge(): Boolean =
        preferences?.getBoolean(artworkBadgeKey, true) ?: true

    actual fun saveArtworkBadge(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(artworkBadgeKey, enabled)
            ?.apply()
    }

    actual fun loadArtworkGuideIcon(): Boolean =
        preferences?.getBoolean(artworkGuideIconKey, true) ?: true

    actual fun saveArtworkGuideIcon(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(artworkGuideIconKey, enabled)
            ?.apply()
    }

    actual fun loadGlobalPayload(): String? =
        preferences?.getString(payloadKey, null)

    actual fun saveGlobalPayload(payload: String) {
        preferences
            ?.edit()
            ?.putString(payloadKey, payload)
            ?.apply()
    }

    actual fun loadProfilePayload(): String? =
        preferences?.getString(ProfileScopedKey.of(payloadKey), null)

    actual fun saveProfilePayload(payload: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(payloadKey), payload)
            ?.apply()
    }

    actual fun loadKeywordFilterPayload(): String? =
        preferences?.getString(ProfileScopedKey.of(keywordFilterKey), null)

    actual fun saveKeywordFilterPayload(payload: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(keywordFilterKey), payload)
            ?.apply()
    }

    actual fun loadEpisodeImdbIdsPayload(): String? =
        preferences?.getString(episodeImdbIdsKey, null)

    actual fun saveEpisodeImdbIdsPayload(payload: String) {
        preferences
            ?.edit()
            ?.putString(episodeImdbIdsKey, payload)
            ?.apply()
    }

    actual fun loadTitleImdbAliasesPayload(): String? =
        preferences?.getString(titleImdbAliasesKey, null)

    actual fun saveTitleImdbAliasesPayload(payload: String) {
        preferences
            ?.edit()
            ?.putString(titleImdbAliasesKey, payload)
            ?.apply()
    }
}
