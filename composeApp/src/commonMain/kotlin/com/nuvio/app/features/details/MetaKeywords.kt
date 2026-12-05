package com.nuvio.app.features.details

enum class MetaKeywordSource(val id: String) {
    TMDB("tmdb"),
    IMDB("imdb"),
    ;

    companion object {
        fun parse(raw: String?): MetaKeywordSource? =
            entries.firstOrNull { it.id == raw?.trim()?.lowercase() }
    }
}

data class MetaKeywordsSettings(
    val sectionEnabled: Boolean = false,
    val sources: Set<MetaKeywordSource> = MetaKeywordSource.entries.toSet(),
) {
    fun isEnabled(source: MetaKeywordSource): Boolean = source in sources

    companion object {
        val Default = MetaKeywordsSettings()
    }
}

/**
 * Combines keyword lists coming from different sources, dropping blanks and
 * duplicates while preserving the first spelling and the source order.
 */
internal fun mergeKeywords(lists: List<List<String>>): List<String> {
    val seen = mutableSetOf<String>()
    val merged = mutableListOf<String>()
    lists.forEach { keywords ->
        keywords.forEach { keyword ->
            val trimmed = keyword.trim()
            if (trimmed.isEmpty()) return@forEach
            if (seen.add(trimmed.lowercase())) {
                merged += trimmed
            }
        }
    }
    return merged
}
