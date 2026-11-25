package com.nuvio.app.features.player

import androidx.compose.ui.text.intl.Locale
import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpRequestRaw
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

private const val PARENTAL_GUIDE_BASE_URL = "https://api.tiffara.com"
private const val GOOGLE_TRANSLATE_BASE_URL = "https://translate.googleapis.com/translate_a/single"
private val imdbIdPattern = Regex("tt\\d+")

/** Keeps a batched translation request comfortably below common URL length limits. */
internal const val MAX_TRANSLATION_QUERY_CHARS = 4000

/** Length of `%0A`, the percent-encoded newline used to separate batched texts. */
private const val ENCODED_NEWLINE_LENGTH = 3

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

/** Vote count for one severity level (`none`/`mild`/`moderate`/`severe`). */
data class ParentalGuideSeverityVote(
    val level: String,
    val votes: Int,
)

data class ParentalGuideCategoryDetail(
    val key: ParentalGuideCategoryKey,
    /**
     * Severity level with the most votes across all levels (including `none`), lowercased, or
     * `null` when the guide carries no usable votes for this category.
     */
    val dominantSeverity: String? = null,
    val totalVotes: Int = 0,
    /** Per-level vote counts ordered from `none` to `severe`, when the source provides them. */
    val severityVotes: List<ParentalGuideSeverityVote> = emptyList(),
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
    private val detailsCache = mutableMapOf<String, ParentalGuideDetails?>()
    private val detailsCacheMutex = Mutex()

    suspend fun getParentalGuide(imdbId: String): ParentalGuideResult? {
        val categories = getParentalGuideCategories(imdbId) ?: return null
        if (categories.isEmpty()) return null
        return mapParentalGuideCategoriesToResult(categories)
    }

    /**
     * Full guide (severity votes + descriptions) for the in-app sheet, or `null` when unavailable.
     * Descriptions are translated to the app language on a best-effort basis.
     */
    suspend fun getGuideDetails(imdbId: String): ParentalGuideDetails? {
        val normalizedImdbId = extractParentalGuideImdbId(imdbId) ?: return null
        val languageTag = Locale.current.toLanguageTag()
        val cacheKey = "$normalizedImdbId|$languageTag"
        detailsCacheMutex.withLock {
            if (detailsCache.containsKey(cacheKey)) return detailsCache[cacheKey]
        }

        val details = getParentalGuideCategories(normalizedImdbId)
            ?.takeIf { it.isNotEmpty() }
            ?.let { mapParentalGuideCategoriesToDetails(it) }
            ?.let { translateGuideDetails(it, languageTag) }

        detailsCacheMutex.withLock {
            detailsCache[cacheKey] = details
        }
        return details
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

    /**
     * Translates the review descriptions to the app language through the Google Translate
     * endpoint. Best effort: any failure leaves the original text untouched.
     */
    private suspend fun translateGuideDetails(
        details: ParentalGuideDetails,
        languageTag: String,
    ): ParentalGuideDetails {
        val targetLanguage = translationTargetLanguage(languageTag) ?: return details
        val texts = details.categories.flatMap { category ->
            category.reviews.map { it.text }
        }
        if (texts.isEmpty()) return details
        val singleLineTexts = texts.map { it.replace(NEWLINE_PATTERN, " ") }

        val translatedByText = arrayOfNulls<String>(texts.size)
        for (batch in buildTranslationBatches(singleLineTexts)) {
            val query = batch.joinToString("\n") { singleLineTexts[it] }
            val response = runCatching {
                httpRequestRaw(
                    method = "GET",
                    url = "$GOOGLE_TRANSLATE_BASE_URL?client=gtx&sl=auto&tl=$targetLanguage" +
                        "&dt=t&q=${encodeQueryComponent(query)}",
                    headers = mapOf("Accept" to "application/json"),
                    body = "",
                )
            }.onFailure { error ->
                log.w(error) { "Parents guide translation request failed" }
            }.getOrNull()
            if (response == null || response.status !in 200..299 || response.body.isBlank()) continue

            val decoded = parseGoogleTranslateResponse(response.body) ?: continue
            val originals = batch.map { texts[it] }
            val translatedLines = applyGoogleTranslation(originals, decoded) ?: continue
            batch.forEachIndexed { position, index ->
                translatedByText[index] = translatedLines[position]
            }
        }

        var reviewIndex = 0
        return details.copy(
            categories = details.categories.map { category ->
                category.copy(
                    reviews = category.reviews.map { review ->
                        val translated = translatedByText[reviewIndex]
                        reviewIndex += 1
                        if (translated != null) review.copy(text = translated) else review
                    },
                )
            },
        )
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
        val severityVotes = breakdowns
            .mapNotNull { breakdown ->
                val level = breakdown.severityLevel.lowercase()
                    .takeIf { it in PARENTAL_GUIDE_SEVERITY_LEVELS }
                    ?: return@mapNotNull null
                ParentalGuideSeverityVote(level = level, votes = breakdown.voteCount)
            }
            .sortedBy { PARENTAL_GUIDE_SEVERITY_LEVELS.indexOf(it.level) }
        val totalVotes = severityVotes.sumOf { it.votes }
        ParentalGuideCategoryDetail(
            key = key,
            dominantSeverity = severityVotes.maxByOrNull { it.votes }
                ?.takeIf { totalVotes > 0 }
                ?.level,
            totalVotes = totalVotes,
            severityVotes = severityVotes,
            reviews = category.reviews
                .mapNotNull { review ->
                    cleanImdbGuideText(review.text)
                        .takeIf { it.isNotBlank() }
                        ?.let { ParentalGuideReview(text = it, isSpoiler = review.isSpoiler) }
                },
        )
    }
    return ParentalGuideDetails(categories = details)
}

/** Target language for guide description translations, or `null` when the app is in English. */
internal fun translationTargetLanguage(languageTag: String): String? {
    val language = languageTag.lowercase().substringBefore('-')
    if (language.isBlank() || language == "en") return null
    return if (language == "zh") "zh-CN" else language
}

/**
 * Groups review indexes into request batches whose URL-encoded query stays within
 * [maxEncodedChars]. Input texts must not contain newlines (they act as separators).
 */
internal fun buildTranslationBatches(
    singleLineTexts: List<String>,
    maxEncodedChars: Int = MAX_TRANSLATION_QUERY_CHARS,
): List<List<Int>> {
    val batches = mutableListOf<List<Int>>()
    var current = mutableListOf<Int>()
    var currentLength = 0
    singleLineTexts.forEachIndexed { index, text ->
        // Percent-encoded newline separator between texts in a batch.
        val encodedLength = encodeQueryComponent(text).length + ENCODED_NEWLINE_LENGTH
        if (current.isNotEmpty() && currentLength + encodedLength > maxEncodedChars) {
            batches.add(current.toList())
            current = mutableListOf()
            currentLength = 0
        }
        current.add(index)
        currentLength += encodedLength
    }
    if (current.isNotEmpty()) batches.add(current.toList())
    return batches
}

/** Percent-encodes a UTF-8 string for use in a URL query component. */
internal fun encodeQueryComponent(value: String): String {
    val builder = StringBuilder(value.length)
    for (byte in value.encodeToByteArray()) {
        val b = byte.toInt() and 0xFF
        val char = b.toChar()
        if (char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' ||
            char == '-' || char == '.' || char == '_' || char == '~'
        ) {
            builder.append(char)
        } else {
            builder.append('%')
            builder.append(HEX_DIGITS[(b shr 4) and 0xF])
            builder.append(HEX_DIGITS[b and 0xF])
        }
    }
    return builder.toString()
}

/** Concatenates the translated segments of a `translate_a/single` (`dt=t`) response. */
internal fun parseGoogleTranslateResponse(body: String): String? {
    val segments = runCatching {
        val root = guideJson.decodeFromString<JsonElement>(body).jsonArray
        root.getOrNull(0)?.jsonArray
    }.getOrNull() ?: return null
    val text = segments.joinToString("") { segment ->
        runCatching {
            segment.jsonArray.getOrNull(0)?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: ""
    }
    return text.takeIf { it.isNotBlank() }
}

/**
 * Pairs each original description with its translated line. Returns `null` when the line count
 * changed (the batch is then left untranslated), and keeps the original whenever a translated
 * line comes back empty.
 */
internal fun applyGoogleTranslation(originals: List<String>, decoded: String): List<String>? {
    val lines = decoded.split('\n')
    if (lines.size != originals.size) return null
    return originals.zip(lines) { original, translated ->
        translated.trim().takeIf { it.isNotBlank() } ?: original
    }
}

/** Strips tags/markdown noise and decodes HTML entities from a guide description. */
internal fun cleanImdbGuideText(raw: String): String =
    raw.replace(HTML_TAG_PATTERN, " ")
        .replace(HTML_ENTITY_PATTERN) { match -> decodeHtmlEntity(match.groupValues[1]) }
        .replace(WHITESPACE_PATTERN, " ")
        .trim()

private fun decodeHtmlEntity(entityBody: String): String = when {
    entityBody.startsWith("#x") || entityBody.startsWith("#X") ->
        entityBody.substring(2).toIntOrNull(16)?.let { codepointToString(it) } ?: "&$entityBody;"
    entityBody.startsWith("#") ->
        entityBody.substring(1).toIntOrNull()?.let { codepointToString(it) } ?: "&$entityBody;"
    else -> NAMED_HTML_ENTITIES[entityBody.lowercase()] ?: "&$entityBody;"
}

private fun codepointToString(codepoint: Int): String = when {
    codepoint in 0..0xFFFF -> codepoint.toChar().toString()
    codepoint <= 0x10FFFF -> {
        val offset = codepoint - 0x10000
        val high = 0xD800 + (offset shr 10)
        val low = 0xDC00 + (offset and 0x3FF)
        "${high.toChar()}${low.toChar()}"
    }
    else -> "\uFFFD"
}

private val PARENTAL_GUIDE_SEVERITY_LEVELS = listOf("none", "mild", "moderate", "severe")
private val NEWLINE_PATTERN = Regex("[\\r\\n]+")
private val HTML_TAG_PATTERN = Regex("<[^>]+>")
private val HTML_ENTITY_PATTERN = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")
private val WHITESPACE_PATTERN = Regex("\\s+")
private val NAMED_HTML_ENTITIES = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to " ",
)
private const val HEX_DIGITS = "0123456789ABCDEF"
private val guideJson = Json { ignoreUnknownKeys = true }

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
