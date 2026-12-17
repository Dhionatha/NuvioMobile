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
    fun nestedCategoriesInheritTheRootKindAndDeduplicateGlobally() {
        val normalized = normalizeUnwantedKeywordCategories(
            listOf(
                UnwantedKeywordCategory(
                    id = "language",
                    name = "Language",
                    kind = UnwantedKeywordCategoryKind.POSSIBLE,
                    keywords = listOf("Words"),
                    children = listOf(
                        UnwantedKeywordCategory(
                            id = "swears",
                            name = "Swears",
                            kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                            keywords = listOf("bunda", "Merda"),
                        ),
                        UnwantedKeywordCategory(
                            id = "childish",
                            name = "Childish",
                            keywords = listOf("BUNDA", "burro"),
                        ),
                    ),
                ),
            ),
        )

        val root = normalized.single()
        assertEquals(UnwantedKeywordCategoryKind.POSSIBLE, root.kind)
        assertEquals(listOf("Words"), root.keywords)
        val swears = root.children[0]
        assertEquals(UnwantedKeywordCategoryKind.POSSIBLE, swears.kind)
        assertEquals(listOf("bunda", "Merda"), swears.keywords)
        // The normalized duplicate in the sibling leaf is dropped; the tree stays global-unique.
        assertEquals(listOf("burro"), root.children[1].keywords)
        assertEquals(listOf("Words", "bunda", "Merda", "burro"), root.allKeywords)
    }

    @Test
    fun normalizationPrunesNodesBeyondTheDepthCap() {
        fun leaf(id: String, depth: Int): UnwantedKeywordCategory =
            UnwantedKeywordCategory(
                id = id,
                children = if (depth < 6) listOf(leaf("$id-child", depth + 1)) else emptyList(),
            )

        val normalized = normalizeUnwantedKeywordCategories(listOf(leaf("root", 1)))

        assertEquals(4, normalized.single().subtreeHeight)
        assertEquals(4, normalized.allUnwantedKeywordNodes().size)
    }

    @Test
    fun matchingReturnsTheOwningLeafWithTheRootKindAndPath() {
        val categories = listOf(
            UnwantedKeywordCategory(
                id = "language",
                name = "Language",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                keywords = listOf("swearing"),
                children = listOf(
                    UnwantedKeywordCategory(
                        id = "swears",
                        name = "Swears",
                        keywords = listOf("bunda"),
                    ),
                ),
            ),
        )

        val leafMatch = findMatchingUnwantedKeyword(listOf("Bunda"), categories)
        assertEquals("swears", leafMatch?.categoryId)
        assertEquals("Language › Swears", leafMatch?.categoryName)
        assertEquals(UnwantedKeywordCategoryKind.POSSIBLE, leafMatch?.kind)

        // A mixed node (own keywords plus children) still matches on its own keywords.
        val ownMatch = findMatchingUnwantedKeyword(listOf("Swearing"), categories)
        assertEquals("language", ownMatch?.categoryId)
        assertEquals("Language", ownMatch?.categoryName)
    }

    @Test
    fun dragTargetResolvesReorderReparentAndDepthLimits() {
        val flat = flattenUnwantedKeywordCategories(
            listOf(
                UnwantedKeywordCategory(
                    id = "a",
                    name = "A",
                    children = listOf(
                        UnwantedKeywordCategory(id = "a1", name = "A1"),
                        UnwantedKeywordCategory(id = "a2", name = "A2"),
                    ),
                ),
                UnwantedKeywordCategory(id = "b", name = "B"),
            ),
        )

        // Reorder within the same parent: A1 after A2 (slot 2 in [A, A2, B], depth 2).
        val reorder = resolveUnwantedKeywordDragTarget(flat, "a1", slotIndex = 2, desiredDepth = 2)
        assertEquals("a", reorder?.parentId)
        assertEquals(1, reorder?.siblingIndex)
        assertEquals(2, reorder?.depth)

        // Reparent as first child of A: slot right after A (slot 1 in [A, A2, B]), depth 2.
        val reparent = resolveUnwantedKeywordDragTarget(flat, "b", slotIndex = 1, desiredDepth = 2)
        assertEquals("a", reparent?.parentId)
        assertEquals(0, reparent?.siblingIndex)

        // Move to the very end as a root: slot at the end, depth 1.
        val toRoot = resolveUnwantedKeywordDragTarget(flat, "a1", slotIndex = 4, desiredDepth = 1)
        assertEquals(null, toRoot?.parentId)
        assertEquals(2, toRoot?.siblingIndex)

        // A three-deep subtree cannot land deeper than depth 2 (deepest node would exceed 4).
        val deepFlat = flattenUnwantedKeywordCategories(
            listOf(
                UnwantedKeywordCategory(
                    id = "x",
                    name = "X",
                    children = listOf(
                        UnwantedKeywordCategory(
                            id = "x1",
                            name = "X1",
                            children = listOf(UnwantedKeywordCategory(id = "x2", name = "X2")),
                        ),
                    ),
                ),
                UnwantedKeywordCategory(id = "y", name = "Y"),
            ),
        )
        val clamped = resolveUnwantedKeywordDragTarget(deepFlat, "x", slotIndex = 1, desiredDepth = 4)
        assertTrue((clamped?.depth ?: 99) <= 2)
    }

    @Test
    fun movingANodeBetweenParentsOfTheSameKindKeepsTheFingerprint() {
        val leaf = UnwantedKeywordCategory(
            id = "leaf",
            name = "Leaf",
            keywords = listOf("gore"),
        )
        val underA = UnwantedKeywordsSettings(
            enabled = true,
            categories = listOf(
                UnwantedKeywordCategory(id = "a", name = "A", children = listOf(leaf)),
                UnwantedKeywordCategory(id = "b", name = "B"),
            ),
        )
        val underB = UnwantedKeywordsSettings(
            enabled = true,
            categories = listOf(
                UnwantedKeywordCategory(id = "a", name = "A"),
                UnwantedKeywordCategory(id = "b", name = "B", children = listOf(leaf)),
            ),
        )

        assertEquals(underA.fingerprint, underB.fingerprint)
        assertEquals(listOf("gore"), underA.keywords)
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
