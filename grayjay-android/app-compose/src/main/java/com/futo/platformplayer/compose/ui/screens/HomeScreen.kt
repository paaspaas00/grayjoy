package com.futo.platformplayer.compose.ui.screens
import androidx.compose.material3.TextButton

import com.futo.platformplayer.compose.ui.sourceStringResource

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Rect
import com.futo.platformplayer.compose.ui.LocalPageBackEnabled
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.backend.YoutubeChartCategory
import com.futo.platformplayer.compose.rememberDevicePerformanceProfile
import com.futo.platformplayer.compose.ui.HomeFeedType
import com.futo.platformplayer.compose.ui.HomeUiState
import com.futo.platformplayer.compose.ui.PlaylistUiModel
import com.futo.platformplayer.compose.ui.isSpotifyOnly
import com.futo.platformplayer.compose.ui.PcPlaybackUiModel
import com.futo.platformplayer.compose.ui.ReleaseUpdateUiModel
import com.futo.platformplayer.compose.ui.SourceAvailability
import com.futo.platformplayer.compose.ui.SourceFilterOptionUiModel
import com.futo.platformplayer.compose.ui.SourceUiModel
import com.futo.platformplayer.compose.ui.UpdateDownloadUiModel
import com.futo.platformplayer.compose.ui.VideoUiModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class HomeBrowseTab(
    val id: String,
    val sourceId: String,
    val groupId: String,
    val label: String,
    val options: List<SourceFilterOptionUiModel>,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    home: HomeUiState,
    sources: List<SourceUiModel> = emptyList(),
    recentPlaylists: List<PlaylistUiModel> = emptyList(),
    favoriteVideos: List<VideoUiModel> = emptyList(),
    shuffledPlaylistIds: Set<String> = emptySet(),
    onPlaylistShuffleChange: (String, Boolean) -> Unit = { _, _ -> },
    onPlaylistClick: (PlaylistUiModel) -> Unit = {},
    onChannelClick: (com.futo.platformplayer.compose.ui.ChannelUiModel) -> Unit = {},
    onFeedSelected: (HomeFeedType) -> Unit,
    chartCategory: YoutubeChartCategory = YoutubeChartCategory.Gaming,
    onChartCategorySelected: (YoutubeChartCategory) -> Unit = {},
    onBrowseTabSelected: (String, String) -> Unit = { _, _ -> },
    onBrowseOptionSelected: (String, String, String) -> Unit = { _, _, _ -> },
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onVideoClick: (VideoUiModel) -> Unit,
    onVideoLongClick: (VideoUiModel) -> Unit,
    availableUpdate: ReleaseUpdateUiModel? = null,
    onInstallUpdate: (ReleaseUpdateUiModel) -> Unit = {},
    updateDownload: UpdateDownloadUiModel? = null,
    onCancelUpdateDownload: () -> Unit = {},
    onHydrateVideoMetadata: (String) -> Unit = {},
    pcPlayback: PcPlaybackUiModel? = null,
    onPlayFromComputer: (String) -> Unit = {},
    onToggleComputerPlayback: (String) -> Unit = {},
    onPreviousComputerPlayback: (String) -> Unit = {},
    onNextComputerPlayback: (String) -> Unit = {},
    onSeekComputerPlayback: (String, Long) -> Unit = { _, _ -> },
    noSubscriptions: Boolean = false,
) {
    val performance = rememberDevicePerformanceProfile()
    val compact = compactUi()
    val musicProfile = LocalMusicPresentation.current || sources.isSpotifyOnly()
    var updateDetailsVisible by rememberSaveable { mutableStateOf(false) }
    val youtubeEnabled = sources.any { source ->
        source.id.equals("youtube", ignoreCase = true) && source.isEnabled &&
            source.availability != SourceAvailability.MissingPlugin
    }
    val homeOrder = com.futo.platformplayer.compose.rememberPlaybackOptions().homeOrder
    val feeds = remember(youtubeEnabled, musicProfile, homeOrder) {
        if (musicProfile) listOf(HomeFeedType.ForYou) else homeOrder.filter { feed ->
            feed != HomeFeedType.Shorts || youtubeEnabled
        }
    }
    val browseTabs = remember(sources) {
        sources.asSequence()
            .filter {
                it.isEnabled && it.availability != SourceAvailability.MissingPlugin
            }
            .flatMap { source ->
                source.filterGroups.asSequence()
                    .filter { "home" in it.scopes && it.options.isNotEmpty() }
                    .map { group ->
                        HomeBrowseTab(
                            id = "${source.id}:${group.id}",
                            sourceId = source.id,
                            groupId = group.id,
                            label = group.label,
                            options = group.options,
                        )
                    }
            }
            .toList()
    }
    val pageKeys = remember(feeds, browseTabs) {
        feeds.map { "feed:${it.name}" } + browseTabs.map { "browse:${it.id}" }
    }
    val selectedBrowsePage = browseTabs.indexOfFirst {
        it.sourceId == home.browseSourceId && it.groupId == home.browseGroupId
    }.takeIf { it >= 0 }?.plus(feeds.size)
    val selectedPage = selectedBrowsePage ?: feeds.indexOf(home.selectedFeed)
    val pagerState = rememberPagerState(
        initialPage = selectedPage.coerceAtLeast(0),
        pageCount = pageKeys::size,
    )
    val coroutineScope = rememberCoroutineScope()
    // Retain visited page content while swiping. Substituting loading skeletons for the
    // outgoing page forced a complete lazy-list rebuild halfway through the gesture.
    val presentedPages = remember(sources) { mutableStateMapOf<HomeFeedType, HomeUiState>() }
    SideEffect {
        if (home.browseSourceId == null && !home.isLoading) {
            presentedPages[home.selectedFeed] = home
        }
    }
    val activePage by rememberUpdatedState(selectedPage)
    val selectFeed by rememberUpdatedState(onFeedSelected)
    val selectBrowse by rememberUpdatedState(onBrowseTabSelected)
    var userPaging by remember(pagerState, pageKeys) { mutableStateOf(false) }
    var retarget by remember(pagerState) { androidx.compose.runtime.mutableIntStateOf(0) }

    LaunchedEffect(youtubeEnabled, home.selectedFeed) {
        if (!youtubeEnabled && home.selectedFeed == HomeFeedType.Shorts && !musicProfile) {
            selectFeed(HomeFeedType.Subscriptions)
        }
    }

    // Only a user drag may write a settled position back to the model. The first
    // snapshot after restoring/rebuilding the tabs can still be the old page.
    LaunchedEffect(pagerState, pageKeys) {
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) userPaging = true
        }
    }
    LaunchedEffect(pagerState, pageKeys) {
        snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }
            .collect { (scrolling, page) ->
                if (scrolling || !userPaging) return@collect
                userPaging = false
                if (page == activePage) return@collect
                val tab = browseTabs.getOrNull(page - feeds.size)
                if (tab != null) selectBrowse(tab.sourceId, tab.groupId)
                else feeds.getOrNull(page)?.let(selectFeed)
            }
    }

    // One animation owner: a newer tap cancels the previous trip, including when
    // the pager is still between two tabs. A swipe can interrupt this animation.
    LaunchedEffect(pagerState, selectedPage, pageKeys, retarget) {
        if (selectedPage !in pageKeys.indices || musicProfile) return@LaunchedEffect
        userPaging = false
        if (selectedPage != pagerState.currentPage || pagerState.currentPageOffsetFraction != 0f ||
            pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(selectedPage)
        }
    }

    Column(Modifier.fillMaxSize()) {
        availableUpdate?.let { update ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("update-available-banner"),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.update_available),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            stringResource(R.string.update_available_description, update.versionName),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    AdaptiveFilledTonalButton(onClick = { updateDetailsVisible = true }) {
                        Text(stringResource(R.string.details))
                    }
                }
            }
        }
        pcPlayback?.let { playback ->
            PcPlaybackBanner(
                playback = playback,
                onPlayHere = { onPlayFromComputer(playback.computerId) },
                onTogglePlayback = { onToggleComputerPlayback(playback.computerId) },
                onPrevious = { onPreviousComputerPlayback(playback.computerId) },
                onNext = { onNextComputerPlayback(playback.computerId) },
                onSeek = { positionMs ->
                    onSeekComputerPlayback(playback.computerId, positionMs)
                },
            )
        }
        if (musicProfile) {
            MusicHomeScreen(home, recentPlaylists, onRefresh, onVideoClick, onPlaylistClick, onChannelClick,
                modifier = Modifier.weight(1f), onVideoLongClick = onVideoLongClick, favorites = favoriteVideos)
        } else {
        val highlight = rememberTabHighlight()
        Row(
            modifier = highlight.strip(Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()), pagerState, remember(feeds, browseTabs) { feeds + browseTabs.map { it.id } })
                .padding(
                    horizontal = if (compact) 12.dp else if (performance.compactContent) 8.dp else 16.dp,
                    vertical = if (compact) 0.dp else if (performance.compactContent) 4.dp else 8.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            feeds.forEach { feed ->
                val selected = home.browseSourceId == null && home.selectedFeed == feed
                val bringIntoViewRequester = remember(feed) { BringIntoViewRequester() }
                LaunchedEffect(selected) {
                    if (selected) bringIntoViewRequester.bringIntoView()
                }
                AdaptiveFilterChip(
                    highlight = highlight, tabKey = feed,
                    selected = selected,
                    onClick = {
                        userPaging = false
                        if (!selected) onFeedSelected(feed)
                        else if (pagerState.isScrollInProgress) retarget++
                    },
                    label = { Text(stringResource(if (musicProfile && feed == HomeFeedType.Subscriptions) R.string.recent_tab else feed.labelRes)) },
                    modifier = Modifier
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .testTag("home-feed-${feed.name.lowercase()}"),
                )
            }
            browseTabs.forEach { tab ->
                val selected = home.browseSourceId == tab.sourceId &&
                    home.browseGroupId == tab.groupId
                val bringIntoViewRequester = remember(tab.id) { BringIntoViewRequester() }
                LaunchedEffect(selected) {
                    if (selected) bringIntoViewRequester.bringIntoView()
                }
                AdaptiveFilterChip(
                    highlight = highlight, tabKey = tab.id,
                    selected = selected,
                    onClick = {
                        userPaging = false
                        if (!selected || home.browseOptionValue != null) onBrowseTabSelected(tab.sourceId, tab.groupId)
                        if (selected && pagerState.isScrollInProgress) retarget++
                    },
                    label = { Text(tab.label) },
                    modifier = Modifier
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .testTag("home-browse-${tab.id}"),
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .homePagingEdges(selectedPage, pageKeys.size)
                .testTag("home-feed-pager"),
            beyondViewportPageCount = 0,
            key = { pageKeys[it] },
        ) { page ->
            val browseTab = browseTabs.getOrNull(page - feeds.size)
            if (
                browseTab != null &&
                home.browseSourceId == browseTab.sourceId &&
                home.browseGroupId == browseTab.groupId &&
                home.browseOptionValue == null
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home-browse-options"),
                    contentPadding = PaddingValues(
                        if (performance.compactContent) 8.dp else 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(
                        if (performance.compactContent) 8.dp else 12.dp,
                    ),
                ) {
                    item {
                        Text(
                            text = browseTab.label,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    itemsIndexed(
                        browseTab.options,
                        key = { _, option -> option.id },
                        contentType = { _, _ -> "browse-option" },
                    ) { _, option ->
                        Card(
                            onClick = {
                                onBrowseOptionSelected(
                                    browseTab.sourceId,
                                    browseTab.groupId,
                                    option.value,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ),
                        ) {
                            Text(
                                text = option.label,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
                return@HorizontalPager
            }
            val feed = browseTab?.let { HomeFeedType.ForYou } ?: feeds[page]
            if (musicProfile && browseTab == null && feed == HomeFeedType.Subscriptions) {
                LazyColumn(
                    state = rememberContentListState(),
                    modifier = Modifier.fillMaxSize().testTag("home-recent-playlists"),
                    contentPadding = PaddingValues(if (compact) 12.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { Text(stringResource(R.string.recent_playlists), style = MaterialTheme.typography.titleLarge) }
                    if (recentPlaylists.isEmpty()) item {
                        Text(stringResource(R.string.no_recent_playlists), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    itemsIndexed(recentPlaylists.take(5), key = { _, playlist -> playlist.id }) { _, playlist ->
                        PlaylistRow(playlist = playlist, onClick = { onPlaylistClick(playlist) },
                            shuffled = playlist.id in shuffledPlaylistIds,
                            onShuffleChange = { onPlaylistShuffleChange(playlist.id, it) })
                    }
                }
                return@HorizontalPager
            }
            val isSelectedPage = if (browseTab != null) {
                home.browseSourceId == browseTab.sourceId &&
                    home.browseGroupId == browseTab.groupId &&
                    home.browseOptionValue != null
            } else {
                home.browseSourceId == null && home.selectedFeed == feed
            }
            val listState = rememberContentListState()
            // A pager neighbour is just a preview, not a pending network request. In
            // particular a plugin category must never borrow the For You page.
            val previous = if (browseTab == null) presentedPages[feed] else null
            val knownEmpty = noSubscriptions &&
                (feed == HomeFeedType.Subscriptions || feed == HomeFeedType.Shorts)
            val pageHome = when {
                isSelectedPage -> home
                knownEmpty -> HomeUiState(selectedFeed = feed)
                else -> previous ?: HomeUiState(selectedFeed = feed, isLoading = true)
            }
            val waiting = pageHome.isLoading && pageHome.videos.isEmpty()
            val pending = waiting && isSelectedPage && !knownEmpty && !pageHome.isRefreshing
            var showSkeleton by remember(pending, feed, pageHome.browseOptionValue) { mutableStateOf(false) }
            LaunchedEffect(pending, feed, pageHome.browseOptionValue) {
                if (pending) {
                    delay(250L)
                    showSkeleton = true
                }
            }
            val retainEmpty = knownEmpty || previous?.let { it.videos.isEmpty() && it.errorMessage == null } == true
            val presentedVideoIds = remember(feed) { mutableSetOf<String>() }
            val latestHomeVideos by rememberUpdatedState(home.videos)
            RequestNextPageEffect(
                listState = listState,
                canLoadMore = isSelectedPage && home.hasMore &&
                    !home.isLoading && !home.isLoadingMore && home.errorMessage == null,
                onLoadMore = onLoadMore,
            )
            LaunchedEffect(listState, isSelectedPage) {
                if (!isSelectedPage) return@LaunchedEffect
                snapshotFlow { listState.isScrollInProgress }
                    .distinctUntilChanged()
                    .collectLatest { isScrolling ->
                        if (isScrolling) return@collectLatest
                        delay(450L)
                        val visibleVideoIds = listState.layoutInfo.visibleItemsInfo
                            .mapNotNull { it.key as? String }
                            .toSet()
                        latestHomeVideos.asSequence()
                            .filter { it.id in visibleVideoIds }
                            .filter { it.duration.isBlank() && !it.isLive }
                            .forEach { onHydrateVideoMetadata(it.id) }
                    }
            }
            PullToRefreshBox(
                isRefreshing = isSelectedPage && home.isRefreshing,
                onRefresh = {
                    if (isSelectedPage) onRefresh()
                    else onFeedSelected(feed)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home-pull-to-refresh"),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(if (compact) 12.dp else if (performance.compactContent) 8.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        if (compact || performance.compactContent) 8.dp else 16.dp,
                    ),
                ) {
                    if (feed == HomeFeedType.Trending && browseTab == null && youtubeEnabled) item(key = "youtube-charts") {
                        YoutubeChartsHeader(chartCategory, onSelect = { category ->
                            if (category != chartCategory) {
                                onChartCategorySelected(category)
                                coroutineScope.launch { listState.scrollToItem(0) }
                            }
                        })
                    }
                    if (!(feed == HomeFeedType.Trending && browseTab == null && youtubeEnabled) &&
                        (!compact || browseTab != null || (feed == HomeFeedType.Subscriptions &&
                            pageHome.subscriptionsTotal > 0 && pageHome.subscriptionsLoaded < pageHome.subscriptionsTotal))) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!compact || browseTab != null) Text(
                                text = browseTab?.let {
                                    pageHome.browseOptionLabel ?: it.label
                                } ?: when (feed) {
                                    HomeFeedType.Subscriptions ->
                                        stringResource(R.string.latest_from_subscriptions)
                                    HomeFeedType.Shorts -> stringResource(R.string.shorts)
                                    HomeFeedType.ForYou -> stringResource(R.string.feed_for_you)
                                    HomeFeedType.Trending -> stringResource(R.string.trending_now)
                                    HomeFeedType.Live -> stringResource(R.string.live_now)
                                },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            if (feed == HomeFeedType.Subscriptions && pageHome.subscriptionsTotal > 0) {
                                SubscriptionLoadProgress(
                                    completed = pageHome.subscriptionsLoaded,
                                    total = pageHome.subscriptionsTotal,
                                )
                            }
                        }
                    }
                    }

                    if (showSkeleton) {
                        item { VideoListSkeleton(count = 5, modifier = Modifier.fillMaxWidth()) }
                    } else if (pageHome.errorMessage != null && pageHome.videos.isEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    pageHome.errorMessage,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                AdaptiveButton(onClick = onRefresh) {
                                    Text(stringResource(R.string.try_again))
                                }
                            }
                        }
                    } else if (pageHome.videos.isEmpty() && (!waiting || retainEmpty)) {
                        item {
                            Text(
                                when (feed) {
                                    HomeFeedType.Subscriptions -> sourceStringResource(
                                        if (pageHome.subscriptionsTotal > 0) R.string.home_empty_feed
                                        else R.string.home_empty_subscriptions,
                                    )
                                    HomeFeedType.Shorts -> stringResource(R.string.home_empty_feed)
                                    HomeFeedType.Live -> stringResource(R.string.home_empty_live)
                                    HomeFeedType.Trending -> stringResource(R.string.chart_empty)
                                    else -> stringResource(R.string.home_empty_feed)
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }

                    if (pageHome.videos.isNotEmpty()) {
                        itemsIndexed(
                            pageHome.videos,
                            key = { _, video -> video.id },
                            contentType = { _, _ -> "video" },
                        ) { index, video ->
                            val animateEntrance = remember(video.id) {
                                presentedVideoIds.add(video.id)
                            }
                            VideoCard(
                                video = video,
                                index = index,
                                showProgress = feed == HomeFeedType.Subscriptions ||
                                    feed == HomeFeedType.Shorts,
                                animateEntrance = animateEntrance && !listState.isScrollInProgress,
                                onClick = { onVideoClick(video) },
                                onLongClick = { onVideoLongClick(video) },
                            )
                        }
                    }

                    if (isSelectedPage && home.isLoadingMore) {
                        item { VideoListSkeleton(count = 2, modifier = Modifier.fillMaxWidth()) }
                    }

                    if (isSelectedPage && home.errorMessage != null && home.videos.isNotEmpty()) {
                        item {
                            Text(
                                home.errorMessage,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (home.hasMore) TextButton(onClick = onLoadMore, enabled = !home.isLoadingMore,
                                modifier = Modifier.testTag("home-load-more-retry")) { Text(stringResource(R.string.retry)) }
                        }
                    }
                }
            }
        }
    }

    }
    if (updateDetailsVisible && availableUpdate != null) {
        val activeDownload = updateDownload?.takeIf {
            it.versionName == availableUpdate.versionName
        }
        AlertDialog(
            onDismissRequest = {
                if (activeDownload == null) updateDetailsVisible = false
            },
            title = {
                Text(stringResource(R.string.update_available_description, availableUpdate.versionName))
            },
            text = {
                if (activeDownload != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.update_downloading))
                        val total = activeDownload.totalBytes
                        if (total != null && total > 0L) {
                            LinearProgressIndicator(
                                progress = {
                                    (activeDownload.downloadedBytes.toFloat() / total)
                                        .coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                stringResource(
                                    R.string.update_download_progress,
                                    formatDownloadSize(activeDownload.downloadedBytes),
                                    formatDownloadSize(total),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(
                                stringResource(
                                    R.string.update_downloaded_amount,
                                    formatDownloadSize(activeDownload.downloadedBytes),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                } else {
                    ReleaseMarkdown(
                        markdown = availableUpdate.changelog.ifBlank {
                            stringResource(R.string.no_changelog)
                        },
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
            },
            dismissButton = {
                AdaptiveFilledTonalButton(
                    onClick = {
                        if (activeDownload != null) onCancelUpdateDownload()
                        else updateDetailsVisible = false
                    },
                ) {
                    Text(
                        stringResource(
                            if (activeDownload != null) R.string.cancel_download
                            else R.string.dismiss,
                        ),
                    )
                }
            },
            confirmButton = {
                if (activeDownload == null) {
                    AdaptiveButton(
                        onClick = { onInstallUpdate(availableUpdate) },
                        enabled = availableUpdate.releaseApkUrl != null,
                    ) {
                        Text(stringResource(R.string.install))
                    }
                }
            },
        )
    }
}

/**
 * Let a horizontal swipe starting under the thumb reach the Home pager. Android
 * otherwise turns it into Back before Compose sees a drag. Leave the rest of the
 * edge, and any side without a neighbour, available to system navigation.
 */
@Composable
private fun Modifier.homePagingEdges(page: Int, count: Int): Modifier {
    if (!LocalPageBackEnabled.current || page !in 0 until count || count < 2) return this
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val rtl = direction == LayoutDirection.Rtl
    val gestures = WindowInsets.systemGestures
    val canSwipeFromLeft = if (rtl) page < count - 1 else page > 0
    val canSwipeFromRight = if (rtl) page > 0 else page < count - 1
    val left = if (canSwipeFromLeft) gestures.getLeft(density, direction) else 0
    val right = if (canSwipeFromRight) gestures.getRight(density, direction) else 0
    val maxBand = with(density) { 198.dp.toPx() }
    fun Modifier.protect(width: Int, fromRight: Boolean): Modifier {
        if (width <= 0) return this
        return systemGestureExclusion { coordinates ->
            val w = coordinates.size.width.toFloat()
            val h = coordinates.size.height.toFloat()
            val band = minOf(maxBand, h * .6f)
            val top = h * .6f - band / 2f
            val start = if (fromRight) (w - width).coerceAtLeast(0f) else 0f
            Rect(start, top, (start + width).coerceAtMost(w), top + band)
        }
    }
    return protect(left, false).protect(right, true)
}

internal fun formatDownloadSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val mebibytes = safe / (1024.0 * 1024.0)
    return if (mebibytes >= 1.0) "%.1f MB".format(mebibytes)
    else "%.0f KB".format(safe / 1024.0)
}

@Composable
private fun SubscriptionLoadProgress(completed: Int, total: Int) {
    Text(
        text = "${completed.coerceIn(0, total)}/$total",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.testTag("subscription-load-progress"),
    )
}
