package com.futo.platformplayer.compose

import android.Manifest
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import com.futo.platformplayer.compose.ui.GrayjayApp
import com.futo.platformplayer.compose.ui.GrayjayAppActions
import com.futo.platformplayer.compose.ui.DownloadMediaType
import com.futo.platformplayer.compose.ui.DownloadStatus
import com.futo.platformplayer.compose.ui.DownloadUiModel
import com.futo.platformplayer.compose.ui.ThemeMode
import com.futo.platformplayer.compose.ui.ReleaseUpdateUiModel
import com.futo.platformplayer.compose.ui.UpdateDownloadUiModel
import com.futo.platformplayer.compose.update.GrayjoyUpdateInstaller
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import com.futo.platformplayer.compose.ui.isSpotifyOnly
import com.futo.platformplayer.compose.playback.PictureInPictureActionReceiver
import com.futo.platformplayer.compose.jobs.GrayjoyActiveJobsService
import com.futo.platformplayer.compose.jobs.activeJobsSnapshot
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import com.futo.platformplayer.compose.downloads.InsufficientStorageException
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.media3.ui.PlayerView
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {
    private val grayjayViewModel by lazy { (application as GrayjoyApplication).playbackViewModel }
    private var pendingSourceUrl by mutableStateOf<String?>(null)
    private var pendingDatabaseImportUri by mutableStateOf<Uri?>(null)
    private var pendingExternalContentUrl by mutableStateOf<String?>(null)
    private var pendingPcPairingUrl by mutableStateOf<String?>(null)
    private var pictureInPictureMode by mutableStateOf(false)
    private var guidedLauncherRequest by mutableStateOf(0)
    private var guidedExternalRequest by mutableStateOf(0)
    private var pictureInPictureEntryPending = false
    private var pictureInPictureSourceRect: Rect? = null
    private var playerFullscreen = false
    private var playerExpanded by mutableStateOf(false)
    private var playerLandscapeFullscreen = false
    private val pictureInPictureSupported by lazy {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    private val updateInstaller by lazy { GrayjoyUpdateInstaller(this) }
    private var pendingUpdateApk: File? = null
    private var updateDownloadState by mutableStateOf<UpdateDownloadUiModel?>(null)
    private var updateDownloadJob: Job? = null
    private var updateDownloadGeneration = 0L
    private val unknownSourcesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        installPendingUpdateIfAllowed()
    }
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageManager.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        guidedLauncherRequest = savedInstanceState?.getInt("guidedLauncherRequest") ?: 0
        guidedExternalRequest = savedInstanceState?.getInt("guidedExternalRequest") ?: 0
        requestedOrientation = appOrientationForWindow(
            supportsResponsiveLayout = resources.configuration.smallestScreenWidthDp >= 600,
        )
        acceptPendingLaunchActions(launchActionsForCreation(savedInstanceState) { intent.launchActions() })
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Compose places content using animated IME insets. Prevent ViewRoot from also
            // panning the entire window when the focused channel header changes position.
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        }
        // UI state collection stops at onStop. Job notifications must keep following progress
        // while the screen is locked or another app is in front, and disappear on completion.
        lifecycleScope.launch {
            combine(grayjayViewModel.uiState, snapshotFlow { updateDownloadState }) { state, update ->
                activeJobsSnapshot(this@MainActivity, state, update)
            }.distinctUntilChanged().collect { jobs ->
                if (jobs.count > 0) {
                    GrayjoyActiveJobsService.update(
                        this@MainActivity, jobs.count, jobs.percent / 100f, jobs.description,
                    )
                } else {
                    GrayjoyActiveJobsService.stop(this@MainActivity)
                }
            }
        }
        setContent {
            val viewModel = grayjayViewModel
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var notificationPermissionRequestedThisSession by remember {
                mutableStateOf(false)
            }
            var showJobNotificationSettings by remember { mutableStateOf(false) }
            val databaseImportPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri ->
                uri?.let(viewModel::prepareDatabaseImport)
            }
            val newPipeImportPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri ->
                uri?.let(viewModel::prepareNewPipeImport)
            }
            val sourceLoginLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                if (result.resultCode == RESULT_OK) {
                    result.data?.getStringExtra(SourceLoginActivity.EXTRA_SOURCE_ID)
                        ?.let(viewModel::reloadSourceAuthentication)
                }
            }
            val sourceQrLauncher = rememberLauncherForActivityResult(
                ScanContract(),
            ) { result ->
                result.contents?.let(viewModel::installSourceFromQr)
            }
            val pcQrLauncher = rememberLauncherForActivityResult(
                ScanContract(),
            ) { result ->
                result.contents?.let { payload ->
                    val message = if (viewModel.pairComputerFromQr(payload)) {
                        R.string.computer_paired
                    } else {
                        R.string.invalid_pc_pairing_qr
                    }
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                }
            }
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) {
                notificationPermissionPreferences.edit()
                    .putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true)
                    .apply()
            }
            val crashStoragePermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted -> viewModel.setCrashLogsDownloadsCopy(granted) }

            LaunchedEffect(uiState.keepScreenAwake) {
                if (uiState.keepScreenAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(
                uiState.pictureInPictureEnabled,
                uiState.nowPlaying.video?.id,
                uiState.playback.isPlaying,
                uiState.playback.isBuffering,
                uiState.nowPlaying.isLoadingPlayback,
                uiState.playback.currentVideoWidth,
                uiState.playback.currentVideoHeight,
                pictureInPictureMode,
            ) {
                updatePictureInPictureParams()
            }

            LaunchedEffect(pendingSourceUrl) {
                pendingSourceUrl?.let(viewModel::installSource)
                pendingSourceUrl = null
            }
            LaunchedEffect(pendingDatabaseImportUri) {
                pendingDatabaseImportUri?.let(viewModel::prepareDatabaseImport)
                pendingDatabaseImportUri = null
            }
            LaunchedEffect(pendingExternalContentUrl) {
                pendingExternalContentUrl?.let { url ->
                    val owner = intent.getStringExtra(com.futo.platformplayer.compose.background.LiveReminders.PROFILE_EXTRA)
                    intent.removeExtra(com.futo.platformplayer.compose.background.LiveReminders.PROFILE_EXTRA)
                    if (owner != null) viewModel.openLiveNotification(owner, url) else viewModel.openExternalUrl(url)
                }
                pendingExternalContentUrl = null
            }
            LaunchedEffect(pendingPcPairingUrl) {
                pendingPcPairingUrl?.let { payload ->
                    val message = if (viewModel.pairComputerFromQr(payload)) {
                        R.string.computer_paired
                    } else {
                        R.string.invalid_pc_pairing_qr
                    }
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                }
                pendingPcPairingUrl = null
            }
            val activeJobCount = activeJobsSnapshot(
                this@MainActivity, uiState, updateDownloadState,
            ).count
            LaunchedEffect(
                uiState.nowPlaying.video?.id,
                activeJobCount,
                uiState.pcLink.pairedComputers.size,
            ) {
                val notificationPreviouslyRequested = notificationPermissionPreferences
                    .getBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, false)
                val canRetryForActiveJob = activeJobCount > 0 &&
                    !notificationPermissionRequestedThisSession &&
                    (
                        !notificationPreviouslyRequested ||
                            androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS,
                            )
                        )
                if (
                    (
                        uiState.nowPlaying.video != null ||
                            activeJobCount > 0 ||
                            uiState.pcLink.pairedComputers.isNotEmpty()
                        ) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED &&
                    (!notificationPreviouslyRequested || canRetryForActiveJob)
                ) {
                    notificationPermissionRequestedThisSession = true
                    notificationPermissionPreferences.edit()
                        .putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true)
                        .apply()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (
                    activeJobCount > 0 &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED &&
                    notificationPreviouslyRequested &&
                    !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) &&
                    !notificationPermissionRequestedThisSession
                ) {
                    notificationPermissionRequestedThisSession = true
                    showJobNotificationSettings = true
                }
            }

            val systemInDarkTheme = isSystemInDarkTheme()
            val darkTheme = when (uiState.themeMode) {
                ThemeMode.System -> systemInDarkTheme
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            LaunchedEffect(darkTheme) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            val appActions = remember(viewModel) {
                GrayjayAppActions().apply {
                    onUiLanguageChange = { languageTag ->
                        if (languageTag != AppLanguageManager.selectedLanguageTag(this@MainActivity)) {
                            AppLanguageManager.setSelectedLanguageTag(this@MainActivity, languageTag)
                            viewModel.refreshVideoTitleLanguageConfiguration()
                            window.decorView.post { recreate() }
                        }
                    }
                    onDarkThemeChange = viewModel::setDarkThemeEnabled
                    onThemeModeChange = viewModel::setThemeMode
                    onFullscreenPresentationChanged = ::setFullscreenPresentation
                    onDynamicColorsChange = viewModel::setDynamicColorsEnabled
                    onPrivateSessionChange = viewModel::setPrivateSessionEnabled
                    onOpenVideo = viewModel::openVideo
                    onPlaySearchResults = viewModel::playSearchResults
                    onPlayerExpandedChange = { playerExpanded = it; viewModel.setPlaybackVisualizationVisible(it) }
                    onDismissVideoOpenDialog = viewModel::dismissVideoOpenDialog
                    onLoadChannel = viewModel::loadChannel
                    onChannelTabSelected = viewModel::selectChannelTab
                    onHomeFeedSelected = viewModel::selectHomeFeed
                    onYoutubeChartCategorySelected = viewModel::selectYoutubeChartCategory
                    onHomeBrowseTabSelected = viewModel::selectHomeBrowseTab
                    onHomeBrowseOptionSelected = viewModel::selectHomeBrowseOption
                    onRefreshHome = viewModel::refreshHome
                    onLoadMoreHome = viewModel::loadMoreHome
                    onPlayQueue = viewModel::playQueue
                    onQueueVideos = viewModel::enqueueVideos
                    onPlayNext = viewModel::playNext
                    onPlayPlaylist = viewModel::playPlaylist
                    onPlayPlaylistFrom = viewModel::playPlaylistFrom
                    onTogglePlayback = viewModel::togglePlayback
                    onSkipToNext = viewModel::skipToNext
                    onSkipToPrevious = viewModel::skipToPrevious
                    onSeekPlaybackBy = viewModel::seekPlaybackBy
                    onPlaybackSpeedChange = viewModel::setPlaybackSpeed
                    onSpeedHoldStart = viewModel::startSpeedHold
                    onSpeedHoldEnd = viewModel::endSpeedHold
                    onUseChannelPlaybackSpeed = viewModel::useChannelPlaybackSpeedForCurrentVideo
                    onChannelPlaybackSpeedChange = viewModel::setChannelPlaybackSpeed
                    onVideoQualityChange = viewModel::setVideoQuality
                    onAudioLanguageChange = viewModel::setAudioLanguage
                    onCaptionsEnabledChange = viewModel::setCaptionsEnabled
                    onSubtitleLanguageChange = viewModel::setSubtitleLanguage
                    onRetryPlayback = viewModel::retryPlayback
                    onStoryboardLoadFailure = viewModel::refreshStoryboard
                    onClosePlayback = viewModel::closePlayback
                    onToggleWatchLater = viewModel::toggleWatchLater
                    onToggleDownloaded = viewModel::toggleDownloaded
                    onToggleAudioDownloaded = viewModel::toggleAudioDownloaded
                    onDownloadVideo = viewModel::downloadVideo
                    onDownloadAudio = viewModel::downloadAudio
                    onDownloadVideos = viewModel::downloadVideos
                    onDownloadPlaylist = viewModel::downloadPlaylist
                    onCancelDownloadPlaylist = viewModel::cancelPlaylistDownload
                    onCancelActiveDownloads = viewModel::cancelActiveDownloads
                    onCancelMediaExport = viewModel::cancelMediaExport
                    onPlaylistAutomaticDownloadChange = viewModel::setPlaylistAutomaticDownload
                    onLoadRemotePlaylist = viewModel::loadRemotePlaylist
                    onLoadMoreRemotePlaylist = viewModel::loadMoreRemotePlaylist
                    onPlayRemotePlaylist = viewModel::playRemotePlaylist
                    onPlayRemotePlaylistFrom = viewModel::playRemotePlaylistFrom
                    onDownloadRemotePlaylist = viewModel::downloadRemotePlaylist
                    onCancelDownloadRemotePlaylist = viewModel::cancelRemotePlaylistDownload
                    onCreateLocalPlaylistFromRemote = viewModel::createLocalPlaylistFromRemote
                    onCreatePlaylist = viewModel::createPlaylist
                    onRenamePlaylist = viewModel::renamePlaylist
                    onPlaylistShuffleChange = viewModel::setPlaylistShuffled
                    onPlaylistPlaybackOrderChange = viewModel::updatePlaylistPlaybackOrder
                    onAddVideosToPlaylist = viewModel::addVideosToPlaylist
                    onRemoveVideosFromPlaylist = viewModel::removeVideosFromPlaylist
                    onReorderPlaylist = viewModel::reorderPlaylist
                    onPlayPlaylistOrder = viewModel::playPlaylistOrder
                    onRemoveVideosFromHistory = viewModel::removeVideosFromHistory
                    onRequestHistoryMusicClassification = viewModel::requestHistoryMusicClassification
                    onShortsPrefetchWindowChanged = viewModel::updateShortsPrefetchWindow
                    onRemoveDownloads = viewModel::removeDownloads
                    onRemovePlaylists = viewModel::removePlaylists
                    onExportDownloads = viewModel::exportDownloads
                    onSeekPlayback = viewModel::seekPlayback
                    onSeekPreviewChange = viewModel::setSeekPreviewActive
                    onResumeFromHistory = viewModel::resumePlaybackFromHistory
                    onSourceEnabledChange = viewModel::setSourceEnabled
                    onInstallSource = viewModel::installSource
                    onScanSourceQr = {
                        ScanOptions().apply {
                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            setPrompt(getString(R.string.scan_source_qr_description))
                            setOrientationLocked(true)
                            setCameraId(0)
                            setBeepEnabled(false)
                            setBarcodeImageEnabled(false)
                            setCaptureActivity(QRCaptureActivity::class.java)
                        }.let(sourceQrLauncher::launch)
                    }
                    onRefreshSource = viewModel::refreshSource
                    onClearSourceCache = viewModel::clearSourceCache
                    onRemoveSource = viewModel::removeSource
                    onLoginSource = { source ->
                        sourceLoginLauncher.launch(
                            SourceLoginActivity.intent(
                                context = this@MainActivity,
                                sourceId = source.id,
                                pluginId = source.engineId,
                                configUrl = source.pluginConfigUrl,
                                profileId = viewModel.uiState.value.activeProfileId,
                            ),
                        )
                    }
                    onLogoutSource = viewModel::clearSourceAuthentication
                    onRefreshSourceAccount = viewModel::refreshSourceAccount
                    onYoutubePlaybackAccountChanged = viewModel::reloadYoutubePlaybackAccount
                    onImportYoutube = viewModel::importYoutubeAccount
                    onDismissYoutubeImport = viewModel::dismissYoutubeImport
                    onYoutubeImportScheduleChange = viewModel::setYoutubeImportSchedule
                    onCancelYoutubeImportJobs = viewModel::cancelYoutubeImportJobs
                    onSearchQueryChange = viewModel::setSearchQuery
                    onSearchSubmit = viewModel::submitSearch
                    onResolveRecognizedSong = viewModel::resolveRecognizedSong
                    onOpenRecognizedSong = viewModel::openRecognizedSong
                    onSourceFilterSelectionChange = viewModel::setSourceFilterSelection
                    onLoadMoreSearch = viewModel::loadMoreSearch
                    onLoadMoreChannel = viewModel::loadMoreChannel
                    onChannelSearchQueryChange = viewModel::setChannelSearchQuery
                    onLoadMoreChannelSearch = viewModel::loadMoreChannelSearch
                    onLoadFollowingComplete = { viewModel.loadFollowingComplete() }
                    onRefreshFollowing = { viewModel.loadFollowingComplete(forceRefresh = true) }
                    onLoadMoreRecommendations = viewModel::loadMoreRecommendations
                    onLoadMoreComments = viewModel::loadMoreComments
                    onOpenCommentReplies = viewModel::openCommentReplies
                    onDismissCommentReplies = viewModel::dismissCommentReplies
                    onLoadMoreCommentReplies = viewModel::loadMoreCommentReplies
                    onToggleFollowing = viewModel::toggleFollowing
                    onCreatorFollowedChange = viewModel::setCreatorFollowed
                    onChooseDatabaseImport = { databaseImportPicker.launch(arrayOf("*/*")) }
                    onChooseNewPipeImport = {
                        newPipeImportPicker.launch(
                            arrayOf("application/zip", "application/x-sqlite3", "application/json", "*/*"),
                        )
                    }
                    onExportLibrary = viewModel::exportLibrary
                    onRetryDatabaseImport = viewModel::retryDatabaseImport
                    onConfirmDatabaseImport = viewModel::confirmDatabaseImport
                    onDismissDatabaseImport = viewModel::dismissDatabaseImport
                    onTrustUnverifiedSource = viewModel::trustUnverifiedSource
                    onRejectUnverifiedSource = viewModel::rejectUnverifiedSource
                    onSwitchProfile = viewModel::switchProfile
                    onConfigureSourceProfiles = viewModel::configureSourceProfiles
                    onCreateProfile = viewModel::createProfile
                    onVerifyProfilePin = viewModel::verifyProfilePin
                    onRenameProfile = viewModel::renameProfile
                    onSetProfileDeviceCredentialProtection = viewModel::setProfileDeviceCredentialProtection
                    onDeleteProfile = viewModel::deleteProfile
                    onDefaultPlaybackSpeedChange = viewModel::setDefaultPlaybackSpeed
                    onPerChannelPlaybackSpeedChange = viewModel::setPerChannelPlaybackSpeedEnabled
                    onHoldToSpeedChange = viewModel::setHoldToSpeedEnabled
                    onAudioNormalizationChange = viewModel::setAudioNormalizationEnabled
                    onAudioNormalizationTargetChange = viewModel::setAudioNormalizationTarget
                    onOneHandedPlayerChange = viewModel::setOneHandedPlayerEnabled
                    onPlayQueuedVideo = viewModel::playQueuedVideo
                    onSponsorBlockEnabledChange = viewModel::setSponsorBlockEnabled
                    onSponsorBlockAutomaticSkipChange = viewModel::setSponsorBlockAutomaticSkip
                    onSponsorBlockSkipNoticesEnabledChange = viewModel::setSponsorBlockSkipNoticesEnabled
                    onSponsorBlockCategoriesChange = viewModel::setSponsorBlockCategories
                    onChannelSponsorBlockOverrideChange = viewModel::setChannelSponsorBlockOverride
                    onVideoSponsorBlockOverrideChange = viewModel::setVideoSponsorBlockOverride
                    onPreferredVideoQualityChange = viewModel::setPreferredVideoQuality
                    onPreferredAudioBitrateChange = viewModel::setPreferredAudioBitrate
                    onPreferredAudioLanguageChange = viewModel::setPreferredAudioLanguage
                    onPreferOriginalAudioChange = viewModel::setPreferOriginalAudio
                    onPreferNewPipeForYoutubePlaybackChange = viewModel::setPreferNewPipeForYoutubePlayback
                    onSubscriptionFetchModeChange = viewModel::setSubscriptionFetchMode
                    onVideoTitleLanguageModeChange = viewModel::setVideoTitleLanguageMode
                    onStickyCaptionsChange = viewModel::setStickyCaptionsEnabled
                    onShowRecommendationsChange = viewModel::setShowRecommendations
                    onSearchHistoryChange = viewModel::setSearchHistoryEnabled
                    onGroupHistoryByPlaylistChange = viewModel::setGroupHistoryByPlaylist
                    onToggleLiked = viewModel::toggleLiked
                    onCrashLoggingChange = viewModel::setCrashLoggingEnabled
                    onCrashLogsDownloadsCopyChange = { enabled ->
                        if (
                            enabled && Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            crashStoragePermissionLauncher.launch(
                                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                            )
                        } else viewModel.setCrashLogsDownloadsCopy(enabled)
                    }
                    onKeepScreenAwakeChange = viewModel::setKeepScreenAwake
                    onPictureInPictureChange = viewModel::setPictureInPictureEnabled
                    onAutomaticPlaylistDownloadsChange =
                        viewModel::setAutomaticPlaylistDownloadsEnabled
                    onStartChromecastDiscovery = viewModel::startChromecastDiscovery
                    onConnectChromecast = viewModel::connectChromecast
                    onDisconnectChromecast = viewModel::disconnectChromecast
                    onOtherAudioDuckingChange = viewModel::setOtherAudioDuckingEnabled
                    onOtherAudioDuckVolumeChange = viewModel::setOtherAudioDuckVolumePercent
                    onScanPcPairingQr = {
                        ScanOptions().apply {
                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            setPrompt(getString(R.string.scan_pc_pairing_qr))
                            setOrientationLocked(true)
                            setCameraId(0)
                            setBeepEnabled(false)
                            setBarcodeImageEnabled(false)
                            setCaptureActivity(QRCaptureActivity::class.java)
                        }.let(pcQrLauncher::launch)
                    }
                    onRemovePairedComputer = viewModel::removePairedComputer
                    onPlayFromComputer = viewModel::playFromComputer
                    onToggleComputerPlayback = viewModel::toggleComputerPlayback
                    onPreviousComputerPlayback = viewModel::skipComputerPlaybackPrevious
                    onNextComputerPlayback = viewModel::skipComputerPlaybackNext
                    onSeekComputerPlayback = viewModel::seekComputerPlayback
                    onExternalNavigationHandled = viewModel::consumeExternalNavigation
                    onCheckForUpdates = viewModel::checkForUpdates
                    onInstallUpdate = ::downloadAndInstallUpdate
                    onCancelUpdateDownload = ::cancelUpdateDownload
                    onHydrateVideoMetadata = viewModel::hydrateVideoMetadata
                    onHydrateChannelArtwork = viewModel::hydrateChannelArtwork
                    onBrainrotShortsChange = viewModel::setBrainrotShortsEnabled
                    onYoutubeAutoplayChange = viewModel::setYoutubeAutoplayEnabled
                    onRebuildContentCaches = viewModel::rebuildContentCaches
                }
            }
            val deviceRotation = rememberPlayerDeviceRotation(playerExpanded && !pictureInPictureMode)
            GrayjayTheme(
                darkTheme = darkTheme,
                dynamicColor = uiState.dynamicColorsEnabled,
                musicProfile = uiState.sources.isSpotifyOnly(),
                sourceAccentColor = uiState.profiles.firstOrNull { it.id == uiState.activeProfileId && it.sourceId.isNotBlank() }
                    ?.sourceAccentColor?.takeIf { it != 0L },
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.futo.platformplayer.compose.ui.LocalManualSponsorSkip provides
                        com.futo.platformplayer.compose.ui.ManualSponsorSkip(
                            uiState.sponsorBlockManualSegment, viewModel::skipCurrentSponsorSegment),
                    com.futo.platformplayer.compose.ui.LocalYoutubeAutoplay provides
                        com.futo.platformplayer.compose.ui.YoutubeAutoplayControls(uiState.youtubeAutoplay, viewModel::cancelYoutubeAutoplay),
                ) {
                com.futo.platformplayer.compose.onboarding.GuidedSetupHost(
                    state = uiState, actions = appActions,
                    allowStartupDialogs = intent.action == Intent.ACTION_MAIN,
                    launcherRequest = guidedLauncherRequest,
                    externalRequest = guidedExternalRequest,
                ) {
                GrayjayApp(
                    uiState = uiState,
                    player = viewModel.player,
                    actions = appActions,
                    uiLanguageTag = remember {
                        AppLanguageManager.selectedLanguageTag(this@MainActivity)
                    },
                    isDarkTheme = darkTheme,
                    updateDownload = updateDownloadState,
                    deviceIsLandscape = deviceRotation.landscape,
                    automaticPlayerRotationEnabled = deviceRotation.enabled,
                    pictureInPictureMode = pictureInPictureMode,
                )
                }
                }
                if (showJobNotificationSettings) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showJobNotificationSettings = false },
                        title = {
                            androidx.compose.material3.Text(
                                getString(R.string.enable_job_notifications_title),
                            )
                        },
                        text = {
                            androidx.compose.material3.Text(
                                getString(R.string.enable_job_notifications_body),
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.Button(
                                onClick = {
                                    showJobNotificationSettings = false
                                    startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
                                    )
                                },
                            ) {
                                androidx.compose.material3.Text(
                                    getString(R.string.open_notification_settings),
                                )
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { showJobNotificationSettings = false },
                            ) {
                                androidx.compose.material3.Text(getString(R.string.not_now))
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ForegroundWorkBudget.enter(devicePerformanceProfile(applicationContext).isLowEnd)
        pictureInPictureEntryPending = false
        if (!isInPictureInPictureMode) pictureInPictureMode = false
        applyPlayerStatusBarVisibility()
        grayjayViewModel.setAppForeground(true)
        window.decorView.post {
            capturePictureInPictureSourceRect()
            updatePictureInPictureParams()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("guidedLauncherRequest", guidedLauncherRequest)
        outState.putInt("guidedExternalRequest", guidedExternalRequest)
        PendingLaunchActions(pendingSourceUrl, pendingDatabaseImportUri?.toString(),
            pendingExternalContentUrl, pendingPcPairingUrl).saveTo(outState)
        super.onSaveInstanceState(outState)
    }

    private fun acceptPendingLaunchActions(actions: PendingLaunchActions) {
        pendingSourceUrl = actions.sourceUrl
        pendingDatabaseImportUri = actions.importUri?.let(Uri::parse)
        pendingExternalContentUrl = actions.contentUrl
        pendingPcPairingUrl = actions.pairingUrl
    }

    override fun onPause() {
        ForegroundWorkBudget.leave()
        grayjayViewModel.setAppForeground(false)
        if (!pictureInPictureEntryPending && !pictureInPictureMode && !isInPictureInPictureMode) {
            WindowCompat.getInsetsController(window, window.decorView)
                .show(WindowInsetsCompat.Type.statusBars())
        }
        super.onPause()
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        ForegroundWorkBudget.touch()
        return super.dispatchTouchEvent(event)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!shouldEnterPictureInPicture(grayjayViewModel.uiState.value, pictureInPictureSupported)) {
            pictureInPictureEntryPending = false
            return
        }
        pictureInPictureEntryPending = runCatching {
            capturePictureInPictureSourceRect()
            val params = buildPictureInPictureParams()
            setPictureInPictureParams(params)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) enterPictureInPictureMode(params) else true
        }.getOrElse {
            com.futo.platformplayer.compose.diagnostics.DiagnosticLog.w("MainActivity", "Picture-in-picture could not be started.", it)
            false
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pictureInPictureEntryPending = false
        pictureInPictureMode = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            setFullscreenPresentation(fullscreen = false, portraitVideo = false)
        } else {
            // Lifecycle is still CREATED both when Android closes the PiP window and when the
            // user expands it back into this Activity. Treating CREATED as a dismissal therefore
            // closed the real playback while Grayjoy was returning to the foreground. A genuine
            // PiP close finishes the Activity and clears its ViewModel/player naturally; a normal
            // expansion must leave Now Playing untouched.
            window.decorView.post {
                capturePictureInPictureSourceRect()
                updatePictureInPictureParams()
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!playerFullscreen) {
            val orientation = appOrientationForWindow(
                supportsResponsiveLayout = newConfig.smallestScreenWidthDp >= 600,
            )
            if (requestedOrientation != orientation) requestedOrientation = orientation
        }
        window.decorView.post {
            capturePictureInPictureSourceRect()
            updatePictureInPictureParams()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyPlayerStatusBarVisibility()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) guidedLauncherRequest++
        else if (intent.data != null) guidedExternalRequest++
        acceptPendingLaunchActions(intent.launchActions())
    }

    private fun downloadAndInstallUpdate(update: ReleaseUpdateUiModel) {
        val url = update.releaseApkUrl ?: return
        if (updateDownloadJob?.isActive == true &&
            updateDownloadState?.versionName == update.versionName
        ) return
        cancelUpdateDownload()
        val generation = updateDownloadGeneration
        pendingUpdateApk = null
        updateDownloadState = UpdateDownloadUiModel(versionName = update.versionName)
        Toast.makeText(this, R.string.update_download_started, Toast.LENGTH_SHORT).show()
        updateDownloadJob = lifecycleScope.launch {
            try {
                val apk = updateInstaller.download(update.versionName, url) { downloaded, total ->
                    withContext(Dispatchers.Main.immediate) {
                        if (generation != updateDownloadGeneration) return@withContext
                        updateDownloadState = UpdateDownloadUiModel(
                            versionName = update.versionName,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                        )
                    }
                }
                if (generation != updateDownloadGeneration) return@launch
                pendingUpdateApk = apk
                updateDownloadState = null
                com.futo.platformplayer.compose.jobs.notifyJobFinished(this@MainActivity, R.string.update_download_job_title)
                installPendingUpdateIfAllowed()
            } catch (_: CancellationException) {
                if (generation == updateDownloadGeneration) updateDownloadState = null
            } catch (_: InsufficientStorageException) {
                if (generation != updateDownloadGeneration) return@launch
                updateDownloadState = null
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.job_stopped_low_storage),
                    Toast.LENGTH_LONG,
                ).show()
            } catch (_: Throwable) {
                if (generation != updateDownloadGeneration) return@launch
                updateDownloadState = null
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.update_download_failed),
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                if (generation == updateDownloadGeneration) updateDownloadJob = null
            }
        }
    }

    private fun cancelUpdateDownload() {
        updateDownloadGeneration++
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateDownloadState = null
    }

    private fun installPendingUpdateIfAllowed() {
        val apk = pendingUpdateApk ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()
        ) {
            unknownSourcesLauncher.launch(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName"),
                ),
            )
            return
        }
        startActivity(updateInstaller.installIntent(apk))
        pendingUpdateApk = null
    }

    private val notificationPermissionPreferences by lazy {
        getSharedPreferences(NOTIFICATION_PERMISSION_PREFERENCES, MODE_PRIVATE)
    }

    private fun setFullscreenPresentation(fullscreen: Boolean, portraitVideo: Boolean) {
        playerFullscreen = fullscreen
        playerLandscapeFullscreen = fullscreen && !portraitVideo
        val playerOrientation = fullscreenPlayerOrientation(
            fullscreen = fullscreen,
            portraitVideo = portraitVideo,
            supportsResponsiveLayout = resources.configuration.smallestScreenWidthDp >= 600,
        )
        if (requestedOrientation != playerOrientation) {
            // USER_LANDSCAPE honors Android's rotation lock within the fullscreen player.
            requestedOrientation = playerOrientation
        }
        applyPlayerStatusBarVisibility()
    }

    private fun updatePictureInPictureParams() {
        if (!pictureInPictureSupported) return
        if (!pictureInPictureMode) capturePictureInPictureSourceRect()
        runCatching { setPictureInPictureParams(buildPictureInPictureParams()) }
    }

    private fun buildPictureInPictureParams(): PictureInPictureParams {
        val state = grayjayViewModel.uiState.value
        val hasVideo = state.nowPlaying.video != null &&
            state.playback.currentVideoId != null
        val autoEnter = shouldEnterPictureInPicture(state, pictureInPictureSupported)
        val videoSize = if (state.nowPlaying.video?.playbackAudioOnly == true) {
            16 to 9
        } else {
            normalizedPictureInPictureAspectRatio(
                state.playback.currentVideoWidth ?: grayjayViewModel.player.videoSize.width,
                state.playback.currentVideoHeight ?: grayjayViewModel.player.videoSize.height,
            )
        }
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(videoSize.first, videoSize.second))
            .apply {
                pictureInPictureSourceRect
                    ?.takeUnless { it.isEmpty }
                    ?.let(::setSourceRectHint)
                setActions(
                    if (hasVideo) listOf(pictureInPicturePlayPauseAction(state.playback.isPlaying))
                    else emptyList(),
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(autoEnter)
                    setSeamlessResizeEnabled(true)
                }
            }
            .build()
    }

    private fun pictureInPicturePlayPauseAction(isPlaying: Boolean): RemoteAction {
        val label = getString(if (isPlaying) R.string.pause else R.string.play)
        return RemoteAction(
            Icon.createWithResource(
                this,
                if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
            ),
            label,
            label,
            PictureInPictureActionReceiver.togglePlaybackIntent(this),
        )
    }

    private fun capturePictureInPictureSourceRect() {
        if (pictureInPictureMode) return
        val playerView = window.decorView.findVisiblePlayerView() ?: return
        if (playerView.width <= 1 || playerView.height <= 1) return
        val location = IntArray(2)
        playerView.getLocationInWindow(location)
        pictureInPictureSourceRect = Rect(
            location[0],
            location[1],
            location[0] + playerView.width,
            location[1] + playerView.height,
        )
    }

    private fun applyPlayerStatusBarVisibility() {
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (playerLandscapeFullscreen) hide(WindowInsetsCompat.Type.statusBars())
            else show(WindowInsetsCompat.Type.statusBars())
            if (playerFullscreen) hide(WindowInsetsCompat.Type.navigationBars())
            else show(WindowInsetsCompat.Type.navigationBars())
        }
        @Suppress("DEPRECATION")
        if (playerFullscreen) {
            window.decorView.systemUiVisibility =
                android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        } else {
            window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
    }

    private companion object {
        const val NOTIFICATION_PERMISSION_PREFERENCES = "notification_permission"
        const val KEY_NOTIFICATION_PERMISSION_REQUESTED = "requested"
    }
}

private fun View.findVisiblePlayerView(): PlayerView? {
    if (this is PlayerView && isShown && alpha > 0f) return this
    if (this !is ViewGroup) return null
    for (index in 0 until childCount) {
        getChildAt(index).findVisiblePlayerView()?.let { return it }
    }
    return null
}

internal fun normalizedPictureInPictureAspectRatio(width: Int, height: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return 16 to 9
    val ratio = width.toDouble() / height.toDouble()
    return when {
        ratio > 2.38 -> 16 to 9
        ratio < 0.43 -> 9 to 16
        else -> width to height
    }
}

internal fun shouldEnterPictureInPicture(
    state: com.futo.platformplayer.compose.ui.GrayjayUiState,
    supportedByDevice: Boolean = true,
): Boolean =
    shouldEnterPictureInPicture(
        enabled = state.pictureInPictureEnabled,
        hasVideo = state.nowPlaying.video != null,
        audioOnly = state.nowPlaying.video?.playbackAudioOnly == true,
        isPlaying = state.playback.isPlaying,
        isBuffering = state.playback.isBuffering,
        isLoading = state.nowPlaying.isLoadingPlayback,
        isCasting = state.chromecast.isConnected || state.chromecast.isConnecting,
        supportedByDevice = supportedByDevice,
    )

internal fun shouldEnterPictureInPicture(
    enabled: Boolean,
    hasVideo: Boolean,
    audioOnly: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isLoading: Boolean,
    isCasting: Boolean = false,
    supportedByDevice: Boolean = true,
): Boolean = supportedByDevice && enabled && hasVideo && !isCasting

internal fun fullscreenPlayerOrientation(
    fullscreen: Boolean,
    portraitVideo: Boolean,
    supportsResponsiveLayout: Boolean = false,
): Int = when {
    fullscreen && !portraitVideo -> ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
    fullscreen -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    supportsResponsiveLayout -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
}

internal fun appOrientationForWindow(supportsResponsiveLayout: Boolean): Int =
    if (supportsResponsiveLayout) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

internal data class DownloadCompletionKey(
    val profileId: String,
    val videoId: String,
    val mediaType: DownloadMediaType,
)

internal data class DownloadCompletionTransition(
    val pending: Set<DownloadCompletionKey>,
    val showCompletionToast: Boolean,
)

internal fun updateDownloadCompletionBatch(
    pending: Set<DownloadCompletionKey>,
    downloads: Collection<DownloadUiModel>,
): DownloadCompletionTransition {
    val active = downloads.flatMapTo(mutableSetOf()) { download ->
        val mediaTypes = when {
            download.status == DownloadStatus.Removing -> emptySet()
            download.activeMediaTypes.isNotEmpty() -> download.activeMediaTypes
            download.isActive -> setOf(download.mediaType)
            else -> emptySet()
        }
        mediaTypes.map { mediaType ->
            DownloadCompletionKey(download.profileId, download.videoId, mediaType)
        }
    }
    val completed = downloads.flatMapTo(mutableSetOf()) { download ->
        val mediaTypes = when {
            download.completedMediaTypes.isNotEmpty() -> download.completedMediaTypes
            download.status == DownloadStatus.Completed -> setOf(download.mediaType)
            else -> emptySet()
        }
        mediaTypes.map { mediaType ->
            DownloadCompletionKey(download.profileId, download.videoId, mediaType)
        }
    }
    val observed = pending + active
    if (active.isNotEmpty()) {
        return DownloadCompletionTransition(observed, showCompletionToast = false)
    }
    return DownloadCompletionTransition(
        pending = emptySet(),
        showCompletionToast = observed.isNotEmpty() && completed.containsAll(observed),
    )
}

internal data class PendingLaunchActions(
    val sourceUrl: String? = null,
    val importUri: String? = null,
    val contentUrl: String? = null,
    val pairingUrl: String? = null,
) {
    fun saveTo(state: Bundle) {
        listOf(sourceUrl, importUri, contentUrl, pairingUrl).forEachIndexed { index, value ->
            state.putString("pending-launch-$index", value?.takeIf { it.length <= 16_384 })
        }
    }

    companion object {
        fun restore(state: Bundle): PendingLaunchActions {
            val values = (0..3).map { index ->
                runCatching { state.getString("pending-launch-$index") }.getOrNull()
                    ?.takeIf { it.length <= 16_384 }
            }
            return PendingLaunchActions(values[0], values[1], values[2], values[3])
        }
    }
}

internal fun launchActionsForCreation(savedState: Bundle?, readIntent: () -> PendingLaunchActions): PendingLaunchActions =
    if (savedState == null) readIntent() else PendingLaunchActions.restore(savedState)

private fun Intent.launchActions(): PendingLaunchActions = PendingLaunchActions(
    sourceUrl = runCatching { pluginSourceUrlOrNull() }.getOrNull(),
    importUri = runCatching { databaseImportUriOrNull()?.toString() }.getOrNull(),
    contentUrl = runCatching { externalContentUrlOrNull() }.getOrNull(),
    pairingUrl = runCatching { pcPairingUrlOrNull() }.getOrNull(),
)

private fun Intent.pluginSourceUrlOrNull(): String? = dataString?.takeIf { value ->
    value.startsWith("grayjay://plugin/", ignoreCase = true) ||
        value.startsWith("vfuto://", ignoreCase = true)
}

private fun Intent.pcPairingUrlOrNull(): String? = dataString?.takeIf { value ->
    value.startsWith("grayjoy://pc-pair", ignoreCase = true)
}

private fun Intent.externalContentUrlOrNull(): String? = externalContentUrl(
    action = action,
    dataString = dataString,
    sharedText = getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
)

internal fun externalContentUrl(
    action: String?,
    dataString: String?,
    sharedText: String?,
): String? {
    val candidate = when (action) {
        Intent.ACTION_SEND -> sharedText
        else -> dataString
    }?.trim().orEmpty()
    return WEB_URL_REGEX.find(candidate)?.value
}

@Suppress("DEPRECATION")
private fun Intent.databaseImportUriOrNull(): Uri? = when (action) {
    Intent.ACTION_VIEW -> data?.takeIf { uri ->
        uri.scheme.equals("content", ignoreCase = true) || uri.scheme.equals("file", ignoreCase = true)
    }
    Intent.ACTION_SEND -> getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
    else -> null
}

private val WEB_URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
