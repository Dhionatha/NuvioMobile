package com.nuvio.app.features.details

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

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
 * Holds the user's manually chosen Parents Guide compatibility indicator per IMDb id.
 *
 * The scope decides which of the two persisted maps (global or profile-scoped) is published and
 * written; switching scope never migrates or discards the other map, so both choices survive a
 * toggle back and forth.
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
        publish()
    }

    fun onProfileChanged() {
        hasLoaded = false
        globalIndicators = emptyMap()
        profileIndicators = emptyMap()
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
        publish()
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
        val updated = activeIndicators().toMutableMap()
        if (value == null) {
            updated.remove(normalizedId)
        } else {
            updated[normalizedId] = value
        }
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
        publish()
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
