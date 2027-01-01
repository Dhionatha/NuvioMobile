package com.nuvio.app.features.player.skip

import com.nuvio.app.features.simkl.SimklApi
import com.nuvio.app.features.simkl.SimklApiRequest
import com.nuvio.app.features.simkl.SimklAuthRepository
import com.nuvio.app.features.simkl.SimklConfig
import com.nuvio.app.features.simkl.SimklHttpMethod
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

internal object SimklIdResolver {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class ResolvedIds(
        val simklId: Long,
        val type: String,
        val mal: String? = null,
        val anilist: String? = null,
        val kitsu: String? = null,
        val imdb: String? = null,
        val tvdbSeason: Int? = null
    )

    data class EpisodeMapping(
        val animeEpisode: Int,
        val tvdbSeason: Int,
        val tvdbEpisode: Int
    )

    private val idsCache = HashMap<String, ResolvedIds?>()
    private val episodeCache = HashMap<Long, List<EpisodeMapping>>()
    private val animeSeasonCache = HashMap<String, List<AnimeSeasonEntry>>()

    /**
     * Simkl catalog reads go through [SimklApi] so requests carry the client credentials,
     * a descriptive User-Agent and the user token when the endpoint demands one. The
     * `/search/id` lookup now answers 401 `user_token_required` without a token, which
     * the previous raw unauthenticated calls silently turned into "title not found".
     */
    private suspend fun simklGet(
        path: String,
        query: Map<String, String> = emptyMap(),
        requiresAuthentication: Boolean,
    ): String =
        SimklApi.client.execute(
            SimklApiRequest(
                method = SimklHttpMethod.GET,
                path = path,
                query = query,
                requiresAuthentication = requiresAuthentication,
            ),
        ).body

    /** [onFailure] tells a request that failed apart from a title Simkl does not know. */
    suspend fun resolveIds(
        source: String,
        id: String,
        contentTypeHint: String? = null,
        onFailure: () -> Unit = {},
    ): ResolvedIds? {
        val cacheKey = if (contentTypeHint != null) "$source:$id:$contentTypeHint" else "$source:$id"
        idsCache[cacheKey]?.let { return it }
        if (SimklConfig.CLIENT_ID.isBlank()) return null

        return try {
            // Without a user token the lookup cannot run at all. Treat that like a missing
            // client id (neutral unavailable, no onFailure) so callers that only cache
            // complete lookups — skip-intro — keep caching their other sources.
            if (SimklAuthRepository.authorizedAccessToken().isNullOrBlank()) return null
            val searchText = simklGet("/search/id", mapOf(source to id), requiresAuthentication = true)
            val results = json.parseToJsonElement(searchText).jsonArray
            if (results.isEmpty()) return null

            val matchedResult = if (contentTypeHint != null) {
                val expectedTypes = when (contentTypeHint.lowercase()) {
                    "movie", "film" -> setOf("movie")
                    "series", "tv", "show", "tvshow" -> setOf("show", "tv")
                    "anime" -> setOf("anime")
                    else -> emptySet()
                }
                results.firstOrNull { entry ->
                    val t = entry.jsonObject["type"]?.jsonPrimitive?.content
                    t != null && t in expectedTypes
                } ?: results[0]
            } else {
                results[0]
            }

            val simklId = matchedResult.jsonObject["ids"]?.jsonObject?.get("simkl")?.jsonPrimitive?.long ?: return null

            val type = matchedResult.jsonObject["type"]?.jsonPrimitive?.content ?: "anime"
            val mediaType = when (type) {
                "movie" -> "movies"
                "show" -> "tv"
                else -> "anime"
            }

            val detailsText = simklGet(
                "/$mediaType/$simklId",
                mapOf("extended" to "full"),
                requiresAuthentication = false,
            )
            val details = json.parseToJsonElement(detailsText).jsonObject
            val ids = details["ids"]?.jsonObject

            ResolvedIds(
                simklId = simklId,
                type = mediaType,
                mal = ids?.get("mal")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                anilist = ids?.get("anilist")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                kitsu = ids?.get("kitsu")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                imdb = ids?.get("imdb")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                tvdbSeason = details["season"]?.jsonPrimitive?.int?.takeIf { it > 0 }
            ).also { idsCache[cacheKey] = it }
        } catch (_: Exception) {
            onFailure()
            null
        }
    }

    suspend fun getEpisodeMapping(
        simklId: Long,
        type: String = "anime",
        onFailure: () -> Unit = {},
    ): List<EpisodeMapping> {
        episodeCache[simklId]?.let { return it }
        if (SimklConfig.CLIENT_ID.isBlank()) return emptyList()

        return try {
            val text = simklGet("/$type/episodes/$simklId", requiresAuthentication = false)
            val episodes = json.parseToJsonElement(text).jsonArray
            val mapping = mutableListOf<EpisodeMapping>()
            for (ep in episodes) {
                val obj = ep.jsonObject
                val epNum = obj["episode"]?.jsonPrimitive?.int ?: continue
                val tvdb = obj["tvdb"]?.jsonObject ?: continue
                val tvdbSeason = tvdb["season"]?.jsonPrimitive?.int ?: continue
                val tvdbEpisode = tvdb["episode"]?.jsonPrimitive?.int ?: continue
                if (epNum > 0 && tvdbSeason > 0 && tvdbEpisode > 0) {
                    mapping.add(EpisodeMapping(epNum, tvdbSeason, tvdbEpisode))
                }
            }
            mapping.also { episodeCache[simklId] = it }
        } catch (_: Exception) {
            onFailure()
            emptyList()
        }
    }

    suspend fun resolveEpisodeTvdb(
        source: String,
        id: String,
        episode: Int,
        onFailure: () -> Unit = {},
    ): Pair<Int, Int>? {
        val ids = resolveIds(source, id, onFailure = onFailure) ?: return null
        val entry = getEpisodeMapping(ids.simklId, ids.type, onFailure).firstOrNull { it.animeEpisode == episode }
        return entry?.let { it.tvdbSeason to it.tvdbEpisode }
    }

    /**
     * Given an IMDB ID and a TVDB-style season+episode, resolve the anime-specific IDs
     * (MAL, AniList, Kitsu) for the correct season entry.
     */
    suspend fun resolveIdsForImdbEpisode(
        imdbId: String,
        season: Int,
        episode: Int,
        onFailure: () -> Unit = {},
    ): ResolvedIds? {
        val base = resolveIds("imdb", imdbId, onFailure = onFailure) ?: return null
        if (base.type != "anime") return base

        // If the parent entry already owns this season, no sibling lookup needed.
        val baseSeason = base.tvdbSeason
        if (baseSeason != null && baseSeason == season) return base

        // Fetch the parent with full_anime_seasons to discover per-season entries.
        val seasonSimklId = resolveSeasonSimklId(base.simklId, base.type, season, onFailure)
        if (seasonSimklId != null && seasonSimklId != base.simklId) {
            val siblingIds = resolveIdsBySimklId(seasonSimklId, base.type, onFailure)
            if (siblingIds != null) return siblingIds
        }

        return base
    }

    private suspend fun resolveSeasonSimklId(
        parentSimklId: Long,
        type: String,
        tvdbSeason: Int,
        onFailure: () -> Unit,
    ): Long? {
        val cacheKey = "anime_seasons:$parentSimklId"
        animeSeasonCache[cacheKey]?.let { seasons ->
            return seasons.firstOrNull { it.tvdbSeason == tvdbSeason }?.simklId
        }

        return try {
            val text = simklGet(
                "/$type/$parentSimklId",
                mapOf("extended" to "full_anime_seasons"),
                requiresAuthentication = false,
            )
            val details = json.parseToJsonElement(text).jsonObject
            val seasonsArray = details["mapped_tvdb_seasons"]?.jsonArray ?: return null

            val seasons = mutableListOf<AnimeSeasonEntry>()
            for (entry in seasonsArray) {
                val obj = entry.jsonObject
                val simklId = obj["simkl_id"]?.jsonPrimitive?.long?.takeIf { it > 0 } ?: continue
                val mappedSeason = obj["tvdb_season"]?.jsonPrimitive?.int?.takeIf { it > 0 } ?: continue
                seasons.add(AnimeSeasonEntry(simklId, mappedSeason))
            }
            animeSeasonCache[cacheKey] = seasons
            seasons.firstOrNull { it.tvdbSeason == tvdbSeason }?.simklId
        } catch (_: Exception) {
            onFailure()
            null
        }
    }

    private suspend fun resolveIdsBySimklId(simklId: Long, type: String, onFailure: () -> Unit): ResolvedIds? {
        val cacheKey = "simkl:$simklId"
        idsCache[cacheKey]?.let { return it }

        return try {
            val text = simklGet(
                "/$type/$simklId",
                mapOf("extended" to "full"),
                requiresAuthentication = false,
            )
            val details = json.parseToJsonElement(text).jsonObject
            val ids = details["ids"]?.jsonObject

            ResolvedIds(
                simklId = simklId,
                type = type,
                mal = ids?.get("mal")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                anilist = ids?.get("anilist")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                kitsu = ids?.get("kitsu")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                imdb = ids?.get("imdb")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                tvdbSeason = details["season"]?.jsonPrimitive?.int?.takeIf { it > 0 }
            ).also { idsCache[cacheKey] = it }
        } catch (_: Exception) {
            onFailure()
            null
        }
    }

    fun clearCache() {
        idsCache.clear()
        episodeCache.clear()
        animeSeasonCache.clear()
    }
}

private data class AnimeSeasonEntry(val simklId: Long, val tvdbSeason: Int)
