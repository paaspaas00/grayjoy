package com.futo.platformplayer.compose.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.exoplayer.ExoPlayer
import com.futo.platformplayer.compose.ui.screens.HomeScreen
import com.futo.platformplayer.compose.ui.screens.SubscriptionsScreen
import com.futo.platformplayer.compose.ui.screens.VideoDetailScreen
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Screen fixtures only: no real profiles, subscriptions or playlists are modified. */
class FeedAndCommentsRegressionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var player: ExoPlayer
    private val video = VideoUiModel("fixture-video", "Video", "Creator", "", "1:00")

    @After fun release() { if (::player.isInitialized) rule.runOnUiThread { player.release() } }

    @Test fun spotifyOnlyHomeShowsRecentPlaylistsAndACheckableShuffleButton() {
        val shuffled = mutableStateOf(emptySet<String>())
        val playlists = (1..5).map { PlaylistUiModel("recent-$it", "Playlist $it", "", emptyList(), sourceId = "spotify", videoCount = -1) }
        rule.setContent { GrayjayTheme(dynamicColor = false, musicProfile = true) {
            HomeScreen(home = HomeUiState(), sources = listOf(SourceUiModel("spotify", "Spotify", "", 0L, true)),
                recentPlaylists = playlists, shuffledPlaylistIds = shuffled.value,
                onPlaylistShuffleChange = { id, checked -> shuffled.value = if (checked) shuffled.value + id else shuffled.value - id },
                onFeedSelected = {}, onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        rule.onNodeWithTag("home-recent-playlists").assertIsDisplayed()
        rule.onNodeWithText(rule.activity.getString(com.futo.platformplayer.compose.R.string.latest_from_subscriptions)).assertDoesNotExist()
        rule.onNodeWithTag("shuffle-playlist-recent-1").assertIsOff().performClick().assertIsOn()
        rule.onNodeWithTag("shuffle-playlist-recent-1").performClick().assertIsOff()
    }

    @Test fun followedVideosCanRefreshAfterFirstLoadAndCannotDoubleSubmit() {
        val loading = mutableStateOf(false)
        var requests = 0
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            SubscriptionsScreen(emptyList(), emptyList(), emptySet(), { _, _ -> }, {}, {}, {}, {},
                completeFeedLoaded = true, completeFeedLoading = loading.value,
                onRequestCompleteFeed = { error("Already loaded") },
                onRefresh = { requests++; loading.value = true })
        } }
        val empty = rule.onNodeWithText(rule.activity.getString(com.futo.platformplayer.compose.R.string.enable_source_subscription_updates))
        val before = empty.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        rule.onNodeWithTag("subscriptions-refresh").performClick()
        rule.onNodeWithTag("subscriptions-refresh").assertIsNotEnabled()
        rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
        assertEquals(before, empty.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top, 1f)
        rule.runOnIdle { assertEquals(1, requests); loading.value = false }
        rule.onNodeWithTag("subscriptions-refresh").performClick()
        rule.runOnIdle { assertEquals(2, requests) }
    }

    @Test fun uploadsOnlyUseSkeletonsForSlowFirstLoadWithChannels() {
        val total = mutableStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            SubscriptionsScreen(emptyList(), emptyList(), setOf("youtube:Creator"), { _, _ -> }, {}, {}, {}, {},
                completeFeedLoading = true, completeFeedTotal = total.value)
        } }
        try {
            rule.mainClock.advanceTimeBy(500)
            rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
            rule.runOnUiThread { total.value = 3 }
            rule.mainClock.advanceTimeBy(120)
            rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
            rule.mainClock.advanceTimeBy(300)
            rule.onNodeWithTag("video-list-skeleton").assertIsDisplayed()
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun refreshProgressNeverDisplacesUploadsEvenWhenTheFeedIsEmpty() {
        val loading = mutableStateOf(false)
        val populated = mutableStateOf(false)
        val channel = "youtube:Creator"
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            SubscriptionsScreen(emptyList(), if (populated.value) listOf(video) else emptyList(),
                setOf(channel), { _, _ -> }, {}, {}, {}, {},
                completeFeedLoaded = true, completeFeedLoading = loading.value,
                completeFeedCompleted = if (loading.value) 2 else 4, completeFeedTotal = 4,
                onRefresh = { loading.value = true })
        } }
        for (hasVideo in listOf(false, true)) {
            rule.runOnIdle { populated.value = hasVideo }
            val row = if (hasVideo) rule.onNodeWithTag("video-card-${video.id}") else
                rule.onNodeWithText(rule.activity.getString(com.futo.platformplayer.compose.R.string.enable_source_subscription_updates))
            val top = row.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
            rule.onNodeWithTag("subscriptions-refresh").performClick()
            rule.mainClock.advanceTimeBy(600)
            rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
            assertEquals(top, row.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top, 1f)
            rule.runOnIdle { loading.value = false }
            assertEquals(top, row.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top, 1f)
        }
    }

    @Test fun emptySubscriptionTabsNeverFlashPlaceholderRowsDuringTapOrSwipe() {
        val state = mutableStateOf(HomeUiState())
        val sources = listOf(SourceUiModel("youtube", "YouTube", "", 0L, true))
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            HomeScreen(home = state.value, sources = sources,
                onFeedSelected = { state.value = HomeUiState(selectedFeed = it, isLoading = true) },
                onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        fun noFlash(frames: Int) {
            repeat(frames) {
                rule.mainClock.advanceTimeByFrame()
                rule.onAllNodesWithTag("video-list-skeleton", useUnmergedTree = true).assertCountEquals(0)
            }
        }
        try {
            val pager = rule.onNodeWithTag("home-feed-pager")
            // Expose an unvisited tab without settling or asking the model for its contents.
            pager.performTouchInput { down(centerRight - Offset(30f, 0f)); moveTo(center) }
            noFlash(5)
            pager.performTouchInput { moveTo(centerLeft + Offset(30f, 0f)); up() }
            noFlash(8)
            rule.mainClock.advanceTimeBy(600)
            rule.runOnUiThread { state.value = HomeUiState(selectedFeed = HomeFeedType.Shorts) }
            noFlash(3)
            rule.onNodeWithTag("home-feed-subscriptions").performClick()
            noFlash(7)
            rule.runOnUiThread { state.value = HomeUiState() }
            noFlash(20)
            rule.onNodeWithTag("home-feed-subscriptions").assertIsSelected()
            rule.onNodeWithTag("home-feed-shorts").performClick()
            noFlash(7)
            rule.runOnUiThread { state.value = HomeUiState(selectedFeed = HomeFeedType.Shorts) }
            noFlash(20)
            rule.onNodeWithTag("home-feed-shorts").assertIsSelected()
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun noSubscriptionsShowsTheEmptyStateEvenDuringFirstSwipe() {
        val sources = listOf(SourceUiModel("youtube", "YouTube", "", 0L, true))
        val state = mutableStateOf(HomeUiState())
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            HomeScreen(home = state.value, sources = sources, noSubscriptions = true,
                onFeedSelected = { state.value = HomeUiState(selectedFeed = it) },
                onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        val pager = rule.onNodeWithTag("home-feed-pager")
        pager.performTouchInput { down(centerRight - Offset(30f, 0f)); moveTo(center) }
        rule.waitForIdle()
        rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
        rule.onNodeWithText(rule.activity.getString(com.futo.platformplayer.compose.R.string.home_empty_feed)).assertExists()
        pager.performTouchInput { moveTo(centerLeft + Offset(30f, 0f)); up() }
        rule.waitForIdle()
        rule.onNodeWithTag("home-feed-shorts").assertIsSelected()
        rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
    }

    @Test fun genuineLoadingStillShowsPlaceholderRowsThenContent() {
        val state = mutableStateOf(HomeUiState(isLoading = true, subscriptionsTotal = 3))
        rule.mainClock.autoAdvance = false
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            HomeScreen(home = state.value, onFeedSelected = {}, onRefresh = {}, onLoadMore = {},
                onVideoClick = {}, onVideoLongClick = {})
        } }
        try {
            rule.mainClock.advanceTimeBy(100)
            rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
            rule.mainClock.advanceTimeBy(450)
            rule.onNodeWithTag("video-list-skeleton").assertIsDisplayed()
            rule.runOnUiThread { state.value = HomeUiState(videos = listOf(video)) }
            rule.mainClock.advanceTimeBy(500)
            rule.onNodeWithTag("video-list-skeleton").assertDoesNotExist()
            rule.onNodeWithTag("video-card-${video.id}").assertIsDisplayed()
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun pullToRefreshWorksFromEmptyHome() {
        val state = mutableStateOf(HomeUiState(subscriptionsTotal = 5))
        var requests = 0
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            HomeScreen(home = state.value, onFeedSelected = {}, onRefresh = {
                requests++
                state.value = state.value.copy(videos = listOf(video))
            }, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        rule.onNodeWithTag("home-pull-to-refresh").performTouchInput { swipeDown(durationMillis = 700) }
        rule.waitUntil(5_000) { requests > 0 }
        rule.onNodeWithTag("video-card-${video.id}").assertIsDisplayed()
    }

    @Test fun systemEdgeSwipePagesUnderThumbButBackStillWorksAboveIt() {
        val ui = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        val context = rule.activity
        val navMode = android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_mode", -1)
        org.junit.Assume.assumeTrue(navMode == 2 && android.os.Build.VERSION.SDK_INT >= 29)
        val requests = mutableListOf<HomeFeedType>()
        val state = mutableStateOf(HomeUiState(selectedFeed = HomeFeedType.Shorts))
        var backCount = 0
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            androidx.activity.compose.BackHandler { backCount++ }
            HomeScreen(home = state.value, sources = listOf(SourceUiModel("youtube", "YouTube", "", 0L, true)),
                onFeedSelected = { requests.add(it); state.value = HomeUiState(selectedFeed = it) },
                onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        rule.waitForIdle()
        val bounds = rule.onNodeWithTag("home-feed-pager").fetchSemanticsNode().boundsInWindow
        val inset = (context.resources.displayMetrics.density * 12).toInt()
        fun swipe(fromRight: Boolean, fraction: Float) {
            val x = if (fromRight) bounds.right.toInt() - inset else bounds.left.toInt() + inset
            val end = (bounds.left + bounds.width * (if (fromRight) .25f else .75f)).toInt()
            val y = (bounds.top + bounds.height * fraction).toInt()
            // Go through Android's input dispatcher, not Compose's synthetic touch events.
            ui.executeShellCommand("input swipe $x $y $end $y 360").use { fd ->
                android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
            }
            rule.waitForIdle()
        }
        swipe(true, .60f)
        rule.onNodeWithTag("home-feed-foryou").assertIsSelected()
        swipe(false, .60f)
        rule.onNodeWithTag("home-feed-shorts").assertIsSelected()
        rule.runOnIdle {
            assertEquals(0, backCount)
            assertEquals(listOf(HomeFeedType.ForYou, HomeFeedType.Shorts), requests)
        }
        swipe(true, .12f)
        rule.waitUntil(3000) { backCount == 1 }
    }

    @Test fun rapidShortsToForYouSurvivesTabsUpdatingMidAnimation() {
        val youtube = SourceUiModel("youtube", "YouTube", "", 0L, true)
        val sources = mutableStateOf(listOf(youtube))
        val state = mutableStateOf(HomeUiState())
        val requests = mutableListOf<HomeFeedType>()
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            HomeScreen(home = state.value, sources = sources.value, onFeedSelected = { feed ->
                requests.add(feed)
                state.value = HomeUiState(selectedFeed = feed, isLoading = feed == HomeFeedType.ForYou)
            }, onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        try {
            rule.onNodeWithTag("home-feed-shorts").performClick()
            rule.mainClock.advanceTimeBy(32)
            rule.onNodeWithTag("home-feed-foryou").performClick()
            rule.mainClock.advanceTimeBy(32)
            // Plugin metadata may arrive while the last settled index still points at Subscriptions.
            rule.runOnUiThread {
                sources.value = listOf(youtube.copy(filterGroups = listOf(
                    SourceFilterGroupUiModel("category", "More", setOf("home"), "",
                        listOf(SourceFilterOptionUiModel("one", "One", "one")))
                )))
            }
            rule.mainClock.advanceTimeBy(1200)
            rule.runOnIdle {
                assertEquals(listOf(HomeFeedType.Shorts, HomeFeedType.ForYou), requests)
                state.value = state.value.copy(videos = listOf(video), isLoading = false)
            }
            rule.mainClock.advanceTimeBy(450)
            rule.onNodeWithTag("home-feed-foryou").assertIsSelected()
            rule.onNodeWithTag("video-card-${video.id}").assertIsDisplayed()
        } finally { rule.mainClock.autoAdvance = true }
        rule.onNodeWithTag("home-feed-pager").performTouchInput { swipeRight() }
        rule.onNodeWithTag("home-feed-shorts").assertIsSelected()
        rule.onNodeWithTag("home-feed-pager").performTouchInput { swipeLeft() }
        rule.onNodeWithTag("home-feed-foryou").assertIsSelected()
    }

    @Test fun changingEnabledSourcesKeepsPagerAndSelectedTabInSync() {
        val source = SourceUiModel("youtube", "YouTube", "", 0L, true)
        val sources = mutableStateOf(listOf(source))
        val state = mutableStateOf(HomeUiState(selectedFeed = HomeFeedType.ForYou, videos = listOf(video)))
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            HomeScreen(home = state.value, sources = sources.value,
                onFeedSelected = { state.value = state.value.copy(selectedFeed = it) },
                onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } }
        rule.onNodeWithTag("home-feed-foryou").assertIsSelected()
        rule.runOnIdle { sources.value = listOf(source.copy(isEnabled = false)) }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(HomeFeedType.ForYou, state.value.selectedFeed) }
        rule.onNodeWithTag("home-feed-shorts").assertDoesNotExist()
        rule.onNodeWithTag("home-feed-trending").performClick()
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(HomeFeedType.Trending, state.value.selectedFeed) }
        rule.runOnIdle { sources.value = listOf(source) }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(HomeFeedType.Trending, state.value.selectedFeed) }
    }

    @Test fun commentDragKeepsMovingAndMetadataOrPagingDoNotResetItsPosition() {
        rule.runOnUiThread { player = ExoPlayer.Builder(rule.activity).build() }
        val item = mutableStateOf(video)
        val comments = mutableStateOf((0..39).map { index ->
            VideoCommentUiModel("c$index", "Author $index", message = "Comment $index. ".repeat(12), age = "Today", replyCount = 3)
        })
        rule.setContent { GrayjayTheme(dynamicColor = false) {
            VideoDetailScreen(
                video = item.value, player = player, playback = PlaybackUiState(),
                nowPlaying = NowPlayingUiState(video = item.value, comments = comments.value), queueVideos = emptyList(),
                onTogglePlayback = {}, onSkipPrevious = {}, onSkipNext = {}, onSeekBy = {},
                onToggleWatchLater = {}, onToggleFollowing = {}, onSeek = {}, onSpeedChange = {},
                onQualityChange = {}, onCaptionsEnabledChange = {}, onSubtitleLanguageChange = {},
                onRetryPlayback = {}, onVideoClick = {}, onVideoLongClick = {}, creatorChannel = null,
                onCreatorPreview = {}, onCreatorClick = {}, onFullscreen = {}, renderPlayer = false,
            )
        } }
        val list = rule.onNodeWithTag("video-detail-list")
        list.performScrollToNode(hasTestTag("now-playing-section-comments"))
        rule.onNodeWithTag("now-playing-section-comments").performClick()
        list.performScrollToNode(hasTestTag("comment-c5"))
        fun scroll() = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        val before = scroll()
        list.performTouchInput { swipe(center, center - Offset(0f, 240f), durationMillis = 600) }
        rule.waitForIdle()
        val afterDrag = scroll()
        assertTrue("Dragging a comment body should scroll", afterDrag > before)
        rule.runOnIdle {
            item.value = item.value.copy(title = "Resolved video title")
            comments.value = comments.value + VideoCommentUiModel("last", "Last", message = "Next page", age = "Now")
        }
        assertEquals("Metadata/page arrival must preserve the scroll anchor", afterDrag, scroll(), 1f)
        list.performTouchInput { swipe(center, center + Offset(0f, 180f), durationMillis = 600) }
        rule.waitForIdle()
        assertTrue("Reverse drag should not jump to the start", scroll() > 0f && scroll() < afterDrag)
    }

    @Test fun visiblePlaylistReflectsAnAppendedLastVideo() {
        rule.runOnUiThread { player = ExoPlayer.Builder(rule.activity).build() }
        val playlist = PlaylistUiModel("auto", "Played fixture", "", listOf(video.id), isPlaybackQueue = true)
        val state = mutableStateOf(GrayjayUiState(
            videos = listOf(video), libraryVideos = listOf(video), playlists = listOf(playlist),
            playbackPlaylist = playlist,
            externalNavigation = ExternalNavigationUiModel(1, ExternalNavigationKind.Playlist, playlist.id),
        ))
        val actions = GrayjayAppActions().apply {
            onExternalNavigationHandled = { state.value = state.value.copy(externalNavigation = null) }
        }
        rule.setContent { GrayjayTheme(dynamicColor = false) { GrayjayApp(state.value, player, actions) } }
        val last = video.copy(id = "last-added", title = "Last added")
        rule.runOnIdle { state.value = state.value.copy(
            videos = listOf(video, last), libraryVideos = listOf(video, last),
            playlists = listOf(playlist.copy(videoIds = listOf(video.id, last.id), videoCount = 2)),
        ) }
        rule.onNodeWithTag("playlist-detail-auto").performScrollToNode(hasTestTag("video-card-${last.id}"))
        rule.onNodeWithTag("video-card-${last.id}").assertIsDisplayed()
    }
}
