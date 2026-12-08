package com.nuvio.app.features.details

import com.nuvio.app.core.storage.ProfileScopedKey
import platform.Foundation.NSUserDefaults

internal actual object UnwantedKeywordsStorage {
    private const val scopeKey = "unwanted_keywords_scope"
    private const val payloadKey = "unwanted_keywords_payload"

    actual fun loadScope(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(scopeKey)

    actual fun saveScope(scope: String) {
        NSUserDefaults.standardUserDefaults.setObject(scope, forKey = scopeKey)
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
}
