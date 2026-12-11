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
