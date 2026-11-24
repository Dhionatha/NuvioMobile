package com.nuvio.app.features.player

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpRequestRaw
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val PARENTAL_GUIDE_BASE_URL = "https://api.tiffara.com"
private val imdbIdPattern = Regex("tt\\d+")

data class ParentalGuideResult(
    val nudity: String? = null,
    val violence: String? = null,
    val profanity: String? = null,
    val alcohol: String? = null,
    val frightening: String? = null,
)

/** The five Parents Guide categories shown in the details sheet, in display order. */
enum class ParentalGuideCategoryKey {
    NUDITY,
    VIOLENCE,
    PROFANITY,
    ALCOHOL,
    FRIGHTENING,
    ;
}

data class ParentalGuideReview(
    val text: String,
    val isSpoiler: Boolean = false,
)

data class ParentalGuideCategoryDetail(
    val key: ParentalGuideCategoryKey,
    /**
     * Severity level with the most votes across all levels (including `none`), lowercased, or
     * `null` when the guide carries no usable votes for this category.
     */
    val dominantSeverity: String? = null,
    val totalVotes: Int = 0,
    val reviews: List<ParentalGuideReview> = emptyList(),
)

/** Full guide content used by the in-app Parents Guide sheet. */
data class ParentalGuideDetails(
    val categories: List<ParentalGuideCategoryDetail> = emptyList(),
)

data class ParentalWarning(
    val label: String,
    val severity: String,
)

internal data class ParentalGuideLabels(
    val nudity: String,
    val violence: String,
    val profanity: String,
    val alcohol: String,
    val frightening: String,
    val severe: String,
    val moderate: String,
    val mild: String,
)

internal object ParentalGuideRepository {
    private val log = Logger.withTag("ParentalGuide")
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, List<ImdbApiParentsGuideCategory>?>()
    private val cacheMutex = Mutex()

    suspend fun getParentalGuide(imdbId: String): ParentalGuideResult? {
        val categories = getParentalGuideCategories(imdbId) ?: return null
        if (categories.isEmpty()) return null
        return mapParentalGuideCategoriesToResult(categories)
    }

    /** Full guide (severity votes + descriptions) for the in-app sheet, or `null` when unavailable. */
    suspend fun getGuideDetails(imdbId: String): ParentalGuideDetails? {
        val categories = getParentalGuideCategories(imdbId) ?: return null
        if (categories.isEmpty()) return null
        return mapParentalGuideCategoriesToDetails(categories)
    }

    private suspend fun getParentalGuideCategories(
        imdbId: String,
    ): List<ImdbApiParentsGuideCategory>? {
        val normalizedImdbId = extractParentalGuideImdbId(imdbId) ?: return null

        cacheMutex.withLock {
            if (cache.containsKey(normalizedImdbId)) {
                return cache[normalizedImdbId]
            }
        }

        val categories = runCatching {
            val response = httpRequestRaw(
                method = "GET",
                url = "$PARENTAL_GUIDE_BASE_URL/titles/$normalizedImdbId/parentsGuide",
                headers = mapOf("Accept" to "application/json"),
                body = "",
            )
            if (response.status !in 200..299 || response.body.isBlank()) {
                return@runCatching null
            }
            val body = json.decodeFromString<ImdbApiParentsGuideResponse>(response.body)
            body.parentsGuide
        }.onFailure { error ->
            log.w(error) { "Failed to fetch parental guide for $normalizedImdbId" }
        }.getOrNull()

        cacheMutex.withLock {
            cache[normalizedImdbId] = categories
        }
        return categories
    }
}

internal fun mapParentalGuideCategoriesToResult(
    categories: List<ImdbApiParentsGuideCategory>,
): ParentalGuideResult {
    val categoryMap = categories.associateBy { it.category.uppercase() }

    return ParentalGuideResult(
        nudity = resolveParentalGuideSeverity(categoryMap["SEXUAL_CONTENT"]),
        violence = resolveParentalGuideSeverity(categoryMap["VIOLENCE"]),
        profanity = resolveParentalGuideSeverity(categoryMap["PROFANITY"]),
        alcohol = resolveParentalGuideSeverity(categoryMap["ALCOHOL_DRUGS"]),
        frightening = resolveParentalGuideSeverity(categoryMap["FRIGHTENING_INTENSE_SCENES"]),
    )
}

/** Maps the API categories to the ordered, sheet-friendly model. Categories missing from the
 * response are simply absent — the sheet renders them as "no data". */
internal fun mapParentalGuideCategoriesToDetails(
    categories: List<ImdbApiParentsGuideCategory>,
): ParentalGuideDetails {
    val categoryMap = categories.associateBy { it.category.uppercase() }

    val details = ParentalGuideCategoryKey.entries.mapNotNull { key ->
        val category = categoryMap[rawParentalGuideCategoryName(key)] ?: return@mapNotNull null
        val breakdowns = category.severityBreakdowns.orEmpty()
        val totalVotes = breakdowns.sumOf { it.voteCount }
        ParentalGuideCategoryDetail(
            key = key,
            dominantSeverity = if (totalVotes > 0) {
                breakdowns.maxByOrNull { it.voteCount }?.severityLevel?.lowercase()?.takeIf { it.isNotBlank() }
            } else {
                null
            },
            totalVotes = totalVotes,
            reviews = category.reviews
                .mapNotNull { review ->
                    review.text.trim().takeIf { it.isNotBlank() }?.let {
                        ParentalGuideReview(text = it, isSpoiler = review.isSpoiler)
                    }
                },
        )
    }
    return ParentalGuideDetails(categories = details)
}

private fun rawParentalGuideCategoryName(key: ParentalGuideCategoryKey): String = when (key) {
    ParentalGuideCategoryKey.NUDITY -> "SEXUAL_CONTENT"
    ParentalGuideCategoryKey.VIOLENCE -> "VIOLENCE"
    ParentalGuideCategoryKey.PROFANITY -> "PROFANITY"
    ParentalGuideCategoryKey.ALCOHOL -> "ALCOHOL_DRUGS"
    ParentalGuideCategoryKey.FRIGHTENING -> "FRIGHTENING_INTENSE_SCENES"
}

internal fun resolveParentalGuideSeverity(category: ImdbApiParentsGuideCategory?): String? {
    val breakdowns = category?.severityBreakdowns ?: return null
    val dominant = breakdowns
        .filter { it.severityLevel.lowercase() != "none" }
        .maxByOrNull { it.voteCount }
    val noneVotes = breakdowns
        .firstOrNull { it.severityLevel.lowercase() == "none" }
        ?.voteCount ?: 0

    if (dominant == null || dominant.voteCount <= noneVotes) return null
    return dominant.severityLevel.lowercase()
}

internal fun buildParentalWarnings(
    guide: ParentalGuideResult,
    labels: ParentalGuideLabels,
): List<ParentalWarning> {
    val severityOrder = mapOf(
        "severe" to 0,
        "moderate" to 1,
        "mild" to 2,
    )

    return listOfNotNull(
        guide.nudity?.let { "nudity" to it },
        guide.violence?.let { "violence" to it },
        guide.profanity?.let { "profanity" to it },
        guide.alcohol?.let { "alcohol" to it },
        guide.frightening?.let { "frightening" to it },
    )
        .sortedBy { severityOrder[it.second.lowercase()] ?: 3 }
        .map { (category, severity) ->
            ParentalWarning(
                label = when (category) {
                    "nudity" -> labels.nudity
                    "violence" -> labels.violence
                    "profanity" -> labels.profanity
                    "alcohol" -> labels.alcohol
                    "frightening" -> labels.frightening
                    else -> category
                },
                severity = when (severity.lowercase()) {
                    "severe" -> labels.severe
                    "moderate" -> labels.moderate
                    "mild" -> labels.mild
                    else -> severity
                },
            )
        }
        .take(5)
}

internal fun extractParentalGuideImdbId(value: String?): String? =
    value
        ?.let { imdbIdPattern.find(it)?.value }
        ?.takeIf { it.startsWith("tt") }

internal fun extractParentalGuideTmdbId(value: String?): Int? {
    val normalized = value?.trim()?.takeIf(String::isNotBlank) ?: return null
    if (normalized.all(Char::isDigit)) return normalized.toIntOrNull()
    if (normalized.startsWith("tmdb:", ignoreCase = true)) {
        return normalized.substringAfter(':').substringBefore(':').toIntOrNull()
    }

    val tokens = normalized.split(':', '/', '|')
    val tmdbIndex = tokens.indexOfFirst { it.equals("tmdb", ignoreCase = true) }
    return tokens.getOrNull(tmdbIndex + 1)?.toIntOrNull()
}

@Serializable
internal data class ImdbApiParentsGuideResponse(
    @SerialName("parentsGuide") val parentsGuide: List<ImdbApiParentsGuideCategory> = emptyList(),
)

@Serializable
internal data class ImdbApiParentsGuideCategory(
    @SerialName("category") val category: String = "",
    @SerialName("severityBreakdowns") val severityBreakdowns: List<ImdbApiSeverityBreakdown>? = null,
    @SerialName("reviews") val reviews: List<ImdbApiParentsGuideReview> = emptyList(),
)

@Serializable
internal data class ImdbApiParentsGuideReview(
    @SerialName("text") val text: String = "",
    @SerialName("isSpoiler") val isSpoiler: Boolean = false,
)

@Serializable
internal data class ImdbApiSeverityBreakdown(
    @SerialName("severityLevel") val severityLevel: String = "",
    @SerialName("voteCount") val voteCount: Int = 0,
)
