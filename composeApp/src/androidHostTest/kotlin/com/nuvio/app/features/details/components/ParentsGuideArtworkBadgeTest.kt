package com.nuvio.app.features.details.components

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import com.nuvio.app.core.ui.NuvioPosterCard
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsStorage
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import com.nuvio.app.features.details.ParentsGuideIndicatorStorage
import com.nuvio.app.features.details.TitleImdbAliases
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.components.HomePosterCard
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w720dp-h1280dp")
class ParentsGuideArtworkBadgeTest {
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
        TitleImdbAliases.reload()
        context.getSharedPreferences("nuvio_meta_screen_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        MetaScreenSettingsStorage.initialize(context)
        MetaScreenSettingsRepository.clearLocalState()
    }

    @Test
    fun coverShowsTheContentIndicatorBadge() {
        compose.setContent {
            NuvioTheme {
                NuvioPosterCard(
                    title = "Movie",
                    imageUrl = null,
                    parentsGuideIndicator = ParentsGuideCompatibility.IDENTIFIED,
                )
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun coverWithoutAnIndicatorShowsNoBadge() {
        compose.setContent {
            NuvioTheme {
                NuvioPosterCard(title = "Movie", imageUrl = null)
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun coverShowsTheBadgeWhenBothTogglesAreEnabled() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)

        compose.setContent {
            NuvioTheme {
                HomePosterCard(
                    item = MetaPreview(id = "tt1234567", type = "movie", name = "Movie"),
                )
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun coverHidesTheBadgeWhenTheArtworkToggleIsOff() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)
        ParentsGuideIndicatorRepository.setArtworkBadge(false)

        compose.setContent {
            NuvioTheme {
                HomePosterCard(
                    item = MetaPreview(id = "tt1234567", type = "movie", name = "Movie"),
                )
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun coverHidesTheBadgeWhenTheParentsGuideIsDisabled() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)
        MetaScreenSettingsRepository.setShowParentsGuide(false)

        compose.setContent {
            NuvioTheme {
                HomePosterCard(
                    item = MetaPreview(id = "tt1234567", type = "movie", name = "Movie"),
                )
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun coverShowsTheBadgeForAContentIdPreviewThroughItsAlias() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)
        TitleImdbAliases.put(contentId = "tmdb:424242", imdbId = "tt1234567")

        compose.setContent {
            NuvioTheme {
                HomePosterCard(
                    item = MetaPreview(id = "tmdb:424242", type = "movie", name = "Movie"),
                )
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun coverWithoutAKnownAliasShowsNoBadge() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)

        compose.setContent {
            NuvioTheme {
                HomePosterCard(
                    item = MetaPreview(id = "tmdb:424242", type = "movie", name = "Movie"),
                )
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun coverShowsTheBadgeWhenTheAliasIsRecordedWhileVisible() {
        ParentsGuideIndicatorRepository.setIndicator("tt1234567", ParentsGuideCompatibility.IDENTIFIED)

        compose.setContent {
            NuvioTheme {
                HomePosterCard(
                    item = MetaPreview(id = "tmdb:424242", type = "movie", name = "Movie"),
                )
            }
        }

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertDoesNotExist()

        // The details screen records the pair while the rail stays composed, so the badge has to
        // react to the alias on its own — no indicator change and no recomposition of the card.
        compose.runOnIdle {
            TitleImdbAliases.put(contentId = "tmdb:424242", imdbId = "tt1234567")
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Inappropriate", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun episodeThumbnailShowsTheContentIndicatorBadge() {
        compose.setContent {
            NuvioTheme {
                DetailSeriesContent(
                    meta = MetaDetails(
                        id = "tt1234567",
                        type = "series",
                        name = "Series",
                        videos = listOf(
                            MetaVideo(
                                id = "tt1234567:1:1",
                                title = "Pilot",
                                season = 1,
                                episode = 1,
                                rating = 8.4,
                            ),
                        ),
                    ),
                    episodeRatings = mapOf(1 to 1 to 8.4),
                    episodeGuideIndicators = mapOf(
                        1 to 1 to ParentsGuideCompatibility.POSSIBLE,
                    ),
                )
            }
        }

        compose.onNodeWithContentDescription("Possible Alert", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun episodeThumbnailWithoutAnIndicatorShowsNoBadge() {
        compose.setContent {
            NuvioTheme {
                DetailSeriesContent(
                    meta = MetaDetails(
                        id = "tt1234567",
                        type = "series",
                        name = "Series",
                        videos = listOf(
                            MetaVideo(
                                id = "tt1234567:1:1",
                                title = "Pilot",
                                season = 1,
                                episode = 1,
                                rating = 8.4,
                            ),
                        ),
                    ),
                    episodeRatings = mapOf(1 to 1 to 8.4),
                )
            }
        }

        compose.onNodeWithContentDescription("Possible Alert", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun coverBadgeSitsJustInsideTheArtworkCorner() {
        // The url never resolves to an image; the AsyncImage node is what tells us where the
        // artwork itself ends, which is the corner the badge has to stay clear of.
        compose.setContent {
            NuvioTheme {
                NuvioPosterCard(
                    title = "Movie",
                    imageUrl = "file:///missing-poster.jpg",
                    showTitleBelow = false,
                    parentsGuideIndicator = ParentsGuideCompatibility.IDENTIFIED,
                )
            }
        }

        val artwork = compose.onNodeWithContentDescription("Movie", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val badge = compose.onNodeWithTag(ParentsGuideArtworkBadgeTag, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        // Flush against the corner would put the icons in the clip's arc; a few dp keeps them
        // whole while still reading as corner-anchored. The badge's left edge sits inboard of
        // the artwork's left, its bottom edge above the artwork's bottom.
        assertInsetFrom(
            edge = artwork.left,
            actual = badge.left,
            expectedInset = ParentsGuideArtworkBadgeCornerInset,
            side = "left",
        )
        assertInsetFrom(
            edge = artwork.bottom,
            actual = badge.bottom,
            expectedInset = -ParentsGuideArtworkBadgeCornerInset,
            side = "bottom",
        )
    }

    private fun assertInsetFrom(edge: Dp, actual: Dp, expectedInset: Dp, side: String) {
        assertEquals(
            expectedInset.value,
            (actual - edge).value,
            "the badge should sit ${abs(expectedInset.value)}dp from the $side edge",
        )
    }
}
