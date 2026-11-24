package com.nuvio.app.features.details

import com.nuvio.app.core.storage.ProfileScopedKey
import platform.Foundation.NSUserDefaults

internal actual object ParentsGuideIndicatorStorage {
    private const val scopeKey = "parents_guide_indicator_scope"
    private const val payloadKey = "parents_guide_indicators"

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
