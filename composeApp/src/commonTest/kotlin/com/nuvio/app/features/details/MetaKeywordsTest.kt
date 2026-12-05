package com.nuvio.app.features.details

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetaKeywordsTest {
    @Test
    fun mergeTrimsBlanksAndDeduplicatesCaseInsensitivelyPreservingTheFirstSpelling() {
        val merged = mergeKeywords(
            listOf(
                listOf(" Time Travel ", "", "based on novel"),
                listOf("TIME TRAVEL", "Space", "space", "   "),
            ),
        )

        assertEquals(listOf("Time Travel", "based on novel", "Space"), merged)
    }

    @Test
    fun mergeKeepsNoKeywordWhenEveryListIsEmpty() {
        assertTrue(mergeKeywords(listOf(emptyList(), emptyList())).isEmpty())
    }

    @Test
    fun settingsDefaultToTheSectionDisabledWithEverySourceEnabled() {
        val settings = MetaKeywordsSettings.Default

        assertEquals(false, settings.sectionEnabled)
        assertEquals(MetaKeywordSource.entries.toSet(), settings.sources)
    }
}
