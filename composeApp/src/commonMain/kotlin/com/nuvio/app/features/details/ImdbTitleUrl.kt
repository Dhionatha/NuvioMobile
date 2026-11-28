package com.nuvio.app.features.details

import com.nuvio.app.features.home.MetaPreview

private val ImdbTitleIdPattern = Regex("tt\\d+")

/**
 * Canonical IMDb title page URL for this meta.
 *
 * Prefers the explicit [MetaDetails.imdbId] reported by the metadata provider and falls back to a
 * Stremio-style `tt...` content id. Returns `null` when no IMDb title id is available, so callers can
 * keep the rating non-interactive instead of opening a broken page.
 */
internal fun MetaDetails.imdbTitleUrl(): String? =
    imdbTitleId()?.let { titleId -> "https://www.imdb.com/title/$titleId/" }

/**
 * IMDb Parents Guide URL for this meta, following the same title id resolution as [imdbTitleUrl].
 *
 * Returns `null` when no IMDb title id is available, so the details screen can hide the shortcut
 * instead of opening a broken page.
 */
internal fun MetaDetails.imdbParentsGuideUrl(): String? =
    imdbTitleId()?.let(::imdbParentsGuideUrl)

/** IMDb Parents Guide URL for a resolved IMDb title id, or `null` when [tconst] is not one. */
internal fun imdbParentsGuideUrl(tconst: String): String? =
    ImdbTitleIdPattern.find(tconst)?.value?.let { titleId ->
        "https://www.imdb.com/title/$titleId/parentalguide/"
    }

/**
 * Resolved IMDb title id for this meta (explicit id first, `tt...` content id second), or `null`.
 *
 * When the meta is keyed by a content id (`tmdb:603`, `trakt:12`) the pair may already be known
 * from an earlier details load, so the persisted alias is used as a last resort. The alias is
 * recorded before the meta is published, so the value is stable by the time this runs.
 */
internal fun MetaDetails.imdbTitleId(): String? =
    sequenceOf(imdbId, id)
        .mapNotNull { candidate -> candidate?.let { ImdbTitleIdPattern.find(it)?.value } }
        .firstOrNull()
        ?: TitleImdbAliases.get(id)

/**
 * Resolved IMDb title id for a catalog preview (explicit id first, `tt...` content id second), or
 * `null` when neither is an IMDb id.
 *
 * Catalog ids follow the Stremio convention, where an IMDb title shows up as `tt...`; addons that
 * report a TMDB-style id can still provide the IMDb id explicitly. Content-id aliases are
 * deliberately not consulted here: previews are rendered in lists that must react to an alias
 * being recorded later, so the artwork helpers resolve [TitleImdbAliases] while composing.
 */
internal fun MetaPreview.imdbTitleId(): String? =
    sequenceOf(imdbId, id)
        .mapNotNull { candidate -> candidate?.let { ImdbTitleIdPattern.find(it)?.value } }
        .firstOrNull()
