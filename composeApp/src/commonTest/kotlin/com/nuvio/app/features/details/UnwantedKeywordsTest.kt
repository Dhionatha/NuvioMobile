package com.nuvio.app.features.details

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnwantedKeywordsTest {
    @Test
    fun normalizeLowercasesAndTurnsPunctuationIntoWordBreaks() {
        assertEquals("sci fi", normalizeUnwantedKeyword("Sci-Fi"))
        assertEquals("graphic violence", normalizeUnwantedKeyword("  Graphic   violence! "))
        assertEquals("ação", normalizeUnwantedKeyword("AÇÃO"))
    }

    @Test
    fun matchingRequiresWholeWords() {
        assertTrue(keywordTextMatches("violence", "Graphic violence"))
        assertFalse(keywordTextMatches("violence", "nonviolence"))
        assertFalse(keywordTextMatches("sci-fi", "science-fiction themes"))
        assertTrue(keywordTextMatches("sci fi", "SCI-FI"))
        assertTrue(keywordTextMatches("graphic violence", "graphic violence and gore"))
        assertFalse(keywordTextMatches("graphic violence", "graphic and violence"))
        assertFalse(keywordTextMatches("   ", "anything"))
    }

    @Test
    fun findsTheFirstMatchingKeywordAndReturnsTheConfiguredSpelling() {
        val matched = findMatchingUnwantedKeyword(
            keywords = listOf("Time Travel", "Graphic Violence"),
            unwantedKeywords = listOf("nudity", "graphic violence", "violence"),
        )

        assertEquals("graphic violence", matched)
        assertNull(
            findMatchingUnwantedKeyword(
                keywords = listOf("Time Travel"),
                unwantedKeywords = listOf("violence"),
            ),
        )
    }

    @Test
    fun keywordListIsTrimmedDeduplicatedAndBounded() {
        val normalized = normalizeUnwantedKeywordList(
            listOf("  Graphic   Violence ", "graphic violence", "", "  ", "Nudity"),
        )

        assertEquals(listOf("Graphic Violence", "Nudity"), normalized)
        assertEquals(MaxUnwantedKeywords, normalizeUnwantedKeywordList(List(MaxUnwantedKeywords + 10) { "kw$it" }).size)
    }

    @Test
    fun fingerprintIgnoresCaseAndPunctuationButTracksTheEffectiveSettings() {
        val base = UnwantedKeywordsSettings(
            enabled = true,
            keywords = listOf("Graphic Violence", "Nudity"),
            checkMdbList = false,
        )

        assertEquals(
            base.fingerprint,
            base.copy(keywords = listOf("graphic violence!", "nudity")).fingerprint,
        )
        assertFalse(base.copy(enabled = false).fingerprint == base.fingerprint)
        assertFalse(base.copy(checkMdbList = true).fingerprint == base.fingerprint)
        assertFalse(base.copy(keywords = base.keywords + "gore").fingerprint == base.fingerprint)
    }

    @Test
    fun settingsDefaultToDisabledWithNoKeywordsAndNoMdbList() {
        val settings = UnwantedKeywordsSettings.Default

        assertFalse(settings.enabled)
        assertTrue(settings.keywords.isEmpty())
        assertFalse(settings.checkMdbList)
    }

    @Test
    fun keywordSuggestionsSkipConfiguredKeywordsAndKeepProviderOrder() {
        val suggestions = filterKeywordSuggestions(
            query = "viol",
            results = listOf("Graphic Violence", "violence", " graphic  violence ", "Gore", ""),
            existing = listOf("violence!"),
        )

        assertEquals(listOf("Graphic Violence", "Gore"), suggestions)
    }

    @Test
    fun keywordSuggestionsReturnEveryResultAndIgnoreBlankQueries() {
        val results = (1..12).map { "keyword $it" }

        assertEquals(
            results,
            filterKeywordSuggestions(query = "keyword", results = results, existing = emptyList()),
        )
        assertEquals(
            emptyList(),
            filterKeywordSuggestions(query = "   ", results = results, existing = emptyList()),
        )
    }

    @Test
    fun checkPlacementParsesAndPersistsItsStorageId() {
        assertEquals(
            UnwantedKeywordsCheckPlacement.BESIDE_GUIDE,
            UnwantedKeywordsCheckPlacement.parse(" beside_guide "),
        )
        assertNull(UnwantedKeywordsCheckPlacement.parse("future"))
        assertEquals(
            "indicator_picker",
            UnwantedKeywordsCheckPlacement.persist(UnwantedKeywordsCheckPlacement.Default),
        )
    }
}
