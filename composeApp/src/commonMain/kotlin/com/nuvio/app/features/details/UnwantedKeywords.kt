package com.nuvio.app.features.details

/**
 * What a matching keyword category does to the Parents Guide content indicator.
 *
 * [INAPPROPRIATE] wins over [POSSIBLE] when more than one category matches, so a confirmed match
 * is never hidden by a softer one.
 */
enum class UnwantedKeywordCategoryKind(val storageId: String) {
    INAPPROPRIATE("inappropriate"),
    POSSIBLE("possible"),
    ;

    /** Indicator state written when a keyword from this category matches a title. */
    val indicator: ParentsGuideCompatibility
        get() = when (this) {
            INAPPROPRIATE -> ParentsGuideCompatibility.IDENTIFIED
            POSSIBLE -> ParentsGuideCompatibility.POSSIBLE
        }

    /** Lower values are stronger and take precedence when several categories match. */
    val matchPriority: Int
        get() = when (this) {
            INAPPROPRIATE -> 0
            POSSIBLE -> 1
        }

    companion object {
        /** Returns the matching kind, or `null` for a blank or unknown value. */
        fun parse(raw: String?): UnwantedKeywordCategoryKind? =
            entries.firstOrNull { it.storageId == raw?.trim()?.lowercase() }

        fun fromStorageId(raw: String?): UnwantedKeywordCategoryKind = parse(raw) ?: INAPPROPRIATE
    }
}

/**
 * A named group of unwanted keywords with the indicator state its matches should produce.
 *
 * [name] keeps the spelling the user typed. The migrated default category has a blank name and is
 * rendered with a localized "General" label by the UI.
 */
data class UnwantedKeywordCategory(
    val id: String,
    val name: String = "",
    val kind: UnwantedKeywordCategoryKind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
    val keywords: List<String> = emptyList(),
) {
    val normalizedKeywords: List<String>
        get() = keywords
            .map(::normalizeUnwantedKeyword)
            .filter { it.isNotEmpty() }
            .distinct()

    companion object {
        const val DefaultId = "default"

        /** Category created when a flat keyword list is migrated. */
        fun default(keywords: List<String> = emptyList()): UnwantedKeywordCategory =
            UnwantedKeywordCategory(
                id = DefaultId,
                name = "",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                keywords = normalizeUnwantedKeywordList(keywords),
            )
    }
}

/**
 * User-configured keyword filter for the Parents Guide content indicator.
 *
 * Keywords are grouped into categories; each category chooses whether a match stores
 * [ParentsGuideCompatibility.IDENTIFIED] or [ParentsGuideCompatibility.POSSIBLE]. Matching and
 * fingerprinting always work on the normalized form, so changing only the case or punctuation of
 * an entry does not invalidate the checks already recorded for it. Category names are display-only
 * and deliberately excluded from the fingerprint: renaming a category does not change what matches.
 */
data class UnwantedKeywordsSettings(
    val enabled: Boolean = false,
    val categories: List<UnwantedKeywordCategory> = emptyList(),
    val checkMdbList: Boolean = false,
) {
    /** Flattened keyword list, kept for callers that only need the configured spellings. */
    val keywords: List<String>
        get() = categories.flatMap { it.keywords }

    val normalizedKeywords: List<String>
        get() = categories
            .flatMap { it.normalizedKeywords }
            .distinct()

    val fingerprint: String
        get() = buildString {
            append(if (enabled) "on" else "off")
            append("|mdblist=")
            append(if (checkMdbList) "on" else "off")
            append("|keywords=")
            append(normalizedKeywords.sorted().joinToString(KeywordFingerprintSeparator))
            append("|categories=")
            categories.sortedBy { it.id }.forEach { category ->
                append(category.id)
                append(':')
                append(category.kind.storageId)
                append('=')
                append(category.normalizedKeywords.sorted().joinToString(KeywordFingerprintSeparator))
                append(';')
            }
        }

    companion object {
        val Default = UnwantedKeywordsSettings()
    }
}

/** A configured keyword that matched the provider keywords of one title. */
data class UnwantedKeywordMatch(
    val keyword: String,
    val categoryId: String,
    val categoryName: String,
    val kind: UnwantedKeywordCategoryKind,
)

/**
 * Where the user's unwanted-keyword list is stored.
 *
 * The scope itself is device-wide, like the Parents Guide indicator scope, while the two keyword
 * payloads are independent: switching scopes never copies or deletes the other list.
 */
enum class UnwantedKeywordsScope(val storageId: String) {
    /** One shared list for every profile on the device. */
    GLOBAL("global"),

    /** Each profile keeps its own list. */
    PROFILE("profile"),
    ;

    companion object {
        val Default = PROFILE

        /** Returns the matching scope, or `null` for a blank or unknown value. */
        fun parse(raw: String?): UnwantedKeywordsScope? =
            entries.firstOrNull { it.storageId == raw?.trim()?.lowercase() }

        fun fromStorageId(raw: String?): UnwantedKeywordsScope = parse(raw) ?: Default

        fun persist(scope: UnwantedKeywordsScope): String = scope.storageId
    }
}

private const val KeywordFingerprintSeparator = "\u001F"
internal const val MaxUnwantedKeywords = 200
internal const val MaxUnwantedKeywordLength = 80
internal const val MaxUnwantedKeywordCategories = 20
internal const val MaxUnwantedKeywordCategoryNameLength = 40

/**
 * Normalizes a keyword (or a keyword from a provider) for full-phrase matching.
 *
 * Letters and digits are lowercased and kept; every other character becomes a word separator.
 * This makes `Sci-Fi`, `sci fi` and `SCI_FI` equivalent while keeping `nonviolence` distinct from
 * `violence`.
 */
internal fun normalizeUnwantedKeyword(value: String): String {
    val builder = StringBuilder(value.length)
    var pendingSeparator = false
    value.forEach { char ->
        if (char.isLetterOrDigit()) {
            if (pendingSeparator && builder.isNotEmpty()) builder.append(' ')
            builder.append(char.lowercaseChar())
            pendingSeparator = false
        } else {
            pendingSeparator = true
        }
    }
    return builder.toString()
}

/** Trims, collapses whitespace and bounds a keyword entry while keeping the user's spelling. */
internal fun normalizeUnwantedKeywordEntry(value: String): String =
    value.trim()
        .replace(Regex("\\s+"), " ")
        .take(MaxUnwantedKeywordLength)

/**
 * Cleans a user-supplied keyword list: trims, collapses whitespace, drops blanks and removes
 * duplicates while preserving the first spelling and order. The result is bounded so a synced
 * settings payload cannot grow without limit.
 */
internal fun normalizeUnwantedKeywordList(values: List<String>): List<String> {
    val seen = mutableSetOf<String>()
    val result = mutableListOf<String>()
    values.forEach { raw ->
        val display = normalizeUnwantedKeywordEntry(raw)
        val normalized = normalizeUnwantedKeyword(display)
        if (normalized.isEmpty()) return@forEach
        if (seen.add(normalized)) result += display
        if (result.size >= MaxUnwantedKeywords) return result
    }
    return result
}

/** Trims, collapses whitespace and bounds a category name while keeping the user's spelling. */
internal fun normalizeUnwantedKeywordCategoryName(value: String): String =
    value.trim()
        .replace(Regex("\\s+"), " ")
        .take(MaxUnwantedKeywordCategoryNameLength)

/**
 * Cleans a category list and enforces every limit in one place: category count, unique ids, unique
 * normalized keywords across all categories and the global keyword cap. The first spelling and
 * order win.
 */
internal fun normalizeUnwantedKeywordCategories(
    categories: List<UnwantedKeywordCategory>,
): List<UnwantedKeywordCategory> {
    val seenIds = mutableSetOf<String>()
    val seenKeywords = mutableSetOf<String>()
    val result = mutableListOf<UnwantedKeywordCategory>()
    var totalKeywords = 0
    categories.forEach { category ->
        if (result.size >= MaxUnwantedKeywordCategories) return@forEach
        val id = category.id.trim()
        if (id.isEmpty() || !seenIds.add(id)) return@forEach
        val keywords = mutableListOf<String>()
        category.keywords.forEach { raw ->
            if (totalKeywords >= MaxUnwantedKeywords) return@forEach
            val display = normalizeUnwantedKeywordEntry(raw)
            val normalized = normalizeUnwantedKeyword(display)
            if (normalized.isEmpty()) return@forEach
            if (seenKeywords.add(normalized)) {
                keywords += display
                totalKeywords += 1
            }
        }
        result += UnwantedKeywordCategory(
            id = id,
            name = normalizeUnwantedKeywordCategoryName(category.name),
            kind = category.kind,
            keywords = keywords,
        )
    }
    return result
}

/**
 * Whether two keyword entries are the exact same phrase after normalization.
 *
 * Matching requires full-phrase equality, so `violence` does not match `graphic violence`;
 * the user must configure the exact keyword the provider returns.
 */
internal fun unwantedKeywordPhraseMatches(configured: String, providerKeyword: String): Boolean {
    val needle = normalizeUnwantedKeyword(configured)
    if (needle.isEmpty()) return false
    return normalizeUnwantedKeyword(providerKeyword) == needle
}

/**
 * Returns the strongest configured category and keyword found in [keywords], or `null` when none
 * matches.
 *
 * [UnwantedKeywordCategoryKind.INAPPROPRIATE] wins over [UnwantedKeywordCategoryKind.POSSIBLE];
 * within the same kind the category and keyword order in the settings decide. The configured
 * spelling is returned so it can be shown to the user.
 */
internal fun findMatchingUnwantedKeyword(
    keywords: List<String>,
    categories: List<UnwantedKeywordCategory>,
): UnwantedKeywordMatch? {
    if (keywords.isEmpty() || categories.isEmpty()) return null
    val providerKeywords = keywords
        .map(::normalizeUnwantedKeyword)
        .filter { it.isNotEmpty() }
        .toSet()
    if (providerKeywords.isEmpty()) return null
    return categories
        .withIndex()
        .sortedWith(compareBy({ it.value.kind.matchPriority }, { it.index }))
        .firstNotNullOfOrNull { (_, category) ->
            category.keywords.firstNotNullOfOrNull { keyword ->
                val normalized = normalizeUnwantedKeyword(keyword)
                if (normalized.isNotEmpty() && normalized in providerKeywords) {
                    UnwantedKeywordMatch(
                        keyword = keyword,
                        categoryId = category.id,
                        categoryName = category.name,
                        kind = category.kind,
                    )
                } else {
                    null
                }
            }
        }
}

/**
 * Filters provider keyword suggestions for the settings autocomplete.
 *
 * Suggestions keep the provider's relevance order, are trimmed and whitespace-collapsed and skip
 * keywords the user already configured (compared by their normalized form). Every result from the
 * provider's first page is returned so the user sees all the matches instead of an arbitrary cut.
 */
internal fun filterKeywordSuggestions(
    query: String,
    results: List<String>,
    existing: List<String>,
): List<String> {
    if (query.isBlank()) return emptyList()
    val seen = existing
        .map(::normalizeUnwantedKeyword)
        .filter(String::isNotEmpty)
        .toMutableSet()
    val suggestions = mutableListOf<String>()
    results.forEach { raw ->
        val display = normalizeUnwantedKeywordEntry(raw)
        val normalized = normalizeUnwantedKeyword(display)
        if (normalized.isEmpty()) return@forEach
        if (!seen.add(normalized)) return@forEach
        suggestions += display
    }
    return suggestions
}
