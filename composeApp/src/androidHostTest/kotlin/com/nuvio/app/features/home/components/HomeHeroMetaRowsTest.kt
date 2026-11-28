package com.nuvio.app.features.home.components

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.nuvio.app.features.details.MetaExternalRating
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsStorage
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import com.nuvio.app.features.details.ParentsGuideIndicatorStorage
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_IMDB
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TMDB
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TOMATOES
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TRAKT
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp")
class HomeHeroMetaRowsTest {
    @get:Rule
    val compose = createComposeRule()

    @BeforeTest
    fun resetGuideIndicatorState() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        ParentsGuideIndicatorStorage.initialize(context)
        ParentsGuideIndicatorRepository.onProfileChanged()
        ParentsGuideIndicatorRepository.setArtworkBadge(true)
        context.getSharedPreferences("nuvio_meta_screen_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        MetaScreenSettingsStorage.initialize(context)
        MetaScreenSettingsRepository.clearLocalState()
    }

    private val movie = MetaPreview(
        id = "tt1",
        type = "movie",
        name = "Movie title",
        releaseInfo = "2026",
        imdbRating = "7.8",
        genres = listOf("Action"),
        runtime = "109 min",
    )

    @Test
    fun movieWithoutBadgesKeepsImdbOnTheFirstRow() {
        show(movie)

        compose.onNodeWithText("1h 49m").assertIsDisplayed()
        compose.onNodeWithText("2026").assertIsDisplayed()
        assertSameRow(compose.onNodeWithText("Movie"), compose.onNodeWithText("7.8"))
    }

    @Test
    fun badgesMoveImdbToTheSecondRowWithLanguage() {
        show(
            movie.copy(
                type = "series",
                ageRating = "TV-MA",
                status = "Ended",
                language = "en",
            ),
        )

        compose.onNodeWithText("TV-MA").assertIsDisplayed()
        compose.onNodeWithText("ENDED").assertIsDisplayed()
        compose.onNodeWithText("EN").assertIsDisplayed()
        assertSameRow(compose.onNodeWithText("TV-MA"), compose.onNodeWithText("7.8"))
        assertBelow(compose.onNodeWithText("7.8"), compose.onNodeWithText("Series"))
    }

    @Test
    fun overallRatingsSettingHidesImdb() {
        show(movie, showImdbRating = false)

        compose.onNodeWithText("Movie").assertIsDisplayed()
        compose.onNodeWithText("7.8").assertDoesNotExist()
    }

    @Test
    fun mdbListRatingsReplaceImdbAndShowAtMostThree() {
        val showRatings = mutableStateOf(true)
        val item = movie.copy(
            externalRatings = listOf(
                MetaExternalRating(PROVIDER_IMDB, 8.1),
                MetaExternalRating(PROVIDER_TMDB, 65.0),
                MetaExternalRating(PROVIDER_TRAKT, 70.0),
                MetaExternalRating(PROVIDER_TOMATOES, 90.0),
            ),
        )
        compose.setContent {
            MaterialTheme {
                HomeHeroMetaRows(
                    item = item,
                    isTablet = false,
                    showImdbRating = true,
                    showMdbListRatings = showRatings.value,
                )
            }
        }

        compose.onNodeWithText("7.8").assertDoesNotExist()
        compose.onNodeWithText("8.1").assertIsDisplayed()
        compose.onNodeWithText("65").assertIsDisplayed()
        compose.onNodeWithText("70").assertIsDisplayed()
        compose.onNodeWithText("90%").assertDoesNotExist()

        compose.runOnIdle { showRatings.value = false }
        compose.onNodeWithText("65").assertDoesNotExist()
        compose.onNodeWithText("7.8").assertIsDisplayed()
    }

    @Test
    fun guideIndicatorShowsLeftOfTheImdbRating() {
        ParentsGuideIndicatorRepository.setIndicator("tt1", ParentsGuideCompatibility.IDENTIFIED)

        show(movie)

        val indicator = compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
        indicator.assertIsDisplayed()
        val rating = compose.onNodeWithText("7.8")
        rating.assertIsDisplayed()
        assertTrue(
            indicator.fetchSemanticsNode().boundsInRoot.left <
                rating.fetchSemanticsNode().boundsInRoot.left,
        )
        assertSameRow(indicator, rating)
    }

    @Test
    fun guideIndicatorShowsLeftOfTheMdbListRatings() {
        ParentsGuideIndicatorRepository.setIndicator("tt1", ParentsGuideCompatibility.POSSIBLE)

        show(
            movie.copy(
                externalRatings = listOf(MetaExternalRating(PROVIDER_IMDB, 8.1)),
            ),
            showMdbListRatings = true,
        )

        val indicator = compose.onNodeWithContentDescription("Possible Alert", useUnmergedTree = true)
        indicator.assertIsDisplayed()
        val rating = compose.onNodeWithText("8.1")
        rating.assertIsDisplayed()
        assertTrue(
            indicator.fetchSemanticsNode().boundsInRoot.left <
                rating.fetchSemanticsNode().boundsInRoot.left,
        )
    }

    @Test
    fun guideIndicatorIsHiddenWhenTheArtworkBadgeToggleIsOff() {
        ParentsGuideIndicatorRepository.setIndicator("tt1", ParentsGuideCompatibility.IDENTIFIED)
        ParentsGuideIndicatorRepository.setArtworkBadge(false)

        show(movie)

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun guideIndicatorIsHiddenWhenTheParentsGuideIsDisabled() {
        ParentsGuideIndicatorRepository.setIndicator("tt1", ParentsGuideCompatibility.IDENTIFIED)
        MetaScreenSettingsRepository.setShowParentsGuide(false)

        show(movie)

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun titlesWithoutAnIndicatorShowNoGuideIcon() {
        show(movie)

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun guideIndicatorUsesTheExplicitImdbIdWhenTheContentIdIsNotImdb() {
        ParentsGuideIndicatorRepository.setIndicator("tt9999999", ParentsGuideCompatibility.IDENTIFIED)

        show(movie.copy(id = "tmdb:603", imdbId = "tt9999999"))

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun nonImdbContentIdWithoutExplicitImdbIdShowsNoGuideIcon() {
        ParentsGuideIndicatorRepository.setIndicator("tt9999999", ParentsGuideCompatibility.IDENTIFIED)

        show(movie.copy(id = "tmdb:603", imdbId = null))

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun guideIndicatorKeepsTheSameSpacingAsTheRatings() {
        ParentsGuideIndicatorRepository.setIndicator("tt1", ParentsGuideCompatibility.IDENTIFIED)

        show(
            movie.copy(
                externalRatings = listOf(
                    MetaExternalRating(PROVIDER_IMDB, 8.1),
                    MetaExternalRating(PROVIDER_TMDB, 65.0),
                ),
            ),
            showMdbListRatings = true,
        )

        val indicator = boundsOf(compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true))
        val imdb = boundsOf(compose.onNode(imdbSourceLabel(), useUnmergedTree = true))
        val imdbValue = boundsOf(compose.onNodeWithText("8.1", useUnmergedTree = true))
        val tmdb = boundsOf(compose.onNodeWithContentDescription("TMDB", useUnmergedTree = true))

        val guideGap = imdb.left - indicator.right
        val ratingsGap = tmdb.left - imdbValue.right
        assertTrue(
            abs(guideGap - ratingsGap) <= 3f,
            "guide gap=$guideGap should match the ratings gap=$ratingsGap",
        )
    }

    @Test
    fun guideIconShowsNextToTheIndicatorAndFollowsItsToggle() {
        ParentsGuideIndicatorRepository.setIndicator("tt1", ParentsGuideCompatibility.IDENTIFIED)

        show(movie.copy(ageRating = "12"))
        val withIcon = badgeToIndicatorDistance()

        compose.runOnIdle { ParentsGuideIndicatorRepository.setArtworkGuideIcon(false) }
        compose.waitForIdle()
        val withoutIcon = badgeToIndicatorDistance()

        compose.runOnIdle { ParentsGuideIndicatorRepository.setArtworkGuideIcon(true) }
        compose.waitForIdle()
        val enabledAgain = badgeToIndicatorDistance()

        val iconAndGap = 19f * density()
        assertTrue(
            withIcon - withoutIcon >= iconAndGap * 0.8f,
            "guide icon missing: with=$withIcon without=$withoutIcon",
        )
        assertTrue(
            abs(enabledAgain - withIcon) < 2f,
            "toggling the guide icon back on did not restore it: $enabledAgain vs $withIcon",
        )
    }

    /** IMDb renders as a logo image or as a plain label depending on the build's feature policy. */
    private fun imdbSourceLabel() = hasText("IMDb") or hasContentDescription("IMDb")

    private fun badgeToIndicatorDistance(): Float {
        val indicator = boundsOf(compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true))
        val badge = boundsOf(compose.onNodeWithText("12", useUnmergedTree = true))
        return indicator.left - badge.right
    }

    private fun boundsOf(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().boundsInRoot

    private fun density(): Float =
        RuntimeEnvironment.getApplication().resources.displayMetrics.density

    private fun show(
        item: MetaPreview,
        showImdbRating: Boolean = true,
        showMdbListRatings: Boolean = false,
    ) {
        compose.setContent {
            MaterialTheme {
                HomeHeroMetaRows(
                    item = item,
                    isTablet = false,
                    showImdbRating = showImdbRating,
                    showMdbListRatings = showMdbListRatings,
                )
            }
        }
    }

    private fun assertSameRow(first: SemanticsNodeInteraction, second: SemanticsNodeInteraction) {
        assertTrue(abs(first.centerY() - second.centerY()) < 2f)
    }

    private fun assertBelow(lower: SemanticsNodeInteraction, upper: SemanticsNodeInteraction) {
        assertTrue(lower.centerY() > upper.centerY() + 2f)
    }

    private fun SemanticsNodeInteraction.centerY(): Float =
        fetchSemanticsNode().boundsInRoot.center.y
}
