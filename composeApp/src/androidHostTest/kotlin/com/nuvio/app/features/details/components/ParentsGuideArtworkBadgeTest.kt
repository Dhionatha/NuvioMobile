package com.nuvio.app.features.details.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.nuvio.app.core.ui.NuvioPosterCard
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.details.ParentsGuideCompatibility
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w720dp-h1280dp")
class ParentsGuideArtworkBadgeTest {
    @get:Rule
    val compose = createComposeRule()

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
}
