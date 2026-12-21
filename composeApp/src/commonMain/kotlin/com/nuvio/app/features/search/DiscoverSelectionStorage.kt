package com.nuvio.app.features.search

import kotlinx.serialization.json.JsonObject

internal expect object DiscoverSelectionStorage {
    fun loadCatalogKey(): String?
    fun saveCatalogKey(catalogKey: String)
    fun loadStreamingProviderIds(): String?
    fun saveStreamingProviderIds(providerIds: String)
    fun loadStreamingOfferFilter(): String?
    fun saveStreamingOfferFilter(offerFilter: String)
    fun loadMyStreamingProviderIds(): String?
    fun saveMyStreamingProviderIds(providerIds: String)
    fun loadProviderClassification(mediaTypeValue: String): String?
    fun saveProviderClassification(mediaTypeValue: String, value: String)
    fun loadStreamingModeEngaged(): Boolean?
    fun saveStreamingModeEngaged(enabled: Boolean)
    fun loadStreamingSelectionsByFacet(): String?
    fun saveStreamingSelectionsByFacet(value: String)
    fun exportToSyncPayload(): JsonObject
    fun replaceFromSyncPayload(payload: JsonObject)
}
