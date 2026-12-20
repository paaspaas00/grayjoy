package com.futo.platformplayer.compose.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.onboarding.GuidedSetupDialog
import com.futo.platformplayer.compose.ui.screens.OpeningStatus
import com.futo.platformplayer.compose.ui.screens.rememberOpeningVisibility
import com.futo.platformplayer.compose.ui.screens.timelineAvailable
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class DecemberUiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private fun capture(name: String) {
        rule.waitForIdle()
        val i = InstrumentationRegistry.getInstrumentation()
        // Compose is idle before SurfaceView and the platform IME have necessarily presented.
        android.os.SystemClock.sleep(350)
        val bitmap = i.uiAutomation.takeScreenshot()
        File(i.targetContext.getExternalFilesDir(null), "dec-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    @Test fun gesturesOnlyHasTwoPages() {
        var done = false
        var brightness by mutableStateOf(false)
        rule.setContent { GrayjayTheme(dynamicColor = false, darkTheme = false) {
            CompositionLocalProvider(LocalInteractionControls provides InteractionControls(
                brightnessGesture = brightness, setBrightnessGesture = { brightness = it })) {
                GuidedSetupDialog(GrayjayUiState(), GrayjayAppActions(), 0, {}, { done = true }, {}, gesturesOnly = true)
            }
        } }
        rule.onNodeWithTag("pinch-demo").assertIsDisplayed()
        capture("pinch")
        rule.onNodeWithTag("setup-next").performClick()
        rule.onNodeWithTag("levels-demo").assertIsDisplayed()
        rule.onNodeWithText(rule.activity.getString(R.string.fullscreen_brightness_gesture)).performScrollTo().performClick()
        rule.runOnIdle { assertTrue(brightness) }
        capture("levels")
        rule.onNodeWithTag("setup-next").performClick()
        rule.runOnIdle { assertTrue(done) }
    }
    @Test fun sectionsKeepChoicesOffTheIndexAndRestoreNavigation() {
        lateinit var player: ExoPlayer
        rule.runOnUiThread { player = ExoPlayer.Builder(rule.activity).build() }
        var state by mutableStateOf(GrayjayUiState())
        val actions = GrayjayAppActions().apply {
            onDefaultPlaybackSpeedChange = { state = state.copy(defaultPlaybackSpeed = it) }
        }
        try {
            rule.setContent { GrayjayTheme(dynamicColor = false, darkTheme = false) { GrayjayApp(state, player, actions) } }
            rule.onNodeWithTag("nav-settings").performClick()
            rule.onNodeWithTag("settings-search").assertIsDisplayed()
            rule.onNodeWithTag("app-language").assertDoesNotExist()
            rule.onNodeWithTag("toggle-dynamic-colors").assertDoesNotExist()
            rule.onNodeWithTag("default-playback-speed").assertDoesNotExist()
            rule.onNodeWithTag("settings-page-playback").performClick()
            rule.onNodeWithTag("default-playback-speed").assertIsDisplayed()
            capture("playback")
            rule.onNodeWithTag("default-playback-speed").performClick()
            rule.onNodeWithTag("settings-options").assertIsDisplayed()
            capture("choices")
            rule.onNodeWithText("1.5x").performClick()
            rule.runOnIdle { assertEquals(1.5f, state.defaultPlaybackSpeed, .001f) }
            rule.onNodeWithTag("default-playback-speed").assertIsDisplayed()
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.onNodeWithTag("settings-page-playback").assertIsDisplayed()
            listOf("appearance", "home", "gestures", "quality", "audio", "connections", "privacy", "data").forEach { section ->
                val key = "settings-page-$section"
                rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag(key))
                val before = rule.onNodeWithTag(key).fetchSemanticsNode().boundsInRoot.top
                rule.onNodeWithTag(key).performClick()
                rule.onNodeWithTag("settings-intro-$section").assertIsDisplayed()
                capture("detail-$section")
                rule.onNodeWithTag("settings-back").performClick()
                rule.onNodeWithTag(key).assertIsDisplayed()
                assertEquals(before, rule.onNodeWithTag(key).fetchSemanticsNode().boundsInRoot.top, 2f)
            }
        } finally { rule.runOnUiThread { player.release() } }
    }

    @Test fun chromeStyleSearchAndTabs() {
        lateinit var player: ExoPlayer
        rule.runOnUiThread { player = ExoPlayer.Builder(rule.activity).build() }
        try {
            rule.setContent { GrayjayTheme(dynamicColor = false, darkTheme = false) { GrayjayApp(GrayjayUiState(), player, GrayjayAppActions()) } }
            capture("home")
            rule.onNodeWithTag("nav-settings").performClick()
            rule.onNodeWithTag("settings-search").assertIsDisplayed()
            capture("prefs")
            rule.onNodeWithTag("settings-search").performClick()
            rule.onNodeWithText(rule.activity.getString(R.string.preferences_find)).assertIsDisplayed()
            capture("empty")
            rule.onNodeWithTag("settings-search").performTextInput("audio")
            capture("results")
            rule.onNodeWithTag("settings-search-back").performClick()
            rule.onNodeWithTag("settings-list").assertIsDisplayed()
        } finally { rule.runOnUiThread { player.release() } }
    }
    @Test fun openingReplacesSeekAndRequestsMissingChannelArtwork() {
        lateinit var player: ExoPlayer
        rule.runOnUiThread { player = ExoPlayer.Builder(rule.activity).build() }
        val video = VideoUiModel("sample", "A test video", "Example channel", "", "2:50",
            authorUrl = "https://www.youtube.com/@example")
        var state by mutableStateOf(GrayjayUiState(videos = listOf(video),
            nowPlaying = NowPlayingUiState(video = video, isLoadingPlayback = true),
            playback = PlaybackUiState(currentVideoId = video.id),
            externalNavigation = ExternalNavigationUiModel(1, ExternalNavigationKind.Video, video.id)))
        var requested = false
        val actions = GrayjayAppActions().apply {
            onHydrateChannelArtwork = { id, _ -> if (id == video.id) requested = true }
            onExternalNavigationHandled = { state = state.copy(externalNavigation = null) }
        }
        try {
            rule.setContent { GrayjayTheme { GrayjayApp(state, player, actions) } }
            rule.onNodeWithTag("opening-status").assertIsDisplayed()
            rule.onNodeWithTag("player-seek-touch-area").assertDoesNotExist()
            capture("opening")
            rule.runOnIdle { state = state.copy(nowPlaying = state.nowPlaying.copy(isLoadingPlayback = false),
                playback = state.playback.copy(isBuffering = true)) }
            rule.onNodeWithTag("opening-status").assertDoesNotExist()
            rule.onNodeWithTag("player-loading").assertIsDisplayed()
            rule.onNodeWithTag("video-detail-list").performScrollToNode(hasTestTag("now-playing-creator"))
            rule.runOnIdle { assertTrue(requested) }
        } finally { rule.runOnUiThread { player.release() } }
    }

    @Test fun recentPlaylistsMoveToTheTopWithoutDuplicates() {
        val lists = listOf("Monthly mix", "Road trip", "Concerts").mapIndexed { i, name ->
            PlaylistUiModel("list-$i", name, "", emptyList())
        }
        var filter by mutableStateOf(com.futo.platformplayer.compose.ui.screens.LibraryFilter.History)
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            com.futo.platformplayer.compose.ui.screens.LibraryScreen(emptyList(), lists,
                onVideoClick = {}, onVideoLongClick = {}, onPlaylistClick = {}, onAddSelectionToPlaylist = {},
                onQueueSelection = {}, onRemoveSelectionFromHistory = {}, selectedFilter = filter,
                onSelectedFilterChange = { filter = it }, recentPlaylists = listOf(lists[2], lists[1], lists[2]))
        } }
        rule.onNodeWithTag("library-filter-playlists").performClick()
        rule.waitForIdle()
        val positions = (0..2).map { rule.onNodeWithTag("playlist-list-$it").fetchSemanticsNode().boundsInRoot.top }
        assertTrue(positions[2] < positions[1] && positions[1] < positions[0])
        capture("recent")
    }

    @Test fun openingChangesMessageThenDisappears() {
        var opening by mutableStateOf(true)
        rule.mainClock.autoAdvance = false
        lateinit var visibility: androidx.compose.animation.core.MutableTransitionState<Boolean>
        rule.setContent { GrayjayTheme {
            visibility = rememberOpeningVisibility("v", opening)
            OpeningStatus(visibility)
        } }
        rule.mainClock.advanceTimeBy(240)
        rule.runOnIdle { assertFalse(visibility.isIdle); assertFalse(visibility.timelineAvailable) }
        rule.mainClock.advanceTimeBy(1600)
        val lines = rule.activity.resources.getStringArray(R.array.opening_messages)
        val first = lines.single { rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        rule.mainClock.advanceTimeBy(520)
        rule.onNodeWithText(first).assertDoesNotExist()
        rule.onNodeWithTag("opening-status").assertIsDisplayed()
        val second = lines.single { rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText(second).assertIsDisplayed()
        rule.mainClock.advanceTimeBy(550)
        rule.onNodeWithText(second).assertDoesNotExist()
        opening = false
        rule.mainClock.advanceTimeBy(230)
        rule.onNodeWithTag("opening-status").assertExists()
        rule.runOnIdle { assertFalse(visibility.timelineAvailable) }
        rule.mainClock.advanceTimeBy(230)
        rule.onNodeWithTag("opening-status").assertDoesNotExist()
        rule.runOnIdle { assertTrue(visibility.timelineAvailable) }
    }
}
