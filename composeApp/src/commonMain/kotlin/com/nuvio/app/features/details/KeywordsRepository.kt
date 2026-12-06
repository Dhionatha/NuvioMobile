package com.nuvio.app.features.details

import com.nuvio.app.features.mdblist.MdbListMetadataService
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal object KeywordsRepository {
    suspend fun fetch(
        meta: MetaDetails,
        fallbackItemId: String,
        sources: Set<MetaKeywordSource>,
    ): List<String> {
        if (sources.isEmpty()) return emptyList()

        return coroutineScope {
            val tmdbKeywords = async {
                if (MetaKeywordSource.TMDB !in sources) return@async emptyList()
                val tmdbId = TmdbService.ensureTmdbId(
                    videoId = meta.id,
                    mediaType = meta.type,
                    fallbackImdbId = meta.imdbId ?: fallbackItemId.takeIf { it.trim().startsWith("tt", ignoreCase = true) },
                ) ?: return@async emptyList()
                TmdbService.fetchKeywords(tmdbId = tmdbId, mediaType = meta.type).orEmpty()
            }
            val imdbKeywords = async {
                if (MetaKeywordSource.IMDB !in sources) return@async emptyList()
                MdbListSettingsRepository.ensureLoaded()
                MdbListMetadataService.fetchKeywords(
                    meta = meta,
                    fallbackItemId = fallbackItemId,
                    settings = MdbListSettingsRepository.snapshot(),
                )
            }

            mergeKeywords(listOf(tmdbKeywords.await(), imdbKeywords.await()))
        }
    }
}
