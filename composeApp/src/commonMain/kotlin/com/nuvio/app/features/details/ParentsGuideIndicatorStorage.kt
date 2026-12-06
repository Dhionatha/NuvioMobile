package com.nuvio.app.features.details

/**
 * Persistence for the user's Parents Guide indicator choices.
 *
 * The scope, placement and floating-button settings are device-wide (they decide where choices are
 * written and how the indicator is surfaced), while the indicator payloads exist in two
 * independent flavors: a global one shared by every profile and a profile-scoped one suffixed with
 * the active profile id.
 */
internal expect object ParentsGuideIndicatorStorage {
    fun loadScope(): String?
    fun saveScope(scope: String)

    fun loadPlacement(): String?
    fun savePlacement(placement: String)

    fun loadFloatingButton(): Boolean
    fun saveFloatingButton(enabled: Boolean)

    /** Whether the content indicator badge is shown on artwork (covers and thumbnails). */
    fun loadArtworkBadge(): Boolean
    fun saveArtworkBadge(enabled: Boolean)

    /** Whether the Parents Guide icon is shown alongside the indicator on artwork badges. */
    fun loadArtworkGuideIcon(): Boolean
    fun saveArtworkGuideIcon(enabled: Boolean)

    fun loadGlobalPayload(): String?
    fun saveGlobalPayload(payload: String)

    fun loadProfilePayload(): String?
    fun saveProfilePayload(payload: String)

    /**
     * Profile-scoped keyword-filter state: keyword-derived indicators, per-title check
     * fingerprints and dismissals. Kept separate from the user's manually chosen indicators so a
     * keyword result never overwrites a choice the user made by hand.
     */
    fun loadKeywordFilterPayload(): String?
    fun saveKeywordFilterPayload(payload: String)

    /** Device-wide cache of episode key -> episode IMDb id (not profile-specific). */
    fun loadEpisodeImdbIdsPayload(): String?
    fun saveEpisodeImdbIdsPayload(payload: String)

    /** Device-wide cache of content id -> IMDb title id (not profile-specific). */
    fun loadTitleImdbAliasesPayload(): String?
    fun saveTitleImdbAliasesPayload(payload: String)
}
