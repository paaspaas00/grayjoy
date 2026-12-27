package com.futo.platformplayer.compose.ui.screens
import com.futo.platformplayer.compose.ui.controlsAtLayoutStart
import com.futo.platformplayer.compose.recognition.recognitionControlsReveal
import androidx.compose.runtime.CompositionLocalProvider

import com.futo.platformplayer.compose.ui.sourceCreatorFallback

import com.futo.platformplayer.compose.ui.sourceStringResource

import com.futo.platformplayer.compose.onboarding.helpAnchor
import com.futo.platformplayer.compose.onboarding.HelpGuideWindow

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.SurfaceView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.futo.platformplayer.compose.ui.LocalPlayerCardTransition
import com.futo.platformplayer.compose.ui.cardMorphTarget
import com.futo.platformplayer.compose.ui.cardDestinationLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.futo.platformplayer.compose.ui.sourcePluralStringResource as pluralStringResource
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.DownloadMediaType
import com.futo.platformplayer.compose.ui.ChannelUiModel
import com.futo.platformplayer.compose.ui.CommentRepliesUiState
import com.futo.platformplayer.compose.ui.DownloadStatus
import com.futo.platformplayer.compose.ui.DownloadUiModel
import com.futo.platformplayer.compose.ui.NowPlayingUiState
import com.futo.platformplayer.compose.ui.PlaybackUiState
import com.futo.platformplayer.compose.ui.VideoCommentUiModel
import com.futo.platformplayer.compose.ui.VideoUiModel
import com.futo.platformplayer.compose.ui.audioLanguageDisplayName
import com.futo.platformplayer.compose.ui.supportsOfflineDownload
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockRule
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockSegment
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockCategory
import com.futo.platformplayer.compose.ui.SponsorBlockSkipNoticeUiModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class DetailSection { UpNext, Comments }
private enum class PlayerSettingsPage { Main, Quality, Speed, ChannelSpeed, SponsorBlock, AudioLanguage, Subtitles }
private val LocalCompactPlayerSettings = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
@androidx.compose.runtime.NonRestartableComposable
fun VideoDetailScreen(
    video: VideoUiModel,
    download: DownloadUiModel? = null,
    player: Player,
    playback: PlaybackUiState,
    nowPlaying: NowPlayingUiState,
    queueVideos: List<VideoUiModel>,
    onTogglePlayback: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleWatchLater: () -> Unit,
    onToggleDownload: () -> Unit = {},
    onDownloadVideo: (Int?) -> Unit = { onToggleDownload() },
    onToggleAudioDownload: () -> Unit = {},
    onDownloadAudio: (Int?) -> Unit = { onToggleAudioDownload() },
    onAddToPlaylist: () -> Unit = {},
    preferredVideoQuality: Int = 0,
    preferredAudioBitrate: Int = Int.MAX_VALUE,
    onToggleFollowing: () -> Unit,
    onSeek: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    holdToSpeedEnabled: Boolean = false,
    onSpeedHoldStart: () -> Unit = {},
    onSpeedHoldEnd: () -> Unit = {},
    perChannelPlaybackSpeedEnabled: Boolean = true,
    videoPlaybackSpeedOverride: Float? = null,
    channelPlaybackSpeed: Float? = null,
    defaultPlaybackSpeed: Float = 1f,
    preferredAudioLanguage: String = "en",
    preferOriginalAudio: Boolean = true,
    onUseChannelSpeed: () -> Unit = {},
    onChannelSpeedChange: (Float?) -> Unit = {},
    sponsorBlockInheritedRule: SponsorBlockRule = SponsorBlockRule(),
    sponsorBlockVideoOverride: SponsorBlockRule? = null,
    onSponsorBlockVideoOverrideChange: (SponsorBlockRule?) -> Unit = {},
    onQualityChange: (Int?) -> Unit,
    onAudioLanguageChange: (String?) -> Unit = {},
    onCaptionsEnabledChange: (Boolean) -> Unit,
    onSubtitleLanguageChange: (String?) -> Unit,
    onRetryPlayback: () -> Unit,
    onStoryboardLoadFailure: () -> Unit = {},
    onVideoClick: (VideoUiModel) -> Unit,
    onVideoLongClick: (VideoUiModel) -> Unit,
    onQueueVideoLongClick: (VideoUiModel) -> Unit = onVideoLongClick,
    creatorChannel: ChannelUiModel?,
    onCreatorPreview: (ChannelUiModel) -> Unit,
    onCreatorClick: (ChannelUiModel) -> Unit,
    onFullscreen: () -> Unit,
    onLoadMoreRecommendations: () -> Unit = {},
    onLoadMoreComments: () -> Unit = {},
    onOpenCommentReplies: (String) -> Unit = {},
    onDismissCommentReplies: () -> Unit = {},
    onLoadMoreCommentReplies: () -> Unit = {},
    onResumeFromHistory: () -> Unit = {},
    renderPlayer: Boolean = true,
    isActive: Boolean = true,
    allowSideBySideLayout: Boolean = false,
    onPlayerBoundsChanged: (Rect) -> Unit = {},
) {
    VideoDetailContent(VideoDetailParameters(
        video = video,
        download = download,
        player = player,
        playback = playback,
        nowPlaying = nowPlaying,
        queueVideos = queueVideos,
        onTogglePlayback = onTogglePlayback,
        onSkipPrevious = onSkipPrevious,
        onSkipNext = onSkipNext,
        onSeekBy = onSeekBy,
        onToggleWatchLater = onToggleWatchLater,
        onToggleDownload = onToggleDownload,
        onDownloadVideo = onDownloadVideo,
        onToggleAudioDownload = onToggleAudioDownload,
        onDownloadAudio = onDownloadAudio,
        onAddToPlaylist = onAddToPlaylist,
        preferredVideoQuality = preferredVideoQuality,
        preferredAudioBitrate = preferredAudioBitrate,
        onToggleFollowing = onToggleFollowing,
        onSeek = onSeek,
        onSpeedChange = onSpeedChange,
        holdToSpeedEnabled = holdToSpeedEnabled,
        onSpeedHoldStart = onSpeedHoldStart,
        onSpeedHoldEnd = onSpeedHoldEnd,
        perChannelPlaybackSpeedEnabled = perChannelPlaybackSpeedEnabled,
        videoPlaybackSpeedOverride = videoPlaybackSpeedOverride,
        channelPlaybackSpeed = channelPlaybackSpeed,
        defaultPlaybackSpeed = defaultPlaybackSpeed,
        preferredAudioLanguage = preferredAudioLanguage,
        preferOriginalAudio = preferOriginalAudio,
        onUseChannelSpeed = onUseChannelSpeed,
        onChannelSpeedChange = onChannelSpeedChange,
        sponsorBlockInheritedRule = sponsorBlockInheritedRule,
        sponsorBlockVideoOverride = sponsorBlockVideoOverride,
        onSponsorBlockVideoOverrideChange = onSponsorBlockVideoOverrideChange,
        onQualityChange = onQualityChange,
        onAudioLanguageChange = onAudioLanguageChange,
        onCaptionsEnabledChange = onCaptionsEnabledChange,
        onSubtitleLanguageChange = onSubtitleLanguageChange,
        onRetryPlayback = onRetryPlayback,
        onStoryboardLoadFailure = onStoryboardLoadFailure,
        onVideoClick = onVideoClick,
        onVideoLongClick = onVideoLongClick,
        onQueueVideoLongClick = onQueueVideoLongClick,
        creatorChannel = creatorChannel,
        onCreatorPreview = onCreatorPreview,
        onCreatorClick = onCreatorClick,
        onFullscreen = onFullscreen,
        onLoadMoreRecommendations = onLoadMoreRecommendations,
        onLoadMoreComments = onLoadMoreComments,
        onOpenCommentReplies = onOpenCommentReplies,
        onDismissCommentReplies = onDismissCommentReplies,
        onLoadMoreCommentReplies = onLoadMoreCommentReplies,
        onResumeFromHistory = onResumeFromHistory,
        renderPlayer = renderPlayer,
        isActive = isActive,
        allowSideBySideLayout = allowSideBySideLayout,
        onPlayerBoundsChanged = onPlayerBoundsChanged,
    ))
}

// Keep the public callback adapter small. Passing dozens of individual values into a
// restartable composable made ART compile a multi-megabyte method during video playback.
private data class VideoDetailParameters(
    val video: VideoUiModel,
    val download: DownloadUiModel?,
    val player: Player,
    val playback: PlaybackUiState,
    val nowPlaying: NowPlayingUiState,
    val queueVideos: List<VideoUiModel>,
    val onTogglePlayback: () -> Unit,
    val onSkipPrevious: () -> Unit,
    val onSkipNext: () -> Unit,
    val onSeekBy: (Long) -> Unit,
    val onToggleWatchLater: () -> Unit,
    val onToggleDownload: () -> Unit,
    val onDownloadVideo: (Int?) -> Unit,
    val onToggleAudioDownload: () -> Unit,
    val onDownloadAudio: (Int?) -> Unit,
    val onAddToPlaylist: () -> Unit,
    val preferredVideoQuality: Int,
    val preferredAudioBitrate: Int,
    val onToggleFollowing: () -> Unit,
    val onSeek: (Float) -> Unit,
    val onSpeedChange: (Float) -> Unit,
    val holdToSpeedEnabled: Boolean,
    val onSpeedHoldStart: () -> Unit,
    val onSpeedHoldEnd: () -> Unit,
    val perChannelPlaybackSpeedEnabled: Boolean,
    val videoPlaybackSpeedOverride: Float?,
    val channelPlaybackSpeed: Float?,
    val defaultPlaybackSpeed: Float,
    val preferredAudioLanguage: String,
    val preferOriginalAudio: Boolean,
    val onUseChannelSpeed: () -> Unit,
    val onChannelSpeedChange: (Float?) -> Unit,
    val sponsorBlockInheritedRule: SponsorBlockRule,
    val sponsorBlockVideoOverride: SponsorBlockRule?,
    val onSponsorBlockVideoOverrideChange: (SponsorBlockRule?) -> Unit,
    val onQualityChange: (Int?) -> Unit,
    val onAudioLanguageChange: (String?) -> Unit,
    val onCaptionsEnabledChange: (Boolean) -> Unit,
    val onSubtitleLanguageChange: (String?) -> Unit,
    val onRetryPlayback: () -> Unit,
    val onStoryboardLoadFailure: () -> Unit,
    val onVideoClick: (VideoUiModel) -> Unit,
    val onVideoLongClick: (VideoUiModel) -> Unit,
    val onQueueVideoLongClick: (VideoUiModel) -> Unit,
    val creatorChannel: ChannelUiModel?,
    val onCreatorPreview: (ChannelUiModel) -> Unit,
    val onCreatorClick: (ChannelUiModel) -> Unit,
    val onFullscreen: () -> Unit,
    val onLoadMoreRecommendations: () -> Unit,
    val onLoadMoreComments: () -> Unit,
    val onOpenCommentReplies: (String) -> Unit,
    val onDismissCommentReplies: () -> Unit,
    val onLoadMoreCommentReplies: () -> Unit,
    val onResumeFromHistory: () -> Unit,
    val renderPlayer: Boolean,
    val isActive: Boolean,
    val allowSideBySideLayout: Boolean,
    val onPlayerBoundsChanged: (Rect) -> Unit,
)

@Composable
private fun VideoDetailContent(parameters: VideoDetailParameters): Unit = with(parameters) {
    if (LocalMusicPresentation.current) {
        var musicSettingsVisible by rememberSaveable { mutableStateOf(false) }
        var musicSettingsPage by remember { mutableStateOf(PlayerSettingsPage.Main) }
        MusicNowPlaying(video, player, playback, nowPlaying, queueVideos,
            onTogglePlayback, onSkipPrevious, onSkipNext, onSeek,
            onToggleWatchLater, onToggleAudioDownload, onAddToPlaylist, onRetryPlayback,
            onVideoClick, onQueueVideoLongClick, onSpeedChange, onPlayerBoundsChanged,
            onFullscreen = onFullscreen,
            active = isActive,
            onOpenSettings = { musicSettingsPage = PlayerSettingsPage.Main; musicSettingsVisible = true })
        PlayerSettingsSheet(visible = musicSettingsVisible, anchorBounds = null,
            page = musicSettingsPage, video = video, playback = playback,
            isFullscreen = false, isPortraitFullscreen = false,
            perChannelPlaybackSpeedEnabled = perChannelPlaybackSpeedEnabled,
            videoPlaybackSpeedOverride = videoPlaybackSpeedOverride, channelPlaybackSpeed = channelPlaybackSpeed,
            sponsorBlockInheritedRule = sponsorBlockInheritedRule, sponsorBlockVideoOverride = sponsorBlockVideoOverride,
            defaultPlaybackSpeed = defaultPlaybackSpeed, preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio, onPageChange = { musicSettingsPage = it },
            onDismiss = { musicSettingsVisible = false }, onQualityChange = onQualityChange,
            onSpeedChange = onSpeedChange, onUseChannelSpeed = onUseChannelSpeed,
            onChannelSpeedChange = onChannelSpeedChange, onSponsorBlockVideoOverrideChange = onSponsorBlockVideoOverrideChange,
            onAudioLanguageChange = onAudioLanguageChange, onCaptionsEnabledChange = onCaptionsEnabledChange,
            onSubtitleLanguageChange = onSubtitleLanguageChange, onLockControls = {})
        return@with
    }
    var selectedSectionName by rememberSaveable(video.id) {
        mutableStateOf(DetailSection.UpNext.name)
    }
    var showCreatorSheet by rememberSaveable(video.id) { mutableStateOf(false) }
    var showFullQueue by rememberSaveable(video.id) { mutableStateOf(false) }
    val creatorLabel = sourceStringResource(R.string.creator)
    val followerCountLabel = video.authorSubscriberCount?.let { count ->
        pluralStringResource(
            R.plurals.followers_count,
            count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            formatCount(count),
        )
    }
    val fallbackCreatorChannel = remember(
        video.authorUrl,
        video.channelId,
        video.creator,
        video.sourceId,
        video.sourceName,
        video.authorThumbnailUrl,
        followerCountLabel,
        creatorLabel,
    ) {
        ChannelUiModel(
            id = video.authorUrl.ifBlank {
                video.channelId.ifBlank { "${video.sourceId}:${video.creator}" }
            },
            name = video.creator,
            sourceId = video.sourceId,
            source = video.sourceName.ifBlank {
                video.sourceId.replaceFirstChar(Char::uppercase)
            },
            unreadCount = 0,
            followerCount = followerCountLabel ?: creatorLabel,
            description = "",
            thumbnailUrl = video.authorThumbnailUrl,
        )
    }
    val channel = creatorChannel ?: fallbackCreatorChannel
    val knownAvatar = com.futo.platformplayer.compose.ui.LocalChannelArtworkIndex.current.find(video)
        ?: video.authorThumbnailUrl
    val displayedCreatorChannel = if (channel.thumbnailUrl.isBlank() && knownAvatar.isNotBlank())
        channel.copy(thumbnailUrl = knownAvatar) else channel
    val creatorSheet = LocalCreatorSheet.current
    if (showCreatorSheet && creatorSheet != null) LaunchedEffect(showCreatorSheet) {
        creatorSheet.show(displayedCreatorChannel, nowPlaying.isFollowing, onToggleFollowing) { onCreatorClick(displayedCreatorChannel) }
        showCreatorSheet = false
    }
    val selectedSection = com.futo.platformplayer.compose.ui.restoredEnumValue(selectedSectionName, DetailSection.UpNext)
    val sectionReveal = remember(video.id) { Animatable(1f) }
    LaunchedEffect(selectedSection) {
        sectionReveal.snapTo(0f)
        sectionReveal.animateTo(1f, tween(220))
    }
    val topPlayerControlsAtStart = shouldUseSideBySideNowPlaying(
        drawerHidden = allowSideBySideLayout,
        availableWidthDp = LocalConfiguration.current.screenWidthDp.toFloat(),
    )
    val detailListState = rememberLazyListState()
    LaunchedEffect(video.id) {
        detailListState.scrollToItem(0)
    }
    RequestNextPageEffect(
        listState = detailListState,
        canLoadMore = isActive && when (selectedSection) {
            DetailSection.UpNext -> nowPlaying.hasMoreRecommendations &&
                !nowPlaying.isLoadingMoreRecommendations
            DetailSection.Comments -> nowPlaying.hasMoreComments && !nowPlaying.isLoadingMoreComments
        },
        onLoadMore = when (selectedSection) {
            DetailSection.UpNext -> onLoadMoreRecommendations
            DetailSection.Comments -> onLoadMoreComments
        },
    )
    val queueIndex = playback.queueVideoIds.indexOf(playback.currentVideoId)
    val canGoPrevious = queueIndex > 0 || player.currentPosition > 5_000L
    val canGoNext = queueIndex >= 0 && queueIndex < playback.queueVideoIds.lastIndex
    val resumeFraction = nowPlaying.resumePositionFraction
    val playerSurface: @Composable (Modifier) -> Unit = { modifier ->
        PlayerSurface(
            video = video,
            player = player,
            playback = playback,
            isLoading = nowPlaying.isLoadingPlayback || playback.isBuffering,
            opening = nowPlaying.isLoadingPlayback,
            isFullscreen = false,
            canGoPrevious = canGoPrevious,
            canGoNext = canGoNext,
            onTogglePlayback = onTogglePlayback,
            onSkipPrevious = onSkipPrevious,
            onSkipNext = onSkipNext,
            onSeekBy = onSeekBy,
            onSeek = onSeek,
            onSpeedChange = onSpeedChange,
            holdToSpeedEnabled = holdToSpeedEnabled,
            onSpeedHoldStart = onSpeedHoldStart,
            onSpeedHoldEnd = onSpeedHoldEnd,
            perChannelPlaybackSpeedEnabled = perChannelPlaybackSpeedEnabled,
            videoPlaybackSpeedOverride = videoPlaybackSpeedOverride,
            channelPlaybackSpeed = channelPlaybackSpeed,
            defaultPlaybackSpeed = defaultPlaybackSpeed,
            preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio,
            onUseChannelSpeed = onUseChannelSpeed,
            onChannelSpeedChange = onChannelSpeedChange,
            sponsorBlockSegments = nowPlaying.sponsorBlockSegments,
            sponsorBlockSkipNotice = nowPlaying.sponsorBlockSkipNotice,
            sponsorBlockInheritedRule = sponsorBlockInheritedRule,
            sponsorBlockVideoOverride = sponsorBlockVideoOverride,
            onSponsorBlockVideoOverrideChange = onSponsorBlockVideoOverrideChange,
            onQualityChange = onQualityChange,
            onCaptionsEnabledChange = onCaptionsEnabledChange,
            onSubtitleLanguageChange = onSubtitleLanguageChange,
            onRetryPlayback = onRetryPlayback,
            onStoryboardLoadFailure = onStoryboardLoadFailure,
            onFullscreen = onFullscreen,
            resumePositionFraction = resumeFraction,
            onResumeFromHistory = onResumeFromHistory,
            topControlsAtStart = topPlayerControlsAtStart,
            modifier = modifier,
        )
    }
    val playerHost: @Composable (Modifier) -> Unit = { modifier ->
        Box(
            modifier = modifier.testTag("inline-player-slot").onGloballyPositioned { coordinates ->
                val position = coordinates.positionInRoot()
                onPlayerBoundsChanged(
                    Rect(
                        left = position.x,
                        top = position.y,
                        right = position.x + coordinates.size.width,
                        bottom = position.y + coordinates.size.height,
                    ),
                )
            },
        ) {
            if (renderPlayer) playerSurface(Modifier.fillMaxSize())
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (shouldUseSideBySideNowPlaying(allowSideBySideLayout, maxWidth.value)) {
            val placement = sideBySideNowPlayingPlacement(maxWidth.value, maxHeight.value)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.35f)
                        .widthIn(max = 1_080.dp),
                ) {
                    playerHost(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    if (placement.primaryInfoUnderPlayer) {
                        VideoPrimaryInfo(
                            video = video,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    if (placement.actionsUnderPlayer) {
                        VideoActions(
                            video = video,
                            playbackPosition = { if (player.currentMediaItem?.mediaId == video.id) player.currentPosition else 0L },
                            download = download,
                            horizontalPadding = 0.dp,
                            onToggleWatchLater = onToggleWatchLater,
                            onToggleDownload = onToggleDownload,
                            onDownloadVideo = onDownloadVideo,
                            onToggleAudioDownload = onToggleAudioDownload,
                            onDownloadAudio = onDownloadAudio,
                            onAddToPlaylist = onAddToPlaylist,
                            preferredVideoQuality = preferredVideoQuality,
                            preferredAudioBitrate = preferredAudioBitrate,
                            availableVideoQualities = playback.availableVideoQualities,
                        )
                    }
                    if (placement.creatorUnderPlayer) {
                        CreatorCard(
                            video = video,
                            isFollowing = nowPlaying.isFollowing,
                            onToggleFollowing = onToggleFollowing,
                            onClick = {
                                onCreatorPreview(displayedCreatorChannel)
                                showCreatorSheet = true
                            },
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
                LazyColumn(
                    state = detailListState,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("video-detail-list"),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
                ) {
                    videoDetails(
                        playbackPosition = { if (player.currentMediaItem?.mediaId == video.id) player.currentPosition else 0L },
                        video = video,
                        nowPlaying = nowPlaying,
                        queueVideos = queueVideos,
                        selectedSection = selectedSection,
                        sectionReveal = sectionReveal.asState(),
                        includePrimaryInfo = !placement.primaryInfoUnderPlayer,
                        includeActions = !placement.actionsUnderPlayer,
                        includeCreatorInfo = !placement.creatorUnderPlayer,
                        onSectionChange = { selectedSectionName = it.name },
                        onToggleWatchLater = onToggleWatchLater,
                        download = download,
                        onToggleDownload = onToggleDownload,
                        onDownloadVideo = onDownloadVideo,
                        onToggleAudioDownload = onToggleAudioDownload,
                        onDownloadAudio = onDownloadAudio,
                        onAddToPlaylist = onAddToPlaylist,
                        preferredVideoQuality = preferredVideoQuality,
                        preferredAudioBitrate = preferredAudioBitrate,
                        availableVideoQualities = playback.availableVideoQualities,
                        onToggleFollowing = onToggleFollowing,
                        onCreatorClick = {
                            onCreatorPreview(displayedCreatorChannel)
                            showCreatorSheet = true
                        },
                        onVideoClick = onVideoClick,
                        onVideoLongClick = onVideoLongClick,
                        onQueueVideoLongClick = onQueueVideoLongClick,
                        onCommentClick = onOpenCommentReplies,
                        showFullQueue = showFullQueue,
                        onShowFullQueueChange = { showFullQueue = it },
                    )
                    detailPagingIndicator(nowPlaying, selectedSection)
                }
            }
            return@BoxWithConstraints
        }
        val naturalPlayerHeight = maxWidth * (9f / 16f)
        val playerHeight = if (maxWidth > maxHeight) {
            minOf(naturalPlayerHeight, maxHeight * 0.60f)
        } else {
            naturalPlayerHeight
        }
        val oneHanded = LocalExtraPreferences.current.oneHandedPlayerEnabled && maxHeight > maxWidth
        Column(Modifier.fillMaxSize()) {
            if (oneHanded) VideoPrimaryInfo(video,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                    .then(LocalMusicPlayerDrag.current).testTag("one-handed-video-info"), compact = true)
            playerHost(Modifier.fillMaxWidth().height(playerHeight))
            LazyColumn(
                state = detailListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("video-detail-list"),
                contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                videoDetails(
                    playbackPosition = { if (player.currentMediaItem?.mediaId == video.id) player.currentPosition else 0L },
                    video = video,
                    nowPlaying = nowPlaying,
                    queueVideos = queueVideos,
                    selectedSection = selectedSection,
                    sectionReveal = sectionReveal.asState(),
                    horizontalPadding = 16.dp,
                    includePrimaryInfo = !oneHanded,
                    includeActions = true,
                    onSectionChange = { selectedSectionName = it.name },
                    onToggleWatchLater = onToggleWatchLater,
                    download = download,
                    onToggleDownload = onToggleDownload,
                    onDownloadVideo = onDownloadVideo,
                    onToggleAudioDownload = onToggleAudioDownload,
                    onDownloadAudio = onDownloadAudio,
                    onAddToPlaylist = onAddToPlaylist,
                    preferredVideoQuality = preferredVideoQuality,
                    preferredAudioBitrate = preferredAudioBitrate,
                    availableVideoQualities = playback.availableVideoQualities,
                    onToggleFollowing = onToggleFollowing,
                    onCreatorClick = {
                        onCreatorPreview(displayedCreatorChannel)
                        showCreatorSheet = true
                    },
                    onVideoClick = onVideoClick,
                    onVideoLongClick = onVideoLongClick,
                    onQueueVideoLongClick = onQueueVideoLongClick,
                    onCommentClick = onOpenCommentReplies,
                    showFullQueue = showFullQueue,
                    onShowFullQueueChange = { showFullQueue = it },
                )
                detailPagingIndicator(nowPlaying, selectedSection)
            }
        }
    }

    if (showCreatorSheet && creatorSheet == null) {
        CreatorInfoSheet(
            channel = displayedCreatorChannel,
            isFollowing = nowPlaying.isFollowing,
            onToggleFollowing = onToggleFollowing,
            onDismiss = { showCreatorSheet = false },
            onOpenChannel = {
                showCreatorSheet = false
                onCreatorClick(displayedCreatorChannel)
            },
        )
    }

    if (nowPlaying.commentReplies.isVisible) {
        CommentRepliesSheet(
            state = nowPlaying.commentReplies,
            onDismiss = onDismissCommentReplies,
            onLoadMore = onLoadMoreCommentReplies,
        )
    }

}

internal fun shouldUseSideBySideNowPlaying(
    drawerHidden: Boolean,
    availableWidthDp: Float,
): Boolean = drawerHidden && availableWidthDp >= 960f

internal data class SideBySideNowPlayingPlacement(
    val primaryInfoUnderPlayer: Boolean,
    val actionsUnderPlayer: Boolean,
    val creatorUnderPlayer: Boolean,
)

internal fun sideBySideNowPlayingPlacement(
    availableWidthDp: Float,
    availableHeightDp: Float,
): SideBySideNowPlayingPlacement {
    val rowContentWidth = (availableWidthDp - 72f).coerceAtLeast(0f)
    val leftWidth = rowContentWidth * (1.35f / (1.35f + 0.85f))
    val playerHeight = leftWidth * (9f / 16f)
    val remainingHeight = (availableHeightDp - 48f - playerHeight).coerceAtLeast(0f)
    val primaryFits = remainingHeight >= 92f
    val actionsFit = primaryFits && remainingHeight >= 172f
    val creatorFits = actionsFit && remainingHeight >= 292f
    return SideBySideNowPlayingPlacement(
        primaryInfoUnderPlayer = primaryFits,
        actionsUnderPlayer = actionsFit,
        creatorUnderPlayer = creatorFits,
    )
}

private fun LazyListScope.detailPagingIndicator(
    nowPlaying: NowPlayingUiState,
    section: DetailSection,
) {
    val loading = when (section) {
        DetailSection.UpNext -> nowPlaying.isLoadingMoreRecommendations
        DetailSection.Comments -> nowPlaying.isLoadingMoreComments
    }
    if (loading) item {
        if (section == DetailSection.UpNext) {
            VideoListSkeleton(count = 2, modifier = Modifier.fillMaxWidth())
        } else {
            SuggestionListSkeleton(count = 2)
        }
    }
}

@Composable
fun FullscreenPlayerScreen(
    video: VideoUiModel,
    player: Player,
    playback: PlaybackUiState,
    isLoadingPlayback: Boolean,
    onTogglePlayback: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeek: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    holdToSpeedEnabled: Boolean = false,
    onSpeedHoldStart: () -> Unit = {},
    onSpeedHoldEnd: () -> Unit = {},
    perChannelPlaybackSpeedEnabled: Boolean = true,
    videoPlaybackSpeedOverride: Float? = null,
    channelPlaybackSpeed: Float? = null,
    defaultPlaybackSpeed: Float = 1f,
    preferredAudioLanguage: String = "en",
    preferOriginalAudio: Boolean = true,
    onUseChannelSpeed: () -> Unit = {},
    onChannelSpeedChange: (Float?) -> Unit = {},
    sponsorBlockSegments: List<SponsorBlockSegment> = emptyList(),
    sponsorBlockSkipNotice: SponsorBlockSkipNoticeUiModel? = null,
    sponsorBlockInheritedRule: SponsorBlockRule = SponsorBlockRule(),
    sponsorBlockVideoOverride: SponsorBlockRule? = null,
    onSponsorBlockVideoOverrideChange: (SponsorBlockRule?) -> Unit = {},
    onQualityChange: (Int?) -> Unit,
    onAudioLanguageChange: (String?) -> Unit = {},
    onCaptionsEnabledChange: (Boolean) -> Unit,
    onSubtitleLanguageChange: (String?) -> Unit,
    onRetryPlayback: () -> Unit,
    onStoryboardLoadFailure: () -> Unit = {},
    resumePositionFraction: Float? = null,
    onResumeFromHistory: () -> Unit = {},
    onExitFullscreen: () -> Unit,
    portraitFullscreen: Boolean,
    modifier: Modifier = Modifier,
    musicContent: (@Composable (() -> Unit) -> Unit)? = null,
) {
    if (musicContent != null) {
        var settingsVisible by rememberSaveable { mutableStateOf(false) }
        var settingsPage by remember { mutableStateOf(PlayerSettingsPage.Main) }
        var settingsOrigin by remember { mutableStateOf(Offset.Zero) }
        var musicAnchor by remember { mutableStateOf<Rect?>(null) }
        Surface(modifier.fillMaxSize().onGloballyPositioned { settingsOrigin = it.positionInRoot() }.testTag("music-fullscreen-player")) {
        Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalMusicSettingsAnchor provides MusicSettingsAnchor(settingsVisible) { bounds ->
            val local = bounds.translate(-settingsOrigin)
            if (musicAnchor != local) musicAnchor = local
        }) {
            musicContent { settingsPage = PlayerSettingsPage.Main; settingsVisible = true }
        }
        PlayerSettingsSheet(visible = settingsVisible, anchorBounds = musicAnchor,
            page = settingsPage, video = video, playback = playback,
            isFullscreen = true, isPortraitFullscreen = false,
            perChannelPlaybackSpeedEnabled = perChannelPlaybackSpeedEnabled,
            videoPlaybackSpeedOverride = videoPlaybackSpeedOverride, channelPlaybackSpeed = channelPlaybackSpeed,
            sponsorBlockInheritedRule = sponsorBlockInheritedRule, sponsorBlockVideoOverride = sponsorBlockVideoOverride,
            defaultPlaybackSpeed = defaultPlaybackSpeed, preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio, onPageChange = { settingsPage = it },
            onDismiss = { settingsVisible = false }, onQualityChange = onQualityChange,
            onSpeedChange = onSpeedChange, onUseChannelSpeed = onUseChannelSpeed,
            onChannelSpeedChange = onChannelSpeedChange, onSponsorBlockVideoOverrideChange = onSponsorBlockVideoOverrideChange,
            onAudioLanguageChange = onAudioLanguageChange, onCaptionsEnabledChange = onCaptionsEnabledChange,
            onSubtitleLanguageChange = onSubtitleLanguageChange, onLockControls = {})
        }
        }
        return
    }
    val queueIndex = playback.queueVideoIds.indexOf(playback.currentVideoId)
    val canGoPrevious = queueIndex > 0 || player.currentPosition > 5_000L
    val canGoNext = queueIndex >= 0 && queueIndex < playback.queueVideoIds.lastIndex

    val cardMotion = LocalPlayerCardTransition.current
    Surface(modifier = modifier.fillMaxSize().cardMorphTarget("video:${video.id}", "surface")
        .cardDestinationLayer().testTag("fullscreen-player"), color = Color.Black) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val coverOrientationHandoff = shouldCoverFullscreenOrientationHandoff(
                portraitFullscreen = portraitFullscreen,
                viewportWidth = maxWidth.value,
                viewportHeight = maxHeight.value,
            )
            if (coverOrientationHandoff) {
                // Never rotate Compose controls into a portrait window: sheets and system
                // overlays would then use a different coordinate space. Keep this player
                // surface opaque until Android supplies the real landscape viewport.
                return@BoxWithConstraints
            }
            PlayerSurface(
                video = video,
                player = player,
                playback = playback,
                isLoading = isLoadingPlayback || playback.isBuffering,
                opening = isLoadingPlayback,
                isFullscreen = true,
                isPortraitFullscreen = portraitFullscreen,
                canGoPrevious = canGoPrevious,
                canGoNext = canGoNext,
                onTogglePlayback = onTogglePlayback,
                onSkipPrevious = onSkipPrevious,
                onSkipNext = onSkipNext,
                onSeekBy = onSeekBy,
                onSeek = onSeek,
                onSpeedChange = onSpeedChange,
                holdToSpeedEnabled = holdToSpeedEnabled,
                onSpeedHoldStart = onSpeedHoldStart,
                onSpeedHoldEnd = onSpeedHoldEnd,
                perChannelPlaybackSpeedEnabled = perChannelPlaybackSpeedEnabled,
                videoPlaybackSpeedOverride = videoPlaybackSpeedOverride,
                channelPlaybackSpeed = channelPlaybackSpeed,
                defaultPlaybackSpeed = defaultPlaybackSpeed,
                preferredAudioLanguage = preferredAudioLanguage,
                preferOriginalAudio = preferOriginalAudio,
                onUseChannelSpeed = onUseChannelSpeed,
                onChannelSpeedChange = onChannelSpeedChange,
                sponsorBlockSegments = sponsorBlockSegments,
                sponsorBlockSkipNotice = sponsorBlockSkipNotice,
                sponsorBlockInheritedRule = sponsorBlockInheritedRule,
                sponsorBlockVideoOverride = sponsorBlockVideoOverride,
                onSponsorBlockVideoOverrideChange = onSponsorBlockVideoOverrideChange,
                onQualityChange = onQualityChange,
                onAudioLanguageChange = onAudioLanguageChange,
                onCaptionsEnabledChange = onCaptionsEnabledChange,
                onSubtitleLanguageChange = onSubtitleLanguageChange,
                onRetryPlayback = onRetryPlayback,
                onStoryboardLoadFailure = onStoryboardLoadFailure,
                onFullscreen = onExitFullscreen,
                resumePositionFraction = resumePositionFraction,
                onResumeFromHistory = onResumeFromHistory,
                videoAlpha = { if (cardMotion?.request?.source?.destination == "video:${video.id}" && cardMotion.progress < 1f) 0f else 1f },
                modifier = Modifier.fillMaxSize().cardMorphTarget("video:${video.id}", "art"),
            )
            // A decision at the end of playback is not part of the auto-hiding transport
            // controls. Keep it in the fullscreen viewport, above the video and gestures.
            com.futo.platformplayer.compose.ui.YoutubeAutoplayPrompt(
                Modifier.align(Alignment.Center).zIndex(10f),
            )
        }
    }
}

internal fun shouldCoverFullscreenOrientationHandoff(
    portraitFullscreen: Boolean,
    viewportWidth: Float,
    viewportHeight: Float,
): Boolean = !portraitFullscreen && viewportHeight > viewportWidth

@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun PlayerSurface(
    video: VideoUiModel,
    player: Player,
    playback: PlaybackUiState,
    isLoading: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean = false,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onTogglePlayback: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeek: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    holdToSpeedEnabled: Boolean = false,
    onSpeedHoldStart: () -> Unit = {},
    onSpeedHoldEnd: () -> Unit = {},
    perChannelPlaybackSpeedEnabled: Boolean = true,
    videoPlaybackSpeedOverride: Float? = null,
    channelPlaybackSpeed: Float? = null,
    defaultPlaybackSpeed: Float = 1f,
    preferredAudioLanguage: String = "en",
    preferOriginalAudio: Boolean = true,
    onUseChannelSpeed: () -> Unit = {},
    onChannelSpeedChange: (Float?) -> Unit = {},
    sponsorBlockSegments: List<SponsorBlockSegment> = emptyList(),
    sponsorBlockSkipNotice: SponsorBlockSkipNoticeUiModel? = null,
    sponsorBlockInheritedRule: SponsorBlockRule = SponsorBlockRule(),
    sponsorBlockVideoOverride: SponsorBlockRule? = null,
    onSponsorBlockVideoOverrideChange: (SponsorBlockRule?) -> Unit = {},
    onQualityChange: (Int?) -> Unit,
    onAudioLanguageChange: (String?) -> Unit = {},
    onCaptionsEnabledChange: (Boolean) -> Unit,
    onSubtitleLanguageChange: (String?) -> Unit,
    onRetryPlayback: () -> Unit,
    onStoryboardLoadFailure: () -> Unit = {},
    onFullscreen: () -> Unit,
    modifier: Modifier,
    controlsAlpha: Float = 1f,
    topControlsAtStart: Boolean = false,
    resumePositionFraction: Float? = null,
    onResumeFromHistory: () -> Unit = {},
    videoAlpha: () -> Float = { 1f },
    drawVideoBackground: Boolean = true,
    opening: Boolean = false,
) {
    var isTimelineSeeking by remember(video.id) { mutableStateOf(false) }
    val pinchEnabled = com.futo.platformplayer.compose.rememberPlaybackOptions().pinchZoom && isFullscreen && !video.playbackAudioOnly
    var videoTransform by remember(video.id, isFullscreen, pinchEnabled) { mutableStateOf(VideoViewportTransform()) }
    var viewportSize by remember(video.id, isFullscreen) { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    val twoFingerSession = remember(video.id, isFullscreen) { TwoFingerGestureSession() }
    val aspectRatio = if (playback.currentVideoId == video.id && (playback.currentVideoWidth ?: 0) > 0 &&
        (playback.currentVideoHeight ?: 0) > 0) playback.currentVideoWidth!!.toFloat() *
        player.videoSize.pixelWidthHeightRatio / playback.currentVideoHeight!! else Float.NaN
    LaunchedEffect(viewportSize, aspectRatio) {
        videoTransform = videoTransform.constrained(fittedVideoSize(viewportSize, aspectRatio))
    }
    val frameReady = rememberVideoFrameReady(player, video.id, isFullscreen to video.isDrmProtected)
    val cardMotion = LocalPlayerCardTransition.current
    var transitionFrame by remember(video.id, isFullscreen) { mutableStateOf(
        cardMotion?.request?.source?.takeIf { it.destination == "video:${video.id}" && !isFullscreen }?.previewFrame)
    }
    val frameCover = remember(video.id, isFullscreen, video.isDrmProtected) { Animatable(1f) }
    LaunchedEffect(frameReady) {
        if (frameReady) { frameCover.animateTo(0f, tween(100)); transitionFrame = null } else frameCover.snapTo(1f)
    }
    val seekPreviewPlayback = com.futo.platformplayer.compose.playback.LocalSeekPreviewPlayback.current
    val setTimelineSeeking: (Boolean) -> Unit = { seeking ->
        isTimelineSeeking = seeking
        seekPreviewPlayback(video.id, seeking)
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        setTimelineSeeking(false)
    }
    var blurPlayerView by remember(video.id, isFullscreen, video.isDrmProtected) { mutableStateOf<PlayerView?>(null) }
    var surfaceHeightPx by remember(isFullscreen) { mutableIntStateOf(0) }
    var surfaceOrigin by remember(isFullscreen) { mutableStateOf(Offset.Zero) }
    var settingsButtonBounds by remember(isFullscreen) { mutableStateOf<Rect?>(null) }
    val seekTouchTargetHeight = if (isFullscreen && surfaceHeightPx > 0) {
        with(LocalDensity.current) { (surfaceHeightPx / 5f).toDp().coerceAtLeast(48.dp) }
    } else 48.dp
    var speedHolding by remember(video.id, isFullscreen) { mutableStateOf(false) }
    val fastControlsFadeMs = LocalContext.current.resources.getInteger(android.R.integer.config_shortAnimTime)
    var controlsFadeMs by remember(video.id, isFullscreen) { mutableIntStateOf(fastControlsFadeMs) }
    val tapSequence = remember(video.id, isFullscreen) { PlayerTapSequence() }
    val inputEventTime = remember { longArrayOf(0L) }
    val latestPlayback by androidx.compose.runtime.rememberUpdatedState(playback)
    val latestSeekBy by androidx.compose.runtime.rememberUpdatedState(onSeekBy)
    val brainrot = com.futo.platformplayer.compose.ui.LocalBrainrotPlayer.current
    val leftHanded = com.futo.platformplayer.compose.ui.LocalInteractionControls.current.controlsAtLayoutStart
    val actionsAtStart = leftHanded || topControlsAtStart
    var controlsVisible by remember(video.id, isFullscreen, brainrot) { mutableStateOf(!brainrot) }
    var isPointerDown by remember(video.id, isFullscreen) { mutableStateOf(false) }
    var interactionSequence by remember(video.id, isFullscreen) { mutableStateOf(0) }
    var seekFeedbackSequence by remember(video.id, isFullscreen) { mutableStateOf(0) }
    var seekFeedbackForward by remember(video.id, isFullscreen) { mutableStateOf(true) }
    var seekFeedbackSeconds by remember(video.id, isFullscreen) { mutableIntStateOf(10) }
    var showSettings by rememberSaveable(video.id, isFullscreen) { mutableStateOf(false) }
    var settingsPageName by rememberSaveable(video.id, isFullscreen) {
        mutableStateOf(PlayerSettingsPage.Main.name)
    }
    var controlsLocked by rememberSaveable(video.id, isFullscreen) { mutableStateOf(false) }
    val levelGesture = rememberPlayerLevelGesture(isFullscreen)
    var lastSkipNoticeCategory by remember(video.id) {
        mutableStateOf(SponsorBlockCategory.Sponsor)
    }
    val isPlaylistPlayback = playback.queueVideoIds.size > 1
    val previousAvailable = canGoPrevious || player.currentPosition > 5_000L
    val showControls = !controlsLocked && !speedHolding &&
        (controlsVisible || playback.errorMessage != null)
    val controlsVisibilityAlpha = animateFloatAsState(
        targetValue = if (showControls) 1f else 0f,
        animationSpec = tween(durationMillis = controlsFadeMs, easing = LinearEasing),
        label = "player-controls-visibility",
    )
    val controlsAreDrawn by remember {
        derivedStateOf { controlsVisibilityAlpha.value > 0.01f }
    }

    LaunchedEffect(
        controlsVisible,
        playback.isPlaying,
        playback.errorMessage,
        showSettings,
        isPointerDown,
        isTimelineSeeking,
        interactionSequence,
    ) {
        if (
            controlsVisible && playback.isPlaying && playback.errorMessage == null &&
            !showSettings && !isPointerDown && !isTimelineSeeking
        ) {
            delay(2_000)
            controlsFadeMs = 700
            controlsVisible = false
        }
    }
    LaunchedEffect(controlsAlpha) {
        if (controlsAlpha < 0.9f) {
            showSettings = false
            controlsVisible = false
            tapSequence.reset()
        }
    }
    LaunchedEffect(isPointerDown, speedHolding, holdToSpeedEnabled) {
        if (speedHolding && (!isPointerDown || !holdToSpeedEnabled)) {
            speedHolding = false
            onSpeedHoldEnd()
        }
    }
    DisposableEffect(video.id, isFullscreen) {
        onDispose {
            if (speedHolding) onSpeedHoldEnd()
        }
    }
    LaunchedEffect(sponsorBlockSkipNotice?.sequence) {
        sponsorBlockSkipNotice?.let { lastSkipNoticeCategory = it.category }
    }

    Box(
        modifier = modifier
            .then(if (isFullscreen) Modifier.onGloballyPositioned {
                viewportSize = androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())
                surfaceHeightPx = it.size.height
                surfaceOrigin = it.positionInRoot()
            } else Modifier)
            .background(if (drawVideoBackground) Color.Black else Color.Transparent)
            // Seek previews and animated controls must never draw over the Now Playing header.
            .clipToBounds()
            .fullscreenPinchZoom(pinchEnabled && !controlsLocked && !showSettings, gestureKey = video.id,
                onGestureStart = {
                    twoFingerSession.begin()
                    tapSequence.reset()
                    setTimelineSeeking(false)
                    levelGesture.showing = false
                    if (speedHolding) { speedHolding = false; onSpeedHoldEnd() }
                }, onGestureEnd = { twoFingerSession.end() }) { change ->
                videoTransform = videoTransform.transformed(change, aspectRatio)
            }
            .pointerInput(video.id, isFullscreen) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.firstOrNull()?.let { inputEventTime[0] = it.uptimeMillis }
                        val pointerIsDown = event.changes.any { it.pressed }
                        if (pointerIsDown != isPointerDown) {
                            isPointerDown = pointerIsDown
                            if (!pointerIsDown) interactionSequence += 1
                        }
                    }
                }
            }
            .testTag("media-player"),
    ) {
        // Widevine video must bypass HWUI. Feeding a protected decoder buffer into the normal
        // TextureView makes Android's RenderThread abort with Invalid GrBackendTexture. Recreate
        // the PlayerView when resolution discovers DRM and use the same SurfaceView path as the
        // original Grayjay player. Fullscreen also uses a separate surface for accurate frame
        // pacing independent of UI redraws. The morphing inline player retains its TextureView.
        key(video.id, video.isDrmProtected, isFullscreen) {
            AndroidView(
                factory = { context ->
                    (LayoutInflater.from(context).inflate(
                        playerViewLayout(video.isDrmProtected, isFullscreen),
                        null,
                        false,
                    ) as PlayerView).apply {
                        useController = false
                        setKeepContentOnPlayerReset(false)
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (videoSurfaceView as? SurfaceView)?.setSecure(video.isDrmProtected)
                        if (android.os.Build.VERSION.SDK_INT == 34) setEnableComposeSurfaceSyncWorkaround(true)
                        keepScreenOn = true
                    }
                },
                update = {
                    blurPlayerView = it
                    it.scaleX = videoTransform.scale
                    it.scaleY = videoTransform.scale
                    it.translationX = videoTransform.offset.x
                    it.translationY = videoTransform.offset.y
                    it.alpha = videoAlpha().coerceIn(0f, 1f) * if (frameReady) 1f else 0f
                    PlayerViewTargets.attach(it, player)
                },
                onReset = PlayerViewTargets::detach,
                onRelease = PlayerViewTargets::detach,
                modifier = Modifier.fillMaxSize(),
            )
            if (!video.playbackAudioOnly) SeekVideoBlur(blurPlayerView, isTimelineSeeking, video.isDrmProtected)
        }
        if (!video.playbackAudioOnly && (!frameReady || frameCover.value > .001f)) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                scaleX = videoTransform.scale
                scaleY = videoTransform.scale
                translationX = videoTransform.offset.x
                translationY = videoTransform.offset.y
                alpha = videoAlpha() * if (frameReady) frameCover.value else 1f
            }.background(MaterialTheme.colorScheme.surfaceContainerHighest).testTag("video-awaiting-frame")) {
                val heldFrame = transitionFrame
                if (heldFrame != null) Image(heldFrame.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else if (video.thumbnailUrl.isNotBlank()) RemoteBitmapImage(video.thumbnailUrl,
                    MaterialTheme.colorScheme.surfaceContainerHighest, Modifier.fillMaxSize(),
                    requestHeaders = video.thumbnailRequestHeaders,
                    requestSize = androidx.compose.ui.unit.IntSize(768, 768), cropToBounds = true)
            }
        }
        if (video.playbackAudioOnly) {
            AudioOnlySpectrogram(
                playback = playback,
                modifier = Modifier.fillMaxSize(),
            )
        }
        AnimatedVisibility(
            visible = sponsorBlockSkipNotice != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = if (isFullscreen) (-72).dp else (-58).dp)
                .zIndex(5f)
                .testTag("sponsorblock-skip-notice"),
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(220)),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
            ) {
                Text(
                    text = stringResource(sponsorBlockSkipNoticeText(lastSkipNoticeCategory)),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (controlsAlpha > 0.01f) Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = controlsAlpha.coerceIn(0f, 1f) },
        ) {
        if (isLoading && !opening && playback.errorMessage == null) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (isFullscreen) 52.dp else 46.dp)
                    .testTag("player-loading"),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.24f),
                strokeWidth = 4.dp,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .fullscreenLevelGestures(isFullscreen, controlsLocked, levelGesture)
                .pointerInput(video.id, controlsLocked, holdToSpeedEnabled) {
                    detectTapGestures(
                        onPress = {
                            if (!tryAwaitRelease()) tapSequence.reset()
                        },
                        onTap = { tap ->
                            when (val action = tapSequence.released(inputEventTime[0],
                                tap.x / size.width.coerceAtLeast(1),
                                !controlsLocked && !video.isLive && latestPlayback.durationMs > 0 && latestPlayback.errorMessage == null,
                                android.view.ViewConfiguration.getDoubleTapTimeout().toLong())) {
                                PlayerTapAction.ToggleControls -> {
                                    controlsFadeMs = fastControlsFadeMs
                                    controlsVisible = !controlsVisible
                                }
                                is PlayerTapAction.Seek -> {
                                    controlsFadeMs = 0
                                    controlsVisible = false
                                    seekFeedbackForward = action.direction > 0
                                    seekFeedbackSeconds = action.accumulatedSeconds
                                    seekFeedbackSequence++
                                    latestSeekBy(action.direction * 10_000L)
                                }
                            }
                        },
                        onLongPress = {
                            tapSequence.reset()
                            if (
                                holdToSpeedEnabled && !controlsLocked &&
                                latestPlayback.errorMessage == null && !speedHolding
                            ) {
                                speedHolding = true
                                controlsFadeMs = fastControlsFadeMs
                                controlsVisible = true
                                onSpeedHoldStart()
                            }
                        },
                    )
                },
        )

        PlayerLevelIndicator(levelGesture, Modifier
            .align(if (levelGesture.volume) androidx.compose.ui.AbsoluteAlignment.TopRight
                else androidx.compose.ui.AbsoluteAlignment.TopLeft)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = 24.dp, vertical = 84.dp).zIndex(8f))
        if (seekFeedbackSequence > 0) {
            key(seekFeedbackSequence) {
                DoubleTapSeekFeedback(
                    forward = seekFeedbackForward,
                    seconds = seekFeedbackSeconds,
                    isFullscreen = isFullscreen,
                    modifier = Modifier
                        // The tap zones are physical (right half = forward), so the feedback must
                        // not be mirrored to the opposite side in right-to-left layouts.
                        .align(
                            if (seekFeedbackForward) androidx.compose.ui.AbsoluteAlignment.CenterRight
                            else androidx.compose.ui.AbsoluteAlignment.CenterLeft,
                        )
                        .fillMaxHeight()
                        .fillMaxWidth(0.43f),
                )
            }
        }

        val openingVisibility = rememberOpeningVisibility(video.id, opening && playback.errorMessage == null && !controlsLocked)
        if (controlsAreDrawn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = controlsVisibilityAlpha.value }
                    .recognitionControlsReveal()
                    .then(
                        if (isFullscreen) {
                            Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        },
                    ),
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.58f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.76f),
                            ),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .then(
                        if (isFullscreen && isPortraitFullscreen) Modifier.statusBarsPadding()
                        else Modifier,
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isFullscreen && !isPortraitFullscreen && leftHanded) PlayerTopActionButtons(
                    isFullscreen = true, hideSettingsActions = showSettings,
                    onLockControls = { tapSequence.reset(); controlsFadeMs = fastControlsFadeMs; controlsLocked = true; controlsVisible = true; showSettings = false },
                    onSettingsBoundsChanged = { settingsButtonBounds = it },
                    onSettings = { settingsPageName = PlayerSettingsPage.Main.name; showSettings = true; controlsVisible = true },
                    onFullscreen = onFullscreen,
                )
                if (isFullscreen) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp),
                    ) {
                        Text(
                            text = video.title,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (video.creator.isNotBlank()) Text(
                            text = video.creator,
                            color = Color.White.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                } else {
                    if (!actionsAtStart) Spacer(Modifier.weight(1f))
                }
                if (!isPortraitFullscreen && (!isFullscreen || !leftHanded)) PlayerTopActionButtons(
                    isFullscreen = isFullscreen,
                    hideSettingsActions = isFullscreen && showSettings,
                    onLockControls = {
                        tapSequence.reset()
                        controlsFadeMs = fastControlsFadeMs
                        controlsLocked = true
                        controlsVisible = true
                        showSettings = false
                    },
                    onSettingsBoundsChanged = { settingsButtonBounds = it },
                    onSettings = {
                        settingsPageName = PlayerSettingsPage.Main.name
                        showSettings = true
                        controlsVisible = true
                    },
                    onFullscreen = onFullscreen,
                )
                if (!isFullscreen && actionsAtStart) Spacer(Modifier.weight(1f))
            }

            if (isFullscreen && isPortraitFullscreen) Column(
                Modifier.align(if (leftHanded) Alignment.BottomStart else Alignment.BottomEnd)
                    .graphicsLayer { alpha = if (showSettings) 0f else 1f }
                    .then(if (showSettings) Modifier.clearAndSetSemantics {} else Modifier)
                    .padding(start = 16.dp, end = 16.dp, bottom = 124.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(onClick = { controlsLocked = true; controlsVisible = true; showSettings = false },
                    enabled = !showSettings, modifier = Modifier.size(52.dp).testTag("player-lock")) {
                    Icon(Icons.Outlined.Lock, stringResource(R.string.lock_controls), tint = Color.White)
                }
                IconButton(onClick = { settingsPageName = PlayerSettingsPage.Main.name; showSettings = true; controlsVisible = true },
                    enabled = !showSettings, modifier = Modifier.size(52.dp)
                        .onGloballyPositioned { settingsButtonBounds = it.boundsInRoot() }.testTag("player-settings")) {
                    Icon(Icons.Outlined.Settings, stringResource(R.string.player_settings), tint = Color.White)
                }
                IconButton(onClick = onFullscreen, modifier = Modifier.size(52.dp).testTag("player-fullscreen")) {
                    Icon(Icons.Outlined.FullscreenExit, stringResource(R.string.exit_fullscreen), tint = Color.White)
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = if (isFullscreen) (-26).dp else (-8).dp)
                    .testTag("player-transport-controls"),
                horizontalArrangement = Arrangement.spacedBy(
                    if (isPlaylistPlayback) {
                        if (isFullscreen) ((LocalConfiguration.current.screenWidthDp.dp - 144.dp - 136.dp - 24.dp) / 2)
                            .coerceIn(4.dp, 44.dp) else 30.dp
                    } else {
                        0.dp
                    },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isPlaylistPlayback) {
                    Surface(
                        onClick = onSkipPrevious,
                        enabled = previousAvailable,
                        modifier = Modifier.size(if (isFullscreen) 68.dp else 60.dp).testTag("player-previous"),
                        shape = CircleShape, color = Color.Black.copy(alpha = if (previousAvailable) .62f else .30f),
                        contentColor = Color.White,
                    ) {
                        Icon(
                            Icons.Outlined.SkipPrevious,
                            contentDescription = stringResource(R.string.previous_video),
                            tint = Color.White.copy(alpha = if (previousAvailable) 1f else 0.38f),
                            modifier = Modifier.padding(if (isFullscreen) 13.dp else 12.dp).fillMaxSize(),
                        )
                    }
                }
                if (isLoading) {
                    Spacer(Modifier.size(if (isFullscreen) 144.dp else 86.dp))
                } else {
                    Surface(
                        modifier = Modifier.size(if (isFullscreen) 144.dp else 86.dp)
                            .testTag("player-play-pause"),
                        onClick = onTogglePlayback,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.62f),
                        contentColor = Color.White,
                    ) {
                        MorphingPlayPauseIcon(
                            isPlaying = playback.isPlaying,
                            description = stringResource(
                                if (playback.isPlaying) R.string.pause else R.string.play,
                            ),
                            modifier = Modifier.padding(if (isFullscreen) 33.dp else 20.dp),
                        )
                    }
                }
                if (isPlaylistPlayback) {
                    Surface(
                        onClick = onSkipNext,
                        enabled = canGoNext,
                        modifier = Modifier.size(if (isFullscreen) 68.dp else 60.dp).testTag("player-next"),
                        shape = CircleShape, color = Color.Black.copy(alpha = if (canGoNext) .62f else .30f),
                        contentColor = Color.White,
                    ) {
                        Icon(
                            Icons.Outlined.SkipNext,
                            contentDescription = stringResource(R.string.next_video),
                            tint = Color.White.copy(alpha = if (canGoNext) 1f else 0.38f),
                            modifier = Modifier.padding(if (isFullscreen) 13.dp else 12.dp).fillMaxSize(),
                        )
                    }
                }
            }

            if (openingVisibility.timelineAvailable) PlayerTimelineRow(
                twoFingerSession = twoFingerSession,
                seekTouchTargetHeight = seekTouchTargetHeight,
                video = video,
                player = player,
                remotePositionMs = playback.positionMs.takeIf { playback.isCasting },
                durationMs = playback.durationMs,
                bufferedPercentage = playback.bufferedPercentage,
                sponsorBlockSegments = sponsorBlockSegments,
                isFullscreen = isFullscreen,
                isPortraitFullscreen = isPortraitFullscreen,
                onSeek = onSeek,
                onSeekingChanged = setTimelineSeeking,
                onStoryboardLoadFailure = onStoryboardLoadFailure,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .offset(
                        y = when {
                            isFullscreen && isPortraitFullscreen -> (-34).dp
                            isFullscreen -> (-10).dp
                            else -> 0.dp
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
            }
        }

        OpeningStatus(openingVisibility, Modifier
            .align(Alignment.BottomCenter).fillMaxWidth().then(if (isFullscreen) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
            .padding(bottom = if (isFullscreen && isPortraitFullscreen) 34.dp else if (isFullscreen) 10.dp else 0.dp),
            skipAds = video.sourceId == "youtube" && !video.isLive &&
                com.futo.platformplayer.compose.onboarding.LocalGuidedSetup.current.sponsorAutomatic &&
                (sponsorBlockVideoOverride ?: sponsorBlockInheritedRule).let { rule ->
                    rule.enabled && com.futo.platformplayer.compose.sponsorblock.SponsorBlockCategory.Sponsor in rule.categories
                })
        if (controlsLocked && controlsVisible) {
            Surface(
                modifier = Modifier
                    .align(if (isFullscreen) Alignment.BottomStart else Alignment.CenterStart)
                    .then(if (isFullscreen) Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom))
                        .padding(start = 16.dp, bottom = 64.dp)
                    else Modifier.padding(16.dp))
                    .testTag("player-unlock"),
                onClick = {
                    controlsLocked = false
                    controlsFadeMs = fastControlsFadeMs
                    controlsVisible = true
                },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.68f),
                contentColor = Color.White,
            ) {
                Icon(
                    Icons.Outlined.LockOpen,
                    contentDescription = stringResource(R.string.unlock_player_controls),
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        playback.errorMessage?.let { message ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(message, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    AdaptiveButton(
                        onClick = onRetryPlayback,
                        modifier = Modifier.testTag("player-retry"),
                    ) { Text(stringResource(R.string.retry)) }
                }
            }
        }

        AnimatedVisibility(
            visible = speedHolding,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(
                    if (isFullscreen && isPortraitFullscreen) Modifier.statusBarsPadding()
                    else Modifier,
                )
                .padding(top = 20.dp)
                .testTag("hold-speed-indicator"),
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = Color.Black.copy(alpha = 0.78f),
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("2×", style = MaterialTheme.typography.titleMedium, fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold)
                    Icon(
                        Icons.Outlined.FastForward,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !LocalMusicPresentation.current && !video.sourceId.equals("spotify", true) &&
                resumePositionFraction != null && playback.durationMs > 0L &&
                playback.errorMessage == null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(
                    if (isFullscreen && isPortraitFullscreen) Modifier.statusBarsPadding()
                    else Modifier,
                )
                .padding(top = if (isFullscreen) 18.dp else 12.dp)
                .testTag("continue-from-history"),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
        ) {
            val positionMs = (playback.durationMs * (resumePositionFraction ?: 0f))
                .toLong()
                .coerceIn(0L, playback.durationMs)
            Surface(
                onClick = onResumeFromHistory,
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(
                        stringResource(
                            R.string.continue_from_position,
                            formatPlaybackTime(positionMs),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        }
        if (!isFullscreen && controlsAlpha > 0.5f) com.futo.platformplayer.compose.ui.YoutubeAutoplayPrompt(Modifier.align(Alignment.Center).zIndex(10f))
        val manualSponsor = com.futo.platformplayer.compose.ui.LocalManualSponsorSkip.current
        if (manualSponsor.segment != null && (isFullscreen || controlsAlpha > 0.5f)) {
            AdaptiveButton(
                onClick = manualSponsor.skip,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).zIndex(10f)
                    .testTag("sponsorblock-manual-skip"),
            ) { Text(stringResource(R.string.sponsorblock_skip_now)) }
        }
    if (showSettings || isFullscreen) {
        PlayerSettingsSheet(
            visible = showSettings,
            anchorBounds = settingsButtonBounds?.translate(-surfaceOrigin),
            page = com.futo.platformplayer.compose.ui.restoredEnumValue(settingsPageName, PlayerSettingsPage.Main),
            video = video,
            playback = playback,
            isFullscreen = isFullscreen,
            isPortraitFullscreen = isPortraitFullscreen,
            perChannelPlaybackSpeedEnabled = perChannelPlaybackSpeedEnabled,
            videoPlaybackSpeedOverride = videoPlaybackSpeedOverride,
            channelPlaybackSpeed = channelPlaybackSpeed,
            defaultPlaybackSpeed = defaultPlaybackSpeed,
            preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio,
            onPageChange = { settingsPageName = it.name },
            onDismiss = { showSettings = false },
            onQualityChange = {
                onQualityChange(it)
                showSettings = false
            },
            onSpeedChange = {
                onSpeedChange(it)
                showSettings = false
            },
            onUseChannelSpeed = {
                onUseChannelSpeed()
                showSettings = false
            },
            onChannelSpeedChange = {
                onChannelSpeedChange(it)
                showSettings = false
            },
            sponsorBlockInheritedRule = sponsorBlockInheritedRule,
            sponsorBlockVideoOverride = sponsorBlockVideoOverride,
            onSponsorBlockVideoOverrideChange = onSponsorBlockVideoOverrideChange,
            onAudioLanguageChange = {
                onAudioLanguageChange(it)
                showSettings = false
            },
            onCaptionsEnabledChange = {
                onCaptionsEnabledChange(it)
                showSettings = false
            },
            onSubtitleLanguageChange = {
                onSubtitleLanguageChange(it)
                showSettings = false
            },
            onLockControls = {
                controlsLocked = true
                controlsVisible = true
                showSettings = false
            },
        )
    }
    }
}

@androidx.annotation.StringRes
private fun sponsorBlockSkipNoticeText(category: SponsorBlockCategory): Int = when (category) {
    SponsorBlockCategory.Sponsor -> R.string.sponsorblock_skipped_sponsor
    SponsorBlockCategory.SelfPromotion -> R.string.sponsorblock_skipped_self_promotion
    SponsorBlockCategory.Interaction -> R.string.sponsorblock_skipped_interaction
    SponsorBlockCategory.Intro -> R.string.sponsorblock_skipped_intro
    SponsorBlockCategory.Outro -> R.string.sponsorblock_skipped_outro
    SponsorBlockCategory.Preview -> R.string.sponsorblock_skipped_preview
    SponsorBlockCategory.MusicOfftopic -> R.string.sponsorblock_skipped_music_offtopic
    SponsorBlockCategory.Filler -> R.string.sponsorblock_skipped_filler
}

@androidx.annotation.LayoutRes
internal fun playerViewLayout(isDrmProtected: Boolean, isFullscreen: Boolean = false): Int = if (isDrmProtected || isFullscreen) {
    R.layout.view_compose_secure_player
} else {
    R.layout.view_compose_player
}

@Composable
private fun PlayerTopActionButtons(
    isFullscreen: Boolean,
    onSettings: () -> Unit,
    onFullscreen: () -> Unit,
    onLockControls: () -> Unit,
    hideSettingsActions: Boolean,
    onSettingsBoundsChanged: (Rect) -> Unit = {},
) {
    val leftHanded = com.futo.platformplayer.compose.ui.LocalInteractionControls.current.controlsAtLayoutStart
    Row(modifier = Modifier.padding(start = if (isFullscreen && leftHanded) 34.dp else 0.dp,
        end = if (isFullscreen && !leftHanded) 34.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.offset(y = if (isFullscreen) 8.dp else 0.dp)
                .onGloballyPositioned { onSettingsBoundsChanged(it.boundsInRoot()) }
                .graphicsLayer { alpha = if (hideSettingsActions) 0f else 1f }
                .then(if (hideSettingsActions) Modifier.clearAndSetSemantics {} else Modifier),
            horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 16.dp else 0.dp),
        ) {
        if (isFullscreen) IconButton(
            onClick = onLockControls, enabled = !hideSettingsActions,
            modifier = Modifier.size(56.dp).testTag("player-lock"),
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.lock_controls),
                tint = Color.White, modifier = Modifier.size(28.dp))
        }
        IconButton(
            onClick = onSettings,
            enabled = !hideSettingsActions,
            modifier = Modifier
                .size(if (isFullscreen) 56.dp else 48.dp)
                .testTag("player-settings"),
        ) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.player_settings),
                tint = Color.White,
                modifier = Modifier.size(if (isFullscreen) 30.dp else 24.dp),
            )
        }
        }
        IconButton(
            onClick = onFullscreen,
            modifier = Modifier
                .offset(y = if (isFullscreen) 8.dp else 0.dp)
                .size(if (isFullscreen) 56.dp else 48.dp)
                .testTag("player-fullscreen"),
        ) {
            Icon(
                if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                contentDescription = stringResource(
                    if (isFullscreen) R.string.exit_fullscreen else R.string.enter_fullscreen,
                ),
                tint = Color.White,
                modifier = Modifier.size(if (isFullscreen) 30.dp else 24.dp),
            )
        }
    }
}

/**
 * Keeps the frequently changing playback clock below the PlayerSurface composition boundary.
 * Updating the root player surface twice a second used to recreate every overlay, brush and
 * control object, producing a large GC about every ten seconds while video was playing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerTimelineRow(
    video: VideoUiModel,
    player: Player,
    remotePositionMs: Long?,
    durationMs: Long,
    bufferedPercentage: Int,
    sponsorBlockSegments: List<SponsorBlockSegment>,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    onSeek: (Float) -> Unit,
    onSeekingChanged: (Boolean) -> Unit,
    onStoryboardLoadFailure: () -> Unit = {},
    modifier: Modifier = Modifier,
    seekTouchTargetHeight: androidx.compose.ui.unit.Dp = 48.dp,
    labelColor: Color = Color.White,
    twoFingerSession: TwoFingerGestureSession? = null,
) {
    val touchHeight = if (isFullscreen) seekTouchTargetHeight.coerceAtLeast(48.dp) else 48.dp
    // Grow the input area upwards; retain the existing visible track, thumb and label baseline.
    val visualOffset = (touchHeight - 48.dp) / 2
    val sliderInteraction = remember { MutableInteractionSource() }
    val seekEnabled = !video.isLive && durationMs > 0L
    val sliderColors = SliderDefaults.colors(
        activeTrackColor = Color.Transparent,
        inactiveTrackColor = Color.Transparent,
        disabledActiveTrackColor = Color.Transparent,
        disabledInactiveTrackColor = Color.Transparent,
    )
    var playerPositionMs by remember(video.id) {
        mutableLongStateOf(player.currentPosition.coerceAtLeast(0L))
    }
    var playerBufferedPositionMs by remember(player, video.id) {
        mutableLongStateOf(player.bufferedPosition.coerceAtLeast(0L))
    }
    var seekProgress by rememberSaveable(video.id) { mutableFloatStateOf(0f) }
    var isSeeking by remember(video.id) { mutableStateOf(false) }
    var seekGeneration by remember(video.id) { mutableLongStateOf(0L) }
    val gestureGeneration = twoFingerSession?.generation ?: 0L
    var pendingSeekPositionMs by remember(video.id) { mutableStateOf<Long?>(null) }
    var storyboardUnavailable by remember(video.id, video.storyboard) { mutableStateOf(false) }
    LaunchedEffect(gestureGeneration) {
        if (isSeeking && seekGeneration != gestureGeneration) {
            isSeeking = false
            onSeekingChanged(false)
        }
    }

    LaunchedEffect(player, video.id, remotePositionMs != null) {
        if (remotePositionMs == null) {
            while (isActive) {
                val currentPosition = player.currentPosition.coerceAtLeast(0L)
                if (playerPositionMs != currentPosition) playerPositionMs = currentPosition
                playerBufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L)
                delay(250)
            }
        }
    }
    DisposableEffect(video.id) {
        onDispose { onSeekingChanged(false) }
    }
    LaunchedEffect(sliderInteraction, video.id) {
        sliderInteraction.interactions.collect { interaction ->
            if (interaction is androidx.compose.foundation.interaction.DragInteraction.Cancel) {
                isSeeking = false
                onSeekingChanged(false)
            }
        }
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        isSeeking = false
        onSeekingChanged(false)
    }

    val observedPositionMs = remotePositionMs ?: playerPositionMs
    LaunchedEffect(observedPositionMs, pendingSeekPositionMs) {
        val targetPositionMs = pendingSeekPositionMs ?: return@LaunchedEffect
        if (seekPositionReached(observedPositionMs, targetPositionMs)) {
            pendingSeekPositionMs = null
        } else {
            // Media3 and cast receivers normally expose the requested position immediately. Keep
            // the thumb pinned briefly for slower receivers, but do not mask a failed seek forever.
            delay(2_000)
            if (pendingSeekPositionMs == targetPositionMs) pendingSeekPositionMs = null
        }
    }
    val currentPositionMs = pendingSeekPositionMs ?: observedPositionMs
    val positionProgress = if (durationMs > 0L) {
        (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayedProgress = if (isSeeking) seekProgress else positionProgress
    val displayedPositionMs = if (isSeeking) {
        seekPreviewPositionMs(durationMs, seekProgress)
    } else {
        currentPositionMs
    }
    val bufferedProgress by animateFloatAsState(
        targetValue = if (video.isLive || durationMs <= 0L) {
            0f
        } else {
            val buffered = if (remotePositionMs == null) playerBufferedPositionMs.toFloat() / durationMs
                else bufferedPercentage.coerceIn(0, 100) / 100f
            buffered.coerceIn(0f, 1f).coerceAtLeast(positionProgress)
        },
        animationSpec = tween(durationMillis = 220),
        label = "player-buffered-progress",
    )
    val progressColor = MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (video.isLive) stringResource(R.string.live)
            else formatPlaybackTime(displayedPositionMs),
            color = labelColor,
            textAlign = TextAlign.Start,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .widthIn(min = if (isFullscreen) 58.dp else 46.dp)
                .offset(y = visualOffset)
                .testTag("playback-elapsed"),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp),
        ) {
            val density = LocalDensity.current
            val storyboardWidth = if (isFullscreen) 240.dp else 128.dp
            val storyboardFrame = remember(
                isSeeking,
                video.storyboard,
                displayedPositionMs,
                storyboardWidth,
                density,
                storyboardUnavailable,
            ) {
                if (!isSeeking || storyboardUnavailable) null else video.storyboard?.frameAt(
                    positionMs = displayedPositionMs,
                    targetWidthPx = with(density) { storyboardWidth.roundToPx() },
                )
            }
            Slider(
                value = displayedProgress,
                enabled = seekEnabled,
                onValueChange = {
                    if (twoFingerSession?.active == true) return@Slider
                    if (!isSeeking) {
                        seekGeneration = twoFingerSession?.generation ?: 0L
                        isSeeking = true
                        onSeekingChanged(true)
                    }
                    seekProgress = it
                },
                onValueChangeFinished = {
                    if (twoFingerSession != null && (twoFingerSession.active || seekGeneration != twoFingerSession.generation)) {
                        isSeeking = false
                        onSeekingChanged(false)
                        return@Slider
                    }
                    if (!isSeeking) return@Slider
                    val targetPositionMs = seekPreviewPositionMs(durationMs, seekProgress)
                    pendingSeekPositionMs = targetPositionMs
                    if (remotePositionMs == null) playerPositionMs = targetPositionMs
                    onSeek(seekProgress)
                    isSeeking = false
                    onSeekingChanged(false)
                },
                colors = sliderColors,
                interactionSource = sliderInteraction,
                thumb = {
                    Box(
                        Modifier.size(width = PlayerSeekHandleWidth, height = touchHeight)
                            .padding(bottom = (48.dp - PlayerSeekHandleHeight) / 2),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(Modifier.size(PlayerSeekHandleWidth, PlayerSeekHandleHeight)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(PlayerSeekHandleWidth / 2))
                            .background(if (seekEnabled) progressColor else Color.White.copy(alpha = 0.38f))
                            .testTag("player-seek-handle"))
                    }
                },
                track = { sliderState ->
                    PlayerSeekTrack(
                        progress = sliderState.value,
                        bufferedProgress = bufferedProgress,
                        durationMs = durationMs,
                        segments = sponsorBlockSegments,
                        progressColor = progressColor,
                        unplayedColor = if (LocalMusicPresentation.current) MaterialTheme.colorScheme.primary.copy(alpha = .15f) else Color.White.copy(alpha = .22f),
                        bufferedColor = if (LocalMusicPresentation.current) MaterialTheme.colorScheme.primary.copy(alpha = .35f) else Color.White.copy(alpha = .52f),
                        modifier = Modifier.offset(y = visualOffset),
                    )
                },
                modifier = Modifier.fillMaxWidth().height(touchHeight).testTag("player-seek-touch-area"),
            )
            if (isSeeking) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .zIndex(2f)
                        .playerSeekPreviewPlacement(displayedProgress, touchHeight)
                        .testTag("player-seek-preview"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (storyboardFrame != null) {
                        Surface(
                            modifier = Modifier
                                .size(
                                    width = storyboardWidth,
                                    height = storyboardWidth * (9f / 16f),
                                )
                                .testTag("player-seek-storyboard"),
                            shape = MaterialTheme.shapes.medium,
                            color = Color.Black,
                            contentColor = Color.White,
                            shadowElevation = 7.dp,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Color.White.copy(alpha = 0.42f),
                            ),
                        ) {
                            AndroidView(
                                factory = { context -> StoryboardFrameView(context) },
                                update = { view ->
                                    view.onLoadFailure = {
                                        storyboardUnavailable = true
                                        onStoryboardLoadFailure()
                                    }
                                    view.showFrame(storyboardFrame)
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(Modifier.size(5.dp))
                    }
                    Surface(
                        modifier = Modifier.testTag("player-seek-time-tooltip"),
                        shape = MaterialTheme.shapes.small,
                        color = Color.Black.copy(alpha = 0.86f),
                        contentColor = Color.White,
                        shadowElevation = 4.dp,
                    ) {
                        Text(
                            text = formatPlaybackTime(
                                seekPreviewPositionMs(durationMs, seekProgress),
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        Text(
            text = if (video.isLive) "" else formatPlaybackTime(durationMs),
            color = labelColor,
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.widthIn(min = if (isFullscreen) 58.dp else 46.dp).offset(y = visualOffset),
        )
    }
}

internal fun Modifier.playerSeekPreviewPlacement(progress: Float, touchHeight: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(minWidth = 0, minHeight = 0),
    )
    val width = constraints.maxWidth
    val horizontalInset = PlayerSeekHandleWidth.roundToPx() / 2
    val trackWidth = (width - horizontalInset * 2).coerceAtLeast(0)
    val fraction = progress.coerceIn(0f, 1f).let {
        if (layoutDirection == LayoutDirection.Rtl) 1f - it else it
    }
    val thumbCenter = horizontalInset + (trackWidth * fraction).roundToInt()
    val left = (thumbCenter - placeable.width / 2)
        .coerceIn(0, (width - placeable.width).coerceAtLeast(0))
    val top = (touchHeight - 48.dp).roundToPx() - placeable.height - 6.dp.roundToPx()
    // Measure and position together: the first frame must not use a zero/previous preview size.
    // The overlay occupies no height, and uses physical coordinates to avoid mirroring twice.
    layout(width = width, height = 0) {
        placeable.place(left, top)
    }
}

@Composable
private fun DoubleTapSeekFeedback(
    forward: Boolean,
    seconds: Int = 10,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier,
) {
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pulse.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 620, easing = LinearOutSlowInEasing),
        )
    }
    val progress = pulse.value
    val contentScale = 0.84f + progress * 0.22f
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = (1f - progress).coerceIn(0f, 1f)
                scaleX = contentScale
                scaleY = contentScale
            }
            .testTag(if (forward) "player-seek-forward-feedback" else "player-seek-back-feedback"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val maximumRadius = size.minDimension * 0.72f
            drawCircle(
                color = Color.White.copy(alpha = 0.20f),
                radius = maximumRadius * (0.36f + progress * 0.64f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.13f),
                radius = maximumRadius * (0.20f + progress * 0.48f),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = if (forward) Icons.Outlined.Forward10 else Icons.Outlined.Replay10,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (isFullscreen) 52.dp else 44.dp),
            )
            Text(
                text = if (forward) "+$seconds" else "−$seconds",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun AudioOnlySpectrogram(
    playback: PlaybackUiState,
    modifier: Modifier = Modifier,
) {
    val rowCount = 22
    var spectrumHistory by remember { mutableStateOf<List<List<Float>>>(emptyList()) }
    LaunchedEffect(playback.audioSpectrum) {
        if (playback.audioSpectrum.isNotEmpty()) {
            spectrumHistory = (spectrumHistory + listOf(playback.audioSpectrum)).takeLast(rowCount)
        }
    }
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF090713), Color(0xFF121A25), Color(0xFF06070A)),
                ),
            )
            .testTag("audio-only-visualizer"),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val spectrumSize = spectrumHistory.maxOfOrNull(List<Float>::size) ?: 0
            if (spectrumSize == 0) return@Canvas
            val leadingEmptyRows = rowCount - spectrumHistory.size
            repeat(rowCount) { row ->
                val depth = row.toFloat() / (rowCount - 1).toFloat()
                val perspective = 0.22f * (1f - depth)
                val left = size.width * perspective
                val right = size.width * (1f - perspective)
                val baseline = size.height * (0.18f + depth * 0.70f)
                val amplitude = size.height * (0.025f + depth * 0.085f)
                val spectrum = if (row < leadingEmptyRows) {
                    emptyList()
                } else {
                    spectrumHistory[row - leadingEmptyRows]
                }
                val path = Path()
                var peakEnergy = 0f
                repeat(spectrumSize) { sample ->
                    val xNorm = sample.toFloat() / (spectrumSize - 1).coerceAtLeast(1).toFloat()
                    val energy = spectrum.getOrElse(sample) { 0f }.coerceIn(0f, 1f)
                    peakEnergy = maxOf(peakEnergy, energy)
                    val x = left + (right - left) * xNorm
                    val y = baseline - energy * amplitude
                    if (sample == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = Color.Black.copy(alpha = 0.45f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 4.5f,
                        cap = StrokeCap.Round,
                    ),
                )
                drawPath(
                    path = path,
                    color = viridis((depth * 0.30f + peakEnergy * 0.70f).coerceIn(0f, 1f)),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.2f,
                        cap = StrokeCap.Round,
                    ),
                )
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 56.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = Color.Black.copy(alpha = 0.54f),
            contentColor = Color.White,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(17.dp))
                Text(
                    stringResource(R.string.audio_label),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private val ViridisColors = listOf(
    Color(0xFF440154),
    Color(0xFF3B528B),
    Color(0xFF21918C),
    Color(0xFF5EC962),
    Color(0xFFFDE725),
)

private fun viridis(value: Float): Color {
    val scaled = value.coerceIn(0f, 1f) * (ViridisColors.size - 1)
    val index = scaled.toInt().coerceAtMost(ViridisColors.lastIndex - 1)
    return lerp(ViridisColors[index], ViridisColors[index + 1], scaled - index)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSettingsSheet(
    visible: Boolean,
    anchorBounds: Rect?,
    page: PlayerSettingsPage,
    video: VideoUiModel,
    playback: PlaybackUiState,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    perChannelPlaybackSpeedEnabled: Boolean,
    videoPlaybackSpeedOverride: Float?,
    channelPlaybackSpeed: Float?,
    sponsorBlockInheritedRule: SponsorBlockRule,
    sponsorBlockVideoOverride: SponsorBlockRule?,
    defaultPlaybackSpeed: Float,
    preferredAudioLanguage: String,
    preferOriginalAudio: Boolean,
    onPageChange: (PlayerSettingsPage) -> Unit,
    onDismiss: () -> Unit,
    onQualityChange: (Int?) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onUseChannelSpeed: () -> Unit,
    onChannelSpeedChange: (Float?) -> Unit,
    onSponsorBlockVideoOverrideChange: (SponsorBlockRule?) -> Unit,
    onAudioLanguageChange: (String?) -> Unit,
    onCaptionsEnabledChange: (Boolean) -> Unit,
    onSubtitleLanguageChange: (String?) -> Unit,
    onLockControls: () -> Unit,
) {
    val musicSettings = LocalMusicPresentation.current || video.sourceId.equals("spotify", true)
    val qualityDescription = playback.selectedVideoQuality?.let { "${it}p" }
        ?: playback.currentVideoHeight?.let { stringResource(R.string.auto_quality, it) }
        ?: stringResource(R.string.auto)
    val subtitleDescription = when {
        video.subtitleTracks.isEmpty() -> stringResource(R.string.not_available)
        !playback.captionsEnabled -> stringResource(R.string.off)
        playback.selectedSubtitleTrackIndex != null -> video.subtitleTracks
            .getOrNull(playback.selectedSubtitleTrackIndex)
            ?.name
            ?.ifBlank {
                video.subtitleTracks.getOrNull(playback.selectedSubtitleTrackIndex)
                    ?.language.orEmpty()
            }
            ?: stringResource(R.string.on)
        playback.selectedSubtitleLanguage != null -> video.subtitleTracks
            .firstOrNull { it.language == playback.selectedSubtitleLanguage }
            ?.name
            ?.ifBlank { playback.selectedSubtitleLanguage }
            ?: playback.selectedSubtitleLanguage
        else -> video.subtitleTracks.firstOrNull()?.name
            ?.ifBlank { stringResource(R.string.on) }
            ?: stringResource(R.string.on)
    }
    val resolvedAudioLanguage = playback.selectedAudioLanguage
        ?: video.resolvedAudioLanguage
    val resolvedAudioLanguageName = resolvedAudioLanguage?.let(::audioLanguageDisplayName)
    val audioLanguageDescription = when {
        playback.audioLanguageAutomatic && resolvedAudioLanguageName != null ->
            stringResource(R.string.automatic_with_value, resolvedAudioLanguageName)
        playback.audioLanguageAutomatic -> stringResource(R.string.automatic)
        resolvedAudioLanguageName != null -> resolvedAudioLanguageName
        else -> stringResource(R.string.not_available)
    }

    val content: @Composable () -> Unit = {
        androidx.compose.runtime.CompositionLocalProvider(LocalCompactPlayerSettings provides isFullscreen) {
        AnimatedContent(
            targetState = page,
            contentAlignment = Alignment.TopEnd,
            transitionSpec = {
                if (isFullscreen) {
                    val forward = targetState != PlayerSettingsPage.Main
                    (fadeIn(tween(130, delayMillis = 20)) + slideInHorizontally(tween(180)) {
                        if (forward) it / 8 else -it / 8
                    }).togetherWith(fadeOut(tween(90)) + slideOutHorizontally(tween(160)) {
                        if (forward) -it / 10 else it / 10
                    }).using(SizeTransform(clip = true) { _, _ -> tween(180) })
                } else {
                val forward = targetState.ordinal > initialState.ordinal
                (fadeIn(tween(180)) + slideInHorizontally { width ->
                    if (forward) width / 7 else -width / 7
                }).togetherWith(
                    fadeOut(tween(120)) + slideOutHorizontally { width ->
                        if (forward) -width / 9 else width / 9
                    },
                )
                }
            },
            label = "player-settings-page",
        ) { animatedPage ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isFullscreen) 8.dp else 28.dp),
            ) {
            if (!isFullscreen || animatedPage != PlayerSettingsPage.Main) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (animatedPage != PlayerSettingsPage.Main) Modifier
                        .clickable(onClickLabel = stringResource(R.string.back_to_player_settings)) { onPageChange(PlayerSettingsPage.Main) }
                        .testTag("player-settings-back") else Modifier)
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (animatedPage != PlayerSettingsPage.Main) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.ChevronLeft,
                            contentDescription = null,
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Text(
                    text = when (animatedPage) {
                        PlayerSettingsPage.Main -> stringResource(R.string.player_settings)
                        PlayerSettingsPage.Quality -> stringResource(R.string.quality)
                        PlayerSettingsPage.Speed -> stringResource(R.string.playback_speed)
                        PlayerSettingsPage.ChannelSpeed -> stringResource(R.string.channel_playback_speed)
                        PlayerSettingsPage.SponsorBlock -> stringResource(R.string.video_sponsorblock_settings)
                        PlayerSettingsPage.AudioLanguage -> stringResource(R.string.audio_language)
                        PlayerSettingsPage.Subtitles -> stringResource(R.string.subtitles)
                    },
                    style = if (isFullscreen) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (isFullscreen) androidx.compose.material3.HorizontalDivider()
            }
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
                .testTag("player-settings-options-${animatedPage.name.lowercase()}")) {
            when (animatedPage) {
                PlayerSettingsPage.Main -> {
                    if (!musicSettings) PlayerSettingRow(
                        icon = Icons.Outlined.Tune,
                        title = stringResource(R.string.quality),
                        value = qualityDescription,
                        testTag = "player-settings-quality",
                        onClick = { onPageChange(PlayerSettingsPage.Quality) },
                    )
                    PlayerSettingRow(
                        icon = Icons.Outlined.Speed,
                        title = stringResource(R.string.playback_speed),
                        value = formatSpeed(playback.playbackSpeed),
                        testTag = "player-settings-speed",
                        onClick = { onPageChange(PlayerSettingsPage.Speed) },
                    )
                    if (perChannelPlaybackSpeedEnabled) {
                        PlayerSettingRow(
                            icon = Icons.Outlined.Speed,
                            title = stringResource(R.string.channel_playback_speed),
                            value = channelPlaybackSpeed?.let(::formatSpeed)
                                ?: stringResource(R.string.default_speed_label),
                            testTag = "player-settings-channel-speed",
                            onClick = { onPageChange(PlayerSettingsPage.ChannelSpeed) },
                        )
                    }
                    if (!musicSettings && video.sourceId.equals("youtube", ignoreCase = true)) {
                        PlayerSettingRow(
                            icon = Icons.Outlined.FastForward,
                            title = stringResource(R.string.sponsorblock),
                            value = if ((sponsorBlockVideoOverride ?: sponsorBlockInheritedRule).enabled) {
                                stringResource(R.string.on)
                            } else stringResource(R.string.off),
                            testTag = "player-settings-sponsorblock",
                            onClick = { onPageChange(PlayerSettingsPage.SponsorBlock) },
                        )
                    }
                    if (!musicSettings) PlayerSettingRow(
                        icon = Icons.Outlined.Language,
                        title = stringResource(R.string.audio_language),
                        value = audioLanguageDescription,
                        enabled = video.audioLanguages.isNotEmpty() ||
                            playback.availableAudioLanguages.isNotEmpty(),
                        testTag = "player-settings-audio-language",
                        onClick = { onPageChange(PlayerSettingsPage.AudioLanguage) },
                    )
                    if (!musicSettings) PlayerSettingRow(
                        icon = Icons.Outlined.ClosedCaption,
                        title = stringResource(R.string.subtitles),
                        value = subtitleDescription,
                        enabled = video.subtitleTracks.isNotEmpty(),
                        testTag = "player-settings-subtitles",
                        onClick = { onPageChange(PlayerSettingsPage.Subtitles) },
                    )
                    if (!isFullscreen && !musicSettings) PlayerSettingRow(
                        icon = Icons.Outlined.Lock,
                        title = stringResource(R.string.lock_controls),
                        testTag = "player-settings-lock",
                        showChevron = false,
                        onClick = onLockControls,
                    )
                }

                PlayerSettingsPage.Quality -> {
                    val qualityOptions = buildList {
                        add(
                            PlayerSheetOption(
                                title = stringResource(R.string.auto),
                                detail = playback.currentVideoHeight?.let {
                                    stringResource(R.string.currently_quality, it)
                                },
                                selected = playback.selectedVideoQuality == null,
                                onClick = { onQualityChange(null) },
                            ),
                        )
                        playback.availableVideoQualities.forEach { height ->
                            add(
                                PlayerSheetOption(
                                    title = "${height}p",
                                    selected = playback.selectedVideoQuality == height,
                                    onClick = { onQualityChange(height) },
                                ),
                            )
                        }
                    }
                    PlayerSheetOptions(
                        options = qualityOptions,
                        horizontal = false,
                    )
                }

                PlayerSettingsPage.Speed -> {
                    val inheritedSpeed = channelPlaybackSpeed
                        .takeIf { perChannelPlaybackSpeedEnabled }
                        ?: defaultPlaybackSpeed
                    val speedOptions = buildList {
                        add(
                            PlayerSheetOption(
                                title = stringResource(
                                    if (perChannelPlaybackSpeedEnabled) {
                                        R.string.use_channel_speed
                                    } else {
                                        R.string.use_default_speed
                                    },
                                ),
                                detail = formatSpeed(inheritedSpeed),
                                selected = videoPlaybackSpeedOverride == null,
                                onClick = onUseChannelSpeed,
                            ),
                        )
                        playerSpeedChoices.forEach { speed ->
                            add(
                                PlayerSheetOption(
                                    title = if (speed == 1f) {
                                        stringResource(R.string.normal)
                                    } else {
                                        formatSpeed(speed)
                                    },
                                    detail = if (speed == 1f) formatSpeed(speed) else null,
                                    selected = videoPlaybackSpeedOverride == speed,
                                    onClick = { onSpeedChange(speed) },
                                ),
                            )
                        }
                    }
                    PlayerSheetOptions(
                        options = speedOptions,
                        horizontal = false,
                    )
                }

                PlayerSettingsPage.ChannelSpeed -> {
                    val channelOptions = buildList {
                        add(
                            PlayerSheetOption(
                                title = stringResource(R.string.default_speed_label),
                                detail = formatSpeed(defaultPlaybackSpeed),
                                selected = channelPlaybackSpeed == null,
                                onClick = { onChannelSpeedChange(null) },
                            ),
                        )
                        playerSpeedChoices.forEach { speed ->
                            add(
                                PlayerSheetOption(
                                    title = if (speed == 1f) {
                                        stringResource(R.string.normal)
                                    } else {
                                        formatSpeed(speed)
                                    },
                                    detail = if (speed == 1f) formatSpeed(speed) else null,
                                    selected = channelPlaybackSpeed == speed,
                                    onClick = { onChannelSpeedChange(speed) },
                                ),
                            )
                        }
                    }
                    PlayerSheetOptions(
                        options = channelOptions,
                        horizontal = false,
                    )
                }

                PlayerSettingsPage.SponsorBlock -> {
                    SponsorBlockRuleEditor(
                        rule = sponsorBlockVideoOverride ?: sponsorBlockInheritedRule,
                        inherited = sponsorBlockVideoOverride == null,
                        inheritedRule = sponsorBlockInheritedRule,
                        onCustomize = {
                            onSponsorBlockVideoOverrideChange(sponsorBlockInheritedRule)
                        },
                        onUseInherited = { onSponsorBlockVideoOverrideChange(null) },
                        onRuleChange = onSponsorBlockVideoOverrideChange,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                PlayerSettingsPage.AudioLanguage -> {
                    val availableLanguages = buildList {
                        video.audioLanguages.forEach { audioLanguage ->
                            add(
                                Triple(
                                    audioLanguage.language,
                                    audioLanguage.name.ifBlank {
                                        audioLanguageDisplayName(audioLanguage.language)
                                    },
                                    audioLanguage.isOriginal,
                                ),
                            )
                        }
                        playback.availableAudioLanguages.forEach { language ->
                            if (none { it.first.equals(language, ignoreCase = true) }) {
                                add(Triple(language, audioLanguageDisplayName(language), false))
                            }
                        }
                    }
                    val automaticDetail = when {
                        preferOriginalAudio -> stringResource(R.string.prefer_original_audio)
                        else -> audioLanguageDisplayName(preferredAudioLanguage)
                    }
                    PlayerSelectionRow(
                        title = stringResource(R.string.automatic),
                        detail = automaticDetail,
                        selected = playback.audioLanguageAutomatic,
                        onClick = { onAudioLanguageChange(null) },
                    )
                    availableLanguages.forEach { (language, name, isOriginal) ->
                        PlayerSelectionRow(
                            title = name,
                            detail = stringResource(R.string.original_audio).takeIf { isOriginal },
                            selected = !playback.audioLanguageAutomatic &&
                                playback.selectedAudioLanguage.equals(language, ignoreCase = true),
                            onClick = { onAudioLanguageChange(language) },
                        )
                    }
                }

                PlayerSettingsPage.Subtitles -> {
                    PlayerSelectionRow(
                        title = stringResource(R.string.off),
                        selected = !playback.captionsEnabled,
                        onClick = { onSubtitleLanguageChange(null) },
                    )
                    video.subtitleTracks.forEachIndexed { index, subtitle ->
                        val selected = playback.captionsEnabled && when {
                            playback.selectedSubtitleTrackIndex != null ->
                                playback.selectedSubtitleTrackIndex == index
                            playback.selectedSubtitleLanguage != null ->
                                playback.selectedSubtitleLanguage == subtitle.language
                            else -> index == 0
                        }
                        PlayerSelectionRow(
                            title = subtitle.name.ifBlank {
                                subtitle.language?.uppercase()
                                    ?: stringResource(R.string.captions_number, index + 1)
                            },
                            detail = subtitle.language?.uppercase(),
                            selected = selected,
                            onClick = {
                                onSubtitleLanguageChange(subtitle.uri)
                            },
                        )
                    }
                }
            }
            }
            }
        }
        }
    }
    if (isFullscreen) {
        FullscreenPlayerSettingsMenu(
            visible = visible, anchorBounds = anchorBounds,
            preferredHeight = if (musicSettings && page == PlayerSettingsPage.Main) {
                if (perChannelPlaybackSpeedEnabled) 144.dp else 80.dp
            } else 480.dp,
            onDismiss = onDismiss,
            onBack = { if (page == PlayerSettingsPage.Main) onDismiss() else onPageChange(PlayerSettingsPage.Main) },
            content = content,
        )
    } else if (visible) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            contentWindowInsets = { grayjoySheetInsets() },
        ) {
            PlayerSettingsSheetSystemBars(isFullscreen = false, isPortraitFullscreen = isPortraitFullscreen)
            content()
        }
    }
}

@Composable
private fun PlayerSettingsSheetSystemBars(
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
) {
    val view = LocalView.current
    DisposableEffect(view, isFullscreen, isPortraitFullscreen) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        if (!isFullscreen || dialogWindow == null) {
            onDispose {}
        } else {
            val hideBars = Runnable {
                WindowCompat.getInsetsController(
                    dialogWindow,
                    dialogWindow.decorView,
                ).apply {
                    systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (!isPortraitFullscreen) {
                        hide(WindowInsetsCompat.Type.statusBars())
                    }
                    hide(WindowInsetsCompat.Type.navigationBars())
                }
            }
            hideBars.run()
            // ModalBottomSheet finishes configuring its dialog window after content enters
            // composition. Reapply on the next loop so that setup cannot reveal Android's bars
            // over the fullscreen player.
            view.post(hideBars)
            onDispose {
                view.removeCallbacks(hideBars)
            }
        }
    }
}

private val playerSpeedChoices =
    listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

private data class PlayerSheetOption(
    val title: String,
    val detail: String? = null,
    val selected: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun PlayerSheetOptions(
    options: List<PlayerSheetOption>,
    horizontal: Boolean,
) {
    if (horizontal) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                AdaptiveFilterChip(
                    selected = option.selected,
                    onClick = option.onClick,
                    label = {
                        Column {
                            Text(option.title)
                            option.detail?.let { detail ->
                                Text(
                                    detail,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    },
                )
            }
        }
    } else {
        options.forEach { option ->
            PlayerSelectionRow(
                title = option.title,
                detail = option.detail,
                selected = option.selected,
                onClick = option.onClick,
            )
        }
    }
}

@Composable
private fun PlayerSettingRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    enabled: Boolean = true,
    testTag: String,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val compact = LocalCompactPlayerSettings.current
    val contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .heightIn(min = if (compact) 56.dp else 48.dp)
            .padding(horizontal = if (compact) 16.dp else 24.dp, vertical = if (compact) 12.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 20.dp),
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(if (compact) 24.dp else 30.dp))
        Text(title, Modifier.weight(1f), color = contentColor,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        value?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                modifier = Modifier.widthIn(max = if (compact) 120.dp else 180.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = contentColor)
        }
    }
}

@Composable
private fun PlayerSelectionRow(
    title: String,
    detail: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val compact = LocalCompactPlayerSettings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = if (compact) 56.dp else 48.dp)
            .padding(horizontal = if (compact) 18.dp else 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (compact) Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (selected) Icon(Icons.Outlined.Check, contentDescription = stringResource(R.string.selected), tint = MaterialTheme.colorScheme.primary)
        } else RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(title, style = if (compact) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium)
            detail?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (selected && !compact) {
            Icon(Icons.Outlined.Check, contentDescription = stringResource(R.string.selected))
        }
    }
}

private fun LazyListScope.videoDetails(
    playbackPosition: () -> Long,
    video: VideoUiModel,
    download: DownloadUiModel?,
    nowPlaying: NowPlayingUiState,
    queueVideos: List<VideoUiModel>,
    selectedSection: DetailSection,
    sectionReveal: androidx.compose.runtime.State<Float>,
    includePrimaryInfo: Boolean = true,
    includeActions: Boolean = includePrimaryInfo,
    includeCreatorInfo: Boolean = true,
    horizontalPadding: androidx.compose.ui.unit.Dp = 0.dp,
    onSectionChange: (DetailSection) -> Unit,
    onToggleWatchLater: () -> Unit,
    onToggleDownload: () -> Unit,
    onDownloadVideo: (Int?) -> Unit,
    onToggleAudioDownload: () -> Unit,
    onDownloadAudio: (Int?) -> Unit,
    onAddToPlaylist: () -> Unit,
    preferredVideoQuality: Int,
    preferredAudioBitrate: Int,
    availableVideoQualities: List<Int>,
    onToggleFollowing: () -> Unit,
    onCreatorClick: () -> Unit,
    onVideoClick: (VideoUiModel) -> Unit,
    onVideoLongClick: (VideoUiModel) -> Unit,
    onQueueVideoLongClick: (VideoUiModel) -> Unit,
    onCommentClick: (String) -> Unit,
    showFullQueue: Boolean,
    onShowFullQueueChange: (Boolean) -> Unit,
) {
    fun sectionItem(key: Any? = null, contentType: Any? = null, content: @Composable () -> Unit) {
        item(key = key, contentType = contentType) {
            Box(Modifier.graphicsLayer {
                alpha = sectionReveal.value
                translationX = (if (selectedSection == DetailSection.Comments) 1f else -1f) *
                    20.dp.toPx() * (1f - sectionReveal.value)
            }.testTag("detail-section-transition")) { content() }
        }
    }
    if (includePrimaryInfo) {
        item(key = "detail-primary") {
            VideoPrimaryInfo(
                video = video,
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
        }
    }
    if (includeActions) {
        item(key = "detail-actions") {
            VideoActions(
                video = video,
                playbackPosition = playbackPosition,
                download = download,
                horizontalPadding = horizontalPadding,
                onToggleWatchLater = onToggleWatchLater,
                onToggleDownload = onToggleDownload,
                onDownloadVideo = onDownloadVideo,
                onToggleAudioDownload = onToggleAudioDownload,
                onDownloadAudio = onDownloadAudio,
                onAddToPlaylist = onAddToPlaylist,
                preferredVideoQuality = preferredVideoQuality,
                preferredAudioBitrate = preferredAudioBitrate,
                availableVideoQualities = availableVideoQualities,
            )
        }
    }
    if (includeCreatorInfo) {
        item(key = "detail-creator") {
            CreatorCard(
                video = video,
                isFollowing = nowPlaying.isFollowing,
                onToggleFollowing = onToggleFollowing,
                onClick = onCreatorClick,
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
        }
    }
    if (video.description.isNotBlank()) {
        item(key = "detail-description") {
            VideoDescriptionCard(
                description = video.description,
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
        }
    } else if (nowPlaying.isLoadingExtras || nowPlaying.isLoadingPlayback) {
        item(key = "detail-description-loading") {
            Column(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding).testTag("video-info-loading"),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShimmerBlock(Modifier.fillMaxWidth(.65f).height(16.dp))
                ShimmerBlock(Modifier.fillMaxWidth().height(48.dp))
            }
        }
    }
    item(key = "detail-sections") {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AdaptiveFilterChip(
                selected = selectedSection == DetailSection.UpNext,
                onClick = { onSectionChange(DetailSection.UpNext) },
                modifier = Modifier.testTag("now-playing-section-up-next"),
                label = { Text(stringResource(R.string.up_next)) },
            )
            AdaptiveFilterChip(
                selected = selectedSection == DetailSection.Comments,
                onClick = { onSectionChange(DetailSection.Comments) },
                modifier = Modifier.testTag("now-playing-section-comments"),
                label = {
                    val exactCount = exactCommentCount(
                        loadedCount = nowPlaying.comments.size,
                        hasMore = nowPlaying.hasMoreComments,
                    )
                    Text(
                        if (exactCount == null) stringResource(R.string.comments)
                        else stringResource(R.string.comments_with_count, exactCount),
                    )
                },
            )
        }
    }
    nowPlaying.errorMessage?.let { message ->
        item {
            Text(
                text = message,
                modifier = Modifier.padding(horizontal = horizontalPadding),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    when (selectedSection) {
        DetailSection.UpNext -> {
            val currentId = video.id
            val currentQueueIndex = queueVideos.indexOfFirst { it.id == currentId }
            val queue = if (currentQueueIndex >= 0) {
                queueVideos.drop(currentQueueIndex + 1)
            } else {
                queueVideos.filter { it.id != currentId }
            }
            val recommendations = nowPlaying.recommendations.filter { recommendation ->
                recommendation.id != currentId && queue.none { it.id == recommendation.id }
            }
            if (queueVideos.isNotEmpty()) {
                sectionItem {
                    QueueSectionHeader(Modifier.padding(horizontal = horizontalPadding))
                }
                val visibleQueue = if (showFullQueue) queue else queue.take(3)
                visibleQueue.forEachIndexed { index, queuedVideo ->
                    sectionItem(key = lazyVideoItemKey("queue", index, queuedVideo.id), contentType = "video") {
                        val queueActions = LocalTemporaryQueue.current
                        Box(Modifier.padding(horizontal = horizontalPadding)) {
                            CompactVideoCard(
                                video = queuedVideo,
                                index = index,
                                onClick = { queueActions.onPlay?.invoke(queuedVideo.id) ?: onVideoClick(queuedVideo) },
                                onLongClick = { onQueueVideoLongClick(queuedVideo) },
                            )
                        }
                    }
                }
                if (queue.size > 3) sectionItem {
                    TextButton(
                        onClick = { onShowFullQueueChange(!showFullQueue) },
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    ) {
                        Text(
                            if (showFullQueue) stringResource(R.string.show_less)
                            else stringResource(R.string.show_all_queue, queue.size),
                        )
                    }
                }
            }
            if (nowPlaying.isLoadingExtras) {
                sectionItem {
                    Box(
                        Modifier
                            .padding(horizontal = horizontalPadding)
                            .testTag("now-playing-extras-loading"),
                    ) {
                        VideoListSkeleton(count = 3, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            if (recommendations.isNotEmpty()) {
                sectionItem {
                    Text(
                        stringResource(R.string.recommended),
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                recommendations.forEachIndexed { index, recommendation ->
                    sectionItem(
                        key = lazyVideoItemKey("recommended", index, recommendation.id),
                        contentType = "video",
                    ) {
                        Box(Modifier.padding(horizontal = horizontalPadding)) {
                            CompactVideoCard(
                                video = recommendation,
                                index = index,
                                onClick = { onVideoClick(recommendation) },
                                onLongClick = { onVideoLongClick(recommendation) },
                            )
                        }
                    }
                }
            } else if (!nowPlaying.isLoadingExtras && queue.isEmpty()) {
                sectionItem {
                    SectionMessage(
                        title = stringResource(R.string.nothing_queued),
                        body = stringResource(R.string.nothing_queued_body),
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
            }
        }
        DetailSection.Comments -> {
            if (nowPlaying.isLoadingExtras) {
                sectionItem {
                    CommentListSkeleton(
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
            } else if (nowPlaying.comments.isNotEmpty()) {
                nowPlaying.comments.forEachIndexed { index, comment ->
                    sectionItem(
                        key = "comment-$index-${comment.id.ifBlank { comment.author }}",
                        contentType = "comment",
                    ) {
                        CommentCard(
                            comment = comment,
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                            onClick = { onCommentClick(comment.id) },
                        )
                    }
                }
            } else if (!nowPlaying.isLoadingExtras) {
                sectionItem {
                    SectionMessage(
                        title = stringResource(
                            if (nowPlaying.commentsAvailable) R.string.no_comments_yet
                            else R.string.comments_unavailable,
                        ),
                        body = if (nowPlaying.commentsAvailable) {
                            stringResource(R.string.no_comments_body)
                        } else {
                            stringResource(R.string.comments_unsupported_body)
                        },
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoPrimaryInfo(
    video: VideoUiModel,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        com.futo.platformplayer.compose.recognition.RecognitionSharedPart(video.id, "title") {
            Text(video.title, style = MaterialTheme.typography.titleLarge,
                maxLines = if (compact) 3 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
        }
        if (video.metadata.isNotBlank()) {
            Text(
                video.metadata,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (compact) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun exactCommentCount(loadedCount: Int, hasMore: Boolean): Int? =
    loadedCount.takeIf { it > 0 && !hasMore }

internal fun lazyVideoItemKey(prefix: String, index: Int, videoId: String): String =
    "$prefix-$index-$videoId"

@Composable
private fun VideoActions(
    video: VideoUiModel,
    playbackPosition: () -> Long,
    download: DownloadUiModel?,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onToggleWatchLater: () -> Unit,
    onToggleDownload: () -> Unit,
    onDownloadVideo: (Int?) -> Unit,
    onToggleAudioDownload: () -> Unit,
    onDownloadAudio: (Int?) -> Unit,
    onAddToPlaylist: () -> Unit,
    preferredVideoQuality: Int,
    preferredAudioBitrate: Int,
    availableVideoQualities: List<Int>,
) {
    val context = LocalContext.current
    var showDownloadOptions by rememberSaveable(video.id) { mutableStateOf(false) }
    var showShareOptions by remember(video.id) { mutableStateOf(false) }
    if (showShareOptions) {
        ShareTimestampDialog(video, playbackPosition(),
            onDismiss = { showShareOptions = false })
    }
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState()).helpAnchor("player-actions")
            .recognitionControlsReveal()
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val likeAction = LocalVideoLike.current
        if (video.sourceId.equals("youtube", true) || video.likeCount != null) {
            NowPlayingActionButton(
                icon = Icons.Outlined.ThumbUp,
                label = video.likeCount?.let(::formatCount) ?: stringResource(R.string.like),
                onClick = { if (video.sourceId.equals("youtube", true)) likeAction(video.id) },
                modifier = Modifier.testTag("toggle-liked"),
                progress = if (video.isLiked) 1f else 0f,
            )
        }
        NowPlayingActionButton(
            icon = watchLaterIcon(video.isWatchLater),
            label = sourceStringResource(if (video.isWatchLater) R.string.saved else R.string.watch_later),
            onClick = onToggleWatchLater,
            modifier = Modifier.testTag("toggle-watch-later"),
            iconContentDescription = if (video.isWatchLater) {
                sourceStringResource(R.string.remove_watch_later)
            } else {
                sourceStringResource(R.string.add_watch_later)
            },
            progress = if (video.isWatchLater) 1f else 0f,
        )
        if (video.supportsOfflineDownload()) {
            DownloadProgressChip(
                download = download,
                onClick = { showDownloadOptions = true },
            )
        }
        NowPlayingActionButton(
            icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
            label = stringResource(R.string.add_to_playlist),
            onClick = onAddToPlaylist,
            modifier = Modifier.testTag("now-playing-add-to-playlist"),
            iconContentDescription = stringResource(R.string.add_to_playlist),
        )
        NowPlayingActionButton(
            icon = Icons.Outlined.Share,
            label = stringResource(R.string.share),
            onClick = { if (video.sourceId.equals("youtube", true)) showShareOptions = true else shareVideo(context, video) },
            modifier = Modifier.testTag("share-video"),
            iconContentDescription = stringResource(R.string.share_video),
        )
    }
    if (showDownloadOptions && video.supportsOfflineDownload()) {
        DownloadOptionsSheet(
            download = download,
            preferredVideoQuality = preferredVideoQuality,
            preferredAudioBitrate = preferredAudioBitrate,
            availableVideoQualities = (
                availableVideoQualities + video.qualityVariants.map { it.height }
                ).filter { it > 0 }.distinct().sortedDescending(),
            availableAudioBitrates = video.audioQualityVariants
                .map { it.bitrate }
                .filter { it > 0 }
                .distinct()
                .sortedDescending()
                .ifEmpty { DefaultAudioBitrates },
            onDismiss = { showDownloadOptions = false },
            onToggleVideoDownload = onToggleDownload,
            onDownloadVideo = onDownloadVideo,
            onToggleAudioDownload = onToggleAudioDownload,
            onDownloadAudio = onDownloadAudio,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadOptionsSheet(
    download: DownloadUiModel?,
    preferredVideoQuality: Int,
    preferredAudioBitrate: Int,
    availableVideoQualities: List<Int>,
    availableAudioBitrates: List<Int>,
    onDismiss: () -> Unit,
    onToggleVideoDownload: () -> Unit,
    onDownloadVideo: (Int?) -> Unit,
    onToggleAudioDownload: () -> Unit,
    onDownloadAudio: (Int?) -> Unit,
) {
    var mediaTypeName by rememberSaveable { mutableStateOf(DownloadMediaType.Video.name) }
    var useAdvancedQuality by rememberSaveable { mutableStateOf(false) }
    var selectedHeight by rememberSaveable(availableVideoQualities) {
        mutableStateOf(
            preferredVideoQuality.takeIf { it in availableVideoQualities }
                ?: availableVideoQualities.firstOrNull(),
        )
    }
    var selectedAudioBitrate by rememberSaveable(availableAudioBitrates) {
        mutableStateOf(
            preferredAudioBitrate.takeIf { it in availableAudioBitrates }
                ?: if (preferredAudioBitrate == 1) availableAudioBitrates.lastOrNull()
                else availableAudioBitrates.firstOrNull(),
        )
    }
    val mediaType = com.futo.platformplayer.compose.ui.restoredEnumValue(mediaTypeName, DownloadMediaType.Video)
    val isComplete = download?.isComplete(mediaType) == true
    val isActive = download?.isActive(mediaType) == true
    val isFailed = mediaType in download?.failedMediaTypes.orEmpty()
    val actionLabel = stringResource(
        when {
            isComplete -> R.string.remove_download
            isActive -> R.string.cancel_download
            isFailed -> R.string.retry_download
            mediaType == DownloadMediaType.Audio -> R.string.download_all_audio
            else -> R.string.download_all_video
        },
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        contentWindowInsets = { grayjoySheetInsets() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HelpGuideWindow("download-format-audio")
            Text(stringResource(R.string.download_options), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.choose_download_format),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdaptiveFilterChip(
                    selected = mediaType == DownloadMediaType.Video,
                    onClick = { mediaTypeName = DownloadMediaType.Video.name },
                    label = { Text(stringResource(R.string.video)) },
                    leadingIcon = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null) },
                    modifier = Modifier.testTag("download-format-video"),
                )
                AdaptiveFilterChip(
                    selected = mediaType == DownloadMediaType.Audio,
                    onClick = { mediaTypeName = DownloadMediaType.Audio.name },
                    label = { Text(stringResource(R.string.audio_only)) },
                    leadingIcon = { Icon(Icons.Outlined.MusicNote, contentDescription = null) },
                    modifier = Modifier.testTag("download-format-audio").helpAnchor("download-format-audio"),
                )
            }

            if (mediaType == DownloadMediaType.Video) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DownloadQualityModeRow(
                        title = stringResource(R.string.app_quality_setting),
                        detail = stringResource(
                            R.string.app_quality_setting_value,
                            if (preferredVideoQuality > 0) "${preferredVideoQuality}p"
                            else stringResource(R.string.automatic),
                        ),
                        selected = !useAdvancedQuality,
                        onClick = { useAdvancedQuality = false },
                    )
                    DownloadQualityModeRow(
                        title = stringResource(R.string.advanced_quality),
                        detail = stringResource(R.string.choose_video_quality),
                        selected = useAdvancedQuality,
                        enabled = availableVideoQualities.isNotEmpty(),
                        onClick = { useAdvancedQuality = true },
                    )
                }
                if (useAdvancedQuality) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableVideoQualities.forEach { height ->
                            AdaptiveFilterChip(
                                selected = selectedHeight == height,
                                onClick = { selectedHeight = height },
                                label = { Text("${height}p") },
                                modifier = Modifier.testTag("download-quality-$height"),
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DownloadQualityModeRow(
                        title = stringResource(R.string.app_quality_setting),
                        detail = stringResource(
                            R.string.app_audio_quality_setting_value,
                            stringResource(
                                if (preferredAudioBitrate == 1) R.string.low_data
                                else R.string.high_quality,
                            ),
                        ),
                        selected = !useAdvancedQuality,
                        onClick = { useAdvancedQuality = false },
                    )
                    DownloadQualityModeRow(
                        title = stringResource(R.string.advanced_quality),
                        detail = stringResource(R.string.choose_audio_quality),
                        selected = useAdvancedQuality,
                        enabled = availableAudioBitrates.isNotEmpty(),
                        onClick = { useAdvancedQuality = true },
                    )
                }
                if (useAdvancedQuality) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableAudioBitrates.forEach { bitrate ->
                            AdaptiveFilterChip(
                                selected = selectedAudioBitrate == bitrate,
                                onClick = { selectedAudioBitrate = bitrate },
                                label = { Text(formatAudioBitrate(bitrate)) },
                                modifier = Modifier.testTag("download-audio-quality-$bitrate"),
                            )
                        }
                    }
                }
            }

            download?.takeIf { it.hasAttempt(mediaType) }?.let {
                Text(
                    downloadStatusText(it, mediaType),
                    color = if (isFailed) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            AdaptiveButton(
                onClick = {
                    when {
                        mediaType == DownloadMediaType.Audio && (isComplete || isActive) ->
                            onToggleAudioDownload()
                        mediaType == DownloadMediaType.Audio ->
                            onDownloadAudio(selectedAudioBitrate.takeIf { useAdvancedQuality })
                        isComplete || isActive -> onToggleVideoDownload()
                        else -> onDownloadVideo(selectedHeight.takeIf { useAdvancedQuality })
                    }
                    onDismiss()
                },
                enabled = !useAdvancedQuality || when (mediaType) {
                    DownloadMediaType.Video -> selectedHeight != null
                    DownloadMediaType.Audio -> selectedAudioBitrate != null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm-download-option"),
            ) {
                Icon(
                    if (isComplete || isActive) Icons.Outlined.Close else Icons.Outlined.Download,
                    contentDescription = null,
                )
                Spacer(Modifier.size(8.dp))
                Text(actionLabel)
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

private val DefaultAudioBitrates = listOf(320_000, 256_000, 192_000, 160_000, 128_000, 96_000, 64_000)

private fun formatAudioBitrate(bitrate: Int): String = when {
    bitrate >= 1_000_000 -> "${bitrate / 1_000_000f} Mbps"
    bitrate >= 1_000 -> "${bitrate / 1_000} kbps"
    else -> "$bitrate bps"
}

@Composable
private fun DownloadQualityModeRow(
    title: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick, enabled = enabled)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                detail,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (enabled) 1f else 0.38f,
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DownloadProgressChip(
    download: DownloadUiModel?,
    onClick: () -> Unit,
) {
    val state = nowPlayingDownloadChipState(download)
    val targetProgress = state.progress
    val progress by animateFloatAsState(targetValue = targetProgress, label = "download-progress")
    NowPlayingActionButton(
        icon = when {
            state.isActive -> Icons.Outlined.Close
            state.isComplete -> Icons.Outlined.DownloadDone
            else -> Icons.Outlined.Download
        },
        label = stringResource(
            when {
                state.isActive -> R.string.cancel_download
                state.videoComplete -> R.string.remove_download
                state.audioComplete -> R.string.available_offline
                state.isFailed -> R.string.retry_download
                else -> R.string.download
            },
        ),
        onClick = onClick,
        progress = progress,
        modifier = Modifier.testTag("toggle-download").helpAnchor("toggle-download"),
    )
}

@Composable
private fun NowPlayingActionButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    iconContentDescription: String? = null,
    progress: Float = 0f,
) {
    val shape = MaterialTheme.shapes.extraLarge
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        if (progress > 0f) {
            val progressColor = MaterialTheme.colorScheme.primaryContainer
            Canvas(Modifier.matchParentSize()) {
                drawRect(
                    color = progressColor,
                    size = size.copy(width = size.width * progress.coerceIn(0f, 1f)),
                )
            }
        }
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = iconContentDescription,
                modifier = Modifier.size(18.dp),
            )
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

internal data class NowPlayingDownloadChipState(
    val progress: Float,
    val isActive: Boolean,
    val isComplete: Boolean,
    val isFailed: Boolean,
    val videoComplete: Boolean,
    val audioComplete: Boolean,
)

internal fun nowPlayingDownloadChipState(
    download: DownloadUiModel?,
): NowPlayingDownloadChipState {
    val videoComplete = download?.isComplete(DownloadMediaType.Video) == true
    val audioComplete = download?.isComplete(DownloadMediaType.Audio) == true
    val isActive = download?.let {
        it.isActive(DownloadMediaType.Video) || it.isActive(DownloadMediaType.Audio)
    } == true
    val isFailed = download?.failedMediaTypes?.isNotEmpty() == true
    val progress = when {
        // An audio transfer started after a completed video (or vice versa) must show the active
        // transfer's progress instead of remaining fully filled by the older completed media.
        isActive -> download?.progress ?: 0f
        videoComplete || audioComplete -> 1f
        else -> 0f
    }.coerceIn(0f, 1f)
    return NowPlayingDownloadChipState(
        progress = progress,
        isActive = isActive,
        isComplete = videoComplete || audioComplete,
        isFailed = isFailed,
        videoComplete = videoComplete,
        audioComplete = audioComplete,
    )
}

@Composable
private fun CreatorCard(
    video: VideoUiModel,
    isFollowing: Boolean,
    onToggleFollowing: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    var followShimmerSequence by remember(video.id) { mutableIntStateOf(0) }
    val lean = com.futo.platformplayer.compose.rememberDevicePerformanceProfile().isLowEnd && compactUi()
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .recognitionControlsReveal()
            .testTag("now-playing-creator"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.padding(if (lean) 12.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val artwork = com.futo.platformplayer.compose.ui.LocalChannelArtworkIndex.current.find(video) ?: video.authorThumbnailUrl
            val hydrate = com.futo.platformplayer.compose.ui.LocalChannelArtworkRequest.current
            LaunchedEffect(video.id, video.authorUrl, video.channelId, artwork) {
                if (artwork.isBlank()) hydrate(video.id, null)
            }
            ChannelAvatarImage(
                name = video.creator,
                thumbnailUrl = artwork,
                onLoadFailure = { hydrate(video.id, artwork) },
                modifier = Modifier.size(if (lean) 36.dp else 48.dp),
            )
            Column(Modifier.weight(1f)) {
                CreatorNameShimmer(
                    name = video.creator,
                    sequence = followShimmerSequence,
                )
                video.authorSubscriberCount?.let { subscribers ->
                    Text(
                        pluralStringResource(
                            R.plurals.followers_count,
                            subscribers.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                            formatCount(subscribers),
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            AdaptiveButton(
                onClick = {
                    val subscribing = !isFollowing
                    onToggleFollowing()
                    if (subscribing) followShimmerSequence += 1
                },
                modifier = Modifier.testTag("creator-follow"),
            ) {
                Text(stringResource(if (isFollowing) R.string.following else R.string.follow))
            }
        }
    }
}

@Composable
private fun CreatorNameShimmer(name: String, sequence: Int) {
    val progress = remember(name) { Animatable(-1f) }
    var widthPx by remember(name) { mutableIntStateOf(0) }
    LaunchedEffect(sequence) {
        if (sequence <= 0) return@LaunchedEffect
        progress.snapTo(-1f)
        progress.animateTo(
            targetValue = 2f,
            animationSpec = tween(durationMillis = 720, easing = LinearEasing),
        )
    }
    val base = MaterialTheme.colorScheme.onSurface
    val highlight = MaterialTheme.colorScheme.inverseOnSurface
    val width = widthPx.coerceAtLeast(1).toFloat()
    val center = width * progress.value
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(base, base, highlight, base, base),
        start = androidx.compose.ui.geometry.Offset(center - width * 0.55f, 0f),
        end = androidx.compose.ui.geometry.Offset(center + width * 0.55f, 0f),
    )
    Text(
        text = name,
        style = MaterialTheme.typography.titleMedium.copy(brush = shimmerBrush),
        modifier = Modifier
            .onSizeChanged { widthPx = it.width }
            .testTag("creator-follow-shimmer"),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatorInfoSheet(
    channel: ChannelUiModel,
    isFollowing: Boolean,
    onToggleFollowing: () -> Unit,
    onDismiss: () -> Unit,
    onOpenChannel: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        contentWindowInsets = { grayjoySheetInsets() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChannelAvatarImage(
                name = channel.name,
                thumbnailUrl = channel.thumbnailUrl,
                modifier = Modifier.size(88.dp),
            )
            Text(
                channel.name,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                "${channel.source} • ${sourceCreatorFallback(channel.followerCount)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (channel.description.isNotBlank()) {
                Text(
                    channel.description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = onToggleFollowing,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(if (isFollowing) R.string.following else R.string.follow))
                }
                AdaptiveButton(
                    onClick = onOpenChannel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open-creator-channel"),
                ) {
                    Text(stringResource(R.string.view_channel))
                }
            }
        }
    }
}

@Composable
private fun VideoDescriptionCard(description: String, modifier: Modifier) {
    val lean = com.futo.platformplayer.compose.rememberDevicePerformanceProfile().isLowEnd && compactUi()
    var expanded by rememberSaveable(description) { mutableStateOf(false) }
    Box(
        modifier = modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .testTag("video-description-card"),
    ) {
        Column(
            modifier = Modifier.padding(if (lean) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.about_video), style = MaterialTheme.typography.titleMedium)
            Text(
                description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else if (lean) 2 else 4,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(stringResource(if (expanded) R.string.show_less else R.string.show_more))
            }
        }
    }
}

@Composable
private fun CommentCard(
    comment: VideoCommentUiModel,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val canOpenReplies = onClick != null && comment.id.isNotBlank() &&
        (comment.replyCount ?: 0) > 0
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = canOpenReplies) { onClick?.invoke() }
            .testTag("comment-${comment.id.ifBlank { comment.author }}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(comment.author.take(1), style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                listOf(comment.author, comment.age).filter(String::isNotBlank).joinToString(" • "),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(comment.message, style = MaterialTheme.typography.bodyMedium)
            val responseText = buildList {
                comment.likeCount?.let {
                    add(
                        pluralStringResource(
                            R.plurals.likes_count,
                            it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                            formatCount(it),
                        ),
                    )
                }
                comment.replyCount?.takeIf { it > 0 }?.let {
                    add(pluralStringResource(R.plurals.replies_count, it, it))
                }
            }.joinToString(" • ")
            if (responseText.isNotBlank()) {
                Text(
                    responseText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommentRepliesSheet(
    state: CommentRepliesUiState,
    onDismiss: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()
    // The sheet consumes more top insets as it moves. A fractional fillMaxHeight measured
    // against those changing constraints feeds its size back into its own expanded anchor.
    val contentHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    RequestNextPageEffect(
        listState = listState,
        canLoadMore = state.hasMore && !state.isLoading && !state.isLoadingMore,
        onLoadMore = onLoadMore,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentWindowInsets = { grayjoySheetInsets() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(contentHeight)
                .testTag("comment-replies-sheet"),
        ) {
            Text(
                stringResource(R.string.comment_replies),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("comment-replies-list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                state.parent?.let { parent ->
                    item(key = "parent-${parent.id}") {
                        CommentCard(comment = parent)
                    }
                }
                if (state.isLoading) {
                    item { CommentListSkeleton(count = 3, modifier = Modifier.fillMaxWidth()) }
                } else {
                    itemsIndexed(
                        items = state.replies,
                        key = { index, reply ->
                            reply.id.ifBlank { "reply-$index-${reply.author}" }
                        },
                        contentType = { _, _ -> "comment" },
                    ) { _, reply ->
                        CommentCard(comment = reply)
                    }
                }
                state.errorMessage?.let { message ->
                    item {
                        Text(
                            message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                if (!state.isLoading && state.replies.isEmpty() && state.errorMessage == null) {
                    item {
                        Text(
                            stringResource(R.string.no_comment_replies),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (state.isLoadingMore) {
                    item { CommentListSkeleton(count = 2, modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

@Composable
private fun SectionMessage(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


private fun shareVideo(context: Context, video: VideoUiModel, positionMs: Long? = null) {
    val originalUrl = video.shareUrl.ifBlank { video.contentUrl.ifBlank { video.id } }
    val url = positionMs?.let { com.futo.platformplayer.compose.youtubeTimestampLink(originalUrl, it) } ?: originalUrl
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, video.title)
        putExtra(Intent.EXTRA_TEXT, "${video.title}\n$url")
    }
    context.startActivity(Intent.createChooser(intent, com.futo.platformplayer.compose.ui.musicProfileString(
        context.resources, R.string.share_video, video.sourceId.equals("spotify", true))))
}

@Composable
internal fun ShareTimestampDialog(video: VideoUiModel, positionMs: Long, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val capturedPosition = remember(video.id) { positionMs.coerceAtLeast(0L) }
    var timestamp by remember(video.id) { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_video)) },
        text = { Row(Modifier.fillMaxWidth().clickable { timestamp = !timestamp }, verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(timestamp, { timestamp = it })
            Text(stringResource(R.string.share_from_timestamp, formatPlaybackTime(capturedPosition)))
        } },
        confirmButton = { TextButton(onClick = { onDismiss(); shareVideo(context, video, capturedPosition.takeIf { timestamp }) }) {
            Text(stringResource(R.string.share))
        } }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
}

private fun formatPlaybackTime(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

internal fun seekPreviewPositionMs(durationMs: Long, progress: Float): Long =
    if (durationMs <= 0L) 0L
    else (durationMs * progress.coerceIn(0f, 1f).toDouble()).toLong()

internal fun seekPositionReached(
    observedPositionMs: Long,
    targetPositionMs: Long,
    toleranceMs: Long = 1_500L,
): Boolean = abs(observedPositionMs - targetPositionMs) <= toleranceMs

private fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}×" else "${speed}×"

private fun formatCount(value: Long): String = when {
    value >= 1_000_000_000 -> "%.1f".format(value / 1_000_000_000.0).removeSuffix("0").trimEnd('.', ',') + "B"
    value >= 1_000_000 -> "%.1f".format(value / 1_000_000.0).removeSuffix("0").trimEnd('.', ',') + "M"
    value >= 1_000 -> "%.1f".format(value / 1_000.0).removeSuffix("0").trimEnd('.', ',') + "K"
    else -> value.toString()
}
