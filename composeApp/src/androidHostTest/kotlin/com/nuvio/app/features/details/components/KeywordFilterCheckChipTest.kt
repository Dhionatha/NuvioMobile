package com.nuvio.app.features.details.components

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsStorage
import com.nuvio.app.features.details.UnwantedKeywordsScope
import com.nuvio.app.features.details.UnwantedKeywordsStorage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h900dp")
class KeywordFilterCheckChipTest {
    @get:Rule
    val compose = createComposeRule()

    @BeforeTest
    fun initialize() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_meta_screen_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        context.getSharedPreferences("nuvio_unwanted_keywords", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        MetaScreenSettingsStorage.initialize(context)
        UnwantedKeywordsStorage.initialize(context)
        MetaScreenSettingsRepository.clearLocalState()
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.addUnwantedKeyword("Graphic Violence")
        MetaScreenSettingsRepository.addUnwantedKeyword("Nudity")
    }

    @AfterTest
    fun clearState() {
        MetaScreenSettingsRepository.clearLocalState()
    }

    @Test
    fun longPressingTheChipShowsTheActiveKeywordsAndScope() {
        showChip()

        compose.onNodeWithContentDescription("Check keywords")
            .performTouchInput { longClick() }

        compose.onNodeWithText("Your keywords").assertIsDisplayed()
        compose.onNodeWithText("Saved in: Per profile").assertIsDisplayed()
        compose.onNodeWithText("Graphic Violence").assertIsDisplayed()
        compose.onNodeWithText("Nudity").assertIsDisplayed()
    }

    @Test
    fun longPressingWithAnEmptyListShowsTheEmptyState() {
        MetaScreenSettingsRepository.clearUnwantedKeywords()
        showChip()

        compose.onNodeWithContentDescription("Check keywords")
            .performTouchInput { longClick() }

        compose.onNodeWithText("Your keywords").assertIsDisplayed()
        compose.onNodeWithText("No keywords yet. Add one below.").assertIsDisplayed()
    }

    @Test
    fun theScopeLabelReflectsTheGlobalChoice() {
        MetaScreenSettingsRepository.setUnwantedKeywordsScope(UnwantedKeywordsScope.GLOBAL)
        showChip()

        compose.onNodeWithContentDescription("Check keywords")
            .performTouchInput { longClick() }

        compose.onNodeWithText("Saved in: All profiles").assertIsDisplayed()
    }

    private fun showChip() {
        compose.setContent {
            NuvioTheme {
                KeywordFilterCheckChip(inProgress = false, onClick = {})
            }
        }
    }
}
