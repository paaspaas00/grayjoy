package com.futo.platformplayer.compose.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.BackEventCompat
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.compose.recognition.*
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class DecemberMotionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var player: ExoPlayer
    private val video = VideoUiModel("motion-video", "EEVblog 1792 – The making of a game", "Example channel", "3,200 views", "25:07")
    private val profile = "motion-" + java.util.UUID.randomUUID()
    @Before fun init() = rule.runOnUiThread { player = ExoPlayer.Builder(rule.activity).build() }
    @After fun release() {
        rule.runOnUiThread { player.release() }
        rule.activity.deleteSharedPreferences("recognized_songs_$profile")
    }
    private fun capture(name: String) {
        rule.waitForIdle()
        android.os.SystemClock.sleep(320)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val i = InstrumentationRegistry.getInstrumentation()
        val shot = rule.onRoot().captureToImage().asAndroidBitmap()
        File(i.targetContext.getExternalFilesDir(null), "motion-$name.png").outputStream().use {
            shot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
    @Test fun narrowFastPhonesUseCompactCardsWithoutDisablingAnimations() {
        val width = rule.activity.resources.configuration.screenWidthDp
        val videos = List(12) {
            video.copy(id = "clip-$it", title = listOf("A short title", "Building the smallest games console",
                "New hardware for the next generation of personal computers")[it % 3], lastWatchedAt = 1234L - it)
        }
        val fast = com.futo.platformplayer.compose.DevicePerformanceProfile(false, false, true)
        rule.setContent {
            CompositionLocalProvider(com.futo.platformplayer.compose.LocalDevicePerformanceProfile provides fast) {
                GrayjayTheme(dynamicColor = false, darkTheme = false) {
                    val profile = com.futo.platformplayer.compose.rememberDevicePerformanceProfile()
                    assertEquals(width <= 400, profile.compactContent)
                    assertTrue(profile.allowPerItemLayerAnimations)
                    com.futo.platformplayer.compose.ui.screens.LibraryScreen(videos, emptyList(),
                        onVideoClick = {}, onVideoLongClick = {}, onPlaylistClick = {},
                        onAddSelectionToPlaylist = {}, onQueueSelection = {}, onRemoveSelectionFromHistory = {})
                }
            }
        }
        rule.onNodeWithTag("video-card-clip-2").assertIsDisplayed()
        capture("cards-$width")
    }

    @Test fun feedPillTracksTheFingerBeforeRelease() {
        var feed by mutableStateOf(HomeFeedType.Subscriptions)
        val youtube = SourceUiModel("youtube", "YouTube", "", 0L, true)
        rule.setContent { GrayjayTheme(dynamicColor = false, darkTheme = false) {
            com.futo.platformplayer.compose.ui.screens.HomeScreen(
                HomeUiState(selectedFeed = feed), listOf(youtube), onFeedSelected = { feed = it },
                onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        val pager = rule.onNodeWithTag("home-feed-pager")
        val left = rule.onNodeWithTag("home-feed-subscriptions").fetchSemanticsNode().boundsInRoot
        val right = rule.onNodeWithTag("home-feed-shorts").fetchSemanticsNode().boundsInRoot
        val x = ((left.right + right.left)/2).toInt()
        val y = left.center.y.toInt()
        fun pixel() = rule.onRoot().captureToImage().asAndroidBitmap().getPixel(x, y)
        val background = pixel()
        pager.performTouchInput { down(Offset(width*.85f, center.y)); moveTo(Offset(width*.36f, center.y), 320) }
        rule.waitForIdle()
        assertEquals(HomeFeedType.Subscriptions, feed)
        capture("half-tab")
        assertNotEquals("The gap must already be covered by the sliding marker", background, pixel())
        pager.performTouchInput { moveTo(Offset(width*.08f, center.y), 130); up() }
        rule.onNodeWithTag("home-feed-shorts").assertIsSelected()
    }

    @Test fun fastSweepDoesNotCreateIntermediatePagesAndReusesParkedPage() {
        val motion = BarMotion()
        val mounts = mutableListOf<String>()
        val active = mutableStateOf(GrayjayDestination.Home)
        rule.setContent {
            GrayjayTheme(dynamicColor = false) {
                PredictiveBrowseTransition(BrowsePage(BrowseRoute(active.value.name)), null,
                    remember { mutableFloatStateOf(0f) }, false, scrub = motion) { page, _ ->
                    DisposableEffect(page.key) {
                        mounts.add(page.route.destination)
                        onDispose { }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        for (tab in barTabs.drop(1)) {
            rule.runOnUiThread { motion.preview = tab }
            rule.mainClock.advanceTimeBy(80)
        }
        rule.runOnUiThread { assertEquals(listOf("Home"), mounts) }
        rule.mainClock.advanceTimeBy(320)
        val origin = rule.onNodeWithTag("browse-current-page", true).fetchSemanticsNode().boundsInRoot
        val preview = rule.onNodeWithTag("back-preview-page", true).fetchSemanticsNode().boundsInRoot
        assertEquals("A parked tab cannot reveal the previous page at the side", origin, preview)
        rule.runOnUiThread {
            assertEquals(listOf("Home", "Settings"), mounts)
            active.value = GrayjayDestination.Settings
            motion.clear()
        }
        rule.mainClock.advanceTimeBy(500)
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { assertEquals(listOf("Home", "Settings"), mounts) }
    }
    @Test fun fastScrubKeepsTitlesBelowStatusBarInBothDirections() {
        rule.runOnUiThread {
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(rule.activity.window, false)
        }
        rule.setContent { GrayjayTheme(dynamicColor = false) { GrayjayApp(GrayjayUiState(), player, GrayjayAppActions()) } }
        val header = rule.onNodeWithTag("browse-top-bar", true).fetchSemanticsNode().boundsInRoot
        assertTrue("This test needs a visible system bar", header.top > 0f)
        val nav = rule.onNodeWithTag("bottom-navigation-bar")
        rule.mainClock.autoAdvance = false
        nav.performTouchInput { down(Offset(width * .1f, height * .35f)) }
        for (x in listOf(.3f, .5f, .7f, .9f, .7f, .5f)) {
            nav.performTouchInput { moveTo(Offset(width * x, height * .35f), 90) }
            rule.mainClock.advanceTimeBy(96)
            val headers = rule.onAllNodesWithTag("navbar-outline-header", true).fetchSemanticsNodes()
            assertTrue("The lightweight preview must be visible mid-swipe", headers.isNotEmpty())
            for (node in headers) {
                val preview = node.boundsInRoot
                assertEquals(header.top, preview.top, 1f)
                assertEquals(header.bottom, preview.bottom, 1f)
            }
        }
        nav.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(450)
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("nav-search").assertIsSelected()
        rule.onNodeWithTag("navbar-outline-header", true).assertDoesNotExist()
    }

    @Test fun tappingHomeKeepsItsMarkerVisibleUntilTheSpringSettles() {
        rule.setContent {
            GrayjayTheme(dynamicColor = false, darkTheme = true) {
                GrayjayApp(GrayjayUiState(), player, GrayjayAppActions())
            }
        }
        val home = rule.onNodeWithTag("nav-home")
        // Sample inside the pill, clear of the icon and the rounded edges.
        fun homeFill(): Int {
            val bitmap = home.captureToImage().asAndroidBitmap()
            return bitmap.getPixel(bitmap.width / 4, bitmap.height * 35 / 100)
        }
        val selected = homeFill()
        rule.onNodeWithTag("nav-settings").performTouchInput { click() }
        rule.onNodeWithTag("nav-settings").assertIsSelected()
        assertNotEquals("The sample must distinguish a missing pill", selected, homeFill())
        rule.mainClock.autoAdvance = false
        try {
            home.performTouchInput { click() }
            rule.mainClock.advanceTimeBy(256)
            // The first spring overshoot occurs near 300 ms, before the final
            // settled frame. An assertion after waitForIdle alone misses the flash.
            repeat(10) { frame ->
                rule.mainClock.advanceTimeByFrame()
                assertEquals("Home marker disappeared during settling (frame $frame)", selected, homeFill())
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        home.assertIsSelected()
        assertEquals(selected, homeFill())
    }

    @Test fun navbarScrubSelectsOnlyTheReleasedDestinationAndPreservesTap() {
        rule.setContent { GrayjayTheme(dynamicColor = false) { GrayjayApp(GrayjayUiState(), player, GrayjayAppActions()) } }
        val nav = rule.onNodeWithTag("bottom-navigation-bar")
        nav.performTouchInput {
            down(Offset(width*.1f, height*.35f))
            moveTo(Offset(width*.49f,height*.35f), 150)
        }
        capture("drag")
        nav.performTouchInput { moveTo(Offset(width*.91f,height*.35f), 200); up() }
        rule.onNodeWithTag("nav-settings").assertIsSelected()
        rule.onNodeWithTag("settings-search").assertIsDisplayed()
        capture("prefs")
        rule.onNodeWithTag("nav-home").performTouchInput { click() }
        rule.onNodeWithTag("nav-home").assertIsSelected()
    }
    @Test fun miniplayerCanCancelAndDismissWithoutExpanding() {
        var closed = 0
        var state by mutableStateOf(GrayjayUiState(videos = listOf(video),
            playback = PlaybackUiState(currentVideoId = video.id), nowPlaying = NowPlayingUiState(video = video)))
        val actions = GrayjayAppActions().apply {
            onClosePlayback = { closed++; state = state.copy(playback = PlaybackUiState(), nowPlaying = NowPlayingUiState()) }
        }
        rule.setContent { GrayjayTheme(dynamicColor = false, darkTheme = true) { GrayjayApp(state, player, actions) } }
        val mini = rule.onNodeWithTag("mini-player")
        mini.assertIsDisplayed()
        capture("mini")
        mini.performTouchInput { swipe(Offset(center.x, height*.2f), Offset(center.x,height*.49f), 620) }
        mini.assertIsDisplayed()
        rule.onNodeWithTag("now-playing-header").assertDoesNotExist()
        rule.runOnIdle { assertEquals(0, closed) }
        mini.performTouchInput { swipe(Offset(center.x, height*.06f), Offset(center.x,height*.94f), 220) }
        mini.assertDoesNotExist()
        rule.runOnIdle { assertEquals(1, closed) }
    }
    @Test fun cancellingSettingsBackKeepsThePaneAndCommittingReturnsToItsParent() {
        rule.setContent { GrayjayTheme(dynamicColor = false) { GrayjayApp(GrayjayUiState(), player, GrayjayAppActions()) } }
        rule.onNodeWithTag("nav-settings").performClick()
        rule.onNodeWithTag("settings-page-playback").performScrollTo().performClick()
        rule.onNodeWithTag("settings-detail-list").performScrollToNode(hasTestTag("sponsorblock-settings"))
        rule.onNodeWithTag("sponsorblock-settings").performClick()
        rule.onNodeWithTag("sponsorblock-page").assertIsDisplayed()
        val back = rule.activity.onBackPressedDispatcher
        fun drag() {
            rule.runOnUiThread { back.dispatchOnBackStarted(BackEventCompat(0f, 450f, 0f, BackEventCompat.EDGE_LEFT)) }
            rule.mainClock.advanceTimeBy(32)
            rule.runOnUiThread { back.dispatchOnBackProgressed(BackEventCompat(250f, 450f, .52f, BackEventCompat.EDGE_LEFT)) }
            rule.mainClock.advanceTimeBy(64)
        }
        drag()
        rule.onNodeWithTag("settings-detail-list").assertExists()
        rule.runOnUiThread { back.dispatchOnBackCancelled() }
        rule.mainClock.advanceTimeBy(480)
        rule.onNodeWithTag("sponsorblock-page").assertIsDisplayed()
        rule.onNodeWithTag("settings-detail-list").assertDoesNotExist()
        drag()
        rule.runOnUiThread { back.onBackPressed() }
        rule.onNodeWithTag("sponsorblock-settings").assertIsDisplayed()
        rule.onNodeWithTag("sponsorblock-page").assertDoesNotExist()
    }
    @Test fun sponsorBlockUsesARealPage() {
        var state by mutableStateOf(GrayjayUiState())
        val actions = GrayjayAppActions().apply {
            onSponsorBlockEnabledChange = { state = state.copy(sponsorBlockEnabled = it) }
            onSponsorBlockCategoriesChange = { state = state.copy(sponsorBlockCategories = it) }
        }
        rule.setContent { GrayjayTheme(dynamicColor = false) { GrayjayApp(state, player, actions) } }
        rule.onNodeWithTag("nav-settings").performClick()
        rule.onNodeWithTag("settings-page-playback").performScrollTo().performClick()
        rule.onNodeWithTag("settings-detail-list").performScrollToNode(hasTestTag("sponsorblock-settings"))
        rule.onNodeWithTag("sponsorblock-settings").performClick()
        rule.onAllNodes(isDialog()).assertCountEquals(0)
        rule.onNodeWithTag("sponsorblock-page").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(500)
        capture("sponsor")
        rule.onNodeWithTag("sponsorblock-enabled").performClick().assertIsOff().performClick().assertIsOn()
        rule.onNodeWithTag("sponsorblock-page").performScrollToNode(hasTestTag("segment-intro"))
        rule.onNodeWithTag("segment-intro").performClick().assertIsOn()
        rule.onNodeWithTag("settings-back").performClick()
        rule.onNodeWithTag("sponsorblock-settings").assertIsDisplayed()
    }
    @Test fun foundSongsAreLocalDeduplicatedAndReopenable() {
        val store = RecognizedSongs(rule.activity, profile)
        val older = RecognizedSong("First song", "First artist", "")
        val song = RecognizedSong("Second song", "Second artist", "")
        runBlocking { store.update(older); store.update(older) }
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            CompositionLocalProvider(LocalSongRecognizer provides { _, _ -> song }) {
                SongRecognitionPanel(true, {}, profileId = profile)
            }
        } }
        rule.waitUntil(5000) { rule.onAllNodesWithText(song.title).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("recognition-history").performClick()
        rule.waitUntil(5000) { rule.onAllNodesWithText(older.title).fetchSemanticsNodes().isNotEmpty() }
        capture("songs")
        rule.onNodeWithText(older.title).performClick()
        rule.onNodeWithTag("recognition-play").assertIsDisplayed()
        rule.onNodeWithText(older.title).assertIsDisplayed()
        runBlocking {
            assertEquals(listOf(song, older), RecognizedSongs(rule.activity, profile).list())
            assertEquals(listOf(song), store.update(older, remove = true))
            assertTrue(RecognizedSongs(rule.activity, "private").update(song).isEmpty())
        }
    }
    @Test fun selectionClearsWhenContentDisappears() {
        var list by mutableStateOf(listOf(video.copy(lastWatchedAt = 1234)))
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            com.futo.platformplayer.compose.ui.screens.LibraryScreen(list, emptyList(), onVideoClick = {}, onVideoLongClick = {},
                onPlaylistClick = {}, onAddSelectionToPlaylist = {}, onQueueSelection = {}, onRemoveSelectionFromHistory = {})
        } }
        rule.onNodeWithTag("video-card-motion-video").performTouchInput { longClick() }
        rule.onNodeWithTag("history-selection-bar").assertIsDisplayed()
        capture("selection")
        rule.runOnIdle { list = emptyList() }
        rule.onNodeWithTag("history-selection-bar").assertDoesNotExist()
    }
}
