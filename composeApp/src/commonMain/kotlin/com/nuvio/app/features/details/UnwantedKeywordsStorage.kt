package com.nuvio.app.features.details

/**
 * Persistence for the unwanted-keyword list.
 *
 * The list is account-wide and shared by every profile on the device, so this storage is
 * intentionally not profile-scoped. Per-profile switches (enabled, MDBList check and where the
 * manual check is surfaced) stay in the meta-screen settings payload.
 */
internal expect object UnwantedKeywordsStorage {
    fun loadPayload(): String?
    fun savePayload(payload: String)
}
