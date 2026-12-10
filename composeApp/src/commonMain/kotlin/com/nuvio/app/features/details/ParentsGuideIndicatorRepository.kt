package com.nuvio.app.features.details

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable

/** Where the user's indicator choices are stored. */
enum class ParentsGuideIndicatorScope(val storageId: String) {
    /** One shared map for every profile on the device. */
    GLOBAL("global"),

    /** Each profile keeps its own map. */
    PROFILE("profile"),
    ;

    companion object {
        fun fromStorageId(raw: String?): ParentsGuideIndicatorScope =
            entries.firstOrNull { it.storageId == raw } ?: PROFILE
    }
}

/** Where the compatibility indicator is rendered relative to the Parents Guide button. */
enum class ParentsGuideIndicatorPlacement(val storageId: String) {
    /** Inside the Parents Guide button itself (default). */
    ON_BUTTON("on_button"),

    /** In a separate chip right next to the Parents Guide button. */
    BESIDE("beside"),
    ;

    companion object {
        fun fromStorageId(raw: String?): ParentsGuideIndicatorPlacement =
            entries.firstOrNull { it.storageId == raw } ?: ON_BUTTON
    }
}

data class ParentsGuideIndicatorUiState(
    val scope: ParentsGuideIndicatorScope = ParentsGuideIndicatorScope.PROFILE,
    val indicators: Map<String, ParentsGuideCompatibility> = emptyMap(),
    val placement: ParentsGuideIndicatorPlacement = ParentsGuideIndicatorPlacement.ON_BUTTON,
    val floatingButton: Boolean = false,
    val artworkBadge: Boolean = true,
    val artworkGuideIcon: Boolean = true,
)

/**
 * Holds the Parents Guide compatibility indicator per IMDb id.
 *
 * Entries come from the user's manual choices and from unwanted-keyword matches; both are written
 * to the same persisted map, so a keyword hit is saved to the account and behaves like any other
 * indicator. The scope decides which of the two maps (global or profile-scoped) is published and
 * written; switching scope never migrates or discards the other map, so both survive a toggle
 * back and forth.
 */
object ParentsGuideIndicatorRepository {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    private var hasLoaded = false
    private var scope: ParentsGuideIndicatorScope = ParentsGuideIndicatorScope.PROFILE
    private var placement: ParentsGuideIndicatorPlacement = ParentsGuideIndicatorPlacement.ON_BUTTON
    private var floatingButton = false
    private var artworkBadge = true
    private var artworkGuideIcon = true
    private var globalIndicators: Map<String, ParentsGuideCompatibility> = emptyMap()
    private var profileIndicators: Map<String, ParentsGuideCompatibility> = emptyMap()
    private var keywordAutoChecked: Map<String, String> = emptyMap()
    private var keywordManualChecked: Map<String, String> = emptyMap()
    private var keywordDismissed: Map<String, String> = emptyMap()
    private var keywordSettingsFingerprint: String = ""

    private val _uiState = MutableStateFlow(ParentsGuideIndicatorUiState())
    val uiState: StateFlow<ParentsGuideIndicatorUiState> = _uiState.asStateFlow()

    /**
     * The active indicator map on its own, for artwork that only needs the choices and should
     * not recompose whenever the scope, placement or floating-button setting changes.
     */
    private val _indicators = MutableStateFlow<Map<String, ParentsGuideCompatibility>>(emptyMap())
    val indicators: StateFlow<Map<String, ParentsGuideCompatibility>> = _indicators.asStateFlow()

    /**
     * Whether the artwork badge is enabled, kept in its own flow so artwork does not recompose
     * whenever the scope, placement or floating-button setting changes.
     */
    private val _artworkBadgeEnabled = MutableStateFlow(true)
    val artworkBadgeEnabled: StateFlow<Boolean> = _artworkBadgeEnabled.asStateFlow()

    /**
     * Whether the Parents Guide icon accompanies the indicator on artwork badges, kept in its own
     * flow for the same reason as [artworkBadgeEnabled].
     */
    private val _artworkGuideIconEnabled = MutableStateFlow(true)
    val artworkGuideIconEnabled: StateFlow<Boolean> = _artworkGuideIconEnabled.asStateFlow()

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        scope = ParentsGuideIndicatorScope.fromStorageId(ParentsGuideIndicatorStorage.loadScope())
        placement = ParentsGuideIndicatorPlacement.fromStorageId(
            ParentsGuideIndicatorStorage.loadPlacement(),
        )
        floatingButton = ParentsGuideIndicatorStorage.loadFloatingButton()
        artworkBadge = ParentsGuideIndicatorStorage.loadArtworkBadge()
        artworkGuideIcon = ParentsGuideIndicatorStorage.loadArtworkGuideIcon()
        globalIndicators = decodePayload(ParentsGuideIndicatorStorage.loadGlobalPayload())
        profileIndicators = decodePayload(ParentsGuideIndicatorStorage.loadProfilePayload())
        reloadKeywordFilterState()
    }

    fun onProfileChanged() {
        hasLoaded = false
        globalIndicators = emptyMap()
        profileIndicators = emptyMap()
        keywordAutoChecked = emptyMap()
        keywordManualChecked = emptyMap()
        keywordDismissed = emptyMap()
        keywordSettingsFingerprint = ""
        scope = ParentsGuideIndicatorScope.PROFILE
        _indicators.value = emptyMap()
        _uiState.value = ParentsGuideIndicatorUiState()
        ensureLoaded()
    }

    /**
     * Re-reads the two persisted indicator maps without touching the scope or any of the other
     * device-wide settings.
     *
     * Used after account sync replaced the stored payloads; [onProfileChanged] cannot be used
     * there because it also resets the scope the user chose on this device.
     */
    fun reloadFromStorage() {
        ensureLoaded()
        globalIndicators = decodePayload(ParentsGuideIndicatorStorage.loadGlobalPayload())
        profileIndicators = decodePayload(ParentsGuideIndicatorStorage.loadProfilePayload())
        reloadKeywordFilterState()
    }

    /**
     * Replaces the persisted maps with the payloads received from account sync and republishes.
     *
     * A payload without any usable entry never overwrites the local map: an account blob written
     * by a version that did not know these fields (or one that failed to decode) must not wipe
     * the choices the user already made on this device.
     */
    fun applySyncPayloads(globalPayload: String?, profilePayload: String?) {
        if (!globalPayload.isNullOrBlank() && decodePayload(globalPayload).isNotEmpty()) {
            ParentsGuideIndicatorStorage.saveGlobalPayload(globalPayload)
        }
        if (!profilePayload.isNullOrBlank() && decodePayload(profilePayload).isNotEmpty()) {
            ParentsGuideIndicatorStorage.saveProfilePayload(profilePayload)
        }
        reloadFromStorage()
    }

    fun setScope(newScope: ParentsGuideIndicatorScope) {
        ensureLoaded()
        if (scope == newScope) return
        scope = newScope
        ParentsGuideIndicatorStorage.saveScope(newScope.storageId)
        publish()
    }

    fun setPlacement(newPlacement: ParentsGuideIndicatorPlacement) {
        ensureLoaded()
        if (placement == newPlacement) return
        placement = newPlacement
        ParentsGuideIndicatorStorage.savePlacement(newPlacement.storageId)
        publish()
    }

    fun setFloatingButton(enabled: Boolean) {
        ensureLoaded()
        if (floatingButton == enabled) return
        floatingButton = enabled
        ParentsGuideIndicatorStorage.saveFloatingButton(enabled)
        publish()
    }

    /** Whether the content indicator badge is shown on artwork (covers and thumbnails). */
    fun setArtworkBadge(enabled: Boolean) {
        ensureLoaded()
        if (artworkBadge == enabled) return
        artworkBadge = enabled
        ParentsGuideIndicatorStorage.saveArtworkBadge(enabled)
        publish()
    }

    /** Whether the Parents Guide icon is shown alongside the indicator on artwork badges. */
    fun setArtworkGuideIcon(enabled: Boolean) {
        ensureLoaded()
        if (artworkGuideIcon == enabled) return
        artworkGuideIcon = enabled
        ParentsGuideIndicatorStorage.saveArtworkGuideIcon(enabled)
        publish()
    }

    fun setIndicator(imdbId: String, value: ParentsGuideCompatibility?) {
        ensureLoaded()
        val normalizedId = imdbId.trim().takeIf { it.isNotEmpty() } ?: return
        dismissKeywordFlag(normalizedId)
        val updated = activeIndicators().toMutableMap()
        if (value == null) {
            updated.remove(normalizedId)
        } else {
            updated[normalizedId] = value
        }
        persistActiveIndicators(updated)
        publish()
    }

    /**
     * Writes one keyword-derived match to the active map and its storage payload.
     *
     * Unlike [setIndicator], this is not a user decision, so it must not dismiss the automatic
     * check or record a dismissal.
     */
    private fun storeActiveIndicator(imdbId: String, value: ParentsGuideCompatibility) {
        persistActiveIndicators(activeIndicators() + (imdbId to value))
    }

    private fun persistActiveIndicators(updated: Map<String, ParentsGuideCompatibility>) {
        when (scope) {
            ParentsGuideIndicatorScope.GLOBAL -> {
                globalIndicators = updated
                ParentsGuideIndicatorStorage.saveGlobalPayload(encodePayload(updated))
            }
            ParentsGuideIndicatorScope.PROFILE -> {
                profileIndicators = updated
                ParentsGuideIndicatorStorage.saveProfilePayload(encodePayload(updated))
            }
        }
    }

    /**
     * Every IMDb id that has a stored indicator, in **either** scope.
     *
     * Used by account sync to decide which id-cache entries are worth uploading: an alias or
     * episode id only matters remotely if some synced indicator map can consume it, and both the
     * global and the profile map travel in the same blob — so an id flagged in the non-active
     * scope still qualifies.
     */
    fun allIndicatorIds(): Set<String> {
        ensureLoaded()
        return globalIndicators.keys + profileIndicators.keys
    }

    /**
     * Reconciles the keyword-check bookkeeping with the current unwanted-keyword settings.
     *
     * Turning the feature off or changing the configured list only forgets which titles were
     * already checked, allowing a fresh lookup. Indicators already stored on the account are kept:
     * once a match is saved it behaves like any other indicator and is only removed by the user.
     */
    fun onUnwantedKeywordsSettingsChanged() {
        if (!hasLoaded) {
            ensureLoaded()
            return
        }
        reconcileKeywordFilterSettings()
    }

    internal fun isLoaded(): Boolean = hasLoaded

    /**
     * Whether the automatic TMDB check still has work to do for [imdbId].
     *
     * Any stored indicator (manual or keyword-derived) suppresses the automatic check. A completed
     * manual check, a previous automatic check or an explicit dismissal for the current settings
     * fingerprint also suppresses it, so the same title is not checked again until the settings
     * change.
     */
    fun shouldRunAutoKeywordCheck(
        imdbId: String,
        settings: UnwantedKeywordsSettings,
    ): Boolean {
        ensureLoaded()
        if (!settings.enabled || settings.normalizedKeywords.isEmpty()) return false
        val normalizedId = imdbId.trim()
        if (normalizedId.isEmpty()) return false
        if (normalizedId in activeIndicators()) return false
        val fingerprint = settings.fingerprint
        if (keywordDismissed[normalizedId] == fingerprint) return false
        if (keywordManualChecked[normalizedId] == fingerprint) return false
        if (keywordAutoChecked[normalizedId] == fingerprint) return false
        return true
    }

    /**
     * Stores the outcome of a keyword check for one title.
     *
     * A match writes the indicator chosen by the category that matched: [ParentsGuideCompatibility.IDENTIFIED]
     * for an inappropriate category or [ParentsGuideCompatibility.POSSIBLE] for a possible-alert
     * one. An existing [ParentsGuideCompatibility.IDENTIFIED] is never downgraded to
     * [ParentsGuideCompatibility.POSSIBLE]. A confirmed no-match only records that the title was
     * checked: an indicator already saved is never erased behind the user's back. Results computed
     * for settings that changed while the request was in flight are dropped.
     */
    fun recordKeywordCheck(
        imdbId: String,
        settings: UnwantedKeywordsSettings,
        manual: Boolean,
        matchedKeyword: String?,
        matchedKind: UnwantedKeywordCategoryKind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
    ) {
        ensureLoaded()
        val normalizedId = imdbId.trim()
        if (normalizedId.isEmpty() || !settings.enabled) return
        if (settings.fingerprint != currentUnwantedKeywordsSettings().fingerprint) return
        // An automatic result that lands after the user picked or cleared the indicator must not
        // overwrite the stored choice; a manual check is an explicit request, so it still runs.
        if (!manual && keywordDismissed[normalizedId] == settings.fingerprint) return

        if (matchedKeyword != null) {
            val current = activeIndicators()[normalizedId]
            val next = if (current == ParentsGuideCompatibility.IDENTIFIED) {
                current
            } else {
                matchedKind.indicator
            }
            storeActiveIndicator(normalizedId, next)
        }
        val fingerprint = settings.fingerprint
        if (manual) {
            keywordManualChecked = keywordManualChecked + (normalizedId to fingerprint)
            keywordAutoChecked = keywordAutoChecked - normalizedId
        } else {
            keywordAutoChecked = keywordAutoChecked + (normalizedId to fingerprint)
        }
        persistKeywordFilterState()
        publish()
    }

    private fun currentUnwantedKeywordsSettings(): UnwantedKeywordsSettings =
        MetaScreenSettingsRepository.persistedUnwantedKeywordsSettings()

    private fun reconcileKeywordFilterSettings() {
        val settings = currentUnwantedKeywordsSettings()
        val fingerprint = settings.fingerprint
        if (!settings.enabled || keywordSettingsFingerprint != fingerprint) {
            resetKeywordFilterState()
        }
        keywordSettingsFingerprint = fingerprint
        persistKeywordFilterState()
        publish()
    }

    private fun resetKeywordFilterState() {
        keywordAutoChecked = emptyMap()
        keywordManualChecked = emptyMap()
        keywordDismissed = emptyMap()
    }

    /**
     * A user picking or clearing the indicator is an explicit decision about this title. Forget
     * the keyword-check bookkeeping and remember the current settings fingerprint so the automatic
     * check does not immediately put an indicator back.
     */
    private fun dismissKeywordFlag(imdbId: String) {
        keywordAutoChecked = keywordAutoChecked - imdbId
        keywordManualChecked = keywordManualChecked - imdbId
        val settings = currentUnwantedKeywordsSettings()
        if (settings.enabled) {
            keywordDismissed = keywordDismissed + (imdbId to settings.fingerprint)
        } else {
            keywordDismissed = keywordDismissed - imdbId
        }
        persistKeywordFilterState()
    }

    /**
     * Loads the persisted keyword state and reconciles it with the settings, reading them straight
     * from storage when the settings repository has not loaded yet.
     */
    private fun reloadKeywordFilterState() {
        loadKeywordFilterState()
        reconcileKeywordFilterSettings()
    }

    private fun loadKeywordFilterState() {
        val payload = ParentsGuideIndicatorStorage.loadKeywordFilterPayload()
        if (payload.isNullOrBlank()) {
            resetKeywordFilterState()
            keywordSettingsFingerprint = ""
            return
        }
        val parsed = runCatching {
            json.decodeFromString<StoredKeywordFilterState>(payload)
        }.getOrNull()
        if (parsed == null) {
            resetKeywordFilterState()
            keywordSettingsFingerprint = ""
            return
        }
        keywordSettingsFingerprint = parsed.settingsFingerprint
        keywordAutoChecked = parsed.autoChecked
            .filter { (imdbId, fingerprint) -> imdbId.isNotBlank() && fingerprint.isNotBlank() }
        keywordManualChecked = parsed.manualChecked
            .filter { (imdbId, fingerprint) -> imdbId.isNotBlank() && fingerprint.isNotBlank() }
        keywordDismissed = parsed.dismissed
            .filter { (imdbId, fingerprint) -> imdbId.isNotBlank() && fingerprint.isNotBlank() }
    }

    private fun persistKeywordFilterState() {
        ParentsGuideIndicatorStorage.saveKeywordFilterPayload(
            json.encodeToString(
                StoredKeywordFilterState(
                    settingsFingerprint = keywordSettingsFingerprint,
                    autoChecked = keywordAutoChecked,
                    manualChecked = keywordManualChecked,
                    dismissed = keywordDismissed,
                ),
            ),
        )
    }

    private fun activeIndicators(): Map<String, ParentsGuideCompatibility> = when (scope) {
        ParentsGuideIndicatorScope.GLOBAL -> globalIndicators
        ParentsGuideIndicatorScope.PROFILE -> profileIndicators
    }

    private fun publish() {
        val active = activeIndicators()
        _indicators.value = active
        _artworkBadgeEnabled.value = artworkBadge
        _artworkGuideIconEnabled.value = artworkGuideIcon
        _uiState.value = ParentsGuideIndicatorUiState(
            scope = scope,
            indicators = active,
            placement = placement,
            floatingButton = floatingButton,
            artworkBadge = artworkBadge,
            artworkGuideIcon = artworkGuideIcon,
        )
    }

    private fun decodePayload(payload: String?): Map<String, ParentsGuideCompatibility> {
        if (payload.isNullOrBlank()) return emptyMap()
        val raw = runCatching {
            json.decodeFromString<Map<String, String>>(payload)
        }.getOrDefault(emptyMap())
        return raw.mapNotNull { (imdbId, stateId) ->
            ParentsGuideCompatibility.fromStorageId(stateId)
                ?.takeIf { imdbId.isNotBlank() }
                ?.let { imdbId to it }
        }.toMap()
    }

    private fun encodePayload(indicators: Map<String, ParentsGuideCompatibility>): String =
        json.encodeToString(
            indicators.mapValues { (_, value) -> value.storageId },
        )
}

@Serializable
private data class StoredKeywordFilterState(
    val settingsFingerprint: String = "",
    val autoChecked: Map<String, String> = emptyMap(),
    val manualChecked: Map<String, String> = emptyMap(),
    val dismissed: Map<String, String> = emptyMap(),
)
