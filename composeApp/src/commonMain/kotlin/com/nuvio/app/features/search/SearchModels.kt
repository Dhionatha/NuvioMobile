package com.nuvio.app.features.search

import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.collection.StreamingOfferFilter
import com.nuvio.app.features.settings.StreamingServicesLayout
import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.HomeCatalogSection

enum class SearchEmptyStateReason {
    NoActiveAddons,
    NoSearchCatalogs,
    NoResults,
    RequestFailed,
}

data class SearchUiState(
    val isLoading: Boolean = false,
    val sections: List<HomeCatalogSection> = emptyList(),
    val emptyStateReason: SearchEmptyStateReason? = null,
    val errorMessage: String? = null,
)

enum class DiscoverEmptyStateReason {
    NoActiveAddons,
    NoDiscoverCatalogs,
    NoResults,
    RequestFailed,
    StreamingFilterNoResults,
}

/** Progress of a provider offer-classification derivation run. */
data class ProviderClassificationProgress(
    val done: Int,
    val total: Int,
    val running: Boolean,
)

data class DiscoverCatalogOption(
    val key: String,
    val addonName: String,
    val manifestUrl: String,
    val type: String,
    val catalogId: String,
    val catalogName: String,
    val genreOptions: List<String> = emptyList(),
    val genreRequired: Boolean = false,
    val supportsPagination: Boolean = false,
    val server: CatalogTarget.Server? = null,
)

data class DiscoverUiState(
    val typeOptions: List<String> = emptyList(),
    val selectedType: String? = null,
    val catalogOptions: List<DiscoverCatalogOption> = emptyList(),
    val selectedCatalogKey: String? = null,
    val selectedGenre: String? = null,
    val items: List<MetaPreview> = emptyList(),
    val isLoading: Boolean = false,
    val nextSkip: Int? = null,
    val consecutiveDuplicatePages: Int = 0,
    val emptyStateReason: DiscoverEmptyStateReason? = null,
    val errorMessage: String? = null,
    val selectedStreamingProviders: Set<Int> = emptySet(),
    val myStreamingProviders: Set<Int> = emptySet(),
    val streamingProviderOptions: List<MetaWatchProvider> = emptyList(),
    val streamingProvidersAvailable: Boolean = false,
    val streamingOfferFilter: StreamingOfferFilter = StreamingOfferFilter.ALL,
    val classifiedSubscriptionProviders: Set<Int> = emptySet(),
    val classifiedFreeProviders: Set<Int> = emptySet(),
    val classifiedRentBuyProviders: Set<Int> = emptySet(),
    val streamingServicesEnabled: Boolean = true,
    val streamingServicesLayout: StreamingServicesLayout = StreamingServicesLayout.SHEET,
    val typeStreamingProviderIds: Set<Int> = emptySet(),
    val tmdbGenreOptions: List<String> = emptyList(),
    val isTmdbDiscoverActive: Boolean = false,
) {
    val selectedCatalog: DiscoverCatalogOption?
        get() = catalogOptions.firstOrNull { it.key == selectedCatalogKey }

    val genreOptions: List<String>
        get() = if (isTmdbDiscoverActive) tmdbGenreOptions else selectedCatalog?.genreOptions.orEmpty()

    val canLoadMore: Boolean
        get() = nextSkip != null
}
