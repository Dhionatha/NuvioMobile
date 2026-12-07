package com.nuvio.app.features.details

import platform.Foundation.NSUserDefaults

internal actual object UnwantedKeywordsStorage {
    private const val payloadKey = "unwanted_keywords_payload"

    actual fun loadPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(payloadKey)

    actual fun savePayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = payloadKey)
    }
}
