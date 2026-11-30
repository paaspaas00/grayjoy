package com.futo.platformplayer.compose.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Recommend
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import com.futo.platformplayer.compose.ui.sourcePluralStringResource as pluralStringResource
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.BuildConfig
import com.futo.platformplayer.compose.AppLanguageManager
import com.futo.platformplayer.compose.rememberDevicePerformanceProfile
import com.futo.platformplayer.compose.ui.PcLinkUiState
import com.futo.platformplayer.compose.ui.ThemeMode
import com.futo.platformplayer.compose.ui.VideoTitleLanguageMode
import com.futo.platformplayer.compose.ui.SubscriptionFetchMode
import com.futo.platformplayer.compose.ui.audioLanguageDisplayName
import com.futo.platformplayer.compose.ui.supportedAudioLanguageCodes
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockCategory
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockRule
import com.futo.platformplayer.compose.data.LibraryExportFormat
import com.futo.platformplayer.compose.ui.DownloadMediaType
import com.futo.platformplayer.compose.ui.DownloadUiModel
import com.futo.platformplayer.compose.ui.VideoUiModel

@Composable
fun SettingsScreen(
    uiLanguageTag: String,
    onUiLanguageChange: (String) -> Unit,
    dynamicColorsEnabled: Boolean,
    onDynamicColorsChange: (Boolean) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    privateSessionEnabled: Boolean,
    onPrivateSessionChange: (Boolean) -> Unit,
    onManageSources: () -> Unit,
    onImportDatabase: () -> Unit,
    onImportNewPipeDatabase: () -> Unit = {},
    onExportLibrary: (LibraryExportFormat, Uri) -> Unit = { _, _ -> },
    libraryVideos: List<VideoUiModel> = emptyList(),
    downloads: Map<String, DownloadUiModel> = emptyMap(),
    onRemoveDownloads: (List<String>) -> Unit = {},
    onExportDownloads: (List<String>, DownloadMediaType, Uri) -> Unit = { _, _, _ -> },
    activeSourceCount: Int,
    sources: List<com.futo.platformplayer.compose.ui.SourceUiModel> = emptyList(),
    defaultPlaybackSpeed: Float,
    onDefaultPlaybackSpeedChange: (Float) -> Unit,
    perChannelPlaybackSpeedEnabled: Boolean,
    onPerChannelPlaybackSpeedChange: (Boolean) -> Unit,
    holdToSpeedEnabled: Boolean,
    onHoldToSpeedChange: (Boolean) -> Unit,
    sponsorBlockEnabled: Boolean,
    sponsorBlockSkipNoticesEnabled: Boolean,
    sponsorBlockCategories: Set<SponsorBlockCategory>,
    onSponsorBlockEnabledChange: (Boolean) -> Unit,
    onSponsorBlockSkipNoticesEnabledChange: (Boolean) -> Unit,
    onSponsorBlockCategoriesChange: (Set<SponsorBlockCategory>) -> Unit,
    preferredVideoQuality: Int,
    onPreferredVideoQualityChange: (Int) -> Unit,
    preferredAudioBitrate: Int,
    onPreferredAudioBitrateChange: (Int) -> Unit,
    preferredAudioLanguage: String,
    onPreferredAudioLanguageChange: (String) -> Unit,
    preferOriginalAudio: Boolean,
    onPreferOriginalAudioChange: (Boolean) -> Unit,
    preferNewPipeForYoutubePlayback: Boolean,
    onPreferNewPipeForYoutubePlaybackChange: (Boolean) -> Unit,
    subscriptionFetchMode: SubscriptionFetchMode,
    onSubscriptionFetchModeChange: (SubscriptionFetchMode) -> Unit,
    videoTitleLanguageMode: VideoTitleLanguageMode,
    onVideoTitleLanguageModeChange: (VideoTitleLanguageMode) -> Unit,
    stickyCaptionsEnabled: Boolean,
    onStickyCaptionsChange: (Boolean) -> Unit,
    showRecommendations: Boolean,
    onShowRecommendationsChange: (Boolean) -> Unit,
    searchHistoryEnabled: Boolean,
    onSearchHistoryChange: (Boolean) -> Unit,
    crashLoggingEnabled: Boolean,
    crashLogsDownloadsCopy: Boolean = false,
    onCrashLogsDownloadsCopyChange: (Boolean) -> Unit = {},
    onCrashLoggingChange: (Boolean) -> Unit,
    keepScreenAwake: Boolean,
    onKeepScreenAwakeChange: (Boolean) -> Unit,
    pictureInPictureEnabled: Boolean,
    onPictureInPictureChange: (Boolean) -> Unit,
    automaticPlaylistDownloadsEnabled: Boolean,
    onAutomaticPlaylistDownloadsChange: (Boolean) -> Unit,
    otherAudioDuckingEnabled: Boolean,
    onOtherAudioDuckingChange: (Boolean) -> Unit,
    otherAudioDuckVolumePercent: Int,
    onOtherAudioDuckVolumeChange: (Int) -> Unit,
    pcLink: PcLinkUiState = PcLinkUiState(),
    onScanPcPairingQr: () -> Unit = {},
    onRemovePairedComputer: (String) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val performance = rememberDevicePerformanceProfile()
    val compactLayout = compactUi()
    var showSpeedDialog by rememberSaveable { mutableStateOf(false) }
    var showSponsorBlockDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showAudioQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showAudioLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showTitleLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showYoutubeBackendDialog by rememberSaveable { mutableStateOf(false) }
    var showSubscriptionFetchDialog by rememberSaveable { mutableStateOf(false) }
    var showStorageManagement by rememberSaveable { mutableStateOf(false) }
    var pendingExportFormatName by rememberSaveable { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val format = pendingExportFormatName?.let {
            runCatching { LibraryExportFormat.valueOf(it) }.getOrNull()
        }
        if (uri != null && format != null) onExportLibrary(format, uri)
        pendingExportFormatName = null
    }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showNormalizationLevel by rememberSaveable { mutableStateOf(false) }
    var showAutoplayTimer by rememberSaveable { mutableStateOf(false) }
    var showDuckVolumeDialog by rememberSaveable { mutableStateOf(false) }
    var showPairedComputers by rememberSaveable { mutableStateOf(false) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var advancedUnlocked by remember { mutableStateOf(com.futo.platformplayer.compose.diagnostics.AdvancedOptions.isUnlocked(context)) }
    val advancedUnlockTaps = remember { com.futo.platformplayer.compose.diagnostics.AdvancedUnlockTaps() }
    var showVoiceControl by rememberSaveable { mutableStateOf(false) }
    val extras = LocalExtraPreferences.current
    val guidedSetup = com.futo.platformplayer.compose.onboarding.LocalGuidedSetup.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val groupSpacing = if (performance.compactContent) 10.dp else 16.dp
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val resources = androidx.compose.ui.platform.LocalContext.current.resources
    val musicLabels = LocalMusicPresentation.current
    val matching = androidx.compose.runtime.remember(searchQuery, configuration, musicLabels) {
        matchingSettings(resources, searchQuery, musicLabels)
    }
    val unfilteredList = rememberSettingsListState()
    val filteredList = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(searchQuery) { filteredList.scrollToItem(0) }
    androidx.compose.runtime.CompositionLocalProvider(LocalSettingsSearchQuery provides searchQuery) {
    Column {
    PreferencesSearchField(searchQuery, { searchQuery = it })
    LazyColumn(
        state = if (searchQuery.isBlank()) unfilteredList else filteredList,
        modifier = Modifier.testTag("settings-list"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            if (performance.compactContent) 10.dp else 16.dp,
        ),
        verticalArrangement = Arrangement.Top,
    ) {
        if (searchQuery.isNotBlank() && matching.isEmpty()) item {
            Text(stringResource(R.string.settings_no_matches), Modifier.padding(16.dp))
        }
        settingsGroup("interaction-features", null, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("home-tab-order", "link") { HomeOrderPreference() }
            setting("live-reminders", "toggle") { LiveReminderPreference() }
            setting("pinch-zoom", "toggle") { PinchZoomPreference() }
            setting("mobile-quality", "link") { MobileQualityPreference() }
            setting("fullscreen-volume-gesture", "toggle") {
                val controls = com.futo.platformplayer.compose.ui.LocalInteractionControls.current
                ToggleSetting(stringResource(R.string.fullscreen_volume_gesture), stringResource(R.string.fullscreen_volume_gesture_description),
                    Icons.Outlined.TouchApp, controls.volumeGesture, controls.setVolumeGesture, "fullscreen-volume-gesture")
            }
            setting("fullscreen-brightness-gesture", "toggle") {
                val controls = com.futo.platformplayer.compose.ui.LocalInteractionControls.current
                ToggleSetting(stringResource(R.string.fullscreen_brightness_gesture), stringResource(R.string.fullscreen_brightness_gesture_description),
                    Icons.Outlined.TouchApp, controls.brightnessGesture, controls.setBrightnessGesture, "fullscreen-brightness-gesture")
            }
            setting("left-handed-mode", "toggle") {
                val controls = com.futo.platformplayer.compose.ui.LocalInteractionControls.current
                ToggleSetting(stringResource(R.string.left_handed_mode), stringResource(R.string.left_handed_description),
                    Icons.Outlined.TouchApp, controls.leftHanded, controls.setLeftHanded, "left-handed-mode")
            }
            setting("song-recognition", "toggle") {
                val controls = com.futo.platformplayer.compose.ui.LocalInteractionControls.current
                ToggleSetting(stringResource(R.string.recognize_song), stringResource(R.string.recognition_description),
                    Icons.Outlined.MusicNote, controls.recognitionEnabled, controls.setRecognitionEnabled, "song-recognition")
            }
        }
        settingsGroup("settings-group-1", R.string.settings_appearance, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("app-language", "link") {
                val systemLanguageLabel = stringResource(R.string.system_default_language)
                LinkSetting(
                    title = stringResource(R.string.app_language),
                    description = if (compactLayout) AppLanguageManager.displayName(uiLanguageTag, systemLanguageLabel) else stringResource(
                        R.string.app_language_description,
                        AppLanguageManager.displayName(uiLanguageTag, systemLanguageLabel),
                    ),
                    icon = Icons.Outlined.Language,
                    onClick = { showLanguageDialog = true },
                    testTag = "app-language",
                )
            }
            setting("theme-mode", "link") {
                LinkSetting(
                    title = stringResource(R.string.settings_appearance),
                    description = stringResource(
                        when (themeMode) {
                            ThemeMode.System -> R.string.automatic
                            ThemeMode.Light -> R.string.use_light_theme
                            ThemeMode.Dark -> R.string.use_dark_theme
                        },
                    ),
                    icon = Icons.Outlined.DarkMode,
                    onClick = { showThemeDialog = true },
                    testTag = "theme-mode",
                )
            }
            setting("toggle-dynamic-colors", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.use_wallpaper_colors),
                    description = stringResource(R.string.material_you_dynamic_color),
                    icon = Icons.Outlined.DarkMode,
                    checked = dynamicColorsEnabled,
                    onCheckedChange = onDynamicColorsChange,
                    testTag = "toggle-dynamic-colors",
                )
            }
        }
        settingsGroup("settings-group-2", R.string.settings_playback, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("one-handed-player", "toggle") {
                ToggleSetting(stringResource(R.string.one_handed_player), stringResource(R.string.one_handed_player_description),
                    Icons.Outlined.TouchApp, extras.oneHandedPlayerEnabled, extras.onOneHandedPlayerChange, "one-handed-player")
            }
            setting("audio-normalization", "toggle") {
                ToggleSetting(stringResource(R.string.audio_normalization), stringResource(R.string.audio_normalization_description),
                    Icons.Outlined.MusicNote, extras.audioNormalizationEnabled, extras.onAudioNormalizationChange, "audio-normalization")
            }
            setting("audio-normalization-level", "link") {
                LinkSetting(stringResource(R.string.audio_normalization_level), "${extras.audioNormalizationTargetLufs} LUFS",
                    Icons.Outlined.MusicNote, { showNormalizationLevel = true }, "audio-normalization-level")
            }
            if (supportsShortsFeedPlayer(configuration.screenWidthDp, configuration.screenHeightDp, configuration.smallestScreenWidthDp)) setting("brainrot-shorts", "toggle") {
                ToggleSetting(stringResource(R.string.brainrot_shorts), stringResource(R.string.brainrot_shorts_description), Icons.Outlined.PictureInPicture,
                    extras.brainrotEnabled, extras.onBrainrotChange, "brainrot-shorts")
            }
            setting("default-playback-speed", "link") {
                LinkSetting(
                    title = stringResource(R.string.default_playback_speed),
                    description = "${defaultPlaybackSpeed}x",
                    icon = Icons.Outlined.Speed,
                    onClick = { showSpeedDialog = true },
                    testTag = "default-playback-speed",
                )
            }
            setting("youtube-autoplay", "toggle") {
                ToggleSetting(stringResource(R.string.youtube_autoplay), stringResource(R.string.youtube_autoplay_description),
                    Icons.Outlined.PlayArrow, extras.youtubeAutoplayEnabled, extras.onYoutubeAutoplayChange, "youtube-autoplay")
            }
            setting("youtube-autoplay-timer", "link") {
                val controls = com.futo.platformplayer.compose.ui.LocalInteractionControls.current
                LinkSetting(stringResource(R.string.youtube_autoplay_timer),
                    stringResource(R.string.seconds_value, controls.autoplayDelaySeconds),
                    Icons.Outlined.Speed, { showAutoplayTimer = true }, "youtube-autoplay-timer")
            }
            setting("per-channel-playback-speed", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.per_channel_playback_speed),
                    description = stringResource(R.string.per_channel_playback_speed_description),
                    icon = Icons.Outlined.Speed,
                    checked = perChannelPlaybackSpeedEnabled,
                    onCheckedChange = onPerChannelPlaybackSpeedChange,
                    testTag = "per-channel-playback-speed",
                )
            }
            setting("hold-to-speed", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.hold_to_speed),
                    description = stringResource(R.string.hold_to_speed_description),
                    icon = Icons.Outlined.Speed,
                    checked = holdToSpeedEnabled,
                    onCheckedChange = onHoldToSpeedChange,
                    testTag = "hold-to-speed",
                )
            }
            setting("sponsorblock", "link") {
                LinkSetting(
                    title = stringResource(R.string.sponsorblock),
                    description = stringResource(
                        if (sponsorBlockEnabled) R.string.on else R.string.off,
                    ),
                    icon = Icons.Outlined.FastForward,
                    onClick = { showSponsorBlockDialog = true },
                    testTag = "sponsorblock-settings",
                )
            }
            setting("preferred-video-quality", "link") {
                LinkSetting(
                    title = stringResource(R.string.preferred_quality),
                    description = if (preferredVideoQuality == 0) {
                        stringResource(R.string.automatic)
                    } else {
                        stringResource(R.string.quality_maximum, preferredVideoQuality)
                    },
                    icon = Icons.Outlined.HighQuality,
                    onClick = { showQualityDialog = true },
                    testTag = "preferred-video-quality",
                )
            }
        }
        settingsGroup("settings-group-3", null, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("preferred-audio-quality", "link") {
                LinkSetting(
                    title = stringResource(R.string.preferred_audio_quality),
                    description = stringResource(
                        if (preferredAudioBitrate == Int.MAX_VALUE) {
                            R.string.high_quality
                        } else {
                            R.string.low_data
                        },
                    ),
                    icon = Icons.Outlined.MusicNote,
                    onClick = { showAudioQualityDialog = true },
                    testTag = "preferred-audio-quality",
                )
            }
            setting("preferred-audio-language", "link") {
                LinkSetting(
                    title = stringResource(R.string.primary_audio_language),
                    description = audioLanguageDisplayName(preferredAudioLanguage),
                    icon = Icons.Outlined.Language,
                    onClick = { showAudioLanguageDialog = true },
                    testTag = "preferred-audio-language",
                )
            }
            setting("prefer-original-audio", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.prefer_original_audio),
                    description = stringResource(R.string.prefer_original_audio_description),
                    icon = Icons.Outlined.Language,
                    checked = preferOriginalAudio,
                    onCheckedChange = onPreferOriginalAudioChange,
                    testTag = "prefer-original-audio",
                )
            }
            setting("prefer-newpipe-youtube-playback", "link") {
                LinkSetting(
                    title = stringResource(R.string.youtube_backend),
                    description = stringResource(
                        if (preferNewPipeForYoutubePlayback) {
                            R.string.newpipe_backend
                        } else {
                            R.string.grayjay_plugin_backend
                        },
                    ),
                    icon = Icons.Outlined.SwapHoriz,
                    onClick = { showYoutubeBackendDialog = true },
                    testTag = "prefer-newpipe-youtube-playback",
                )
            }
            setting("subscription-fetch-mode", "link") {
                LinkSetting(
                    title = stringResource(R.string.subscription_fetch_mode),
                    description = stringResource(
                        when (subscriptionFetchMode) {
                            SubscriptionFetchMode.Fast -> R.string.subscription_fetch_fast
                            SubscriptionFetchMode.Complete -> R.string.subscription_fetch_complete
                        },
                    ),
                    icon = Icons.Outlined.Speed,
                    onClick = { showSubscriptionFetchDialog = true },
                    testTag = "subscription-fetch-mode",
                )
            }
            setting("video-title-language", "link") {
                LinkSetting(
                    title = stringResource(R.string.video_title_language),
                    description = stringResource(
                        when (videoTitleLanguageMode) {
                            VideoTitleLanguageMode.Original -> R.string.prefer_original_title
                            VideoTitleLanguageMode.AppLanguage -> R.string.use_app_language_for_titles
                        },
                    ),
                    icon = Icons.Outlined.Language,
                    onClick = { showTitleLanguageDialog = true },
                    testTag = "video-title-language",
                )
            }
            setting("sticky-captions", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.remember_subtitles),
                    description = stringResource(R.string.remember_subtitles_description),
                    icon = Icons.Outlined.ClosedCaption,
                    checked = stickyCaptionsEnabled,
                    onCheckedChange = onStickyCaptionsChange,
                    testTag = "sticky-captions",
                )
            }
            setting("keep-screen-awake", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.keep_screen_awake),
                    description = stringResource(R.string.keep_screen_awake_description),
                    icon = Icons.Outlined.ScreenLockPortrait,
                    checked = keepScreenAwake,
                    onCheckedChange = onKeepScreenAwakeChange,
                    testTag = "keep-screen-awake",
                )
            }
        }
        settingsGroup("settings-group-4", null, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("picture-in-picture", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.picture_in_picture),
                    description = stringResource(R.string.picture_in_picture_description),
                    icon = Icons.Outlined.PictureInPicture,
                    checked = pictureInPictureEnabled,
                    onCheckedChange = onPictureInPictureChange,
                    testTag = "picture-in-picture",
                )
            }
            setting("automatic-playlist-downloads", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.automatic_playlist_downloads),
                    description = stringResource(
                        R.string.automatic_playlist_downloads_description,
                    ),
                    icon = Icons.Outlined.Download,
                    checked = automaticPlaylistDownloadsEnabled,
                    onCheckedChange = onAutomaticPlaylistDownloadsChange,
                    testTag = "automatic-playlist-downloads",
                )
            }
            setting("other-audio-ducking", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.lower_volume_for_other_audio),
                    description = stringResource(R.string.lower_volume_for_other_audio_description),
                    icon = Icons.AutoMirrored.Outlined.VolumeDown,
                    checked = otherAudioDuckingEnabled,
                    onCheckedChange = onOtherAudioDuckingChange,
                    testTag = "other-audio-ducking",
                )
            }
            setting("other-audio-duck-volume", "link") {
                LinkSetting(
                    title = stringResource(R.string.reduced_playback_volume),
                    description = stringResource(
                        R.string.reduced_playback_volume_value,
                        otherAudioDuckVolumePercent,
                    ),
                    icon = Icons.AutoMirrored.Outlined.VolumeDown,
                    onClick = { showDuckVolumeDialog = true },
                    testTag = "other-audio-duck-volume",
                )
            }
        }
        settingsGroup("settings-group-5", R.string.settings_content, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("show-recommendations", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.show_recommendations),
                    description = stringResource(R.string.show_recommendations_description),
                    icon = Icons.Outlined.Recommend,
                    checked = showRecommendations,
                    onCheckedChange = onShowRecommendationsChange,
                    testTag = "show-recommendations",
                )
            }
            setting("search-history", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.search_history),
                    description = stringResource(R.string.search_history_description),
                    icon = Icons.Outlined.Search,
                    checked = searchHistoryEnabled,
                    onCheckedChange = onSearchHistoryChange,
                    testTag = "search-history",
                )
            }
        }
        settingsGroup("settings-group-6", R.string.settings_privacy, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("toggle-private-session", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.private_session),
                    description = stringResource(R.string.private_session_description),
                    icon = Icons.Outlined.CloudOff,
                    checked = privateSessionEnabled,
                    onCheckedChange = onPrivateSessionChange,
                    testTag = "toggle-private-session",
                )
            }
            setting("privacy-controls", "link") {
                LinkSetting(
                    title = stringResource(R.string.privacy_controls),
                    description = stringResource(R.string.privacy_controls_description),
                    icon = Icons.Outlined.PrivacyTip,
                    onClick = {},
                    testTag = "privacy-controls",
                )
            }
            setting("crash-logging", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.save_crash_logs),
                    description = stringResource(R.string.save_crash_logs_description),
                    icon = Icons.Outlined.BugReport,
                    checked = crashLoggingEnabled,
                    onCheckedChange = onCrashLoggingChange,
                    testTag = "crash-logging",
                )
            }
            setting("share-diagnostics", "link") {
                com.futo.platformplayer.compose.diagnostics.ShareDiagnosticsButton()
            }
            setting("crash-downloads-copy", "toggle") {
                ToggleSetting(
                    title = stringResource(R.string.crash_logs_downloads),
                    description = stringResource(R.string.crash_logs_downloads_description),
                    icon = Icons.Outlined.Download,
                    checked = crashLogsDownloadsCopy,
                    onCheckedChange = onCrashLogsDownloadsCopyChange,
                    testTag = "crash-downloads-copy",
                )
            }
        }
        settingsGroup("settings-group-7", R.string.settings_sources, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("manage-sources", "link") {
                LinkSetting(
                    title = stringResource(R.string.manage_sources),
                    description = pluralStringResource(
                        R.plurals.active_on_device,
                        activeSourceCount,
                        activeSourceCount,
                    ),
                    icon = Icons.Outlined.Extension,
                    onClick = onManageSources,
                    testTag = "manage-sources",
                )
            }
        }
        settingsGroup("settings-group-8", R.string.settings_connections, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("paired-computers", "link") {
                LinkSetting(
                    title = stringResource(R.string.paired_computers),
                    description = stringResource(
                        R.string.paired_computers_count,
                        pcLink.pairedComputers.size,
                    ),
                    icon = Icons.Outlined.Computer,
                    onClick = { showPairedComputers = true },
                    testTag = "paired-computers",
                )
            }
        }
        settingsGroup("settings-group-9", R.string.settings_data, groupSpacing, matches = { searchQuery.isBlank() || it in matching }) {
            setting("import-grayjay-database", "link") {
                LinkSetting(
                    title = stringResource(R.string.import_grayjay_database),
                    description = stringResource(R.string.import_grayjay_database_description),
                    icon = Icons.Outlined.FileUpload,
                    onClick = onImportDatabase,
                    testTag = "import-grayjay-database",
                )
            }
            setting("import-newpipe-database", "link") {
                LinkSetting(
                    title = stringResource(R.string.import_newpipe_database),
                    description = stringResource(R.string.import_newpipe_database_description),
                    icon = Icons.Outlined.FileUpload,
                    onClick = onImportNewPipeDatabase,
                    testTag = "import-newpipe-database",
                )
            }
            setting("storage-management", "link") {
                LinkSetting(
                    title = stringResource(R.string.storage_management),
                    description = stringResource(R.string.storage_management_description),
                    icon = Icons.Outlined.Storage,
                    onClick = { showStorageManagement = true },
                    testTag = "storage-management",
                )
            }
            setting("export-grayjay-data", "link") {
                LinkSetting(
                    title = stringResource(R.string.export_grayjay_data),
                    description = stringResource(R.string.export_grayjay_data_description),
                    icon = Icons.Outlined.FileUpload,
                    onClick = {
                        pendingExportFormatName = LibraryExportFormat.Grayjay.name
                        exportLauncher.launch("Grayjoy-export.zip")
                    },
                    testTag = "export-grayjay-data",
                )
            }
            setting("export-newpipe-data", "link") {
                LinkSetting(
                    title = stringResource(R.string.export_newpipe_data),
                    description = stringResource(R.string.export_newpipe_data_description),
                    icon = Icons.Outlined.FileUpload,
                    onClick = {
                        pendingExportFormatName = LibraryExportFormat.NewPipe.name
                        exportLauncher.launch("NewPipeData-Grayjoy.zip")
                    },
                    testTag = "export-newpipe-data",
                )
            }
        }
        if (searchQuery.isBlank() || "guided-setup" in matching) item(key = "guided-setup") {
            LinkSetting(stringResource(R.string.setup_title), stringResource(R.string.setup_reopen),
                ImageVector.vectorResource(R.drawable.ic_wizard), guidedSetup.open, "open-guided-setup")
        }
        if (advancedUnlocked && (searchQuery.isBlank() || "advanced-preferences" in matching)) item(key = "advanced-preferences") {
            LinkSetting(stringResource(R.string.advanced_settings), stringResource(R.string.advanced_settings_description), Icons.Outlined.BugReport,
                { showAdvanced = true }, "advanced-settings")
        }
        if (searchQuery.isBlank() || "voice-preferences" in matching) item(key = "voice-preferences") {
            LinkSetting(stringResource(R.string.voice_control), stringResource(R.string.voice_control_description),
                Icons.Outlined.MusicNote, { showVoiceControl = true }, "voice-control-settings")
        }
        if (searchQuery.isBlank()) item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.labelLarge,
                )
                TextButton(
                    modifier = Modifier.testTag("repository-link"),
                    onClick = {
                        try {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/paaspaas00/grayjoy")))
                        } catch (_: android.content.ActivityNotFoundException) {
                            android.widget.Toast.makeText(context, R.string.repository_open_failed,
                                android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                ) {
                    Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.grayjoy_repository), Modifier.padding(start = 8.dp))
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                    if (!advancedUnlocked) {
                        val left = advancedUnlockTaps.tap(android.os.SystemClock.elapsedRealtime())
                        if (left == 0) {
                            com.futo.platformplayer.compose.diagnostics.AdvancedOptions.unlock(context)
                            advancedUnlocked = true
                            android.widget.Toast.makeText(context, R.string.advanced_options_unlocked, android.widget.Toast.LENGTH_SHORT).show()
                        } else if (left <= 3) android.widget.Toast.makeText(context,
                            resources.getString(R.string.advanced_options_taps_left, left), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }.testTag("version-information"), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.version_information, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    }

    }
    if (showAdvanced) AdvancedPreferencesDialog(sources, onDismiss = { showAdvanced = false })
    if (showVoiceControl) VoiceControlPreferences(onDismiss = { showVoiceControl = false })
    if (showSponsorBlockDialog) {
        AlertDialog(
            onDismissRequest = { showSponsorBlockDialog = false },
            title = { Text(stringResource(R.string.sponsorblock_global_settings)) },
            text = {
                Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                com.futo.platformplayer.compose.onboarding.SetupToggle(
                    stringResource(R.string.sponsorblock_automatic_skip), guidedSetup.sponsorAutomatic,
                    guidedSetup.setSponsorAutomatic, sponsorBlockEnabled)
                Text(stringResource(R.string.sponsorblock_manual_description), style = MaterialTheme.typography.bodySmall)
                SponsorBlockRuleEditor(
                    rule = SponsorBlockRule(sponsorBlockEnabled, sponsorBlockCategories),
                    onRuleChange = { rule ->
                        if (rule.enabled != sponsorBlockEnabled) {
                            onSponsorBlockEnabledChange(rule.enabled)
                        }
                        if (rule.categories != sponsorBlockCategories) {
                            onSponsorBlockCategoriesChange(rule.categories)
                        }
                    },
                    skipNoticesEnabled = sponsorBlockSkipNoticesEnabled,
                    onSkipNoticesEnabledChange = onSponsorBlockSkipNoticesEnabledChange,
                )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSponsorBlockDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
    if (showNormalizationLevel) AudioNormalizationLevelDialog(extras.audioNormalizationTargetLufs,
        onDismiss = { showNormalizationLevel = false }, onConfirm = {
            extras.onAudioNormalizationTargetChange(it); showNormalizationLevel = false
        })
    if (showAutoplayTimer) {
        val controls = com.futo.platformplayer.compose.ui.LocalInteractionControls.current
        AutoplayTimerDialog(controls.autoplayDelaySeconds, controls.setAutoplayDelay) { showAutoplayTimer = false }
    }
    if (showThemeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.settings_appearance),
            choices = listOf(
                ThemeMode.System to stringResource(R.string.automatic),
                ThemeMode.Light to stringResource(R.string.use_light_theme),
                ThemeMode.Dark to stringResource(R.string.use_dark_theme),
            ),
            selected = themeMode,
            onDismiss = { showThemeDialog = false },
            onChoose = {
                onThemeModeChange(it)
                showThemeDialog = false
            },
        )
    }

    if (showLanguageDialog) {
        ChoiceDialog(
            title = stringResource(R.string.app_language),
            description = stringResource(R.string.app_language_description, AppLanguageManager.displayName(uiLanguageTag, stringResource(R.string.system_default_language))),
            choices = listOf(
                AppLanguageManager.SYSTEM_LANGUAGE_TAG to
                    stringResource(R.string.system_default_language),
            ) + AppLanguageManager.supportedLanguages.map { it.tag to it.nativeName },
            selected = uiLanguageTag,
            onDismiss = { showLanguageDialog = false },
            onChoose = {
                showLanguageDialog = false
                onUiLanguageChange(it)
            },
        )
    }

    if (showSpeedDialog) {
        ChoiceDialog(
            title = stringResource(R.string.default_playback_speed),
            choices = listOf(0.5f to "0.5x", 0.75f to "0.75x", 1f to "1x", 1.25f to "1.25x", 1.5f to "1.5x", 2f to "2x"),
            selected = defaultPlaybackSpeed,
            onDismiss = { showSpeedDialog = false },
            onChoose = {
                onDefaultPlaybackSpeedChange(it)
                showSpeedDialog = false
            },
        )
    }
    if (showQualityDialog) {
        ChoiceDialog(
            title = stringResource(R.string.preferred_video_quality),
            choices = listOf(0 to stringResource(R.string.automatic), 2160 to "2160p", 1440 to "1440p", 1080 to "1080p", 720 to "720p", 480 to "480p", 360 to "360p"),
            selected = preferredVideoQuality,
            onDismiss = { showQualityDialog = false },
            onChoose = {
                onPreferredVideoQualityChange(it)
                showQualityDialog = false
            },
        )
    }
    if (showAudioQualityDialog) {
        ChoiceDialog(
            title = stringResource(R.string.preferred_audio_quality),
            choices = listOf(
                Int.MAX_VALUE to stringResource(R.string.high_quality),
                1 to stringResource(R.string.low_data),
            ),
            selected = preferredAudioBitrate,
            onDismiss = { showAudioQualityDialog = false },
            onChoose = {
                onPreferredAudioBitrateChange(it)
                showAudioQualityDialog = false
            },
        )
    }
    if (showAudioLanguageDialog) {
        ChoiceDialog(
            title = stringResource(R.string.primary_audio_language),
            choices = supportedAudioLanguageCodes.map { language ->
                language to audioLanguageDisplayName(language)
            },
            selected = preferredAudioLanguage,
            onDismiss = { showAudioLanguageDialog = false },
            onChoose = {
                onPreferredAudioLanguageChange(it)
                showAudioLanguageDialog = false
            },
        )
    }
    if (showTitleLanguageDialog) {
        ChoiceDialog(
            title = stringResource(R.string.video_title_language),
            choices = listOf(
                VideoTitleLanguageMode.Original to stringResource(R.string.prefer_original_title),
                VideoTitleLanguageMode.AppLanguage to stringResource(R.string.use_app_language_for_titles),
            ),
            selected = videoTitleLanguageMode,
            onDismiss = { showTitleLanguageDialog = false },
            onChoose = {
                onVideoTitleLanguageModeChange(it)
                showTitleLanguageDialog = false
            },
        )
    }

    if (showSubscriptionFetchDialog) {
        ChoiceDialog(
            title = stringResource(R.string.subscription_fetch_mode),
            choices = listOf(
                SubscriptionFetchMode.Fast to stringResource(R.string.subscription_fetch_fast),
                SubscriptionFetchMode.Complete to stringResource(
                    R.string.subscription_fetch_complete,
                ),
            ),
            selected = subscriptionFetchMode,
            onDismiss = { showSubscriptionFetchDialog = false },
            onChoose = {
                onSubscriptionFetchModeChange(it)
                showSubscriptionFetchDialog = false
            },
        )
    }
    if (showStorageManagement) {
        StorageManagementScreen(
            videos = libraryVideos,
            downloads = downloads,
            onDismiss = { showStorageManagement = false },
            onRemove = onRemoveDownloads,
            onExport = onExportDownloads,
        )
    }
    if (showYoutubeBackendDialog) {
        ChoiceDialog(
            title = stringResource(R.string.youtube_backend),
            choices = listOf(
                true to stringResource(R.string.newpipe_backend),
                false to stringResource(R.string.grayjay_plugin_backend),
            ),
            selected = preferNewPipeForYoutubePlayback,
            onDismiss = { showYoutubeBackendDialog = false },
            onChoose = {
                onPreferNewPipeForYoutubePlaybackChange(it)
                showYoutubeBackendDialog = false
            },
        )
    }
    if (showDuckVolumeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.reduced_playback_volume),
            choices = listOf(20, 25, 35, 45, 55, 65).map { percent ->
                percent to stringResource(R.string.reduced_playback_volume_value, percent)
            },
            selected = otherAudioDuckVolumePercent,
            onDismiss = { showDuckVolumeDialog = false },
            onChoose = {
                onOtherAudioDuckVolumeChange(it)
                showDuckVolumeDialog = false
            },
        )
    }
    if (showPairedComputers) {
        PairedComputersDialog(
            pcLink = pcLink,
            onScanQr = onScanPcPairingQr,
            onRemove = onRemovePairedComputer,
            onDismiss = { showPairedComputers = false },
        )
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    choices: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onChoose: (T) -> Unit,
    description: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                description?.let { value -> item { Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 12.dp)) } }
                items(choices.size) { index ->
                    val (value, label) = choices[index]
                    ListItem(
                        modifier = Modifier.padding(bottom = if (index < choices.lastIndex) 4.dp else 0.dp)
                            .dialogChoiceRow(index, choices.size).clickable { onChoose(value) },
                        headlineContent = { Text(label) },
                        leadingContent = {
                            RadioButton(selected = value == selected, onClick = null)
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun ToggleSetting(
    title: String,
    description: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    if (compactUi()) {
        CompactSettingRow(title, description, onClick = { onCheckedChange(!checked) }) {
            AdaptiveSwitch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
        }
        return
    }
    val compact = rememberDevicePerformanceProfile().compactContent
    if (compact) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(settingsHighlightedText(title), style = MaterialTheme.typography.labelLarge)
                Text(
                    settingsHighlightedText(description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            AdaptiveSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
            )
        }
        return
    }
    StandardSettingRow(
        title = title,
        description = description,
        leading = { Icon(icon, contentDescription = null) },
        trailing = {
            AdaptiveSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
            )
        },
    )
}

@Composable
internal fun LinkSetting(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    if (compactUi()) {
        CompactSettingRow(title, description, onClick = onClick, modifier = Modifier.testTag(testTag)) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = stringResource(R.string.open_item, title), modifier = Modifier.size(20.dp))
        }
        return
    }
    val compact = rememberDevicePerformanceProfile().compactContent
    if (compact) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(settingsHighlightedText(title), style = MaterialTheme.typography.labelLarge)
                Text(
                    settingsHighlightedText(description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.open_item, title),
                modifier = Modifier.size(20.dp),
            )
        }
        return
    }
    StandardSettingRow(
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick),
        title = title,
        description = description,
        leading = { Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) },
        trailing = {
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.open_item, title),
            )
        },
    )
}
