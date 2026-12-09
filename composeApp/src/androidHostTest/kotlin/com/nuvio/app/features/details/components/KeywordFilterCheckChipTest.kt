package com.nuvio.app.features.details.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.nuvio.app.core.ui.NuvioTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h900dp")
class KeywordFilterCheckChipTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun longPressingTheChipShowsTheTitleKeywords() {
        showChip(keywords = listOf("Space Opera", "Time Travel"))

        compose.onNodeWithContentDescription("Check keywords")
            .performTouchInput { longClick() }

        compose.onNodeWithText("Keywords").assertIsDisplayed()
        compose.onNodeWithText("Space Opera").assertIsDisplayed()
        compose.onNodeWithText("Time Travel").assertIsDisplayed()
    }

    @Test
    fun longPressingWithNoKeywordsShowsTheEmptyState() {
        showChip(keywords = emptyList())

        compose.onNodeWithContentDescription("Check keywords")
            .performTouchInput { longClick() }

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

    private fun showChip(
        keywords: List<String>,
        onClick: () -> Unit = {},
    ) {
        compose.setContent {
            NuvioTheme {
                KeywordFilterCheckChip(
                    keywords = keywords,
                    inProgress = false,
                    onClick = onClick,
                )
            }
        }
    }
}
