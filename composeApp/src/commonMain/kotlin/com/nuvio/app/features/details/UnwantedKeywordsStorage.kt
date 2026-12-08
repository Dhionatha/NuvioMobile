package com.nuvio.app.features.details

/**
 * Persistence for the unwanted-keyword list.
 *
 * The scope is device-wide and decides which payload is active. The payloads exist in two
 * independent flavors: a global one shared by every profile and a profile-scoped one suffixed
 * with the active profile id.
 */
internal expect object UnwantedKeywordsStorage {
    fun loadScope(): String?
    fun saveScope(scope: String)

    fun loadGlobalPayload(): String?
    fun saveGlobalPayload(payload: String)

    fun loadProfilePayload(): String?
    fun saveProfilePayload(payload: String)
}
