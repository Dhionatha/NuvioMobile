package com.nuvio.app.features.details

import android.app.Application
import android.content.Context
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ParentsGuideIndicatorRepositoryTest {
    @BeforeTest
    fun initialize() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        context.getSharedPreferences("nuvio_meta_screen_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        context.getSharedPreferences("nuvio_unwanted_keywords", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        ParentsGuideIndicatorStorage.initialize(context)
        MetaScreenSettingsStorage.initialize(context)
        UnwantedKeywordsStorage.initialize(context)
        MetaScreenSettingsRepository.clearLocalState()
        ParentsGuideIndicatorRepository.onProfileChanged()
    }

    @Test
    fun startsWithProfileScopeAndNoIndicators() {
        ParentsGuideIndicatorRepository.ensureLoaded()

        val state = ParentsGuideIndicatorRepository.uiState.value
        assertEquals(ParentsGuideIndicatorScope.PROFILE, state.scope)
        assertEquals(emptyMap(), state.indicators)
    }

    @Test
    fun profileScopedChoicesSurviveReloadWithoutLeakingIntoGlobalMap() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)

        ParentsGuideIndicatorRepository.onProfileChanged()

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertNull(ParentsGuideIndicatorStorage.loadGlobalPayload())
    }

    @Test
    fun switchingScopeKeepsBothChoiceSetsIndependent() {
        ParentsGuideIndicatorRepository.setIndicator("tt1111111", ParentsGuideCompatibility.POSSIBLE)

        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.GLOBAL)
        ParentsGuideIndicatorRepository.setIndicator("tt2222222", ParentsGuideCompatibility.NO_INCOMPATIBILITY)

        // The global map only has its own entry; the profile map is untouched.
        assertEquals(
            mapOf("tt2222222" to ParentsGuideCompatibility.NO_INCOMPATIBILITY),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )

        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.PROFILE)
        assertEquals(
            mapOf("tt1111111" to ParentsGuideCompatibility.POSSIBLE),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )

        // Both maps survive a full reload, and so does the chosen scope.
        ParentsGuideIndicatorRepository.onProfileChanged()
        assertEquals(ParentsGuideIndicatorScope.PROFILE, ParentsGuideIndicatorRepository.uiState.value.scope)
        assertEquals(
            mapOf("tt1111111" to ParentsGuideCompatibility.POSSIBLE),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )

        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.GLOBAL)
        assertEquals(
            mapOf("tt2222222" to ParentsGuideCompatibility.NO_INCOMPATIBILITY),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
    }

    @Test
    fun clearingAnIndicatorRemovesTheEntryAndPersists() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.UNCONFIRMED)
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", null)

        ParentsGuideIndicatorRepository.onProfileChanged()

        assertEquals(emptyMap(), ParentsGuideIndicatorRepository.uiState.value.indicators)
    }

    @Test
    fun blankIdsAreIgnoredAndUnknownStoredValuesAreDropped() {
        ParentsGuideIndicatorRepository.setIndicator("   ", ParentsGuideCompatibility.POSSIBLE)
        assertEquals(emptyMap(), ParentsGuideIndicatorRepository.uiState.value.indicators)

        // Simulate a payload written by a future version with an unknown state id.
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .putString(
                com.nuvio.app.core.storage.ProfileScopedKey.of("parents_guide_indicators"),
                """{"tt1234567":"none","tt7654321":"brand-new-state"}""",
            )
            .commit()
        ParentsGuideIndicatorRepository.onProfileChanged()

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.NO_INCOMPATIBILITY),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
    }

    @Test
    fun placementAndFloatingButtonStartWithTheirDefaults() {
        ParentsGuideIndicatorRepository.ensureLoaded()

        val state = ParentsGuideIndicatorRepository.uiState.value
        assertEquals(ParentsGuideIndicatorPlacement.ON_BUTTON, state.placement)
        assertEquals(false, state.floatingButton)
    }

    @Test
    fun artworkBadgeStartsEnabled() {
        ParentsGuideIndicatorRepository.ensureLoaded()

        assertEquals(true, ParentsGuideIndicatorRepository.uiState.value.artworkBadge)
        assertEquals(true, ParentsGuideIndicatorRepository.artworkBadgeEnabled.value)
    }

    @Test
    fun artworkGuideIconStartsEnabledAndPersistsAcrossReloads() {
        ParentsGuideIndicatorRepository.ensureLoaded()
        assertEquals(true, ParentsGuideIndicatorRepository.uiState.value.artworkGuideIcon)
        assertEquals(true, ParentsGuideIndicatorRepository.artworkGuideIconEnabled.value)

        ParentsGuideIndicatorRepository.setArtworkGuideIcon(false)

        ParentsGuideIndicatorRepository.onProfileChanged()

        assertEquals(false, ParentsGuideIndicatorRepository.uiState.value.artworkGuideIcon)
        assertEquals(false, ParentsGuideIndicatorRepository.artworkGuideIconEnabled.value)
    }

    @Test
    fun artworkBadgePersistsAcrossReloads() {
        ParentsGuideIndicatorRepository.setArtworkBadge(false)

        ParentsGuideIndicatorRepository.onProfileChanged()

        assertEquals(false, ParentsGuideIndicatorRepository.uiState.value.artworkBadge)
        assertEquals(false, ParentsGuideIndicatorRepository.artworkBadgeEnabled.value)
    }

    @Test
    fun placementAndFloatingButtonPersistAcrossReloads() {
        ParentsGuideIndicatorRepository.setPlacement(ParentsGuideIndicatorPlacement.BESIDE)
        ParentsGuideIndicatorRepository.setFloatingButton(true)

        ParentsGuideIndicatorRepository.onProfileChanged()

        val state = ParentsGuideIndicatorRepository.uiState.value
        assertEquals(ParentsGuideIndicatorPlacement.BESIDE, state.placement)
        assertEquals(true, state.floatingButton)
    }

    @Test
    fun unknownStoredPlacementFallsBackToOnButton() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .putString("parents_guide_indicator_placement", "somewhere-else")
            .commit()
        ParentsGuideIndicatorRepository.onProfileChanged()

        assertEquals(
            ParentsGuideIndicatorPlacement.ON_BUTTON,
            ParentsGuideIndicatorRepository.uiState.value.placement,
        )
    }

    @Test
    fun applySyncPayloadsImportsBothRemoteMapsAndPersistsThem() {
        ParentsGuideIndicatorRepository.setIndicator("tt1111111", ParentsGuideCompatibility.POSSIBLE)
        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.GLOBAL)
        ParentsGuideIndicatorRepository.setIndicator("tt2222222", ParentsGuideCompatibility.IDENTIFIED)

        ParentsGuideIndicatorRepository.applySyncPayloads(
            globalPayload = """{"tt3333333":"none"}""",
            profilePayload = """{"tt4444444":"unconfirmed"}""",
        )

        // The scope stays where the user left it; only the maps are replaced.
        assertEquals(ParentsGuideIndicatorScope.GLOBAL, ParentsGuideIndicatorRepository.uiState.value.scope)
        assertEquals(
            mapOf("tt3333333" to ParentsGuideCompatibility.NO_INCOMPATIBILITY),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )

        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.PROFILE)
        assertEquals(
            mapOf("tt4444444" to ParentsGuideCompatibility.UNCONFIRMED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )

        // The payloads are persisted, so the remote choices survive a profile switch back.
        assertEquals("""{"tt3333333":"none"}""", ParentsGuideIndicatorStorage.loadGlobalPayload())
        assertEquals("""{"tt4444444":"unconfirmed"}""", ParentsGuideIndicatorStorage.loadProfilePayload())

        ParentsGuideIndicatorRepository.onProfileChanged()
        assertEquals(
            mapOf("tt4444444" to ParentsGuideCompatibility.UNCONFIRMED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
    }

    @Test
    fun applySyncPayloadsNeverErasesLocalChoicesWithEmptyOrUnusablePayloads() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)

        ParentsGuideIndicatorRepository.applySyncPayloads(globalPayload = "", profilePayload = null)
        ParentsGuideIndicatorRepository.applySyncPayloads(
            globalPayload = "{}",
            profilePayload = "{}",
        )
        ParentsGuideIndicatorRepository.applySyncPayloads(
            globalPayload = "not-json",
            profilePayload = "   ",
        )

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertNull(ParentsGuideIndicatorStorage.loadGlobalPayload())
    }

    @Test
    fun allIndicatorIdsUnionsBothScopeMaps() {
        ParentsGuideIndicatorRepository.setIndicator("tt1111111", ParentsGuideCompatibility.POSSIBLE)
        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.GLOBAL)
        ParentsGuideIndicatorRepository.setIndicator("tt2222222", ParentsGuideCompatibility.IDENTIFIED)

        // An id flagged in either scope qualifies for the synced id caches: both maps travel in
        // the same account blob, so the non-active one is just as useful on a remote device.
        assertEquals(
            setOf("tt1111111", "tt2222222"),
            ParentsGuideIndicatorRepository.allIndicatorIds(),
        )
    }

    @Test
    fun allIndicatorIdsIsEmptyWithNoChoices() {
        ParentsGuideIndicatorRepository.ensureLoaded()

        assertEquals(emptySet(), ParentsGuideIndicatorRepository.allIndicatorIds())
    }

    @Test
    fun reloadFromStoragePicksUpPayloadsWithoutResettingTheScope() {
        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.GLOBAL)
        ParentsGuideIndicatorRepository.setIndicator("tt1111111", ParentsGuideCompatibility.POSSIBLE)

        ParentsGuideIndicatorRepository.reloadFromStorage()

        assertEquals(ParentsGuideIndicatorScope.GLOBAL, ParentsGuideIndicatorRepository.uiState.value.scope)
        assertEquals(
            mapOf("tt1111111" to ParentsGuideCompatibility.POSSIBLE),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
    }

    @Test
    fun keywordMatchRaisesTheIndicatorAndSurvivesReload() {
        enableKeywordFilter()
        val settings = keywordSettings()
        assertTrue(ParentsGuideIndicatorRepository.shouldRunAutoKeywordCheck("tt1234567", settings))

        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = settings,
            manual = false,
            matchedKeyword = "violence",
        )

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertFalse(ParentsGuideIndicatorRepository.shouldRunAutoKeywordCheck("tt1234567", settings))

        ParentsGuideIndicatorRepository.onProfileChanged()
        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
    }

    @Test
    fun keywordMatchIsPersistedInTheProfileIndicatorPayload() {
        enableKeywordFilter()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = false,
            matchedKeyword = "violence",
        )

        assertEquals(
            """{"tt1234567":"identified"}""",
            ParentsGuideIndicatorStorage.loadProfilePayload(),
        )
        assertNull(ParentsGuideIndicatorStorage.loadGlobalPayload())
    }

    @Test
    fun keywordMatchIsPersistedInTheGlobalIndicatorPayloadWhenThatScopeIsActive() {
        ParentsGuideIndicatorRepository.setScope(ParentsGuideIndicatorScope.GLOBAL)
        enableKeywordFilter()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = false,
            matchedKeyword = "violence",
        )

        assertEquals(
            """{"tt1234567":"identified"}""",
            ParentsGuideIndicatorStorage.loadGlobalPayload(),
        )
        assertNull(ParentsGuideIndicatorStorage.loadProfilePayload())
    }

    @Test
    fun manualKeywordMatchIsPersistedLikeAnAutomaticMatch() {
        enableKeywordFilter()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = true,
            matchedKeyword = "violence",
        )

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertEquals(
            """{"tt1234567":"identified"}""",
            ParentsGuideIndicatorStorage.loadProfilePayload(),
        )
    }

    @Test
    fun possibleKeywordMatchWritesThePossibleIndicator() {
        enablePossibleKeywordFilter()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = false,
            matchedKeyword = "violence",
            matchedKind = UnwantedKeywordCategoryKind.POSSIBLE,
        )

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.POSSIBLE),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertEquals(
            """{"tt1234567":"possible"}""",
            ParentsGuideIndicatorStorage.loadProfilePayload(),
        )
    }

    @Test
    fun possibleKeywordMatchDoesNotDowngradeAnIdentifiedIndicator() {
        enableKeywordFilter()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = false,
            matchedKeyword = "violence",
            matchedKind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
        )
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = true,
            matchedKeyword = "violence",
            matchedKind = UnwantedKeywordCategoryKind.POSSIBLE,
        )

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertEquals(
            """{"tt1234567":"identified"}""",
            ParentsGuideIndicatorStorage.loadProfilePayload(),
        )
    }

    @Test
    fun inappropriateKeywordMatchUpgradesAPossibleIndicator() {
        enablePossibleKeywordFilter()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = false,
            matchedKeyword = "violence",
            matchedKind = UnwantedKeywordCategoryKind.POSSIBLE,
        )
        val category = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories.single()
        MetaScreenSettingsRepository.setUnwantedKeywordCategoryKind(
            category.id,
            UnwantedKeywordCategoryKind.INAPPROPRIATE,
        )

        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = true,
            matchedKeyword = "violence",
            matchedKind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
        )

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
    }

    @Test
    fun manualNoMatchDoesNotEraseASavedIndicator() {
        enableKeywordFilter()
        val settings = keywordSettings()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1111111",
            settings = settings,
            manual = false,
            matchedKeyword = "violence",
        )
        ParentsGuideIndicatorRepository.setIndicator("tt2222222", ParentsGuideCompatibility.POSSIBLE)

        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1111111",
            settings = settings,
            manual = true,
            matchedKeyword = null,
        )

        assertEquals(
            mapOf(
                "tt1111111" to ParentsGuideCompatibility.IDENTIFIED,
                "tt2222222" to ParentsGuideCompatibility.POSSIBLE,
            ),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
    }

    @Test
    fun manualIndicatorOverridesAKeywordMatch() {
        enableKeywordFilter()
        val settings = keywordSettings()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = settings,
            manual = false,
            matchedKeyword = "violence",
        )

        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.NO_INCOMPATIBILITY)

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.NO_INCOMPATIBILITY),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        // The explicit choice also suppresses the automatic check for the current settings.
        assertFalse(ParentsGuideIndicatorRepository.shouldRunAutoKeywordCheck("tt1234567", settings))
    }

    @Test
    fun disablingTheFilterKeepsSavedIndicators() {
        enableKeywordFilter()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = false,
            matchedKeyword = "violence",
        )

        MetaScreenSettingsRepository.setUnwantedKeywordsEnabled(false)

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertEquals(
            """{"tt1234567":"identified"}""",
            ParentsGuideIndicatorStorage.loadProfilePayload(),
        )
    }

    @Test
    fun changingTheKeywordListKeepsTheSavedIndicator() {
        enableKeywordFilter(listOf("violence"))
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = keywordSettings(),
            manual = false,
            matchedKeyword = "violence",
        )

        MetaScreenSettingsRepository.addUnwantedKeyword("nudity")

        assertEquals(
            mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
            ParentsGuideIndicatorRepository.uiState.value.indicators,
        )
        assertFalse(
            ParentsGuideIndicatorRepository.shouldRunAutoKeywordCheck(
                "tt1234567",
                keywordSettings(),
            ),
        )
    }

    @Test
    fun completedManualCheckSuppressesTheAutomaticCheck() {
        enableKeywordFilter()
        val settings = keywordSettings()
        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = settings,
            manual = true,
            matchedKeyword = null,
        )

        assertFalse(ParentsGuideIndicatorRepository.shouldRunAutoKeywordCheck("tt1234567", settings))
    }

    @Test
    fun resultsComputedForStaleSettingsAreIgnored() {
        enableKeywordFilter()
        val staleSettings = keywordSettings()
        MetaScreenSettingsRepository.addUnwantedKeyword("nudity")

        ParentsGuideIndicatorRepository.recordKeywordCheck(
            imdbId = "tt1234567",
            settings = staleSettings,
            manual = false,
            matchedKeyword = "violence",
        )

        assertEquals(emptyMap(), ParentsGuideIndicatorRepository.uiState.value.indicators)
    }

    private fun enableKeywordFilter(keywords: List<String> = listOf("violence")) {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setUnwantedKeywordsEnabled(true)
        keywords.forEach(MetaScreenSettingsRepository::addUnwantedKeyword)
    }

    private fun enablePossibleKeywordFilter(keyword: String = "violence") {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.setUnwantedKeywordsEnabled(true)
        MetaScreenSettingsRepository.addUnwantedKeywordCategory(
            name = "Possible",
            kind = UnwantedKeywordCategoryKind.POSSIBLE,
        )
        val category = MetaScreenSettingsRepository.uiState.value.unwantedKeywordCategories
            .first { it.name == "Possible" }
        MetaScreenSettingsRepository.addUnwantedKeywordToCategory(category.id, keyword)
    }

    private fun keywordSettings(): UnwantedKeywordsSettings {
        val state = MetaScreenSettingsRepository.uiState.value
        return UnwantedKeywordsSettings(
            enabled = state.unwantedKeywordsEnabled,
            categories = state.unwantedKeywordCategories,
            checkMdbList = state.unwantedKeywordsCheckMdbList,
        )
    }
}
