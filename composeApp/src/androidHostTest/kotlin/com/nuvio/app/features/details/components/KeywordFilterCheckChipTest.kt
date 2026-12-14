package com.nuvio.app.features.details.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.details.UnwantedKeywordCategory
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import com.nuvio.app.features.details.normalizeUnwantedKeyword
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h900dp")
class KeywordFilterCheckChipTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun longPressingTheChipShowsTheTitleKeywords() {
        showChip(keywords = listOf("Space Opera", "Time Travel"))

        openKeywordsSheet()

        compose.onNodeWithText("Keywords").assertIsDisplayed()
        compose.onNodeWithText("Space Opera").assertIsDisplayed()
        compose.onNodeWithText("Time Travel").assertIsDisplayed()
    }

    @Test
    fun normalizedDuplicateKeywordsRenderASingleChip() {
        showChip(keywords = listOf("Sci-Fi", "Sci Fi", "sci-fi"))

        openKeywordsSheet()

        assertEquals(1, compose.onAllNodesWithText("Sci-Fi").fetchSemanticsNodes().size)
        compose.onNodeWithText("Sci Fi").assertDoesNotExist()
        compose.onNodeWithText("sci-fi").assertDoesNotExist()
    }

    @Test
    fun returningToTheListAfterAddingAKeywordKeepsASingleNormalizedChip() {
        showChip(
            keywords = listOf("Sci-Fi", "Sci Fi", "Space Opera"),
            unwantedActions = actions(),
        )

        openKeywordsSheet()
        addKeywordToCategory("Sci-Fi")
        compose.onNodeWithText("Violence").performClick()

        assertEquals(1, compose.onAllNodesWithText("Sci-Fi").fetchSemanticsNodes().size)
        compose.onNodeWithText("Sci Fi").assertDoesNotExist()
        compose.onNodeWithText("Space Opera").assertIsDisplayed()
    }

    @Test
    fun returningToTheListAfterAddingAKeywordKeepsTheScrollPosition() {
        showChip(
            keywords = (1..600).map { "Keyword $it" },
            unwantedActions = actions(),
        )

        openKeywordsSheet()
        compose.onNodeWithText("Keyword 600").performScrollTo()
        compose.onNodeWithText("Keyword 600").assertIsDisplayed()
        compose.onNodeWithText("Keyword 1").assertIsNotDisplayed()
        addKeywordToCategory("Keyword 600")
        compose.onNodeWithText("Violence").performClick()

        compose.onNodeWithText("Keyword 600").assertIsDisplayed()
        compose.onNodeWithText("Keyword 1").assertIsNotDisplayed()
    }

    @Test
    fun longPressingWithNoKeywordsShowsTheEmptyState() {
        showChip(keywords = emptyList())

        openKeywordsSheet()

        compose.onNodeWithText("Keywords").assertIsDisplayed()
        compose.onNodeWithText("No keywords available for this title.").assertIsDisplayed()
    }

    @Test
    fun clickingTheChipRunsTheManualCheck() {
        var clicked = false
        showChip(keywords = listOf("Space Opera"), onClick = { clicked = true })

        compose.onNodeWithContentDescription("Check keywords").performClick()

        assertTrue(clicked)
    }

    @Test
    fun longPressingLoadsKeywordsWhenNoneWereProvided() {
        showChip(
            keywords = emptyList(),
            onLoadKeywords = { listOf("Loaded Keyword") },
        )

        openKeywordsSheet()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Loaded Keyword").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Keywords").assertIsDisplayed()
        compose.onNodeWithText("Loaded Keyword").assertIsDisplayed()
    }

    @Test
    fun longPressingAKeywordOpensTheCategoryPicker() {
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")

        compose.onNodeWithText("Add “Space Opera” to a category").assertIsDisplayed()
        compose.onNodeWithText("Violence").assertIsDisplayed()
        compose.onNodeWithText("New category").assertIsDisplayed()
    }

    @Test
    fun categoryPickerSplitsCategoriesIntoIndicatorTabs() {
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                categories = listOf(
                    UnwantedKeywordCategory(
                        id = "violence-id",
                        name = "Violence",
                        kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                        keywords = listOf("gore"),
                    ),
                    UnwantedKeywordCategory(
                        id = "language-id",
                        name = "Language",
                        kind = UnwantedKeywordCategoryKind.POSSIBLE,
                        keywords = listOf("insult", "slur"),
                    ),
                ),
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")

        compose.onNodeWithTag(UnwantedKeywordCategoryKind.INAPPROPRIATE.tabTestTag)
            .assertIsDisplayed()
        compose.onNodeWithText("Violence").assertIsDisplayed()
        compose.onNodeWithText("Keywords (1)").assertIsDisplayed()
        compose.onNodeWithText("Language").assertDoesNotExist()

        compose.onNodeWithTag(UnwantedKeywordCategoryKind.POSSIBLE.tabTestTag).performClick()

        compose.onNodeWithText("Language").assertIsDisplayed()
        compose.onNodeWithText("Keywords (2)").assertIsDisplayed()
        compose.onNodeWithText("Violence").assertDoesNotExist()
    }

    @Test
    fun thePickerOpensBeforeTheLongPressIsReleased() {
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(),
        )

        openKeywordsSheet()
        compose.onNodeWithContentDescription("Add Space Opera to a category")
            .performTouchInput { down(center) }

        compose.mainClock.advanceTimeBy(700)

        // The sheet switches to the picker while the finger is still down.
        compose.onNodeWithText("Add “Space Opera” to a category").assertIsDisplayed()
        compose.onNodeWithText("Violence").assertIsDisplayed()

        compose.onNodeWithText("Violence").performTouchInput { up() }

        // Releasing must not dismiss the sheet or close the picker.
        compose.onNodeWithText("Add “Space Opera” to a category").assertIsDisplayed()
        compose.onNodeWithText("Violence").assertIsDisplayed()
    }

    @Test
    fun pickingACategoryAddsTheKeywordAndReturnsToTheList() {
        var added: Pair<String, String>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                onAddKeyword = { categoryId, keyword ->
                    added = categoryId to keyword
                    true
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("Violence").performClick()

        assertEquals("violence-id" to "Space Opera", added)
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun creatingACategoryFromThePickerCarriesTheKeyword() {
        var created: Triple<String, UnwantedKeywordCategoryKind, String>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                onCreateCategoryWithKeyword = { name, kind, keyword ->
                    created = Triple(name, kind, keyword)
                    true
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("New category").performClick()
        compose.onNodeWithText("Category name").performTextInput("Space")
        compose.onNodeWithText("Save").performClick()

        assertEquals(
            Triple("Space", UnwantedKeywordCategoryKind.INAPPROPRIATE, "Space Opera"),
            created,
        )
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun creatingACategoryFromThePossibleTabPreselectsThatIndicator() {
        var created: Triple<String, UnwantedKeywordCategoryKind, String>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                onCreateCategoryWithKeyword = { name, kind, keyword ->
                    created = Triple(name, kind, keyword)
                    true
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithTag(UnwantedKeywordCategoryKind.POSSIBLE.tabTestTag).performClick()
        compose.onNodeWithText("New category").performClick()
        compose.onNodeWithText("Category name").performTextInput("Space")
        compose.onNodeWithText("Save").performClick()

        assertEquals(
            Triple("Space", UnwantedKeywordCategoryKind.POSSIBLE, "Space Opera"),
            created,
        )
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun theCreateFormRevalidatesTheNameWhenTheIndicatorChanges() {
        var createdKind: UnwantedKeywordCategoryKind? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                isCategoryNameAvailable = { name, kind ->
                    name != "Space" || kind == UnwantedKeywordCategoryKind.POSSIBLE
                },
                onCreateCategoryWithKeyword = { _, kind, _ ->
                    createdKind = kind
                    true
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("New category").performClick()
        compose.onNodeWithText("Category name").performTextInput("Space")
        compose.onNodeWithText("Save").assertIsNotEnabled()

        compose.onNodeWithText("Possible alert").performClick()
        compose.onNodeWithText("Save").assertIsEnabled().performClick()

        assertEquals(UnwantedKeywordCategoryKind.POSSIBLE, createdKind)
    }

    @Test
    fun alreadyConfiguredKeywordsShowACheckAndDoNotOpenThePicker() {
        NuvioToastController.dismiss()
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                configuredKeywords = setOf(normalizeUnwantedKeyword("Space Opera")),
            ),
        )

        openKeywordsSheet()

        compose.onNodeWithContentDescription("Already in your unwanted keywords")
            .assertIsDisplayed()
        addKeywordToCategory("Space Opera")

        assertEquals(
            "This keyword is already in one of your categories.",
            NuvioToastController.currentToast.value?.message,
        )
        compose.onNodeWithText("Add “Space Opera” to a category").assertDoesNotExist()
    }

    private fun openKeywordsSheet() {
        compose.onNodeWithContentDescription("Check keywords")
            .performTouchInput { longClick() }
    }

    private fun addKeywordToCategory(keyword: String) {
        compose.onNodeWithContentDescription("Add $keyword to a category")
            .performTouchInput { longClick() }
    }

    private fun actions(
        categories: List<UnwantedKeywordCategory> = listOf(
            UnwantedKeywordCategory(
                id = "violence-id",
                name = "Violence",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        ),
        configuredKeywords: Set<String> = emptySet(),
        isCategoryNameAvailable: (String, UnwantedKeywordCategoryKind) -> Boolean = { _, _ -> true },
        onAddKeyword: (String, String) -> Boolean = { _, _ -> true },
        onCreateCategoryWithKeyword: (
            String,
            UnwantedKeywordCategoryKind,
            String,
        ) -> Boolean = { _, _, _ -> true },
    ): UnwantedKeywordSheetActions = UnwantedKeywordSheetActions(
        categories = categories,
        configuredKeywords = configuredKeywords,
        isCategoryNameAvailable = isCategoryNameAvailable,
        onAddKeyword = onAddKeyword,
        onCreateCategoryWithKeyword = onCreateCategoryWithKeyword,
    )

    private fun showChip(
        keywords: List<String>,
        onClick: () -> Unit = {},
        onLoadKeywords: (suspend () -> List<String>)? = null,
        unwantedActions: UnwantedKeywordSheetActions? = null,
    ) {
        compose.setContent {
            NuvioTheme {
                KeywordFilterCheckChip(
                    keywords = keywords,
                    inProgress = false,
                    onClick = onClick,
                    onLoadKeywords = onLoadKeywords,
                    unwantedActions = unwantedActions,
                )
            }
        }
    }
}
