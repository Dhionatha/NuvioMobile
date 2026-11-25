package com.nuvio.app.features.details.components

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import com.nuvio.app.features.details.ParentsGuideIndicatorStorage
import com.nuvio.app.features.player.ParentalGuideCategoryDetail
import com.nuvio.app.features.player.ParentalGuideCategoryKey
import com.nuvio.app.features.player.ParentalGuideDetails
import com.nuvio.app.features.player.ParentalGuideReview
import com.nuvio.app.features.player.ParentalGuideSeverityVote
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-port")
class ParentsGuideSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val guide = ParentalGuideDetails(
        categories = listOf(
            ParentalGuideCategoryDetail(
                key = ParentalGuideCategoryKey.VIOLENCE,
                dominantSeverity = "moderate",
                totalVotes = 42,
                severityVotes = listOf(
                    ParentalGuideSeverityVote(level = "none", votes = 5),
                    ParentalGuideSeverityVote(level = "mild", votes = 5),
                    ParentalGuideSeverityVote(level = "moderate", votes = 32),
                ),
                reviews = listOf(
                    ParentalGuideReview(text = "A fight ends with visible blood."),
                    ParentalGuideReview(text = "The killer is revealed early.", isSpoiler = true),
                ),
            ),
            ParentalGuideCategoryDetail(
                key = ParentalGuideCategoryKey.NUDITY,
                dominantSeverity = "none",
                totalVotes = 10,
                reviews = emptyList(),
            ),
        ),
    )

    @Before
    fun initialize() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        ParentsGuideIndicatorStorage.initialize(context)
        ParentsGuideIndicatorRepository.onProfileChanged()
    }

    @Test
    fun showsEveryCategoryWithDominantSeverityAndKeepsSpoilersHiddenUntilTapped() {
        show()

        compose.onNodeWithText("Violence").assertIsDisplayed()
        compose.onNodeWithText("Moderate").assertIsDisplayed()
        compose.onNodeWithText("A fight ends with visible blood.").assertIsDisplayed()
        compose.onNodeWithText("Nudity").assertIsDisplayed()
        compose.onNodeWithText("None").assertIsDisplayed()

        // Spoiler review is behind the reveal affordance.
        compose.onNodeWithText("The killer is revealed early.").assertDoesNotExist()
        compose.onNodeWithText("Spoiler — tap to reveal").assertIsDisplayed().performClick()
        compose.onNodeWithText("The killer is revealed early.").assertIsDisplayed()
    }

    @Test
    fun pickingAStateStoresItAndReflectsItInTheHeaderAndOnReload() {
        show()

        // No indicator chosen yet: only the "Evaluate" affordance is offered.
        compose.onNodeWithText("Evaluate").assertIsDisplayed().performClick()
        compose.onNodeWithText("Compatibility indicator").assertIsDisplayed()
        compose.onNodeWithText("Identified").performClick()

        compose.runOnIdle {
            assertEquals(
                mapOf("tt1234567" to ParentsGuideCompatibility.IDENTIFIED),
                ParentsGuideIndicatorRepository.uiState.value.indicators,
            )
        }

        // The header now shows the full state label instead of "Evaluate".
        compose.onNodeWithText("Identified").assertIsDisplayed()
        compose.onNodeWithText("Evaluate").assertDoesNotExist()

        // Reopening the sheet for the same title restores the saved state.
        show()
        compose.onNodeWithText("Identified").assertIsDisplayed()
    }

    @Test
    fun clearingAnIndicatorReturnsTheHeaderToTheEvaluateAffordance() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.POSSIBLE)
        show()

        compose.onNodeWithText("Possible").assertIsDisplayed().performClick()
        compose.onNodeWithText("Compatibility indicator").assertIsDisplayed()
        compose.onNodeWithText("Clear indicator").performClick()

        compose.runOnIdle {
            assertNull(ParentsGuideIndicatorRepository.uiState.value.indicators["tt1234567"])
        }
        compose.onNodeWithText("Evaluate").assertIsDisplayed()
    }

    @Test
    fun imdbLinkIsASecondaryActionInsideTheSheet() {
        var openedUrl: String? = null
        show(onOpenExternalUrl = { openedUrl = it })

        compose.onNodeWithText("Open on IMDb").assertIsDisplayed().performClick()

        compose.runOnIdle {
            assertEquals("https://www.imdb.com/title/tt1234567/parentalguide/", openedUrl)
        }
    }

    @Test
    fun unavailableGuideShowsAMessageInsteadOfCategories() {
        show(guideLoader = { null })

        compose.onNodeWithText("Parents Guide unavailable for this title").assertIsDisplayed()
        compose.onNodeWithText("Violence").assertDoesNotExist()
    }

    @Test
    fun voteCountsAreShownUnderTheCategoryHeader() {
        show()

        compose.onNodeWithText("32 of 42 rated this Moderate").assertIsDisplayed()
        compose.onNodeWithText("None: 5 · Mild: 5 · Moderate: 32").assertIsDisplayed()
    }

    private var contentSet = false
    private var sheetVisible = androidx.compose.runtime.mutableStateOf(false)
    private var currentUrlOpener: (String) -> Unit = {}
    private var currentLoader: suspend (String) -> ParentalGuideDetails? = { guide }

    private fun show(
        onOpenExternalUrl: (String) -> Unit = { },
        guideLoader: suspend (String) -> ParentalGuideDetails? = { guide },
    ) {
        currentUrlOpener = onOpenExternalUrl
        currentLoader = guideLoader
        if (contentSet) {
            // Reopen: hide the current instance first so the next show() mounts a fresh one.
            sheetVisible.value = false
            compose.waitUntil(5_000) { !headerExists() }
            sheetVisible.value = true
        } else {
            contentSet = true
            sheetVisible.value = true
            compose.setContent {
                NuvioTheme {
                    if (sheetVisible.value) {
                        ParentsGuideSheet(
                            imdbId = "tt1234567",
                            title = "Movie",
                            onOpenExternalUrl = { currentUrlOpener(it) },
                            onDismiss = { sheetVisible.value = false },
                            guideLoader = { currentLoader(it) },
                        )
                    }
                }
            }
        }
        compose.waitUntil(5_000) { headerExists() }
    }

    private fun headerExists(): Boolean =
        compose.onAllNodesWithText("Movie", useUnmergedTree = true)
            .fetchSemanticsNodes()
            .isNotEmpty()
}
