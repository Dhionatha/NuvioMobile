package com.nuvio.app.features.details

import com.nuvio.app.features.mdblist.MdbListMetadataService
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal sealed interface KeywordCheckResult {
    /** At least one configured keyword matched. */
    data class Matched(val match: UnwantedKeywordMatch) : KeywordCheckResult

    /** Every source that answered returned no matching keyword. */
    data object NoMatch : KeywordCheckResult

    /** No source could confirm a result, so the previous state must be left untouched. */
    data object Failed : KeywordCheckResult

    /** The feature is disabled, no keywords are configured, or an automatic check is not needed. */
    data object Skipped : KeywordCheckResult
}

/**
 * Runs the unwanted-keyword check for one title.
 *
 * Automatic checks query TMDB only. Manual checks always query TMDB and, when the user opted in,
 * also ask MDBList for its IMDb keywords. A failed TMDB request is reported as [KeywordCheckResult.Failed]
 * so the caller does not mistake it for a confirmed no-match and erase a previous flag.
 */
internal object KeywordFilterRepository {
    suspend fun check(
        meta: MetaDetails,
        fallbackItemId: String,
        imdbId: String,
        settings: UnwantedKeywordsSettings,
        manual: Boolean,
    ): KeywordCheckResult {
        if (!settings.enabled || settings.normalizedKeywords.isEmpty()) {
            return KeywordCheckResult.Skipped
        }
        if (!manual && !ParentsGuideIndicatorRepository.shouldRunAutoKeywordCheck(imdbId, settings)) {
            return KeywordCheckResult.Skipped
        }

        val (tmdbKeywords, mdbListKeywords) = coroutineScope {
            val tmdb = async { fetchTmdbKeywords(meta, fallbackItemId) }
            val mdbList = async {
                if (manual && settings.checkMdbList) {
                    fetchMdbListKeywords(meta, fallbackItemId)
                } else {
                    null
                }
            }
            tmdb.await() to mdbList.await()
        }

        if (tmdbKeywords == null && mdbListKeywords == null) {
            return KeywordCheckResult.Failed
        }

        val matched = findMatchingUnwantedKeyword(
            keywords = tmdbKeywords.orEmpty() + mdbListKeywords.orEmpty(),
            categories = settings.categories,
        )
        if (matched == null && tmdbKeywords == null) {
            // MDBList alone cannot confirm the automatic TMDB check, so a no-match there must not
            // mark the title as checked and suppress the later automatic lookup.
            return KeywordCheckResult.Failed
        }
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = imdbId,
            settings = settings,
            manual = manual,
            matchedKeyword = matched?.keyword,
            matchedKind = matched?.kind ?: UnwantedKeywordCategoryKind.INAPPROPRIATE,
        )
        return if (matched != null) {
            KeywordCheckResult.Matched(matched)
        } else {
            KeywordCheckResult.NoMatch
        }
    }

    private suspend fun fetchTmdbKeywords(
        meta: MetaDetails,
        fallbackItemId: String,
    ): List<String>? {
        val tmdbId = TmdbService.ensureTmdbId(
            videoId = meta.id,
            mediaType = meta.type,
            fallbackImdbId = meta.imdbId
                ?: fallbackItemId.takeIf { it.trim().startsWith("tt", ignoreCase = true) },
        ) ?: return null
        return TmdbService.fetchKeywords(tmdbId = tmdbId, mediaType = meta.type)
    }

    private suspend fun fetchMdbListKeywords(
        meta: MetaDetails,
        fallbackItemId: String,
    ): List<String>? {
        MdbListSettingsRepository.ensureLoaded()
        val settings = MdbListSettingsRepository.snapshot()
        val canFetch = MdbListMetadataService.shouldFetchKeywordsForMeta(
            meta = meta,
            fallbackItemId = fallbackItemId,
            settings = settings,
        )
        if (!canFetch) return null
        return runCatching {
            MdbListMetadataService.fetchKeywords(
                meta = meta,
                fallbackItemId = fallbackItemId,
                settings = settings,
            )
        }.getOrNull()
    }
}
