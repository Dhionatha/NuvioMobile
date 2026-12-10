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
    fun matchingRequiresTheCompletePhrase() {
        assertTrue(unwantedKeywordPhraseMatches("violence", "Violence"))
        assertFalse(unwantedKeywordPhraseMatches("violence", "Graphic violence"))
        assertFalse(unwantedKeywordPhraseMatches("violence", "nonviolence"))
        assertFalse(unwantedKeywordPhraseMatches("sci-fi", "science-fiction themes"))
        assertTrue(unwantedKeywordPhraseMatches("sci fi", "SCI-FI"))
        assertTrue(unwantedKeywordPhraseMatches("graphic violence", "Graphic Violence"))
        assertFalse(unwantedKeywordPhraseMatches("graphic violence", "graphic and violence"))
        assertFalse(unwantedKeywordPhraseMatches("   ", "anything"))
    }

    @Test
    fun findsTheStrongestMatchingCategoryAndReturnsItsDetails() {
        val categories = listOf(
            UnwantedKeywordCategory(
                id = "possible",
                name = "Soft",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                keywords = listOf("violence"),
            ),
            UnwantedKeywordCategory(
                id = "strong",
                name = "Hard",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                keywords = listOf("graphic violence"),
            ),
        )

        val matched = findMatchingUnwantedKeyword(
            keywords = listOf("Graphic Violence", "Time Travel"),
            categories = categories,
        )

        assertEquals("graphic violence", matched?.keyword)
        assertEquals("strong", matched?.categoryId)
        assertEquals("Hard", matched?.categoryName)
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, matched?.kind)
        assertNull(
            findMatchingUnwantedKeyword(
                keywords = listOf("Time Travel"),
                categories = categories,
            ),
        )
    }

    @Test
    fun earlierCategoryWinsWhenTwoCategoriesShareTheSameKind() {
        val categories = listOf(
            UnwantedKeywordCategory(
                id = "first",
                name = "First",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                keywords = listOf("violence"),
            ),
            UnwantedKeywordCategory(
                id = "second",
                name = "Second",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                keywords = listOf("gore"),
            ),
        )

        val matched = findMatchingUnwantedKeyword(
            keywords = listOf("gore", "violence"),
            categories = categories,
        )

        assertEquals("first", matched?.categoryId)
        assertEquals("violence", matched?.keyword)
    }

    @Test
    fun defaultCategoryRendersWithABlankNameButKeepsTheMigratedKeywords() {
        val category = UnwantedKeywordCategory.default(listOf("  Graphic   Violence ", "Nudity"))

        assertEquals(UnwantedKeywordCategory.DefaultId, category.id)
        assertEquals("", category.name)
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, category.kind)
        assertEquals(listOf("Graphic Violence", "Nudity"), category.keywords)
    }

    @Test
    fun categoryListIsTrimmedDeduplicatedAndBounded() {
        val normalized = normalizeUnwantedKeywordCategories(
            listOf(
                UnwantedKeywordCategory(
                    id = "one",
                    name = "  First  ",
                    keywords = listOf("  Graphic   Violence ", "graphic violence", "", "Nudity"),
                ),
                UnwantedKeywordCategory(
                    id = "one",
                    name = "Duplicate id",
                    keywords = listOf("Gore"),
                ),
                UnwantedKeywordCategory(
                    id = "two",
                    name = "Second",
                    keywords = listOf("nudity", "Violence"),
                ),
            ),
        )

        assertEquals(2, normalized.size)
        assertEquals("First", normalized[0].name)
        assertEquals(listOf("Graphic Violence", "Nudity"), normalized[0].keywords)
        assertEquals(listOf("Violence"), normalized[1].keywords)
        assertEquals(
            MaxUnwantedKeywords,
            normalizeUnwantedKeywordCategories(
                listOf(
                    UnwantedKeywordCategory(
                        id = "many",
                        keywords = List(MaxUnwantedKeywords + 10) { "kw$it" },
                    ),
                ),
            ).sumOf { it.keywords.size },
        )
        assertEquals(
            MaxUnwantedKeywordCategories,
            normalizeUnwantedKeywordCategories(
                (0 until MaxUnwantedKeywordCategories + 5).map { index ->
                    UnwantedKeywordCategory(id = "category-$index")
                },
            ).size,
        )
    }

    @Test
    fun keywordListIsTrimmedDeduplicatedAndBounded() {
        val normalized = normalizeUnwantedKeywordList(
            listOf("  Graphic   Violence ", "graphic violence", "", "  ", "Nudity"),
        )

        assertEquals(listOf("Graphic Violence", "Nudity"), normalized)
        assertEquals(
            MaxUnwantedKeywords,
            normalizeUnwantedKeywordList(List(MaxUnwantedKeywords + 10) { "kw$it" }).size,
        )
    }

    @Test
    fun fingerprintIgnoresNamesCaseAndPunctuationButTracksTheEffectiveSettings() {
        val base = UnwantedKeywordsSettings(
            enabled = true,
            categories = listOf(
                UnwantedKeywordCategory(
                    id = "default",
                    name = "General",
                    kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                    keywords = listOf("Graphic Violence", "Nudity"),
                ),
            ),
            checkMdbList = false,
        )

        assertEquals(
            base.fingerprint,
            base.copy(
                categories = listOf(
                    base.categories.single().copy(
                        name = "Renamed",
                        keywords = listOf("graphic violence!", "nudity"),
                    ),
                ),
            ).fingerprint,
        )
        assertFalse(base.copy(enabled = false).fingerprint == base.fingerprint)
        assertFalse(base.copy(checkMdbList = true).fingerprint == base.fingerprint)
        assertFalse(
            base.copy(
                categories = listOf(
                    base.categories.single().copy(
                        kind = UnwantedKeywordCategoryKind.POSSIBLE,
                    ),
                ),
            ).fingerprint == base.fingerprint,
        )
        assertFalse(
            base.copy(
                categories = base.categories + UnwantedKeywordCategory(id = "extra"),
            ).fingerprint == base.fingerprint,
        )
    }

    @Test
    fun settingsDefaultToDisabledWithNoCategoriesAndNoMdbList() {
        val settings = UnwantedKeywordsSettings.Default

        assertFalse(settings.enabled)
        assertTrue(settings.categories.isEmpty())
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
    fun categoryKindMapsToTheParentsGuideIndicator() {
        assertEquals(
            ParentsGuideCompatibility.IDENTIFIED,
            UnwantedKeywordCategoryKind.INAPPROPRIATE.indicator,
        )
        assertEquals(
            ParentsGuideCompatibility.POSSIBLE,
            UnwantedKeywordCategoryKind.POSSIBLE.indicator,
        )
        assertEquals(
            UnwantedKeywordCategoryKind.INAPPROPRIATE,
            UnwantedKeywordCategoryKind.fromStorageId("unknown"),
        )
        assertEquals(
            UnwantedKeywordCategoryKind.POSSIBLE,
            UnwantedKeywordCategoryKind.parse("possible"),
        )
    }
}
