package com.nuvio.app.features.details

import android.content.Context
import android.content.SharedPreferences

internal actual object UnwantedKeywordsStorage {
    private const val preferencesName = "nuvio_unwanted_keywords"
    private const val payloadKey = "unwanted_keywords_payload"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadPayload(): String? =
        preferences?.getString(payloadKey, null)

    actual fun savePayload(payload: String) {
        preferences
            ?.edit()
            ?.putString(payloadKey, payload)
            ?.apply()
    }
}
