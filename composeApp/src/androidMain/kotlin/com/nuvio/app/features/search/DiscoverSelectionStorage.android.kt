package com.nuvio.app.features.search

import android.content.Context
import android.content.SharedPreferences
import com.nuvio.app.core.storage.ProfileScopedKey
import com.nuvio.app.core.sync.decodeSyncBoolean
import com.nuvio.app.core.sync.decodeSyncString
import com.nuvio.app.core.sync.encodeSyncBoolean
import com.nuvio.app.core.sync.encodeSyncString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

actual object DiscoverSelectionStorage {
    private const val preferencesName = "nuvio_discover_selection"
    private const val catalogKey = "discover_catalog_key"
    private const val streamingProviderIdsKey = "discover_streaming_provider_ids"
    private const val streamingOfferFilterKey = "discover_streaming_offer_filter"
    private const val myStreamingProviderIdsKey = "discover_my_streaming_provider_ids"
    private const val providerClassificationKeyPrefix = "discover_provider_classification_"
    private const val streamingModeEngagedKey = "discover_streaming_mode_engaged"
    private const val streamingSelectionsByFacetKey = "discover_streaming_selections_by_facet"
    private val streamingSyncKeys = listOf(
        streamingSelectionsByFacetKey,
        streamingOfferFilterKey,
        myStreamingProviderIdsKey,
        streamingModeEngagedKey,
    )

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadCatalogKey(): String? =
        preferences?.getString(ProfileScopedKey.of(catalogKey), null)

    actual fun saveCatalogKey(catalogKey: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(DiscoverSelectionStorage.catalogKey), catalogKey)
            ?.apply()
    }

    actual fun loadStreamingProviderIds(): String? =
        preferences?.getString(ProfileScopedKey.of(streamingProviderIdsKey), null)

    actual fun saveStreamingProviderIds(providerIds: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(streamingProviderIdsKey), providerIds)
            ?.apply()
    }

    actual fun loadStreamingOfferFilter(): String? =
        preferences?.getString(ProfileScopedKey.of(streamingOfferFilterKey), null)

    actual fun saveStreamingOfferFilter(offerFilter: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(streamingOfferFilterKey), offerFilter)
            ?.apply()
    }

    actual fun loadMyStreamingProviderIds(): String? =
        preferences?.getString(ProfileScopedKey.of(myStreamingProviderIdsKey), null)

    actual fun saveMyStreamingProviderIds(providerIds: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(myStreamingProviderIdsKey), providerIds)
            ?.apply()
    }

    actual fun loadProviderClassification(mediaTypeValue: String): String? =
        preferences?.getString(ProfileScopedKey.of("$providerClassificationKeyPrefix$mediaTypeValue"), null)

    actual fun saveProviderClassification(mediaTypeValue: String, value: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of("$providerClassificationKeyPrefix$mediaTypeValue"), value)
            ?.apply()
    }

    actual fun loadStreamingModeEngaged(): Boolean? =
        preferences?.let { prefs ->
            val key = ProfileScopedKey.of(streamingModeEngagedKey)
            if (prefs.contains(key)) prefs.getBoolean(key, false) else null
        }

    actual fun saveStreamingModeEngaged(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(ProfileScopedKey.of(streamingModeEngagedKey), enabled)
            ?.apply()
    }

    actual fun loadStreamingSelectionsByFacet(): String? =
        preferences?.getString(ProfileScopedKey.of(streamingSelectionsByFacetKey), null)

    actual fun saveStreamingSelectionsByFacet(value: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(streamingSelectionsByFacetKey), value)
            ?.apply()
    }

    actual fun exportToSyncPayload(): JsonObject = buildJsonObject {
        loadStreamingSelectionsByFacet()?.let { put(streamingSelectionsByFacetKey, encodeSyncString(it)) }
        loadStreamingOfferFilter()?.let { put(streamingOfferFilterKey, encodeSyncString(it)) }
        loadMyStreamingProviderIds()?.let { put(myStreamingProviderIdsKey, encodeSyncString(it)) }
        loadStreamingModeEngaged()?.let { put(streamingModeEngagedKey, encodeSyncBoolean(it)) }
    }

    actual fun replaceFromSyncPayload(payload: JsonObject) {
        val localSelectionsByFacet = loadStreamingSelectionsByFacet()
        val localOfferFilter = loadStreamingOfferFilter()
        val localMyServices = loadMyStreamingProviderIds()
        val localModeEngaged = loadStreamingModeEngaged()
        preferences?.edit()?.apply {
            streamingSyncKeys.forEach { remove(ProfileScopedKey.of(it)) }
        }?.apply()
        payload.decodeSyncString(streamingSelectionsByFacetKey)?.let(::saveStreamingSelectionsByFacet)
            ?: localSelectionsByFacet?.let(::saveStreamingSelectionsByFacet)
        payload.decodeSyncString(streamingOfferFilterKey)?.let(::saveStreamingOfferFilter)
            ?: localOfferFilter?.let(::saveStreamingOfferFilter)
        payload.decodeSyncString(myStreamingProviderIdsKey)?.let(::saveMyStreamingProviderIds)
            ?: localMyServices?.let(::saveMyStreamingProviderIds)
        payload.decodeSyncBoolean(streamingModeEngagedKey)?.let(::saveStreamingModeEngaged)
            ?: localModeEngaged?.let(::saveStreamingModeEngaged)
    }
}
