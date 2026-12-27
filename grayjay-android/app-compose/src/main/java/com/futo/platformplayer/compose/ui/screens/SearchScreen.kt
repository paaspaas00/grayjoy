package com.futo.platformplayer.compose.ui.screens

import com.futo.platformplayer.compose.onboarding.helpAnchor
import com.futo.platformplayer.compose.onboarding.HelpButton
import com.futo.platformplayer.compose.onboarding.LocalHelpGuide
import com.futo.platformplayer.compose.onboarding.HelpTopic
import com.futo.platformplayer.compose.ui.sourceStringResource

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.NorthWest
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import com.futo.platformplayer.compose.ui.sourcePluralStringResource as pluralStringResource
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.ChannelUiModel
import com.futo.platformplayer.compose.ui.PlaylistUiModel
import com.futo.platformplayer.compose.ui.SearchUiState
import com.futo.platformplayer.compose.ui.SearchContentType
import com.futo.platformplayer.compose.ui.SourceAvailability
import com.futo.platformplayer.compose.ui.SourceUiModel
import com.futo.platformplayer.compose.ui.VideoUiModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    search: SearchUiState,
    sources: List<SourceUiModel>,
    filterSelections: Map<String, Map<String, String>> = emptyMap(),
    onFilterSelectionChange: (String, String, String) -> Unit = { _, _, _ -> },
    onQueryChange: (String) -> Unit,
    onSubmit: (String, SearchContentType, Set<String>) -> Unit,
    onLoadMore: () -> Unit,
    onVideoClick: (VideoUiModel) -> Unit,
    onVideoLongClick: (VideoUiModel) -> Unit,
    onChannelClick: (ChannelUiModel) -> Unit,
    onPlaylistClick: (PlaylistUiModel) -> Unit,
    onPlayAll: (List<String>) -> Unit = {},
    shuffledPlaylistIds: Set<String> = emptySet(),
    onPlaylistShuffleChange: (String, Boolean) -> Unit = { _, _ -> },
    autoFocus: Boolean = false,
    onAutoFocusConsumed: () -> Unit = {},
    showNavigationMenuButton: Boolean = false,
    onNavigationMenuClick: () -> Unit = {},
) {
    val listState = rememberContentListState()
    val resultVideos = remember(search.videos) { search.videos.distinctBy(VideoUiModel::id) }
    val resultChannels = remember(search.channels) { search.channels.distinctBy(ChannelUiModel::id) }
    val resultPlaylists = remember(search.playlists) { search.playlists.distinctBy(PlaylistUiModel::id) }
    val compactLayout = compactUi()
    val leanSearch = compactLayout && com.futo.platformplayer.compose.rememberDevicePerformanceProfile().isLowEnd
    val suggestions = remember(search.suggestions) { uniqueSearchSuggestions(search.suggestions) }
    var typeName by rememberSaveable { mutableStateOf(SearchContentType.Videos.name) }
    val help = LocalHelpGuide.current
    var appliedGuideSession by rememberSaveable { mutableStateOf(-1) }
    LaunchedEffect(help?.session) {
        if (help?.topic != null && appliedGuideSession != help.session) {
            appliedGuideSession = help.session
            typeName = SearchContentType.Videos.name
        }
    }
    var selectedSourceIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var previousActiveSourceIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var sourcesInitialized by rememberSaveable { mutableStateOf(false) }
    var showSourcePicker by rememberSaveable { mutableStateOf(false) }
    var showFilterPicker by rememberSaveable { mutableStateOf(false) }
    val type = com.futo.platformplayer.compose.ui.restoredEnumValue(typeName, SearchContentType.Videos)
    val activeSources = sources.filter {
        it.isEnabled && it.availability != SourceAvailability.MissingPlugin
    }
    val selectedSources = selectedSourceIds.toSet().intersect(activeSources.map(SourceUiModel::id).toSet())
    val filterSources = activeSources.filter { source ->
        source.id in selectedSources && source.filterGroups.any { "search" in it.scopes }
    }
    val activeFilterLabels = filterSources.flatMap { source ->
        source.filterGroups
            .asSequence()
            .filter { "search" in it.scopes }
            .mapNotNull { group ->
                val selectedValue = filterSelections[source.id]?.get(group.id)
                    ?: group.defaultValue
                if (selectedValue == group.defaultValue) null
                else group.options.firstOrNull { it.value == selectedValue }?.label
            }
            .toList()
    }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val leaveSearch: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    var queryFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = search.query,
                selection = TextRange(search.query.length),
            ),
        )
    }
    val panelMotion = com.futo.platformplayer.compose.ui.resultPanelMotion(type.ordinal)
    val resultCount = when (type) {
        SearchContentType.Creators -> resultChannels.size
        SearchContentType.Playlists -> resultPlaylists.size
        SearchContentType.Videos -> resultVideos.size
    }
    val showingResults = search.isLoading || search.hasSearched || search.errorMessage != null
    LaunchedEffect(help?.session, search.hasSearched, search.isLoading, type, resultChannels) {
        if (help?.topic == HelpTopic.Follow && search.hasSearched && !search.isLoading) {
            if (type == SearchContentType.Creators && resultChannels.isNotEmpty()) help.reached("channel-result")
            else if (help.step == 0) help.reached("search-filter-creators")
        }
    }
    val playableResultIds = remember(resultVideos) {
        val now = System.currentTimeMillis()
        resultVideos.filter { it.isAvailable && it.scheduledStartAtMs <= now }.map(VideoUiModel::id).distinct()
    }
    RequestNextPageEffect(
        listState = listState,
        canLoadMore = showingResults && search.hasMore && !search.isLoading && !search.isLoadingMore,
        onLoadMore = onLoadMore,
    )
    val submit: (String) -> Unit = { value ->
        value.trim().takeIf(String::isNotEmpty)?.let { query ->
            onSubmit(query, type, selectedSources)
            keyboardController?.hide()
        }
    }
    val appendSuggestion: (String) -> Unit = { suggestion ->
        val currentQuery = search.query.trimEnd()
        val suggestionText = suggestion.trim()
        val appendedQuery = when {
            currentQuery.isEmpty() -> suggestionText
            suggestionText.startsWith(currentQuery, ignoreCase = true) ->
                currentQuery + suggestionText.drop(currentQuery.length)
            else -> "$currentQuery $suggestionText"
        }
        queryFieldValue = TextFieldValue(
            text = appendedQuery,
            selection = TextRange(appendedQuery.length),
        )
        onQueryChange(appendedQuery)
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focusRequester.requestFocus()
            keyboardController?.show()
            onAutoFocusConsumed()
        }
    }

    LaunchedEffect(search.query) {
        if (queryFieldValue.text != search.query) {
            queryFieldValue = TextFieldValue(
                text = search.query,
                selection = TextRange(search.query.length),
            )
        }
    }

    LaunchedEffect(activeSources.map(SourceUiModel::id)) {
        val activeIds = activeSources.map(SourceUiModel::id)
        selectedSourceIds = reconcileSearchSourceSelection(
            selectedIds = selectedSourceIds,
            previousActiveIds = previousActiveSourceIds,
            activeIds = activeIds,
            initialized = sourcesInitialized,
        )
        previousActiveSourceIds = activeIds
        sourcesInitialized = true
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.testTag("search-results"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(if (compactLayout) 12.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compactLayout) 8.dp else 12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            if (showNavigationMenuButton) {
                IconButton(
                    onClick = onNavigationMenuClick,
                    modifier = Modifier.testTag("search-navigation-menu"),
                ) {
                    Icon(
                        Icons.Outlined.Menu,
                        contentDescription = stringResource(R.string.open_navigation_menu),
                    )
                }
            }
            GrayjoySearchField(
                value = queryFieldValue,
                onValueChange = { value ->
                    queryFieldValue = value
                    if (value.text != search.query) {
                        onQueryChange(value.text)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .testTag("search-field").helpAnchor("search-field"),
                singleLine = true,
                shape = SearchFieldShape,
                placeholder = { Text(sourceStringResource(R.string.search_hint)) },
                supportingText = {
                    Text(
                        pluralStringResource(
                            R.plurals.searching_active_sources,
                            selectedSources.size,
                            selectedSources.size,
                        ),
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                queryFieldValue = TextFieldValue("", selection = TextRange.Zero)
                                onQueryChange("")
                            },
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.clear_search),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit(search.query) }),
            )
            }
        }

        item {
            val highlight = rememberTabHighlight()
            Row(
                modifier = highlight.strip(Modifier.horizontalScroll(rememberScrollState()).helpAnchor("search-type-tabs")),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchContentType.entries.forEach { filter ->
                    AdaptiveFilterChip(
                        highlight = highlight, tabKey = filter,
                        selected = type == filter,
                        onClick = {
                            typeName = filter.name
                            if (search.hasSearched && search.query.isNotBlank()) {
                                onSubmit(search.query, filter, selectedSources)
                            }
                        },
                        modifier = Modifier.testTag("search-filter-${filter.name.lowercase()}").helpAnchor("search-filter-${filter.name.lowercase()}"),
                        label = { Text(sourceStringResource(filter.labelRes)) },
                    )
                }
                AdaptiveFilterChip(
                    selected = showSourcePicker,
                    onClick = { showSourcePicker = true },
                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                    label = { Text(stringResource(R.string.sources_with_count, selectedSources.size)) },
                    modifier = Modifier.testTag("search-source-picker"),
                )
                if (filterSources.isNotEmpty()) {
                    AdaptiveFilterChip(
                        selected = showFilterPicker || activeFilterLabels.isNotEmpty(),
                        onClick = { showFilterPicker = true },
                        leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                        label = { Text(stringResource(R.string.plugin_filters)) },
                        modifier = Modifier.testTag("search-plugin-filters"),
                    )
                }
            }
        }

        if (!showingResults) {
            when {
                search.query.isBlank() -> item {
                    SearchMessage(
                        title = stringResource(R.string.search_question),
                        body = stringResource(R.string.search_start_typing),
                    )
                }
                search.isLoadingSuggestions -> item {
                    androidx.compose.foundation.layout.Box(
                        Modifier.testTag("search-suggestions-loading"),
                    ) {
                        SuggestionListSkeleton()
                    }
                }
                suggestions.isNotEmpty() -> items(
                    items = suggestions,
                    key = { suggestion -> suggestion.lowercase() },
                    contentType = { "suggestion" },
                ) { suggestion ->
                    SuggestionRow(
                        suggestion = suggestion,
                        onClick = {
                            onQueryChange(suggestion)
                            submit(suggestion)
                        },
                        onAppend = { appendSuggestion(suggestion) },
                    )
                }
                else -> item {
                    SuggestionRow(
                        suggestion = search.query,
                        label = stringResource(R.string.search_for_query, search.query.trim()),
                        onClick = { submit(search.query) },
                    )
                }
            }
        } else {
            if (search.isLoading) {
                item {
                    androidx.compose.foundation.layout.Box(
                        Modifier.testTag("search-loading"),
                    ) {
                        if (type == SearchContentType.Videos) {
                            VideoListSkeleton(count = 4, modifier = Modifier.fillMaxWidth())
                        } else {
                            SuggestionListSkeleton(count = 5)
                        }
                    }
                }
            }
            if (search.errorMessage == null) {
                item {
                    Row(
                        modifier = if (leanSearch) Modifier.fillMaxWidth() else Modifier,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (search.isLoading && !search.hasSearched) {
                                stringResource(R.string.searching)
                            } else {
                                pluralStringResource(R.plurals.result_count, resultCount, resultCount)
                            },
                            style = if (leanSearch) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            modifier = if (leanSearch) Modifier.weight(1f) else Modifier,
                        )
                        if (activeFilterLabels.isNotEmpty()) {
                            AdaptiveFilterChip(
                                selected = true,
                                onClick = { showFilterPicker = true },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        if (activeFilterLabels.size == 1) {
                                            activeFilterLabels.single()
                                        } else {
                                            pluralStringResource(
                                                R.plurals.active_filter_count,
                                                activeFilterLabels.size,
                                                activeFilterLabels.size,
                                            )
                                        },
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.testTag("search-active-filter-badge"),
                            )
                        }
                        if (leanSearch && type == SearchContentType.Videos && !search.isLoading && playableResultIds.isNotEmpty()) {
                            androidx.compose.material3.FilledTonalIconButton(
                                onClick = { leaveSearch(); onPlayAll(playableResultIds) }, modifier = Modifier.testTag("search-play-all")) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.play_all))
                            }
                        }
                    }
                }
            }
            when {
                search.errorMessage != null -> item {
                    SearchMessage(
                        title = stringResource(R.string.search_unavailable),
                        body = search.errorMessage,
                    )
                }
                search.hasSearched && !search.isLoading && resultCount == 0 -> item {
                    SearchMessage(
                        title = stringResource(R.string.no_matches),
                        body = stringResource(R.string.search_no_matches_body),
                    )
                }
                else -> when (type) {
                    SearchContentType.Creators -> items(
                        items = resultChannels,
                        key = ChannelUiModel::id,
                        contentType = { "creator" },
                    ) { channel ->
                        androidx.compose.foundation.layout.Box(panelMotion) {
                            ChannelRow(
                                channel = channel,
                                onClick = {
                                    leaveSearch()
                                    onChannelClick(channel)
                                },
                            )
                        }
                    }
                    SearchContentType.Playlists -> items(
                        items = resultPlaylists,
                        key = PlaylistUiModel::id,
                        contentType = { "playlist" },
                    ) { playlist ->
                        androidx.compose.foundation.layout.Box(panelMotion) {
                            PlaylistRow(
                                playlist = playlist,
                                shuffled = playlist.id in shuffledPlaylistIds,
                                onShuffleChange = { onPlaylistShuffleChange(playlist.id, it) },
                                onClick = {
                                    leaveSearch()
                                    onPlaylistClick(playlist)
                                },
                            )
                        }
                    }
                    SearchContentType.Videos -> {
                        if (!leanSearch && !search.isLoading && playableResultIds.isNotEmpty()) item {
                            AdaptiveFilledTonalButton(
                                onClick = { leaveSearch(); onPlayAll(playableResultIds) },
                                modifier = Modifier.testTag("search-play-all"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Text(stringResource(R.string.play_all), Modifier.padding(start = 6.dp))
                            }
                        }
                        if (resultVideos.isNotEmpty() && !compactLayout) {
                            item { SectionHeading(stringResource(R.string.videos)) }
                        }
                        itemsIndexed(
                            resultVideos,
                            key = { _, video -> video.id },
                            contentType = { _, _ -> "video" },
                        ) { index, video ->
                            androidx.compose.foundation.layout.Box(panelMotion) {
                                CompactVideoCard(
                                    animateEntrance = false,
                                    video = video,
                                    index = index,
                                    onClick = {
                                        leaveSearch()
                                        onVideoClick(video)
                                    },
                                    onLongClick = { onVideoLongClick(video) },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (search.isLoadingMore) {
            item {
                if (type == SearchContentType.Videos) {
                    VideoListSkeleton(count = 2, modifier = Modifier.fillMaxWidth())
                } else {
                    SuggestionListSkeleton(count = 2)
                }
            }
        }
    }

    if (showSourcePicker) {
        ModalBottomSheet(
            onDismissRequest = {
                showSourcePicker = false
                if (search.hasSearched && search.query.isNotBlank() && selectedSources.isNotEmpty()) {
                    onSubmit(search.query, type, selectedSources)
                }
            },
            contentWindowInsets = { grayjoySheetInsets() },
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.search_sources), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.search_sources_description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                activeSources.forEach { source ->
                    AdaptiveFilterChip(
                        selected = source.id in selectedSources,
                        onClick = {
                            selectedSourceIds = if (source.id in selectedSources) {
                                selectedSourceIds - source.id
                            } else {
                                selectedSourceIds + source.id
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            SourceIconImage(
                                name = source.name,
                                iconUrl = source.iconUrl,
                                accentColor = androidx.compose.ui.graphics.Color(source.accentColor),
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        label = { Text(source.name) },
                    )
                }
                AdaptiveButton(
                    onClick = {
                        selectedSourceIds = activeSources.map(SourceUiModel::id)
                    },
                ) { Text(stringResource(R.string.select_all)) }
            }
        }
    }
    if (showFilterPicker) {
        SourceFilterSheet(
            sources = filterSources,
            scope = "search",
            selections = filterSelections,
            onSelectionChange = onFilterSelectionChange,
            onDismiss = {
                showFilterPicker = false
                if (search.hasSearched && search.query.isNotBlank() && selectedSources.isNotEmpty()) {
                    onSubmit(search.query, type, selectedSources)
                }
            },
        )
    }
}

internal fun reconcileSearchSourceSelection(
    selectedIds: List<String>,
    previousActiveIds: List<String>,
    activeIds: List<String>,
    initialized: Boolean,
): List<String> {
    if (!initialized) return activeIds.distinct()
    val active = activeIds.toSet()
    val newlyActive = active - previousActiveIds.toSet()
    return (selectedIds.filter(active::contains) + activeIds.filter(newlyActive::contains)).distinct()
}

internal fun uniqueSearchSuggestions(values: List<String>): List<String> =
    values.asSequence().map(String::trim).filter(String::isNotEmpty)
        .distinctBy { it.lowercase() }.toList()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceFilterSheet(
    sources: List<SourceUiModel>,
    scope: String,
    selections: Map<String, Map<String, String>>,
    onSelectionChange: (String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        contentWindowInsets = { grayjoySheetInsets() },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(stringResource(R.string.plugin_filters), style = MaterialTheme.typography.titleLarge)
            }
            sources.forEach { source ->
                val groups = source.filterGroups.filter { scope in it.scopes }
                if (sources.size > 1 && groups.isNotEmpty()) {
                    item(key = "source-${source.id}") {
                        Text(source.name, style = MaterialTheme.typography.titleMedium)
                    }
                }
                groups.forEach { group ->
                    item(key = "group-${source.id}-${group.id}") {
                        Text(group.label, style = MaterialTheme.typography.titleSmall)
                    }
                    items(
                        items = group.options,
                        key = { option -> "${source.id}-${group.id}-${option.id}" },
                    ) { option ->
                        AdaptiveFilterChip(
                            selected = selections[source.id]?.get(group.id)
                                ?.let { it == option.value }
                                ?: (group.defaultValue == option.value),
                            onClick = {
                                onSelectionChange(source.id, group.id, option.value)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(option.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestion: String,
    label: String = suggestion,
    onClick: () -> Unit,
    onAppend: (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingContent = onAppend?.let { append ->
            {
                IconButton(
                    onClick = append,
                    modifier = Modifier.testTag("search-suggestion-append-${suggestion.hashCode()}"),
                ) {
                    Icon(
                        Icons.Outlined.NorthWest,
                        contentDescription = stringResource(R.string.append_suggestion, suggestion),
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("search-suggestion-${suggestion.hashCode()}"),
    )
}

@Composable
private fun SearchMessage(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
