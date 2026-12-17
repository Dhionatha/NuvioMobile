package com.nuvio.app.features.details

import android.app.Application
import android.content.Context
import com.nuvio.app.core.storage.ProfileScopedKey
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MetaScreenSectionsTest {
    @BeforeTest
    fun initialize() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_meta_screen_settings", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("nuvio_unwanted_keywords", Context.MODE_PRIVATE).edit().clear().commit()
        MetaScreenSettingsStorage.initialize(context)
        UnwantedKeywordsStorage.initialize(context)
        MetaScreenSettingsRepository.clearLocalState()
    }

    @AfterTest
    fun clearState() {
        MetaScreenSettingsRepository.clearLocalState()
    }

    @Test
    fun freshInstallPlacesWhereToWatchRightAfterOverview() {
        MetaScreenSettingsRepository.ensureLoaded()
        val items = MetaScreenSettingsRepository.uiState.value.items

        assertEquals(
            items.indexOfFirst { it.key == MetaScreenSectionKey.OVERVIEW } + 1,
            items.indexOfFirst { it.key == MetaScreenSectionKey.WHERE_TO_WATCH },
        )
        assertTrue(items.first { it.key == MetaScreenSectionKey.WHERE_TO_WATCH }.enabled)
    }

    @Test
    fun legacyPayloadInsertsWhereToWatchAfterOverviewWithoutReorderingTheRest() {
        MetaScreenSettingsStorage.savePayload(LegacyPayload)
        MetaScreenSettingsRepository.onProfileChanged()

        val items = MetaScreenSettingsRepository.uiState.value.items
        val legacyOrder = listOf(
            MetaScreenSectionKey.ACTIONS,
            MetaScreenSectionKey.OVERVIEW,
            MetaScreenSectionKey.PRODUCTION,
            MetaScreenSectionKey.CAST,
            MetaScreenSectionKey.COMMENTS,
            MetaScreenSectionKey.TRAILERS,
            MetaScreenSectionKey.EPISODES,
            MetaScreenSectionKey.DETAILS,
            MetaScreenSectionKey.COLLECTION,
            MetaScreenSectionKey.MORE_LIKE_THIS,
        )

        assertEquals(legacyOrder.size + 2, items.size)
        assertEquals(2, items.indexOfFirst { it.key == MetaScreenSectionKey.WHERE_TO_WATCH })
        assertEquals(
            legacyOrder,
            items.map { it.key }.filter {
                it != MetaScreenSectionKey.WHERE_TO_WATCH && it != MetaScreenSectionKey.KEYWORDS
            },
        )
        assertTrue(items.first { it.key == MetaScreenSectionKey.WHERE_TO_WATCH }.enabled)
        assertEquals(MetaScreenSectionKey.KEYWORDS, items.last().key)
        assertFalse(items.last().enabled)
    }

    @Test
    fun freshInstallPlacesKeywordsLastAndHiddenByDefault() {
        MetaScreenSettingsRepository.ensureLoaded()

        val items = MetaScreenSettingsRepository.uiState.value.items
        assertEquals(MetaScreenSectionKey.KEYWORDS, items.last().key)
        assertFalse(items.last().enabled)
    }

    @Test
    fun keywordSourcesDefaultToEverySourceAndRoundTripThroughTheProfilePayload() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertEquals(
            MetaKeywordSource.entries.toSet(),
            MetaScreenSettingsRepository.uiState.value.keywordSources,
        )

        MetaScreenSettingsRepository.setKeywordSourceEnabled(MetaKeywordSource.IMDB, false)
        MetaScreenSettingsRepository.onProfileChanged()

        assertEquals(
            setOf(MetaKeywordSource.TMDB),
            MetaScreenSettingsRepository.uiState.value.keywordSources,
        )

        MetaScreenSettingsRepository.setKeywordSourceEnabled(MetaKeywordSource.IMDB, true)
        MetaScreenSettingsRepository.onProfileChanged()

        assertEquals(
            MetaKeywordSource.entries.toSet(),
            MetaScreenSettingsRepository.uiState.value.keywordSources,
        )
    }

    @Test
    fun disabledWhereToWatchStaysDisabledAcrossReloads() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setEnabled(MetaScreenSectionKey.WHERE_TO_WATCH, false)

        MetaScreenSettingsRepository.onProfileChanged()

        val item = MetaScreenSettingsRepository.uiState.value.items
            .first { it.key == MetaScreenSectionKey.WHERE_TO_WATCH }
        assertFalse(item.enabled)
    }

    @Test
    fun reorderingWhereToWatchRoundTripsThroughTheProfilePayload() {
        MetaScreenSettingsRepository.ensureLoaded()
        val originalIndex = MetaScreenSettingsRepository.uiState.value.items
            .indexOfFirst { it.key == MetaScreenSectionKey.WHERE_TO_WATCH }
        MetaScreenSettingsRepository.moveByIndex(originalIndex, 5)

        MetaScreenSettingsRepository.onProfileChanged()

        val items = MetaScreenSettingsRepository.uiState.value.items
        assertEquals(MetaScreenSectionKey.WHERE_TO_WATCH, items[5].key)
        assertEquals(5, items[5].order)
    }

    @Test
    fun watchProviderOrderRoundTripsThroughTheProfilePayload() {
        MetaScreenSettingsRepository.ensureLoaded()
        val customOrder = listOf(
            WatchProviderOfferCategory.RENT,
            WatchProviderOfferCategory.SUBSCRIPTION,
            WatchProviderOfferCategory.BUY,
            WatchProviderOfferCategory.FREE,
            WatchProviderOfferCategory.FREE_WITH_ADS,
            WatchProviderOfferCategory.SUBSCRIPTION_WITH_ADS,
        )
        MetaScreenSettingsRepository.setWatchProviderOrder(customOrder)

        MetaScreenSettingsRepository.onProfileChanged()

        assertEquals(
            customOrder,
            MetaScreenSettingsRepository.uiState.value.watchProviderOrder,
        )
    }

    @Test
    fun watchProviderOrderDefaultsToTheRecommendedPriority() {
        MetaScreenSettingsRepository.ensureLoaded()

        assertEquals(
            WatchProviderOfferCategory.defaultOrder,
            MetaScreenSettingsRepository.uiState.value.watchProviderOrder,
        )
    }

    @Test
    fun legacyWatchProviderSortIsMigratedToTheNewOrder() {
        MetaScreenSettingsStorage.savePayload("""{"watch_provider_sort":"RENT"}""")

        MetaScreenSettingsRepository.onProfileChanged()

        val order = MetaScreenSettingsRepository.uiState.value.watchProviderOrder
        assertEquals(WatchProviderOfferCategory.RENT, order.first())
        assertEquals(WatchProviderOfferCategory.defaultOrder.size, order.size)
        assertEquals(order.size, order.distinct().size)
    }

    @Test
    fun resettingTheOrderRestoresTheRecommendedPriority() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setWatchProviderOrder(
            listOf(WatchProviderOfferCategory.FREE) + WatchProviderOfferCategory.defaultOrder,
        )

        MetaScreenSettingsRepository.resetWatchProviderOrder()

        assertEquals(
            WatchProviderOfferCategory.defaultOrder,
            MetaScreenSettingsRepository.uiState.value.watchProviderOrder,
        )
    }

    @Test
    fun unwantedKeywordsDefaultToProfileScopeWithNoKeywordsAndNoMdbList() {
        MetaScreenSettingsRepository.ensureLoaded()

        val state = MetaScreenSettingsRepository.uiState.value
        assertFalse(state.unwantedKeywordsEnabled)
        assertTrue(state.unwantedKeywords.isEmpty())
        assertEquals(UnwantedKeywordsScope.PROFILE, state.unwantedKeywordsScope)
        assertFalse(state.unwantedKeywordsCheckMdbList)
        assertEquals("profile", UnwantedKeywordsStorage.loadScope())
    }

    @Test
    fun unwantedKeywordSettingsAndListRoundTripAcrossReloads() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setUnwantedKeywordsEnabled(true)
        MetaScreenSettingsRepository.setUnwantedKeywordsCheckMdbList(true)
        MetaScreenSettingsRepository.addUnwantedKeyword("  Graphic   Violence ")
        MetaScreenSettingsRepository.addUnwantedKeyword("graphic violence")
        MetaScreenSettingsRepository.addUnwantedKeyword("Nudity")

        MetaScreenSettingsRepository.onProfileChanged()

        val state = MetaScreenSettingsRepository.uiState.value
        assertTrue(state.unwantedKeywordsEnabled)
        assertTrue(state.unwantedKeywordsCheckMdbList)
        assertEquals(UnwantedKeywordsScope.PROFILE, state.unwantedKeywordsScope)
        assertEquals(listOf("Graphic Violence", "Nudity"), state.unwantedKeywords)
    }

    @Test
    fun eachKeywordScopeKeepsItsOwnIndependentList() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.addUnwantedKeyword("Nudity")

        assertEquals(listOf("Nudity"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)
        assertTrue(UnwantedKeywordsStorage.loadProfilePayload().orEmpty().contains("Nudity"))
        assertNull(UnwantedKeywordsStorage.loadGlobalPayload())

        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)
        assertTrue(MetaScreenSettingsRepository.uiState.value.unwantedKeywords.isEmpty())
        MetaScreenSettingsRepository.addUnwantedKeyword("Violence")

        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.PROFILE)
        assertEquals(listOf("Nudity"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)

        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)
        assertEquals(listOf("Violence"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)

        MetaScreenSettingsRepository.clearUnwantedKeywords()
        assertTrue(MetaScreenSettingsRepository.uiState.value.unwantedKeywords.isEmpty())

        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.PROFILE)
        assertEquals(listOf("Nudity"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)
    }

    @Test
    fun legacyProfileKeywordsMigrateToTheProfileStorageOnFirstRun() {
        MetaScreenSettingsStorage.savePayload(
            """{"unwanted_keywords":["Graphic Violence","Nudity"],"unwanted_keywords_enabled":true}""",
        )

        MetaScreenSettingsRepository.onProfileChanged()

        val state = MetaScreenSettingsRepository.uiState.value
        assertTrue(state.unwantedKeywordsEnabled)
        assertEquals(UnwantedKeywordsScope.PROFILE, state.unwantedKeywordsScope)
        assertEquals(listOf("Graphic Violence", "Nudity"), state.unwantedKeywords)
        assertTrue(UnwantedKeywordsStorage.loadProfilePayload().orEmpty().contains("Nudity"))
        assertNull(UnwantedKeywordsStorage.loadGlobalPayload())
    }

    @Test
    fun existingGlobalKeywordsSeedTheProfileOnFirstRun() {
        UnwantedKeywordsStorage.saveGlobalPayload("""{"keywords":["Graphic Violence"]}""")

        MetaScreenSettingsRepository.onProfileChanged()

        val state = MetaScreenSettingsRepository.uiState.value
        assertEquals(UnwantedKeywordsScope.PROFILE, state.unwantedKeywordsScope)
        assertEquals(listOf("Graphic Violence"), state.unwantedKeywords)
        assertTrue(UnwantedKeywordsStorage.loadProfilePayload().orEmpty().contains("Graphic Violence"))
        assertTrue(UnwantedKeywordsStorage.loadGlobalPayload().orEmpty().contains("Graphic Violence"))
    }

    @Test
    fun aMissingProfilePayloadIsNotReseededAfterTheScopeIsKnown() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.addUnwantedKeyword("Nudity")
        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)
        UnwantedKeywordsStorage.saveGlobalPayload("""{"keywords":["Violence"]}""")

        RuntimeEnvironment.getApplication()
            .getSharedPreferences("nuvio_unwanted_keywords", Context.MODE_PRIVATE)
            .edit()
            .remove(ProfileScopedKey.of("unwanted_keywords_payload"))
            .commit()

        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.PROFILE)

        val state = MetaScreenSettingsRepository.uiState.value
        assertEquals(UnwantedKeywordsScope.PROFILE, state.unwantedKeywordsScope)
        assertTrue(state.unwantedKeywords.isEmpty())
    }

    @Test
    fun keywordScopeSurvivesProfileReloads() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)

        MetaScreenSettingsRepository.onProfileChanged()

        assertEquals(
            UnwantedKeywordsScope.GLOBAL,
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordsScope,
        )
        assertEquals("global", UnwantedKeywordsStorage.loadScope())
    }

    @Test
    fun aSyncedKeywordScopeIsAppliedAndActivatesItsOwnList() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.addUnwantedKeyword("Nudity")
        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)
        MetaScreenSettingsRepository.addUnwantedKeyword("Violence")

        assertTrue(MetaScreenSettingsRepository.applySyncedUnwantedKeywordsScope("profile"))
        assertEquals(
            UnwantedKeywordsScope.PROFILE,
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordsScope,
        )
        assertEquals(
            listOf("Nudity"),
            MetaScreenSettingsRepository.uiState.value.unwantedKeywords,
        )
        assertEquals("profile", UnwantedKeywordsStorage.loadScope())

        assertTrue(MetaScreenSettingsRepository.applySyncedUnwantedKeywordsScope("global"))
        assertEquals(
            listOf("Violence"),
            MetaScreenSettingsRepository.uiState.value.unwantedKeywords,
        )
        assertEquals("global", UnwantedKeywordsStorage.loadScope())
    }

    @Test
    fun blankOrUnknownSyncedKeywordScopesKeepTheLocalChoice() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)

        assertFalse(MetaScreenSettingsRepository.applySyncedUnwantedKeywordsScope(null))
        assertFalse(MetaScreenSettingsRepository.applySyncedUnwantedKeywordsScope(""))
        assertFalse(MetaScreenSettingsRepository.applySyncedUnwantedKeywordsScope("   "))
        assertFalse(MetaScreenSettingsRepository.applySyncedUnwantedKeywordsScope("from-a-newer-build"))

        assertEquals(
            UnwantedKeywordsScope.GLOBAL,
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordsScope,
        )
        assertEquals("global", UnwantedKeywordsStorage.loadScope())
    }

    @Test
    fun resettingDefaultsKeepsTheKeywordListAndScope() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setUnwantedKeywordsEnabled(true)
        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)
        MetaScreenSettingsRepository.addUnwantedKeyword("Nudity")

        MetaScreenSettingsRepository.resetToDefaults()

        val state = MetaScreenSettingsRepository.uiState.value
        assertFalse(state.unwantedKeywordsEnabled)
        assertEquals(UnwantedKeywordsScope.GLOBAL, state.unwantedKeywordsScope)
        assertEquals(listOf("Nudity"), state.unwantedKeywords)
    }

    @Test
    fun removingAnUnwantedKeywordIgnoresCaseAndPunctuation() {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.addUnwantedKeyword("Sci-Fi")
        MetaScreenSettingsRepository.addUnwantedKeyword("nudity")

        MetaScreenSettingsRepository.removeUnwantedKeyword("sci fi")

        assertEquals(
            listOf("nudity"),
            MetaScreenSettingsRepository.uiState.value.unwantedKeywords,
        )
    }

    @Test
    fun categoriesRoundTripWithTheirKindAndKeywords() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        val category = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        assertEquals("Violence", category.name)
        assertEquals(UnwantedKeywordCategoryKind.POSSIBLE, category.kind)
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordToCategory(
                category.id,
                "  Graphic   Violence ",
            ),
        )

        MetaScreenSettingsRepository.onProfileChanged()

        val reloaded = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        assertEquals("Violence", reloaded.name)
        assertEquals(UnwantedKeywordCategoryKind.POSSIBLE, reloaded.kind)
        assertEquals(listOf("Graphic Violence"), reloaded.keywords)
        assertTrue(UnwantedKeywordsStorage.loadProfilePayload().orEmpty().contains("\"possible\""))
        assertTrue(UnwantedKeywordsStorage.loadProfilePayload().orEmpty().contains("Graphic Violence"))
    }

    @Test
    fun legacyFlatKeywordsMigrateIntoTheDefaultInappropriateCategory() {
        UnwantedKeywordsStorage.saveProfilePayload("""{"keywords":["Graphic Violence","Nudity"]}""")
        UnwantedKeywordsStorage.saveScope("profile")

        MetaScreenSettingsRepository.onProfileChanged()

        val categories = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
        assertEquals(1, categories.size)
        assertEquals(UnwantedKeywordCategory.DefaultId, categories.single().id)
        assertEquals("", categories.single().name)
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, categories.single().kind)
        assertEquals(listOf("Graphic Violence", "Nudity"), categories.single().keywords)
        assertEquals(
            listOf("Graphic Violence", "Nudity"),
            MetaScreenSettingsRepository.uiState.value.unwantedKeywords,
        )
    }

    @Test
    fun categoriesKeepTheLegacyFlatKeywordMirrorForOlderBuilds() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Language",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        val category = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        MetaScreenSettingsRepository.addUnwantedKeywordToCategory(category.id, "gore")

        val payload = UnwantedKeywordsStorage.loadProfilePayload().orEmpty()
        assertTrue(payload.contains("\"keywords\":[\"gore\"]"))
        assertTrue(payload.contains("\"categories\""))
        assertTrue(payload.contains("\"kind\":\"possible\""))
    }

    @Test
    fun categoriesRequireAUniqueNameAndKindPairAndGloballyUniqueKeywords() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        val violence = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()

        // The same name is allowed with a different content indicator.
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "violence",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        // Reusing the same name with the same indicator is still rejected.
        assertFalse(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "VIOLENCE",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        assertFalse(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "violence",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )

        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Language",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        val language = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
            .first { it.name == "Language" }

        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordToCategory(violence.id, "violence"),
        )
        assertFalse(
            MetaScreenSettingsRepository.addUnwantedKeywordToCategory(language.id, "VIOLENCE"),
        )
        assertFalse(
            MetaScreenSettingsRepository.addUnwantedKeywordToCategory(language.id, "   "),
        )
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordToCategory(language.id, "gore"),
        )
        assertFalse(
            MetaScreenSettingsRepository.isUnwantedKeywordCategoryNameAvailable(
                "violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        assertFalse(
            MetaScreenSettingsRepository.isUnwantedKeywordCategoryNameAvailable(
                "violence",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        val possibleViolence = MetaScreenSettingsRepository.uiState.value
            .unwantedKeywordCategories
            .first { it.name == "violence" && it.kind == UnwantedKeywordCategoryKind.POSSIBLE }
        assertTrue(
            MetaScreenSettingsRepository.isUnwantedKeywordCategoryNameAvailable(
                "violence",
                UnwantedKeywordCategoryKind.POSSIBLE,
                excludingId = possibleViolence.id,
            ),
        )
    }

    @Test
    fun changingTheIndicatorRejectsANameAndKindPairInUse() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        val inappropriate = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
            .first { it.kind == UnwantedKeywordCategoryKind.INAPPROPRIATE }

        assertFalse(
            MetaScreenSettingsRepository.setUnwantedKeywordCategoryKind(
                inappropriate.id,
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        assertEquals(
            UnwantedKeywordCategoryKind.INAPPROPRIATE,
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
                .first { it.id == inappropriate.id }
                .kind,
        )
    }

    @Test
    fun editingANameAndKindTogetherChecksTheFinalPairAtomically() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Language",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        val violence = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
            .first { it.name == "Violence" }
        val language = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
            .first { it.name == "Language" }

        assertFalse(
            MetaScreenSettingsRepository.editUnwantedKeywordCategory(
                violence.id,
                "Language",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        assertFalse(
            MetaScreenSettingsRepository.editUnwantedKeywordCategory(
                language.id,
                "Violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )

        assertTrue(
            MetaScreenSettingsRepository.editUnwantedKeywordCategory(
                violence.id,
                "Language",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        val updated = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
            .first { it.id == violence.id }
        assertEquals("Language", updated.name)
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, updated.kind)
    }

    @Test
    fun creatingACategoryWithAKeywordNormalizesItAndRejectsDuplicates() {
        MetaScreenSettingsRepository.ensureLoaded()

        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                name = "Violence",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                keyword = "  Graphic   Violence ",
            ),
        )
        val created = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        assertEquals("Violence", created.name)
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, created.kind)
        assertEquals(listOf("Graphic Violence"), created.keywords)
        assertEquals(
            listOf("Graphic Violence"),
            MetaScreenSettingsRepository.uiState.value.unwantedKeywords,
        )

        assertFalse(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                name = "Language",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                keyword = "graphic violence",
            ),
        )
        assertFalse(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                name = "Language",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                keyword = "   ",
            ),
        )
        assertEquals(1, MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.size)
    }

    @Test
    fun renamingChangingTheKindAndDeletingCategoriesKeepsKeywordsConsistent() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        val category = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        MetaScreenSettingsRepository.addUnwantedKeywordToCategory(category.id, "gore")

        assertTrue(
            MetaScreenSettingsRepository.renameUnwantedKeywordCategory(category.id, "Blood"),
        )
        assertTrue(
            MetaScreenSettingsRepository.setUnwantedKeywordCategoryKind(
                category.id,
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )

        val updated = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        assertEquals("Blood", updated.name)
        assertEquals(UnwantedKeywordCategoryKind.POSSIBLE, updated.kind)
        assertEquals(listOf("gore"), updated.keywords)

        assertTrue(MetaScreenSettingsRepository.deleteUnwantedKeywordCategory(category.id))
        assertTrue(
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.isEmpty(),
        )
        assertTrue(MetaScreenSettingsRepository.uiState.value.unwantedKeywords.isEmpty())
    }

    @Test
    fun nestedSubcategoriesInheritKindHoldKeywordsAndDeleteAsSubtree() {
        MetaScreenSettingsRepository.ensureLoaded()
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        val root = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()

        // The kind passed for a subcategory is ignored: it inherits the root's indicator.
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                name = "Gore",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                parentId = root.id,
            ),
        )
        val violence = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        val gore = violence.children.single()
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, gore.kind)
        assertTrue(MetaScreenSettingsRepository.addUnwantedKeywordToCategory(gore.id, "blood"))
        assertEquals(listOf("blood"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)

        // Keywords stay globally unique, even across nesting levels.
        assertFalse(MetaScreenSettingsRepository.addUnwantedKeywordToCategory(root.id, "BLOOD"))
        // Sibling names must stay unique under the same parent...
        assertFalse(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                name = "gore",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                parentId = root.id,
            ),
        )
        // ...but the same subcategory name under another root is fine.
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Language",
                UnwantedKeywordCategoryKind.POSSIBLE,
            ),
        )
        val language = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
            .first { it.name == "Language" }
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                name = "Gore",
                kind = UnwantedKeywordCategoryKind.POSSIBLE,
                parentId = language.id,
            ),
        )

        // Reloading from storage keeps the nesting and the global keyword list.
        MetaScreenSettingsRepository.onProfileChanged()
        val reloaded = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
        assertEquals(listOf("Gore"), reloaded.first { it.name == "Violence" }.children.map { it.name })
        assertEquals(listOf("blood"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)

        // Deleting a subcategory removes only its subtree.
        val reloadedGore = reloaded.first { it.name == "Violence" }.children.single()
        assertTrue(MetaScreenSettingsRepository.deleteUnwantedKeywordCategory(reloadedGore.id))
        val afterDelete = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
        assertTrue(afterDelete.first { it.name == "Violence" }.children.isEmpty())
        assertTrue(afterDelete.first { it.name == "Language" }.children.isNotEmpty())
        assertTrue(MetaScreenSettingsRepository.uiState.value.unwantedKeywords.isEmpty())
    }

    @Test
    fun movingCategoriesReparentsSubtreesAndRejectsInvalidTargets() {
        MetaScreenSettingsRepository.ensureLoaded()
        fun find(id: String): UnwantedKeywordCategory =
            findUnwantedKeywordCategory(
                MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories,
                id,
            )!!
        fun rootNamed(name: String): UnwantedKeywordCategory =
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.first { it.name == name }
        fun addSubcategory(parentId: String, name: String): UnwantedKeywordCategory {
            assertTrue(
                MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                    name = name,
                    kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                    parentId = parentId,
                ),
            )
            return find(parentId).children.first { it.name == name }
        }

        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Violence",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Nudity",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        val gore = addSubcategory(rootNamed("Violence").id, "Gore")
        val graphic = addSubcategory(gore.id, "Graphic")
        assertTrue(MetaScreenSettingsRepository.addUnwantedKeywordToCategory(graphic.id, "blood"))

        // Reparent Gore (with Graphic and its keyword) under Nudity, keeping the indicator.
        assertTrue(
            MetaScreenSettingsRepository.moveUnwantedKeywordCategory(
                gore.id,
                rootNamed("Nudity").id,
                targetIndex = 0,
            ),
        )
        assertTrue(rootNamed("Violence").children.isEmpty())
        val movedGore = rootNamed("Nudity").children.single()
        assertEquals(listOf("Graphic"), movedGore.children.map { it.name })
        assertEquals(listOf("blood"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)

        // Reorder the roots themselves.
        assertTrue(
            MetaScreenSettingsRepository.moveUnwantedKeywordCategory(
                rootNamed("Nudity").id,
                targetParentId = null,
                targetIndex = 0,
            ),
        )
        assertEquals(
            listOf("Nudity", "Violence"),
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.map { it.name },
        )

        // A root cannot be dropped inside its own subtree.
        val deep1 = addSubcategory(rootNamed("Violence").id, "Deep1")
        val deep2 = addSubcategory(deep1.id, "Deep2")
        assertFalse(
            MetaScreenSettingsRepository.moveUnwantedKeywordCategory(
                rootNamed("Violence").id,
                targetParentId = deep2.id,
                targetIndex = 0,
            ),
        )
        // Depth cap: Gore's subtree is 2 deep; under Deep2 (depth 3) it would reach depth 5.
        assertFalse(
            MetaScreenSettingsRepository.moveUnwantedKeywordCategory(
                gore.id,
                targetParentId = deep2.id,
                targetIndex = 0,
            ),
        )
        // Sibling name collision: a root named Gore cannot move under Nudity (already has Gore).
        assertTrue(
            MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                "Gore",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        )
        assertFalse(
            MetaScreenSettingsRepository.moveUnwantedKeywordCategory(
                rootNamed("Gore").id,
                targetParentId = rootNamed("Nudity").id,
                targetIndex = 0,
            ),
        )
    }

    @Test
    fun storedNestedPayloadLoadsWithInheritedKinds() {
        UnwantedKeywordsStorage.saveProfilePayload(
            """
            {"keywords":["blood"],
             "categories":[{"id":"v","name":"Violence","kind":"inappropriate","keywords":[],
               "children":[{"id":"g","name":"Gore","kind":"possible","keywords":["blood"]}]}]}
            """.trimIndent(),
        )

        MetaScreenSettingsRepository.ensureLoaded()

        val violence = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        val gore = violence.children.single()
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, gore.kind)
        assertEquals(listOf("blood"), gore.keywords)
        assertEquals(listOf("blood"), MetaScreenSettingsRepository.uiState.value.unwantedKeywords)
    }

    @Test
    fun creatingACategoryReturnsItAndRejectsInvalidOnesWithNull() {
        MetaScreenSettingsRepository.ensureLoaded()

        val violence = MetaScreenSettingsRepository.createUnwantedKeywordCategory(
            "Violence",
            UnwantedKeywordCategoryKind.INAPPROPRIATE,
            keyword = "gore",
        )
        assertNotNull(violence)
        assertEquals("Violence", violence.name)
        assertEquals(listOf("gore"), violence.keywords)
        assertTrue(
            MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
                .any { it.id == violence.id },
        )

        // A subcategory inherits the root indicator and is returned with its parent link intact.
        val child = MetaScreenSettingsRepository.createUnwantedKeywordCategory(
            "Graphic",
            UnwantedKeywordCategoryKind.POSSIBLE,
            parentId = violence.id,
        )
        assertNotNull(child)
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, child.kind)
        assertEquals(
            listOf("Graphic"),
            findUnwantedKeywordCategory(
                MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories,
                violence.id,
            )!!.children.map { it.name },
        )

        // The keyword can only live in one node, so reusing it in another creation is rejected.
        // This is exactly why the picker chain stops sending it after the first category.
        assertNull(
            MetaScreenSettingsRepository.createUnwantedKeywordCategory(
                "Gore Again",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
                keyword = "gore",
                parentId = violence.id,
            ),
        )

        // Duplicate sibling name and unknown parent are rejected with null.
        assertNull(
            MetaScreenSettingsRepository.createUnwantedKeywordCategory(
                "Graphic",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
                parentId = violence.id,
            ),
        )
        assertNull(
            MetaScreenSettingsRepository.createUnwantedKeywordCategory(
                "Orphan",
                UnwantedKeywordCategoryKind.INAPPROPRIATE,
                parentId = "missing-id",
            ),
        )
    }

    private companion object {
        const val LegacyPayload = """
            {"items":[
              {"key":"ACTIONS","order":0},
              {"key":"OVERVIEW","order":1},
              {"key":"PRODUCTION","order":2},
              {"key":"CAST","order":3},
              {"key":"COMMENTS","order":4},
              {"key":"TRAILERS","order":5},
              {"key":"EPISODES","order":6},
              {"key":"DETAILS","order":7},
              {"key":"COLLECTION","order":8},
              {"key":"MORE_LIKE_THIS","order":9}
            ]}
        """
    }
}
