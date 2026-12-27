package com.futo.platformplayer.compose.engine
import com.futo.platformplayer.compose.errors.BackendDiagnostics
import com.futo.platformplayer.compose.errors.friendlyBackendMessage

import com.futo.platformplayer.compose.shorts.withoutShortsPrefixCache

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import com.futo.platformplayer.compose.diagnostics.DiagnosticLog as Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.HttpMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.futo.platformplayer.compose.MainActivity
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.downloads.GrayjoyDownloadStore
import com.futo.platformplayer.compose.downloads.NetworkMonitor
import com.futo.platformplayer.compose.downloads.isRecoverableConnectivityFailure
import com.futo.platformplayer.backend.GrayjayPluginBackend
import com.futo.platformplayer.backend.GrayjayPluginAuthStore
import com.futo.platformplayer.backend.GrayjayPlaybackSource
import com.futo.platformplayer.backend.GrayjayChannelDetails
import com.futo.platformplayer.backend.GrayjayChannelPage
import com.futo.platformplayer.backend.GrayjayPlaylistDetails
import com.futo.platformplayer.backend.GrayjayChannelRequest
import com.futo.platformplayer.backend.GrayjayComment
import com.futo.platformplayer.backend.GrayjaySearchItem
import com.futo.platformplayer.backend.GrayjaySearchChannel
import com.futo.platformplayer.backend.GrayjaySearchPlaylist
import com.futo.platformplayer.backend.GrayjaySearchType
import com.futo.platformplayer.backend.GrayjayStreamType
import com.futo.platformplayer.backend.GrayjayPluginMetadata
import com.futo.platformplayer.backend.GrayjayPluginUpdateSummary
import com.futo.platformplayer.backend.GrayjayPluginSearchResult
import com.futo.platformplayer.backend.GrayjayVideoPage
import com.futo.platformplayer.backend.GrayjayUrlKind
import com.futo.platformplayer.backend.GrayjayUserImportProgress
import com.futo.platformplayer.backend.GrayjayUserImportSelection
import com.futo.platformplayer.backend.GrayjayUserImportStage
import com.futo.platformplayer.backend.PluginEndpoint
import com.futo.platformplayer.backend.NewPipeYoutubePlaybackBackend
import com.futo.platformplayer.backend.NewPipeYoutubeContentBackend
import com.futo.platformplayer.backend.YoutubeSubscriptionFetchMode
import com.futo.platformplayer.backend.NewPipeYoutubeHttpDataSource
import com.futo.platformplayer.backend.formatRelativeDate
import com.futo.platformplayer.api.media.models.playback.IPlaybackTracker
import com.futo.platformplayer.compose.ui.ChannelUiModel
import com.futo.platformplayer.compose.ui.ChannelContentTab
import com.futo.platformplayer.compose.ui.HomeFeedType
import com.futo.platformplayer.compose.ui.PlaylistUiModel
import com.futo.platformplayer.compose.ui.SourceUiModel
import com.futo.platformplayer.compose.ui.SourceFilterGroupUiModel
import com.futo.platformplayer.compose.ui.SourceFilterOptionUiModel
import com.futo.platformplayer.compose.ui.SearchContentType
import com.futo.platformplayer.compose.ui.SubtitleUiModel
import com.futo.platformplayer.compose.ui.StoryboardLevelUiModel
import com.futo.platformplayer.compose.ui.StoryboardUiModel
import com.futo.platformplayer.compose.ui.VideoCommentUiModel
import com.futo.platformplayer.compose.ui.VideoQualityUiModel
import com.futo.platformplayer.compose.ui.AudioQualityUiModel
import com.futo.platformplayer.compose.ui.AudioLanguageUiModel
import com.futo.platformplayer.compose.ui.VideoUiModel
import com.futo.platformplayer.compose.playback.PlaybackNotificationService
import com.futo.platformplayer.compose.playback.AudioSpectrumAnalyzer
import com.futo.platformplayer.views.video.datasources.JSHttpDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class SearchCorpus(
    val videos: List<VideoUiModel>,
    val channels: List<ChannelUiModel>,
    val playlists: List<PlaylistUiModel>,
)

data class EngineSearchResult(
    val videos: List<VideoUiModel>,
    val channels: List<ChannelUiModel>,
    val playlists: List<PlaylistUiModel>,
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

data class EngineVideoPage(
    val videos: List<VideoUiModel> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

data class EnginePlaybackState(
    val currentVideoId: String? = null,
    val queueVideoIds: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedPercentage: Int = 0,
    val playbackSpeed: Float = 1f,
    val captionsEnabled: Boolean = false,
    val availableVideoQualities: List<Int> = emptyList(),
    val selectedVideoQuality: Int? = null,
    val currentVideoWidth: Int? = null,
    val currentVideoHeight: Int? = null,
    val selectedSubtitleLanguage: String? = null,
    val selectedSubtitleTrackIndex: Int? = null,
    val availableAudioLanguages: List<String> = emptyList(),
    val selectedAudioLanguage: String? = null,
    val audioLanguageAutomatic: Boolean = true,
    val errorMessage: String? = null,
    val audioSpectrum: List<Float> = emptyList(),
)

data class EngineVideoExtras(
    val recommendations: List<VideoUiModel> = emptyList(),
    val comments: List<VideoCommentUiModel> = emptyList(),
    val recommendationsAvailable: Boolean = false,
    val commentsAvailable: Boolean = false,
    val recommendationContinuationId: String? = null,
    val commentsContinuationId: String? = null,
    val hasMoreRecommendations: Boolean = false,
    val hasMoreComments: Boolean = false,
)

data class EngineCommentPage(
    val comments: List<VideoCommentUiModel> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

data class EngineBackendNotice(
    val operation: String,
    val reason: String?,
    val fromBackend: String? = null,
    val toBackend: String? = null,
)

data class EngineChannelDetails(
    val channel: ChannelUiModel,
    val videos: List<VideoUiModel>,
    val continuationId: String? = null,
    val hasMore: Boolean = false,
    val supportsShorts: Boolean = false,
    val supportsPlaylists: Boolean = false,
    val supportsReleases: Boolean = false,
    val liveContentType: String? = null,
    val supportsPopularSort: Boolean = false,
)

data class EngineChannelPage(
    val videos: List<VideoUiModel> = emptyList(),
    val playlists: List<PlaylistUiModel> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

data class EnginePlaylistDetails(
    val playlist: PlaylistUiModel,
    val videos: List<VideoUiModel>,
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

enum class EngineUrlKind { Video, Channel, Playlist }

data class EngineUrlRoute(
    val url: String,
    val sourceId: String,
    val kind: EngineUrlKind,
)

enum class EngineUserImportStage {
    Connecting,
    Subscriptions,
    History,
    Playlists,
}

data class EngineUserImportSelection(
    val subscriptions: Boolean = true,
    val history: Boolean = true,
    val playlists: Boolean = true,
    val likedVideos: Boolean = true,
    val knownSubscriptionUrls: Set<String> = emptySet(),
    val knownHistoryVideoUrls: Set<String> = emptySet(),
    val knownPlaylistVideoUrls: Map<String, Set<String>> = emptyMap(),
)

data class EngineUserImportProgress(
    val stage: EngineUserImportStage,
    val completed: Int = 0,
    val total: Int? = null,
    val currentItemCompleted: Int? = null,
)

data class EngineUserImportResult(
    val subscriptions: List<ChannelUiModel>,
    val videos: List<VideoUiModel>,
    val playlists: List<PlaylistUiModel>,
    val historyCount: Int,
    val warnings: List<String>,
)

enum class EngineResolvePriority {
    UserPlayback, Download, BackgroundMetadata, Prefetch;

    internal val tracksPlaybackRecovery: Boolean get() = this == UserPlayback || this == Prefetch
}

internal enum class YoutubePlaybackResolver { Grayjay, NewPipe }

private enum class MixedContinuationKind { Search, Home }

private data class MixedContinuation(
    val kind: MixedContinuationKind,
    val pages: RetainedPageSequence<GrayjayPluginSearchResult>,
) : AutoCloseable {
    override fun close() = pages.close()
}

internal data class SubscriptionChannelPartition(
    val newPipeChannels: List<ChannelUiModel>,
    val pluginChannels: List<ChannelUiModel>,
)

internal fun partitionSubscriptionChannels(
    useNewPipe: Boolean,
    channels: List<ChannelUiModel>,
): SubscriptionChannelPartition = if (useNewPipe) {
    SubscriptionChannelPartition(
        newPipeChannels = channels.filter { it.sourceId.equals("youtube", true) },
        pluginChannels = channels.filterNot { it.sourceId.equals("youtube", true) },
    )
} else {
    // In Grayjay mode YouTube is a regular JS-plugin source. Excluding it here produced a
    // misleading completed counter followed by an empty subscription page.
    SubscriptionChannelPartition(
        newPipeChannels = emptyList(),
        pluginChannels = channels,
    )
}

internal fun youtubePlaybackResolverOrder(
    preferNewPipe: Boolean,
    authenticated: Boolean = false,
): List<YoutubePlaybackResolver> = if (preferNewPipe && !authenticated) {
    listOf(YoutubePlaybackResolver.NewPipe, YoutubePlaybackResolver.Grayjay)
} else {
    listOf(YoutubePlaybackResolver.Grayjay, YoutubePlaybackResolver.NewPipe)
}

internal data class YoutubePlaybackResolverResult<T>(
    val value: T,
    val resolver: YoutubePlaybackResolver,
    val primaryError: Throwable? = null,
)

internal class YoutubePlaybackFailure(
    first: YoutubePlaybackResolver, second: YoutubePlaybackResolver,
    primary: Throwable, fallback: Throwable, authenticated: Boolean,
) : IllegalStateException("Both YouTube playback engines failed (${first.name}, ${second.name}).", primary) {
    // Only Grayjay has the account. An anonymous NewPipe rejection says nothing about that login.
    val signedInFailure = if (!authenticated) null else if (first == YoutubePlaybackResolver.Grayjay) primary else fallback
    init { addSuppressed(fallback) }
}

internal suspend fun <T> resolveYoutubePlaybackWithFallback(
    order: List<YoutubePlaybackResolver>,
    onFallback: (YoutubePlaybackResolver, YoutubePlaybackResolver, Throwable) -> Unit = { _, _, _ -> },
    authenticated: Boolean = false,
    resolve: suspend (YoutubePlaybackResolver) -> T,
): YoutubePlaybackResolverResult<T> {
    require(order.size == 2 && order.distinct().size == 2)
    var firstError: Throwable? = null
    order.forEachIndexed { index, resolver ->
        try {
            return YoutubePlaybackResolverResult(
                value = resolve(resolver),
                resolver = resolver,
                primaryError = firstError.takeIf { index > 0 },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            if (error is VirtualMachineError || error is ThreadDeath) throw error
            if (firstError == null) {
                firstError = error
                runCatching { onFallback(resolver, order[1], error) }
            } else {
                throw YoutubePlaybackFailure(order.first(), resolver, firstError, error, authenticated)
            }
        }
    }
    throw requireNotNull(firstError)
}

internal fun VideoUiModel.pluginContentUrlOrNull(): String? =
    contentUrl.takeIf(String::isWebUrl)
        ?: id.takeIf(String::isWebUrl)

private fun String.isWebUrl(): Boolean =
    startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)

internal fun resolvedVideoTitle(
    feedTitle: String,
    sourceTitle: String,
    sourceId: String,
    preferOriginal: Boolean,
): String = if (preferOriginal && sourceId == "youtube" && feedTitle.isNotBlank()) {
    feedTitle
} else {
    sourceTitle.ifBlank { feedTitle }
}

/**
 * Compose-facing boundary for Grayjay's source registry, federated search, and
 * shared player. A full checkout can replace this adapter with StatePlatform
 * and StatePlayer delegates without changing any composables.
 */
interface GrayjayEngine {
    val player: Player
    val playback: StateFlow<EnginePlaybackState>
    val backendNotices: SharedFlow<EngineBackendNotice>

    fun sources(fallback: List<SourceUiModel>): List<SourceUiModel>
    fun registerSources(sources: List<SourceUiModel>)
    fun setProfile(profileId: String)
    fun clearProfileData(profileId: String)
    fun reloadSourceAuthentication(sourceId: String)
    fun reloadYoutubePlaybackAccount() = Unit
    fun isSourceAuthenticated(sourceId: String): Boolean
    fun sourceAccountName(sourceId: String): String? = null
    suspend fun refreshSourceAccountName(sourceId: String): String? = null
    fun clearSourceAuthentication(sourceId: String)
    suspend fun installSource(configUrl: String): SourceUiModel
    suspend fun updateSources(): GrayjayPluginUpdateSummary
    suspend fun trustInstallSource(token: String): SourceUiModel
    fun discardUntrustedSource(token: String)
    fun clearSourceCache(sourceId: String)
    fun invalidateContentCaches() = Unit
    fun removeSource(sourceId: String)
    fun purgePlugin(pluginId: String)
    fun setPluginSettings(pluginId: String, settings: Map<String, String?>)
    suspend fun importUserData(
        sourceId: String,
        selection: EngineUserImportSelection,
        onProgress: (EngineUserImportProgress) -> Unit = {},
    ): EngineUserImportResult

    suspend fun search(
        query: String,
        enabledSourceIds: Set<String>,
        corpus: SearchCorpus,
        type: SearchContentType = SearchContentType.Videos,
        sourceFilters: Map<String, Map<String, List<String>>> = emptyMap(),
    ): EngineSearchResult
    suspend fun loadMoreSearch(continuationId: String): EngineSearchResult

    suspend fun loadHome(
        feed: HomeFeedType,
        enabledSourceIds: Set<String>,
        followedChannels: List<ChannelUiModel>,
        onSubscriptionProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
        sourceFilters: Map<String, Map<String, List<String>>> = emptyMap(),
        forceCompleteSubscriptions: Boolean = false,
        chartCategory: com.futo.platformplayer.backend.YoutubeChartCategory = com.futo.platformplayer.backend.YoutubeChartCategory.Gaming,
    ): EngineVideoPage
    suspend fun loadMoreHome(feed: HomeFeedType, continuationId: String): EngineVideoPage
    suspend fun loadMusicHome(forceRefresh: Boolean): List<com.futo.platformplayer.compose.ui.MusicHomeSection> = emptyList()
    suspend fun suggestions(query: String, enabledSourceIds: Set<String>): List<String>
    suspend fun loadChannel(channel: ChannelUiModel): EngineChannelDetails
    suspend fun loadChannelPage(
        channel: ChannelUiModel,
        tab: ChannelContentTab,
        contentType: String? = null,
    ): EngineChannelPage
    suspend fun loadMoreChannel(continuationId: String): EngineChannelPage
    suspend fun searchChannel(
        channel: ChannelUiModel,
        tab: ChannelContentTab,
        query: String,
        contentType: String? = null,
    ): EngineChannelPage?
    suspend fun loadPlaylist(playlist: PlaylistUiModel): EnginePlaylistDetails
    suspend fun routeUrl(url: String, enabledSourceIds: Set<String>): EngineUrlRoute?
    suspend fun resolve(
        video: VideoUiModel,
        preferredAudioLanguage: String? = "en",
        preferOriginalAudio: Boolean = true,
        priority: EngineResolvePriority = EngineResolvePriority.UserPlayback,
    ): VideoUiModel
    fun configureVideoTitleLanguage(preferOriginal: Boolean, languageTag: String)
    fun configureYoutubePlaybackEngine(preferNewPipe: Boolean)
    fun configureYoutubeBackend(
        useNewPipe: Boolean,
        subscriptionFetchMode: YoutubeSubscriptionFetchMode,
    )
    suspend fun loadStoryboard(video: VideoUiModel, forceRefresh: Boolean = false): StoryboardUiModel?
    suspend fun loadExtras(video: VideoUiModel): EngineVideoExtras
    suspend fun loadMoreRecommendations(continuationId: String): EngineVideoPage
    suspend fun loadMoreComments(continuationId: String): EngineCommentPage
    suspend fun loadCommentReplies(commentId: String): EngineCommentPage
    fun open(videos: List<VideoUiModel>, currentVideoId: String, playWhenReady: Boolean)
    fun retainPrefetchedPlaybackSources(videos: List<VideoUiModel>) = Unit
    fun replaceCurrent(video: VideoUiModel, positionMs: Long, playWhenReady: Boolean)
    fun appendToQueue(videos: List<VideoUiModel>, orderedVideoIds: List<String> = emptyList())
    fun moveQueueItemNext(videoId: String)
    fun setAudioVisualizationVisible(visible: Boolean) = Unit
    fun reorderPreparedQueue(orderedVideoIds: List<String>) = Unit
    fun togglePlayback()
    fun resumePlayback()
    fun currentPlaybackVideo(): VideoUiModel?
    fun pausePlayback()
    fun skipToNext()
    fun skipToPrevious()
    fun seekBy(deltaMs: Long)
    fun seekToFraction(fraction: Float)
    fun setPlaybackSpeed(speed: Float)
    fun setAudioNormalizationEnabled(enabled: Boolean) = Unit
    fun setAudioNormalizationTarget(targetLufs: Int) = Unit
    fun setMusicPlaybackMode(enabled: Boolean) = Unit
    fun setOtherAudioDucking(enabled: Boolean, volumePercent: Int)
    fun setVoiceListeningVolume(owner: String, percent: Int?)
    fun setVideoQuality(height: Int?)
    fun setAudioLanguage(language: String?)
    fun setCaptionsEnabled(enabled: Boolean)
    fun setSubtitleLanguage(language: String?)
    fun setSubtitleTrack(index: Int?)
    fun retryPlayback()
    fun closePlayback()
    fun refreshProgress()
    fun release()
}

@SuppressLint("UnsafeOptInUsageError")
class AndroidGrayjayEngine(context: Context) : GrayjayEngine {
    private val appContext = context.applicationContext
    private val musicHome by lazy { SpotifyHomeRepository(appContext) }
    override suspend fun loadMusicHome(forceRefresh: Boolean) = musicHome.load(forceRefresh)
    private val _playback = MutableStateFlow(EnginePlaybackState())
    private val _backendNotices = MutableSharedFlow<EngineBackendNotice>(extraBufferCapacity = 8)
    @Volatile
    private var latestAudioSpectrum: List<Float> = emptyList()
    private var audioVisualizationVisible = false
    private val audioSpectrumAnalyzer = AudioSpectrumAnalyzer(
        minimumAnalysisIntervalMs = if (com.futo.platformplayer.compose.devicePerformanceProfile(appContext).isLowEnd) 120L else 0L,
    ) { spectrum ->
        latestAudioSpectrum = spectrum
        _playback.value = _playback.value.copy(audioSpectrum = spectrum)
    }
    private val loudnessProcessor = com.futo.platformplayer.compose.playback.LoudnessNormalizationAudioProcessor()
    private var normalizationVideoId: String? = null
    private val renderersFactory = object : DefaultRenderersFactory(appContext) {
        override fun buildTextRenderers(
            context: Context,
            output: TextOutput,
            outputLooper: Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>,
        ) {
            super.buildTextRenderers(
                context,
                output,
                outputLooper,
                extensionRendererMode,
                out,
            )
            // Grayjay plugins expose external WebVTT/SRT files. SingleSampleMediaSource keeps
            // their timestamps aligned with separately merged DASH video/audio, but Media3 1.9
            // disables that legacy text decoding path by default. Enable it only on the text
            // renderer so the plugin captions are decoded instead of aborting playback.
            out.filterIsInstance<TextRenderer>().forEach { renderer ->
                renderer.experimentalSetLegacyDecodingEnabled(true)
            }
        }

        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioOutputPlaybackParameters: Boolean,
        ): AudioSink = object : androidx.media3.exoplayer.audio.ForwardingAudioSink(DefaultAudioSink.Builder(context)
            // Custom processors are not applied on Media3's float-output shortcut.
            .setEnableFloatOutput(false)
            .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParameters)
            .setAudioProcessors(arrayOf(loudnessProcessor, TeeAudioProcessor(audioSpectrumAnalyzer)))
            .build()) {
            override fun getFormatSupport(format: androidx.media3.common.Format): Int =
                if (loudnessProcessor.enabled && format.sampleMimeType != MimeTypes.AUDIO_RAW)
                    AudioSink.SINK_FORMAT_UNSUPPORTED else super.getFormatSupport(format)

            override fun supportsFormat(format: androidx.media3.common.Format): Boolean =
                getFormatSupport(format) != AudioSink.SINK_FORMAT_UNSUPPORTED

            override fun getFormatOffloadSupport(format: androidx.media3.common.Format): androidx.media3.exoplayer.audio.AudioOffloadSupport =
                if (loudnessProcessor.enabled) androidx.media3.exoplayer.audio.AudioOffloadSupport.DEFAULT_UNSUPPORTED
                else super.getFormatOffloadSupport(format)
        }
    }
    private val exoPlayer = ExoPlayer.Builder(appContext, renderersFactory)
        .setLoadControl(createPlaybackLoadControl(Runtime.getRuntime().maxMemory()))
        // The default Media3 builder does not request audio focus. Audio can still reach a
        // Bluetooth receiver in that state, but AVRCP/Android Auto may keep another (or empty)
        // session selected, leaving the car without metadata or transport controls. Grayjay's
        // legacy playback service explicitly requested AUDIOFOCUS_GAIN; let ExoPlayer provide
        // the equivalent lifecycle-safe behavior for this shared player.
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
        .setHandleAudioBecomingNoisy(true)
        // Match legacy Grayjay's player and keep plugin streams inside the player bounds.
        .setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT)
        .build()
        .apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    private val otherAudioDuckingController = OtherAudioDuckingController(appContext, exoPlayer)
    private val closeNotificationCommand = SessionCommand(CLOSE_NOTIFICATION_ACTION, Bundle.EMPTY)
    @Suppress("DEPRECATION")
    private val closeNotificationButton = CommandButton.Builder()
        .setSessionCommand(closeNotificationCommand)
        .setCustomIconResId(R.drawable.ic_notification_close)
        .setDisplayName(appContext.getString(R.string.close_playback))
        .setSlots(CommandButton.SLOT_FORWARD_SECONDARY)
        .build()
    private val mediaButtonPreferences = listOf(
        closeNotificationButton,
    )
    private val sessionActivity = PendingIntent.getActivity(
        appContext,
        0,
        Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    private val mediaArtworkLoader = com.futo.platformplayer.compose.images.MediaArtworkLoader(appContext) { uri ->
        openedVideos.firstOrNull { it.thumbnailUrl == uri }?.thumbnailRequestHeaders.orEmpty()
    }
    private var activeMediaSession: MediaSession? = null
    private var playStartGeneration = 0L
    private val sessionPlayer = object : androidx.media3.common.ForwardingPlayer(exoPlayer) {
        override fun play() = resumePlayback()
        override fun pause() = pausePlayback()

        override fun stop() {
            // Android can send STOP when dismissing a paused media card. Unlike Grayjoy's
            // explicit close, it releases decoders but leaves the item, queue and position.
            pausePlayback()
            resetConnectivityRecovery()
            youtubeFallbackVideoId?.let(youtubeRuntimeFallbackAttempted::remove)
            youtubeFallbackGeneration++
            youtubeFallbackVideoId = null
            youtubeRuntimeFallbackJob?.cancel()
            youtubeRuntimeFallbackJob = null
            exoPlayer.stop()
            syncPlayback()
        }
        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) resumePlayback() else pausePlayback()
        }
    }
    // Import/resolution-only engines must never publish an empty session to car/headset controls.
    private fun playbackMediaSession(): MediaSession = activeMediaSession ?: MediaSession.Builder(appContext, sessionPlayer)
        .setBitmapLoader(androidx.media3.session.CacheBitmapLoader(mediaArtworkLoader))
        // Activity recreation can briefly overlap the previous ViewModel/session teardown. Media3
        // rejects two sessions with its default empty ID in the same process, crashing before the
        // Activity can resume. Each engine owns an independent token, so give it an independent ID.
        .setId("grayjoy-${UUID.randomUUID()}")
        .setCallback(
            object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult =
                    MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(
                            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                                .buildUpon()
                                .add(closeNotificationCommand)
                                .build(),
                        )
                        .setAvailablePlayerCommands(
                            MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                                .buildUpon()
                                // DEFAULT_PLAYER_COMMANDS intentionally excludes queue
                                // navigation. Grant the standard commands explicitly so AVRCP,
                                // Android Auto and headset media keys can move through a Grayjoy
                                // playlist instead of being discarded by the session.
                                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                                .add(Player.COMMAND_SEEK_TO_NEXT)
                                .build(),
                        )
                        .setCustomLayout(listOf(closeNotificationButton))
                        .setMediaButtonPreferences(mediaButtonPreferences)
                        .build()

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    val result = if (customCommand == closeNotificationCommand) {
                        closePlayback()
                        SessionResult.RESULT_SUCCESS
                    } else {
                        SessionResult.RESULT_ERROR_NOT_SUPPORTED
                    }
                    return Futures.immediateFuture(SessionResult(result))
                }
            },
        )
        .setSessionActivity(sessionActivity)
        .setCustomLayout(listOf(closeNotificationButton))
        .setMediaButtonPreferences(mediaButtonPreferences)
        .build().also { activeMediaSession = it }
    private val sourceCatalog = GrayjaySourceCatalog(appContext)
    private var pluginProfileId = "main"
    private val youtubeAccountIdentity by lazy { com.futo.platformplayer.backend.YoutubeAccountIdentity(appContext) }
    private var pluginVideoTitleLanguageTag = "en-US"
    private val previouslyApprovedPluginIds = ConcurrentHashMap.newKeySet<String>()
    private val pluginBackendDelegate = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Log.i(TAG, "Starting Grayjay JavaScript plugin backend on demand.")
        GrayjayPluginBackend(appContext, constrainedResources = com.futo.platformplayer.compose.devicePerformanceProfile(appContext).isLowEnd).also { backend ->
            backend.setProfile(pluginProfileId)
            backend.configureVideoTitleLanguage(
                preferOriginalVideoTitles,
                pluginVideoTitleLanguageTag,
            )
            previouslyApprovedPluginIds.forEach(backend::rememberPreviouslyApprovedPlugin)
        }
    }
    private val pluginBackend: GrayjayPluginBackend get() = pluginBackendDelegate.value
    private val authenticatedYoutubeDelegate = lazy {
        AuthenticatedYoutubePlayback(appContext, { pluginProfileId }, playbackTrackerScope) {
            GrayjayPluginBackend(appContext,
                constrainedResources = com.futo.platformplayer.compose.devicePerformanceProfile(appContext).isLowEnd,
                authenticatedYoutubePlayback = true).also { backend ->
                backend.configureVideoTitleLanguage(preferOriginalVideoTitles, pluginVideoTitleLanguageTag)
                previouslyApprovedPluginIds.forEach(backend::rememberPreviouslyApprovedPlugin)
            }
        }
    }
    private val authenticatedYoutube get() = authenticatedYoutubeDelegate.value
    private val newPipeYoutubeBackend = NewPipeYoutubePlaybackBackend()
    private val newPipeYoutubeContentBackend = NewPipeYoutubeContentBackend(
        newPipeYoutubeBackend::ensureInitialized,
        constrainedResources = com.futo.platformplayer.compose.devicePerformanceProfile(appContext).isLowEnd,
    )
    private val renderedYoutubeCharts by lazy { RenderedYoutubeCharts(appContext) { pluginProfileId } }
    private val pluginEndpoints = ConcurrentHashMap<String, PluginEndpoint>().apply {
        putAll(officialPluginEndpoints)
    }
    private val downloadStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        GrayjoyDownloadStore.get(appContext)
    }
    private var queueIds: List<String> = emptyList()
    private var lastError: String? = null
    private var captionsEnabled = false
    private var selectedVideoQuality: Int? = null
    private var musicPlaybackMode = false
    private var selectedSubtitleLanguage: String? = null
    private var selectedSubtitleTrackIndex: Int? = null
    private var selectedAudioLanguage: String? = null
    private var audioLanguageAutomatic = true
    private var preferOriginalVideoTitles = true
    @Volatile
    private var preferNewPipeForYoutubePlayback = true
    @Volatile
    private var useNewPipeYoutubeBackend = true
    private var youtubeChannelSearchFallbackNotified = false
    @Volatile
    private var youtubeSubscriptionFetchMode = YoutubeSubscriptionFetchMode.Fast
    private val mixedContinuations = BoundedSessionRegistry<MixedContinuation>(64)
    private val paginationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val youtubeResolverByVideoId = ConcurrentHashMap<String, YoutubePlaybackResolver>()
    private val youtubeResolveRequestByVideoId =
        ConcurrentHashMap<String, YoutubeResolveRequest>()
    private val youtubeRuntimeFallbackAttempted = ConcurrentHashMap.newKeySet<String>()
    private val speculativePlaybackIds = ConcurrentHashMap.newKeySet<String>()
    private val youtubeFallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var youtubeRuntimeFallbackJob: Job? = null
    private var youtubeFallbackGeneration = 0L
    private var youtubeFallbackVideoId: String? = null
    private var playbackStallJob: Job? = null
    /** True from a prepare or seek until the player first reaches READY again. */
    private var freshLoadPending = true
    private var lastFallbackWarmupAtMs = -15_000L
    private val networkMonitor = NetworkMonitor(appContext)
    private var appliedQualityPolicy = 0
    private fun qualityPolicy(): PlaybackQualityPolicy {
        val prefs = com.futo.platformplayer.compose.GrayjayPreferences(appContext, pluginProfileId)
        return PlaybackQualityPolicy(prefs.preferredVideoQuality.takeIf { prefs.hasVideoQualityChoice },
            com.futo.platformplayer.compose.isMobileData(appContext),
            com.futo.platformplayer.compose.PlaybackOptions(appContext).mobileQuality)
    }
    private var queueQuality = PlaybackQualityPolicy(null, false, 720)
    private fun queueHeight(video: VideoUiModel, fallback: Int): Int =
        if ((selectedVideoQuality ?: 0) == appliedQualityPolicy) queueQuality.forItem(video).takeIf { it > 0 } ?: AUTOMATIC_VIDEO_HEIGHT
        else fallback
    private val connectivityRecoveryScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var connectivityRecoveryJob: Job? = null
    private var connectivityRecoveryVideoId: String? = null
    private var connectivityRecoveryAttempt = 0
    private var connectivityRecoveryPending = false
    private val playbackRecoveryGuard = PlaybackRecoveryGuard()
    private var activePluginDataSources: Set<JSHttpDataSource.Factory> = emptySet()
    private var prefetchedPluginDataSources: Set<JSHttpDataSource.Factory> = emptySet()
    private var openedVideos: List<VideoUiModel> = emptyList()
    private var activeQualityVariantHeight: Int? = null
    private var activeQualityVariantVideoId: String? = null
    private val playbackTrackerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activePlaybackTrackerVideoId: String? = null
    private var activePlaybackTracker: IPlaybackTracker? = null
    private var playbackTrackerUpdateJob: Job? = null

    override val player: Player = exoPlayer
    override val playback: StateFlow<EnginePlaybackState> = _playback.asStateFlow()
    override val backendNotices: SharedFlow<EngineBackendNotice> = _backendNotices.asSharedFlow()

    init {
        connectivityRecoveryScope.launch {
            var wasMobile = com.futo.platformplayer.compose.isMobileData(appContext)
            networkMonitor.changes.collectLatest {
                kotlinx.coroutines.delay(350)
                if (!networkMonitor.isAvailable()) return@collectLatest
                val mobile = com.futo.platformplayer.compose.isMobileData(appContext)
                if (mobile == wasMobile) return@collectLatest
                wasMobile = mobile
                if (openedVideos.isEmpty() || openedVideos.any { it.playbackFromDownload }) return@collectLatest
                while (youtubeRuntimeFallbackJob?.isActive == true) kotlinx.coroutines.delay(250)
                queueQuality = qualityPolicy()
                val next = queueQuality.forItem(openedVideos.getOrNull(exoPlayer.currentMediaItemIndex) ?: return@collectLatest)
                if ((selectedVideoQuality ?: 0) != appliedQualityPolicy) return@collectLatest
                val update = com.futo.platformplayer.compose.networkQualityUpdate(selectedVideoQuality, appliedQualityPolicy, next)
                appliedQualityPolicy = next
                if (update != null) try { setVideoQuality(update.takeIf { it > 0 }) }
                catch (error: CancellationException) { throw error }
                catch (error: Exception) { Log.w(TAG, "Could not apply the quality policy after a network change", error) }
            }
        }
        exoPlayer.addAnalyticsListener(object : androidx.media3.exoplayer.analytics.AnalyticsListener {
            override fun onLoadError(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                loadEventInfo: androidx.media3.exoplayer.source.LoadEventInfo,
                mediaLoadData: androidx.media3.exoplayer.source.MediaLoadData,
                error: java.io.IOException,
                wasCanceled: Boolean,
            ) {
                if (mediaLoadData.dataType != C.DATA_TYPE_MEDIA ||
                    mediaLoadData.trackType == C.TRACK_TYPE_TEXT ||
                    !hasRejectedPlaybackUrl(error)) return
                val index = eventTime.windowIndex
                if (index !in 0 until eventTime.timeline.windowCount) return
                val failedId = eventTime.timeline.getWindow(index, androidx.media3.common.Timeline.Window()).mediaItem.mediaId
                if (failedId != exoPlayer.currentMediaItem?.mediaId || youtubeRuntimeFallbackJob?.isActive == true) return
                // DASH may defer a fatal segment error until the existing buffer runs out.
                // Resolve the alternate URL while that buffer can still keep playing.
                startYoutubeRuntimeFallback(PlaybackException("Media URL rejected by the server", error,
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
            }
        })
        exoPlayer.addListener(
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        freshLoadPending = false
                        resetConnectivityRecovery()
                    }
                    watchPlaybackStall(playbackState)
                    syncPlayback()
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady && reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                        playStartGeneration++
                    syncPlayback()
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    if (normalizationVideoId != mediaItem?.mediaId) {
                        normalizationVideoId = mediaItem?.mediaId
                        loudnessProcessor.resetMeasurement()
                    }
                    if (youtubeFallbackVideoId != null && mediaItem?.mediaId != youtubeFallbackVideoId) {
                        // A queued track change supersedes recovery for the previous item. Even
                        // if the user returns to it before resolution finishes, that old result
                        // must not replace the newer source or its selected audio language.
                        youtubeFallbackVideoId?.let(youtubeRuntimeFallbackAttempted::remove)
                        youtubeFallbackGeneration++
                        youtubeFallbackVideoId = null
                        youtubeRuntimeFallbackJob?.cancel()
                        youtubeRuntimeFallbackJob = null
                    }
                    if (mediaItem?.mediaId != connectivityRecoveryVideoId) {
                        resetConnectivityRecovery()
                    }
                    playbackRecoveryGuard.reset()
                    updateAudioSpectrumAnalysis(mediaItem?.mediaId)
                    val video = openedVideos.firstOrNull { it.id == mediaItem?.mediaId }
                    if (video != null && (selectedVideoQuality ?: 0) == appliedQualityPolicy) {
                        appliedQualityPolicy = queueQuality.forItem(video)
                        selectedVideoQuality = appliedQualityPolicy.takeIf { it > 0 }
                    }
                    val audioPresentation = musicPlaybackMode || video?.sourceId?.equals("spotify", true) == true
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, audioPresentation)
                        .setMaxVideoSize(Int.MAX_VALUE, if (audioPresentation) 480 else selectedVideoQuality ?: Int.MAX_VALUE)
                        .build()
                    switchPlaybackTracker(video)
                    audioLanguageAutomatic = true
                    selectedAudioLanguage = video?.resolvedAudioLanguage
                    applyAudioLanguageTrackPreference(
                        language = selectedAudioLanguage,
                        explicitOverride = false,
                    )
                    syncPlayback()
                    PlaybackNotificationService.refresh(appContext, exoPlayer)
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    // A seek (including resuming a video part-way through) starts a new load,
                    // which needs the same allowance as preparing a source.
                    if (reason == Player.DISCONTINUITY_REASON_SEEK) freshLoadPending = true
                }

                override fun onTracksChanged(tracks: Tracks) = syncPlayback()

                override fun onVideoSizeChanged(videoSize: VideoSize) = syncPlayback()

                override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) =
                    syncPlayback()

                override fun onPlayerError(error: PlaybackException) {
                    BackendDiagnostics.failure("playback", error)
                    val videoId = exoPlayer.currentMediaItem?.mediaId
                    if (videoId == youtubeFallbackVideoId && youtubeRuntimeFallbackJob?.isActive == true) {
                        syncPlayback()
                        return
                    }
                    val repeatedOnlineFailure = videoId != null &&
                        playbackRecoveryGuard.recordFailure(
                            videoId, exoPlayer.currentPosition.coerceAtLeast(0L), networkMonitor.isAvailable(),
                        )
                    val onlineYoutube = networkMonitor.isAvailable() &&
                        openedVideos.firstOrNull { it.id == videoId }?.let {
                            it.isYoutubeBackedPlayback() && !it.playbackFromDownload
                        } == true
                    // Re-preparing a persistently truncated URL forever starves the dual-engine
                    // fallback. Escalate repeated failures without losing the playback position.
                    if (onlineYoutube) {
                        resetConnectivityRecovery()
                        // A VPN/mobile handover can invalidate an otherwise healthy socket.
                        // Retry the same source once before spending the alternate engine.
                        if (!repeatedOnlineFailure && scheduleConnectivityRecovery(error)) return
                        if (startYoutubeRuntimeFallback(error)) return
                    } else if (scheduleConnectivityRecovery(error)) return
                    resetConnectivityRecovery()
                    if (startYoutubeRuntimeFallback(error)) return
                    val rootCause = error.boundedCauses().last()
                    Log.e(
                        TAG,
                        "Playback failed",
                        error,
                    )
                    lastError = friendlyBackendMessage(appContext, error, source = if (onlineYoutube) "youtube" else "")
                    syncPlayback()
                }
            },
        )
    }

    private fun watchPlaybackStall(state: Int) {
        playbackStallJob?.cancel()
        playbackStallJob = null
        if (state != Player.STATE_BUFFERING) return
        playbackStallJob = youtubeFallbackScope.launch {
            // Opening or seeking a DASH stream must fetch its index and a whole media chunk before
            // the buffered position moves at all. Four seconds is not enough for that on a slow
            // or throttled connection, and treating it as a dead stream used the only fallback.
            fun fallbackGuard() = PlaybackStallGuard(
                if (freshLoadPending) INITIAL_LOAD_STALL_TIMEOUT_MS else REBUFFER_STALL_TIMEOUT_MS,
            )
            var guard = fallbackGuard()
            // Without another resolver left, keep waiting: a slow source still recovers by itself.
            var giveUpGuard = PlaybackStallGuard(GIVE_UP_STALL_TIMEOUT_MS)
            var warmGuard = PlaybackStallGuard(1_250L)
            var prepared: PreparedYoutubeFallback? = null
            var transferred = false
            try {
            while (exoPlayer.playbackState == Player.STATE_BUFFERING) {
                kotlinx.coroutines.delay(250L)
                val id = exoPlayer.currentMediaItem?.mediaId ?: return@launch
                if (!exoPlayer.playWhenReady || !networkMonitor.isAvailable()) {
                    guard = fallbackGuard()
                    giveUpGuard = PlaybackStallGuard(GIVE_UP_STALL_TIMEOUT_MS)
                    warmGuard = PlaybackStallGuard(1_250L)
                    prepared?.source?.cancel(); prepared = null
                    continue
                }
                if (openedVideos.none { it.id == id && it.isYoutubeBackedPlayback() && !it.playbackFromDownload }) return@launch
                if (youtubeRuntimeFallbackJob?.isActive == true) continue
                val idle = warmGuard.stalled(id, exoPlayer.currentPosition, exoPlayer.bufferedPosition,
                    android.os.SystemClock.elapsedRealtime())
                if (!idle) { prepared?.source?.cancel(); prepared = null }
                else if (prepared == null && id !in youtubeRuntimeFallbackAttempted &&
                    android.os.SystemClock.elapsedRealtime() - lastFallbackWarmupAtMs >= 15_000L) {
                    val current = youtubeResolverByVideoId[id]
                    val request = youtubeResolveRequestByVideoId[id]
                    if (current != null && request != null) {
                        lastFallbackWarmupAtMs = android.os.SystemClock.elapsedRealtime()
                        val resolver = YoutubePlaybackResolver.entries.first { it != current }
                        prepared = PreparedYoutubeFallback(id, resolver, request, youtubeFallbackScope.async {
                            resolveYoutubeWith(resolver, request.video, request.preferredAudioLanguage, request.preferOriginalAudio)
                        })
                    }
                }
                val now = android.os.SystemClock.elapsedRealtime()
                val givingUp = giveUpGuard.stalled(id, exoPlayer.currentPosition, exoPlayer.bufferedPosition, now)
                if (guard.stalled(id, exoPlayer.currentPosition, exoPlayer.bufferedPosition, now)) {
                    val failure = PlaybackException("YouTube stream stopped making progress",
                        java.net.SocketTimeoutException("No playback or buffer progress"),
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
                    if (startYoutubeRuntimeFallback(failure, prepared)) { transferred = true; return@launch }
                    if (!givingUp) continue
                    // Both sources have had a chance. Keep retry available instead of an endless spinner.
                    Log.w(TAG, "YouTube stream made no progress for ${GIVE_UP_STALL_TIMEOUT_MS / 1_000}s; stopping playback.")
                    lastError = appContext.getString(R.string.source_could_not_play)
                    exoPlayer.stop()
                    syncPlayback()
                    return@launch
                }
            }
            } finally { if (!transferred) prepared?.source?.cancel() }
        }
    }

    private fun scheduleConnectivityRecovery(error: Throwable): Boolean {
        if (!error.isRecoverableConnectivityFailure()) return false
        val videoId = exoPlayer.currentMediaItem?.mediaId ?: return false
        if (openedVideos.none { it.id == videoId }) return false
        if (connectivityRecoveryVideoId != videoId) connectivityRecoveryAttempt = 0
        connectivityRecoveryVideoId = videoId
        val retryAttempt = connectivityRecoveryAttempt++
        val failurePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val rootCause = error.boundedCauses().last()
        Log.w(
            TAG,
            "Temporary network playback failure for $videoId; waiting to retry " +
                "from ${failurePositionMs}ms (attempt ${retryAttempt + 1}).",
            rootCause,
        )
        connectivityRecoveryJob?.cancel()
        connectivityRecoveryPending = true
        lastError = null
        syncPlayback(videoId)
        connectivityRecoveryJob = connectivityRecoveryScope.launch {
            networkMonitor.awaitRecovery(retryAttempt)
            if (exoPlayer.currentMediaItem?.mediaId != videoId) return@launch
            Log.i(TAG, "Connectivity recovered; retrying playback for $videoId.")
            lastError = null
            // Read these at recovery time so pause/seek commands issued while offline win over
            // the state captured when the socket failed.
            exoPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
            freshLoadPending = true
            exoPlayer.prepare()
            PlaybackNotificationService.refresh(appContext, exoPlayer)
            syncPlayback(videoId)
        }
        return true
    }

    private fun resetConnectivityRecovery() {
        connectivityRecoveryJob?.cancel()
        connectivityRecoveryJob = null
        connectivityRecoveryVideoId = null
        connectivityRecoveryAttempt = 0
        connectivityRecoveryPending = false
    }

    private suspend fun <T> withYoutubeBackendFallback(
        operation: String,
        newPipe: suspend () -> T,
        grayjay: suspend () -> T,
    ): T {
        if (!useNewPipeYoutubeBackend) return grayjay()
        return try {
            newPipe()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Log.w(TAG, "NewPipe YouTube $operation failed; falling back to Grayjay.", error)
            BackendDiagnostics.fallback(operation, "NewPipe", "Grayjay", error, "attempt")
            try {
                grayjay().also { BackendDiagnostics.fallback(operation, "NewPipe", "Grayjay", error, "recovered") }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (fallbackError: Throwable) {
                BackendDiagnostics.fallback(operation, "NewPipe", "Grayjay", fallbackError, "failed")
                throw fallbackError
            }
        }
    }

    private fun registerMixedContinuation(
        kind: MixedContinuationKind,
        ids: List<String>,
    ): String? {
        val continuations = ids.distinct()
        if (continuations.isEmpty()) return null
        if (continuations.size == 1) return continuations.single()
        val id = "mixed:${UUID.randomUUID()}"
        mixedContinuations[id] = MixedContinuation(kind, RetainedPageSequence(paginationScope, continuations,
            load = { token ->
                if (kind == MixedContinuationKind.Search) {
                    if (token.startsWith("np:")) newPipeYoutubeContentBackend.loadMoreSearch(token)
                    else pluginBackend.loadMoreSearch(token)
                } else {
                    val page = if (token.startsWith("np:")) newPipeYoutubeContentBackend.loadMoreVideos(token)
                        else pluginBackend.loadMoreVideos(token)
                    GrayjayPluginSearchResult(videos = page.videos, continuationId = page.continuationId, hasMore = page.hasMore)
                }
            }, continuation = GrayjayPluginSearchResult::continuationId))
        return id
    }

    private fun startYoutubeRuntimeFallback(error: PlaybackException, prepared: PreparedYoutubeFallback? = null): Boolean {
        val videoId = exoPlayer.currentMediaItem?.mediaId ?: return false
        val currentVideo = openedVideos.firstOrNull { it.id == videoId } ?: return false
        val currentResolver = youtubeResolverByVideoId[videoId] ?: return false
        val request = youtubeResolveRequestByVideoId[videoId] ?: return false
        if (currentVideo.playbackFromDownload) return false
        if (!youtubeRuntimeFallbackAttempted.add(videoId)) return false
        if (currentResolver == YoutubePlaybackResolver.NewPipe) {
            // A failed signed URL must not be reused when the user retries this video later.
            newPipeYoutubeBackend.invalidatePlayback(request.video.contentUrl.ifBlank { request.video.id })
        }

        val fallbackResolver = YoutubePlaybackResolver.entries.first { it != currentResolver }
        val wasBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING
        val bufferedAtFailure = exoPlayer.bufferedPosition.coerceAtLeast(0L)
        val fallbackGeneration = ++youtubeFallbackGeneration
        val originalCause = error.boundedCauses().last()
        BackendDiagnostics.fallback("playback", currentResolver.name, fallbackResolver.name, error, "attempt")
        Log.w(
            TAG,
            "YouTube ${currentResolver.name} stream failed during playback; " +
                "retrying with ${fallbackResolver.name}.",
            originalCause,
        )
        lastError = null
        youtubeFallbackVideoId = videoId
        syncPlayback(videoId)
        youtubeRuntimeFallbackJob?.cancel()
        youtubeRuntimeFallbackJob = youtubeFallbackScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                val reusable = prepared?.takeIf { it.videoId == videoId && it.resolver == fallbackResolver && it.request == request }
                if (prepared !== reusable) prepared?.source?.cancel()
                val source = reusable?.source?.await() ?: resolveYoutubeWith(
                    resolver = fallbackResolver,
                    video = request.video,
                    preferredAudioLanguage = request.preferredAudioLanguage,
                    preferOriginalAudio = request.preferOriginalAudio,
                )
                check(source.videoUrl.isNotBlank() || !source.rawDashManifest.isNullOrBlank()) {
                    "${fallbackResolver.name} returned no playable YouTube stream."
                }
                if (fallbackGeneration != youtubeFallbackGeneration ||
                    exoPlayer.currentMediaItem?.mediaId != videoId) return@launch
                if (primaryPlaybackRecovered(wasBuffering, exoPlayer.playbackState == Player.STATE_READY,
                        exoPlayer.playerError != null, bufferedAtFailure, exoPlayer.bufferedPosition.coerceAtLeast(0L))) {
                    BackendDiagnostics.fallback("playback", currentResolver.name, fallbackResolver.name, error, "primary_recovered")
                    youtubeRuntimeFallbackAttempted.remove(videoId)
                    return@launch
                }
                replaceCurrent(
                    video = request.catalogVideo?.withCatalogPlaybackSource(source)
                        ?: request.video.withPlaybackSource(source),
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    playWhenReady = exoPlayer.playWhenReady,
                )
                youtubeResolverByVideoId[videoId] = fallbackResolver
                BackendDiagnostics.fallback("playback", currentResolver.name, fallbackResolver.name, error, "recovered")
                _backendNotices.tryEmit(EngineBackendNotice("playback", null, currentResolver.name, fallbackResolver.name))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (fallbackError: Throwable) {
                BackendDiagnostics.fallback("playback", currentResolver.name, fallbackResolver.name, fallbackError, "failed")
                Log.e(TAG, "Both YouTube playback engines failed for $videoId.", fallbackError)
                if (fallbackGeneration == youtubeFallbackGeneration &&
                    exoPlayer.currentMediaItem?.mediaId == videoId) {
                    if (!networkMonitor.isAvailable() && fallbackError.isRecoverableConnectivityFailure()) {
                        // Resolution itself failed while offline. Retry the current source after
                        // recovery and allow the alternate resolver to be attempted again if the
                        // original stream still fails for a non-network reason.
                        youtubeRuntimeFallbackAttempted.remove(videoId)
                        scheduleConnectivityRecovery(fallbackError)
                        return@launch
                    }
                    lastError = friendlyBackendMessage(appContext, fallbackError, source = "youtube")
                    syncPlayback(videoId)
                }
            } finally {
                if (fallbackGeneration == youtubeFallbackGeneration) {
                    youtubeFallbackVideoId = null
                    syncPlayback()
                    watchPlaybackStall(exoPlayer.playbackState)
                }
            }
        }
        youtubeRuntimeFallbackJob?.start()
        return true
    }

    override fun sources(fallback: List<SourceUiModel>): List<SourceUiModel> =
        sourceCatalog.load(fallback)

    override fun registerSources(sources: List<SourceUiModel>) {
        sources.forEach { source ->
            if (
                source.engineId.isNotBlank() &&
                (source.pluginConfigUrl.isNotBlank() || !source.pluginConfigPath.isNullOrBlank())
            ) {
                if (source.isCustom) {
                    previouslyApprovedPluginIds += source.engineId
                    if (pluginBackendDelegate.isInitialized()) {
                        pluginBackend.rememberPreviouslyApprovedPlugin(source.engineId)
                    }
                }
                pluginEndpoints[source.id] = PluginEndpoint(
                    pluginId = source.engineId,
                    configUrl = source.pluginConfigUrl,
                    iconUrl = source.iconUrl,
                    configAssetPath = source.pluginConfigPath,
                    imageRequestHeaders = source.imageRequestHeaders,
                )
            }
        }
    }

    override fun setProfile(profileId: String) {
        if (pluginProfileId != profileId && authenticatedYoutubeDelegate.isInitialized()) authenticatedYoutube.invalidate()
        if (pluginProfileId != profileId) mixedContinuations.clear()
        pluginProfileId = profileId
        if (pluginBackendDelegate.isInitialized()) pluginBackend.setProfile(profileId)
    }

    override fun clearProfileData(profileId: String) {
        pluginBackend.clearProfileData(profileId)
    }

    override fun reloadSourceAuthentication(sourceId: String) {
        if (sourceId == "youtube" && authenticatedYoutubeDelegate.isInitialized()) authenticatedYoutube.invalidate()
        val endpoint = pluginEndpoints[sourceId] ?: return
        pluginBackend.reloadAuthentication(sourceId, endpoint.pluginId)
    }

    override fun reloadYoutubePlaybackAccount() {
        if (authenticatedYoutubeDelegate.isInitialized()) authenticatedYoutube.invalidate()
    }

    override fun isSourceAuthenticated(sourceId: String): Boolean {
        val endpoint = pluginEndpoints[sourceId] ?: return false
        return GrayjayPluginAuthStore.has(
            appContext,
            pluginProfileId,
            endpoint.pluginId,
        )
    }

    override fun clearSourceAuthentication(sourceId: String) {
        if (sourceId == "youtube" && authenticatedYoutubeDelegate.isInitialized()) authenticatedYoutube.invalidate()
        val endpoint = pluginEndpoints[sourceId] ?: return
        pluginBackend.clearAuthentication(sourceId, endpoint.pluginId)
    }

    override fun sourceAccountName(sourceId: String): String? {
        val endpoint = pluginEndpoints[sourceId] ?: return null
        return GrayjayPluginAuthStore.accountName(appContext, pluginProfileId, endpoint.pluginId)
    }

    override suspend fun refreshSourceAccountName(sourceId: String): String? {
        if (sourceId != "youtube") return null
        val endpoint = pluginEndpoints[sourceId] ?: return null
        val profile = pluginProfileId
        return youtubeAccountIdentity.refresh(profile, endpoint.pluginId)
            .takeIf { profile == pluginProfileId }
    }

    override suspend fun installSource(configUrl: String): SourceUiModel {
        val normalizedUrl = normalizePluginConfigUrl(configUrl)
        return registerInstalledSource(pluginBackend.installPlugin(normalizedUrl))
    }

    override suspend fun updateSources(): GrayjayPluginUpdateSummary {
        val result = pluginBackend.updatePlugins(pluginEndpoints.toMap())
        reloadYoutubePlaybackAccount()
        return result
    }

    override suspend fun trustInstallSource(token: String): SourceUiModel =
        registerInstalledSource(pluginBackend.trustInstallPlugin(token))

    override fun discardUntrustedSource(token: String) {
        pluginBackend.discardUntrustedPlugin(token)
    }

    private fun registerInstalledSource(metadata: GrayjayPluginMetadata): SourceUiModel {
        val sourceId = officialPluginEndpoints.entries
            .firstOrNull { it.value.pluginId == metadata.pluginId }
            ?.key
            ?: pluginEndpoints.entries.firstOrNull { it.value.pluginId == metadata.pluginId }?.key
            ?: metadata.name.toSourceId().let { base ->
                generateSequence(base) { previous ->
                    val suffix = previous.substringAfterLast('-', "1").toIntOrNull()?.plus(1) ?: 2
                    "$base-$suffix"
                }.first { !pluginEndpoints.containsKey(it) }
            }
        pluginEndpoints[sourceId] = PluginEndpoint(
            pluginId = metadata.pluginId,
            configUrl = metadata.configUrl,
            iconUrl = metadata.iconUrl,
            imageRequestHeaders = metadata.imageRequestHeaders,
        )
        return SourceUiModel(
            id = sourceId,
            engineId = metadata.pluginId,
            name = metadata.name,
            description = metadata.description.ifBlank {
                appContext.getString(R.string.source_description_plugin_default)
            },
            accentColor = sourceAccentColor(sourceId),
            isEnabled = true,
            pluginConfigUrl = metadata.configUrl,
            iconUrl = metadata.iconUrl,
            isCustom = sourceId !in officialPluginEndpoints,
            filterGroups = metadata.filterGroups.map { group ->
                SourceFilterGroupUiModel(
                    id = group.id,
                    label = group.label,
                    scopes = group.scopes,
                    defaultValue = group.defaultValue,
                    options = group.options.map { option ->
                        SourceFilterOptionUiModel(
                            id = option.id,
                            label = option.label,
                            value = option.value,
                        )
                    },
                )
            },
            imageRequestHeaders = metadata.imageRequestHeaders,
        )
    }

    override fun clearSourceCache(sourceId: String) {
        if (sourceId == "youtube") reloadYoutubePlaybackAccount()
        val endpoint = pluginEndpoints[sourceId] ?: return
        pluginBackend.clearPlugin(sourceId, endpoint.pluginId)
    }

    override fun invalidateContentCaches() {
        reloadYoutubePlaybackAccount()
        musicHome.invalidate()
        mixedContinuations.clear()
        newPipeYoutubeContentBackend.resetTransientSessions()
        if (pluginBackendDelegate.isInitialized()) pluginBackend.invalidateContentCaches()
    }

    override fun removeSource(sourceId: String) {
        if (sourceId in officialPluginEndpoints) return
        val endpoint = pluginEndpoints.remove(sourceId) ?: return
        pluginBackend.clearPlugin(sourceId, endpoint.pluginId)
    }

    override fun purgePlugin(pluginId: String) {
        val aliases = pluginEndpoints.entries
            .filter { it.value.pluginId == pluginId }
            .map(Map.Entry<String, PluginEndpoint>::key)
        if (aliases.isEmpty()) {
            pluginBackend.clearPlugin(pluginId, pluginId)
        } else {
            aliases.forEach { alias ->
                pluginEndpoints.remove(alias)
                pluginBackend.clearPlugin(alias, pluginId)
            }
        }
    }

    override fun setPluginSettings(pluginId: String, settings: Map<String, String?>) {
        pluginBackend.setPluginSettings(pluginId, settings)
    }

    override suspend fun importUserData(
        sourceId: String,
        selection: EngineUserImportSelection,
        onProgress: (EngineUserImportProgress) -> Unit,
    ): EngineUserImportResult = withContext(Dispatchers.IO) {
        val endpoint = requireNotNull(pluginEndpoints[sourceId]) {
            "The selected source is not installed."
        }
        val result = pluginBackend.importUserData(
            sourceId = sourceId,
            endpoint = endpoint,
            selection = GrayjayUserImportSelection(
                subscriptions = selection.subscriptions,
                history = selection.history,
                playlists = selection.playlists,
                likedVideos = selection.likedVideos,
                knownSubscriptionUrls = selection.knownSubscriptionUrls,
                knownHistoryVideoUrls = selection.knownHistoryVideoUrls,
                knownPlaylistVideoUrls = selection.knownPlaylistVideoUrls,
            ),
        ) { progress ->
            onProgress(progress.toEngineProgress())
        }
        val historyTimestamps = orderedImportedHistoryTimestamps(
            remoteTimestamps = result.history.map { item ->
                item.playbackDate?.toInstant()?.toEpochMilli()
            },
            fallbackNow = System.currentTimeMillis(),
        )
        val historyVideos = result.history.mapIndexed { index, item ->
            item.toVideoUiModel(endpoint, appContext).copy(
                watchProgress = importedWatchProgress(
                    playbackTimeSeconds = item.playbackTimeSeconds,
                    durationSeconds = item.durationSeconds,
                ),
                lastWatchedAt = historyTimestamps[index],
            )
        }
        val likedVideoIds = result.playlists
            .filter { isYoutubeLikedPlaylistUrl(it.playlist.url) }
            .flatMapTo(mutableSetOf()) { playlist -> playlist.videos.map { it.url } }
        val playlistVideos = result.playlists
            .flatMap { it.videos }
            .distinctBy { it.url }
            .map { item ->
                item.toVideoUiModel(endpoint, appContext).copy(
                    isLiked = item.url in likedVideoIds,
                )
            }
        val allVideos = (historyVideos + playlistVideos)
            .groupBy(VideoUiModel::id)
            .map { (_, copies) ->
                copies.reduce { current, incoming ->
                    current.copy(
                        isLiked = current.isLiked || incoming.isLiked,
                        watchProgress = maxOf(current.watchProgress, incoming.watchProgress),
                        lastWatchedAt = maxOf(current.lastWatchedAt, incoming.lastWatchedAt),
                    )
                }
            }
        EngineUserImportResult(
            subscriptions = result.subscriptions.map { it.toChannelUiModel(appContext) },
            videos = allVideos,
            playlists = result.playlists.map { details ->
                details.playlist.toPlaylistUiModel(appContext).copy(
                    id = if (isYoutubeLikedPlaylistUrl(details.playlist.url)) com.futo.platformplayer.compose.data.YOUTUBE_LIKED_LOCAL_ID else "account:${details.playlist.url}",
                    title = if (isYoutubeLikedPlaylistUrl(details.playlist.url)) appContext.getString(R.string.liked_videos) else details.playlist.title,
                    videoIds = details.videos.map { it.url }.distinct(),
                    sourceId = "",
                    videoCount = details.videos.size,
                )
            },
            historyCount = historyVideos.size,
            warnings = result.warnings.map { friendlyBackendMessage(appContext, IllegalStateException(it), source = sourceId) }.distinct(),
        )
    }

    override suspend fun search(
        query: String,
        enabledSourceIds: Set<String>,
        corpus: SearchCorpus,
        type: SearchContentType,
        sourceFilters: Map<String, Map<String, List<String>>>,
    ): EngineSearchResult = withContext(Dispatchers.IO) {
        val grayjayType = when (type) {
            SearchContentType.Videos -> GrayjaySearchType.Videos
            SearchContentType.Creators -> GrayjaySearchType.Creators
            SearchContentType.Playlists -> GrayjaySearchType.Playlists
        }
        val useNewPipe = useNewPipeYoutubeBackend && "youtube" in enabledSourceIds
        val pluginSourceIds = if (useNewPipe) enabledSourceIds - "youtube" else enabledSourceIds
        val endpoints = pluginSourceIds.mapNotNull { sourceId ->
            pluginEndpoints[sourceId]?.let { sourceId to it }
        }.toMap()
        if (endpoints.isEmpty() && !useNewPipe) {
            val local = searchContent(query, enabledSourceIds, corpus)
            return@withContext when (type) {
                SearchContentType.Videos -> local.copy(channels = emptyList(), playlists = emptyList())
                SearchContentType.Creators -> local.copy(videos = emptyList(), playlists = emptyList())
                SearchContentType.Playlists -> local.copy(videos = emptyList(), channels = emptyList())
            }
        }

        val results = coroutineScope {
            listOfNotNull(
                async {
                    if (!useNewPipe) null else withYoutubeBackendFallback(
                        operation = "search",
                        newPipe = { newPipeYoutubeContentBackend.search(query, grayjayType) },
                        grayjay = {
                            val youtubeEndpoint = pluginEndpoints["youtube"]
                                ?: return@withYoutubeBackendFallback GrayjayPluginSearchResult()
                            pluginBackend.search(query, mapOf("youtube" to youtubeEndpoint), grayjayType)
                        },
                    )
                },
                async {
                    if (endpoints.isEmpty()) null else pluginBackend.search(
                        query = query,
                        enabledSources = endpoints,
                        type = grayjayType,
                        filtersBySource = sourceFilters,
                    )
                },
            ).awaitAll().filterNotNull()
        }
        mergeSearchResults(
            results = results,
            continuationId = registerMixedContinuation(
                MixedContinuationKind.Search,
                results.mapNotNull(GrayjayPluginSearchResult::continuationId),
            ),
        )
    }

    override suspend fun loadMoreSearch(continuationId: String): EngineSearchResult {
        val mixed = mixedContinuations[continuationId]
        if (mixed == null) {
            check(!continuationId.startsWith("mixed:")) { appContext.getString(R.string.results_page_expired) }
            val result = if (continuationId.startsWith("np:")) {
                newPipeYoutubeContentBackend.loadMoreSearch(continuationId)
            } else {
                pluginBackend.loadMoreSearch(continuationId)
            }
            return mergeSearchResults(listOf(result), result.continuationId)
        }
        check(mixed.kind == MixedContinuationKind.Search)
        val results = mixed.pages.next()
        val next = continuationId.takeIf { mixed.pages.hasMore }
        if (next == null) mixedContinuations.remove(continuationId)
        return mergeSearchResults(results, next)
    }

    private fun mergeSearchResults(
        results: List<GrayjayPluginSearchResult>,
        continuationId: String?,
    ) = EngineSearchResult(
        videos = interleaveBackendResults(results.map(GrayjayPluginSearchResult::videos))
            .distinctBy(GrayjaySearchItem::url)
            .map { it.toVideoUiModel(pluginEndpoints[it.sourceId], appContext) },
        channels = interleaveBackendResults(results.map(GrayjayPluginSearchResult::channels))
            .distinctBy(GrayjaySearchChannel::url)
            .map { it.toChannelUiModel(appContext) },
        playlists = interleaveBackendResults(results.map(GrayjayPluginSearchResult::playlists))
            .distinctBy(GrayjaySearchPlaylist::url)
            .map { it.toPlaylistUiModel(appContext) },
        continuationId = continuationId,
        hasMore = continuationId != null,
    )

    override suspend fun loadHome(
        feed: HomeFeedType,
        enabledSourceIds: Set<String>,
        followedChannels: List<ChannelUiModel>,
        onSubscriptionProgress: (completed: Int, total: Int) -> Unit,
        sourceFilters: Map<String, Map<String, List<String>>>,
        forceCompleteSubscriptions: Boolean,
        chartCategory: com.futo.platformplayer.backend.YoutubeChartCategory,
    ): EngineVideoPage {
        val subscriptionBased = feed == HomeFeedType.Subscriptions ||
            feed == HomeFeedType.Shorts
        // NewPipe exposes charts, not the signed-in Home. Never substitute charts for For You.
        val useNewPipe = (useNewPipeYoutubeBackend || feed == HomeFeedType.Trending) &&
            "youtube" in enabledSourceIds && feed != HomeFeedType.ForYou
        val pluginSourceIds = if (useNewPipe) enabledSourceIds - "youtube" else enabledSourceIds
        val endpoints = pluginSourceIds.mapNotNull { sourceId ->
            pluginEndpoints[sourceId]?.let { sourceId to it }
        }.toMap()
        if (endpoints.isEmpty() && !useNewPipe) return EngineVideoPage()
        val channelPartition = partitionSubscriptionChannels(useNewPipe, followedChannels)
        val youtubeChannels = channelPartition.newPipeChannels
        val pluginChannels = channelPartition.pluginChannels
        val pluginEndpointsForFeed = if (subscriptionBased) {
            val subscribedSourceIds = pluginChannels.mapTo(mutableSetOf(), ChannelUiModel::sourceId)
            endpoints.filterKeys(subscribedSourceIds::contains)
        } else {
            endpoints
        }
        val pages = coroutineScope {
            listOfNotNull(
                async {
                    if (!useNewPipe) null
                    else if (feed == HomeFeedType.Trending) {
                        // A chart failure must not silently become Home, Live, or Top Stories.
                        loadYoutubeChart(chartCategory, com.futo.platformplayer.compose.youtubeChartCountry(appContext))
                    } else withYoutubeBackendFallback(
                        operation = if (subscriptionBased) "subscriptions" else "home",
                        newPipe = {
                            if (subscriptionBased) {
                                newPipeYoutubeContentBackend.subscriptionFeed(
                                    requests = youtubeChannels.map {
                                        GrayjayChannelRequest(
                                            sourceId = it.sourceId,
                                            url = it.id,
                                            name = it.name,
                                            thumbnailUrl = it.thumbnailUrl,
                                        )
                                    },
                                    mode = if (forceCompleteSubscriptions) {
                                        YoutubeSubscriptionFetchMode.Complete
                                    } else {
                                        youtubeSubscriptionFetchMode
                                    },
                                    onProgress = onSubscriptionProgress,
                                    shortsOnly = feed == HomeFeedType.Shorts,
                                )
                            } else {
                                newPipeYoutubeContentBackend.loadLive()
                            }
                        },
                        grayjay = {
                            val youtubeEndpoint = pluginEndpoints["youtube"]
                                ?: return@withYoutubeBackendFallback GrayjayVideoPage()
                            if (subscriptionBased) {
                                pluginBackend.subscriptionFeed(
                                    channels = youtubeChannels.map {
                                        GrayjayChannelRequest(
                                            sourceId = it.sourceId,
                                            url = it.id,
                                            name = it.name,
                                            thumbnailUrl = it.thumbnailUrl,
                                        )
                                    },
                                    enabledSources = mapOf("youtube" to youtubeEndpoint),
                                    onProgress = onSubscriptionProgress,
                                    shortsOnly = feed == HomeFeedType.Shorts,
                                    forceComplete = forceCompleteSubscriptions,
                                )
                            } else {
                                pluginBackend.home(
                                    enabledSources = mapOf("youtube" to youtubeEndpoint),
                                    filtersBySource = sourceFilters,
                                )
                            }
                        },
                    )
                },
                async {
                    if (pluginEndpointsForFeed.isEmpty()) null
                    else if (subscriptionBased) {
                        pluginBackend.subscriptionFeed(
                            channels = pluginChannels.map {
                                GrayjayChannelRequest(
                                    sourceId = it.sourceId,
                                    url = it.id,
                                    name = it.name,
                                    thumbnailUrl = it.thumbnailUrl,
                                )
                            },
                            enabledSources = pluginEndpointsForFeed,
                            onProgress = if (useNewPipe) {
                                { _, _ -> }
                            } else {
                                onSubscriptionProgress
                            },
                            shortsOnly = feed == HomeFeedType.Shorts,
                            forceComplete = forceCompleteSubscriptions,
                        )
                    } else {
                        pluginBackend.home(
                            enabledSources = pluginEndpointsForFeed,
                            filtersBySource = if (feed == HomeFeedType.ForYou) sourceFilters - "youtube" else sourceFilters,
                        )
                    }
                },
            ).awaitAll().filterNotNull()
        }
        val continuationId = registerMixedContinuation(
            MixedContinuationKind.Home,
            pages.mapNotNull(GrayjayVideoPage::continuationId),
        )
        val merged = GrayjayVideoPage(
            videos = pages.flatMap(GrayjayVideoPage::videos),
            continuationId = continuationId,
            hasMore = continuationId != null,
        )
        return merged.toEngineVideoPage(feed)
    }

    private suspend fun loadYoutubeChart(category: com.futo.platformplayer.backend.YoutubeChartCategory, country: String): GrayjayVideoPage {
        val supportsPageFallback = category in setOf(com.futo.platformplayer.backend.YoutubeChartCategory.Music,
            com.futo.platformplayer.backend.YoutubeChartCategory.Trailers)
        val primary = try {
            val page = newPipeYoutubeContentBackend.loadChart(category, country)
            if (page.videos.isNotEmpty() || !supportsPageFallback) return page
            com.futo.platformplayer.backend.YoutubeChartUnavailableException(502, "NewPipe returned an empty chart")
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            if (!supportsPageFallback || error.boundedFailures().none {
                it is com.futo.platformplayer.backend.YoutubeChartUnavailableException && it.statusCode in setOf(401, 403)
            }) throw error
            error
        }
        val operation = "charts ${category.name} $country"
        BackendDiagnostics.fallback(operation, "NewPipe API", "official Charts page", primary, "attempt")
        return try {
            renderedYoutubeCharts.load(category, country).also {
                BackendDiagnostics.fallback(operation, "NewPipe API", "official Charts page", primary, "recovered")
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            primary.addSuppressed(error)
            BackendDiagnostics.fallback(operation, "NewPipe API", "official Charts page", primary, "failed")
            throw primary
        }
    }

    override suspend fun loadMoreHome(
        feed: HomeFeedType,
        continuationId: String,
    ): EngineVideoPage {
        val mixed = mixedContinuations[continuationId]
        if (mixed == null) {
            check(!continuationId.startsWith("mixed:")) { appContext.getString(R.string.results_page_expired) }
            val page = if (continuationId.startsWith("np:")) {
                newPipeYoutubeContentBackend.loadMoreVideos(continuationId)
            } else {
                pluginBackend.loadMoreVideos(continuationId)
            }
            return page.toEngineVideoPage(feed)
        }
        check(mixed.kind == MixedContinuationKind.Home)
        val pages = mixed.pages.next()
        val next = continuationId.takeIf { mixed.pages.hasMore }
        if (next == null) mixedContinuations.remove(continuationId)
        return GrayjayVideoPage(
            videos = pages.flatMap(GrayjayPluginSearchResult::videos),
            continuationId = next,
            hasMore = next != null,
        ).toEngineVideoPage(feed)
    }

    private suspend fun com.futo.platformplayer.backend.GrayjayVideoPage.toEngineVideoPage(
        feed: HomeFeedType,
    ): EngineVideoPage = withContext(Dispatchers.Default) {
        val items = videos
        val visibleItems = when (feed) {
            HomeFeedType.Subscriptions -> items
            HomeFeedType.ForYou -> items.filter { !it.isLive && (it.datetime?.toInstant()?.toEpochMilli() ?: 0L) <= System.currentTimeMillis() }
            HomeFeedType.Shorts -> items.filter { item ->
                item.sourceId.equals("youtube", ignoreCase = true) && item.isShort
            }
            HomeFeedType.Trending -> items // YouTube's chart rank is not a sort by total views.
            HomeFeedType.Live -> items.filter(GrayjaySearchItem::isLive)
        }
        EngineVideoPage(
            videos = visibleItems
                .distinctBy(GrayjaySearchItem::url)
                .map { it.toVideoUiModel(pluginEndpoints[it.sourceId], appContext) },
            continuationId = continuationId,
            hasMore = hasMore,
        )
    }

    override suspend fun suggestions(
        query: String,
        enabledSourceIds: Set<String>,
    ): List<String> {
        if (query.isBlank()) return emptyList()
        val useNewPipe = useNewPipeYoutubeBackend && "youtube" in enabledSourceIds
        val endpoints = (if (useNewPipe) enabledSourceIds - "youtube" else enabledSourceIds).mapNotNull { sourceId ->
            pluginEndpoints[sourceId]?.let { sourceId to it }
        }.toMap()
        return coroutineScope {
            listOfNotNull(
                async {
                    if (!useNewPipe) null else withYoutubeBackendFallback(
                        "suggestions",
                        newPipe = { newPipeYoutubeContentBackend.suggestions(query) },
                        grayjay = {
                            pluginEndpoints["youtube"]?.let {
                                pluginBackend.suggestions(query, mapOf("youtube" to it))
                            }.orEmpty()
                        },
                    )
                },
                async {
                    if (endpoints.isEmpty()) null else pluginBackend.suggestions(query, endpoints)
                },
            ).awaitAll().filterNotNull().flatten().distinct().take(20)
        }
    }

    override suspend fun loadChannel(channel: ChannelUiModel): EngineChannelDetails {
        val endpoint = pluginEndpoints[channel.sourceId]
            ?: error(appContext.getString(R.string.source_plugin_unavailable, channel.source))
        val details = if (channel.sourceId.equals("youtube", true) && useNewPipeYoutubeBackend) {
            withYoutubeBackendFallback(
                "channel",
                newPipe = { newPipeYoutubeContentBackend.loadChannel(channel.sourceId, channel.id) },
                grayjay = { pluginBackend.loadChannel(channel.sourceId, channel.id, endpoint) },
            )
        } else {
            pluginBackend.loadChannel(channel.sourceId, channel.id, endpoint)
        }
        return withContext(Dispatchers.Default) {
            details.toEngineChannelDetails(channel, endpoint, appContext)
        }
    }

    override suspend fun loadChannelPage(
        channel: ChannelUiModel,
        tab: ChannelContentTab,
        contentType: String?,
    ): EngineChannelPage {
        val endpoint = pluginEndpoints[channel.sourceId]
            ?: error(appContext.getString(R.string.source_plugin_unavailable, channel.source))
        val type = when (tab) {
            ChannelContentTab.Videos -> com.futo.platformplayer.api.media.models.ResultCapabilities.TYPE_VIDEOS
            ChannelContentTab.Shorts -> com.futo.platformplayer.api.media.models.ResultCapabilities.TYPE_SHORTS
            ChannelContentTab.Live -> contentType
                ?: com.futo.platformplayer.api.media.models.ResultCapabilities.TYPE_STREAMS
            ChannelContentTab.Playlists -> GrayjayPluginBackend.CHANNEL_PLAYLISTS_TYPE
            ChannelContentTab.Releases -> "RELEASES"
        }
        val page = if (channel.sourceId.equals("youtube", true) && useNewPipeYoutubeBackend) {
            withYoutubeBackendFallback(
                "channel tab",
                newPipe = { newPipeYoutubeContentBackend.loadChannelPage(channel.id, type) },
                grayjay = { pluginBackend.loadChannelPage(channel.sourceId, channel.id, endpoint, type) },
            )
        } else {
            pluginBackend.loadChannelPage(channel.sourceId, channel.id, endpoint, type)
        }
        return page.toEngineChannelPage(endpoint, appContext)
    }

    override suspend fun loadMoreChannel(continuationId: String): EngineChannelPage {
        val page = if (continuationId.startsWith("np:")) {
            newPipeYoutubeContentBackend.loadMoreChannelPage(continuationId)
        } else {
            pluginBackend.loadMoreChannelPage(continuationId)
        }
        // A valid pager continuation is allowed to end with an empty page. ConcurrentHashMap
        // rejects null keys, so never infer-and-index the source in one expression here. Items
        // on non-empty pages still carry their own source id and are converted with that endpoint.
        val pageSourceId = page.videos.firstOrNull()?.sourceId
            ?: page.playlists.firstOrNull()?.sourceId
        val endpoint = pageSourceId?.let(pluginEndpoints::get)
        return page.toEngineChannelPage(endpoint, appContext)
    }

    override suspend fun searchChannel(
        channel: ChannelUiModel,
        tab: ChannelContentTab,
        query: String,
        contentType: String?,
    ): EngineChannelPage? {
        if (query.isBlank() || tab.isPlaylistTab) return null
        val endpoint = pluginEndpoints[channel.sourceId]
            ?: error(appContext.getString(R.string.source_plugin_unavailable, channel.source))
        if (
            channel.sourceId.equals("youtube", ignoreCase = true) &&
            useNewPipeYoutubeBackend &&
            !youtubeChannelSearchFallbackNotified
        ) {
            // NewPipe Extractor does not expose a channel-scoped search endpoint. This is a
            // capability fallback (not a failed request), but it still starts the JS backend and
            // therefore must be visible to users who selected the NewPipe-only path.
            youtubeChannelSearchFallbackNotified = true
            BackendDiagnostics.fallback("channel search", "NewPipe", "Grayjay", null, "recovered")
            _backendNotices.tryEmit(EngineBackendNotice("channel search", null))
        }
        val type = when (tab) {
            ChannelContentTab.Videos ->
                com.futo.platformplayer.api.media.models.ResultCapabilities.TYPE_VIDEOS
            ChannelContentTab.Shorts ->
                com.futo.platformplayer.api.media.models.ResultCapabilities.TYPE_SHORTS
            ChannelContentTab.Live -> contentType
                ?: com.futo.platformplayer.api.media.models.ResultCapabilities.TYPE_STREAMS
            ChannelContentTab.Playlists, ChannelContentTab.Releases -> return null
        }
        return pluginBackend.searchChannelPage(
            sourceId = channel.sourceId,
            channelUrl = channel.id,
            endpoint = endpoint,
            query = query,
            type = type,
        )?.toEngineChannelPage(endpoint, appContext)
    }

    override suspend fun loadPlaylist(playlist: PlaylistUiModel): EnginePlaylistDetails {
        val endpoint = pluginEndpoints[playlist.sourceId]
            ?: error(appContext.getString(R.string.source_plugin_unavailable, playlist.sourceId))
        val details = if (playlist.sourceId.equals("youtube", true) && useNewPipeYoutubeBackend) {
            withYoutubeBackendFallback(
                "playlist",
                newPipe = { newPipeYoutubeContentBackend.loadPlaylist(playlist.sourceId, playlist.id) },
                grayjay = { pluginBackend.loadPlaylist(playlist.sourceId, playlist.id, endpoint) },
            )
        } else {
            pluginBackend.loadPlaylist(playlist.sourceId, playlist.id, endpoint)
        }
        return withContext(Dispatchers.Default) {
            details.toEnginePlaylistDetails(playlist, endpoint, appContext)
        }
    }

    override suspend fun routeUrl(
        url: String,
        enabledSourceIds: Set<String>,
    ): EngineUrlRoute? {
        val preferredSourceId = sourceIdHintForUrl(url)
        if (
            preferredSourceId == "youtube" &&
            "youtube" in enabledSourceIds &&
            useNewPipeYoutubeBackend
        ) {
            val route = withYoutubeBackendFallback(
                "URL routing",
                newPipe = { newPipeYoutubeContentBackend.routeUrl(url) },
                grayjay = {
                    pluginEndpoints["youtube"]?.let { endpoint ->
                        pluginBackend.routeUrl(url, mapOf("youtube" to endpoint))
                    }
                },
            ) ?: return null
            return EngineUrlRoute(
                url = url,
                sourceId = route.sourceId,
                kind = when (route.kind) {
                    GrayjayUrlKind.Video -> EngineUrlKind.Video
                    GrayjayUrlKind.Channel -> EngineUrlKind.Channel
                    GrayjayUrlKind.Playlist -> EngineUrlKind.Playlist
                },
            )
        }
        val orderedSourceIds = enabledSourceIds.sortedWith(
            compareBy<String> { it != preferredSourceId }.thenBy { it },
        )
        val enabledEndpoints = linkedMapOf<String, PluginEndpoint>()
        orderedSourceIds.forEach { sourceId ->
            pluginEndpoints[sourceId]?.let { enabledEndpoints[sourceId] = it }
        }
        val route = pluginBackend.routeUrl(url, enabledEndpoints) ?: return null
        return EngineUrlRoute(
            url = url,
            sourceId = route.sourceId,
            kind = when (route.kind) {
                GrayjayUrlKind.Video -> EngineUrlKind.Video
                GrayjayUrlKind.Channel -> EngineUrlKind.Channel
                GrayjayUrlKind.Playlist -> EngineUrlKind.Playlist
            },
        )
    }

    private suspend fun GrayjayChannelPage.toEngineChannelPage(
        endpoint: PluginEndpoint?,
        context: Context,
    ) = withContext(Dispatchers.Default) { EngineChannelPage(
        videos = videos.map { it.toVideoUiModel(endpoint ?: pluginEndpoints[it.sourceId], context) },
        playlists = playlists.map { it.toPlaylistUiModel(context) },
        continuationId = continuationId,
        hasMore = hasMore,
    ) }

    override suspend fun resolve(
        video: VideoUiModel,
        preferredAudioLanguage: String?,
        preferOriginalAudio: Boolean,
        priority: EngineResolvePriority,
    ): VideoUiModel {
        val routedVideo = repairLegacyVideoSource(video).let { repaired ->
            if (repaired.sourceId == video.sourceId) repaired else repaired.copy(
                sourceIconUrl = pluginEndpoints[repaired.sourceId]?.iconUrl.orEmpty(),
            )
        }
        if (routedVideo.playbackUrl.isNotBlank()) return routedVideo
        if (isSpotifyYoutubeBridgeTrack(routedVideo)) {
            return resolveSpotifyYoutubePlayback(
                video = routedVideo,
                preferredAudioLanguage = preferredAudioLanguage,
                preferOriginalAudio = preferOriginalAudio,
                priority = priority,
            )
        }
        val dualEnginePlayback = routedVideo.isYoutubeVideo() &&
            (priority.tracksPlaybackRecovery || useNewPipeYoutubeBackend)
        val source = if (dualEnginePlayback) {
            val resolved = resolveYoutubeWithFallback(
                video = routedVideo,
                preferredAudioLanguage = preferredAudioLanguage,
                preferOriginalAudio = preferOriginalAudio,
                backgroundMetadata = priority != EngineResolvePriority.UserPlayback,
                notifyUser = priority == EngineResolvePriority.UserPlayback,
            )
            if (priority.tracksPlaybackRecovery) {
                // Metadata hydration/downloads may resolve this same video concurrently with
                // playback. They must not replace its selected audio/resolver or reset retries.
                youtubeResolverByVideoId[routedVideo.id] = resolved.resolver
                youtubeResolveRequestByVideoId[routedVideo.id] = YoutubeResolveRequest(
                    video = routedVideo,
                    catalogVideo = null,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferOriginalAudio = preferOriginalAudio,
                )
                youtubeRuntimeFallbackAttempted.remove(routedVideo.id)
                if (priority == EngineResolvePriority.Prefetch) speculativePlaybackIds.add(routedVideo.id)
                else speculativePlaybackIds.remove(routedVideo.id)
            }
            Log.i(TAG, "Resolved YouTube playback with ${resolved.resolver.name}.")
            resolved.source
        } else {
            resolveWithGrayjayPlugin(
                video = routedVideo,
                preferredAudioLanguage = preferredAudioLanguage,
                preferOriginalAudio = preferOriginalAudio,
                backgroundMetadata = priority != EngineResolvePriority.UserPlayback,
            )
        }
        return routedVideo.withPlaybackSource(source)
    }

    private suspend fun resolveSpotifyYoutubePlayback(
        video: VideoUiModel,
        preferredAudioLanguage: String?,
        preferOriginalAudio: Boolean,
        priority: EngineResolvePriority,
    ): VideoUiModel {
        val catalogVideo = if (video.title.isBlank() || video.creator.equals("spotify", ignoreCase = true)) {
            video.withCatalogMetadata(resolveWithGrayjayPlugin(
                video = video,
                preferredAudioLanguage = preferredAudioLanguage,
                preferOriginalAudio = preferOriginalAudio,
                backgroundMetadata = true,
            ))
        } else video
        // A source-specific profile need not expose YouTube in its UI, but the audio
        // resolver still needs a lazily registered public endpoint for its alternate engine.
        val youtubeEndpoint = youtubePlaybackEndpoint()
        var selected: VideoUiModel? = null
        var lookupError: Exception? = null
        val order = youtubePlaybackResolverOrder(useNewPipeYoutubeBackend, authenticatedYoutube.hasSession())
        lookup@ for (query in spotifyYoutubeSearchQueries(catalogVideo)) {
            var primaryLookupError: Throwable? = null
            for ((index, resolver) in order.withIndex()) {
                try {
                    val search = when (resolver) {
                        YoutubePlaybackResolver.NewPipe -> newPipeYoutubeContentBackend.search(query, GrayjaySearchType.Videos)
                        YoutubePlaybackResolver.Grayjay -> authenticatedYoutube.request({ pluginBackend }) { backend -> backend.search(query,
                            mapOf("youtube" to requireNotNull(youtubeEndpoint) { "The YouTube source is unavailable." }),
                            GrayjaySearchType.Videos, background = priority != EngineResolvePriority.UserPlayback) }
                    }
                    selected = selectSpotifyYoutubeCandidate(catalogVideo,
                        search.videos.take(20).map { it.toVideoUiModel(youtubeEndpoint, appContext) })
                    if (selected != null) {
                        if (index > 0) BackendDiagnostics.fallback("music lookup", order.first().name, resolver.name, primaryLookupError, "recovered")
                        break@lookup
                    }
                    if (index == 0) BackendDiagnostics.fallback("music lookup", resolver.name, order[1].name, null, "attempt")
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) {
                    lookupError = error
                    Log.w(TAG, "Audio catalog lookup returned no usable match.", error)
                    if (index == 0) {
                        primaryLookupError = error
                        BackendDiagnostics.fallback("music lookup", resolver.name, order[1].name, error, "attempt")
                    } else BackendDiagnostics.fallback("music lookup", order.first().name, resolver.name, error, "failed")
                }
            }
        }
        val youtubeVideo = selected ?: throw IllegalStateException(
            appContext.getString(R.string.catalog_audio_not_found), lookupError)
        val resolved = resolveYoutubeWithFallback(
            video = youtubeVideo,
            preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio,
            backgroundMetadata = priority != EngineResolvePriority.UserPlayback,
            notifyUser = priority == EngineResolvePriority.UserPlayback,
        )
        if (priority.tracksPlaybackRecovery) {
            youtubeResolverByVideoId[catalogVideo.id] = resolved.resolver
            youtubeResolveRequestByVideoId[catalogVideo.id] = YoutubeResolveRequest(
                video = youtubeVideo,
                catalogVideo = catalogVideo,
                preferredAudioLanguage = preferredAudioLanguage,
                preferOriginalAudio = preferOriginalAudio,
            )
            youtubeRuntimeFallbackAttempted.remove(catalogVideo.id)
        }
        return catalogVideo.withCatalogPlaybackSource(resolved.source)
    }

    private suspend fun resolveYoutubeWithFallback(
        video: VideoUiModel,
        preferredAudioLanguage: String?,
        preferOriginalAudio: Boolean,
        forcedFirst: YoutubePlaybackResolver? = null,
        backgroundMetadata: Boolean = false,
        notifyUser: Boolean = false,
    ): ResolvedYoutubePlayback {
        val authenticated = authenticatedYoutube.hasSession()
        val order = forcedFirst?.let { first ->
            listOf(first, YoutubePlaybackResolver.entries.first { it != first })
        } ?: youtubePlaybackResolverOrder(preferNewPipeForYoutubePlayback, authenticated)
        val result = try { resolveYoutubePlaybackWithFallback(order, authenticated = authenticated,
            onFallback = { from, to, error -> BackendDiagnostics.fallback("playback", from.name, to.name, error, "attempt") }) { resolver ->
            resolveYoutubeWith(
                    resolver = resolver,
                    video = video,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferOriginalAudio = preferOriginalAudio,
                    backgroundMetadata = backgroundMetadata,
                ).also { source ->
                    check(source.videoUrl.isNotBlank() || !source.rawDashManifest.isNullOrBlank()) {
                        "${resolver.name} returned no playable YouTube stream."
                    }
                }
            } } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                BackendDiagnostics.fallback("playback", order.first().name, order.last().name, error, "failed")
                throw error
            }
        if (result.primaryError != null) {
            BackendDiagnostics.fallback("playback", order.first().name, result.resolver.name, result.primaryError, "recovered")
            Log.w(
                TAG,
                "YouTube ${order.first().name} resolver failed; " +
                    "continuing with ${result.resolver.name}.",
                result.primaryError,
            )
            if (notifyUser) _backendNotices.tryEmit(EngineBackendNotice("playback", null,
                order.first().name, result.resolver.name))
        }
        return ResolvedYoutubePlayback(result.value, result.resolver)
    }

    private suspend fun resolveYoutubeWith(
        resolver: YoutubePlaybackResolver,
        video: VideoUiModel,
        preferredAudioLanguage: String?,
        preferOriginalAudio: Boolean,
        backgroundMetadata: Boolean = false,
    ): GrayjayPlaybackSource = when (resolver) {
        YoutubePlaybackResolver.Grayjay -> resolveWithGrayjayPlugin(
            video = video,
            preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio,
            backgroundMetadata = backgroundMetadata,
        )
        YoutubePlaybackResolver.NewPipe -> newPipeYoutubeBackend.resolve(
            contentUrl = video.contentUrl.ifBlank { video.id },
            preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio,
        )
    }

    private suspend fun resolveWithGrayjayPlugin(
        video: VideoUiModel,
        preferredAudioLanguage: String?,
        preferOriginalAudio: Boolean,
        backgroundMetadata: Boolean,
    ): GrayjayPlaybackSource {
        val endpoint = (if (video.sourceId == "youtube") youtubePlaybackEndpoint() else pluginEndpoints[video.sourceId])
            ?: error(appContext.getString(R.string.source_plugin_unavailable, video.sourceId))
        val resolve: suspend (GrayjayPluginBackend) -> GrayjayPlaybackSource = { backend -> backend.resolve(
            sourceId = video.sourceId,
            contentUrl = video.contentUrl.ifBlank { video.id },
            endpoint = endpoint,
            preferredAudioLanguage = preferredAudioLanguage,
            preferOriginalAudio = preferOriginalAudio,
            backgroundMetadata = backgroundMetadata,
        ) }
        return if (video.sourceId == "youtube") authenticatedYoutube.request({ pluginBackend }, resolve) else resolve(pluginBackend)
    }

    private fun youtubePlaybackEndpoint(): PluginEndpoint? {
        pluginEndpoints["youtube"]?.let { return it }
        sourceCatalog.load(emptyList()).firstOrNull { it.id == "youtube" }?.let { registerSources(listOf(it)) }
        return pluginEndpoints["youtube"]
    }

    private fun VideoUiModel.withPlaybackSource(source: GrayjayPlaybackSource): VideoUiModel =
        copy(
            title = resolvedVideoTitle(
                feedTitle = title,
                sourceTitle = source.title,
                sourceId = sourceId,
                preferOriginal = preferOriginalVideoTitles,
            ),
            creator = source.author.ifBlank { creator },
            metadata = buildString {
                if (source.viewCount > 0) {
                    append(appContext.getString(R.string.views_count_compact, formatCount(source.viewCount)))
                }
                formatRelativeDate(source.datetime, appContext.resources.configuration.locales[0]).takeIf(String::isNotBlank)?.let {
                    if (isNotEmpty()) append(" • ")
                    append(it)
                }
            }.ifBlank { metadata },
            duration = if (source.isLive) {
                appContext.getString(R.string.live)
            } else {
                formatDuration(source.durationSeconds).ifBlank { duration }
            },
            viewCount = source.viewCount.takeIf { it > 0L } ?: viewCount,
            publishedAtMs = source.datetime?.toInstant()?.toEpochMilli()
                ?.takeIf { it > 0L } ?: publishedAtMs,
            isLive = source.isLive,
            isDrmProtected = source.isDrmProtected,
            drmLicenseUri = source.drmLicenseUri.orEmpty(),
            drmLicenseRequestExecutor = source.drmLicenseRequestExecutor,
            playbackTracker = source.playbackTracker,
            playbackAudioOnly = source.isAudioOnly,
            playbackHasMuxedAudio = source.videoHasMuxedAudio,
            playbackUrl = source.videoUrl,
            playbackStreamKeys = emptyList(),
            audioStreamKeys = emptyList(),
            playbackMimeType = when (source.streamType) {
                GrayjayStreamType.Hls -> MimeTypes.APPLICATION_M3U8
                GrayjayStreamType.Dash -> MimeTypes.APPLICATION_MPD
                GrayjayStreamType.Progressive -> ""
            },
            playbackManifest = source.rawDashManifest.orEmpty(),
            audioUrl = source.audioUrl.orEmpty(),
            audioRequestHeaders = source.audioRequestHeaders,
            audioDataSourceFactory = source.audioDataSourceFactory,
            audioDownloadUrl = source.audioDownloadUrl.orEmpty(),
            audioDownloadMimeType = when (source.audioDownloadStreamType) {
                GrayjayStreamType.Hls -> MimeTypes.APPLICATION_M3U8
                GrayjayStreamType.Dash -> MimeTypes.APPLICATION_MPD
                GrayjayStreamType.Progressive, null -> ""
            },
            audioDownloadManifest = source.audioDownloadRawDashManifest.orEmpty(),
            audioDownloadRequestHeaders = source.audioDownloadRequestHeaders,
            audioDownloadDataSourceFactory = source.audioDownloadDataSourceFactory,
            playbackRequestHeaders = source.requestHeaders,
            playbackDataSourceFactory = source.dataSourceFactory,
            contentUrl = source.contentUrl,
            thumbnailUrl = source.thumbnailUrl.orEmpty().ifBlank { thumbnailUrl },
            description = source.description,
            isMusic = source.isMusic ?: isMusic,
            shareUrl = source.shareUrl,
            authorUrl = source.authorUrl.ifBlank { authorUrl },
            authorThumbnailUrl = source.authorThumbnailUrl.orEmpty().ifBlank { authorThumbnailUrl },
            authorSubscriberCount = source.authorSubscribers,
            likeCount = source.likeCount,
            dislikeCount = source.dislikeCount,
            subtitleTracks = source.subtitles.map { subtitle ->
                SubtitleUiModel(
                    name = subtitle.name,
                    language = subtitle.language,
                    uri = subtitle.uri,
                    mimeType = subtitle.mimeType,
                )
            },
            qualityVariants = source.videoVariants.map { variant ->
                VideoQualityUiModel(
                    height = variant.height,
                    playbackUrl = variant.videoUrl,
                    playbackMimeType = when (variant.streamType) {
                        GrayjayStreamType.Hls -> MimeTypes.APPLICATION_M3U8
                        GrayjayStreamType.Dash -> MimeTypes.APPLICATION_MPD
                        GrayjayStreamType.Progressive -> ""
                    },
                    playbackRequestHeaders = variant.requestHeaders,
                    playbackManifest = variant.rawDashManifest.orEmpty(),
                    playbackDataSourceFactory = variant.dataSourceFactory,
                )
            },
            audioQualityVariants = source.audioVariants.map { variant ->
                AudioQualityUiModel(
                    bitrate = variant.bitrate,
                    name = variant.name,
                    language = variant.language,
                    isOriginal = variant.isOriginal,
                    isPriority = variant.isPriority,
                    playbackUrl = variant.audioUrl,
                    playbackMimeType = when (variant.streamType) {
                        GrayjayStreamType.Hls -> MimeTypes.APPLICATION_M3U8
                        GrayjayStreamType.Dash -> MimeTypes.APPLICATION_MPD
                        GrayjayStreamType.Progressive -> ""
                    },
                    playbackRequestHeaders = variant.requestHeaders,
                    playbackManifest = variant.rawDashManifest.orEmpty(),
                    playbackDataSourceFactory = variant.dataSourceFactory,
                )
            },
            audioLanguages = source.audioLanguages.map { language ->
                AudioLanguageUiModel(
                    language = language.language,
                    name = language.name,
                    isOriginal = language.isOriginal,
                )
            },
            resolvedAudioLanguage = source.selectedAudioLanguage,
            resolvedAudioIsOriginal = source.selectedAudioIsOriginal,
            storyboard = source.storyboard?.toUiModel(),
        )

    private fun VideoUiModel.withCatalogPlaybackSource(source: GrayjayPlaybackSource): VideoUiModel {
        val catalog = this
        return withPlaybackSource(source).copy(
            title = catalog.title,
            creator = catalog.creator,
            metadata = catalog.metadata,
            duration = catalog.duration.ifBlank { formatDuration(source.durationSeconds) },
            viewCount = catalog.viewCount,
            publishedAtMs = catalog.publishedAtMs,
            sourceId = catalog.sourceId,
            contentUrl = catalog.contentUrl,
            shareUrl = catalog.shareUrl.ifBlank { catalog.contentUrl },
            authorUrl = catalog.authorUrl,
            authorThumbnailUrl = catalog.authorThumbnailUrl,
            thumbnailUrl = catalog.thumbnailUrl.ifBlank { source.thumbnailUrl.orEmpty() },
            description = catalog.description,
            isMusic = true,
        ).preferMusicAudioSource()
    }

    private fun VideoUiModel.withCatalogMetadata(source: GrayjayPlaybackSource): VideoUiModel = copy(
        title = source.title.ifBlank { title },
        creator = source.author.ifBlank { creator },
        duration = formatDuration(source.durationSeconds).ifBlank { duration },
        thumbnailUrl = source.thumbnailUrl.orEmpty().ifBlank { thumbnailUrl },
        description = source.description.ifBlank { description },
        authorUrl = source.authorUrl.ifBlank { authorUrl },
        authorThumbnailUrl = source.authorThumbnailUrl.orEmpty().ifBlank { authorThumbnailUrl },
        authorSubscriberCount = source.authorSubscribers ?: authorSubscriberCount,
        isMusic = true,
    )

    private data class ResolvedYoutubePlayback(
        val source: GrayjayPlaybackSource,
        val resolver: YoutubePlaybackResolver,
    )

    private data class YoutubeResolveRequest(
        val video: VideoUiModel,
        val catalogVideo: VideoUiModel?,
        val preferredAudioLanguage: String?,
        val preferOriginalAudio: Boolean,
    )

    private data class PreparedYoutubeFallback(val videoId: String, val resolver: YoutubePlaybackResolver,
        val request: YoutubeResolveRequest, val source: kotlinx.coroutines.Deferred<GrayjayPlaybackSource>)

    private fun VideoUiModel.isYoutubeVideo(): Boolean =
        sourceId.equals("youtube", ignoreCase = true) &&
            isYoutubeContentReference(contentUrl.ifBlank { id })

    private fun VideoUiModel.isYoutubeBackedPlayback(): Boolean =
        isYoutubeVideo() || youtubeResolverByVideoId.containsKey(id)

    override fun configureVideoTitleLanguage(preferOriginal: Boolean, languageTag: String) {
        if (preferOriginalVideoTitles != preferOriginal || pluginVideoTitleLanguageTag != languageTag) reloadYoutubePlaybackAccount()
        preferOriginalVideoTitles = preferOriginal
        pluginVideoTitleLanguageTag = languageTag
        if (pluginBackendDelegate.isInitialized()) {
            pluginBackend.configureVideoTitleLanguage(preferOriginal, languageTag)
        }
        newPipeYoutubeBackend.configureLanguage(languageTag)
    }

    override fun configureYoutubePlaybackEngine(preferNewPipe: Boolean) {
        preferNewPipeForYoutubePlayback = preferNewPipe
    }

    override fun configureYoutubeBackend(
        useNewPipe: Boolean,
        subscriptionFetchMode: YoutubeSubscriptionFetchMode,
    ) {
        val backendChanged = useNewPipeYoutubeBackend != useNewPipe
        val fetchModeChanged = youtubeSubscriptionFetchMode != subscriptionFetchMode
        if (backendChanged || fetchModeChanged) {
            mixedContinuations.clear()
            newPipeYoutubeContentBackend.resetTransientSessions()
            if (pluginBackendDelegate.isInitialized()) {
                pluginBackend.resetTransientSessions()
            }
        }
        useNewPipeYoutubeBackend = useNewPipe
        if (backendChanged) youtubeChannelSearchFallbackNotified = false
        preferNewPipeForYoutubePlayback = useNewPipe
        youtubeSubscriptionFetchMode = subscriptionFetchMode
    }

    override suspend fun loadStoryboard(video: VideoUiModel, forceRefresh: Boolean): StoryboardUiModel? {
        if (video.isYoutubeVideo() && useNewPipeYoutubeBackend) {
            if (!forceRefresh) video.storyboard?.let { return it }
            val contentUrl = video.pluginContentUrlOrNull() ?: return null
            return newPipeYoutubeBackend.loadStoryboard(contentUrl, forceRefresh)?.toUiModel()
        }
        val endpoint = pluginEndpoints[video.sourceId] ?: return null
        val contentUrl = video.pluginContentUrlOrNull() ?: return null
        return pluginBackend.loadStoryboard(
            sourceId = video.sourceId,
            contentUrl = contentUrl,
            endpoint = endpoint,
            forceRefresh = forceRefresh,
        )?.toUiModel()
    }

    override suspend fun loadExtras(video: VideoUiModel): EngineVideoExtras {
        val endpoint = pluginEndpoints[video.sourceId] ?: return EngineVideoExtras()
        val contentUrl = video.pluginContentUrlOrNull() ?: return EngineVideoExtras()
        val extras = if (video.isYoutubeVideo() && useNewPipeYoutubeBackend) {
            withYoutubeBackendFallback(
                "video information",
                newPipe = { newPipeYoutubeContentBackend.loadExtras(contentUrl) },
                grayjay = { pluginBackend.loadExtras(video.sourceId, contentUrl, endpoint) },
            )
        } else {
            pluginBackend.loadExtras(video.sourceId, contentUrl, endpoint)
        }
        return EngineVideoExtras(
            recommendations = extras.recommendations.map { item ->
                item.toVideoUiModel(pluginEndpoints[item.sourceId], appContext)
            },
            comments = extras.comments.map { comment ->
                VideoCommentUiModel(
                    id = comment.id,
                    author = comment.author,
                    authorThumbnailUrl = comment.authorThumbnailUrl.orEmpty(),
                    message = comment.message,
                    age = comment.age,
                    likeCount = comment.likeCount,
                    replyCount = comment.replyCount,
                )
            },
            recommendationsAvailable = extras.recommendationsAvailable,
            commentsAvailable = extras.commentsAvailable,
            recommendationContinuationId = extras.recommendationContinuationId,
            commentsContinuationId = extras.commentsContinuationId,
            hasMoreRecommendations = extras.hasMoreRecommendations,
            hasMoreComments = extras.hasMoreComments,
        )
    }

    override suspend fun loadMoreRecommendations(continuationId: String): EngineVideoPage {
        val page = if (continuationId.startsWith("np:")) {
            newPipeYoutubeContentBackend.loadMoreVideos(continuationId)
        } else {
            pluginBackend.loadMoreRecommendations(continuationId)
        }
        return EngineVideoPage(
            videos = page.videos.map { it.toVideoUiModel(pluginEndpoints[it.sourceId], appContext) },
            continuationId = page.continuationId,
            hasMore = page.hasMore,
        )
    }

    override suspend fun loadMoreComments(continuationId: String): EngineCommentPage {
        val page = if (continuationId.startsWith("np:")) {
            newPipeYoutubeContentBackend.loadMoreComments(continuationId)
        } else {
            pluginBackend.loadMoreComments(continuationId)
        }
        return EngineCommentPage(
            comments = page.comments.map { it.toVideoCommentUiModel() },
            continuationId = page.continuationId,
            hasMore = page.hasMore,
        )
    }

    override suspend fun loadCommentReplies(commentId: String): EngineCommentPage {
        val page = if (commentId.startsWith("np-comment:")) {
            newPipeYoutubeContentBackend.loadCommentReplies(commentId)
        } else {
            pluginBackend.loadCommentReplies(commentId)
        }
        return EngineCommentPage(
            comments = page.comments.map { it.toVideoCommentUiModel() },
            continuationId = page.continuationId,
            hasMore = page.hasMore,
        )
    }

    @UnstableApi
    override fun open(
        videos: List<VideoUiModel>,
        currentVideoId: String,
        playWhenReady: Boolean,
    ) {
        youtubeFallbackGeneration++
        youtubeFallbackVideoId = null
        youtubeRuntimeFallbackJob?.cancel()
        youtubeRuntimeFallbackJob = null
        playbackRecoveryGuard.reset()
        resetConnectivityRecovery()
        val playableVideos = videos.filter {
            it.playbackUrl.isNotBlank() || it.playbackManifest.isNotBlank()
        }
        val nextPluginDataSources = playableVideos.pluginDataSourceFactories()
        val currentIndex = playableVideos.indexOfFirst { it.id == currentVideoId }
        if (currentIndex == -1) {
            activePluginDataSources.filterNot(prefetchedPluginDataSources::contains).forEach(JSHttpDataSource.Factory::closeExecutors)
            activePluginDataSources = emptySet()
            audioSpectrumAnalyzer.setEnabled(false)
            queueIds = listOf(currentVideoId)
            openedVideos = emptyList()
            activeQualityVariantHeight = null
            activeQualityVariantVideoId = null
            lastError = friendlyBackendMessage(appContext, IllegalStateException("No playable media returned"))
            PlaybackNotificationService.dismiss(appContext, exoPlayer)
            exoPlayer.clearMediaItems()
            syncPlayback(currentVideoId)
            return
        }

        queueQuality = qualityPolicy()
        val initialQuality = queueQuality.forItem(playableVideos[currentIndex])
        val initialHeight = initialQuality.takeIf { it > 0 } ?: AUTOMATIC_VIDEO_HEIGHT
        appliedQualityPolicy = initialQuality
        val automaticVariantHeights = playableVideos.map {
            it.nearestQualityVariantHeight(queueQuality.forItem(it).takeIf { h -> h > 0 } ?: AUTOMATIC_VIDEO_HEIGHT)
        }
        // Parsing a plugin-provided manifest can fail synchronously. Keep the previous
        // player/source ownership intact until the replacement is fully constructed.
        val mediaSources = playableVideos.mapIndexed { index, video ->
            video.buildMediaSource(automaticVariantHeights[index])
        }
        activePluginDataSources
            .filterNot(nextPluginDataSources::contains)
            .filterNot(prefetchedPluginDataSources::contains)
            .forEach(JSHttpDataSource.Factory::closeExecutors)
        activePluginDataSources = nextPluginDataSources
        queueIds = playableVideos.map(VideoUiModel::id)
        openedVideos = playableVideos
        updateAudioSpectrumAnalysis(currentVideoId)
        activeQualityVariantHeight = automaticVariantHeights[currentIndex]
        activeQualityVariantVideoId = currentVideoId.takeIf {
            activeQualityVariantHeight != null
        }
        lastError = null
        captionsEnabled = false
        selectedSubtitleLanguage = null
        selectedSubtitleTrackIndex = null
        audioLanguageAutomatic = true
        selectedAudioLanguage = playableVideos[currentIndex].resolvedAudioLanguage
        selectedVideoQuality = initialQuality.takeIf { it > 0 }
        val trackParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearVideoSizeConstraints()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, musicPlaybackMode || playableVideos[currentIndex].sourceId.equals("spotify", true))
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        trackParameters.setMaxVideoSize(Int.MAX_VALUE,
            playbackVideoHeightTarget(playableVideos[currentIndex].sourceId, initialHeight, musicPlaybackMode))
        if (selectedAudioLanguage.isNullOrBlank()) {
            trackParameters.setPreferredAudioLanguages()
        } else {
            trackParameters.setPreferredAudioLanguages(requireNotNull(selectedAudioLanguage))
        }
        exoPlayer.trackSelectionParameters = trackParameters.build()
        exoPlayer.shuffleModeEnabled = false
        exoPlayer.playWhenReady = false
        exoPlayer.setMediaSources(mediaSources, currentIndex, 0L)
        freshLoadPending = true
        exoPlayer.prepare()
        requestHostedPlayback(playWhenReady)
        syncPlayback(currentVideoId)
    }

    override fun replaceCurrent(video: VideoUiModel, positionMs: Long, playWhenReady: Boolean) {
        resetConnectivityRecovery()
        val currentIndex = exoPlayer.currentMediaItemIndex.takeIf { it >= 0 }
            ?: openedVideos.indexOfFirst { it.id == video.id }.takeIf { it >= 0 }
            ?: return
        if (openedVideos.getOrNull(currentIndex)?.id != video.id) return

        val updated = openedVideos.toMutableList().apply { this[currentIndex] = video }
        val nextPluginDataSources = updated.pluginDataSourceFactories()
        val targetHeight = selectedVideoQuality ?: AUTOMATIC_VIDEO_HEIGHT
        val mediaSources = updated.map { queuedVideo ->
            queuedVideo.buildMediaSource(queuedVideo.nearestQualityVariantHeight(queueHeight(queuedVideo, targetHeight)))
        }
        lastError = null
        activePluginDataSources
            .filterNot(nextPluginDataSources::contains)
            .filterNot(prefetchedPluginDataSources::contains)
            .forEach(JSHttpDataSource.Factory::closeExecutors)
        openedVideos = updated
        activePluginDataSources = nextPluginDataSources
        selectedAudioLanguage = video.resolvedAudioLanguage
        exoPlayer.setMediaSources(
            mediaSources,
            currentIndex,
            positionMs.coerceAtLeast(0L),
        )
        freshLoadPending = true
        exoPlayer.prepare()
        exoPlayer.playWhenReady = playWhenReady
        PlaybackNotificationService.refresh(appContext, exoPlayer)
        syncPlayback(video.id)
    }

    @UnstableApi
    override fun appendToQueue(videos: List<VideoUiModel>, orderedVideoIds: List<String>) {
        if (exoPlayer.mediaItemCount == 0) return
        val existingIds = openedVideos.mapTo(mutableSetOf(), VideoUiModel::id)
        val additions = videos.filter {
            (it.playbackUrl.isNotBlank() || it.playbackManifest.isNotBlank()) &&
                existingIds.add(it.id)
        }
        if (additions.isEmpty()) return

        val targetHeight = selectedVideoQuality ?: AUTOMATIC_VIDEO_HEIGHT
        val mediaSources = additions.map { video ->
            video.buildMediaSource(video.nearestQualityVariantHeight(queueHeight(video, targetHeight)))
        }
        activePluginDataSources = activePluginDataSources + additions.pluginDataSourceFactories()
        additions.forEachIndexed { additionIndex, video ->
            val index = queueInsertionIndex(queueIds, orderedVideoIds, video.id)
            openedVideos = openedVideos.toMutableList().apply { add(index, video) }
            queueIds = queueIds.toMutableList().apply { add(index, video.id) }
            exoPlayer.addMediaSource(
                index, mediaSources[additionIndex],
            )
        }
        syncPlayback()
        // Playlist entries are appended lazily. Explicitly reattach the foreground notification
        // after the timeline changes so Media3 cannot leave only the MediaSession/AVRCP controls
        // alive while the visible notification disappears.
        PlaybackNotificationService.refresh(appContext, exoPlayer)
    }

    override fun reorderPreparedQueue(orderedVideoIds: List<String>) {
        val current = exoPlayer.currentMediaItem?.mediaId ?: return
        val from = orderedVideoIds.indexOf(current)
        if (from < 0) return
        val known = queueIds.toSet()
        val retained = orderedVideoIds.drop(from).takeWhile(known::contains).distinct()
        if (retained.firstOrNull() != current) return
        for (index in queueIds.indices.reversed()) {
            if (queueIds[index] !in retained) {
                exoPlayer.removeMediaItem(index)
                queueIds = queueIds.toMutableList().apply { removeAt(index) }
                openedVideos = openedVideos.toMutableList().apply { removeAt(index) }
            }
        }
        retained.forEachIndexed { target, id ->
            val index = queueIds.indexOf(id)
            if (index != target && index >= 0) {
                exoPlayer.moveMediaItem(index, target)
                queueIds = queueIds.toMutableList().apply { add(target, removeAt(index)) }
                openedVideos = openedVideos.toMutableList().apply { add(target, removeAt(index)) }
            }
        }
        syncPlayback()
    }

    override fun moveQueueItemNext(videoId: String) {
        val fromIndex = queueIds.indexOf(videoId)
        val currentIndex = exoPlayer.currentMediaItemIndex
        if (fromIndex < 0 || currentIndex < 0 || fromIndex == currentIndex) return
        val targetIndex = (if (fromIndex < currentIndex) currentIndex else currentIndex + 1)
            .coerceAtMost(queueIds.lastIndex)
        if (fromIndex == targetIndex) return
        exoPlayer.moveMediaItem(fromIndex, targetIndex)
        queueIds = queueIds.toMutableList().apply {
            add(targetIndex, removeAt(fromIndex))
        }
        openedVideos = openedVideos.toMutableList().apply {
            add(targetIndex, removeAt(fromIndex))
        }
        syncPlayback()
    }

    private fun VideoUiModel.nearestQualityVariantHeight(targetHeight: Int): Int? =
        qualityVariants.minWithOrNull(
            compareBy<VideoQualityUiModel> { kotlin.math.abs(it.height - playbackVideoHeightTarget(sourceId, targetHeight, musicPlaybackMode)) }
                .thenBy(VideoQualityUiModel::height),
        )?.height

    override fun retainPrefetchedPlaybackSources(videos: List<VideoUiModel>) {
        val retained = videos.pluginDataSourceFactories()
        prefetchedPluginDataSources.filterNot(retained::contains).filterNot(activePluginDataSources::contains)
            .forEach(JSHttpDataSource.Factory::closeExecutors)
        prefetchedPluginDataSources = retained
        val retainedIds = (videos + openedVideos).mapTo(HashSet()) { it.id }
        speculativePlaybackIds.toList().filterNot(retainedIds::contains).forEach { id ->
            speculativePlaybackIds.remove(id)
            youtubeResolverByVideoId.remove(id)
            youtubeResolveRequestByVideoId.remove(id)
            youtubeRuntimeFallbackAttempted.remove(id)
        }
    }

    private fun List<VideoUiModel>.pluginDataSourceFactories(): Set<JSHttpDataSource.Factory> = (
        mapNotNull { it.playbackDataSourceFactory?.withoutShortsPrefixCache() as? JSHttpDataSource.Factory } +
            mapNotNull { it.audioDataSourceFactory?.withoutShortsPrefixCache() as? JSHttpDataSource.Factory } +
            mapNotNull { it.audioDownloadDataSourceFactory?.withoutShortsPrefixCache() as? JSHttpDataSource.Factory } +
            flatMap { video ->
                video.qualityVariants.mapNotNull {
                    it.playbackDataSourceFactory?.withoutShortsPrefixCache() as? JSHttpDataSource.Factory
                }
            } +
            flatMap { video ->
                video.audioQualityVariants.mapNotNull {
                    it.playbackDataSourceFactory?.withoutShortsPrefixCache() as? JSHttpDataSource.Factory
                }
            }
        ).toSet()

    private fun VideoUiModel.buildMediaSource(qualityHeight: Int? = null): MediaSource {
        val variant = qualityHeight?.let { selectedHeight ->
            qualityVariants.firstOrNull { it.height == selectedHeight }
        }
        val video = if (variant == null) this else copy(
            playbackUrl = variant.playbackUrl,
            playbackMimeType = variant.playbackMimeType,
            playbackManifest = variant.playbackManifest,
            playbackRequestHeaders = variant.playbackRequestHeaders
                .ifEmpty { playbackRequestHeaders },
            playbackDataSourceFactory = variant.playbackDataSourceFactory,
        )
        val liveLabel = appContext.getString(R.string.live)
        val creatorMetadata = if (video.isLive) {
            listOf(liveLabel, video.creator).filter(String::isNotBlank).joinToString(" • ")
        } else {
            video.creator
        }
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(video.title)
            // Some older AVRCP head units read DISPLAY_TITLE instead of TITLE.
            .setDisplayTitle(video.title)
            .setSubtitle(creatorMetadata)
            .setDescription(
                if (video.isLive) appContext.getString(R.string.live_radio)
                else video.sourceName.ifBlank { video.sourceId },
            )
            .setArtist(creatorMetadata)
            .setAlbumArtist(video.creator)
            .setAlbumTitle(video.playlistNames.firstOrNull() ?: video.sourceName.ifBlank { video.sourceId })
            .setStation(video.title.takeIf { video.isLive })
            .setGenre(appContext.getString(R.string.live_radio).takeIf { video.isLive })
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(
                when {
                    video.isLive && video.playbackAudioOnly -> MediaMetadata.MEDIA_TYPE_RADIO_STATION
                    video.playbackAudioOnly || video.isMusic == true -> MediaMetadata.MEDIA_TYPE_MUSIC
                    else -> MediaMetadata.MEDIA_TYPE_VIDEO
                },
            )
            .setArtworkUri(
                video.thumbnailUrl
                    .takeIf {
                        it.isWebUrl() ||
                            it.startsWith("file:///android_asset/") ||
                            it.startsWith("android.resource://")
                    }
                    ?.let(Uri::parse),
            )
            .build()
        val mediaItem = MediaItem.Builder()
            .setMediaId(video.id)
            .setUri(video.playbackUrl)
            .setMimeType(video.playbackMimeType.takeIf(String::isNotBlank))
            .setStreamKeys(video.playbackStreamKeys)
            .setMediaMetadata(mediaMetadata)
            .apply {
                if (video.isLive) {
                    setLiveConfiguration(MediaItem.LiveConfiguration.Builder().build())
                }
            }
            .build()
        val streamHosts = STREAM_URL_REGEX.findAll(
            sequenceOf(video.playbackUrl, video.audioUrl, video.playbackManifest).joinToString("\n"),
        ).mapNotNull { match -> Uri.parse(match.value).host }.toSet()
        Log.i(
            TAG,
            "Preparing ${if (video.playbackManifest.isBlank()) "URL" else "raw DASH"} stream " +
                "with hosts=${streamHosts.joinToString()}",
        )
        val factory = video.mediaSourceFactory()
        val videoSource = if (video.playbackManifest.isNotBlank()) {
            val baseUri = Uri.parse(video.playbackUrl.ifBlank { video.contentUrl })
            val manifest = DashManifestParser().parse(
                baseUri,
                ByteArrayInputStream(video.playbackManifest.toByteArray()),
            )
            video.dashMediaSourceFactory().createMediaSource(manifest, mediaItem)
        } else if (video.playbackDataSourceFactory?.withoutShortsPrefixCache() is NewPipeYoutubeHttpDataSource.Factory &&
            androidx.media3.common.util.Util.inferContentTypeForUriAndMimeType(Uri.parse(video.playbackUrl),
                video.playbackMimeType.takeIf(String::isNotBlank)) == C.CONTENT_TYPE_OTHER) {
            ProgressiveMediaSource.Factory(video.dataSourceFactory())
                .setLoadErrorHandlingPolicy(YoutubePlaybackLoadErrorPolicy())
                // NewPipe uses 64 KiB instead of Media3's much larger default so LoadControl is
                // consulted frequently and a progressive YouTube connection cannot consume the
                // short initial buffer and then sit idle before requesting more data.
                .setContinueLoadingCheckIntervalBytes(64 * 1024)
                .createMediaSource(mediaItem)
        } else {
            factory.createMediaSource(mediaItem)
        }
        val sources = buildList {
            add(videoSource)
            if (video.audioUrl.isNotBlank()) {
                val audioManifest = video.audioDownloadManifest.takeIf {
                    video.audioDownloadUrl == video.audioUrl
                }.orEmpty()
                val audioMimeType = video.audioDownloadMimeType.takeIf {
                    audioManifest.isNotBlank()
                }.orEmpty()
                val audioVideo = video.copy(
                    playbackUrl = video.audioUrl,
                    playbackMimeType = audioMimeType,
                    playbackManifest = audioManifest,
                    audioUrl = "",
                    audioDownloadUrl = "",
                    audioDownloadMimeType = "",
                    audioDownloadManifest = "",
                    playbackCacheNamespace = video.audioCacheNamespace,
                    audioCacheNamespace = "",
                    playbackStreamKeys = video.audioStreamKeys,
                    audioStreamKeys = emptyList(),
                    playbackRequestHeaders = video.audioRequestHeaders,
                    playbackDataSourceFactory = video.audioDataSourceFactory,
                    subtitleTracks = emptyList(),
                    qualityVariants = emptyList(),
                    audioQualityVariants = emptyList(),
                )
                add(audioVideo.buildMediaSource())
            }
            video.subtitleTracks.forEach { subtitle ->
                val configuration = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.uri))
                    .setMimeType(subtitle.mimeType.ifBlank { MimeTypes.TEXT_VTT })
                    .setLanguage(subtitle.language)
                    .setLabel(subtitle.name)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                add(
                    SingleSampleMediaSource.Factory(video.subtitleDataSourceFactory(subtitle))
                        .createMediaSource(configuration, C.TIME_UNSET),
                )
            }
        }
        return if (sources.size == 1) sources.first() else {
            // Grayjay attaches external captions as independent single-sample sources. Doing the
            // same is essential for generated/raw DASH, whose directly constructed DashMediaSource
            // does not consume MediaItem.subtitleConfigurations.
            MergingMediaSource(true, *sources.toTypedArray())
        }
    }

    private fun VideoUiModel.subtitleDataSourceFactory(subtitle: SubtitleUiModel): DataSource.Factory {
        if (playbackFromDownload && subtitle.cacheNamespace.isNotBlank()) {
            return downloadStore.offlinePlayback(subtitle.cacheNamespace)
        }
        val httpFactory = DefaultHttpDataSource.Factory().setUserAgent(SUBTITLE_USER_AGENT)
        if (subtitle.requestHeaders.isNotEmpty()) {
            httpFactory.setDefaultRequestProperties(subtitle.requestHeaders)
        }
        return DefaultDataSource.Factory(appContext, httpFactory)
    }

    private fun VideoUiModel.mediaSourceFactory(): DefaultMediaSourceFactory {
        return DefaultMediaSourceFactory(dataSourceFactory()).also { factory ->
            if (isYoutubeBackedPlayback() && !playbackFromDownload) factory.setLoadErrorHandlingPolicy(YoutubePlaybackLoadErrorPolicy())
            if (drmLicenseUri.isNotBlank()) {
                factory.setDrmSessionManagerProvider { createDrmSessionManager() }
            }
        }
    }

    private fun VideoUiModel.dashMediaSourceFactory(): DashMediaSource.Factory {
        return DashMediaSource.Factory(dataSourceFactory()).also { factory ->
            if (isYoutubeBackedPlayback() && !playbackFromDownload) factory.setLoadErrorHandlingPolicy(YoutubePlaybackLoadErrorPolicy())
            if (drmLicenseUri.isNotBlank()) {
                factory.setDrmSessionManagerProvider { createDrmSessionManager() }
            }
        }
    }

    private fun VideoUiModel.createDrmSessionManager(): DrmSessionManager {
        val baseCallback = HttpMediaDrmCallback(drmLicenseUri, httpDataSourceFactory())
        val callback = drmLicenseRequestExecutor?.let { executor ->
            PluginMediaDrmCallback(baseCallback, executor, drmLicenseUri)
        } ?: baseCallback
        return DefaultDrmSessionManager.Builder()
            .setMultiSession(true)
            .build(callback)
    }

    private fun VideoUiModel.dataSourceFactory(): DataSource.Factory {
        // Several long-running radio endpoints use an HTTP entry URL which
        // immediately redirects to an HTTPS CDN. Media3 deliberately rejects
        // cross-protocol redirects unless the client opts in, while browsers
        // and the legacy Grayjay HTTP stack follow these redirects normally.
        val upstream = DefaultDataSource.Factory(appContext, httpDataSourceFactory())
        // Match Grayjay's VideoLocal invariant: only a descriptor reconstructed from a
        // completed download is an offline source. Failed and in-progress downloads must
        // never put the player's ordinary network stream behind the permanent download
        // cache, otherwise a partial DASH representation eventually reaches Media3's
        // PlaceholderDataSource.
        return if (playbackFromDownload) {
            downloadStore.offlinePlayback(playbackCacheNamespace)
        } else upstream
    }

    private fun VideoUiModel.httpDataSourceFactory(): HttpDataSource.Factory {
        val factory = playbackDataSourceFactory
            ?: DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        if (playbackRequestHeaders.isNotEmpty()) {
            factory.setDefaultRequestProperties(playbackRequestHeaders)
        }
        return factory
    }

    private fun idleNeedsPreparation(): Boolean =
        exoPlayer.playbackState == Player.STATE_IDLE && !connectivityRecoveryPending &&
            youtubeRuntimeFallbackJob?.isActive != true

    override fun togglePlayback() {
        if (exoPlayer.mediaItemCount == 0) return
        if (idleNeedsPreparation() || exoPlayer.playbackState == Player.STATE_ENDED || !exoPlayer.playWhenReady) resumePlayback()
        else pausePlayback()
        syncPlayback()
    }

    override fun pausePlayback() {
        playStartGeneration++
        exoPlayer.pause()
        syncPlayback()
    }

    override fun resumePlayback() {
        if (exoPlayer.mediaItemCount == 0) return
        if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekToDefaultPosition()
        requestHostedPlayback(true)
    }

    override fun currentPlaybackVideo(): VideoUiModel? =
        openedVideos.firstOrNull { it.id == exoPlayer.currentMediaItem?.mediaId }

    private fun requestHostedPlayback(playWhenReady: Boolean) {
        val generation = ++playStartGeneration
        PlaybackNotificationService.show(appContext, exoPlayer, playbackMediaSession(), ::closePlayback,
            artworkHeaders = { uri -> openedVideos.firstOrNull { it.thumbnailUrl == uri }?.thumbnailRequestHeaders.orEmpty() },
            onReady = {
                if (generation == playStartGeneration && exoPlayer.mediaItemCount > 0) {
                    if (playWhenReady) {
                        if (idleNeedsPreparation()) {
                            // prepare() retains the current index and position (including a seek
                            // made after STOP). Reopening the queue would start at zero instead.
                            freshLoadPending = true
                            lastError = null
                            exoPlayer.prepare()
                        }
                        if (generation == playStartGeneration) exoPlayer.play()
                    }
                    syncPlayback()
                }
            },
            onUnavailable = {
                if (generation == playStartGeneration) {
                    exoPlayer.pause()
                    lastError = appContext.getString(R.string.playback_notification_unavailable)
                    syncPlayback()
                }
            })
    }

    private companion object {
        const val TAG = "AndroidGrayjayEngine"
        // Official Grayjay maps its default/automatic preferred quality to a 1280x720 target.
        // Treating automatic as "unbounded" made raw plugin sources start at 3K/4K instead.
        const val AUTOMATIC_VIDEO_HEIGHT = 720
        const val INITIAL_LOAD_STALL_TIMEOUT_MS = 12_000L
        const val REBUFFER_STALL_TIMEOUT_MS = 6_000L
        const val GIVE_UP_STALL_TIMEOUT_MS = 30_000L
        const val CLOSE_NOTIFICATION_ACTION =
            "com.futo.platformplayer.compose.action.CLOSE_PLAYBACK"
        const val SUBTITLE_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; rv:91.0) Gecko/20100101 Firefox/91.0"
        val STREAM_URL_REGEX = Regex("https?://[^\\s<\\\"]+")
    }

    override fun skipToNext() {
        if (!exoPlayer.hasNextMediaItem()) return
        exoPlayer.seekToNextMediaItem()
        exoPlayer.play()
        syncPlayback()
    }

    override fun skipToPrevious() {
        if (exoPlayer.currentPosition > 5_000L || !exoPlayer.hasPreviousMediaItem()) {
            exoPlayer.seekTo(0L)
        } else {
            exoPlayer.seekToPreviousMediaItem()
        }
        exoPlayer.play()
        syncPlayback()
    }

    override fun seekBy(deltaMs: Long) {
        if (exoPlayer.mediaItemCount == 0) return
        val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0 }
        exoPlayer.seekTo(clampedSeekPosition(exoPlayer.currentPosition, deltaMs, duration))
        syncPlayback()
    }

    override fun seekToFraction(fraction: Float) {
        if (!fraction.isFinite()) return
        val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
        exoPlayer.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
        syncPlayback()
    }

    override fun setPlaybackSpeed(speed: Float) {
        exoPlayer.setPlaybackSpeed(normalizedPlaybackSpeed(speed))
        syncPlayback()
    }

    override fun setOtherAudioDucking(enabled: Boolean, volumePercent: Int) {
        otherAudioDuckingController.configure(enabled, volumePercent)
    }

    override fun setAudioNormalizationTarget(targetLufs: Int) {
        if (targetLufs == -32 || targetLufs == -14) loudnessProcessor.targetLufs = targetLufs
    }

    override fun setAudioNormalizationEnabled(enabled: Boolean) {
        if (loudnessProcessor.enabled == enabled) return
        loudnessProcessor.enabled = enabled
        // A processor's active chain is chosen when the decoder configures the sink, not on
        // every buffer. Reprepare the same queue/position so disabling truly removes the DSP.
        if (exoPlayer.playbackState == Player.STATE_READY || exoPlayer.playbackState == Player.STATE_BUFFERING) {
            val index = exoPlayer.currentMediaItemIndex
            val position = exoPlayer.currentPosition.coerceAtLeast(0L)
            val playWhenReady = exoPlayer.playWhenReady
            exoPlayer.stop()
            exoPlayer.seekTo(index, position)
            freshLoadPending = true
            exoPlayer.prepare()
            exoPlayer.playWhenReady = playWhenReady
        }
    }

    override fun setMusicPlaybackMode(enabled: Boolean) { musicPlaybackMode = enabled }

    override fun setVoiceListeningVolume(owner: String, percent: Int?) {
        otherAudioDuckingController.setVoiceVolume(owner, percent)
    }

    override fun setVideoQuality(height: Int?) {
        val requestedHeight = height?.takeIf { it > 0 }
        val currentVideoId = exoPlayer.currentMediaItem?.mediaId
        val currentVideoIndex = openedVideos.indexOfFirst { it.id == currentVideoId }
        val targetHeight = playbackVideoHeightTarget(openedVideos.getOrNull(currentVideoIndex)?.sourceId.orEmpty(), requestedHeight ?: AUTOMATIC_VIDEO_HEIGHT, musicPlaybackMode)
        val nextVariantHeight = currentVideoIndex
            .takeIf { it >= 0 }
            ?.let { openedVideos[it].nearestQualityVariantHeight(targetHeight) }
        val hasPluginVariant = nextVariantHeight != null

        val nextVariantVideoId = currentVideoId.takeIf { nextVariantHeight != null }
        if (
            (activeQualityVariantHeight != nextVariantHeight ||
                activeQualityVariantVideoId != nextVariantVideoId) &&
            currentVideoIndex >= 0
        ) {
            val currentPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
            val shouldPlay = exoPlayer.playWhenReady
            val sources = openedVideos.map { video ->
                video.buildMediaSource(video.nearestQualityVariantHeight(if ((requestedHeight ?: 0) == appliedQualityPolicy) queueQuality.forItem(video).takeIf { it > 0 } ?: AUTOMATIC_VIDEO_HEIGHT else targetHeight))
            }
            // Do not advertise the new quality or destroy the previous source until every
            // manifest has parsed successfully. The caller can report a rejected selection.
            activeQualityVariantHeight = nextVariantHeight
            activeQualityVariantVideoId = nextVariantVideoId
            lastError = null
            exoPlayer.setMediaSources(sources, currentVideoIndex, currentPosition)
            freshLoadPending = true
            exoPlayer.prepare()
            exoPlayer.playWhenReady = shouldPlay
        } else {
            activeQualityVariantHeight = nextVariantHeight
            activeQualityVariantVideoId = nextVariantVideoId
        }

        selectedVideoQuality = requestedHeight?.let { targetHeight }

        Log.i(
            TAG,
            "Video quality ${requestedHeight?.let { "${it}p" } ?: "automatic (${AUTOMATIC_VIDEO_HEIGHT}p target)"}" +
                (nextVariantHeight?.let { " selected plugin rendition ${it}p" } ?: " using adaptive constraints"),
        )

        val parameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, musicPlaybackMode || openedVideos.getOrNull(currentVideoIndex)?.sourceId?.equals("spotify", true) == true)
        if (hasPluginVariant && !musicPlaybackMode && openedVideos.getOrNull(currentVideoIndex)?.sourceId?.equals("spotify", true) != true) {
            parameters.clearVideoSizeConstraints()
        } else {
            parameters.setMaxVideoSize(Int.MAX_VALUE, targetHeight)
        }
        exoPlayer.trackSelectionParameters = parameters.build()
        syncPlayback()
    }

    override fun setAudioLanguage(language: String?) {
        audioLanguageAutomatic = language == null
        val currentVideo = openedVideos.firstOrNull {
            it.id == exoPlayer.currentMediaItem?.mediaId
        }
        selectedAudioLanguage = language ?: currentVideo?.resolvedAudioLanguage
        applyAudioLanguageTrackPreference(
            language = selectedAudioLanguage,
            explicitOverride = language != null,
        )
        syncPlayback()
    }

    private fun applyAudioLanguageTrackPreference(
        language: String?,
        explicitOverride: Boolean,
    ) {
        val parameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        if (language.isNullOrBlank()) {
            parameters.setPreferredAudioLanguages()
        } else {
            parameters.setPreferredAudioLanguages(language)
            if (explicitOverride) exoPlayer.currentTracks.groups
                .asSequence()
                .filter { it.type == C.TRACK_TYPE_AUDIO }
                .flatMap { group ->
                    (0 until group.length).asSequence().map { trackIndex -> group to trackIndex }
                }
                .firstOrNull { (group, trackIndex) ->
                    group.getTrackFormat(trackIndex).language.equals(language, ignoreCase = true)
                }
                ?.let { (group, trackIndex) ->
                    parameters.setOverrideForType(
                        TrackSelectionOverride(group.mediaTrackGroup, trackIndex),
                    )
                }
        }
        exoPlayer.trackSelectionParameters = parameters.build()
    }

    override fun setCaptionsEnabled(enabled: Boolean) {
        if (enabled) {
            val preferredIndex = selectedSubtitleTrackIndex ?: 0
            setSubtitleTrack(preferredIndex)
        } else {
            setSubtitleTrack(null)
        }
    }

    override fun setSubtitleLanguage(language: String?) {
        if (language == null) {
            setSubtitleTrack(null)
            return
        }
        val currentVideo = openedVideos.firstOrNull { it.id == exoPlayer.currentMediaItem?.mediaId }
        val matchingIndex = currentVideo?.subtitleTracks
            ?.indexOfFirst { it.language.equals(language, ignoreCase = true) }
            ?.takeIf { it >= 0 }
        if (matchingIndex != null) {
            setSubtitleTrack(matchingIndex)
            return
        }
        captionsEnabled = true
        selectedSubtitleLanguage = language
        selectedSubtitleTrackIndex = null
        val parameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        parameters.setPreferredTextLanguage(language)
        exoPlayer.trackSelectionParameters = parameters.build()
        syncPlayback()
    }

    override fun setSubtitleTrack(index: Int?) {
        val currentVideo = openedVideos.firstOrNull { it.id == exoPlayer.currentMediaItem?.mediaId }
        val subtitle = index?.let { currentVideo?.subtitleTracks?.getOrNull(it) }
        captionsEnabled = subtitle != null
        selectedSubtitleLanguage = subtitle?.language
        selectedSubtitleTrackIndex = index.takeIf { subtitle != null }

        val parameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitle == null)
        if (subtitle != null) {
            subtitle.language?.let(parameters::setPreferredTextLanguage)
            val matchingTrack = exoPlayer.currentTracks.groups
                .asSequence()
                .filter { it.type == C.TRACK_TYPE_TEXT }
                .flatMap { group ->
                    (0 until group.length).asSequence().map { trackIndex -> group to trackIndex }
                }
                .firstOrNull { (group, trackIndex) ->
                    val format = group.getTrackFormat(trackIndex)
                    (format.label == subtitle.name || subtitle.name.isBlank()) &&
                        (subtitle.language == null ||
                            format.language.equals(subtitle.language, ignoreCase = true))
                }
            matchingTrack?.let { (group, trackIndex) ->
                parameters.setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, trackIndex),
                )
            }
        }
        exoPlayer.trackSelectionParameters = parameters.build()
        syncPlayback()
    }

    override fun retryPlayback() {
        resetConnectivityRecovery()
        lastError = null
        freshLoadPending = true
        exoPlayer.prepare()
        exoPlayer.play()
        syncPlayback()
    }

    override fun closePlayback() {
        playStartGeneration++
        youtubeFallbackGeneration++
        youtubeFallbackVideoId = null
        resetConnectivityRecovery()
        PlaybackNotificationService.dismiss(appContext, exoPlayer)
        youtubeRuntimeFallbackJob?.cancel()
        youtubeRuntimeFallbackJob = null
        youtubeResolverByVideoId.clear()
        youtubeResolveRequestByVideoId.clear()
        youtubeRuntimeFallbackAttempted.clear()
        speculativePlaybackIds.clear()
        concludePlaybackTracker()
        audioSpectrumAnalyzer.setEnabled(false)
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        activeMediaSession?.release(); activeMediaSession = null
        (activePluginDataSources + prefetchedPluginDataSources).forEach(JSHttpDataSource.Factory::closeExecutors)
        prefetchedPluginDataSources = emptySet()
        activePluginDataSources = emptySet()
        queueIds = emptyList()
        openedVideos = emptyList()
        activeQualityVariantHeight = null
        activeQualityVariantVideoId = null
        lastError = null
        captionsEnabled = false
        selectedSubtitleLanguage = null
        selectedSubtitleTrackIndex = null
        selectedAudioLanguage = null
        audioLanguageAutomatic = true
        selectedVideoQuality = null
        latestAudioSpectrum = emptyList()
        _playback.value = EnginePlaybackState()
    }

    override fun refreshProgress() = syncPlayback()

    override fun release() {
        mixedContinuations.clear()
        paginationScope.cancel()
        playStartGeneration++
        youtubeFallbackGeneration++
        youtubeFallbackVideoId = null
        PlaybackNotificationService.dismiss(appContext, exoPlayer)
        resetConnectivityRecovery()
        connectivityRecoveryScope.cancel()
        networkMonitor.close()
        youtubeRuntimeFallbackJob?.cancel()
        youtubeFallbackScope.cancel()
        val tracker = activePlaybackTracker
        activePlaybackTracker = null
        activePlaybackTrackerVideoId = null
        playbackTrackerUpdateJob?.cancel()
        otherAudioDuckingController.release()
        audioSpectrumAnalyzer.setEnabled(false)
        (activePluginDataSources + prefetchedPluginDataSources).forEach(JSHttpDataSource.Factory::closeExecutors)
        prefetchedPluginDataSources = emptySet()
        activePluginDataSources = emptySet()
        activeMediaSession?.release(); activeMediaSession = null
        mediaArtworkLoader.close()
        exoPlayer.release()
        // JSClient.disable() waits for the V8 busy lock. A plugin callback or manifest generator
        // can legitimately hold it for many seconds, so teardown must never run in
        // ViewModel.onCleared()/Activity destruction on the main thread. Android previously
        // reported this as a PcLinkService ANR because that service start was queued behind the
        // blocked Activity teardown.
        playbackTrackerScope.launch {
            try {
                tracker?.let { activeTracker ->
                    runCatching(activeTracker::onConcluded)
                        .onFailure { Log.w(TAG, "Could not conclude plugin playback tracker.", it) }
                }
                // Check inside the teardown worker too: a request that was already unwinding can
                // finish lazy backend initialization just after release() was entered.
                if (pluginBackendDelegate.isInitialized()) {
                    runCatching { pluginBackend.release() }
                        .onFailure { Log.w(TAG, "Could not release the JS plugin backend.", it) }
                }
                if (authenticatedYoutubeDelegate.isInitialized()) authenticatedYoutube.release()
            } finally {
                playbackTrackerScope.cancel()
            }
        }
    }

    private fun switchPlaybackTracker(video: VideoUiModel?) {
        if (activePlaybackTrackerVideoId == video?.id) return
        concludePlaybackTracker()
        val tracker = video?.playbackTracker ?: return
        activePlaybackTrackerVideoId = video.id
        activePlaybackTracker = tracker
        // ExoPlayer is bound to the main looper. Read its state before entering the IO tracker
        // scope; Crunchyroll uses onInit to register the active stream and this used to fail with
        // "Player is accessed on the wrong thread", leaving the server-side session unmanaged.
        val initialPositionSeconds = exoPlayer.currentPosition.coerceAtLeast(0L) / 1_000.0
        playbackTrackerUpdateJob = playbackTrackerScope.launch {
            runCatching { tracker.onInit(initialPositionSeconds) }
                .onFailure { Log.w(TAG, "Could not initialize playback tracker for ${video.id}.", it) }
        }
    }

    private fun concludePlaybackTracker() {
        val tracker = activePlaybackTracker ?: return
        activePlaybackTracker = null
        activePlaybackTrackerVideoId = null
        playbackTrackerUpdateJob?.cancel()
        playbackTrackerUpdateJob = playbackTrackerScope.launch {
            runCatching(tracker::onConcluded)
                .onFailure { Log.w(TAG, "Could not conclude plugin playback tracker.", it) }
        }
    }

    private fun updatePlaybackTrackerProgress(positionMs: Long, isPlaying: Boolean) {
        val tracker = activePlaybackTracker ?: return
        if (playbackTrackerUpdateJob?.isActive == true || !tracker.shouldUpdate()) return
        playbackTrackerUpdateJob = playbackTrackerScope.launch {
            runCatching { tracker.onProgress(positionMs.coerceAtLeast(0L) / 1_000.0, isPlaying) }
                .onFailure { Log.w(TAG, "Could not update plugin playback tracker.", it) }
        }
    }

    override fun setAudioVisualizationVisible(visible: Boolean) {
        audioVisualizationVisible = visible
        updateAudioSpectrumAnalysis(exoPlayer.currentMediaItem?.mediaId)
    }

    private fun updateAudioSpectrumAnalysis(videoId: String?) {
        val audioOnly = openedVideos.firstOrNull { it.id == videoId }?.playbackAudioOnly == true
        audioSpectrumAnalyzer.setEnabled(audioOnly && audioVisualizationVisible)
    }

    private fun syncPlayback(fallbackVideoId: String? = null) {
        val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        val qualityTracks = exoPlayer.currentTracks.groups
            .asSequence()
            .filter { it.type == C.TRACK_TYPE_VIDEO }
            .flatMap { group ->
                (0 until group.length).asSequence().map { index ->
                    group.getTrackFormat(index).height to group.isTrackSelected(index)
                }
            }
            .filter { (height, _) -> height > 0 }
            .toList()
        val currentVideoId = exoPlayer.currentMediaItem?.mediaId ?: fallbackVideoId
        val currentVideo = openedVideos.firstOrNull { it.id == currentVideoId }
        updatePlaybackTrackerProgress(exoPlayer.currentPosition, exoPlayer.isPlaying)
        val mediaTrackLanguages = exoPlayer.currentTracks.groups
            .asSequence()
            .filter { it.type == C.TRACK_TYPE_AUDIO }
            .flatMap { group ->
                (0 until group.length).asSequence().map { index ->
                    group.getTrackFormat(index).language to group.isTrackSelected(index)
                }
            }
            .filter { (language, _) -> !language.isNullOrBlank() }
            .toList()
        val availableAudioLanguages = (
            currentVideo?.audioLanguages.orEmpty().map(AudioLanguageUiModel::language) +
                mediaTrackLanguages.mapNotNull { it.first }
            )
            .distinctBy { it.lowercase() }
        val activeTrackLanguage = mediaTrackLanguages.firstOrNull { it.second }?.first
        if (audioLanguageAutomatic) {
            selectedAudioLanguage = currentVideo?.resolvedAudioLanguage ?: activeTrackLanguage
        }
        val pluginQualities = openedVideos
            .firstOrNull { it.id == currentVideoId }
            ?.qualityVariants
            .orEmpty()
            .map(VideoQualityUiModel::height)
        val availableQualities = (qualityTracks.map(Pair<Int, Boolean>::first) + pluginQualities)
            .distinct()
            .sortedDescending()
        val currentHeight = activeQualityVariantHeight
            .takeIf { activeQualityVariantVideoId == currentVideoId }
            ?: qualityTracks
            .filter(Pair<Int, Boolean>::second)
            .maxOfOrNull(Pair<Int, Boolean>::first)
        val videoSize = exoPlayer.videoSize
        val quarterTurn = videoSize.unappliedRotationDegrees.mod(180) != 0
        val currentVideoWidth = (if (quarterTurn) videoSize.height else videoSize.width)
            .takeIf { it > 0 }
        val currentVideoHeight = (if (quarterTurn) videoSize.width else videoSize.height)
            .takeIf { it > 0 }
        _playback.value = EnginePlaybackState(
            currentVideoId = currentVideoId,
            queueVideoIds = queueIds,
            isPlaying = exoPlayer.playWhenReady && !idleNeedsPreparation() && exoPlayer.playbackState != Player.STATE_ENDED,
            isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING ||
                connectivityRecoveryPending || (currentVideoId != null && currentVideoId == youtubeFallbackVideoId && !exoPlayer.isPlaying),
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            bufferedPercentage = exoPlayer.bufferedPercentage.coerceIn(0, 100),
            playbackSpeed = exoPlayer.playbackParameters.speed,
            captionsEnabled = captionsEnabled,
            availableVideoQualities = availableQualities,
            selectedVideoQuality = selectedVideoQuality,
            currentVideoWidth = currentVideoWidth,
            currentVideoHeight = currentVideoHeight ?: currentHeight,
            selectedSubtitleLanguage = selectedSubtitleLanguage,
            selectedSubtitleTrackIndex = selectedSubtitleTrackIndex,
            availableAudioLanguages = availableAudioLanguages,
            selectedAudioLanguage = selectedAudioLanguage,
            audioLanguageAutomatic = audioLanguageAutomatic,
            errorMessage = lastError,
            audioSpectrum = latestAudioSpectrum,
        )
    }
}

private fun com.futo.platformplayer.backend.GrayjayStoryboard.toUiModel() = StoryboardUiModel(
    levels = levels.map { level ->
        StoryboardLevelUiModel(
            width = level.width,
            height = level.height,
            frameCount = level.frameCount,
            columns = level.columns,
            rows = level.rows,
            intervalMs = level.intervalMs,
            sheetUrlTemplate = level.sheetUrlTemplate,
            sheetUrls = level.sheetUrls,
        )
    },
)

internal fun <T> interleaveBackendResults(results: List<List<T>>): List<T> {
    val largest = results.maxOfOrNull(List<T>::size) ?: return emptyList()
    return buildList(results.sumOf(List<T>::size)) {
        repeat(largest) { index ->
            results.forEach { source -> source.getOrNull(index)?.let(::add) }
        }
    }
}

private fun GrayjaySearchItem.toVideoUiModel(endpoint: PluginEndpoint?, context: Context) = VideoUiModel(
    id = url,
    title = title,
    creator = authorName,
    metadata = buildString {
        if (viewCount > 0) {
            append(context.getString(R.string.views_count_compact, formatCount(viewCount)))
        }
        formatRelativeDate(datetime, context.resources.configuration.locales[0]).takeIf(String::isNotBlank)?.let {
            if (isNotEmpty()) append(" • ")
            append(it)
        }
    },
    duration = if (isLive) context.getString(R.string.live) else formatDuration(durationSeconds),
    viewCount = viewCount,
    publishedAtMs = datetime?.toInstant()?.toEpochMilli() ?: 0L,
    scheduledStartAtMs = (datetime?.toInstant()?.toEpochMilli() ?: 0L).takeIf { it > System.currentTimeMillis() } ?: 0L,
    channelId = authorUrl,
    sourceId = sourceId,
    isLive = isLive,
    isShort = isShort,
    contentUrl = url,
    shareUrl = url,
    authorUrl = authorUrl,
    authorThumbnailUrl = authorThumbnailUrl.orEmpty(),
    thumbnailUrl = thumbnailUrl.orEmpty(),
    thumbnailRequestHeaders = endpoint?.imageRequestHeaders.orEmpty(),
    sourceName = sourceId.toDisplayName(),
    sourceIconUrl = endpoint?.iconUrl.orEmpty(),
)

private fun GrayjaySearchChannel.toChannelUiModel(context: Context) = ChannelUiModel(
    id = url.ifBlank { id },
    name = name,
    sourceId = sourceId,
    source = sourceId.toDisplayName(),
    unreadCount = 0,
    followerCount = subscribers?.let { count ->
        context.resources.getQuantityString(
            R.plurals.followers_count,
            count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            formatCount(count),
        )
    } ?: context.getString(R.string.creator),
    description = "",
    thumbnailUrl = thumbnailUrl.orEmpty(),
)

private fun GrayjayChannelDetails.toEngineChannelDetails(
    fallback: ChannelUiModel,
    endpoint: PluginEndpoint,
    context: Context,
) = EngineChannelDetails(
    channel = fallback.copy(
        id = fallback.id,
        name = name.ifBlank { fallback.name },
        followerCount = subscribers
            .takeIf { it >= 0 }
            ?.let(::formatCount)
            ?.let { formatted ->
                context.resources.getQuantityString(
                    R.plurals.followers_count,
                    subscribers.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    formatted,
                )
            }
            ?: fallback.followerCount,
        description = description.orEmpty().ifBlank { fallback.description },
        thumbnailUrl = thumbnailUrl.orEmpty().ifBlank { fallback.thumbnailUrl },
        bannerUrl = bannerUrl.orEmpty().ifBlank { fallback.bannerUrl },
        links = links.ifEmpty { fallback.links },
    ),
    videos = videos.map { it.toVideoUiModel(endpoint, context) },
    continuationId = continuationId,
    hasMore = hasMore,
    supportsShorts = supportsShorts,
    supportsPlaylists = supportsPlaylists,
    supportsReleases = supportsReleases,
    liveContentType = liveContentType,
    supportsPopularSort = supportsPopularSort,
)

private fun GrayjayPlaylistDetails.toEnginePlaylistDetails(
    fallback: PlaylistUiModel,
    endpoint: PluginEndpoint,
    context: Context,
) = EnginePlaylistDetails(
    playlist = playlist.toPlaylistUiModel(context).copy(
        id = fallback.id,
        title = playlist.title.ifBlank { fallback.title },
        description = playlist.toPlaylistUiModel(context).description
            .ifBlank { fallback.description },
        sourceId = fallback.sourceId,
        thumbnailUrl = playlist.thumbnailUrl.orEmpty().ifBlank { fallback.thumbnailUrl },
        videoCount = playlist.videoCount.takeIf { it >= 0 } ?: fallback.videoCount,
    ),
    videos = videos.map { it.toVideoUiModel(endpoint, context) },
    continuationId = continuationId,
    hasMore = hasMore,
)

private fun GrayjayComment.toVideoCommentUiModel() = VideoCommentUiModel(
    id = id,
    author = author,
    authorThumbnailUrl = authorThumbnailUrl.orEmpty(),
    message = message,
    age = age,
    likeCount = likeCount,
    replyCount = replyCount,
)

private fun GrayjaySearchPlaylist.toPlaylistUiModel(context: Context) = PlaylistUiModel(
    id = url.ifBlank { id },
    title = title,
    description = buildString {
        if (author.isNotBlank()) append(author)
        if (videoCount > 0) {
            if (isNotEmpty()) append(" • ")
            append(
                context.resources.getQuantityString(
                    R.plurals.video_count,
                    videoCount,
                    videoCount,
                ),
            )
        }
    }.ifBlank { context.getString(R.string.source_playlist) },
    videoIds = emptyList(),
    sourceId = sourceId,
    thumbnailUrl = thumbnailUrl.orEmpty(),
    // A negative count means that the source exposes it only when the playlist is opened.
    videoCount = videoCount,
)

private fun GrayjayUserImportProgress.toEngineProgress() = EngineUserImportProgress(
    stage = when (stage) {
        GrayjayUserImportStage.Connecting -> EngineUserImportStage.Connecting
        GrayjayUserImportStage.Subscriptions -> EngineUserImportStage.Subscriptions
        GrayjayUserImportStage.History -> EngineUserImportStage.History
        GrayjayUserImportStage.Playlists -> EngineUserImportStage.Playlists
    },
    completed = completed,
    total = total,
    currentItemCompleted = currentItemCompleted,
)

private fun String.youtubePlaylistId(): String? = runCatching {
    URI(this).rawQuery
        ?.split('&')
        ?.firstNotNullOfOrNull { parameter ->
            val (key, value) = parameter.split('=', limit = 2).let {
                it.firstOrNull().orEmpty() to it.getOrNull(1).orEmpty()
            }
            value.takeIf { key == "list" }
        }
}.getOrNull()

private const val YOUTUBE_LIKED_PLAYLIST_ID = "LL"

internal fun isYoutubeLikedPlaylistUrl(url: String): Boolean =
    url.youtubePlaylistId() == YOUTUBE_LIKED_PLAYLIST_ID

internal fun importedWatchProgress(
    playbackTimeSeconds: Long,
    durationSeconds: Long,
): Float = if (durationSeconds > 0 && playbackTimeSeconds > 0) {
    playbackTimeSeconds.toFloat()
        .div(durationSeconds.toFloat())
        .coerceIn(0f, 1f)
} else {
    0f
}

/**
 * YouTube's history is already returned newest-first, but some entries have no published
 * playback date and many entries share a coarse day-level timestamp. Give every row a strictly
 * descending value so sorting the local history preserves the server order. Missing or unexpectedly
 * newer dates remain immediately below the preceding row instead of jumping to the import time.
 */
internal fun orderedImportedHistoryTimestamps(
    remoteTimestamps: List<Long?>,
    fallbackNow: Long,
): List<Long> {
    var previous = fallbackNow.coerceAtLeast(1L) + 1L
    return remoteTimestamps.map { remoteTimestamp ->
        val candidate = remoteTimestamp
            ?.takeIf { it > 0L }
            ?.coerceAtMost(fallbackNow)
            ?: previous - 1L
        val ordered = minOf(candidate, previous - 1L).coerceAtLeast(1L)
        previous = ordered
        ordered
    }
}

private val officialPluginIconUrls = mapOf(
    "youtube" to "https://plugins.grayjay.app/Youtube/youtube.png",
    "odysee" to "https://plugins.grayjay.app/Odysee/OdyseeIcon.png",
    "rumble" to "https://plugins.grayjay.app/Rumble/rumble.png",
    "peertube" to "https://plugins.grayjay.app/PeerTube/peertube.png",
    "soundcloud" to "https://plugins.grayjay.app/Soundcloud/soundcloud.png",
    "twitch" to "https://plugins.grayjay.app/Twitch/twitch.png",
    "kick" to "https://plugins.grayjay.app/Kick/kick.png",
    "patreon" to "https://plugins.grayjay.app/Patreon/patreon_logo.png",
    "nebula" to "https://plugins.grayjay.app/Nebula/NebulaIcon.png",
    "crunchyroll" to "https://plugins.grayjay.app/Crunchyroll/CrunchyrollIcon.png",
    "bilibili" to "https://plugins.grayjay.app/Bilibili/BiliBiliIcon.png",
    "dailymotion" to "https://plugins.grayjay.app/Dailymotion/DailymotionIcon.png",
    "bitchute" to "https://plugins.grayjay.app/Bitchute/BitchuteIcon.png",
    "apple-podcasts" to "https://plugins.grayjay.app/ApplePodcasts/ApplePodcastsIcon.png",
    "tedtalks" to "https://plugins.grayjay.app/TedTalks/TedTalksIcon.png",
    "curiositystream" to "https://plugins.grayjay.app/CuriosityStream/CuriosityStreamIcon.png",
    "mixcloud" to "https://plugins.grayjay.app/Mixcloud/MixcloudIcon.png",
    "radiobrowser" to "https://plugins.grayjay.app/RadioBrowser/RadioBrowserIcon.png",
    "redbull-tv" to "https://plugins.grayjay.app/RedbullTv/RedBullTvIcon.png",
    "fosdem" to "https://plugins.grayjay.app/FOSDEM/FOSDEMIcon.png",
    "nasa-plus" to "https://plugins.grayjay.app/NASA-Plus/NASA-PlusIcon.png",
    "spotify" to "https://open.spotifycdn.com/cdn/images/favicon32.b64ecc03.png",
)

internal val officialPluginEndpoints = mapOf(
    "youtube" to PluginEndpoint("35ae969a-a7db-11ed-afa1-0242ac120002", "https://plugins.grayjay.app/Youtube/YoutubeConfig.json"),
    "odysee" to PluginEndpoint("1c05bfc3-08b9-42d0-93d3-6d52e0fd34d8", "https://plugins.grayjay.app/Odysee/OdyseeConfig.json"),
    "rumble" to PluginEndpoint("2ce7b35e-d2b2-4adb-a728-a34a30d30359", "https://plugins.grayjay.app/Rumble/RumbleConfig.json"),
    "peertube" to PluginEndpoint("1c291164-294c-4c2d-800d-7bc6d31d0019", "https://plugins.grayjay.app/PeerTube/PeerTubeConfig.json"),
    "soundcloud" to PluginEndpoint("5fb74e28-2fba-406a-9418-38af04f63c08", "https://plugins.grayjay.app/Soundcloud/SoundcloudConfig.json"),
    "twitch" to PluginEndpoint("c0f315f9-0992-4508-a061-f2738724c331", "https://plugins.grayjay.app/Twitch/TwitchConfig.json"),
    "kick" to PluginEndpoint("4a78c2ff-c20f-43ac-8f75-34515df1d320", "https://plugins.grayjay.app/Kick/KickConfig.json"),
    "patreon" to PluginEndpoint("aac9e9f0-24b5-11ee-be56-0242ac120002", "https://plugins.grayjay.app/Patreon/PatreonConfig.json"),
    "nebula" to PluginEndpoint("9d703ff5-c556-4962-a990-4f000829cb87", "https://plugins.grayjay.app/Nebula/NebulaConfig.json"),
    "crunchyroll" to PluginEndpoint("9bb33039-8580-48d4-9849-21319ae845a4", "https://plugins.grayjay.app/Crunchyroll/CrunchyrollConfig.json"),
    "bilibili" to PluginEndpoint("cf8ea74d-ad9b-489e-a083-539b6aa8648c", "https://plugins.grayjay.app/Bilibili/BiliBiliConfig.json"),
    "dailymotion" to PluginEndpoint("9c87e8db-e75d-48f4-afe5-2d203d4b95c5", "https://plugins.grayjay.app/Dailymotion/DailymotionConfig.json"),
    "bitchute" to PluginEndpoint("e8b1ad5f-0c6d-497d-a5fa-0a785a16d902", "https://plugins.grayjay.app/Bitchute/BitchuteConfig.json"),
    "apple-podcasts" to PluginEndpoint("89ae4889-0420-4d16-ad6c-19c776b28f99", "https://plugins.grayjay.app/ApplePodcasts/ApplePodcastsConfig.json"),
    "tedtalks" to PluginEndpoint("8d029a7f-5507-4e36-8bd8-c19a3b77d383", "https://plugins.grayjay.app/TedTalks/TedTalksConfig.json"),
    "curiositystream" to PluginEndpoint("273b6523-5438-44e2-9f5d-78e0325a8fd9", "https://plugins.grayjay.app/CuriosityStream/CuriosityStreamConfig.json"),
    "mixcloud" to PluginEndpoint("84331338-b045-419c-88e4-c86036f4cbf5", "https://plugins.grayjay.app/Mixcloud/MixcloudConfig.json"),
    "radiobrowser" to PluginEndpoint("009775f8-9173-48a2-8df3-d730d08d198d", "https://plugins.grayjay.app/RadioBrowser/RadioBrowserConfig.json"),
    "redbull-tv" to PluginEndpoint("5f6658bb-96cc-4965-ba04-c81f8686ab67", "https://plugins.grayjay.app/RedbullTv/RedBullTvConfig.json"),
    "fosdem" to PluginEndpoint("d890ff43-7d9f-4f0e-a52d-239014fd512d", "https://plugins.grayjay.app/FOSDEM/FOSDEMConfig.json"),
    "nasa-plus" to PluginEndpoint("a1b2c3d4-5e6f-7890-abcd-ef1234567890", "https://plugins.grayjay.app/NASA-Plus/NASA-PlusConfig.json"),
    "spotify" to PluginEndpoint(
        "d88280f3-9457-4f1e-b65c-85e4ec07d3ca",
        "https://raw.githubusercontent.com/paaspaas00/spoti-grayjoy/main/SpotifyConfig.json",
    ),
).mapValues { (sourceId, endpoint) ->
    endpoint.copy(iconUrl = officialPluginIconUrls[sourceId].orEmpty())
}

private fun normalizePluginConfigUrl(input: String): String {
    val trimmed = input.trim()
    return when {
        trimmed.startsWith("grayjay://plugin/", ignoreCase = true) ->
            trimmed.substringAfter("grayjay://plugin/")
        trimmed.startsWith("vfuto://", ignoreCase = true) ->
            "https://${trimmed.substringAfter("vfuto://")}" 
        else -> trimmed
    }
}

private fun String.toSourceId(): String = lowercase()
    .replace(Regex("[^a-z0-9]+"), "-")
    .trim('-')
    .ifBlank { "custom-source" }

private fun String.toDisplayName(): String =
    split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

internal fun sourceIdHintForUrl(url: String): String? {
    val uri = runCatching { URI.create(url.trim()) }.getOrNull() ?: return null
    if (uri.scheme.equals("lbry", true) && uri.rawSchemeSpecificPart.orEmpty().trim('/').isNotBlank()) {
        return "odysee"
    }
    if (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) return null
    val host = uri.host?.lowercase(java.util.Locale.ROOT).orEmpty()
    return when {
        host == "youtu.be" || host.endsWith(".youtube.com") || host == "youtube.com" -> "youtube"
        host == "odysee.com" || host.endsWith(".odysee.com") -> "odysee"
        host == "rumble.com" || host.endsWith(".rumble.com") -> "rumble"
        host == "twitch.tv" || host.endsWith(".twitch.tv") -> "twitch"
        host == "soundcloud.com" || host.endsWith(".soundcloud.com") -> "soundcloud"
        host == "kick.com" || host.endsWith(".kick.com") -> "kick"
        host == "nebula.tv" || host.endsWith(".nebula.tv") -> "nebula"
        host == "bilibili.com" || host.endsWith(".bilibili.com") ||
            host == "bilibili.tv" || host.endsWith(".bilibili.tv") ||
            host == "b23.tv" -> "bilibili"
        host == "dailymotion.com" || host.endsWith(".dailymotion.com") ||
            host == "dai.ly" -> "dailymotion"
        host == "bitchute.com" || host.endsWith(".bitchute.com") -> "bitchute"
        host == "patreon.com" || host.endsWith(".patreon.com") -> "patreon"
        host == "crunchyroll.com" || host.endsWith(".crunchyroll.com") -> "crunchyroll"
        else -> null
    }
}

private fun sourceAccentColor(sourceId: String): Long =
    0xFF000000L or (sourceId.hashCode().toLong() and 0x00FFFFFFL)

private fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return ""
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainder = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, remainder)
    else "%d:%02d".format(minutes, remainder)
}

private fun formatCount(value: Long): String = when {
    value >= 1_000_000_000 -> "%.1f".format(value / 1_000_000_000.0).removeSuffix("0").trimEnd('.', ',') + "B"
    value >= 1_000_000 -> "%.1f".format(value / 1_000_000.0).removeSuffix("0").trimEnd('.', ',') + "M"
    value >= 1_000 -> "%.1f".format(value / 1_000.0).removeSuffix("0").trimEnd('.', ',') + "K"
    else -> value.toString()
}

internal fun searchContent(
    query: String,
    enabledSourceIds: Set<String>,
    corpus: SearchCorpus,
): EngineSearchResult {
    val needle = query.trim().lowercase()
    if (needle.isEmpty() || enabledSourceIds.isEmpty()) return EngineSearchResult(
        videos = emptyList(),
        channels = emptyList(),
        playlists = emptyList(),
    )

    val sourceVideos = corpus.videos.filter { it.sourceId in enabledSourceIds }
    val videoIds = sourceVideos.mapTo(hashSetOf(), VideoUiModel::id)

    fun rank(vararg values: String): Int {
        val normalized = values.map(String::lowercase)
        return when {
            normalized.any { it == needle } -> 0
            normalized.any { it.startsWith(needle) } -> 1
            normalized.any { it.contains(needle) } -> 2
            else -> Int.MAX_VALUE
        }
    }

    val videos = sourceVideos
        .map { it to rank(it.title, it.creator, it.metadata) }
        .filter { it.second != Int.MAX_VALUE }
        .sortedWith(compareBy<Pair<VideoUiModel, Int>> { it.second }.thenBy { it.first.title })
        .map(Pair<VideoUiModel, Int>::first)

    val channels = corpus.channels
        .filter { it.sourceId in enabledSourceIds }
        .map { it to rank(it.name, it.source, it.description) }
        .filter { it.second != Int.MAX_VALUE }
        .sortedWith(compareBy<Pair<ChannelUiModel, Int>> { it.second }.thenBy { it.first.name })
        .map(Pair<ChannelUiModel, Int>::first)

    val playlists = corpus.playlists
        .map { playlist -> playlist.copy(videoIds = playlist.videoIds.filter(videoIds::contains)) }
        .filter { it.videoIds.isNotEmpty() }
        .map { playlist ->
            val videoTitles = sourceVideos
                .filter { it.id in playlist.videoIds }
                .joinToString(" ", transform = VideoUiModel::title)
            playlist to rank(playlist.title, playlist.description, videoTitles)
        }
        .filter { it.second != Int.MAX_VALUE }
        .sortedWith(compareBy<Pair<PlaylistUiModel, Int>> { it.second }.thenBy { it.first.title })
        .map(Pair<PlaylistUiModel, Int>::first)

    return EngineSearchResult(videos = videos, channels = channels, playlists = playlists)
}
