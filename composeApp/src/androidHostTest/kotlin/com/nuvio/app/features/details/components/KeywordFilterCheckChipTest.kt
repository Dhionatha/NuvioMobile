package com.nuvio.app.features.details.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import com.nuvio.app.features.details.MaxUnwantedKeywordCategories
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
        compose.onNodeWithText("Add to Violence").performClick()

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
        compose.onNodeWithText("Add to Violence").performClick()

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
    fun categoryPickerNavigatesIntoFoldersAndAddsFromLeaves() {
        var added: Pair<String, String>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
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
                onAddKeyword = { categoryId, keyword ->
                    added = categoryId to keyword
                    true
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")

        // The root level shows only roots; Gore is hidden inside Violence.
        compose.onNodeWithText("Violence").assertIsDisplayed()
        compose.onNodeWithText("Gore").assertDoesNotExist()

        compose.onNodeWithText("Violence").performClick()

        // Inside the folder: breadcrumb on top, Gore as a row that is itself a folder.
        compose.onNodeWithText("Violence").assertIsDisplayed()
        compose.onNodeWithText("Gore").assertIsDisplayed()
        compose.onNodeWithText("Gore").performClick()

        // The leaf folder adds the keyword via its "Add to …" row.
        compose.onNodeWithText("Add to Violence › Gore").assertIsDisplayed()
        compose.onNodeWithText("Add to Violence › Gore").performClick()

        assertEquals("gore-id" to "Space Opera", added)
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
        // Every category is a folder now: enter Violence, then add the keyword to it.
        compose.onNodeWithText("Violence").performClick()
        compose.onNodeWithText("Add to Violence").performClick()

        assertEquals("violence-id" to "Space Opera", added)
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun creatingACategoryLandsInsideItWithAddToVisibleAndWorking() {
        var created: Pair<String, UnwantedKeywordCategoryKind>? = null
        var added: Pair<String, String>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                // The fake "creates" the Space node that already stands in for it in the
                // fixture, so the picker can land inside it after saving.
                categories = listOf(
                    UnwantedKeywordCategory(
                        id = "space-id",
                        name = "Space",
                        kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                        children = listOf(
                            UnwantedKeywordCategory(
                                id = "sub-id",
                                name = "Sub",
                                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                            ),
                        ),
                    ),
                ),
                onAddKeyword = { categoryId, keyword ->
                    added = categoryId to keyword
                    true
                },
                onCreateCategory = { name, kind, _ ->
                    created = name to kind
                    "space-id"
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("New category").performClick()
        compose.onNodeWithText("Category name").performTextInput("Space")
        compose.onNodeWithText("Save").performClick()

        assertEquals("Space" to UnwantedKeywordCategoryKind.INAPPROPRIATE, created)
        // Saving lands inside the new category with the keyword still pending, so the
        // "Add to …" row is right there alongside the new folder's contents.
        compose.onNodeWithText("Add to Space").assertIsDisplayed()
        compose.onNodeWithText("Sub").assertIsDisplayed()
        compose.onNodeWithText("Add to Space").performClick()

        assertEquals("space-id" to "Space Opera", added)
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun creatingACategoryFromThePossibleTabPreselectsThatIndicator() {
        var created: Pair<String, UnwantedKeywordCategoryKind>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                onCreateCategory = { name, kind, _ ->
                    created = name to kind
                    "created-id"
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithTag(UnwantedKeywordCategoryKind.POSSIBLE.tabTestTag).performClick()
        compose.onNodeWithText("New category").performClick()
        compose.onNodeWithText("Category name").performTextInput("Space")
        compose.onNodeWithText("Save").performClick()

        assertEquals("Space" to UnwantedKeywordCategoryKind.POSSIBLE, created)
        // Back in the (possible) picker at its root level, not in the keyword list.
        compose.onNodeWithText("New category").assertIsDisplayed()
    }

    @Test
    fun theCreateFormRevalidatesTheNameWhenTheIndicatorChanges() {
        var createdKind: UnwantedKeywordCategoryKind? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                isCategoryNameAvailable = { name, kind, _ ->
                    name != "Space" || kind == UnwantedKeywordCategoryKind.POSSIBLE
                },
                onCreateCategory = { _, kind, _ ->
                    createdKind = kind
                    "created-id"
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

    @Test
    fun theCreationChainLandsInsideEachNewLevelAndAddsTheKeywordAtTheEnd() {
        var createdName: String? = null
        var createdKind: UnwantedKeywordCategoryKind? = null
        var createdParentId: String? = null
        var added: Pair<String, String>? = null
        var createCalls = 0
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                categories = deepCategoryTree(),
                onAddKeyword = { categoryId, keyword ->
                    added = categoryId to keyword
                    true
                },
                onCreateCategory = { name, kind, parentId ->
                    createdName = name
                    createdKind = kind
                    createdParentId = parentId
                    createCalls += 1
                    // Stand-ins for the created nodes, already present in the fixture tree.
                    if (createCalls == 1) "mid-id" else "leaf-id"
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")

        // The root level only creates top-level categories.
        compose.onNodeWithText("New subcategory").assertDoesNotExist()
        compose.onNodeWithText("Violence").performClick()
        compose.onNodeWithText("Gore").performClick()
        compose.onNodeWithText("New subcategory").performClick()

        compose.onNodeWithText("New subcategory").assertIsDisplayed()
        compose.onNodeWithText("Inside Violence › Gore").assertIsDisplayed()
        compose.onNodeWithText("Inappropriate").assertDoesNotExist()
        compose.onNodeWithText("Possible alert").assertDoesNotExist()
        compose.onNodeWithText("Category name").performTextInput("Graphic")
        compose.onNodeWithText("Save").performClick()

        assertEquals("Graphic", createdName)
        assertEquals(UnwantedKeywordCategoryKind.INAPPROPRIATE, createdKind)
        assertEquals("gore-id", createdParentId)

        // Saving landed inside the new subcategory with the keyword still pending: the
        // "Add to …" row is visible and the chain can continue to the next level.
        compose.onNodeWithText("Violence › Gore › Mid").assertIsDisplayed()
        compose.onNodeWithText("Add to Violence › Gore › Mid").assertIsDisplayed()
        compose.onNodeWithText("Leaf").assertIsDisplayed()
        compose.onNodeWithText("New subcategory").performClick()
        compose.onNodeWithText("Inside Violence › Gore › Mid").assertIsDisplayed()
        compose.onNodeWithText("Category name").performTextInput("Great")
        compose.onNodeWithText("Save").performClick()

        assertEquals("Great", createdName)
        assertEquals("mid-id", createdParentId)

        // Inside the depth-4 category the chain stops, but the keyword can still be added here.
        compose.onNodeWithText("Violence › Gore › Mid › Leaf").assertIsDisplayed()
        compose.onNodeWithText("New subcategory").assertDoesNotExist()
        compose.onNodeWithText("Add to Violence › Gore › Mid › Leaf").performClick()

        assertEquals("leaf-id" to "Space Opera", added)
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun subcategoryNameCollidingWithASiblingDisablesSave() {
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                categories = deepCategoryTree(),
                isCategoryNameAvailable = { name, _, parentId ->
                    !(name == "Graphic" && parentId == "gore-id")
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("Violence").performClick()
        compose.onNodeWithText("Gore").performClick()
        compose.onNodeWithText("New subcategory").performClick()
        compose.onNodeWithText("Category name").performTextInput("Graphic")

        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun addToCurrentCategoryAddsTheKeywordToTheInternalNode() {
        var added: Pair<String, String>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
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
                onAddKeyword = { categoryId, keyword ->
                    added = categoryId to keyword
                    true
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("Violence").performClick()
        compose.onNodeWithText("Add to Violence").performClick()

        assertEquals("violence-id" to "Space Opera", added)
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun backButtonPopsOneFolderLevelBeforeLeavingThePicker() {
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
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
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("Violence").performClick()
        compose.onNodeWithText("Gore").assertIsDisplayed()

        compose.onNodeWithContentDescription("Back").performClick()

        // Back at the root level: folders collapse, no Gore row, root actions return.
        compose.onNodeWithText("Gore").assertDoesNotExist()
        compose.onNodeWithText("New category").assertIsDisplayed()

        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun creatingASubcategoryUnderALeafCategoryCarriesTheLeafAsParent() {
        var createdParentId: String? = null
        var createdName: String? = null
        var added: Pair<String, String>? = null
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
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
                                children = listOf(
                                    UnwantedKeywordCategory(
                                        id = "graphic-id",
                                        name = "Graphic",
                                        kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
                onAddKeyword = { categoryId, keyword ->
                    added = categoryId to keyword
                    true
                },
                onCreateCategory = { name, _, parentId ->
                    createdName = name
                    createdParentId = parentId
                    "graphic-id"
                },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("Violence").performClick()
        // Gore already has a child, but the folder still accepts another subcategory.
        compose.onNodeWithText("Gore").performClick()
        compose.onNodeWithText("New subcategory").assertIsDisplayed()
        compose.onNodeWithText("New subcategory").performClick()
        compose.onNodeWithText("Inside Violence › Gore").assertIsDisplayed()
        compose.onNodeWithText("Category name").performTextInput("Graphic")
        compose.onNodeWithText("Save").performClick()

        assertEquals("Graphic", createdName)
        assertEquals("gore-id", createdParentId)
        // Saving landed inside the new subcategory under the former leaf, with "Add to …" ready.
        compose.onNodeWithText("Violence › Gore › Graphic").assertIsDisplayed()
        compose.onNodeWithText("Add to Violence › Gore › Graphic").performClick()

        assertEquals("graphic-id" to "Space Opera", added)
        compose.onNodeWithText("Keywords").assertIsDisplayed()
    }

    @Test
    fun depthFourLeafFolderOffersAddToCurrentButNoNewSubcategory() {
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(categories = deepCategoryTree()),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("Violence").performClick()
        compose.onNodeWithText("Gore").performClick()
        compose.onNodeWithText("Mid").performClick()
        compose.onNodeWithText("Leaf").performClick()

        compose.onNodeWithText("Add to Violence › Gore › Mid › Leaf").assertIsDisplayed()
        compose.onNodeWithText("New subcategory").assertDoesNotExist()
    }

    @Test
    fun aRejectedCreationKeepsTheFormOpenAndExplainsWhy() {
        NuvioToastController.dismiss()
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(
                onCreateCategory = { _, _, _ -> null },
            ),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")
        compose.onNodeWithText("New category").performClick()
        compose.onNodeWithText("Category name").performTextInput("Space")
        compose.onNodeWithText("Save").performClick()

        assertEquals(
            "Couldn’t create the category.",
            NuvioToastController.currentToast.value?.message,
        )
        // The form stays open with the typed name instead of looking like a dead button.
        compose.onNodeWithText("New category").assertIsDisplayed()
        compose.onNodeWithText("Category name").assertIsDisplayed()
    }

    @Test
    fun theRootCreateRowIsHiddenWhenTheNodeCapIsReached() {
        // Twenty roots with four children each hit the 100-node cap without exceeding the
        // 20-root cap, so the repository would reject a new root even though the root limit
        // alone still allows one.
        val cappedTree = List(MaxUnwantedKeywordCategories) { rootIndex ->
            UnwantedKeywordCategory(
                id = "root-$rootIndex",
                name = "Root $rootIndex",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                children = List(4) { childIndex ->
                    UnwantedKeywordCategory(
                        id = "root-$rootIndex-child-$childIndex",
                        name = "Child $childIndex",
                        kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                    )
                },
            )
        }
        showChip(
            keywords = listOf("Space Opera"),
            unwantedActions = actions(categories = cappedTree),
        )

        openKeywordsSheet()
        addKeywordToCategory("Space Opera")

        compose.onNodeWithText("New category").assertDoesNotExist()
    }

    private fun deepCategoryTree(): List<UnwantedKeywordCategory> = listOf(
        UnwantedKeywordCategory(
            id = "violence-id",
            name = "Violence",
            kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
            children = listOf(
                UnwantedKeywordCategory(
                    id = "gore-id",
                    name = "Gore",
                    kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                    children = listOf(
                        UnwantedKeywordCategory(
                            id = "mid-id",
                            name = "Mid",
                            kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                            children = listOf(
                                UnwantedKeywordCategory(
                                    id = "leaf-id",
                                    name = "Leaf",
                                    kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ),
    )

    private fun actions(
        categories: List<UnwantedKeywordCategory> = listOf(
            UnwantedKeywordCategory(
                id = "violence-id",
                name = "Violence",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
            ),
        ),
        configuredKeywords: Set<String> = emptySet(),
        isCategoryNameAvailable: (
            String,
            UnwantedKeywordCategoryKind,
            String?,
        ) -> Boolean = { _, _, _ -> true },
        onAddKeyword: (String, String) -> Boolean = { _, _ -> true },
        onCreateCategory: (
            String,
            UnwantedKeywordCategoryKind,
            String?,
        ) -> String? = { _, _, _ -> "created-id" },
    ): UnwantedKeywordSheetActions = UnwantedKeywordSheetActions(
        categories = categories,
        configuredKeywords = configuredKeywords,
        isCategoryNameAvailable = isCategoryNameAvailable,
        onAddKeyword = onAddKeyword,
        onCreateCategory = onCreateCategory,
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
