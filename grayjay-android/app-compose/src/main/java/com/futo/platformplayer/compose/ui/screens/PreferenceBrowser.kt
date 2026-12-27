package com.futo.platformplayer.compose.ui.screens

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource

internal enum class PreferencePage(val title: Int, val intro: Int) {
    Appearance(R.string.settings_appearance, R.string.pref_intro_look),
    Home(R.string.pref_home, R.string.pref_intro_home),
    Playback(R.string.settings_playback, R.string.pref_intro_player),
    Gestures(R.string.gesture_heading, R.string.pref_intro_gestures),
    Quality(R.string.quality, R.string.pref_intro_quality),
    Audio(R.string.audio_heading, R.string.pref_intro_audio),
    Connections(R.string.settings_connections, R.string.pref_intro_connections),
    Privacy(R.string.settings_privacy, R.string.pref_intro_privacy),
    Data(R.string.pref_data, R.string.pref_intro_data),
}

internal enum class PreferenceChoice(val title: Int) {
    SponsorBlock(R.string.sponsorblock),
    Theme(R.string.pref_theme), Language(R.string.app_language), Speed(R.string.default_playback_speed),
    Quality(R.string.preferred_video_quality), AudioQuality(R.string.preferred_audio_quality),
    AudioLanguage(R.string.primary_audio_language), TitleLanguage(R.string.video_title_language),
    SubscriptionFetch(R.string.subscription_fetch_mode), YoutubeBackend(R.string.youtube_backend),
    DuckVolume(R.string.reduced_playback_volume), Mobile(R.string.mobile_quality)
}

internal class PreferenceDirectory {
    val pages = linkedMapOf<PreferencePage, List<SettingsGroupScope.Row>>()
    fun section(page: PreferencePage, content: SettingsGroupScope.() -> Unit) {
        pages[page] = SettingsGroupScope().apply(content).rows
    }
}

private data class Pane(val page: PreferencePage?, val choice: PreferenceChoice?) {
    val depth get() = if (choice != null) 2 else if (page != null) 1 else 0
}

@Composable
internal fun PreferenceBrowser(
    directory: PreferenceDirectory,
    direct: List<SettingsGroupScope.Row>,
    summaries: Map<PreferencePage, String>,
    choice: PreferenceChoice?,
    closeChoice: () -> Unit,
    active: Boolean,
    onHeader: (Boolean, Int?, () -> Unit) -> Unit,
    footer: @Composable () -> Unit,
    choices: @Composable (PreferenceChoice) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf<PreferencePage?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var jump by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    val holder = rememberSaveableStateHolder()
    fun open(target: PreferencePage, key: String? = null) {
        focus.clearFocus()
        holder.removeState(target.name)
        jump = key
        page = target
    }
    fun back() {
        when {
            choice != null -> closeChoice()
            page != null -> page = null
            else -> { focus.clearFocus(); query = ""; searching = false }
        }
    }
    val currentBack by rememberUpdatedState(newValue = { back() })
    // Seek the same transition used by taps. The previous section (and its saved
    // scroll position) is visible under the finger without popping it on cancel.
    val pane = Pane(page, choice)
    val motion = remember { SeekableTransitionState(pane) }
    val pages = rememberTransition(motion, label = "preferences-page")
    var rollback by remember { mutableIntStateOf(0) }
    LaunchedEffect(pane, rollback) {
        if (motion.currentState == pane && motion.targetState != pane) {
            motion.animateTo(pane, tween(145))
            motion.snapTo(pane)
        } else motion.animateTo(pane)
    }
    PredictiveBackHandler(enabled = active && (page != null || searching || choice != null)) { events ->
        val previous = if (choice != null) Pane(page, null) else Pane(null, null)
        try {
            events.collect { event ->
                if (pane != previous) motion.seekTo(.68f * event.progress.coerceIn(0f, 1f), previous)
            }
            currentBack()
        } catch (_: CancellationException) {
            // The dispatcher's coroutine itself has already been cancelled.
            // Roll back in composition so the preview cannot be left on screen.
            if (pane != previous) rollback++
        }
    }
    LaunchedEffect(page, choice, searching) {
        onHeader(searching && page == null, choice?.title ?: page?.title) { currentBack() }
    }
    val listState = rememberSettingsListState()
    val searchState = rememberLazyListState()
    val resources = androidx.compose.ui.platform.LocalContext.current.resources
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val music = LocalMusicPresentation.current
    val matches = remember(query, configuration, music) {
        if (query.isBlank()) emptySet() else matchingSettings(resources, query, music)
    }
    LaunchedEffect(query) { if (query.isNotBlank()) searchState.scrollToItem(0) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    pages.AnimatedContent(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),
        transitionSpec = {
            val sign = if ((targetState.depth > initialState.depth) != rtl) 1 else -1
            com.futo.platformplayer.compose.ui.panelTransition(sign)
        }) { pane ->
        when {
            pane.choice != null -> choices(pane.choice)
            pane.page != null -> {
                val section = pane.page
                val sectionRows = directory.pages.getValue(section)
                val target = sectionRows.indexOfFirst { it.key == jump }
                holder.SaveableStateProvider(section.name) {
                    // Only jump on first entry. Returning from a choice page restores the exact scroll offset.
                    val state = rememberLazyListState(initialFirstVisibleItemIndex = target + 1)
                    CompositionLocalProvider(LocalSettingsSearchQuery provides query) {
                        LazyColumn(state = state, contentPadding = padding,
                            modifier = Modifier.fillMaxSize().testTag("settings-detail-list")) {
                            item("illustration") { PreferenceIntroduction(section, active && page == section && choice == null) }
                            settingsGroup(section.name, null, 16.dp) { rows.addAll(sectionRows) }
                        }
                    }
                }
            }
            else -> Column(Modifier.fillMaxSize()) {
                PreferencesSearchField(query, { query = it; searching = true }, searching, { searching = true }, ::back)
                if (searching && query.isBlank()) PreferenceSearchHint()
                else CompositionLocalProvider(LocalSettingsSearchQuery provides query) {
                    LazyColumn(state = if (searching) searchState else listState, contentPadding = padding,
                        modifier = Modifier.fillMaxSize().testTag("settings-list")) {
                        if (searching) {
                            var found = false
                            directory.pages.forEach { (section, rows) ->
                                val whole = settingsTextMatches(resources.getString(section.title), query)
                                val hits = rows.filter { whole || it.key in matches }
                                if (hits.isNotEmpty()) {
                                    found = true
                                    settingsGroup(section.name, section.title, 16.dp) {
                                        hits.forEach { row ->
                                            setting(row.key, "result") {
                                                PreferenceSearchResult(row.key, query) { open(section, row.key) }
                                            }
                                        }
                                    }
                                }
                            }
                            val links = direct.filter { it.key in matches }
                            if (links.isNotEmpty()) settingsGroup("links", R.string.app_name, 16.dp) { rows.addAll(links) }
                            else if (!found) item { Text(stringResource(R.string.settings_no_matches), Modifier.padding(16.dp)) }
                        } else {
                            fun SettingsGroupScope.link(section: PreferencePage) {
                                setting(section.name, "section") {
                                    PreferenceRow(stringResource(section.title), summaries[section].orEmpty(),
                                        Modifier.testTag("settings-page-${section.name.lowercase()}").clickable {
                                            open(section)
                                        }) {}
                                }
                            }
                            settingsGroup("personal", R.string.pref_personal, 18.dp) {
                                link(PreferencePage.Appearance)
                                link(PreferencePage.Home)
                                rows.addAll(direct.filter { it.key == "manage-sources" })
                            }
                            settingsGroup("media", R.string.player_settings, 18.dp) {
                                link(PreferencePage.Playback)
                                link(PreferencePage.Gestures)
                                link(PreferencePage.Quality)
                                link(PreferencePage.Audio)
                            }
                            settingsGroup("app", R.string.app_name, 10.dp) {
                                link(PreferencePage.Connections)
                                link(PreferencePage.Privacy)
                                link(PreferencePage.Data)
                                rows.addAll(direct.filterNot { it.key == "manage-sources" })
                            }
                            item("about") { footer() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreferenceSearchResult(key: String, query: String, open: () -> Unit) {
    val ids = settingsSearchResources.getValue(key)
    val titleId = ids.first()
    val title = stringResource(titleId)
    val resources = androidx.compose.ui.platform.LocalContext.current.resources
    val music = LocalMusicPresentation.current
    val match = ids.asSequence().filterNot { it == titleId }
        .map { com.futo.platformplayer.compose.ui.musicProfileString(resources, it, music) }
        .firstOrNull { !it.contains('%') && settingsTextMatches(it, query) }
    PreferenceRow(title, match.orEmpty(), Modifier.testTag("settings-result-$key").clickable(onClick = open)) {}
}

@Composable
internal fun <T> PreferenceChoices(
    option: PreferenceChoice, choices: List<Pair<T, String>>, selected: T, onChoose: (T) -> Unit, description: String? = null,
) {
    LazyColumn(Modifier.fillMaxSize().selectableGroup().testTag("settings-options"), contentPadding = PaddingValues(16.dp)) {
        item("choice-header") { ChoiceIntroduction(option, description) }
        settingsGroup("options", null, 8.dp) {
            choices.forEachIndexed { index, (value, label) ->
                setting("option-$index", "radio") {
                    PreferenceRow(label, "", Modifier.selectable(value == selected, role = Role.RadioButton,
                        onClick = { onChoose(value) })) { RadioButton(selected = value == selected, onClick = null) }
                }
            }
        }
    }
}
