package com.futo.platformplayer.compose.ui.screens

import android.net.Uri
import android.text.format.DateUtils
import androidx.annotation.StringRes
import com.futo.platformplayer.compose.ui.PageBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import com.futo.platformplayer.compose.ui.sourcePluralStringResource as pluralStringResource
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.DownloadMediaType
import com.futo.platformplayer.compose.ui.DownloadUiModel
import com.futo.platformplayer.compose.ui.PlaylistUiModel
import com.futo.platformplayer.compose.ui.VideoUiModel
import com.futo.platformplayer.compose.ui.HistoryMusicScanUiState
import com.futo.platformplayer.compose.ui.SourceUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.launch

private const val DOWNLOAD_LIST_CONTENT_START_INDEX = 2

internal enum class HistoryMusicFilter(@param:StringRes val labelRes: Int) {
    All(R.string.history_music_all), Music(R.string.history_music_only), NonMusic(R.string.history_music_exclude),
}

internal fun videosForHistoryMusicFilter(videos: List<VideoUiModel>, filter: HistoryMusicFilter) = when (filter) {
    HistoryMusicFilter.All -> videos
    HistoryMusicFilter.Music -> videos.filter { it.isMusic == true }
    HistoryMusicFilter.NonMusic -> videos.filter { it.isMusic == false }
}

internal enum class LibraryFilter(
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    History(R.string.history, Icons.Outlined.History),
    Playlists(R.string.playlists, Icons.AutoMirrored.Outlined.PlaylistPlay),
    WatchLater(R.string.watch_later, Icons.Outlined.Schedule),
    Downloads(R.string.downloads, Icons.Outlined.Download),
}

internal fun videosForLibraryFilter(
    videos: List<VideoUiModel>,
    filter: LibraryFilter,
    downloads: Map<String, DownloadUiModel> = emptyMap(),
): List<VideoUiModel> = when (filter) {
    LibraryFilter.WatchLater -> videos.filter(VideoUiModel::isWatchLater)
    LibraryFilter.Playlists -> videos.filter { it.playlistNames.isNotEmpty() }
    LibraryFilter.Downloads -> videos.filter { it.isDownloaded || it.id in downloads }
        .sortedWith(compareByDescending<VideoUiModel> { downloads[it.id]?.preparedAtMs ?: 0L }
            .thenBy { it.title.lowercase() }.thenBy(VideoUiModel::id))
    LibraryFilter.History -> videos
        .filter { it.lastWatchedAt > 0L || it.watchProgress > 0f }
        .sortedByDescending(VideoUiModel::lastWatchedAt)
}

internal fun videosMatchingLibraryQuery(
    videos: List<VideoUiModel>,
    query: String,
): List<VideoUiModel> {
    val normalizedQuery = query.trim()
    if (normalizedQuery.isEmpty()) return videos
    return videos.filter { video ->
        video.title.contains(normalizedQuery, ignoreCase = true) ||
            video.creator.contains(normalizedQuery, ignoreCase = true) ||
            video.description.contains(normalizedQuery, ignoreCase = true) ||
            video.metadata.contains(normalizedQuery, ignoreCase = true)
    }
}

internal fun downloadListItemIndex(
    videos: List<VideoUiModel>,
    targetVideoId: String,
): Int? = videos.indexOfFirst { it.id == targetVideoId }
    .takeIf { it >= 0 }
    ?.plus(DOWNLOAD_LIST_CONTENT_START_INDEX)

internal data class DownloadExportAvailability(
    val canExportVideo: Boolean,
    val canExportAudio: Boolean,
)

internal fun downloadExportAvailability(
    selectedVideoIds: Collection<String>,
    downloads: Map<String, DownloadUiModel>,
): DownloadExportAvailability {
    fun allComplete(mediaType: DownloadMediaType): Boolean =
        selectedVideoIds.isNotEmpty() && selectedVideoIds.all { videoId ->
            downloads[videoId]?.isComplete(mediaType) == true
        }
    return DownloadExportAvailability(
        canExportVideo = allComplete(DownloadMediaType.Video),
        canExportAudio = allComplete(DownloadMediaType.Audio),
    )
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryScreen(
    videos: List<VideoUiModel>,
    playlists: List<PlaylistUiModel>,
    downloads: Map<String, DownloadUiModel> = emptyMap(),
    onVideoClick: (VideoUiModel) -> Unit,
    onVideoLongClick: (VideoUiModel) -> Unit,
    onPlaylistClick: (PlaylistUiModel) -> Unit,
    onAddSelectionToPlaylist: (List<String>) -> Unit,
    onQueueSelection: (List<String>) -> Unit,
    onPlayDownloads: (List<String>) -> Unit = {},
    onPlayDownloadsFrom: (List<String>, String) -> Unit = { _, _ -> },
    onRemoveSelectionFromHistory: (List<String>) -> Unit,
    onRemoveDownloads: (List<String>) -> Unit = {},
    onRemovePlaylists: (List<String>) -> Unit = {},
    onExportDownloads: (List<String>, DownloadMediaType, Uri) -> Unit = { _, _, _ -> },
    onRenamePlaylist: (String, String) -> Unit = { _, _ -> },
    shuffledPlaylistIds: Set<String> = emptySet(),
    onPlaylistShuffleChange: (String, Boolean) -> Unit = { _, _ -> },
    selectedFilter: LibraryFilter = LibraryFilter.History,
    onSelectedFilterChange: (LibraryFilter) -> Unit = {},
    playlistListState: LazyListState = rememberLazyListState(),
    downloadFocusVideoId: String? = null,
    onDownloadFocusConsumed: () -> Unit = {},
    historyMusicScan: HistoryMusicScanUiState = HistoryMusicScanUiState(),
    onRequestHistoryMusicClassification: (List<String>) -> Unit = {},
    groupHistoryByPlaylist: Boolean = false,
    historyEntryGeneration: Long = 0L,
    recentPlaylists: List<PlaylistUiModel> = emptyList(),
    onGroupHistoryByPlaylistChange: (Boolean) -> Unit = {},
    sources: List<SourceUiModel> = emptyList(),
    isLoading: Boolean = false,
) {
    if (isLoading) {
        VideoListSkeleton(count = 4, modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("library-loading"))
        return
    }
    val compactLayout = compactUi()
    var showHistoryGrouping by rememberSaveable { mutableStateOf(false) }
    if (showHistoryGrouping) AlertDialog(onDismissRequest = { showHistoryGrouping = false },
        icon = { Icon(Icons.Outlined.FolderCopy, null) },
        title = { Text(stringResource(R.string.history_group_settings)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.history_group_explanation))
            Row(Modifier.fillMaxWidth().toggleable(groupHistoryByPlaylist,
                onValueChange = onGroupHistoryByPlaylistChange).testTag("history-group-toggle"), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.group_history_by_playlist), Modifier.weight(1f))
                AdaptiveSwitch(groupHistoryByPlaylist, onCheckedChange = null)
            }
        } }, confirmButton = { TextButton(onClick = { showHistoryGrouping = false }) { Text(stringResource(R.string.ok)) } })
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var pendingExportMediaType by rememberSaveable { mutableStateOf<DownloadMediaType?>(null) }
    var renamingPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var playlistQuery by rememberSaveable { mutableStateOf("") }
    var historyQuery by rememberSaveable { mutableStateOf("") }
    var historyMusicFilter by rememberSaveable { mutableStateOf(HistoryMusicFilter.All) }
    var downloadsMusicFilter by rememberSaveable { mutableStateOf(HistoryMusicFilter.All) }
    var downloadsQuery by rememberSaveable { mutableStateOf("") }
    var downloadsGrouping by rememberSaveable { mutableStateOf(LibraryGrouping.None) }
    var watchLaterGrouping by rememberSaveable { mutableStateOf(LibraryGrouping.None) }
    var groupingDialog by rememberSaveable { mutableStateOf<LibraryFilter?>(null) }
    var pendingGrouping by rememberSaveable { mutableStateOf(LibraryGrouping.None) }
    var expandedCollectionGroups by androidx.compose.runtime.key(historyEntryGeneration) {
        rememberSaveable { mutableStateOf(emptyList<String>()) }
    }
    if (groupingDialog != null) AlertDialog(onDismissRequest = { groupingDialog = null },
        icon = { Icon(Icons.Outlined.FolderCopy, null) },
        title = { Text(stringResource(R.string.library_group_settings)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
            Text(stringResource(R.string.library_group_explanation), Modifier.padding(bottom = 12.dp))
            LibraryGrouping.entries.forEachIndexed { index, mode ->
                Row(Modifier.fillMaxWidth().padding(bottom = if (index < LibraryGrouping.entries.lastIndex) 4.dp else 0.dp)
                    .dialogChoiceRow(index, LibraryGrouping.entries.size).heightIn(min = 48.dp).selectable(pendingGrouping == mode,
                    role = Role.RadioButton, onClick = { pendingGrouping = mode }).testTag("library-group-${mode.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RadioButton(selected = pendingGrouping == mode, onClick = null)
                    Text(stringResource(mode.labelRes))
                }
            }
        } }, dismissButton = { TextButton(onClick = { groupingDialog = null }) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { TextButton(onClick = {
            if (groupingDialog == LibraryFilter.Downloads) downloadsGrouping = pendingGrouping else watchLaterGrouping = pendingGrouping
            expandedCollectionGroups = emptyList(); groupingDialog = null
        }, modifier = Modifier.testTag("library-group-confirm")) { Text(stringResource(R.string.ok)) } })
    var expandedHistoryGroups by androidx.compose.runtime.key(historyEntryGeneration) {
        rememberSaveable { mutableStateOf(emptyList<String>()) }
    }
    var unavailableHistoryPlaylist by remember { mutableStateOf(false) }
    if (unavailableHistoryPlaylist) AlertDialog(
        onDismissRequest = { unavailableHistoryPlaylist = false },
        title = { Text(stringResource(R.string.playlist_unavailable)) },
        text = { Text(stringResource(R.string.history_playlist_unavailable_description)) },
        confirmButton = { TextButton(onClick = { unavailableHistoryPlaylist = false }) { Text(stringResource(R.string.ok)) } },
    )
    var focusedSearchFilter by remember { mutableStateOf<LibraryFilter?>(null) }
    val selectedVideoIds = remember(selectedFilter) { mutableStateListOf<String>() }
    val selectedHistoryVideoIds = selectedVideoIds.toHashSet()
    val selectedPlaylistIds = remember(selectedFilter) { mutableStateListOf<String>() }
    val selectionMode = if (selectedFilter == LibraryFilter.Playlists) selectedPlaylistIds.isNotEmpty()
        else selectedVideoIds.isNotEmpty()
    val filters = LibraryFilter.entries
    val pagerState = rememberPagerState(
        initialPage = filters.indexOf(selectedFilter).coerceAtLeast(0),
        pageCount = { filters.size },
    )
    val filterListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val activeFilter by rememberUpdatedState(selectedFilter)
    var userPaging by remember { mutableStateOf(false) }
    val matchingPlaylists = remember(playlists, playlistQuery) {
        playlistsMatchingQuery(playlists, playlistQuery)
    }
    val recentFirst = remember(matchingPlaylists, recentPlaylists, playlistQuery) {
        if (playlistQuery.isNotBlank() || recentPlaylists.isEmpty()) emptyList<PlaylistUiModel>() to matchingPlaylists
        else {
            val locals = matchingPlaylists.associateBy { it.id }
            val recent = recentPlaylists.mapNotNull { locals[it.id] }.distinctBy { it.id }.take(5)
            val ids = recent.mapTo(hashSetOf()) { it.id }
            recent to matchingPlaylists.filterNot { it.id in ids }
        }
    }
    // Progress changes several times per second, but membership/order change only when a job is
    // added or removed. Key the expensive library scan/sort to that compact stable projection so
    // an active progress bar does not rebuild the complete Download list on every tick.
    val downloadSortKeys = remember(downloads) {
        downloads.mapValues { (_, download) -> download.preparedAtMs ?: 0L }
    }
    val downloadVideos = remember(videos, downloadSortKeys) {
        val downloadIds = downloadSortKeys.keys
        videos.asSequence()
            .filter { it.isDownloaded || it.id in downloadIds }
            .sortedWith(
                compareByDescending<VideoUiModel> { downloadSortKeys[it.id] ?: 0L }
                    .thenBy { it.title.lowercase() }
                    .thenBy(VideoUiModel::id),
            )
            .toList()
    }

    LaunchedEffect(playlists, videos, downloadVideos, selectedFilter) {
        if (selectedPlaylistIds.isNotEmpty()) selectedPlaylistIds.retainAll(playlists.mapTo(hashSetOf()) { it.id })
        if (selectedVideoIds.isNotEmpty()) {
            val available = if (selectedFilter == LibraryFilter.Downloads) downloadVideos else videosForLibraryFilter(videos, selectedFilter)
            selectedVideoIds.retainAll(available.mapTo(hashSetOf()) { it.id })
        }
    }
    LaunchedEffect(selectionMode) {
        if (!selectionMode) { confirmRemoval = false; showExportSheet = false }
    }

    fun leaveSelectionMode() {
        selectedVideoIds.clear()
        selectedPlaylistIds.clear()
    }

    val exportDirectoryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { directoryUri ->
        val mediaType = pendingExportMediaType
        pendingExportMediaType = null
        if (directoryUri != null && mediaType != null && selectedVideoIds.isNotEmpty()) {
            onExportDownloads(selectedVideoIds.toList(), mediaType, directoryUri)
            leaveSelectionMode()
        }
    }

    LaunchedEffect(pagerState.interactionSource) {
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) userPaging = true
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }
            .distinctUntilChanged()
            .collect { (scrolling, page) ->
                if (!scrolling && userPaging) {
                    userPaging = false
                    filters.getOrNull(page)?.let { filter ->
                    if (filter != activeFilter) {
                        keyboardController?.hide()
                        focusManager.clearFocus(force = true)
                        focusedSearchFilter = null
                        onSelectedFilterChange(filter)
                        leaveSelectionMode()
                    }
                    }
                }
            }
    }
    LaunchedEffect(selectedFilter) {
        val page = filters.indexOf(selectedFilter)
        if (page >= 0) {
            snapshotFlow { filterListState.layoutInfo.totalItemsCount }.first { it > 0 }
            val layout = filterListState.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.index == page }
            if (item == null) filterListState.animateScrollToItem(page)
            else if (item.offset < layout.viewportStartOffset) filterListState.animateScrollBy((item.offset - layout.viewportStartOffset).toFloat())
            else if (item.offset + item.size > layout.viewportEndOffset) filterListState.animateScrollBy((item.offset + item.size - layout.viewportEndOffset).toFloat())
        }
    }
    LaunchedEffect(selectedFilter, downloadFocusVideoId) {
        val page = filters.indexOf(selectedFilter)
        if (selectedFilter !in setOf(LibraryFilter.History, LibraryFilter.Playlists, LibraryFilter.Downloads)) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            focusedSearchFilter = null
        }
        if (page >= 0 && page != pagerState.currentPage) {
            userPaging = false
            if (downloadFocusVideoId != null) pagerState.scrollToPage(page)
            else pagerState.animateScrollToPage(page)
        }
    }
    PageBackHandler(enabled = focusedSearchFilter != null) {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        focusedSearchFilter = null
    }
    PageBackHandler(enabled = selectionMode) { leaveSelectionMode() }
    val searchHeaderScrollConnection = remember(focusManager, keyboardController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    available.y > 0f &&
                    focusedSearchFilter != null
                ) {
                    keyboardController?.hide()
                    focusManager.clearFocus(force = true)
                    focusedSearchFilter = null
                }
                return Offset.Zero
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        val highlight = rememberTabHighlight()
        LazyRow(
            state = filterListState,
            modifier = highlight.strip(Modifier.fillMaxWidth().testTag("library-filter-strip"), pagerState, filters),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp,
                vertical = 10.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                items = filters,
                key = { _, filter -> filter.name },
            ) { page, filter ->
                AdaptiveFilterChip(
                    highlight = highlight, tabKey = filter,
                    selected = selectedFilter == filter,
                    onClick = {
                        userPaging = false
                        onSelectedFilterChange(filter)
                        leaveSelectionMode()
                    },
                    modifier = Modifier.testTag("library-filter-${filter.name.lowercase()}"),
                    leadingIcon = { Icon(if (filter == LibraryFilter.WatchLater && LocalMusicPresentation.current) watchLaterIcon(true) else filter.icon, contentDescription = null) },
                    label = { Text(com.futo.platformplayer.compose.ui.sourceStringResource(filter.labelRes)) },
                )
            }
        }

        Column(Modifier.weight(1f)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth().weight(1f)
                    .testTag("library-filter-pager"),
                // Adjacent pages each contain their own thumbnail-heavy LazyColumn. Pager keeps
                // the drag target alive while swiping; precomposing another full page only wastes
                // tablet GPU/bitmap work when the user is not swiping.
                beyondViewportPageCount = 0,
                key = { filters[it].name },
            ) { page ->
                val pageFilter = filters[page]
                val unfilteredPageVideos = remember(
                    videos,
                    pageFilter,
                    downloadVideos,
                ) {
                    if (pageFilter == LibraryFilter.Downloads) downloadVideos
                    else videosForLibraryFilter(videos, pageFilter)
                }
                val musicFilteredPageVideos = remember(unfilteredPageVideos, pageFilter, historyMusicFilter, downloadsMusicFilter) {
                    when (pageFilter) {
                        LibraryFilter.History -> videosForHistoryMusicFilter(unfilteredPageVideos, historyMusicFilter)
                        LibraryFilter.Downloads -> videosForHistoryMusicFilter(unfilteredPageVideos, downloadsMusicFilter)
                        else -> unfilteredPageVideos
                    }
                }
                val unknownHistoryIds = remember(unfilteredPageVideos, pageFilter, historyQuery) {
                    if (pageFilter == LibraryFilter.History) videosMatchingLibraryQuery(unfilteredPageVideos, historyQuery)
                        .filter { it.sourceId.equals("youtube", true) && it.isMusic == null }.map(VideoUiModel::id)
                    else emptyList()
                }
                val pageQuery = when (pageFilter) {
                    LibraryFilter.History -> historyQuery
                    LibraryFilter.Downloads -> downloadsQuery
                    else -> ""
                }
                val pageVideos = remember(musicFilteredPageVideos, pageQuery) {
                    videosMatchingLibraryQuery(musicFilteredPageVideos, pageQuery)
                }
                val isSelectedPage = pageFilter == selectedFilter
                val groupedHistory = pageFilter == LibraryFilter.History && groupHistoryByPlaylist
                val collectionGrouping = when (pageFilter) {
                    LibraryFilter.Downloads -> downloadsGrouping
                    LibraryFilter.WatchLater -> watchLaterGrouping
                    else -> LibraryGrouping.None
                }
                val grouped = groupedHistory || collectionGrouping != LibraryGrouping.None
                val indexInput = remember(unfilteredPageVideos, pageVideos, collectionGrouping, if (groupedHistory) null else playlists) { Any() }
                val indexed by produceState<Pair<Any, HistoryPlaylistIndex>?>(null, indexInput, grouped) {
                    if (grouped && value?.first !== indexInput) {
                        value = withContext(Dispatchers.Default) {
                            val context = coroutineContext
                            indexInput to if (groupedHistory) indexHistoryPlaylists(unfilteredPageVideos,
                                pageVideos.mapTo(hashSetOf(), VideoUiModel::id)) { context.ensureActive() }
                            else indexLibraryCollection(pageVideos, playlists, collectionGrouping) { context.ensureActive() }
                        }
                    }
                }
                val expandedGroups = if (groupedHistory) expandedHistoryGroups else expandedCollectionGroups
                fun updateExpandedGroups(keys: List<String>) {
                    if (groupedHistory) expandedHistoryGroups = keys else expandedCollectionGroups = keys
                }
                val pageEntries = remember(indexed, indexInput, pageVideos, grouped, expandedGroups) {
                    if (grouped && indexed?.first === indexInput)
                        indexed!!.second.entries(expandedGroups.toSet())
                    else historyVideoEntries(pageVideos)
                }
                val pageListState = rememberContentListState()
                val listState = if (pageFilter == LibraryFilter.Playlists) {
                    playlistListState
                } else {
                    pageListState
                }
                LaunchedEffect(focusedSearchFilter, pageFilter) {
                    if (focusedSearchFilter == pageFilter) {
                        delay(120L)
                        listState.animateScrollToItem(1)
                    }
                }
                LaunchedEffect(
                    downloadFocusVideoId,
                    pageFilter,
                    pageVideos,
                    pageEntries,
                    isSelectedPage,
                ) {
                    if (
                        pageFilter == LibraryFilter.Downloads &&
                        isSelectedPage &&
                        downloadFocusVideoId != null
                    ) {
                        if (downloadsQuery.isNotEmpty() || downloadsMusicFilter != HistoryMusicFilter.All) {
                            downloadsQuery = ""; downloadsMusicFilter = HistoryMusicFilter.All
                            return@LaunchedEffect
                        }
                        if (grouped && indexed?.first !== indexInput) return@LaunchedEffect
                        val folder = pageEntries.filterIsInstance<HistoryListEntry.Folder>().firstOrNull { folder ->
                            folder.videos.any { it.id == downloadFocusVideoId }
                        }
                        if (folder != null && !folder.expanded) {
                            updateExpandedGroups(expandedGroups + folder.key)
                            return@LaunchedEffect
                        }
                        val itemIndex = pageEntries.indexOfFirst { it is HistoryListEntry.Video && it.video.id == downloadFocusVideoId }
                            .takeIf { it >= 0 }?.plus(DOWNLOAD_LIST_CONTENT_START_INDEX)
                        if (itemIndex != null) {
                            listState.scrollToItem(itemIndex)
                            onDownloadFocusConsumed()
                        } else if (pageVideos.isNotEmpty()) {
                            listState.scrollToItem(DOWNLOAD_LIST_CONTENT_START_INDEX)
                            onDownloadFocusConsumed()
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(searchHeaderScrollConnection)
                        .testTag(
                            if (isSelectedPage) "library-list"
                            else "library-list-${pageFilter.name.lowercase()}",
                        ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        top = 6.dp,
                        end = 16.dp,
                        bottom = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .testTag("library-section-header-${pageFilter.name.lowercase()}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(com.futo.platformplayer.compose.ui.sourceStringResource(pageFilter.labelRes), style = MaterialTheme.typography.titleLarge)
                    if (pageFilter in setOf(LibraryFilter.Downloads, LibraryFilter.Playlists, LibraryFilter.WatchLater)) {
                        val count = if (pageFilter == LibraryFilter.Playlists) matchingPlaylists.size else pageVideos.size
                        Text(count.toString(), style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("library-count-${pageFilter.name.lowercase()}"))
                    }
                    if (pageFilter in setOf(LibraryFilter.Downloads, LibraryFilter.WatchLater)) IconButton(onClick = {
                        pendingGrouping = collectionGrouping; groupingDialog = pageFilter
                    }, modifier = Modifier.testTag("library-group-settings-${pageFilter.name.lowercase()}")) {
                        Icon(Icons.Outlined.FolderCopy, stringResource(R.string.library_group_settings),
                            tint = if (collectionGrouping != LibraryGrouping.None) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (pageFilter == LibraryFilter.History) IconButton(onClick = { showHistoryGrouping = true },
                    modifier = Modifier.testTag("history-group-settings")) {
                    Icon(Icons.Outlined.FolderCopy, stringResource(R.string.history_group_settings),
                        tint = if (groupHistoryByPlaylist) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!selectionMode && pageFilter == LibraryFilter.Downloads && pageVideos.isNotEmpty()) {
                    AdaptiveButton(
                        onClick = { onPlayDownloads(pageVideos.map(VideoUiModel::id)) },
                        modifier = Modifier.testTag("downloads-play-all"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = if (compactLayout) stringResource(R.string.play_all) else null)
                        if (!compactLayout) Text(stringResource(R.string.play_all))
                    }
                }
            }
        }
        if (pageFilter !in setOf(LibraryFilter.History, LibraryFilter.Downloads, LibraryFilter.Playlists, LibraryFilter.WatchLater)) item {
            if (compactLayout) {
                val count = if (pageFilter == LibraryFilter.Playlists) playlists.size else musicFilteredPageVideos.size
                Text(pluralStringResource(if (pageFilter == LibraryFilter.Playlists) R.plurals.playlist_count else R.plurals.video_count, count, count),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else LibrarySummary(
                filter = pageFilter,
                videos = musicFilteredPageVideos,
                playlistCount = playlists.size,
            )
        }
        if (pageFilter in setOf(LibraryFilter.History, LibraryFilter.Playlists, LibraryFilter.Downloads)) {
            stickyHeader(key = "library-search-${pageFilter.name}") {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
                LibrarySearchField(
                    query = when (pageFilter) { LibraryFilter.History -> historyQuery; LibraryFilter.Downloads -> downloadsQuery; else -> playlistQuery },
                    onQueryChange = { value ->
                        if (pageFilter == LibraryFilter.History) {
                            historyQuery = value
                        }
                        else if (pageFilter == LibraryFilter.Downloads) downloadsQuery = value else playlistQuery = value
                    },
                    labelRes = if (pageFilter == LibraryFilter.History) {
                        R.string.search_watched_history
                    } else if (pageFilter == LibraryFilter.Downloads) R.string.search_downloads else {
                        R.string.search_playlists
                    },
                    testTag = if (pageFilter == LibraryFilter.History) {
                        "history-search"
                    } else if (pageFilter == LibraryFilter.Downloads) "downloads-search" else {
                        "playlist-search"
                    },
                    onFocusChange = { focused ->
                        focusedSearchFilter = if (focused) pageFilter
                        else focusedSearchFilter.takeUnless { it == pageFilter }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(vertical = 6.dp),
                )
                if (pageFilter in setOf(LibraryFilter.History, LibraryFilter.Downloads)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HistoryMusicFilter.entries.forEach { musicFilter ->
                            AdaptiveFilterChip(
                                selected = (if (pageFilter == LibraryFilter.Downloads) downloadsMusicFilter else historyMusicFilter) == musicFilter,
                                onClick = {
                                    if (pageFilter == LibraryFilter.Downloads) downloadsMusicFilter = musicFilter else historyMusicFilter = musicFilter
                                    leaveSelectionMode()
                                },
                                label = { Text(stringResource(musicFilter.labelRes)) },
                                modifier = Modifier.testTag("${if (pageFilter == LibraryFilter.Downloads) "downloads" else "history"}-music-${musicFilter.name.lowercase()}"),
                            )
                        }
                    }
                }
                }
            }
        }
        if (pageFilter == LibraryFilter.Playlists) {
            fun androidx.compose.foundation.lazy.LazyListScope.playlistRows(rows: List<PlaylistUiModel>) {
                items(
                    items = rows,
                    key = PlaylistUiModel::id,
                    contentType = { "playlist" },
                ) { playlist ->
                    PlaylistRow(
                        playlist = playlist,
                        shuffled = playlist.id in shuffledPlaylistIds,
                        onShuffleChange = if (selectionMode) null else { enabled -> onPlaylistShuffleChange(playlist.id, enabled) },
                        selected = playlist.id in selectedPlaylistIds,
                        onClick = {
                            if (selectionMode) {
                                if (playlist.id in selectedPlaylistIds) {
                                    selectedPlaylistIds.remove(playlist.id)
                                } else {
                                    selectedPlaylistIds.add(playlist.id)
                                }
                                if (selectedPlaylistIds.isEmpty()) leaveSelectionMode()
                            } else {
                                onPlaylistClick(playlist)
                            }
                        },
                        onLongClick = {
                            if (playlist.id !in selectedPlaylistIds) {
                                selectedPlaylistIds.add(playlist.id)
                            }
                        },
                        onRename = if (selectionMode) null else {
                            { renamingPlaylistId = playlist.id }
                        },
                    )
                }
            }
            if (recentFirst.first.isNotEmpty()) {
                item("recent-playlists-heading") { Text(stringResource(R.string.library_recent_playlists), style = MaterialTheme.typography.titleMedium) }
                playlistRows(recentFirst.first)
                if (recentFirst.second.isNotEmpty()) item("other-playlists-heading") {
                    Text(stringResource(R.string.playlists), style = MaterialTheme.typography.titleMedium)
                }
            }
            playlistRows(recentFirst.second)
        } else {
            itemsIndexed(
                items = pageEntries,
                key = { _, entry -> entry.key },
                contentType = { _, entry -> if (entry is HistoryListEntry.Folder) "history-folder" else "video" },
            ) { index, entry ->
                if (entry is HistoryListEntry.Folder) {
                    HistoryPlaylistFolderCard(entry,
                        selected = selectionMode && entry.videos.all { it.id in selectedHistoryVideoIds },
                        onToggle = {
                            updateExpandedGroups(if (entry.key in expandedGroups)
                                expandedGroups - entry.key else (expandedGroups + entry.key).takeLast(128))
                        },
                        onLongClick = {
                            if (pageFilter != LibraryFilter.WatchLater) {
                                val selected = selectedVideoIds.toHashSet()
                                selectedVideoIds.addAll(entry.videos.map(VideoUiModel::id).filterNot(selected::contains))
                            }
                            if (entry.key !in expandedGroups)
                                updateExpandedGroups((expandedGroups + entry.key).takeLast(128))
                        },
                        onOpenPlaylist = {
                            if (selectionMode) {
                                val ids = entry.videos.map(VideoUiModel::id)
                                if (ids.all { it in selectedVideoIds }) selectedVideoIds.removeAll(ids.toSet())
                                else selectedVideoIds.addAll(ids.filterNot { it in selectedVideoIds })
                                if (selectedVideoIds.isEmpty()) leaveSelectionMode()
                            } else {
                                val playlist = historyOriginPlaylist(entry.origin, playlists, sources)
                                if (playlist == null) unavailableHistoryPlaylist = true else onPlaylistClick(playlist)
                            }
                        },
                        modifier = Modifier.animateItem(),
                    )
                    return@itemsIndexed
                }
                val videoEntry = entry as HistoryListEntry.Video
                val video = videoEntry.video
                val watchedMetadata = if (
                    pageFilter == LibraryFilter.History && video.lastWatchedAt > 0L
                ) {
                    val displayNow = com.futo.platformplayer.compose.ui.LocalDisplayClock.current.value
                    val relativeTime = remember(video.lastWatchedAt, displayNow) {
                        DateUtils.getRelativeTimeSpanString(
                            video.lastWatchedAt,
                            displayNow,
                            DateUtils.MINUTE_IN_MILLIS,
                            DateUtils.FORMAT_ABBREV_RELATIVE,
                        ).toString()
                    }
                    stringResource(R.string.watched_relative, relativeTime)
                } else {
                    video.metadata
                }
                Box(if (grouped) Modifier.animateItem() else Modifier) {
                VideoCard(
                    video = video,
                    index = index,
                    download = downloads[video.id],
                    metadataText = watchedMetadata,
                    selectionMode = selectionMode && pageFilter in setOf(
                        LibraryFilter.History, LibraryFilter.Downloads,
                    ),
                    selected = pageFilter in setOf(
                        LibraryFilter.History,
                        LibraryFilter.Downloads,
                    ) && video.id in selectedVideoIds,
                    containerColor = if (videoEntry.grouped) MaterialTheme.colorScheme.surfaceContainerHigh else null,
                    showProgress = pageFilter == LibraryFilter.History,
                    // Download progress invalidates active rows frequently. Per-item entrance
                    // layers on newly visible cards turn a fast fling into repeated GPU work.
                    animateEntrance = !grouped && pageFilter != LibraryFilter.Downloads &&
                        !listState.isScrollInProgress,
                    onClick = {
                        if (
                            pageFilter in setOf(LibraryFilter.History, LibraryFilter.Downloads) &&
                            selectionMode
                        ) {
                            if (video.id in selectedVideoIds) selectedVideoIds.remove(video.id)
                            else selectedVideoIds.add(video.id)
                            if (selectedVideoIds.isEmpty()) leaveSelectionMode()
                        } else {
                            onVideoClick(video)
                        }
                    },
                    onLongClick = {
                        if (pageFilter in setOf(LibraryFilter.History, LibraryFilter.Downloads)) {
                            if (video.id !in selectedVideoIds) selectedVideoIds.add(video.id)
                        } else {
                            onVideoLongClick(video)
                        }
                    },
                )
                }
            }
        }
        if (
            (pageFilter == LibraryFilter.Playlists && playlists.isEmpty()) ||
            (pageFilter != LibraryFilter.Playlists &&
                pageVideos.isEmpty() &&
                !(pageQuery.isNotBlank() || (pageFilter == LibraryFilter.History && historyMusicFilter != HistoryMusicFilter.All) ||
                    (pageFilter == LibraryFilter.Downloads && downloadsMusicFilter != HistoryMusicFilter.All)))
        ) {
            item {
                Text(
                    stringResource(R.string.nothing_here_yet),
                    modifier = Modifier.padding(vertical = 32.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (
            pageFilter in setOf(LibraryFilter.History, LibraryFilter.Downloads) &&
            (pageQuery.isNotBlank() || (pageFilter == LibraryFilter.History && historyMusicFilter != HistoryMusicFilter.All) ||
                (pageFilter == LibraryFilter.Downloads && downloadsMusicFilter != HistoryMusicFilter.All)) &&
            unfilteredPageVideos.isNotEmpty() &&
            pageVideos.isEmpty()
        ) {
            item(key = "no-history-search-results") {
                Text(
                    stringResource(R.string.no_matches),
                    modifier = Modifier.padding(vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (
            pageFilter == LibraryFilter.Playlists &&
            playlists.isNotEmpty() &&
            matchingPlaylists.isEmpty()
        ) {
            item(key = "no-playlist-search-results") {
                Text(
                    stringResource(R.string.no_playlists_found),
                    modifier = Modifier.padding(vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
                }
            }

            if (
                selectedFilter in setOf(
                    LibraryFilter.History,
                    LibraryFilter.Downloads,
                    LibraryFilter.Playlists,
                ) &&
                selectionMode
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(
                            when (selectedFilter) {
                                LibraryFilter.History -> "history-selection-bar"
                                LibraryFilter.Downloads -> "downloads-selection-bar"
                                else -> "playlists-selection-bar"
                            },
                        ),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 3.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val selectedCount = if (selectedFilter == LibraryFilter.Playlists) {
                            selectedPlaylistIds.size
                        } else {
                            selectedVideoIds.size
                        }
                        Text(
                            selectedCount.toString(),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        SelectionTooltip(stringResource(R.string.cancel)) {
                            IconButton(onClick = ::leaveSelectionMode, modifier = Modifier.testTag("library-selection-cancel")) {
                                Icon(Icons.Outlined.Close, stringResource(R.string.cancel))
                            }
                        }
                        if (
                            selectedFilter == LibraryFilter.Downloads &&
                            selectedVideoIds.size == 1
                        ) {
                            SelectionTooltip(stringResource(R.string.play_from_here)) {
                                IconButton(
                                    onClick = {
                                        onPlayDownloadsFrom(
                                            downloadVideos.map(VideoUiModel::id),
                                            selectedVideoIds.single(),
                                        )
                                        leaveSelectionMode()
                                    },
                                    modifier = Modifier.testTag("downloads-play-from-here"),
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.play_from_here),
                                    )
                                }
                            }
                        }
                        if (selectedFilter in setOf(LibraryFilter.History, LibraryFilter.Downloads)) {
                            SelectionTooltip(stringResource(R.string.enqueue)) {
                                IconButton(
                                    onClick = {
                                        onQueueSelection(selectedVideoIds.toList())
                                        leaveSelectionMode()
                                    },
                                    enabled = selectedVideoIds.isNotEmpty(),
                                    modifier = Modifier.testTag(
                                        if (selectedFilter == LibraryFilter.Downloads) {
                                            "downloads-enqueue"
                                        } else {
                                            "history-enqueue"
                                        },
                                    ),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.PlaylistPlay,
                                        contentDescription = stringResource(R.string.enqueue),
                                    )
                                }
                            }
                        }
                        if (selectedFilter == LibraryFilter.History) {
                            SelectionTooltip(stringResource(R.string.add_to_playlist)) {
                                IconButton(
                                    onClick = { onAddSelectionToPlaylist(selectedVideoIds.toList()) },
                                    enabled = selectedVideoIds.isNotEmpty(),
                                    modifier = Modifier.testTag("history-add-to-playlist"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.PlaylistAdd,
                                        contentDescription = stringResource(R.string.add_to_playlist),
                                    )
                                }
                            }
                        } else if (selectedFilter == LibraryFilter.Downloads) {
                            IconButton(
                                onClick = { showExportSheet = true },
                                enabled = selectedVideoIds.isNotEmpty(),
                                modifier = Modifier.testTag("downloads-export"),
                            ) {
                                Icon(
                                    Icons.Outlined.FileUpload,
                                    contentDescription = stringResource(R.string.export),
                                )
                            }
                        }
                        SelectionTooltip(stringResource(R.string.remove)) {
                            IconButton(
                                onClick = { confirmRemoval = true },
                                enabled = if (selectedFilter == LibraryFilter.Playlists) {
                                    selectedPlaylistIds.isNotEmpty()
                                } else {
                                    selectedVideoIds.isNotEmpty()
                                },
                                modifier = Modifier.testTag(
                                    when (selectedFilter) {
                                        LibraryFilter.History -> "history-remove"
                                        LibraryFilter.Downloads -> "downloads-remove"
                                        else -> "playlists-remove"
                                    },
                                ),
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.remove),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmRemoval) {
        AlertDialog(
            onDismissRequest = { confirmRemoval = false },
            title = {
                Text(
                    stringResource(
                        when (selectedFilter) {
                            LibraryFilter.Downloads -> R.string.remove_downloads_title
                            LibraryFilter.Playlists -> R.string.remove_playlists_title
                            else -> R.string.remove_from_history_title
                        },
                    ),
                )
            },
            text = {
                Text(
                    stringResource(
                        when (selectedFilter) {
                            LibraryFilter.Downloads -> R.string.remove_downloads_body
                            LibraryFilter.Playlists -> R.string.remove_playlists_body
                            else -> R.string.remove_from_history_body
                        },
                    ),
                )
            },
            confirmButton = {
                AdaptiveButton(
                    onClick = {
                        if (selectedFilter == LibraryFilter.Downloads) {
                            onRemoveDownloads(selectedVideoIds.toList())
                        } else if (selectedFilter == LibraryFilter.Playlists) {
                            onRemovePlaylists(selectedPlaylistIds.toList())
                        } else {
                            onRemoveSelectionFromHistory(selectedVideoIds.toList())
                        }
                        confirmRemoval = false
                        leaveSelectionMode()
                    },
                ) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoval = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (showExportSheet) {
        val availability = downloadExportAvailability(selectedVideoIds, downloads)
        DownloadExportSheet(
            availability = availability,
            onDismiss = { showExportSheet = false },
            onChoose = { mediaType ->
                showExportSheet = false
                pendingExportMediaType = mediaType
                exportDirectoryLauncher.launch(null)
            },
        )
    }
    playlists.firstOrNull { it.id == renamingPlaylistId }?.let { playlist ->
        RenamePlaylistDialog(
            playlist = playlist,
            existingPlaylistTitles = playlists.map(PlaylistUiModel::title),
            onDismiss = { renamingPlaylistId = null },
            onRename = { title -> onRenamePlaylist(playlist.id, title) },
        )
    }
}

@Composable
private fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    @StringRes labelRes: Int,
    testTag: String,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    GrayjoySearchField(
        value = query,
        shape = SearchFieldShape,
        onValueChange = { onQueryChange(it.take(100)) },
        modifier = modifier
            .onFocusChanged { onFocusChange(it.isFocused) }
            .testTag(testTag),
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.clear_search),
                    )
                }
            }
        } else null,
        label = { Text(stringResource(labelRes)) },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionTooltip(label: String, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        content = content,
    )
}

private const val LIBRARY_SEARCH_FOCUSED_SCROLL_INDEX = 1

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DownloadExportSheet(
    availability: DownloadExportAvailability,
    onDismiss: () -> Unit,
    onChoose: (DownloadMediaType) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        contentWindowInsets = { grayjoySheetInsets() },
    ) {
        Column(
            modifier = Modifier.padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.export_downloads),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            ExportMediaTypeRow(
                title = stringResource(R.string.export_video),
                unavailableMessage = stringResource(R.string.export_video_unavailable),
                enabled = availability.canExportVideo,
                tag = "export-downloads-video",
                onClick = { onChoose(DownloadMediaType.Video) },
            )
            ExportMediaTypeRow(
                title = stringResource(R.string.export_audio),
                unavailableMessage = stringResource(R.string.export_audio_unavailable),
                enabled = availability.canExportAudio,
                tag = "export-downloads-audio",
                onClick = { onChoose(DownloadMediaType.Audio) },
            )
        }
    }
}

@Composable
private fun ExportMediaTypeRow(
    title: String,
    unavailableMessage: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                if (enabled) stringResource(R.string.choose_export_folder) else unavailableMessage,
            )
        },
        leadingContent = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        colors = androidx.compose.material3.ListItemDefaults.colors(
            headlineColor = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
            supportingColor = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
            leadingIconColor = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
        ),
    )
}


@Composable
private fun LibrarySummary(
    filter: LibraryFilter,
    videos: List<VideoUiModel>,
    playlistCount: Int,
) {
    val supportingText = when (filter) {
        LibraryFilter.WatchLater -> pluralStringResource(
            R.plurals.videos_queued, videos.size, videos.size,
        )
        LibraryFilter.Playlists -> pluralStringResource(
            R.plurals.local_collections, playlistCount, playlistCount,
        )
        LibraryFilter.Downloads -> pluralStringResource(
            R.plurals.videos_offline, videos.size, videos.size,
        )
        LibraryFilter.History -> pluralStringResource(
            R.plurals.watched_videos_on_device, videos.size, videos.size,
        )
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library-summary-${filter.name.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                filter.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(filter.labelRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    supportingText,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
