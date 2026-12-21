package com.nuvio.app.features.search

import com.nuvio.app.core.storage.ProfileScopedKey
import com.nuvio.app.core.sync.decodeSyncBoolean
import com.nuvio.app.core.sync.decodeSyncString
import com.nuvio.app.core.sync.encodeSyncBoolean
import com.nuvio.app.core.sync.encodeSyncString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import platform.Foundation.NSUserDefaults

actual object DiscoverSelectionStorage {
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

    actual fun loadCatalogKey(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(catalogKey))

    actual fun saveCatalogKey(catalogKey: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            catalogKey,
            forKey = ProfileScopedKey.of(DiscoverSelectionStorage.catalogKey),
        )
    }

    actual fun loadStreamingProviderIds(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(streamingProviderIdsKey))

    actual fun saveStreamingProviderIds(providerIds: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            providerIds,
            forKey = ProfileScopedKey.of(streamingProviderIdsKey),
        )
    }

    actual fun loadStreamingOfferFilter(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(streamingOfferFilterKey))

    actual fun saveStreamingOfferFilter(offerFilter: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            offerFilter,
            forKey = ProfileScopedKey.of(streamingOfferFilterKey),
        )
    }

    actual fun loadMyStreamingProviderIds(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(myStreamingProviderIdsKey))

    actual fun saveMyStreamingProviderIds(providerIds: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            providerIds,
            forKey = ProfileScopedKey.of(myStreamingProviderIdsKey),
        )
    }

    actual fun loadProviderClassification(mediaTypeValue: String): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(
            ProfileScopedKey.of("$providerClassificationKeyPrefix$mediaTypeValue"),
        )

    actual fun saveProviderClassification(mediaTypeValue: String, value: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            value,
            forKey = ProfileScopedKey.of("$providerClassificationKeyPrefix$mediaTypeValue"),
        )
    }

    actual fun loadStreamingModeEngaged(): Boolean? {
        val defaults = NSUserDefaults.standardUserDefaults
        val key = ProfileScopedKey.of(streamingModeEngagedKey)
        return if (defaults.objectForKey(key) != null) {
            defaults.boolForKey(key)
        } else {
            null
        }
    }

    actual fun saveStreamingModeEngaged(enabled: Boolean) {
        NSUserDefaults.standardUserDefaults.setBool(
            enabled,
            forKey = ProfileScopedKey.of(streamingModeEngagedKey),
        )
    }

    actual fun loadStreamingSelectionsByFacet(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(streamingSelectionsByFacetKey))

    actual fun saveStreamingSelectionsByFacet(value: String) {
        NSUserDefaults.standardUserDefaults.setObject(
            value,
            forKey = ProfileScopedKey.of(streamingSelectionsByFacetKey),
        )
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
        streamingSyncKeys.forEach { key ->
            NSUserDefaults.standardUserDefaults.removeObjectForKey(ProfileScopedKey.of(key))
        }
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
