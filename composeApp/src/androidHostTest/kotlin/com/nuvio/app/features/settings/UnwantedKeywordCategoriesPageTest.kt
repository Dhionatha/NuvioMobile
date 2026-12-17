package com.nuvio.app.features.settings

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.UnwantedKeywordCategory
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import com.nuvio.app.features.details.components.tabTestTag
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
class UnwantedKeywordCategoriesPageTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theDefaultTabShowsOnlyInappropriateCategories() {
        showPage(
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
                    keywords = listOf("insult"),
                ),
            ),
        )

        compose.onNodeWithTag(UnwantedKeywordCategoryKind.INAPPROPRIATE.tabTestTag)
            .assertIsDisplayed()
        compose.onNodeWithText("Violence").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Language").assertDoesNotExist()
        compose.onNodeWithText("Add category").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun switchingTabsShowsTheCategoriesOfTheSelectedIndicator() {
        showPage(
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
                    keywords = listOf("insult"),
                ),
            ),
        )

        compose.onNodeWithText("Violence").performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag(UnwantedKeywordCategoryKind.POSSIBLE.tabTestTag)
            .performScrollTo()
            .performClick()

        compose.onNodeWithText("Language").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Violence").assertDoesNotExist()
    }

    @Test
    fun anEmptyTabStillOffersTheAddAction() {
        showPage(
            categories = listOf(
                UnwantedKeywordCategory(
                    id = "violence-id",
                    name = "Violence",
                    kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                ),
            ),
        )

        compose.onNodeWithTag(UnwantedKeywordCategoryKind.POSSIBLE.tabTestTag)
            .performScrollTo()
            .performClick()

        compose.onNodeWithText(
            "No categories with this indicator yet. Add one to group your keywords.",
        ).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Add category").assertCountEquals(1)
    }

    @Test
    fun subcategoriesRenderUnderTheirParentWithAddAndReorderActions() {
        showPage(
            categories = listOf(
                UnwantedKeywordCategory(
                    id = "violence-id",
                    name = "Violence",
                    kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                    children = listOf(
                        UnwantedKeywordCategory(
                            id = "gore-id",
                            name = "Gore",
                            kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                            keywords = listOf("blood"),
                        ),
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Violence").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Gore").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("blood").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Add subcategory").assertCountEquals(2)
        compose.onAllNodesWithContentDescription("Reorder").assertCountEquals(2)
    }

    private fun showPage(categories: List<UnwantedKeywordCategory>) {
        val uiState = MetaScreenSettingsUiState(
            unwantedKeywordCategories = categories,
            unwantedKeywordsEnabled = true,
        )
        compose.setContent {
            NuvioTheme {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    unwantedKeywordCategoriesContent(
                        isTablet = false,
                        uiState = uiState,
                    )
                }
            }
        }
    }
}
