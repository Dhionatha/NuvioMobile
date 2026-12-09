package com.nuvio.app.features.details

/**
 * User-configured keyword filter for the Parents Guide content indicator.
 *
 * [keywords] keep the spelling the user typed, while matching and fingerprinting always work on
 * the normalized form, so changing only the case or punctuation of an entry does not invalidate
 * the checks already recorded for it.
 */
data class UnwantedKeywordsSettings(
    val enabled: Boolean = false,
    val keywords: List<String> = emptyList(),
    val checkMdbList: Boolean = false,
) {
    val normalizedKeywords: List<String>
        get() = keywords
            .map(::normalizeUnwantedKeyword)
            .filter { it.isNotEmpty() }
            .distinct()

    val fingerprint: String
        get() = buildString {
            append(if (enabled) "on" else "off")
            append("|mdblist=")
            append(if (checkMdbList) "on" else "off")
            append("|keywords=")
            append(normalizedKeywords.sorted().joinToString(KeywordFingerprintSeparator))
        }

    companion object {
        val Default = UnwantedKeywordsSettings()
    }
}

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

/**
 * Where the manual keyword check action is surfaced on the details screen.
 *
 * The two options are exclusive: choosing one removes the action from the other place.
 */
enum class UnwantedKeywordsCheckPlacement(val storageId: String) {
    INDICATOR_PICKER("indicator_picker"),
    BESIDE_GUIDE("beside_guide"),
    ;

    companion object {
        val Default = INDICATOR_PICKER

        fun parse(raw: String?): UnwantedKeywordsCheckPlacement? =
            entries.firstOrNull { it.storageId == raw?.trim()?.lowercase() }

        fun persist(placement: UnwantedKeywordsCheckPlacement): String = placement.storageId
    }
}

/**
 * Normalizes a keyword (or a keyword from a provider) for whole-word matching.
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

/**
 * Cleans a user-supplied keyword list: trims, collapses whitespace, drops blanks and removes
 * duplicates while preserving the first spelling and order. The result is bounded so a synced
 * settings payload cannot grow without limit.
 */
internal fun normalizeUnwantedKeywordList(values: List<String>): List<String> {
    val seen = mutableSetOf<String>()
    val result = mutableListOf<String>()
    values.forEach { raw ->
        val display = raw.trim()
            .replace(Regex("\\s+"), " ")
            .take(MaxUnwantedKeywordLength)
        val normalized = normalizeUnwantedKeyword(display)
        if (normalized.isEmpty()) return@forEach
        if (seen.add(normalized)) result += display
        if (result.size >= MaxUnwantedKeywords) return result
    }
    return result
}

/**
 * Whether [keyword] occurs in [text] as a whole word or phrase.
 *
 * Both sides are normalized and padded with spaces, so `violence` matches `Graphic violence` but
 * not `nonviolence`, and `graphic violence` matches the exact phrase only.
 */
internal fun keywordTextMatches(keyword: String, text: String): Boolean {
    val needle = normalizeUnwantedKeyword(keyword)
    if (needle.isEmpty()) return false
    val haystack = normalizeUnwantedKeyword(text)
    if (haystack.isEmpty()) return false
    return " $haystack ".contains(" $needle ")
}

/**
 * Returns the first configured unwanted keyword found in [keywords], or `null` when none matches.
 * The configured spelling is returned so it can be shown to the user.
 */
internal fun findMatchingUnwantedKeyword(
    keywords: List<String>,
    unwantedKeywords: List<String>,
): String? {
    if (keywords.isEmpty() || unwantedKeywords.isEmpty()) return null
    val normalizedKeywords = keywords
        .map(::normalizeUnwantedKeyword)
        .filter { it.isNotEmpty() }
    if (normalizedKeywords.isEmpty()) return null
    unwantedKeywords.forEach { unwanted ->
        val needle = normalizeUnwantedKeyword(unwanted)
        if (needle.isEmpty()) return@forEach
        val paddedNeedle = " $needle "
        if (normalizedKeywords.any { " $it ".contains(paddedNeedle) }) return unwanted
    }
    return null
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
        val display = raw.trim()
            .replace(Regex("\\s+"), " ")
            .take(MaxUnwantedKeywordLength)
        val normalized = normalizeUnwantedKeyword(display)
        if (normalized.isEmpty()) return@forEach
        if (!seen.add(normalized)) return@forEach
        suggestions += display
    }
    return suggestions
}
