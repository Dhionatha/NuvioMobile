package com.nuvio.app.features.mdblist

import com.nuvio.app.features.details.MetaExternalRating
import com.nuvio.app.features.details.mergeKeywords
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_AUDIENCE
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_IMDB
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_LETTERBOXD
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_MAL
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_METACRITIC
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TMDB
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TOMATOES
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TRAKT
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private val ratingJson = Json { ignoreUnknownKeys = true }

/** Media payload shared by ratings and keywords so one MDBList request feeds both features. */
internal data class MdbListMediaPayload(
    val ratings: List<MetaExternalRating> = emptyList(),
    val keywords: List<String> = emptyList(),
)

internal fun parseMdbListMediaPayload(
    payload: String,
    mediaType: String? = null,
): MdbListMediaPayload =
    ratingJson.decodeFromString<MediaRatings>(payload).toMedia(mediaType)

internal fun parseMdbListMediaPayloadBatch(
    payload: String,
    mediaType: String? = null,
): Map<String, MdbListMediaPayload> =
    ratingJson.decodeFromString<List<MediaRatings>>(payload).mapNotNull { media ->
        val imdbId = media.imdbId ?: media.imdbid ?: media.ids?.get("imdb")?.contentOrNull
        imdbId?.let { it to media.toMedia(mediaType) }
    }.toMap()

internal fun parseMdbListRatings(
    payload: String,
    mediaType: String? = null,
): List<MetaExternalRating> =
    parseMdbListMediaPayload(payload, mediaType).ratings

internal fun parseMdbListRatingsBatch(
    payload: String,
    mediaType: String? = null,
): Map<String, List<MetaExternalRating>> =
    parseMdbListMediaPayloadBatch(payload, mediaType).mapValues { it.value.ratings }

@Serializable
private data class MediaRatings(
    @SerialName("imdb_id") val imdbId: String? = null,
    val imdbid: String? = null,
    val ids: Map<String, JsonPrimitive>? = null,
    val type: String? = null,
    val ratings: List<SourceRating>? = null,
    val keywords: List<JsonElement>? = null,
) {
    fun toMedia(mediaType: String?): MdbListMediaPayload = MdbListMediaPayload(
        ratings = toRatings(mediaType),
        keywords = mergeKeywords(
            listOf(
                keywords.orEmpty()
                    .filterNot { it.isSystemKeyword() }
                    .mapNotNull { it.keywordName() },
            ),
        ),
    )

    fun toRatings(mediaType: String?): List<MetaExternalRating> {
        val keywordNames = keywords.orEmpty().mapNotNull { it.certificationKeyword() }.toSet()
        val resolvedIds = buildMap {
            ids?.forEach { (key, value) -> value.contentOrNull?.let { put(key, it) } }
            val imdb = imdbId ?: imdbid
            if (imdb != null && "imdb" !in this) put("imdb", imdb)
        }
        val resolvedMediaType = mediaType ?: type
        val tomatoesPageUrl = ratings.orEmpty()
            .firstOrNull { it.source == PROVIDER_TOMATOES }
            ?.let { rating ->
                MdbListRatingLinks.resolve(
                    source = PROVIDER_TOMATOES,
                    ids = resolvedIds,
                    mediaType = resolvedMediaType,
                    rawUrl = rating.pageUrl,
                )
            }
        return ratings.orEmpty().mapNotNull { rating ->
            val source = when (rating.source) {
                "popcorn", "audience", "tomatoesaudience" -> PROVIDER_AUDIENCE
                "myanimelist", "mal" -> PROVIDER_MAL
                PROVIDER_IMDB, PROVIDER_TMDB, PROVIDER_TOMATOES, PROVIDER_METACRITIC,
                PROVIDER_TRAKT, PROVIDER_LETTERBOXD -> rating.source
                else -> return@mapNotNull null
            }
            val maximum = when (source) {
                PROVIDER_IMDB, PROVIDER_MAL -> 10.0
                PROVIDER_LETTERBOXD -> 5.0
                else -> 100.0
            }
            val rawValue = rating.value?.takeIf { it >= 0 } ?: return@mapNotNull null
            val value = if (source == PROVIDER_LETTERBOXD && rating.score != null) rating.score / 20.0 else rawValue
            if (value !in 0.0..maximum) return@mapNotNull null
            MetaExternalRating(
                source = source,
                value = value,
                isCertified = when (source) {
                    PROVIDER_TOMATOES -> "certified-fresh" in keywordNames
                    PROVIDER_AUDIENCE -> "certified-hot" in keywordNames
                    else -> false
                },
                url = when (source) {
                    PROVIDER_AUDIENCE -> MdbListRatingLinks.resolve(
                        source = source,
                        ids = resolvedIds,
                        mediaType = resolvedMediaType,
                        rawUrl = rating.pageUrl,
                    ) ?: tomatoesPageUrl
                    else -> MdbListRatingLinks.resolve(
                        source = source,
                        ids = resolvedIds,
                        mediaType = resolvedMediaType,
                        rawUrl = rating.pageUrl,
                    )
                },
            )
        }.distinctBy { it.source }
    }
}

private fun JsonElement.keywordName(): String? = when (this) {
    is JsonObject -> (this["name"] as? JsonPrimitive)?.contentOrNull
    is JsonPrimitive -> contentOrNull
    else -> null
}

private fun JsonElement.certificationKeyword(): String? =
    keywordName()?.substringAfterLast('.')?.lowercase()

private fun JsonElement.isSystemKeyword(): Boolean {
    val name = keywordName()?.trim().orEmpty()
    if (name.isEmpty()) return true
    if (name.startsWith("mdblist.", ignoreCase = true)) return true
    return name.substringAfterLast('.').lowercase() in SystemKeywords
}

private val SystemKeywords = setOf("certified-fresh", "certified-hot")

@Serializable
private data class SourceRating(
    val source: String,
    val value: Double? = null,
    val score: Double? = null,
    val url: JsonElement? = null,
) {
    /** `ratings[].url` is a relative path for slug providers and a plain number for IMDb. */
    val pageUrl: String? get() = (url as? JsonPrimitive)?.contentOrNull
}
