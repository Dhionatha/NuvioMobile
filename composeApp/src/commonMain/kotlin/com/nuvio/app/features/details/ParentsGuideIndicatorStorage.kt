package com.nuvio.app.features.details

/**
 * Persistence for the user's Parents Guide indicator choices.
 *
 * The scope setting is device-wide (it decides where choices are written), while the indicator
 * payloads exist in two independent flavors: a global one shared by every profile and a
 * profile-scoped one suffixed with the active profile id.
 */
internal expect object ParentsGuideIndicatorStorage {
    fun loadScope(): String?
    fun saveScope(scope: String)

    fun loadGlobalPayload(): String?
    fun saveGlobalPayload(payload: String)

    fun loadProfilePayload(): String?
    fun saveProfilePayload(payload: String)
}
