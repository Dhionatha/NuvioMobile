package com.nuvio.app.features.settings

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.PosterCardStyleUiState
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.ParentsGuideIndicatorRepository
import com.nuvio.app.features.details.ParentsGuideIndicatorScope
import com.nuvio.app.features.details.ParentsGuideIndicatorStorage
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsStorage
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.profiles.ProfileScopeRow
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
class SettingsPagesTest {
    @get:Rule
    val compose = createComposeRule()

    @BeforeTest
    fun initialize() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("nuvio_player_settings", Context.MODE_PRIVATE).edit().clear().commit()
        PlayerSettingsStorage.initialize(context)
        PlayerSettingsRepository.clearLocalState()
        ThemeSettingsStorage.initialize(context)
        ThemeSettingsRepository.clearLocalState()
        ThemeSettingsRepository.ensureLoaded()
        context.getSharedPreferences("nuvio_parents_guide_indicators", Context.MODE_PRIVATE).edit().clear().commit()
        ParentsGuideIndicatorStorage.initialize(context)
        ParentsGuideIndicatorRepository.onProfileChanged()
    }

    @AfterTest
    fun clearState() {
        PlayerSettingsRepository.clearLocalState()
        ThemeSettingsRepository.clearLocalState()
        ParentsGuideIndicatorRepository.onProfileChanged()
    }

    @Test
    fun phoneRootRoutesLayoutAndPlayback() {
        var opened: SettingsPage? = null
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    settingsRootContent(isTablet = false, onPageClick = { opened = it })
                }
            }
        }
        compose.onNodeWithText("Layout").performScrollTo().performClick()
        assertEquals(SettingsPage.Layout, opened)
        compose.onNodeWithText("Playback").performScrollTo().performClick()
        assertEquals(SettingsPage.Playback, opened)
        compose.onNodeWithText("Tracking").performScrollTo().performClick()
        assertEquals(SettingsPage.TraktAuthentication, opened)
    }

    @Test
    fun tabletServicesGroupContainsIntegrationsAndTracking() {
        var opened: SettingsPage? = null
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    settingsRootContent(
                        isTablet = true,
                        category = SettingsCategory.Services,
                        onPageClick = { opened = it },
                    )
                }
            }
        }
        compose.onNodeWithText("Integrations").assertIsDisplayed()
        compose.onNodeWithText("Tracking").performClick()
        assertEquals(SettingsPage.TraktAuthentication, opened)
        compose.onNodeWithText("Appearance").assertDoesNotExist()
        compose.onNodeWithText("Playback").assertDoesNotExist()
    }

    @Test
    fun layoutKeepsItsChildPagesAndMobileNavigationControls() {
        var opened = ""
        lateinit var listState: LazyListState
        compose.setContent {
            val state = rememberLazyListState()
            listState = state
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize(), state = state) {
                    layoutSettingsContent(
                        isTablet = false,
                        liquidGlassNativeTabBarSupported = false,
                        onHomescreenClick = { opened = "home" },
                        onMetaScreenClick = { opened = "details" },
                        onStreamsClick = { opened = "streams" },
                        onContinueWatchingClick = { opened = "continue" },
                        onPosterCustomizationClick = { opened = "posters" },
                        onDiscoverClick = { opened = "discover" },
                        onLibraryClick = { opened = "library" },
                    )
                }
            }
        }
        mapOf(
            "Home Layout" to "home",
            "Continue Watching" to "continue",
            "Poster Card Style" to "posters",
            "Streams" to "streams",
            "Detail Page" to "details",
            "Discover" to "discover",
            "Library" to "library",
        ).forEach { (label, destination) ->
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
            assertEquals(destination, opened)
        }
        // The new Library section pushes Navigation Bar past performScrollTo's reach in this
        // viewport; scroll deterministically to its item (index 5 in layoutSettingsContent).
        compose.runOnIdle { listState.requestScrollToItem(5) }
        compose.waitForIdle()
        compose.onNode(hasText("Navigation Bar") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Classic").performScrollTo().performClick()
        assertEquals(NavBarStyle.CLASSIC, ThemeSettingsRepository.navBarStyle.value)
        compose.runOnIdle { ThemeSettingsRepository.onProfileChanged() }
        assertEquals(NavBarStyle.CLASSIC, ThemeSettingsRepository.navBarStyle.value)
    }

    @Test
    fun playbackNavigationKeepsMobileControlsAndSavesTheirChanges() {
        val page = mutableStateOf(SettingsPage.Playback)
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    if (page.value != SettingsPage.Playback) {
                        item {
                            Button(onClick = { page.value = page.value.previousPage()!! }) { Text("Back") }
                        }
                    }
                    playbackSettingsContent(false, page.value) { page.value = it }
                }
            }
        }
        compose.onNodeWithText("Player interface").performScrollTo().performClick()
        assertFalse(PlayerSettingsRepository.uiState.value.rememberBrightness)
        compose.onNodeWithText("Remember Brightness").performScrollTo().performClick()
        assertTrue(PlayerSettingsRepository.uiState.value.rememberBrightness)
        assertEquals(true, PlayerSettingsStorage.loadRememberBrightness())
        assertTrue(PlayerSettingsRepository.uiState.value.touchGesturesEnabled)
        compose.onNodeWithText("Touch Gestures").performScrollTo().performClick()
        assertFalse(PlayerSettingsRepository.uiState.value.touchGesturesEnabled)
        assertEquals(false, PlayerSettingsStorage.loadTouchGesturesEnabled())
        compose.onNodeWithText("Back").performScrollTo().performClick()
        compose.onNodeWithText("Audio").performScrollTo().performClick()
        compose.onNodeWithText("Preferred Audio Language").performClick()
        compose.onNodeWithText("Original language").performClick()
        assertEquals("original", PlayerSettingsRepository.uiState.value.preferredAudioLanguage)
        compose.runOnIdle { PlayerSettingsRepository.onProfileChanged() }
        assertFalse(PlayerSettingsRepository.uiState.value.touchGesturesEnabled)
        assertTrue(PlayerSettingsRepository.uiState.value.rememberBrightness)
        assertEquals("original", PlayerSettingsRepository.uiState.value.preferredAudioLanguage)
        compose.onNodeWithText("Back").performScrollTo().performClick()
        compose.onNodeWithText("Player").performScrollTo().performClick()
        compose.onNodeWithText("Auto-switch engine on playback error").performScrollTo().performClick()
        assertFalse(PlayerSettingsRepository.uiState.value.autoSwitchPlaybackEngineOnError)
        assertEquals(false, PlayerSettingsStorage.loadAutoSwitchPlaybackEngineOnError())
        compose.runOnIdle { PlayerSettingsRepository.onProfileChanged() }
        assertFalse(PlayerSettingsRepository.uiState.value.autoSwitchPlaybackEngineOnError)
        compose.onNodeWithText("Playback Engine").performClick()
        compose.onNodeWithText("libmpv").performClick()
        assertEquals(AndroidPlaybackEngine.Libmpv, PlayerSettingsRepository.uiState.value.androidPlaybackEngine)
        compose.onNodeWithText("Back").performScrollTo().performClick()
        compose.onNodeWithText("Buffer and cache").assertDoesNotExist()
    }

    @Test
    fun subtitleRenderModePersistsAndRespectsTunneledPlayback() {
        PlayerSettingsRepository.setUseLibass(true)
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    playbackSettingsContent(false, SettingsPage.PlaybackSubtitles) {}
                }
            }
        }
        compose.onNodeWithText("ASS Render Mode").performScrollTo().performClick()
        compose.onNodeWithText("Video Effect").performClick()
        assertEquals("VIDEO_EFFECT", PlayerSettingsRepository.uiState.value.libassRenderMode)
        assertEquals("VIDEO_EFFECT", PlayerSettingsStorage.loadLibassRenderMode())
        compose.runOnIdle { PlayerSettingsRepository.onProfileChanged() }
        compose.onNodeWithText("Video Effect").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { PlayerSettingsRepository.setTunnelingEnabled(true) }
        compose.onNodeWithText("ASS Render Mode").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun externalPlayersStillDisableMobileGestures() {
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    item { PlaybackInterfaceSettings(false, PlayerSettingsUiState(externalPlayerEnabled = true)) }
                }
            }
        }
        compose.onNodeWithText("Touch Gestures").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Remember Brightness").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Hold To Speed").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun searchOpensTheMovedControlsAndFiltersUnsupportedBufferOptions() {
        var entries = emptyList<SettingsSearchEntry>()
        compose.setContent {
            NuvioTheme {
                entries = settingsSearchEntries(
                    isTablet = false,
                    pluginsEnabled = true,
                    supportersContributorsPageEnabled = true,
                    accountDeletionEnabled = true,
                    personalMediaAddonCopyEnabled = true,
                    liquidGlassNativeTabBarSupported = true,
                    switchProfileAvailable = true,
                    checkForUpdatesAvailable = true,
                )
            }
        }
        compose.runOnIdle {
            assertEquals(entries.size, entries.map { it.key }.distinct().size)
            mapOf(
                "playback-touch-gestures" to SettingsPage.PlaybackInterface,
                "playback-remember-brightness" to SettingsPage.PlaybackInterface,
                "playback-preferred-audio" to SettingsPage.PlaybackAudio,
                "playback-preferred-subtitles" to SettingsPage.PlaybackSubtitles,
                "playback-auto-switch-engine" to SettingsPage.PlaybackPlayer,
                "playback-libass-render-mode" to SettingsPage.PlaybackSubtitles,
                "playback-custom-buffers" to SettingsPage.PlaybackBuffer,
                "liquid-glass" to SettingsPage.Layout,
                "navigation-bar" to SettingsPage.Layout,
                "app-icon" to SettingsPage.Appearance,
                "meta-parents-guide-artwork" to SettingsPage.PosterCustomization,
                "meta-parents-guide-artwork-icon" to SettingsPage.PosterCustomization,
                "catalogs" to SettingsPage.Catalogs,
                "catalogs-follow-addons-order" to SettingsPage.Catalogs,
            ).forEach { (key, page) ->
                assertEquals(SettingsSearchTarget.Page(page), entries.single { it.key == key }.target)
            }
            assertEquals("Services", entries.single { it.key == "tracking" }.category)
            assertTrue(entries.none { it.key == "meta-parents-guide-scope" })
            assertEquals(SettingsSearchTarget.Collections, entries.single { it.key == "collections" }.target)
            assertEquals("Content & Discovery", entries.single { it.key == "collections" }.page)
            PlayerSettingsRepository.setAndroidPlaybackEngine(AndroidPlaybackEngine.Libmpv)
        }
        compose.runOnIdle {
            assertTrue(entries.none { it.target == SettingsSearchTarget.Page(SettingsPage.PlaybackBuffer) })
            assertTrue(entries.any { it.target == SettingsSearchTarget.Page(SettingsPage.PlaybackVideo) })
        }
    }

    @Test
    fun posterCardStylePageHoldsTheArtworkIndicatorToggles() {
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    posterCustomizationSettingsContent(
                        isTablet = false,
                        uiState = PosterCardStyleUiState(),
                    )
                }
            }
        }
        compose.onNodeWithText("Indicator on artwork").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Guide icon on artwork").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun detailPageKeepsOnlyTheDetailScopedGuideOptions() {
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    metaScreenSettingsContent(isTablet = false, uiState = MetaScreenSettingsUiState())
                }
            }
        }
        compose.onNodeWithText("IMDb Parents Guide").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Indicator placement").assertIsDisplayed()
        compose.onNodeWithText("Content indicator").assertDoesNotExist()
        compose.onNodeWithText("Indicator on artwork").assertDoesNotExist()
        compose.onNodeWithText("Guide icon on artwork").assertDoesNotExist()
    }

    @Test
    fun profileEditShowsTheIndicatorScopeBelowPrimaryAddons() {
        compose.setContent {
            NuvioTheme {
                LazyColumn(Modifier.fillMaxSize()) {
                    item { ProfileScopeRow() }
                }
            }
        }
        compose.onNodeWithText("Content indicator").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(
            "Choose where your Parents Guide content indicators are saved. Switching keeps both sets of choices.",
        ).assertIsDisplayed()
        assertEquals(ParentsGuideIndicatorScope.PROFILE, ParentsGuideIndicatorRepository.uiState.value.scope)
        compose.onNode(hasText("All profiles") and hasClickAction()).performClick()
        assertEquals(ParentsGuideIndicatorScope.GLOBAL, ParentsGuideIndicatorRepository.uiState.value.scope)
        compose.onNode(hasText("Per profile") and hasClickAction()).performClick()
        assertEquals(ParentsGuideIndicatorScope.PROFILE, ParentsGuideIndicatorRepository.uiState.value.scope)
    }
}
