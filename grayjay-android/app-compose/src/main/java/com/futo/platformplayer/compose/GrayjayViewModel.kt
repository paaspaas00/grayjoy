package com.futo.platformplayer.compose
import com.futo.platformplayer.compose.errors.BackendFailureKind
import com.futo.platformplayer.compose.errors.classifyBackendFailure
import com.futo.platformplayer.compose.errors.friendlyBackendMessage

import android.app.Application
import android.content.Context
import android.net.Uri
import com.futo.platformplayer.compose.diagnostics.DiagnosticLog as Log
import android.widget.Toast
import android.provider.OpenableColumns
import java.net.URI
import java.util.UUID
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.futo.platformplayer.compose.background.YoutubeImportScheduler
import com.futo.platformplayer.compose.data.ContentRepository
import com.futo.platformplayer.compose.data.CachedHomePage
import com.futo.platformplayer.compose.ui.usesMusicPresentation
import com.futo.platformplayer.compose.data.CachedHomeSnapshot
import com.futo.platformplayer.compose.data.HomeCacheRepository
import com.futo.platformplayer.compose.data.forPagerSession
import com.futo.platformplayer.compose.data.forTrendingKey
import com.futo.platformplayer.compose.data.LibraryRepository
import com.futo.platformplayer.compose.data.LibraryBackupExporter
import com.futo.platformplayer.compose.data.LibraryExportFormat
import com.futo.platformplayer.compose.data.LegacyBackupPasswordRequiredException
import com.futo.platformplayer.compose.data.LegacyGrayjayBackup
import com.futo.platformplayer.compose.data.LegacyGrayjayBackupParser
import com.futo.platformplayer.compose.data.NewPipeBackup
import com.futo.platformplayer.compose.data.NewPipeBackupParser
import com.futo.platformplayer.compose.data.LocalContentRepository
import com.futo.platformplayer.compose.data.ProfileRepository
import com.futo.platformplayer.compose.data.SharedPreferencesLibraryRepository
import com.futo.platformplayer.compose.data.SharedPreferencesSourceRepository
import com.futo.platformplayer.compose.diagnostics.CrashLogStore
import com.futo.platformplayer.compose.data.SourceRepository
import com.futo.platformplayer.compose.data.visibleContentForSources
import com.futo.platformplayer.compose.data.withLibraryState
import com.futo.platformplayer.compose.data.buildImportLibrary
import com.futo.platformplayer.compose.data.applyAccountImportTransaction
import com.futo.platformplayer.compose.data.playlistTitleExists
import com.futo.platformplayer.compose.data.uniqueRemotePlaylistTitle
import com.futo.platformplayer.compose.casting.ChromecastManager
import com.futo.platformplayer.compose.engine.AndroidGrayjayEngine
import com.futo.platformplayer.compose.engine.EnginePlaybackState
import com.futo.platformplayer.compose.engine.EngineUserImportSelection
import com.futo.platformplayer.compose.engine.EngineUserImportStage
import com.futo.platformplayer.compose.engine.EngineResolvePriority
import com.futo.platformplayer.compose.engine.EngineUrlKind
import com.futo.platformplayer.compose.engine.GrayjayEngine
import com.futo.platformplayer.compose.engine.SearchCorpus
import com.futo.platformplayer.compose.downloads.GrayjoyDownloadStore
import com.futo.platformplayer.compose.downloads.GrayjoyDownloadExporter
import com.futo.platformplayer.compose.downloads.GrayjoyDownloadQueue
import com.futo.platformplayer.compose.downloads.GrayjoyOfflinePlaylistStore
import com.futo.platformplayer.compose.downloads.OfflinePlaylistDownload
import com.futo.platformplayer.compose.downloads.QueuedDownload
import com.futo.platformplayer.compose.downloads.NetworkMonitor
import com.futo.platformplayer.compose.downloads.isRecoverableConnectivityFailure
import com.futo.platformplayer.compose.engine.boundedFailures
import com.futo.platformplayer.compose.engine.isPendingLiveFailure
import com.futo.platformplayer.compose.pclink.PcLinkManager
import com.futo.platformplayer.compose.pclink.PcLinkProtocol
import com.futo.platformplayer.compose.pclink.PcLinkService
import com.futo.platformplayer.compose.pclink.PcLinkSnapshot
import com.futo.platformplayer.compose.pclink.PcMediaKind
import com.futo.platformplayer.compose.pclink.PcPlaybackState
import com.futo.platformplayer.compose.pclink.PcRemoteCommandType
import com.futo.platformplayer.compose.ui.DownloadStatus
import com.futo.platformplayer.compose.ui.DownloadMediaType
import com.futo.platformplayer.compose.ui.DownloadStorageUiState
import com.futo.platformplayer.compose.ui.DownloadUiModel
import com.futo.platformplayer.compose.ui.ExternalNavigationKind
import com.futo.platformplayer.compose.ui.ExternalNavigationUiModel
import com.futo.platformplayer.compose.ui.GrayjayUiState
import com.futo.platformplayer.compose.engine.boundedCauses
import com.futo.platformplayer.compose.ui.YoutubeAutoplayUiState
import com.futo.platformplayer.compose.ui.youtubeAutoplayCandidates
import com.futo.platformplayer.compose.ui.youtubeAutoplayCountdown
import com.futo.platformplayer.compose.ui.DatabaseImportPreviewUiModel
import com.futo.platformplayer.compose.ui.DatabaseImportSelection
import com.futo.platformplayer.compose.ui.DatabaseImportUiState
import com.futo.platformplayer.compose.ui.DatabaseImportFormat
import com.futo.platformplayer.compose.ui.ChannelDetailUiState
import com.futo.platformplayer.compose.ui.ChannelContentTab
import com.futo.platformplayer.compose.ui.ChannelUiModel
import com.futo.platformplayer.compose.ui.CommentRepliesUiState
import com.futo.platformplayer.compose.ui.ChromecastUiState
import com.futo.platformplayer.compose.ui.AudioQualityUiModel
import com.futo.platformplayer.compose.ui.HomeFeedType
import com.futo.platformplayer.compose.ui.HomeUiState
import com.futo.platformplayer.compose.ui.NowPlayingUiState
import com.futo.platformplayer.compose.ui.PlaylistUiModel
import com.futo.platformplayer.compose.ui.PlaylistDownloadBatchUiModel
import com.futo.platformplayer.compose.ui.RemotePlaylistDetailUiState
import com.futo.platformplayer.compose.ui.ReleaseUpdateUiModel
import com.futo.platformplayer.compose.ui.PlaybackUiState
import com.futo.platformplayer.compose.ui.PairedComputerUiModel
import com.futo.platformplayer.compose.ui.PcLinkUiState
import com.futo.platformplayer.compose.ui.PcPlaybackUiModel
import com.futo.platformplayer.compose.ui.SearchUiState
import com.futo.platformplayer.compose.ui.SearchContentType
import com.futo.platformplayer.compose.ui.SourceAvailability
import com.futo.platformplayer.compose.ui.SourceUiModel
import com.futo.platformplayer.compose.ui.SourceProfileSetupUiState
import com.futo.platformplayer.compose.ui.SourceTrustRequestUiModel
import com.futo.platformplayer.compose.ui.SponsorBlockSkipNoticeUiModel
import com.futo.platformplayer.compose.ui.ThemeMode
import com.futo.platformplayer.compose.ui.YoutubeImportSelection
import com.futo.platformplayer.compose.ui.YoutubeImportStageUi
import com.futo.platformplayer.compose.ui.YoutubeImportUiState
import com.futo.platformplayer.compose.ui.BackgroundYoutubeImportUiState
import com.futo.platformplayer.compose.ui.YoutubeImportInterval
import com.futo.platformplayer.compose.ui.YoutubeImportScheduleUiState
import com.futo.platformplayer.backend.GrayjaySignatureMismatchException
import com.futo.platformplayer.backend.GrayjayScheduledVideoException
import com.futo.platformplayer.engine.exceptions.ScriptLoginRequiredException
import com.futo.platformplayer.engine.exceptions.ScriptUnavailableException
import com.futo.platformplayer.compose.ui.VideoUiModel
import com.futo.platformplayer.compose.ui.supportsOfflineDownload
import com.futo.platformplayer.compose.ui.VideoTitleLanguageMode
import com.futo.platformplayer.compose.ui.YoutubeBackendMode
import com.futo.platformplayer.compose.ui.SubscriptionFetchMode
import com.futo.platformplayer.backend.YoutubeSubscriptionFetchMode
import com.futo.platformplayer.compose.update.GitHubReleaseChecker
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockCategory
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockClient
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockRule
import com.futo.platformplayer.compose.sponsorblock.contains
import com.futo.platformplayer.compose.sponsorblock.effectiveSponsorBlockRule
import com.futo.platformplayer.compose.sponsorblock.youtubeVideoId
import com.futo.platformplayer.compose.sponsorblock.sponsorSegmentToSkip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps a successfully loaded Home feed for the lifetime of the app process. Activity recreation
 * (including OEM resume/relaunch behaviour) must not turn returning to Home into a network refresh.
 * Pull-to-refresh and actual feed/profile changes still go through the engine explicitly.
 */
private object HomeSessionCache {
    private val profiles = mutableMapOf<String, CachedHomeSnapshot>()

    @Synchronized
    fun get(profileId: String): CachedHomeSnapshot? = profiles[profileId]

    @Synchronized
    fun put(profileId: String, snapshot: CachedHomeSnapshot) {
        profiles[profileId] = snapshot
    }

    @Synchronized
    fun removeFeed(profileId: String, feed: HomeFeedType) {
        val current = profiles[profileId] ?: return
        val remaining = current.pages - feed
        if (remaining.isEmpty()) profiles.remove(profileId)
        else profiles[profileId] = current.copy(pages = remaining)
    }

    @Synchronized
    fun clear(profileId: String) {
        profiles.remove(profileId)
    }
}

private const val QUEUE_LOOKAHEAD = 2
private const val SPONSORBLOCK_MONITOR_INTERVAL_MS = 250L
private const val SPONSORBLOCK_NOTICE_DURATION_MS = 2_400L
private const val WATCH_PROGRESS_WRITE_DEBOUNCE_MS = 250L

/**
 * Detaches tracked jobs before cancelling them. A cancellation may run a job's `finally` block
 * immediately, and those blocks remove themselves from the same registry. Iterating the live map
 * while that happens throws [ConcurrentModificationException] during profile switches.
 */
internal fun <K> MutableMap<K, Job>.cancelAndClearJobs() {
    val jobs = values.toList()
    clear()
    jobs.forEach(Job::cancel)
}

internal fun playlistQueueFrom(videoIds: List<String>, selectedVideoId: String): List<String> {
    val selectedIndex = videoIds.indexOf(selectedVideoId)
    return if (selectedIndex >= 0) videoIds.drop(selectedIndex) else emptyList()
}

internal fun playlistPlaybackOrder(
    videoIds: List<String>, selectedVideoId: String? = null, shuffle: Boolean,
    random: kotlin.random.Random = kotlin.random.Random.Default,
): List<String> {
    val ids = videoIds.distinct()
    if (selectedVideoId != null && selectedVideoId !in ids) return emptyList()
    if (!shuffle) return if (selectedVideoId == null) ids else playlistQueueFrom(ids, selectedVideoId)
    return if (selectedVideoId == null) ids.shuffled(random)
        else listOf(selectedVideoId) + ids.filterNot { it == selectedVideoId }.shuffled(random)
}

internal fun activePlaylistDownloadBatches(
    descriptors: List<OfflinePlaylistDownload>,
    downloads: Map<String, DownloadUiModel>,
): Set<PlaylistDownloadBatchUiModel> = descriptors.mapNotNullTo(mutableSetOf()) { descriptor ->
    PlaylistDownloadBatchUiModel(descriptor.playlistId, descriptor.mediaType).takeIf {
        (descriptor.managedVideoIds - descriptor.excludedVideoIds).any { videoId ->
            val download = downloads[videoId]
            download?.isComplete(descriptor.mediaType) != true &&
                descriptor.mediaType !in download?.failedMediaTypes.orEmpty() &&
                !(download?.status == DownloadStatus.Failed && download.mediaType == descriptor.mediaType)
        }
    }
}

internal fun pendingPlaylistCancellationIds(
    cancelled: OfflinePlaylistDownload,
    remainingDescriptors: List<OfflinePlaylistDownload>,
    downloads: Map<String, DownloadUiModel>,
): Set<String> {
    val stillOwned = remainingDescriptors
        .filter { it.mediaType == cancelled.mediaType }
        .flatMapTo(mutableSetOf()) { it.managedVideoIds - it.excludedVideoIds }
    return (cancelled.managedVideoIds - cancelled.excludedVideoIds)
        .filterTo(mutableSetOf()) { videoId ->
            downloads[videoId]?.isComplete(cancelled.mediaType) != true &&
                videoId !in stillOwned
        }
}

internal fun cancellableDownloadPairs(
    queued: Collection<QueuedDownload>,
    downloads: Collection<DownloadUiModel>,
): Set<Pair<String, DownloadMediaType>> = buildSet {
    queued.asSequence()
        .filter { it.status in setOf(
            DownloadStatus.Preparing,
            DownloadStatus.Queued,
            DownloadStatus.Downloading,
            DownloadStatus.Paused,
            DownloadStatus.Removing,
        ) }
        .forEach { add(it.videoId to it.mediaType) }
    downloads.forEach { download ->
        download.activeMediaTypes.forEach { mediaType ->
            add(download.videoId to mediaType)
        }
        if (download.activeMediaTypes.isEmpty() && download.isActive) {
            add(download.videoId to download.mediaType)
        }
    }
    // Queue rows can briefly coexist with a completed Media3 request after hand-off. Cancelling
    // the batch must not remove media which finished between the UI snapshot and this action.
    downloads.forEach { download ->
        DownloadMediaType.entries.filter(download::isComplete).forEach { mediaType ->
            remove(download.videoId to mediaType)
        }
    }
}

internal fun preparedQueueItemsAhead(
    queueVideoIds: List<String>,
    currentVideoId: String?,
): Int {
    val currentIndex = queueVideoIds.indexOf(currentVideoId)
    return if (currentIndex < 0) 0 else queueVideoIds.lastIndex - currentIndex
}

internal fun unqueuedVideoIds(
    requestedVideoIds: List<String>,
    activeQueueVideoIds: Collection<String>,
    knownQueueVideoIds: Collection<String>,
): List<String> {
    val existing = activeQueueVideoIds.toSet() + knownQueueVideoIds
    return requestedVideoIds.distinct().filterNot(existing::contains)
}

internal fun resolvedPlaybackSpeed(
    videoId: String?,
    channelId: String?,
    defaultSpeed: Float,
    perChannelEnabled: Boolean,
    videoSpeeds: Map<String, Float>,
    channelSpeeds: Map<String, Float>,
): Float = videoId?.let(videoSpeeds::get)
    ?: channelId
        ?.takeIf { perChannelEnabled }
        ?.let(channelSpeeds::get)
    ?: defaultSpeed

private data class PlaybackQueueSession(
    val generation: Long,
    val profileId: String,
    val playlistId: String?,
    val pendingVideos: MutableList<VideoUiModel>,
    val knownVideoIds: MutableSet<String>,
    val orderedVideoIds: MutableList<String>,
    val automatic: Boolean = false,
)

private data class SpeedHoldSnapshot(
    val speed: Float,
    val wasPlaying: Boolean,
    val wasCasting: Boolean,
)

internal fun selectAudioQualityVariant(
    variants: List<AudioQualityUiModel>,
    preferredBitrate: Int?,
    preferredLanguage: String? = null,
): AudioQualityUiModel? {
    val usable = variants.filter { it.bitrate > 0 }
    val languageVariants = preferredLanguage
        ?.takeIf(String::isNotBlank)
        ?.let { language ->
            usable.filter { variant ->
                variant.language.equalsAudioLanguage(language)
            }
        }
        .orEmpty()
    val candidates = languageVariants.ifEmpty { usable }
    return when {
        candidates.isEmpty() -> null
        preferredBitrate == null || preferredBitrate == Int.MAX_VALUE ->
            candidates.maxByOrNull { it.bitrate }
        else -> candidates
            .filter { it.bitrate <= preferredBitrate }
            .maxByOrNull { it.bitrate }
            ?: candidates.minByOrNull { it.bitrate }
    }
}

private fun String?.equalsAudioLanguage(other: String): Boolean {
    val first = this?.trim()?.replace('_', '-')?.lowercase(Locale.ROOT).orEmpty()
    val second = other.trim().replace('_', '-').lowercase(Locale.ROOT)
    return first == second || first.substringBefore('-') == second.substringBefore('-')
}

internal fun isPermanentlyUnavailableVideo(
    error: Throwable,
    videoTitle: String = "",
    isLive: Boolean = false,
): Boolean {
    if (error.isPendingLiveFailure() || error.boundedFailures().any { it is GrayjayScheduledVideoException }) return false
    // A missing stream is not proof of deletion, even for a title labelled live.
    return error.boundedFailures()
        .any { cause ->
            if (cause is ScriptUnavailableException) return@any true
            val message = runCatching { cause.message }.getOrNull().orEmpty().take(4096).lowercase(Locale.ROOT)
            PERMANENT_UNAVAILABLE_MESSAGES.any(message::contains)
        }
}

private val PERMANENT_UNAVAILABLE_MESSAGES = listOf(
    "video unavailable",
    "content unavailable",
    "no longer available",
    "has been removed",
    "was removed",
    "deleted video",
    "private video",
)

private fun Throwable.hasMessageInChain(value: String): Boolean =
    boundedCauses()
        .any { it.message?.contains(value, ignoreCase = true) == true }

private fun Throwable.scheduledVideoException(): GrayjayScheduledVideoException? =
    boundedFailures()
        .filterIsInstance<GrayjayScheduledVideoException>()
        .firstOrNull()

/**
 * Chooses the same hierarchy as legacy Grayjay: a requested audio rendition first, then the
 * plugin's dedicated download/playback audio, and finally a muxed representation when the source
 * descriptor guarantees that it contains audio. The final fallback is important for older
 * uploads whose plugin result only exposes one progressive audio+video file; it must never be
 * applied to an unmuxed video-only representation.
 */
internal fun VideoUiModel.asAudioDownloadDescriptor(
    preferredBitrate: Int?,
): VideoUiModel {
    val variant = selectAudioQualityVariant(
        variants = audioQualityVariants,
        preferredBitrate = preferredBitrate,
        preferredLanguage = resolvedAudioLanguage,
    )
    val audioPlaybackUrl = variant?.playbackUrl.orEmpty().ifBlank {
        audioDownloadUrl
    }.ifBlank { audioUrl }.ifBlank {
        playbackUrl.takeIf {
            playbackMimeType.startsWith("audio/") || playbackHasMuxedAudio
        }.orEmpty()
    }
    require(audioPlaybackUrl.isNotBlank()) { "This source returned no downloadable audio." }
    val hasVariant = variant != null
    val hasDedicatedDownloadSource = !hasVariant && audioDownloadUrl.isNotBlank()
    val usesMuxedFallback = !hasVariant &&
        !hasDedicatedDownloadSource &&
        audioUrl.isBlank() &&
        playbackHasMuxedAudio &&
        audioPlaybackUrl == playbackUrl
    return copy(
        playbackFromDownload = false,
        playbackAudioOnly = false,
        playbackCacheNamespace = "",
        audioCacheNamespace = "",
        playbackStreamKeys = emptyList(),
        audioStreamKeys = emptyList(),
        playbackUrl = audioPlaybackUrl,
        playbackMimeType = when {
            hasVariant -> variant?.playbackMimeType.orEmpty()
            hasDedicatedDownloadSource -> audioDownloadMimeType
            usesMuxedFallback -> playbackMimeType
            else -> playbackMimeType.takeIf { it.startsWith("audio/") }.orEmpty()
        },
        playbackManifest = when {
            hasVariant -> variant?.playbackManifest.orEmpty()
            hasDedicatedDownloadSource -> audioDownloadManifest
            usesMuxedFallback -> playbackManifest
            else -> ""
        },
        audioUrl = "",
        playbackRequestHeaders = when {
            hasVariant -> variant?.playbackRequestHeaders.orEmpty()
            hasDedicatedDownloadSource -> audioDownloadRequestHeaders
            else -> audioRequestHeaders.ifEmpty { playbackRequestHeaders }
        },
        // Request executors/modifiers are part of the selected source and are required for
        // authenticated/plugin-proxied audio downloads.
        playbackDataSourceFactory = when {
            hasVariant -> variant?.playbackDataSourceFactory
            hasDedicatedDownloadSource -> audioDownloadDataSourceFactory
            else -> audioDataSourceFactory ?: playbackDataSourceFactory
        },
        audioRequestHeaders = emptyMap(),
        audioDataSourceFactory = null,
        audioDownloadUrl = "",
        audioDownloadMimeType = "",
        audioDownloadManifest = "",
        audioDownloadRequestHeaders = emptyMap(),
        audioDownloadDataSourceFactory = null,
        subtitleTracks = emptyList(),
        qualityVariants = emptyList(),
        audioQualityVariants = emptyList(),
    )
}

class GrayjayViewModel(application: Application) : AndroidViewModel(application) {
    private var terminologyStateReady = false
    private fun musicWordsEnabled(): Boolean = enabledSourceIds == setOf("spotify") ||
        if (terminologyStateReady) _uiState.value.profiles.firstOrNull { it.id == activeProfileId }?.let {
            it.sourceId.equals("spotify", true) || it.name.trim().equals("spotify", true)
        } == true else initialMusicProfile
    private fun text(@StringRes id: Int, vararg args: Any): String =
        com.futo.platformplayer.compose.ui.musicProfileString(getApplication<Application>().resources,
            com.futo.platformplayer.compose.ui.sourceTerminologyResource(id, enabledSourceIds == setOf("youtube")), musicWordsEnabled(), *args)

    private fun quantityText(@PluralsRes id: Int, quantity: Int, vararg args: Any): String =
        com.futo.platformplayer.compose.ui.musicProfileQuantity(getApplication<Application>().resources,
            com.futo.platformplayer.compose.ui.sourceTerminologyResource(id, enabledSourceIds == setOf("youtube")), quantity, musicWordsEnabled(), *args)

    private val contentRepository: ContentRepository = LocalContentRepository()
    private val crashPauseHook: () -> Unit = { pauseJobsForTermination() }
    private var jobsNeedRestoration = false
    private val content = contentRepository.snapshot()
    private val profileRepository = ProfileRepository(application)
    private var sourceProfileJob: Job? = null
    private var activeProfileId = profileRepository.activeProfileId()
    private val initialMusicProfile = profileRepository.profiles().firstOrNull { it.id == activeProfileId }?.let {
        it.sourceId.equals("spotify", true) || it.name.trim().equals("spotify", true)
    } == true
    private var preferences = GrayjayPreferences(application, activeProfileId)
    private var playlistPlaybackPreferences = com.futo.platformplayer.compose.data.PlaylistPlaybackPreferences(application, activeProfileId)
    private var libraryRepository: LibraryRepository =
        SharedPreferencesLibraryRepository(application, activeProfileId)
    private var homeCacheRepository = HomeCacheRepository(application, activeProfileId)
    private var channelArtworkStore = com.futo.platformplayer.compose.data.ChannelArtworkStore(application, activeProfileId)
    private val channelArtworkChecks = mutableMapOf<String, Long>()
    private val channelArtworkJobs = mutableMapOf<String, Job>()
    private val channelArtworkRepairs = mutableMapOf<String, Long>()
    private val channelArtworkSemaphore = Semaphore(2)
    private val downloadBatchProgressStore = com.futo.platformplayer.compose.downloads.DownloadBatchProgressStore(application)
    private var sourceRepository: SourceRepository =
        SharedPreferencesSourceRepository(application, activeProfileId)
    private val engine: GrayjayEngine = AndroidGrayjayEngine(application)
    private val shortsPrefetchDelegate = lazy {
        com.futo.platformplayer.compose.shorts.ShortsPrefetchController(
            scope = viewModelScope,
            resolve = { video -> resolveWithAudioPreferences(video.onlinePlaybackInput(), priority = EngineResolvePriority.Prefetch) },
            playbackReady = { videoId ->
                val playback = engine.playback.value
                pendingPlaybackVideoId == null && playback.currentVideoId == videoId &&
                    playback.isPlaying && !playback.isBuffering && playback.errorMessage == null &&
                    !chromecastManager.state.value.isConnected
            },
            playbackChanges = engine.playback,
            onRetainedSources = engine::retainPrefetchedPlaybackSources,
            preferredHeight = { playbackQuality(getApplication(), preferences.preferredVideoQuality) },
        )
    }
    private val shortsPrefetch get() = shortsPrefetchDelegate.value
    private val chromecastManager = ChromecastManager(application)
    // Opening Media3's download index and SimpleCache can involve disk/database work. Initialize
    // them lazily from the IO collector instead of doing that before the Activity's first frame.
    private val downloadStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        GrayjoyDownloadStore.get(application)
    }
    private val downloadExporter by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        GrayjoyDownloadExporter(application, downloadStore)
    }
    private val libraryBackupExporter by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LibraryBackupExporter(application)
    }
    private val downloadQueue = GrayjoyDownloadQueue(application)
    private val networkMonitor = NetworkMonitor(application)
    private val offlinePlaylistStore = GrayjoyOfflinePlaylistStore(application)
    private val releaseChecker = GitHubReleaseChecker()
    private val pcLinkManager = PcLinkManager.get(application)
    private val sponsorBlockClient = SponsorBlockClient()
    private val baseEngineSources = engine.sources(content.sources)
    private var engineSources = (
        baseEngineSources + sourceRepository.loadCustomSources()
        ).distinctBy { it.engineId }.also(engine::registerSources)
    private val sourceFilterSelections = mutableMapOf<String, MutableMap<String, String>>().apply {
        engineSources.forEach { source ->
            if (source.filterGroups.isNotEmpty()) {
                put(
                    source.id,
                    source.filterGroups.associateTo(mutableMapOf()) { group ->
                        group.id to group.defaultValue
                    },
                )
            }
        }
    }
    private var followedCreatorIds = preferences.initializeFollowedCreators(
        content.channels.map(ChannelUiModel::id).toSet(),
    )
    // Large imported histories can be several megabytes. Do not parse them while Activity startup
    // is waiting for the first frame; the Library state is filled from IO immediately afterwards.
    private var allVideos = emptyList<VideoUiModel>()
    private var savedVideosById = emptyMap<String, VideoUiModel>()
    private val librarySnapshots = com.futo.platformplayer.compose.data.SnapshotSequenceGate()
    private val remoteVideos = RemoteVideoCache()
    private val remoteChannels = linkedMapOf<String, ChannelUiModel>()
    private var enabledSourceIds: Set<String> = sourceRepository.loadEnabledSourceIds(engineSources)
        .filterTo(mutableSetOf()) { sourceId ->
            engineSources.any {
                it.id == sourceId && it.availability != SourceAvailability.MissingPlugin
            }
        }
    private var searchJob: Job? = null
    private val searchRequests = RequestEpoch()
    private var pendingProfileExternalUrl: String? = null
    private var autoplayJob: Job? = null
    private val autoplayRequests = RequestEpoch()
    private var autoplayRecommendations: Pair<String, List<VideoUiModel>>? = null
    private var autoplayCountdownJob: Job? = null
    private var autoplayPrepared: Pair<String, VideoUiModel>? = null
    private var autoplayCancelledFor: String? = null
    private var suggestionJob: Job? = null
    private var profileSwitchJob: Job? = null
    private var detailsJob: Job? = null
    private var storyboardJob: Job? = null
    private var sponsorBlockJob: Job? = null
    private var sponsorBlockPlaybackMonitorJob: Job? = null
    private var sponsorBlockNoticeJob: Job? = null
    private var sponsorBlockNoticeSequence = 0L
    private var sponsorBlockVideoId: String? = null
    private val manuallyAllowedSponsorSegments = mutableSetOf<String>()
    private var lastAutomaticallySkippedSponsorSegment: String? = null
    private val manualSponsorSeekPositions = mutableListOf<Long>()
    private var automaticSponsorSeekTarget: Pair<String, Long>? = null
    private val sponsorSeekListener = object : androidx.media3.common.Player.Listener {
        @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
        override fun onPositionDiscontinuity(
            oldPosition: androidx.media3.common.Player.PositionInfo,
            newPosition: androidx.media3.common.Player.PositionInfo,
            reason: Int,
        ) {
            if (reason != androidx.media3.common.Player.DISCONTINUITY_REASON_SEEK) return
            val id = newPosition.mediaItem?.mediaId ?: return
            val automatic = automaticSponsorSeekTarget
            automaticSponsorSeekTarget = null
            if (automatic == (id to newPosition.positionMs)) return
            if (id == _uiState.value.nowPlaying.video?.id) markManualSponsorSeek(newPosition.positionMs)
        }
    }
    private val storyboardRefreshAt = mutableMapOf<String, Long>()
    private var audioLanguageJob: Job? = null
    private var playbackRetryJob: Job? = null
    private var channelJob: Job? = null
    private val channelNavigationCache = NavigationContentCache<ChannelDetailUiState>()
    private var channelSearchJob: Job? = null
    private var homeJob: Job? = null
    private var followingFeedJob: Job? = null
    private val followingRequests = RequestEpoch()
    private var searchPagingJob: Job? = null
    private var homePagingJob: Job? = null
    private var homeCacheWriteJob: Job? = null
    private var homeRestoreJob: Job? = null
    private val homeCacheDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var channelPagingJob: Job? = null
    private var channelSearchPagingJob: Job? = null
    private var remotePlaylistJob: Job? = null
    private var remotePlaylistPagingJob: Job? = null
    private val remotePlaylistNavigationCache = NavigationContentCache<RemotePlaylistDetailUiState>()
    private var remotePlaylistGeneration = 0L
    private var remotePlaylistPagingGuard = RemotePlaylistPagingGuard()
    private var remotePlaylistLoadingMediaType: DownloadMediaType? = null
    private val extrasPagingJobs = mutableMapOf<Boolean, Job>()
    private val databaseImportJobs = mutableMapOf<String, Job>()
    private var commentRepliesJob: Job? = null
    private val commentReplyRequests = RequestEpoch()
    private var resumePromptJob: Job? = null
    private var downloadQueueRestoreJob: Job? = null
    private var offlinePlaylistSyncJob: Job? = null
    private val queuePreparation = QueuePreparationGate(viewModelScope)
    private var queuePreparationBlockedUntilMs = 0L
    private val queueMutations = SerialMutationQueue(viewModelScope)
    private var watchProgressWriteJob: Job? = null
    private var externalUrlJob: Job? = null
    private var releaseCheckJob: Job? = null
    private var libraryExportJob: Job? = null
    private val mediaExportJobs = mutableMapOf<String, Job>()
    private var youtubeImportJob: Job? = null
    private var historyMusicScanJob: Job? = null
    private val scheduledHistoryMusicIds = hashSetOf<String>()
    private var youtubeImportWorkObservationJob: Job? = null
    private var backgroundYoutubeImportWasRunning = false
    private var pcHandoffJob: Job? = null
    private var libraryLoadJob: Job? = null
    private var pluginUpdateJob: Job? = null
    private val pluginUpdatePreferences = application.getSharedPreferences(
        "grayjoy_source_update_checks", Context.MODE_PRIVATE,
    )
    private var lastPluginUpdateCheckMs = pluginUpdatePreferences.getLong("last_check", 0L)
    private val historyWriteJobs = mutableMapOf<String, Job>()
    private val historyPlaylistRuns = HistoryPlaylistRunTracker()
    private var lastHistoryPlayback: RecordedHistoryPlayback? = null
    private var homeLoadGeneration = 0L
    private var homePagerSessionId = UUID.randomUUID().toString()
    private var playbackGeneration = 0L
    private var videoOpenRequestGeneration = 0L
    private var youtubeImportGeneration = 0L
    private var playbackQueueSession: PlaybackQueueSession? = null
    private var pendingPlaybackVideoId: String? = null
    private var pendingVoicePlayback: Pair<String, Boolean>? = null
    private var voiceArtistSession: com.futo.platformplayer.compose.voice.VoiceArtistSession? = null
    private var pendingPcHandoffSeek: Pair<String, Long>? = null
    private var activePlaylistId: String? = null
        set(value) {
            field = value
            _uiState.update { state -> state.copy(temporaryPlaybackQueue = null, playbackQueueVideos = emptyList(), playbackPlaylist = value?.let { id ->
                state.playlists.firstOrNull { it.id == id }
            }) }
        }
    private var appIsForeground = false
    private var playbackVisualizationVisible = false
    private var externalNavigationRequestId = 0L
    private var suppressChromecastHandoff = false
    private var resumeLocalAfterFailedCast = false
    private var speedHoldSnapshot: SpeedHoldSnapshot? = null
    private val seekPreviewPause = com.futo.platformplayer.compose.playback.SeekPreviewPause()
    private val downloadJobs = mutableMapOf<String, Job>()
    private val downloadBatchPreparationJobs = mutableMapOf<String, Job>()
    // Old Grayjay prepares the next queued video immediately before transferring it. Keeping
    // this single-file queue prevents signed plugin URLs for later playlist items expiring.
    private val downloadPreparationSemaphore = Semaphore(1)
    private val metadataHydrationSemaphore = Semaphore(2)
    private val metadataHydrationJobs = mutableMapOf<String, Job>()
    private val metadataHydrationAttempts = mutableSetOf<String>()
    private val pendingMetadataPresentations = linkedMapOf<String, MetadataPresentationPatch>()
    private val metadataPersistenceBuffer = MetadataPersistenceBuffer()
    @Volatile private var metadataHydrationGeneration = 0L
    private var metadataHydrationPublishJob: Job? = null
    private var metadataHydrationSaveJob: Job? = null
    private val downloadPreparationStates = mutableMapOf<String, DownloadUiModel>()
    private val autoRepairedDownloadKeys = mutableSetOf<String>()
    private var appliedDownloadIndexSignature: Pair<Set<String>, Set<String>>? = null
    private var downloadLibrarySyncJob: Job? = null
    private val homeFeedCache = mutableMapOf<HomeFeedType, List<VideoUiModel>>()
    private val youtubeChartPages = object : LinkedHashMap<String, CachedHomePage>(4, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedHomePage>?): Boolean = size > 4
    }
    private val homeContinuationCache = mutableMapOf<HomeFeedType, String?>()
    private val homeHasMoreCache = mutableMapOf<HomeFeedType, Boolean>()
    private var pendingDatabaseImportUri: Uri? = null
    private var pendingDatabaseImport: LegacyGrayjayBackup? = null
    private var pendingNewPipeImport: NewPipeBackup? = null
    private val initialContent = visibleContentForSources(
        videos = content.videos,
        channels = content.channels,
        playlists = content.playlists,
        enabledSourceIds = enabledSourceIds,
    )
    private val _uiState = MutableStateFlow(
        GrayjayUiState(
            isLibraryLoading = true,
            home = HomeUiState(isLoading = true, selectedFeed = PlaybackOptions(getApplication()).homeOrder.first {
                it != HomeFeedType.Shorts || "youtube" in enabledSourceIds
            }),
            youtubeChartCategory = preferences.youtubeChartCategory,
            videos = initialContent.videos,
            libraryVideos = allVideos,
            channels = initialContent.channels,
            playlists = emptyList(),
            shuffledPlaylistIds = playlistPlaybackPreferences.shuffledIds(),
            recentPlaylists = playlistPlaybackPreferences.recent(),
            sources = engineSources.filter { profileRepository.boundSourceId(activeProfileId).let { bound -> bound == null || it.id == bound } }.map {
                it.copy(
                    isEnabled = it.id in enabledSourceIds,
                    isAuthenticated = engine.isSourceAuthenticated(it.id),
                    accountName = engine.sourceAccountName(it.id),
                    isLocked = profileRepository.boundSourceId(activeProfileId) != null,
                )
            },
            sourceFilterSelections = sourceFilterSelections.snapshot(),
            dynamicColorsEnabled = preferences.dynamicColorsEnabled,
            themeMode = preferences.themeMode,
            privateSessionEnabled = preferences.privateSessionEnabled,
            defaultPlaybackSpeed = preferences.defaultPlaybackSpeed,
            perChannelPlaybackSpeedEnabled = preferences.perChannelPlaybackSpeedEnabled,
            holdToSpeedEnabled = preferences.holdToSpeedEnabled,
            audioNormalizationEnabled = preferences.audioNormalizationEnabled,
            audioNormalizationTargetLufs = preferences.audioNormalizationTargetLufs,
            oneHandedPlayerEnabled = preferences.oneHandedPlayerEnabled,
            brainrotShortsEnabled = preferences.brainrotShortsEnabled,
            youtubeAutoplayEnabled = preferences.youtubeAutoplayEnabled,
            channelPlaybackSpeeds = preferences.channelPlaybackSpeeds(),
            videoPlaybackSpeeds = preferences.videoPlaybackSpeeds(),
            sponsorBlockEnabled = preferences.sponsorBlockEnabled,
            sponsorBlockAutomaticSkip = preferences.sponsorBlockAutomaticSkip,
            sponsorBlockSkipNoticesEnabled = preferences.sponsorBlockSkipNoticesEnabled,
            sponsorBlockCategories = preferences.sponsorBlockCategories,
            channelSponsorBlockOverrides = preferences.channelSponsorBlockOverrides(),
            videoSponsorBlockOverrides = preferences.videoSponsorBlockOverrides(),
            preferredVideoQuality = preferences.preferredVideoQuality,
            preferredAudioBitrate = preferences.preferredAudioBitrate,
            preferredAudioLanguage = preferences.preferredAudioLanguage,
            preferOriginalAudio = preferences.preferOriginalAudio,
            preferNewPipeForYoutubePlayback = preferences.preferNewPipeForYoutubePlayback,
            youtubeBackendMode = preferences.youtubeBackendMode,
            subscriptionFetchMode = preferences.subscriptionFetchMode,
            videoTitleLanguageMode = preferences.videoTitleLanguageMode,
            stickyCaptionsEnabled = preferences.stickyCaptionsEnabled,
            showRecommendations = preferences.showRecommendations,
            searchHistoryEnabled = preferences.searchHistoryEnabled,
            groupHistoryByPlaylist = preferences.groupHistoryByPlaylist,
            crashLoggingEnabled = CrashLogStore.isEnabled(application),
            crashLogsDownloadsCopy = CrashLogStore.isDownloadsCopyEnabled(application),
            keepScreenAwake = preferences.keepScreenAwake,
            pictureInPictureEnabled = preferences.pictureInPictureEnabled,
            automaticPlaylistDownloadsEnabled = preferences.automaticPlaylistDownloadsEnabled,
            otherAudioDuckingEnabled = preferences.otherAudioDuckingEnabled,
            otherAudioDuckVolumePercent = preferences.otherAudioDuckVolumePercent,
            profiles = profileRepository.profiles(),
            sourceProfilesEnabled = profileRepository.sourceProfilesEnabled(),
            sourceProfileCatalog = engineSources,
            activeProfileId = activeProfileId,
            followedCreatorIds = followedCreatorIds,
            youtubeImportSchedule = YoutubeImportScheduler.scheduleFor(
                application,
                activeProfileId,
            ),
        ),
    )
    val uiState = _uiState.asStateFlow()
    val player get() = engine.player

    init {
        terminologyStateReady = true
        CrashLogStore.setBeforeCrashHook(crashPauseHook)
        com.futo.platformplayer.compose.jobs.RunningJobs.register(crashPauseHook)
        engine.player.addListener(sponsorSeekListener)
        engine.setProfile(activeProfileId)
        engine.setAudioNormalizationTarget(preferences.audioNormalizationTargetLufs)
        engine.setAudioNormalizationEnabled(preferences.audioNormalizationEnabled)
        configureVideoTitleLanguage()
        configureYoutubeBackend()
        val initialLibraryRepository = libraryRepository
        val initialProfileId = activeProfileId
        val initialPreferences = preferences
        libraryLoadJob = viewModelScope.launch(Dispatchers.IO) {
            val snapshot = initialLibraryRepository.snapshot()
            val importedChannels = initialPreferences.loadImportedChannels()
            val savedArtwork = channelArtworkStore.load()
            val profileSources = loadSourceProfileCatalog()
            withContext(Dispatchers.Main.immediate) {
                if (
                    initialProfileId == activeProfileId &&
                    initialLibraryRepository === libraryRepository
                ) {
                    importedChannels.forEach { channel ->
                        registerRemoteChannel(channel.copy(thumbnailUrl =
                            remoteChannels[channel.id]?.thumbnailUrl?.takeIf(String::isNotBlank) ?: channel.thumbnailUrl))
                    }
                    savedArtwork.forEach { (channel, time) ->
                        registerRemoteChannel(channel)
                        channelArtworkChecks["${channel.sourceId}|${channel.id}"] = time
                    }
                    snapshot.videos.forEach(::registerRemoteChannel)
                    applyLibrarySnapshot(snapshot)
                    _uiState.update { it.copy(isLibraryLoading = false, channels = visibleKnownChannels(), sourceProfileCatalog = profileSources) }
                }
            }
        }
        viewModelScope.launch {
            engine.backendNotices.collect { notice ->
                if (notice.toBackend == null || !com.futo.platformplayer.compose.diagnostics.AdvancedOptions.showBackendChanges(getApplication())) return@collect
                Toast.makeText(
                    getApplication(),
                    getApplication<Application>().getString(R.string.backend_changed_notice, notice.fromBackend.orEmpty(), notice.toBackend),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        viewModelScope.launch {
            val completions = com.futo.platformplayer.compose.jobs.JobCompletionTracker()
            uiState.collect { state -> completions.observe(state).forEach {
                com.futo.platformplayer.compose.jobs.notifyJobFinished(getApplication(), it)
            } }
        }
        chromecastManager.onMediaEnded = {
            viewModelScope.launch(Dispatchers.Main.immediate) { skipToNext() }
        }
        observeScheduledYoutubeImports()
        allVideos.forEach(::registerRemoteChannel)
        _uiState.update { it.copy(channels = visibleKnownChannels()) }
        viewModelScope.launch {
            engine.playback.collect { playback ->
                com.futo.platformplayer.compose.background.HistoryMusicClassifier.deferForPlaybackBuffering = playback.isBuffering
                pendingVoicePlayback?.takeIf { it.first == playback.currentVideoId }?.let { request ->
                    pendingVoicePlayback = null
                    if (request.second) engine.resumePlayback() else engine.pausePlayback()
                }
                val cast = chromecastManager.state.value
                _uiState.update {
                    it.copy(
                        playback = playback.toUiState(
                            fullQueueVideoIds = playbackQueueSession
                                ?.orderedVideoIds
                                ?.toList()
                                .orEmpty(),
                        ).withChromecast(cast),
                    )
                }
                val currentId = playback.currentVideoId
                // engine.pausePlayback() publishes the old Media3 item while a newly selected
                // video/playlist is still resolving. Treating that stale item as a transition
                // cancels the new details job and can append the new queue behind the old media.
                // Wait until Media3 actually exposes the pending selection.
                val awaitingPendingSelection = pendingPlaybackVideoId?.let { it != currentId } == true
                if (
                    !awaitingPendingSelection &&
                    currentId != null &&
                    _uiState.value.nowPlaying.video?.id != currentId
                ) {
                    (findVideo(currentId) ?: engine.currentPlaybackVideo())?.let { currentVideo ->
                        clearAutoplayPreparation()
                        autoplayRecommendations = null
                        autoplayCancelledFor = null
                        recordHistory(currentVideo)
                        detailsJob?.cancel()
                        _uiState.update { state ->
                            state.copy(
                                nowPlaying = NowPlayingUiState(
                                    video = currentVideo,
                                    isLoadingExtras = true,
                                    isFollowing = preferences.isCreatorFollowed(currentVideo.creatorKey()),
                                    resumePositionFraction = currentVideo.resumePositionFraction(),
                                ),
                            )
                        }
                        scheduleResumePromptDismiss(currentVideo.id, currentVideo.resumePositionFraction())
                        applyPlaybackSpeed(currentVideo)
                        requestStoryboard(currentVideo, playbackGeneration)
                        requestSponsorBlockSegments(currentVideo)
                        detailsJob = viewModelScope.launch { loadExtras(currentVideo) }
                    }
                } else if (
                    !awaitingPendingSelection &&
                    currentId == null &&
                    engine.player.mediaItemCount == 0 &&
                    pendingPlaybackVideoId == null &&
                    _uiState.value.nowPlaying.video != null
                ) {
                    activePlaylistId = null
                    detailsJob?.cancel()
                    extrasPagingJobs.cancelAndClearJobs()
                    _uiState.update { it.copy(nowPlaying = NowPlayingUiState()) }
                }
                if (!awaitingPendingSelection) prepareQueueLookAhead(playback)
                if (!awaitingPendingSelection) updateYoutubeAutoplayCountdown()
                if (!awaitingPendingSelection && !cast.isConnected) maybeSkipSponsorSegment(
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                )
                pendingPcHandoffSeek
                    ?.takeIf { (videoId, _) -> videoId == playback.currentVideoId }
                    ?.let { (_, positionMs) ->
                        pendingPcHandoffSeek = null
                        engine.player.seekTo(positionMs.coerceAtLeast(0L))
                        engine.resumePlayback()
                    }
            }
        }
        viewModelScope.launch {
            pcLinkManager.snapshot.collect { snapshot ->
                _uiState.update {
                    it.copy(pcLink = snapshot.toUiState())
                }
            }
        }
        // Avoid creating a foreground service and HTTP server during every cold start for users
        // who have never paired a computer. Pairing starts it immediately when it is needed.
        if (pcLinkManager.snapshot.value.pairedComputers.isNotEmpty()) {
            PcLinkService.ensureRunning(application)
        }
        viewModelScope.launch {
            var previous = chromecastManager.state.value
            chromecastManager.state.collect { cast ->
                _uiState.update { state ->
                    state.copy(
                        chromecast = cast,
                        playback = state.playback.withChromecast(cast),
                    )
                }
                if (cast.isConnected) maybeSkipSponsorSegment(cast.positionMs, cast.durationMs)
                if (previous.isConnected && !cast.isConnected) {
                    if (suppressChromecastHandoff) {
                        suppressChromecastHandoff = false
                    } else {
                        handoffChromecastToLocal(previous)
                    }
                } else if (
                    previous.isConnecting &&
                    !cast.isConnecting &&
                    !cast.isConnected &&
                    resumeLocalAfterFailedCast
                ) {
                    if (!engine.playback.value.isPlaying) engine.togglePlayback()
                    resumeLocalAfterFailedCast = false
                }
                if (cast.isConnected) resumeLocalAfterFailedCast = false
                previous = cast
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(5_000)
                downloadStore.refreshStorageStatus()
                // Timeline and mini-player clocks read Media3 locally. Only the much less frequent
                // history checkpoint belongs in the root state, otherwise every wide tablet page
                // and its navigation chrome recomposes once per second during playback.
                if (engine.playback.value.currentVideoId != null) {
                    persistCurrentPlaybackProgress()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            delay(STARTUP_BACKGROUND_WORK_DELAY_MS)
            downloadStore.downloads.collect {
                libraryLoadJob?.join()
                syncDownloadState()
            }
        }
        viewModelScope.launch {
            delay(STARTUP_BACKGROUND_WORK_DELAY_MS)
            val store = withContext(Dispatchers.IO) { downloadStore }
            store.storageStatus.collect { storage ->
                _uiState.update { state ->
                    state.copy(
                        downloadStorage = DownloadStorageUiState(
                            availableBytes = storage.availableBytes,
                            requiredFreeBytes = storage.requiredFreeBytes,
                            isWarning = storage.isWarning,
                            downloadsPaused = storage.downloadsPaused,
                        ),
                    )
                }
                syncDownloadState()
            }
        }
        restoreDownloadQueue()
        scheduleOfflinePlaylistSync()
        restoreCachedHome()
    }

    fun setDynamicColorsEnabled(enabled: Boolean) {
        preferences.dynamicColorsEnabled = enabled
        _uiState.update { it.copy(dynamicColorsEnabled = enabled) }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        preferences.themeMode = if (enabled) ThemeMode.Dark else ThemeMode.Light
        _uiState.update { it.copy(themeMode = preferences.themeMode) }
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        _uiState.update { it.copy(themeMode = preferences.themeMode) }
    }

    fun setPrivateSessionEnabled(enabled: Boolean) {
        if (enabled != preferences.privateSessionEnabled) {
            historyPlaylistRuns.reset()
            lastHistoryPlayback = null
        }
        if (enabled) com.futo.platformplayer.compose.voice.VoiceAccess.stopListening(getApplication())
        preferences.privateSessionEnabled = enabled
        _uiState.update { it.copy(privateSessionEnabled = enabled) }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        preferences.defaultPlaybackSpeed = speed
        _uiState.update { it.copy(defaultPlaybackSpeed = preferences.defaultPlaybackSpeed) }
        applyPlaybackSpeed(_uiState.value.nowPlaying.video)
    }

    fun setPerChannelPlaybackSpeedEnabled(enabled: Boolean) {
        preferences.perChannelPlaybackSpeedEnabled = enabled
        _uiState.update {
            it.copy(perChannelPlaybackSpeedEnabled = preferences.perChannelPlaybackSpeedEnabled)
        }
        applyPlaybackSpeed(_uiState.value.nowPlaying.video)
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        if (preferences.sponsorBlockEnabled == enabled) return
        preferences.sponsorBlockEnabled = enabled
        _uiState.update { it.copy(sponsorBlockEnabled = enabled) }
        requestSponsorBlockSegments(_uiState.value.nowPlaying.video)
    }

    fun setSponsorBlockAutomaticSkip(enabled: Boolean) {
        preferences.sponsorBlockAutomaticSkip = enabled
        _uiState.update { it.copy(sponsorBlockAutomaticSkip = enabled, sponsorBlockManualSegment = null) }
    }

    fun skipCurrentSponsorSegment() {
        val segment = _uiState.value.sponsorBlockManualSegment ?: return
        val video = _uiState.value.nowPlaying.video ?: return
        val cast = chromecastManager.state.value
        val position = if (cast.isConnected) cast.positionMs else engine.player.currentPosition
        if (video.id != sponsorBlockVideoId || !segment.contains(position)) return
        val duration = if (cast.isConnected) cast.durationMs else engine.player.duration
        val target = segment.endMs.coerceAtMost(duration.takeIf { it > 0L } ?: segment.endMs)
        lastAutomaticallySkippedSponsorSegment = segment.id
        if (cast.isConnected) chromecastManager.seekTo(target)
        else {
            automaticSponsorSeekTarget = video.id to target
            engine.player.seekTo(target)
        }
        _uiState.update { it.copy(sponsorBlockManualSegment = null) }
        showSponsorBlockSkipNotice(segment.category)
    }

    fun setSponsorBlockSkipNoticesEnabled(enabled: Boolean) {
        if (preferences.sponsorBlockSkipNoticesEnabled == enabled) return
        preferences.sponsorBlockSkipNoticesEnabled = enabled
        if (!enabled) {
            sponsorBlockNoticeJob?.cancel()
            sponsorBlockNoticeJob = null
        }
        _uiState.update { state ->
            state.copy(
                sponsorBlockSkipNoticesEnabled = enabled,
                nowPlaying = if (enabled) state.nowPlaying else state.nowPlaying.copy(
                    sponsorBlockSkipNotice = null,
                ),
            )
        }
    }

    fun setSponsorBlockCategories(categories: Set<SponsorBlockCategory>) {
        if (preferences.sponsorBlockCategories == categories) return
        preferences.sponsorBlockCategories = categories
        _uiState.update { it.copy(sponsorBlockCategories = preferences.sponsorBlockCategories) }
        requestSponsorBlockSegments(_uiState.value.nowPlaying.video)
    }

    fun setChannelSponsorBlockOverride(channelId: String, rule: SponsorBlockRule?) {
        if (preferences.channelSponsorBlockOverrides()[channelId] == rule) return
        preferences.setChannelSponsorBlockOverride(channelId, rule)
        _uiState.update {
            it.copy(channelSponsorBlockOverrides = preferences.channelSponsorBlockOverrides())
        }
        if (_uiState.value.nowPlaying.video?.creatorKey() == channelId) {
            requestSponsorBlockSegments(_uiState.value.nowPlaying.video)
        }
    }

    fun setVideoSponsorBlockOverride(videoId: String, rule: SponsorBlockRule?) {
        if (preferences.videoSponsorBlockOverrides()[videoId] == rule) return
        preferences.setVideoSponsorBlockOverride(videoId, rule)
        _uiState.update {
            it.copy(videoSponsorBlockOverrides = preferences.videoSponsorBlockOverrides())
        }
        if (_uiState.value.nowPlaying.video?.id == videoId) {
            requestSponsorBlockSegments(_uiState.value.nowPlaying.video)
        }
    }

    fun setBrainrotShortsEnabled(enabled: Boolean) {
        preferences.brainrotShortsEnabled = enabled
        if (!enabled) clearShortsPrefetch()
        _uiState.update { it.copy(brainrotShortsEnabled = enabled) }
    }

    fun setHoldToSpeedEnabled(enabled: Boolean) {
        preferences.holdToSpeedEnabled = enabled
        _uiState.update { it.copy(holdToSpeedEnabled = preferences.holdToSpeedEnabled) }
        if (!enabled) endSpeedHold()
    }

    fun setAudioNormalizationEnabled(enabled: Boolean) {
        preferences.audioNormalizationEnabled = enabled
        _uiState.update { it.copy(audioNormalizationEnabled = enabled) }
        engine.setAudioNormalizationEnabled(enabled)
    }

    fun setAudioNormalizationTarget(targetLufs: Int) {
        if (targetLufs != -32 && targetLufs != -14) return
        preferences.audioNormalizationTargetLufs = targetLufs
        _uiState.update { it.copy(audioNormalizationTargetLufs = targetLufs) }
        engine.setAudioNormalizationTarget(targetLufs)
    }

    fun setOneHandedPlayerEnabled(enabled: Boolean) {
        preferences.oneHandedPlayerEnabled = enabled
        _uiState.update { it.copy(oneHandedPlayerEnabled = enabled) }
    }

    fun setPreferredVideoQuality(height: Int) {
        clearShortsPrefetch()
        preferences.preferredVideoQuality = height
        _uiState.update { it.copy(preferredVideoQuality = preferences.preferredVideoQuality) }
        engine.setVideoQuality(playbackQuality(getApplication(), height).takeIf { it > 0 })
    }

    fun setPreferredAudioBitrate(bitrate: Int) {
        preferences.preferredAudioBitrate = bitrate
        _uiState.update { it.copy(preferredAudioBitrate = preferences.preferredAudioBitrate) }
    }

    fun setPreferredAudioLanguage(language: String) {
        clearShortsPrefetch()
        preferences.preferredAudioLanguage = language
        _uiState.update {
            it.copy(preferredAudioLanguage = preferences.preferredAudioLanguage)
        }
        setAudioLanguage(null)
    }

    fun setPreferOriginalAudio(enabled: Boolean) {
        clearShortsPrefetch()
        preferences.preferOriginalAudio = enabled
        _uiState.update { it.copy(preferOriginalAudio = enabled) }
        setAudioLanguage(null)
    }

    fun setPreferNewPipeForYoutubePlayback(enabled: Boolean) {
        setYoutubeBackendMode(
            if (enabled) YoutubeBackendMode.NewPipe else YoutubeBackendMode.Grayjay,
        )
    }

    fun setYoutubeBackendMode(mode: YoutubeBackendMode) {
        if (preferences.youtubeBackendMode == mode) return
        preferences.youtubeBackendMode = mode
        configureYoutubeBackend()
        _uiState.update {
            it.copy(
                youtubeBackendMode = mode,
                preferNewPipeForYoutubePlayback = mode == YoutubeBackendMode.NewPipe,
            )
        }
        invalidateBackendDependentContent()
    }

    fun setSubscriptionFetchMode(mode: SubscriptionFetchMode) {
        if (preferences.subscriptionFetchMode == mode) return
        preferences.subscriptionFetchMode = mode
        configureYoutubeBackend()
        _uiState.update { it.copy(subscriptionFetchMode = mode) }
        invalidateSubscriptionFeedCaches()
        _uiState.update { state -> state.copy(subscriptionVideos = emptyList()) }
        if (_uiState.value.home.selectedFeed.isSubscriptionBased()) {
            loadHome(_uiState.value.home.selectedFeed, forceRefresh = true)
        }
    }

    private fun invalidateSubscriptionFeedCaches() {
        listOf(HomeFeedType.Subscriptions, HomeFeedType.Shorts).forEach { feed ->
            homeFeedCache.remove(feed)
            homeContinuationCache.remove(feed)
            homeHasMoreCache.remove(feed)
            HomeSessionCache.removeFeed(activeProfileId, feed)
        }
        removeHomeDiskCache(setOf(HomeFeedType.Subscriptions, HomeFeedType.Shorts))
    }

    private fun invalidateBackendDependentContent() {
        searchRequests.next()
        clearNavigationContentCaches()
        invalidateFollowingFeed()
        homeJob?.cancel()
        homePagingJob?.cancel()
        homeCacheWriteJob?.cancel()
        searchJob?.cancel()
        searchPagingJob?.cancel()
        suggestionJob?.cancel()
        homeFeedCache.clear()
        youtubeChartPages.clear()
        homeContinuationCache.clear()
        homeHasMoreCache.clear()
        HomeFeedType.entries.forEach { feed ->
            HomeSessionCache.removeFeed(activeProfileId, feed)
        }
        removeHomeDiskCache(HomeFeedType.entries.toSet())
        val selectedFeed = _uiState.value.home.selectedFeed
        val searchQuery = _uiState.value.search.query
        val subscriptionTotal = visibleKnownChannels().count { channel ->
            channel.id in followedCreatorIds && channel.sourceId in enabledSourceIds
        }
        _uiState.update { state ->
            state.copy(
                subscriptionVideos = emptyList(),
                home = HomeUiState(
                    selectedFeed = selectedFeed,
                    isLoading = true,
                    subscriptionsTotal = if (selectedFeed == HomeFeedType.Subscriptions) {
                        subscriptionTotal
                    } else {
                        0
                    },
                ),
                // Results and continuations are backend-owned. Preserve only what the user typed.
                search = SearchUiState(query = searchQuery),
            )
        }
        loadHome(selectedFeed, forceRefresh = true)
    }

    fun setVideoTitleLanguageMode(mode: VideoTitleLanguageMode) {
        if (preferences.videoTitleLanguageMode == mode) return
        preferences.videoTitleLanguageMode = mode
        _uiState.update { it.copy(videoTitleLanguageMode = mode) }
        configureVideoTitleLanguage()
        clearNavigationContentCaches()
        // Existing cached titles reflect the old request locale. Keep the current screen stable,
        // and make the next explicit feed/search/channel load use the selected policy.
        invalidateSubscriptionFeedCaches()
    }

    private fun configureVideoTitleLanguage() {
        engine.configureVideoTitleLanguage(
            preferOriginal = preferences.videoTitleLanguageMode == VideoTitleLanguageMode.Original,
            languageTag = AppLanguageManager.effectiveLanguageTag(getApplication()),
        )
    }

    private fun configureYoutubeBackend() {
        clearShortsPrefetch()
        engine.configureYoutubeBackend(
            useNewPipe = preferences.youtubeBackendMode == YoutubeBackendMode.NewPipe,
            subscriptionFetchMode = when (preferences.subscriptionFetchMode) {
                SubscriptionFetchMode.Fast -> YoutubeSubscriptionFetchMode.Fast
                SubscriptionFetchMode.Complete -> YoutubeSubscriptionFetchMode.Complete
            },
        )
    }

    fun refreshVideoTitleLanguageConfiguration() = configureVideoTitleLanguage()

    fun setStickyCaptionsEnabled(enabled: Boolean) {
        preferences.stickyCaptionsEnabled = enabled
        _uiState.update { it.copy(stickyCaptionsEnabled = enabled) }
    }

    fun setShowRecommendations(enabled: Boolean) {
        preferences.showRecommendations = enabled
        _uiState.update { state ->
            state.copy(
                showRecommendations = enabled,
                nowPlaying = if (enabled) state.nowPlaying else state.nowPlaying.copy(
                    recommendations = emptyList(),
                    recommendationsAvailable = false,
                ),
            )
        }
        if (enabled) {
            _uiState.value.nowPlaying.video?.let { video ->
                detailsJob?.cancel()
                detailsJob = viewModelScope.launch { loadExtras(video) }
            }
        }
    }

    fun setSearchHistoryEnabled(enabled: Boolean) {
        preferences.searchHistoryEnabled = enabled
        _uiState.update { it.copy(searchHistoryEnabled = enabled) }
    }

    fun setGroupHistoryByPlaylist(enabled: Boolean) {
        preferences.groupHistoryByPlaylist = enabled
        _uiState.update { it.copy(groupHistoryByPlaylist = enabled) }
    }

    fun setCrashLoggingEnabled(enabled: Boolean) {
        CrashLogStore.setEnabled(getApplication(), enabled)
        _uiState.update { it.copy(crashLoggingEnabled = enabled) }
    }

    fun setCrashLogsDownloadsCopy(enabled: Boolean) {
        CrashLogStore.setDownloadsCopyEnabled(getApplication(), enabled)
        _uiState.update { it.copy(crashLogsDownloadsCopy = enabled) }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        preferences.keepScreenAwake = enabled
        _uiState.update { it.copy(keepScreenAwake = enabled) }
    }

    fun setPictureInPictureEnabled(enabled: Boolean) {
        preferences.pictureInPictureEnabled = enabled
        _uiState.update { it.copy(pictureInPictureEnabled = enabled) }
    }

    fun setAutomaticPlaylistDownloadsEnabled(enabled: Boolean) {
        preferences.automaticPlaylistDownloadsEnabled = enabled
        _uiState.update { it.copy(automaticPlaylistDownloadsEnabled = enabled) }
        if (enabled) scheduleOfflinePlaylistSync() else offlinePlaylistSyncJob?.cancel()
    }

    fun setOtherAudioDuckingEnabled(enabled: Boolean) {
        preferences.otherAudioDuckingEnabled = enabled
        _uiState.update { it.copy(otherAudioDuckingEnabled = enabled) }
        engine.setOtherAudioDucking(enabled, preferences.otherAudioDuckVolumePercent)
    }

    fun setOtherAudioDuckVolumePercent(percent: Int) {
        preferences.otherAudioDuckVolumePercent = percent
        _uiState.update {
            it.copy(otherAudioDuckVolumePercent = preferences.otherAudioDuckVolumePercent)
        }
        engine.setOtherAudioDucking(
            preferences.otherAudioDuckingEnabled,
            preferences.otherAudioDuckVolumePercent,
        )
    }

    fun pairComputerFromQr(payload: String): Boolean {
        val paired = pcLinkManager.pair(payload)
        if (paired) PcLinkService.ensureRunning(getApplication())
        return paired
    }

    fun removePairedComputer(computerId: String) {
        pcLinkManager.remove(computerId)
        if (pcLinkManager.snapshot.value.pairedComputers.isEmpty()) {
            PcLinkService.stop(getApplication())
        }
    }

    fun toggleComputerPlayback(computerId: String) {
        val playback = pcLinkManager.snapshot.value.activePlayback
            ?.takeIf { it.computerId == computerId }
            ?: return
        pcLinkManager.enqueueCommand(
            computerId,
            if (playback.isPlaying) PcRemoteCommandType.Pause else PcRemoteCommandType.Play,
        )
    }

    fun skipComputerPlaybackPrevious(computerId: String) {
        pcLinkManager.enqueueCommand(computerId, PcRemoteCommandType.Previous)
    }

    fun skipComputerPlaybackNext(computerId: String) {
        pcLinkManager.enqueueCommand(computerId, PcRemoteCommandType.Next)
    }

    fun seekComputerPlayback(computerId: String, positionMs: Long) {
        val durationMs = pcLinkManager.snapshot.value.activePlayback
            ?.takeIf { it.computerId == computerId }
            ?.durationMs
            ?: return
        if (durationMs <= 0L) return
        pcLinkManager.enqueueCommand(
            computerId,
            PcRemoteCommandType.Seek,
            positionMs.coerceIn(0L, durationMs),
        )
    }

    fun playFromComputer(computerId: String) {
        val playback = pcLinkManager.snapshot.value.activePlayback
            ?.takeIf { it.computerId == computerId }
            ?: return
        pcHandoffJob?.cancel()
        pcHandoffJob = viewModelScope.launch {
            try {
                val playlistTransferred = if (
                    playback.kind == PcMediaKind.Playlist &&
                    playback.playlistUrl.isNotBlank()
                ) {
                    runCatching { handoffPcPlaylist(playback) }.getOrElse { error ->
                        Log.w("GrayjayViewModel", "PC playlist handoff failed; using current video.", error)
                        false
                    }
                } else {
                    false
                }
                val transferred = playlistTransferred || handoffPcVideo(playback)
                if (transferred) {
                    pcLinkManager.enqueueCommand(playback.computerId, PcRemoteCommandType.Pause)
                } else {
                    Toast.makeText(
                        getApplication(),
                        R.string.pc_transfer_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "PC playback handoff failed.", error)
                Toast.makeText(
                    getApplication(),
                    R.string.pc_transfer_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private suspend fun handoffPcPlaylist(playback: PcPlaybackState): Boolean {
        val route = engine.routeUrl(playback.playlistUrl, enabledSourceIds)
            ?.takeIf { it.kind == EngineUrlKind.Playlist }
            ?: return false
        val playlist = PlaylistUiModel(
            id = route.url,
            title = playback.title.ifBlank { externalContentLabel(route.url) },
            description = "",
            videoIds = emptyList(),
            sourceId = route.sourceId,
        )
        val details = engine.loadPlaylist(playlist)
        val videos = details.videos.map { it.withPersistedLibraryState() }.toMutableList()
        var continuationId = details.continuationId
        var hasMore = details.hasMore
        var pagesWithoutNewVideos = 0
        while (hasMore && continuationId != null && pagesWithoutNewVideos < 2) {
            val page = engine.loadMoreChannel(continuationId)
            val known = videos.mapTo(mutableSetOf(), VideoUiModel::id)
            val additions = page.videos
                .map { it.withPersistedLibraryState() }
                .filterNot { it.id in known }
            if (additions.isEmpty()) pagesWithoutNewVideos += 1 else pagesWithoutNewVideos = 0
            videos += additions
            continuationId = page.continuationId
            hasMore = page.hasMore
        }
        if (videos.isEmpty()) return false
        videos.forEach { video ->
            remoteVideos[video.id] = video
            registerRemoteChannel(video)
        }
        val current = videos.firstOrNull { video ->
            sameYoutubeVideo(video.contentUrl, playback.videoUrl) ||
                sameYoutubeVideo(video.shareUrl, playback.videoUrl) ||
                sameYoutubeVideo(video.id, playback.videoUrl)
        } ?: videos.first()
        val queueIds = playlistQueueFrom(videos.map(VideoUiModel::id), current.id)
        if (queueIds.isEmpty()) return false
        _uiState.update { state ->
            state.copy(
                channels = visibleKnownChannels(),
                remotePlaylistDetail = RemotePlaylistDetailUiState(
                    playlist = details.playlist.copy(videoIds = videos.map(VideoUiModel::id)),
                    videos = videos,
                    continuationId = continuationId,
                    hasMore = hasMore,
                ),
            )
        }
        pendingPcHandoffSeek = current.id to playback.positionMs
        activePlaylistId = null
        startQueue(queueIds)
        publishExternalNavigation(ExternalNavigationKind.Video, current.id)
        return true
    }

    private suspend fun handoffPcVideo(playback: PcPlaybackState): Boolean {
        val normalizedUrl = playback.videoUrl.trim()
        if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
            return false
        }
        val route = engine.routeUrl(normalizedUrl, enabledSourceIds)
            ?.takeIf { it.kind == EngineUrlKind.Video }
            ?: return false
        val source = _uiState.value.sources.firstOrNull { it.id == route.sourceId }
        val sourceName = source?.name ?: route.sourceId.replaceFirstChar(Char::uppercase)
        val seedVideo = VideoUiModel(
            id = route.url,
            title = playback.videoTitle.ifBlank {
                playback.title
            },
            creator = sourceName,
            metadata = "",
            duration = "",
            sourceId = route.sourceId,
            contentUrl = route.url,
            shareUrl = route.url,
            sourceName = sourceName,
            sourceIconUrl = source?.iconUrl.orEmpty(),
        )
        val video = if (seedVideo.title.isBlank()) {
            resolveForPlayback(seedVideo, activeProfileId)
        } else {
            seedVideo
        }
        remoteVideos[video.id] = video
        pendingPcHandoffSeek = video.id to playback.positionMs
        publishExternalNavigation(ExternalNavigationKind.Video, video.id)
        openVideoInternal(video.id)
        return true
    }

    private fun restoreCachedHome() {
        homeRestoreJob?.cancel()
        val session = HomeSessionCache.get(activeProfileId)
        if (session != null && restoreHomeFromSession(session)) return
        val profile = activeProfileId
        val repository = homeCacheRepository
        val generation = homeLoadGeneration
        _uiState.update { it.copy(home = it.home.copy(isLoading = true)) }
        homeRestoreJob = viewModelScope.launch {
            val snapshot = withContext(homeCacheDispatcher) { repository.load() }
            if (profile != activeProfileId || generation != homeLoadGeneration) return@launch
            if (snapshot == null || !restoreHomeFromSession(snapshot)) {
                loadHome(_uiState.value.home.selectedFeed, forceRefresh = false)
            }
        }
    }

    private fun restoreHomeFromSession(cachedSnapshot: CachedHomeSnapshot): Boolean {
        val snapshot = cachedSnapshot.forPagerSession(homePagerSessionId)
            .forTrendingKey(youtubeChartCacheKey(getApplication(), preferences.youtubeChartCategory))
        HomeSessionCache.put(activeProfileId, snapshot)
        val selectedFeed = _uiState.value.home.selectedFeed
        homeFeedCache.clear()
        youtubeChartPages.clear()
        homeContinuationCache.clear()
        homeHasMoreCache.clear()
        snapshot.pages.forEach { (feed, page) ->
            val videos = page.videos
                .map { it.withPersistedLibraryState() }
                .withKnownChannelPresentation()
            homeFeedCache[feed] = videos
            if (feed == HomeFeedType.Trending) youtubeChartPages["$activeProfileId|${snapshot.trendingKey}"] = page.copy(videos = videos)
            homeContinuationCache[feed] = page.continuationId
            homeHasMoreCache[feed] = page.hasMore
            videos.forEach { video ->
                remoteVideos[video.id] = video
                registerRemoteChannel(video)
            }
        }
        val page = snapshot.pages[selectedFeed] ?: return false
        val subscriptionCount = if (selectedFeed == HomeFeedType.Subscriptions) {
            followedCreatorIds.size
        } else {
            0
        }
        _uiState.update { state ->
            state.copy(
                channels = visibleKnownChannels(),
                subscriptionVideos = homeFeedCache[HomeFeedType.Subscriptions].orEmpty(),
                home = HomeUiState(
                    selectedFeed = selectedFeed,
                    videos = videosForHomeFeed(
                        selectedFeed,
                        homeFeedCache[selectedFeed].orEmpty(),
                    ),
                    continuationId = page.continuationId,
                    hasMore = page.hasMore,
                    subscriptionsLoaded = subscriptionCount,
                    subscriptionsTotal = subscriptionCount,
                ),
            )
        }
        return page.videos.isNotEmpty()
    }

    private fun saveHomeToSession(selectedFeed: HomeFeedType = _uiState.value.home.selectedFeed) {
        if (homeFeedCache.isEmpty()) return
        val snapshot = CachedHomeSnapshot(
                selectedFeed = selectedFeed,
                pagerSessionId = homePagerSessionId,
                trendingKey = youtubeChartCacheKey(getApplication(), preferences.youtubeChartCategory),
                pages = homeFeedCache.mapValues { (feed, videos) ->
                    CachedHomePage(
                        videos = videos,
                        continuationId = homeContinuationCache[feed],
                        hasMore = homeHasMoreCache[feed] == true,
                    )
                },
        )
        HomeSessionCache.put(activeProfileId, snapshot)
        val repository = homeCacheRepository
        homeCacheWriteJob?.cancel()
        homeCacheWriteJob = viewModelScope.launch(homeCacheDispatcher) {
            // Coalesce rapid paging/metadata updates before encoding the full snapshot.
            delay(600L)
            repository.save(snapshot)
        }
    }

    private fun removeHomeDiskCache(feeds: Set<HomeFeedType>) {
        homeCacheWriteJob?.cancel()
        val repository = homeCacheRepository
        viewModelScope.launch(homeCacheDispatcher) { repository.removeFeeds(feeds) }
    }

    fun selectYoutubeChartCategory(category: com.futo.platformplayer.backend.YoutubeChartCategory) {
        if (preferences.youtubeChartCategory == category) return
        val isTrending = _uiState.value.home.selectedFeed == HomeFeedType.Trending && _uiState.value.home.browseSourceId == null
        if (isTrending) { homeJob?.cancel(); homePagingJob?.cancel(); ++homeLoadGeneration }
        preferences.youtubeChartCategory = category
        val cached = youtubeChartPages["$activeProfileId|${youtubeChartCacheKey(getApplication(), category)}"]
        homeFeedCache.remove(HomeFeedType.Trending)
        homeContinuationCache.remove(HomeFeedType.Trending)
        homeHasMoreCache.remove(HomeFeedType.Trending)
        HomeSessionCache.removeFeed(activeProfileId, HomeFeedType.Trending)
        removeHomeDiskCache(setOf(HomeFeedType.Trending))
        if (cached != null) {
            homeFeedCache[HomeFeedType.Trending] = cached.videos
            homeContinuationCache[HomeFeedType.Trending] = cached.continuationId
            homeHasMoreCache[HomeFeedType.Trending] = cached.hasMore
        }
        _uiState.update { state -> state.copy(youtubeChartCategory = category,
            home = if (isTrending)
                state.home.copy(videos = cached?.videos.orEmpty(), hasMore = cached?.hasMore == true,
                    continuationId = cached?.continuationId, errorMessage = null, isLoading = cached == null, isRefreshing = false, isLoadingMore = false)
            else state.home) }
        if (isTrending) {
            if (cached == null) loadHome(HomeFeedType.Trending, forceRefresh = true) else saveHomeToSession()
        }
    }

    fun selectHomeFeed(feed: HomeFeedType) {
        if (_uiState.value.usesMusicPresentation()) {
            if (_uiState.value.home.musicSections.isEmpty() && !_uiState.value.home.isLoading) loadMusicHome(false)
            return
        }
        homeRestoreJob?.cancel()
        if (_uiState.value.home.selectedFeed == feed && _uiState.value.home.browseSourceId == null &&
            !_uiState.value.home.isLoading && _uiState.value.home.videos.isNotEmpty()) return
        homeJob?.cancel()
        homePagingJob?.cancel()
        ++homeLoadGeneration
        val cached = homeFeedCache[feed]
        if (!cached.isNullOrEmpty()) {
            val presentedCache = cached.withKnownChannelPresentation()
            homeFeedCache[feed] = presentedCache
            val cachedSubscriptionCount = if (feed == HomeFeedType.Subscriptions) {
                visibleKnownChannels().count { channel ->
                    channel.id in followedCreatorIds && channel.sourceId in enabledSourceIds
                }
            } else {
                0
            }
            _uiState.update {
                it.copy(
                    home = HomeUiState(
                        selectedFeed = feed,
                        videos = videosForHomeFeed(feed, presentedCache),
                        continuationId = homeContinuationCache[feed],
                        hasMore = homeHasMoreCache[feed] == true,
                        subscriptionsLoaded = cachedSubscriptionCount,
                        subscriptionsTotal = cachedSubscriptionCount,
                    ),
                )
            }
            // A tab selection changes no cached videos. Avoid serializing all feeds just to
            // remember a navigation choice; the in-process snapshot is sufficient here.
            HomeSessionCache.get(activeProfileId)?.let { snapshot ->
                HomeSessionCache.put(activeProfileId, snapshot.copy(selectedFeed = feed))
            }
        } else {
            loadHome(feed, forceRefresh = false)
        }
    }

    fun refreshHome() {
        val home = _uiState.value.home
        val sourceId = home.browseSourceId
        val groupId = home.browseGroupId
        val optionValue = home.browseOptionValue
        if (sourceId != null && groupId != null && optionValue != null) {
            loadHomeBrowse(sourceId, groupId, optionValue, forceRefresh = true)
        } else if (sourceId == null) {
            loadHome(home.selectedFeed, forceRefresh = true)
        }
    }

    fun loadFollowingComplete(forceRefresh: Boolean = false) {
        val state = _uiState.value
        if (state.followingFeedLoading || (state.followingFeedLoaded && !forceRefresh)) return
        val profile = activeProfileId
        val sources = enabledSourceIds.toSet()
        val followedChannels = visibleKnownChannels().filter { channel ->
            channel.id in followedCreatorIds && channel.sourceId in enabledSourceIds
        }
        followingFeedJob?.cancel()
        val request = followingRequests.next()
        if (!state.isLibraryLoading && followedChannels.isEmpty()) {
            _uiState.update { it.copy(
                followingVideos = emptyList(),
                followingFeedLoaded = true,
                followingFeedLoading = false,
                followingFeedCompleted = 0,
                followingFeedTotal = 0,
                followingFeedError = null,
            ) }
            return
        }
        _uiState.update {
            it.copy(
                followingFeedLoading = true,
                followingFeedCompleted = 0,
                followingFeedTotal = followedChannels.size,
                followingFeedError = null,
            )
        }
        followingFeedJob = viewModelScope.launch {
            try {
                val page = engine.loadHome(
                    feed = HomeFeedType.Subscriptions,
                    enabledSourceIds = sources,
                    followedChannels = followedChannels,
                    onSubscriptionProgress = { completed, total ->
                        _uiState.update { current ->
                            // Progress-only state invalidates the complete navigation tree. Eight
                            // meaningful updates keep feedback useful without making low-end
                            // devices recompose dozens of times while JS parsers are also busy.
                            val step = (total / 8).coerceAtLeast(1)
                            if (!followingRequests.isCurrent(request) || !current.followingFeedLoading ||
                                (completed < total && completed - current.followingFeedCompleted < step)
                            ) current else current.copy(
                                followingFeedCompleted = completed,
                                followingFeedTotal = maxOf(total, followedChannels.size),
                            )
                        }
                    },
                    forceCompleteSubscriptions = true,
                )
                currentCoroutineContext().ensureActive()
                if (!followingRequests.isCurrent(request) || activeProfileId != profile || enabledSourceIds != sources) return@launch
                val videos = page.videos
                    .map { it.withPersistedLibraryState() }
                    .withKnownChannelPresentation(followedChannels)
                    .distinctBy(VideoUiModel::id)
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                _uiState.update {
                    it.copy(
                        channels = visibleKnownChannels(),
                        followingVideos = videos,
                        followingFeedLoaded = true,
                        followingFeedLoading = false,
                        followingFeedCompleted = followedChannels.size,
                        followingFeedTotal = followedChannels.size,
                        followingFeedError = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                if (!followingRequests.isCurrent(request) || activeProfileId != profile) return@launch
                _uiState.update {
                    it.copy(
                        followingFeedLoading = false,
                        followingFeedError = friendlyError(error, R.string.home_feed_refresh_failed),
                    )
                }
            }
        }
    }

    private fun invalidateFollowingFeed() {
        followingRequests.next()
        followingFeedJob?.cancel()
        _uiState.update {
            it.copy(
                followingVideos = emptyList(),
                followingFeedLoaded = false,
                followingFeedLoading = false,
                followingFeedCompleted = 0,
                followingFeedTotal = 0,
                followingFeedError = null,
            )
        }
    }

    fun selectHomeBrowseTab(sourceId: String, groupId: String) {
        val source = _uiState.value.sources.firstOrNull {
            it.id == sourceId && it.isEnabled
        } ?: return
        val group = source.filterGroups.firstOrNull {
            it.id == groupId && "home" in it.scopes
        } ?: return
        homeRestoreJob?.cancel()
        homeJob?.cancel()
        homePagingJob?.cancel()
        ++homeLoadGeneration
        _uiState.update { state ->
            state.copy(
                home = HomeUiState(
                    selectedFeed = HomeFeedType.ForYou,
                    browseSourceId = source.id,
                    browseGroupId = group.id,
                ),
            )
        }
    }

    fun selectHomeBrowseOption(sourceId: String, groupId: String, value: String) {
        val source = _uiState.value.sources.firstOrNull {
            it.id == sourceId && it.isEnabled
        } ?: return
        val group = source.filterGroups.firstOrNull {
            it.id == groupId && "home" in it.scopes
        } ?: return
        val option = group.options.firstOrNull { it.value == value } ?: return
        sourceFilterSelections.getOrPut(sourceId) { mutableMapOf() }[groupId] = value
        _uiState.update {
            it.copy(sourceFilterSelections = sourceFilterSelections.snapshot())
        }
        loadHomeBrowse(sourceId, groupId, value, forceRefresh = false, option.label)
    }

    fun setSourceFilterSelection(sourceId: String, groupId: String, value: String) {
        val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        val group = source.filterGroups.firstOrNull { it.id == groupId } ?: return
        if (group.options.none { it.value == value }) return
        sourceFilterSelections.getOrPut(sourceId) { mutableMapOf() }[groupId] = value
        _uiState.update {
            it.copy(sourceFilterSelections = sourceFilterSelections.snapshot())
        }
    }

    private fun selectedSourceFilters(
        scope: String,
        sourceIds: Set<String>,
    ): Map<String, Map<String, List<String>>> = _uiState.value.sources
        .asSequence()
        .filter { it.id in sourceIds }
        .mapNotNull { source ->
            val selected = source.filterGroups
                .filter { scope in it.scopes }
                .associate { group ->
                    val value = sourceFilterSelections[source.id]?.get(group.id)
                        ?: group.defaultValue
                    group.id to listOf(value)
                }
            source.id.takeIf { selected.isNotEmpty() }?.let { it to selected }
        }
        .toMap()

    private fun Map<String, MutableMap<String, String>>.snapshot(): Map<String, Map<String, String>> =
        mapValues { (_, values) -> values.toMap() }

    private fun loadHome(feed: HomeFeedType, forceRefresh: Boolean, preserveCachedItems: Boolean = false) {
        if (_uiState.value.usesMusicPresentation()) {
            loadMusicHome(forceRefresh)
            return
        }
        homeRestoreJob?.cancel()
        if (forceRefresh) {
            HomeSessionCache.removeFeed(activeProfileId, feed)
            removeHomeDiskCache(setOf(feed))
            if (feed == HomeFeedType.Trending) youtubeChartPages.remove("$activeProfileId|${youtubeChartCacheKey(getApplication(), preferences.youtubeChartCategory)}")
        }
        homeJob?.cancel()
        homePagingJob?.cancel()
        val loadGeneration = ++homeLoadGeneration
        // Once the library is ready, an empty follow list is a final result for both
        // subscription tabs. Do not publish a transient loading state or start a resolver.
        if (feed.isSubscriptionBased() && !_uiState.value.isLibraryLoading && followedCreatorIds.isEmpty()) {
            homeFeedCache.remove(feed)
            homeContinuationCache.remove(feed)
            homeHasMoreCache.remove(feed)
            _uiState.update { it.copy(home = HomeUiState(selectedFeed = feed), subscriptionVideos = emptyList()) }
            return
        }
        val requestedChart = preferences.youtubeChartCategory
        val requestedChartKey = "$activeProfileId|${youtubeChartCacheKey(getApplication(), requestedChart)}"
        val cachedFeed = homeFeedCache[feed].orEmpty()
        val cached = videosForHomeFeed(feed, cachedFeed)
        val subscriptionTotal = if (feed.isSubscriptionBased()) {
            visibleKnownChannels().count { channel ->
                channel.id in followedCreatorIds && channel.sourceId in enabledSourceIds &&
                    (feed != HomeFeedType.Shorts || channel.sourceId.equals("youtube", true))
            }
        } else {
            0
        }
        _uiState.update { state ->
            state.copy(
                home = HomeUiState(
                    selectedFeed = feed,
                    videos = cached,
                    isLoading = cached.isEmpty(),
                    isRefreshing = forceRefresh,
                    isLoadingMore = preserveCachedItems && cached.isNotEmpty(),
                    subscriptionsLoaded = 0,
                    subscriptionsTotal = subscriptionTotal,
                ),
            )
        }
        val publishedSubscriptionProgress = AtomicInteger(0)
        homeJob = viewModelScope.launch {
            try {
                libraryLoadJob?.join()
                val followedChannels = visibleKnownChannels().filter { channel ->
                    channel.id in followedCreatorIds &&
                        (feed != HomeFeedType.Shorts || channel.sourceId.equals("youtube", true))
                }
                val page = engine.loadHome(
                    feed = feed,
                    enabledSourceIds = if (feed == HomeFeedType.Shorts) {
                        enabledSourceIds.filterTo(mutableSetOf()) {
                            it.equals("youtube", ignoreCase = true)
                        }
                    } else {
                        enabledSourceIds
                    },
                    followedChannels = followedChannels,
                    onSubscriptionProgress = { completed, total ->
                        val effectiveTotal = maxOf(subscriptionTotal, total)
                        val normalizedCompleted = completed.coerceIn(0, effectiveTotal)
                        val publishStep = (effectiveTotal / 24).coerceAtLeast(1)
                        while (true) {
                            val previous = publishedSubscriptionProgress.get()
                            if (normalizedCompleted <= previous) return@loadHome
                            if (
                                normalizedCompleted < effectiveTotal &&
                                normalizedCompleted - previous < publishStep
                            ) return@loadHome
                            if (publishedSubscriptionProgress.compareAndSet(
                                    previous,
                                    normalizedCompleted,
                                )
                            ) break
                        }
                        _uiState.update { state ->
                            if (
                                homeLoadGeneration != loadGeneration ||
                                state.home.selectedFeed != feed
                            ) {
                                state
                            } else {
                                state.copy(
                                    home = state.home.copy(
                                        subscriptionsLoaded = maxOf(
                                            state.home.subscriptionsLoaded,
                                            normalizedCompleted,
                                        ),
                                        subscriptionsTotal = effectiveTotal,
                                    ),
                                )
                            }
                        }
                    },
                    sourceFilters = selectedSourceFilters("home", enabledSourceIds),
                    chartCategory = requestedChart,
                )
                currentCoroutineContext().ensureActive()
                if (homeLoadGeneration != loadGeneration) return@launch
                val previousById = cachedFeed.associateBy(VideoUiModel::id)
                val freshFeedVideos = page.videos.map { fresh ->
                    fresh.withPresentationFallback(previousById[fresh.id])
                        .withPersistedLibraryState()
                }.withKnownChannelPresentation(followedChannels)
                // Recreate an expired pager without replacing the visible cached list. Subsequent
                // pages are deduplicated normally until the live pager reaches its previous end.
                val feedVideos = if (preserveCachedItems && cachedFeed.isNotEmpty()) {
                    val freshById = freshFeedVideos.associateBy(VideoUiModel::id)
                    cachedFeed.mapIfChanged { freshById[it.id] ?: it }
                } else freshFeedVideos
                val videos = videosForHomeFeed(feed, feedVideos)
                feedVideos.forEach { remoteVideos[it.id] = it }
                feedVideos.forEach(::registerRemoteChannel)
                homeFeedCache[feed] = feedVideos
                homeContinuationCache[feed] = page.continuationId
                homeHasMoreCache[feed] = page.hasMore
                if (feed == HomeFeedType.Trending) youtubeChartPages[requestedChartKey] = CachedHomePage(feedVideos, page.continuationId, page.hasMore)
                _uiState.update { state ->
                    if (homeLoadGeneration != loadGeneration || state.home.selectedFeed != feed) state else state.copy(
                        channels = visibleKnownChannels(),
                        subscriptionVideos = if (feed == HomeFeedType.Subscriptions) {
                            feedVideos
                        } else {
                            state.subscriptionVideos
                        },
                        home = HomeUiState(
                            selectedFeed = feed,
                            videos = videos,
                            continuationId = page.continuationId,
                            hasMore = page.hasMore,
                            subscriptionsLoaded = if (feed.isSubscriptionBased()) {
                                state.home.subscriptionsTotal
                            } else {
                                state.home.subscriptionsLoaded
                            },
                            subscriptionsTotal = state.home.subscriptionsTotal,
                        ),
                    )
                }
                saveHomeToSession(feed)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update { state ->
                    if (homeLoadGeneration != loadGeneration || state.home.selectedFeed != feed) state else state.copy(
                        home = state.home.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = if (feed == HomeFeedType.Trending && error.boundedFailures().any { it is com.futo.platformplayer.backend.YoutubeChartUnavailableException })
                                text(R.string.chart_empty) else friendlyError(error, R.string.home_feed_refresh_failed),
                        ),
                    )
                }
            }
        }
    }

    private fun loadMusicHome(forceRefresh: Boolean) {
        homeRestoreJob?.cancel()
        homeJob?.cancel()
        homePagingJob?.cancel()
        val generation = ++homeLoadGeneration
        _uiState.update { it.copy(home = it.home.copy(selectedFeed = HomeFeedType.ForYou,
            isLoading = it.home.musicSections.isEmpty(), isRefreshing = forceRefresh, errorMessage = null)) }
        homeJob = viewModelScope.launch {
            try {
                val sections = engine.loadMusicHome(forceRefresh)
                currentCoroutineContext().ensureActive()
                if (generation != homeLoadGeneration) return@launch
                val tracks = sections.flatMap { it.items }.filter { it.type == "track" }.map { it.asVideo() }.distinctBy(VideoUiModel::id)
                tracks.forEach { remoteVideos[it.id] = it }
                _uiState.update { state -> if (generation != homeLoadGeneration) state else state.copy(home = HomeUiState(
                    selectedFeed = HomeFeedType.ForYou, musicSections = sections, videos = tracks)) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (generation == homeLoadGeneration) _uiState.update { it.copy(home = it.home.copy(
                    isLoading = false, isRefreshing = false, errorMessage = text(R.string.home_feed_refresh_failed))) }
            }
        }
    }

    private fun loadHomeBrowse(
        sourceId: String,
        groupId: String,
        optionValue: String,
        forceRefresh: Boolean,
        optionLabelOverride: String? = null,
    ) {
        val source = _uiState.value.sources.firstOrNull {
            it.id == sourceId && it.isEnabled
        } ?: return
        val group = source.filterGroups.firstOrNull {
            it.id == groupId && "home" in it.scopes
        } ?: return
        val option = group.options.firstOrNull { it.value == optionValue } ?: return
        homeRestoreJob?.cancel()
        homeJob?.cancel()
        homePagingJob?.cancel()
        val loadGeneration = ++homeLoadGeneration
        val existing = _uiState.value.home
        val retainedVideos = existing.videos.takeIf {
            existing.browseSourceId == sourceId &&
                existing.browseGroupId == groupId &&
                existing.browseOptionValue == optionValue
        }.orEmpty()
        _uiState.update { state ->
            state.copy(
                home = HomeUiState(
                    selectedFeed = HomeFeedType.ForYou,
                    browseSourceId = sourceId,
                    browseGroupId = groupId,
                    browseOptionValue = optionValue,
                    browseOptionLabel = optionLabelOverride ?: option.label,
                    videos = retainedVideos,
                    isLoading = retainedVideos.isEmpty(),
                    isRefreshing = forceRefresh,
                ),
            )
        }
        homeJob = viewModelScope.launch {
            try {
                val page = engine.loadHome(
                    feed = HomeFeedType.ForYou,
                    enabledSourceIds = setOf(sourceId),
                    followedChannels = emptyList(),
                    sourceFilters = mapOf(
                        sourceId to mapOf(groupId to listOf(optionValue)),
                    ),
                )
                currentCoroutineContext().ensureActive()
                if (homeLoadGeneration != loadGeneration) return@launch
                val videos = page.videos
                    .map { it.withPersistedLibraryState() }
                    .withKnownChannelPresentation()
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    val home = state.home
                    if (
                        homeLoadGeneration != loadGeneration ||
                        home.browseSourceId != sourceId ||
                        home.browseGroupId != groupId ||
                        home.browseOptionValue != optionValue
                    ) state else state.copy(
                        channels = visibleKnownChannels(),
                        home = home.copy(
                            videos = videos,
                            isLoading = false,
                            isRefreshing = false,
                            continuationId = page.continuationId,
                            hasMore = page.hasMore,
                            errorMessage = null,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update { state ->
                    val home = state.home
                    if (
                        homeLoadGeneration != loadGeneration ||
                        home.browseSourceId != sourceId ||
                        home.browseGroupId != groupId ||
                        home.browseOptionValue != optionValue
                    ) state else state.copy(
                        home = home.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = friendlyError(error, R.string.home_feed_refresh_failed),
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreHome() {
        val current = _uiState.value.home
        val continuationId = current.continuationId
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        if (continuationId == null) {
            if (current.browseSourceId == null) {
                loadHome(current.selectedFeed, forceRefresh = false, preserveCachedItems = true)
            }
            return
        }
        val feed = current.selectedFeed
        val browseSourceId = current.browseSourceId
        val browseGroupId = current.browseGroupId
        val browseOptionValue = current.browseOptionValue
        val requestProfile = activeProfileId
        val requestGeneration = homeLoadGeneration
        homePagingJob?.cancel()
        _uiState.update { it.copy(home = it.home.copy(isLoadingMore = true, errorMessage = null)) }
        homePagingJob = viewModelScope.launch {
            try {
                val page = engine.loadMoreHome(feed, continuationId)
                val savedSnapshot = savedVideosById
                val channelSnapshot = remoteChannels.values.toList() + content.channels
                val preparedVideos = withContext(Dispatchers.Default) {
                    page.videos.map { it.withPersistedLibraryState(savedSnapshot) }
                        .withKnownChannelPresentation(knownChannelsSnapshot = channelSnapshot)
                }
                currentCoroutineContext().ensureActive()
                if (requestProfile != activeProfileId || requestGeneration != homeLoadGeneration) return@launch
                val newFeedVideos = if (savedSnapshot === savedVideosById) preparedVideos
                    else preparedVideos.map { it.withPersistedLibraryState() }
                val newVideos = videosForHomeFeed(feed, newFeedVideos)
                newFeedVideos.forEach { remoteVideos[it.id] = it }
                newFeedVideos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (
                        state.home.selectedFeed != feed ||
                        state.home.continuationId != continuationId ||
                        state.home.browseSourceId != browseSourceId ||
                        state.home.browseGroupId != browseGroupId ||
                        state.home.browseOptionValue != browseOptionValue
                    ) state
                    else {
                        val videos = (state.home.videos + newVideos).distinctBy(VideoUiModel::id)
                        if (browseSourceId == null) {
                            homeFeedCache[feed] = (
                                homeFeedCache[feed].orEmpty() + newFeedVideos
                                ).distinctBy(VideoUiModel::id)
                            homeContinuationCache[feed] = page.continuationId
                            homeHasMoreCache[feed] = page.hasMore
                        }
                        state.copy(
                            channels = visibleKnownChannels(),
                            subscriptionVideos = if (feed == HomeFeedType.Subscriptions) {
                                (state.subscriptionVideos + newFeedVideos)
                                    .distinctBy(VideoUiModel::id)
                            } else {
                                state.subscriptionVideos
                            },
                            home = state.home.copy(
                                videos = videos,
                                isLoadingMore = false,
                                continuationId = page.continuationId,
                                hasMore = page.hasMore,
                            ),
                        )
                    }
                }
                if (browseSourceId == null) saveHomeToSession(feed)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update { state ->
                    if (
                        state.home.selectedFeed != feed ||
                        state.home.browseSourceId != browseSourceId ||
                        state.home.browseGroupId != browseGroupId ||
                        state.home.browseOptionValue != browseOptionValue
                    ) state else state.copy(
                        home = state.home.copy(
                            isLoadingMore = false,
                            errorMessage = friendlyError(error, R.string.home_feed_refresh_failed),
                        ),
                    )
                }
            }
        }
    }

    private fun loadSourceProfileCatalog(): List<SourceUiModel> {
        val app = getApplication<Application>()
        return (baseEngineSources + profileRepository.allProfiles().filter {
            it.id != "private" && it.protection == com.futo.platformplayer.compose.ui.ProfileProtection.None
        }.flatMap { SharedPreferencesSourceRepository(app, it.id).loadCustomSources() }).distinctBy { it.id }
    }

    fun configureSourceProfiles(extraSourceIds: Set<String>) {
        if (sourceProfileJob?.isActive == true || profileSwitchJob?.isActive == true) return
        val snapshot = _uiState.value
        if (snapshot.youtubeImport.isRunning || snapshot.backgroundYoutubeImport.isRunning ||
            snapshot.databaseImport.isBusy || snapshot.sourceOperationInProgress || downloadStore.downloads.value.any { it.isActive }) {
            _uiState.update { it.copy(sourceProfileSetup = SourceProfileSetupUiState(error = text(R.string.profile_split_busy))) }
            return
        }
        _uiState.update { it.copy(sourceProfileSetup = SourceProfileSetupUiState(isRunning = true), backgroundJobsSuspended = false) }
        sourceProfileJob = viewModelScope.launch {
            val origin = activeProfileId
            var preparedIds = emptySet<String>()
            suspend fun restoreOriginIfUnpublished() {
                val published = preparedIds.isNotEmpty() && profileRepository.profiles().map { it.id }.containsAll(preparedIds)
                if (!published && activeProfileId != origin) withContext(kotlinx.coroutines.NonCancellable) {
                    runCatching { switchProfileInternal(origin) }.onFailure {
                        Log.e("SourceProfiles", "Could not restore the original profile after interrupted setup", it)
                    }
                }
            }
            try {
                libraryLoadJob?.join()
                historyWriteJobs.values.toList().forEach { it.join() }
                persistCurrentPlaybackProgress()
                watchProgressWriteJob?.join()
                downloadStore.awaitInitialized(15_000L)
                check(downloadStore.isInitialized()) { text(R.string.profile_split_failed) }
                val selectedIds = extraSourceIds + setOf("youtube", "spotify")
                val sources = _uiState.value.sourceProfileCatalog.ifEmpty { engineSources }.filter { it.id in selectedIds }
                check(sources.size == selectedIds.size && sources.none { it.availability == SourceAvailability.MissingPlugin }) {
                    text(R.string.profile_split_install_sources)
                }
                val targets = com.futo.platformplayer.compose.data.SourceProfileSplit(getApplication()).prepare(
                    sources, snapshot,
                    onProgress = { completed, total -> _uiState.update { it.copy(
                        sourceProfileSetup = SourceProfileSetupUiState(true, completed, total)) } },
                    shareOffline = { copies ->
                        val links = com.futo.platformplayer.compose.data.OfflineProfileLinks(getApplication())
                        copies.forEach { copy ->
                            val ready = downloadStore.snapshotsFor(copy.sourceProfileId).values
                                .filter { it.isComplete && it.videoId in copy.videoIds }.associate { it.videoId to
                                    it.completedMediaTypes.ifEmpty { setOf(it.mediaType) } }
                            links.add(copy.targetProfileId, copy.sourceProfileId, ready.keys, ready)
                        }
                    },
                )
                val accessibleTargets = profileRepository.allProfiles().filter {
                    it.id in targets.values && it.protection == com.futo.platformplayer.compose.ui.ProfileProtection.None
                }
                preparedIds = targets.values.toSet()
                val next = accessibleTargets.firstOrNull { it.sourceId == "youtube" } ?: accessibleTargets.firstOrNull()
                    ?: error(text(R.string.profile_split_unlock_target))
                _uiState.update { it.copy(isSwitchingProfile = true) }
                switchProfileInternal(next.id)
                withContext(Dispatchers.IO) { profileRepository.activateSourceProfiles(targets.values.toSet()) }
                _uiState.update { it.copy(profiles = profileRepository.profiles(), sourceProfilesEnabled = true,
                    sourceProfileSetup = SourceProfileSetupUiState(), isSwitchingProfile = false) }
            } catch (cancelled: CancellationException) {
                restoreOriginIfUnpublished()
                throw cancelled
            }
            catch (error: Exception) {
                restoreOriginIfUnpublished()
                Log.e("SourceProfiles", "Could not prepare source profiles", error)
                _uiState.update { it.copy(sourceProfileSetup = SourceProfileSetupUiState(
                    error = friendlyError(error, R.string.profile_split_failed))) }
            } finally {
                _uiState.update { it.copy(isSwitchingProfile = false,
                    sourceProfileSetup = it.sourceProfileSetup.copy(isRunning = false)) }
                val pendingUrl = pendingProfileExternalUrl
                pendingProfileExternalUrl = null
                if (currentCoroutineContext().isActive && pendingUrl != null) openExternalUrl(pendingUrl)
            }
        }
    }

    fun switchProfile(profileId: String) {
        if (profileId == activeProfileId || profileSwitchJob?.isActive == true || sourceProfileJob?.isActive == true) return
        _uiState.update { it.copy(isSwitchingProfile = true) }
        profileSwitchJob = viewModelScope.launch {
            try { tryProfileMutation { switchProfileInternal(profileId) } }
            finally {
                _uiState.update { it.copy(isSwitchingProfile = false) }
                val pendingUrl = pendingProfileExternalUrl
                pendingProfileExternalUrl = null
                if (currentCoroutineContext().isActive && pendingUrl != null) openExternalUrl(pendingUrl)
            }
        }
    }

    private suspend fun switchProfileInternal(profileId: String) {
        if (profileId == activeProfileId) return
        profileRepository.requireAvailableProfile(profileId)
        sourceAccountJob?.cancel()
        sourceAccountRequest++
        val application = getApplication<Application>()
        val nextPreferences = GrayjayPreferences(application, profileId)
        val nextPlaylistPreferences = com.futo.platformplayer.compose.data.PlaylistPlaybackPreferences(application, profileId)
        val nextLibrary = SharedPreferencesLibraryRepository(application, profileId)
        val nextHomeCache = HomeCacheRepository(application, profileId)
        val nextArtworkStore = com.futo.platformplayer.compose.data.ChannelArtworkStore(application, profileId)
        val nextSourceRepository = SharedPreferencesSourceRepository(application, profileId)
        // Resolve target data before rebinding the engine or publishing its profile identifier.
        val (loadedLibrary, loadedArtwork, nextSources) = withContext(Dispatchers.IO) {
            Triple(nextLibrary.snapshot(), nextArtworkStore.load(),
                (baseEngineSources + nextSourceRepository.loadCustomSources()).distinctBy { it.engineId })
        }
        val nextEnabledSources = nextSourceRepository.loadEnabledSourceIds(nextSources)
            .filterTo(mutableSetOf()) { id -> nextSources.any { it.id == id && it.availability != SourceAvailability.MissingPlugin } }
        val nextFollowedCreators = nextPreferences.initializeFollowedCreators(content.channels.map(ChannelUiModel::id).toSet())
        val nextProfileSourceCatalog = withContext(Dispatchers.IO) { loadSourceProfileCatalog() }
        searchRequests.next()
        com.futo.platformplayer.compose.voice.VoiceAccess.stopListening(getApplication())
        resetMetadataHydration()
        scheduledHistoryMusicIds.clear()
        requestHistoryMusicClassification(emptyList())
        clearNavigationContentCaches()
        libraryExportJob?.cancel()
        mediaExportJobs.cancelAndClearJobs()
        dismissDatabaseImport()
        endSpeedHold()
        suppressChromecastHandoff = chromecastManager.state.value.isConnected
        chromecastManager.disconnect(stopRemotePlayback = true)
        // Make sure a newly opened item exists before storing its final playback fraction.
        historyWriteJobs.values.toList().forEach { it.join() }
        historyWriteJobs.clear()
        persistCurrentPlaybackProgress()
        // Finish the write against the old profile repository before replacing it. The write is
        // intentionally off the main thread, but a profile switch is also a durability boundary.
        watchProgressWriteJob?.join()
        invalidatePlaybackQueue()
        queueMutations.cancel()
        detailsJob?.cancel()
        storyboardJob?.cancel()
        sponsorBlockJob?.cancel()
        sponsorBlockPlaybackMonitorJob?.cancel()
        sponsorBlockNoticeJob?.cancel()
        sponsorBlockVideoId = null
        manuallyAllowedSponsorSegments.clear()
        lastAutomaticallySkippedSponsorSegment = null
        audioLanguageJob?.cancel()
        extrasPagingJobs.cancelAndClearJobs()
        channelJob?.cancel()
        channelPagingJob?.cancel()
        channelSearchJob?.cancel()
        channelSearchPagingJob?.cancel()
        remotePlaylistJob?.cancel()
        remotePlaylistPagingJob?.cancel()
        resumePromptJob?.cancel()
        homeRestoreJob?.cancel()
        homeJob?.cancel()
        homePagingJob?.cancel()
        followingFeedJob?.cancel()
        followingRequests.next()
        searchJob?.cancel()
        searchPagingJob?.cancel()
        suggestionJob?.cancel()
        externalUrlJob?.cancel()
        pcHandoffJob?.cancel()
        pcHandoffJob = null
        pendingPcHandoffSeek = null
        dismissYoutubeImport()
        downloadJobs.cancelAndClearJobs()
        downloadBatchPreparationJobs.cancelAndClearJobs()
        downloadQueueRestoreJob?.cancel()
        offlinePlaylistSyncJob?.cancel()
        downloadPreparationStates.clear()
        autoRepairedDownloadKeys.clear()
        appliedDownloadIndexSignature = null
        downloadLibrarySyncJob?.cancel()
        pendingPlaybackVideoId = null
        activePlaylistId = null
        clearShortsPrefetch()
        engine.closePlayback()

        // A plugin may still be finishing an uncancellable V8 callback after its coroutine was
        // cancelled. Stopping that client waits for the V8 busy lock (up to several seconds), so
        // it must never happen in the biometric callback/main thread. Keep the old repositories
        // active until the engine transition completes, then atomically expose the new profile.
        val previousProfile = activeProfileId
        commitProfileTransition(previousProfile, profileId,
            switchEngine = { target -> withContext(Dispatchers.IO) { engine.setProfile(target) } },
            persistTarget = profileRepository::setActiveProfile,
            rollbackFailed = { Log.e("GrayjayViewModel", "Could not restore the previous engine profile", it) })
        homePagerSessionId = UUID.randomUUID().toString()
        activeProfileId = profileId
        jobsNeedRestoration = false
        preferences = nextPreferences
        engine.setAudioNormalizationTarget(preferences.audioNormalizationTargetLufs)
        engine.setAudioNormalizationEnabled(preferences.audioNormalizationEnabled)
        playlistPlaybackPreferences = nextPlaylistPreferences
        configureVideoTitleLanguage()
        configureYoutubeBackend()
        libraryRepository = nextLibrary
        homeCacheRepository = nextHomeCache
        channelArtworkJobs.values.toList().forEach(Job::cancel)
        channelArtworkJobs.clear()
        channelArtworkChecks.clear()
        channelArtworkRepairs.clear()
        channelArtworkStore = nextArtworkStore
        sourceRepository = nextSourceRepository
        engineSources = nextSources.also(engine::registerSources)
        sourceFilterSelections.clear()
        engineSources.forEach { source ->
            if (source.filterGroups.isNotEmpty()) {
                sourceFilterSelections[source.id] = source.filterGroups.associateTo(mutableMapOf()) {
                    it.id to it.defaultValue
                }
            }
        }
        enabledSourceIds = nextEnabledSources
        followedCreatorIds = nextFollowedCreators
        librarySnapshots.accept(loadedLibrary.sequence)
        allVideos = loadedLibrary.videos
        savedVideosById = allVideos.associateBy(VideoUiModel::id)
        remoteVideos.clear()
        remoteChannels.clear()
        homeFeedCache.clear()
        youtubeChartPages.clear()
        preferences.loadImportedChannels().forEach { remoteChannels[it.id] = it }
        loadedArtwork.forEach { (channel, time) -> registerRemoteChannel(channel); channelArtworkChecks["${channel.sourceId}|${channel.id}"] = time }
        allVideos.forEach(::registerRemoteChannel)
        val visible = visibleContentForSources(
            videos = content.videos,
            channels = content.channels,
            playlists = content.playlists,
            enabledSourceIds = enabledSourceIds,
        )
        _uiState.value = GrayjayUiState(
            home = HomeUiState(selectedFeed = PlaybackOptions(getApplication()).homeOrder.first {
                it != HomeFeedType.Shorts || "youtube" in enabledSourceIds
            }),
            youtubeChartCategory = preferences.youtubeChartCategory,
            videos = visible.videos,
            libraryVideos = allVideos,
            channels = visibleKnownChannels(),
            playlists = loadedLibrary.playlists,
            sources = engineSources.filter { profileRepository.boundSourceId(activeProfileId).let { bound -> bound == null || it.id == bound } }.map {
                it.copy(
                    isEnabled = it.id in enabledSourceIds,
                    isAuthenticated = engine.isSourceAuthenticated(it.id),
                    accountName = engine.sourceAccountName(it.id),
                    isLocked = profileRepository.boundSourceId(activeProfileId) != null,
                )
            },
            sourceFilterSelections = sourceFilterSelections.snapshot(),
            shuffledPlaylistIds = playlistPlaybackPreferences.shuffledIds(),
            recentPlaylists = playlistPlaybackPreferences.recent(),
            dynamicColorsEnabled = preferences.dynamicColorsEnabled,
            themeMode = preferences.themeMode,
            privateSessionEnabled = preferences.privateSessionEnabled,
            defaultPlaybackSpeed = preferences.defaultPlaybackSpeed,
            perChannelPlaybackSpeedEnabled = preferences.perChannelPlaybackSpeedEnabled,
            holdToSpeedEnabled = preferences.holdToSpeedEnabled,
            audioNormalizationEnabled = preferences.audioNormalizationEnabled,
            oneHandedPlayerEnabled = preferences.oneHandedPlayerEnabled,
            audioNormalizationTargetLufs = preferences.audioNormalizationTargetLufs,
            brainrotShortsEnabled = preferences.brainrotShortsEnabled,
            youtubeAutoplayEnabled = preferences.youtubeAutoplayEnabled,
            channelPlaybackSpeeds = preferences.channelPlaybackSpeeds(),
            videoPlaybackSpeeds = preferences.videoPlaybackSpeeds(),
            sponsorBlockEnabled = preferences.sponsorBlockEnabled,
            sponsorBlockAutomaticSkip = preferences.sponsorBlockAutomaticSkip,
            sponsorBlockSkipNoticesEnabled = preferences.sponsorBlockSkipNoticesEnabled,
            sponsorBlockCategories = preferences.sponsorBlockCategories,
            channelSponsorBlockOverrides = preferences.channelSponsorBlockOverrides(),
            videoSponsorBlockOverrides = preferences.videoSponsorBlockOverrides(),
            preferredVideoQuality = preferences.preferredVideoQuality,
            preferredAudioBitrate = preferences.preferredAudioBitrate,
            preferredAudioLanguage = preferences.preferredAudioLanguage,
            preferOriginalAudio = preferences.preferOriginalAudio,
            preferNewPipeForYoutubePlayback = preferences.preferNewPipeForYoutubePlayback,
            youtubeBackendMode = preferences.youtubeBackendMode,
            subscriptionFetchMode = preferences.subscriptionFetchMode,
            videoTitleLanguageMode = preferences.videoTitleLanguageMode,
            stickyCaptionsEnabled = preferences.stickyCaptionsEnabled,
            showRecommendations = preferences.showRecommendations,
            searchHistoryEnabled = preferences.searchHistoryEnabled,
            groupHistoryByPlaylist = preferences.groupHistoryByPlaylist,
            crashLoggingEnabled = CrashLogStore.isEnabled(getApplication()),
            crashLogsDownloadsCopy = CrashLogStore.isDownloadsCopyEnabled(getApplication()),
            keepScreenAwake = preferences.keepScreenAwake,
            pictureInPictureEnabled = preferences.pictureInPictureEnabled,
            automaticPlaylistDownloadsEnabled = preferences.automaticPlaylistDownloadsEnabled,
            otherAudioDuckingEnabled = preferences.otherAudioDuckingEnabled,
            otherAudioDuckVolumePercent = preferences.otherAudioDuckVolumePercent,
            profiles = profileRepository.profiles(),
            sourceProfilesEnabled = profileRepository.sourceProfilesEnabled(),
            sourceProfileCatalog = nextProfileSourceCatalog,
            sourceProfileSetup = _uiState.value.sourceProfileSetup,
            isSwitchingProfile = true,
            activeProfileId = activeProfileId,
            followedCreatorIds = followedCreatorIds,
            youtubeImportSchedule = YoutubeImportScheduler.scheduleFor(
                application,
                activeProfileId,
            ),
        )
        observeScheduledYoutubeImports()
        restoreDownloadQueue()
        scheduleOfflinePlaylistSync()
        restoreCachedHome()
    }

    fun createProfile(name: String, pin: String) {
        val profile = tryProfileMutation { profileRepository.createProfile(name, pin.takeIf(String::isNotBlank)) } ?: return
        _uiState.update { it.copy(profiles = profileRepository.profiles()) }
        switchProfile(profile.id)
    }

    fun verifyProfilePin(profileId: String, pin: String): Boolean =
        profileRepository.verifyPin(profileId, pin)

    fun renameProfile(profileId: String, name: String) {
        tryProfileMutation { profileRepository.renameProfile(profileId, name) } ?: return
        _uiState.update { it.copy(profiles = profileRepository.profiles()) }
    }

    fun setProfileDeviceCredentialProtection(profileId: String, enabled: Boolean) {
        tryProfileMutation { profileRepository.setDeviceCredentialProtection(profileId, enabled) } ?: return
        _uiState.update { it.copy(profiles = profileRepository.profiles()) }
    }

    fun deleteProfile(profileId: String) {
        if (tryProfileMutation { profileRepository.deleteProfile(profileId) } != true) return
        tryProfileMutation { YoutubeImportScheduler.clearProfile(getApplication(), profileId) }
        HomeSessionCache.clear(profileId)
        _uiState.update { it.copy(profiles = profileRepository.profiles()) }
        viewModelScope.launch(Dispatchers.IO) {
            tryProfileMutation { engine.clearProfileData(profileId) }
            tryProfileMutation { downloadQueue.all(profileId).forEach { queued ->
                downloadQueue.remove(profileId, queued.videoId, queued.mediaType)
            } }
            tryProfileMutation { offlinePlaylistStore.all(profileId).toList().forEach(offlinePlaylistStore::remove) }
            tryProfileMutation { downloadStore.snapshotsFor(profileId).keys.forEach { videoId ->
                downloadStore.remove(profileId, videoId)
            } }
        }
    }

    fun setAppForeground(foreground: Boolean) {
        appIsForeground = foreground
        engine.setAudioVisualizationVisible(foreground && playbackVisualizationVisible && !_uiState.value.usesMusicPresentation())
        if (foreground) {
            if (jobsNeedRestoration) {
                jobsNeedRestoration = false
                _uiState.update { it.copy(backgroundJobsSuspended = false) }
                restoreDownloadQueue()
            }
            if (_uiState.value.backgroundYoutubeImport.isRunning) {
                cancelYoutubeImportJobs()
            }
            viewModelScope.launch {
                val running = runCatching {
                    withContext(Dispatchers.IO) {
                        WorkManager.getInstance(getApplication<Application>())
                            .getWorkInfosByTag(
                                YoutubeImportScheduler.profileTag(activeProfileId),
                            )
                            .get()
                            .firstOrNull { it.state == WorkInfo.State.RUNNING }
                    }
                }.getOrNull()
                running?.let { work ->
                    YoutubeImportScheduler.cancelRunningAndReschedule(
                        context = getApplication(),
                        profileId = activeProfileId,
                        workId = work.id.toString(),
                    )
                }
            }
            com.futo.platformplayer.compose.images.ArtworkCache.get(getApplication()).retryFailed()
            schedulePluginUpdates()
            viewModelScope.launch {
                libraryLoadJob?.join()
                if (appIsForeground) {
                    syncDownloadState()
                    delay(250L)
                    if (!appIsForeground) return@launch
                    com.futo.platformplayer.compose.images.ArtworkCache.get(getApplication()).refreshActive()
                }
            }
        }
    }

    private fun schedulePluginUpdates() {
        val now = System.currentTimeMillis()
        if (
            pluginUpdateJob?.isActive == true ||
            (now >= lastPluginUpdateCheckMs &&
                now - lastPluginUpdateCheckMs < PLUGIN_UPDATE_CHECK_INTERVAL_MS)
        ) return
        lastPluginUpdateCheckMs = now
        pluginUpdatePreferences.edit().putLong("last_check", now).apply()
        pluginUpdateJob = viewModelScope.launch(Dispatchers.IO) {
            delay(STARTUP_BACKGROUND_WORK_DELAY_MS)
            val summary = runCatching { engine.updateSources() }
                .onFailure { error ->
                    Log.w("GrayjayViewModel", "Automatic source update check failed.", error)
                }
                .getOrNull()
                ?: return@launch
            if (summary.updatedVersions.isNotEmpty()) {
                Log.i(
                    "GrayjayViewModel",
                    "Updated source plugins: ${summary.updatedVersions.entries.joinToString { "${it.key}=${it.value}" }}",
                )
            }
            if (summary.failures > 0) {
                Log.w(
                    "GrayjayViewModel",
                    "${summary.failures}/${summary.checked} source update checks failed; cached plugins remain active.",
                )
            }
        }
    }

    fun openExternalUrl(url: String) {
        if (_uiState.value.isSwitchingProfile || _uiState.value.sourceProfileSetup.isRunning) {
            pendingProfileExternalUrl = url
            return
        }
        val normalizedUrl = url.trim()
        if (
            !normalizedUrl.startsWith("https://", ignoreCase = true) &&
            !normalizedUrl.startsWith("http://", ignoreCase = true)
        ) return
        externalUrlJob?.cancel()
        externalUrlJob = viewModelScope.launch {
            try {
                val route = engine.routeUrl(normalizedUrl, enabledSourceIds)
                    ?: error(text(R.string.link_not_supported_by_sources))
                val source = _uiState.value.sources.firstOrNull { it.id == route.sourceId }
                val sourceName = source?.name
                    ?: route.sourceId.replaceFirstChar(Char::uppercase)
                when (route.kind) {
                    EngineUrlKind.Video -> {
                        val profileAtStart = activeProfileId
                        val seedVideo = findVideo(route.url)
                            ?: com.futo.platformplayer.compose.background.LiveReminders.scheduledVideo(getApplication(), activeProfileId, route.url)
                            ?: VideoUiModel(
                            id = route.url,
                            // A watch URL has no title in its path. Leaving this blank lets the
                            // resolver's real creator-supplied title win even in original-title mode.
                            title = "",
                            creator = sourceName,
                            metadata = "",
                            duration = "",
                            sourceId = route.sourceId,
                            contentUrl = route.url,
                            shareUrl = route.url,
                            sourceName = sourceName,
                            sourceIconUrl = source?.iconUrl.orEmpty(),
                        )
                        remoteVideos[seedVideo.id] = seedVideo
                        if (profileAtStart != activeProfileId) return@launch
                        openVideoInternal(
                            seedVideo.id,
                            publishNavigationWhenStarted = true,
                            initialPositionMs = youtubeTimestampMs(normalizedUrl),
                        )
                    }
                    EngineUrlKind.Channel -> {
                        val channel = ChannelUiModel(
                            id = route.url,
                            name = externalContentLabel(route.url),
                            sourceId = route.sourceId,
                            source = sourceName,
                            unreadCount = 0,
                            followerCount = text(R.string.creator),
                            description = "",
                        )
                        loadChannel(channel)
                        publishExternalNavigation(ExternalNavigationKind.Channel, channel.id)
                    }
                    EngineUrlKind.Playlist -> {
                        val playlist = PlaylistUiModel(
                            id = route.url,
                            title = externalContentLabel(route.url),
                            description = "",
                            videoIds = emptyList(),
                            sourceId = route.sourceId,
                        )
                        loadRemotePlaylist(playlist)
                        publishExternalNavigation(ExternalNavigationKind.Playlist, playlist.id)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "Opening external URL failed: $normalizedUrl", error)
                Toast.makeText(
                    getApplication(),
                    friendlyError(error, R.string.link_not_supported_by_sources),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun openLiveNotification(profileId: String, url: String) {
        val profile = profileRepository.allProfiles().firstOrNull { it.id == profileId } ?: return
        if (profile.protection != com.futo.platformplayer.compose.ui.ProfileProtection.None || profileId == "private") return
        if (profileId == activeProfileId) openExternalUrl(url)
        else if (profileSwitchJob?.isActive != true && sourceProfileJob?.isActive != true) {
            pendingProfileExternalUrl = url
            switchProfile(profileId)
        }
    }

    fun consumeExternalNavigation(requestId: Long) {
        _uiState.update { state ->
            if (state.externalNavigation?.requestId == requestId) {
                state.copy(externalNavigation = null)
            } else state
        }
    }

    fun checkForUpdates() {
        if (releaseCheckJob?.isActive == true) return
        releaseCheckJob = viewModelScope.launch {
            try {
                val release = withContext(Dispatchers.IO) {
                    releaseChecker.latestUpdate(
                        currentVersionName = BuildConfig.VERSION_NAME,
                        supportedAbis = android.os.Build.SUPPORTED_ABIS.toList(),
                    )
                }
                val availableUpdate = release?.let {
                    ReleaseUpdateUiModel(
                        versionName = it.versionName,
                        releaseUrl = it.releaseUrl,
                        changelog = it.changelog,
                        releaseApkUrl = it.releaseApkUrl,
                    )
                }
                _uiState.update { it.copy(availableUpdate = availableUpdate) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                // Prefs must remain instant and usable offline. A failed background check is
                // intentionally silent; entering Prefs later retries it.
                Log.d("GrayjayViewModel", "Could not check GitHub releases.", error)
            }
        }
    }

    /**
     * Atom subscription feeds deliberately avoid opening every watch page, so some cards arrive
     * without a duration. Resolve only cards that actually become visible and cap concurrency;
     * this preserves the fast feed while filling the UI metadata progressively.
     */
    fun hydrateVideoMetadata(videoId: String) {
        val video = findVideo(videoId) ?: return
        if (
            (video.duration.isNotBlank() && video.authorThumbnailUrl.isNotBlank()) ||
            video.isLive ||
            video.scheduledStartAtMs > System.currentTimeMillis()
        ) return
        val attemptKey = "$activeProfileId|$videoId"
        if (!metadataHydrationAttempts.add(attemptKey)) return
        val profileAtStart = activeProfileId
        val metadataGenerationAtStart = metadataHydrationGeneration
        viewModelScope.launchTracked(metadataHydrationJobs, attemptKey) {
            try {
                val resolved = metadataHydrationSemaphore.withPermit {
                    resolveWithAudioPreferences(
                        video,
                        priority = EngineResolvePriority.BackgroundMetadata,
                    )
                }
                if (activeProfileId != profileAtStart || metadataHydrationGeneration != metadataGenerationAtStart) return@launchTracked
                val patch = MetadataPresentationPatch(
                    duration = resolved.duration.takeIf(String::isNotBlank),
                    authorThumbnailUrl = resolved.authorThumbnailUrl.takeIf(String::isNotBlank),
                    isMusic = resolved.isMusic,
                )
                if (patch.duration == null && patch.authorThumbnailUrl == null && patch.isMusic == null) {
                    return@launchTracked
                }
                enqueueMetadataPresentation(profileAtStart, videoId, patch)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                if (activeProfileId != profileAtStart || metadataHydrationGeneration != metadataGenerationAtStart) return@launchTracked
                val scheduled = error.scheduledVideoException()
                if (scheduled != null) {
                    tryLibraryMutation { libraryRepository.setAvailable(video.id, true) }
                    tryLibraryMutation { libraryRepository.setScheduledStart(video.id, scheduled.scheduledStartAtMs) }
                    _uiState.update { state ->
                        updateVideoEverywhere(state, video.id) { current ->
                            current.copy(
                                isAvailable = true,
                                scheduledStartAtMs = scheduled.scheduledStartAtMs,
                                metadata = scheduledVideoDate(scheduled.scheduledStartAtMs),
                            )
                        }
                    }
                    saveHomeToSession()
                } else {
                    Log.d("GrayjayViewModel", "Visible metadata hydration failed for $videoId", error)
                    metadataHydrationAttempts.remove(attemptKey)
                }
            }
        }
    }

    /**
     * Visible Atom cards often resolve within a few milliseconds of one another. Publishing each
     * duration separately rebuilt the complete Home state several times just after a scroll
     * settled. Coalescing the small burst gives Compose one immutable list update instead.
     */
    private fun enqueueMetadataPresentation(
        profileId: String,
        videoId: String,
        patch: MetadataPresentationPatch,
    ) {
        if (profileId != activeProfileId) return
        val key = "$profileId|$videoId"
        pendingMetadataPresentations[key] = pendingMetadataPresentations[key]?.merge(patch) ?: patch
        if (metadataHydrationPublishJob?.isActive == true) return
        val publishGeneration = metadataHydrationGeneration
        metadataHydrationPublishJob = viewModelScope.launch {
            delay(120L)
            while (pendingMetadataPresentations.isNotEmpty() && publishGeneration == metadataHydrationGeneration) {
                // Thumbnails/times can wait for a fling to settle; playback and paging cannot.
                while (devicePerformanceProfile(getApplication()).isLowEnd && ForegroundWorkBudget.shouldYield()) delay(120L)
                if (publishGeneration != metadataHydrationGeneration) break
                val currentProfileId = activeProfileId
                val prefix = "$currentProfileId|"
                val pendingBatch = pendingMetadataPresentations.toMap()
                pendingMetadataPresentations.clear()
                val presentations = pendingBatch.entries
                    .asSequence()
                    .filter { (key, _) -> key.startsWith(prefix) }
                    .associate { (key, value) -> key.removePrefix(prefix) to value }
                if (presentations.isNotEmpty()) {
                    _uiState.update { state ->
                        updateVideosEverywhere(state, presentations.keys) { video ->
                            presentations[video.id]?.let { video.applyMetadataPresentation(it) } ?: video
                        }
                    }
                    presentations.forEach { (id, value) -> metadataPersistenceBuffer.put(currentProfileId, id, value) }
                    scheduleMetadataPersistence(currentProfileId)
                }
                if (pendingMetadataPresentations.isNotEmpty()) delay(120L)
            }
        }
    }

    private fun scheduleMetadataPersistence(profileId: String) {
        if (metadataHydrationSaveJob?.isActive == true || profileId != activeProfileId) return
        val repository = libraryRepository
        val generation = metadataHydrationGeneration
        metadataHydrationSaveJob = viewModelScope.launch {
            while (activeProfileId == profileId && metadataHydrationGeneration == generation) {
                delay(1_200L)
                val batch = metadataPersistenceBuffer.snapshot(profileId)
                if (batch.isEmpty()) return@launch
                val result = try {
                    withContext(Dispatchers.IO) {
                        val ioContext = kotlinx.coroutines.currentCoroutineContext()
                        tryLibraryMutation {
                            persistMetadataPresentations(repository, batch) {
                                ioContext.ensureActive()
                                if (metadataHydrationGeneration != generation) throw CancellationException("Metadata profile changed")
                            }
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                    Log.w("GrayjayViewModel", "Could not persist visible video metadata", error)
                    return@launch
                }
                if (activeProfileId != profileId || metadataHydrationGeneration != generation) return@launch
                // A failed write remains queued; the next hydration burst retries it without
                // an unbounded retry loop or repeated error messages while storage is unavailable.
                if (result == null) return@launch
                metadataPersistenceBuffer.acknowledge(profileId, batch)
                saveHomeToSession()
                if (metadataPersistenceBuffer.snapshot(profileId).isEmpty()) return@launch
            }
        }
    }

    private fun resetMetadataHydration() {
        metadataHydrationGeneration++
        metadataHydrationJobs.cancelAndClearJobs()
        metadataHydrationPublishJob?.cancel()
        metadataHydrationSaveJob?.cancel()
        metadataHydrationPublishJob = null
        metadataHydrationSaveJob = null
        metadataHydrationAttempts.clear()
        pendingMetadataPresentations.clear()
        metadataPersistenceBuffer.clear()
    }

    private fun List<VideoUiModel>.applyMetadataPresentations(
        presentations: Map<String, MetadataPresentationPatch>,
    ): List<VideoUiModel> =
        mapIfChanged { video ->
            presentations[video.id]?.let { video.applyMetadataPresentation(it) } ?: video
        }

    private fun VideoUiModel.applyMetadataPresentation(
        patch: MetadataPresentationPatch,
    ): VideoUiModel = withMetadataPresentation(patch)

    private fun publishExternalNavigation(kind: ExternalNavigationKind, contentId: String) {
        externalNavigationRequestId += 1L
        _uiState.update {
            it.copy(
                externalNavigation = ExternalNavigationUiModel(
                    requestId = externalNavigationRequestId,
                    kind = kind,
                    contentId = contentId,
                ),
            )
        }
    }

    private var sourceAccountJob: Job? = null
    private var sourceAccountRequest = 0L
    private val sourceAccountAttempts = mutableMapOf<Pair<String, String>, Long>()

    fun refreshSourceAccount(sourceId: String) {
        if (sourceId != "youtube" || _uiState.value.isSwitchingProfile ||
            !_uiState.value.sources.any { it.id == sourceId && it.isAuthenticated }) return
        val profile = activeProfileId
        val key = profile to sourceId
        val now = android.os.SystemClock.elapsedRealtime()
        if (sourceAccountAttempts[key]?.let { now - it < 60_000L } == true) return
        sourceAccountAttempts[key] = now
        sourceAccountJob?.cancel()
        val request = ++sourceAccountRequest
        sourceAccountJob = viewModelScope.launch {
            val name = try { engine.refreshSourceAccountName(sourceId) }
                catch (cancel: CancellationException) { throw cancel }
                catch (error: Exception) { com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error); null }
            if (profile != activeProfileId || request != sourceAccountRequest || name.isNullOrBlank()) return@launch
            _uiState.update { state ->
                if (state.activeProfileId != profile) state else state.copy(sources = state.sources.map {
                    if (it.id == sourceId && it.isAuthenticated) it.copy(accountName = name) else it
                })
            }
        }
    }

    fun reloadYoutubePlaybackAccount() { engine.reloadYoutubePlaybackAccount() }

    fun reloadSourceAuthentication(sourceId: String) {
        sourceAccountJob?.cancel()
        sourceAccountRequest++
        sourceAccountAttempts.remove(activeProfileId to sourceId)
        clearNavigationContentCaches()
        engine.reloadSourceAuthentication(sourceId)
        _uiState.update { state ->
            state.copy(
                sources = state.sources.map {
                    if (it.id == sourceId) it.copy(isAuthenticated = engine.isSourceAuthenticated(sourceId),
                        accountName = engine.sourceAccountName(sourceId)) else it
                },
                sourceOperationMessage = text(
                    R.string.signed_in_to_source,
                    state.sources.firstOrNull { it.id == sourceId }?.name ?: sourceId,
                ),
            )
        }
        refreshSourceAccount(sourceId)
        _uiState.value.nowPlaying.video
            ?.takeIf { it.sourceId == sourceId }
            ?.let { openVideo(it.id) }
    }

    fun clearSourceAuthentication(sourceId: String) {
        sourceAccountJob?.cancel()
        sourceAccountRequest++
        sourceAccountAttempts.remove(activeProfileId to sourceId)
        clearNavigationContentCaches()
        engine.clearSourceAuthentication(sourceId)
        _uiState.update { state ->
            state.copy(
                sources = state.sources.map {
                    if (it.id == sourceId) it.copy(isAuthenticated = false, accountName = null) else it
                },
                sourceOperationMessage = text(R.string.signed_out),
            )
        }
    }

    fun importYoutubeAccount(sourceId: String, selection: YoutubeImportSelection) {
        if (_uiState.value.youtubeImport.isRunning) return
        val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        if (!source.isAuthenticated) {
            _uiState.update {
                it.copy(
                    youtubeImport = YoutubeImportUiState(
                        errorMessage = text(R.string.youtube_import_login_required),
                    ),
                )
            }
            return
        }
        if (
            !selection.subscriptions &&
            !selection.history &&
            !selection.playlists &&
            !selection.likedVideos
        ) {
            return
        }

        val profileAtStart = activeProfileId
        val libraryAtStart = libraryRepository
        val preferencesAtStart = preferences
        val importGeneration = ++youtubeImportGeneration
        _uiState.update {
            it.copy(
                youtubeImport = YoutubeImportUiState(
                    isRunning = true,
                    stage = YoutubeImportStageUi.Connecting,
                ),
            )
        }
        youtubeImportJob = viewModelScope.launch {
            try {
                val result = engine.importUserData(
                    sourceId = sourceId,
                    selection = EngineUserImportSelection(
                        subscriptions = selection.subscriptions,
                        history = selection.history,
                        playlists = selection.playlists,
                        likedVideos = selection.likedVideos,
                    ),
                ) { progress ->
                    if (importGeneration != youtubeImportGeneration) return@importUserData
                    _uiState.update { state ->
                        state.copy(
                            youtubeImport = state.youtubeImport.copy(
                                stage = when (progress.stage) {
                                    EngineUserImportStage.Connecting ->
                                        YoutubeImportStageUi.Connecting
                                    EngineUserImportStage.Subscriptions ->
                                        YoutubeImportStageUi.Subscriptions
                                    EngineUserImportStage.History ->
                                        YoutubeImportStageUi.History
                                    EngineUserImportStage.Playlists ->
                                        YoutubeImportStageUi.Playlists
                                },
                                completed = progress.completed,
                                total = progress.total,
                                currentItemCompleted = progress.currentItemCompleted,
                            ),
                        )
                    }
                }
                if (!isActive || importGeneration != youtubeImportGeneration) {
                    throw CancellationException()
                }
                if (profileAtStart != activeProfileId) {
                    error(text(R.string.profile_changed_during_import))
                }
                applyAccountImportTransaction(
                    repository = libraryAtStart,
                    preferences = preferencesAtStart,
                    result = result,
                    repairSyntheticHistoryDates = selection.history,
                )
                val importedSnapshot = withContext(Dispatchers.IO) {
                    libraryAtStart.snapshot()
                }
                if (!isActive || importGeneration != youtubeImportGeneration) {
                    throw CancellationException()
                }
                result.subscriptions.forEach { remoteChannels[it.id] = it }
                result.videos.forEach { video ->
                    remoteVideos[video.id] = video
                    registerRemoteChannel(video)
                }
                followedCreatorIds = preferencesAtStart.followedCreatorIds()
                applyLibrarySnapshot(importedSnapshot)
                invalidateSubscriptionFeedCaches()
                _uiState.update { state ->
                    state.copy(
                        channels = visibleKnownChannels(),
                        followedCreatorIds = followedCreatorIds,
                        youtubeImport = YoutubeImportUiState(
                            resultMessage = text(
                                R.string.youtube_import_summary,
                                result.subscriptions.size,
                                result.historyCount,
                                result.playlists.size,
                            ),
                            warningMessage = result.warnings
                                .take(3)
                                .joinToString("\n")
                                .takeIf(String::isNotBlank),
                        ),
                    )
                }
                if (selection.subscriptions) refreshHome()
            } catch (error: CancellationException) {
                if (importGeneration == youtubeImportGeneration) {
                    _uiState.update {
                        it.copy(youtubeImport = YoutubeImportUiState())
                    }
                }
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                if (importGeneration == youtubeImportGeneration) {
                    _uiState.update {
                        it.copy(
                            youtubeImport = YoutubeImportUiState(
                                errorMessage = friendlyError(error, R.string.youtube_import_failed),
                            ),
                        )
                    }
                }
            } finally {
                if (importGeneration == youtubeImportGeneration) {
                    youtubeImportJob = null
                }
            }
        }
    }

    fun dismissYoutubeImport() {
        youtubeImportGeneration += 1
        youtubeImportJob?.cancel()
        youtubeImportJob = null
        _uiState.update { it.copy(youtubeImport = YoutubeImportUiState()) }
    }

    fun setYoutubeImportSchedule(
        sourceId: String,
        interval: YoutubeImportInterval,
        selection: YoutubeImportSelection,
    ) {
        val schedule = YoutubeImportScheduleUiState(sourceId, interval, selection)
        YoutubeImportScheduler.update(getApplication(), activeProfileId, schedule)
        _uiState.update { it.copy(youtubeImportSchedule = schedule) }
        observeScheduledYoutubeImports()
    }

    fun exportLibrary(format: LibraryExportFormat, destination: Uri) {
        if (libraryExportJob?.isActive == true) return
        val profileAtStart = activeProfileId
        val repositoryAtStart = libraryRepository
        _uiState.update {
            it.copy(
                libraryTransfer = com.futo.platformplayer.compose.ui.LibraryTransferUiState(
                    isRunning = true,
                    title = text(
                        if (format == LibraryExportFormat.Grayjay) {
                            R.string.export_grayjay_data
                        } else {
                            R.string.export_newpipe_data
                        },
                    ),
                ),
            )
        }
        libraryExportJob = viewModelScope.launch {
            val exportContext = currentCoroutineContext()
            val exportJob = exportContext[Job]
            var completed = false
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    repositoryAtStart.snapshot()
                }
                if (profileAtStart != activeProfileId) throw CancellationException()
                val channels = visibleKnownChannels().filter { it.id in followedCreatorIds }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver
                        .openOutputStream(destination, "w")
                        ?.use { output ->
                            libraryBackupExporter.export(
                                format = format,
                                videos = snapshot.videos,
                                playlists = snapshot.playlists,
                                channels = channels,
                                output = output,
                                checkActive = { exportContext.ensureActive() },
                            )
                        }
                        ?: error(text(R.string.export_failed))
                }
                completed = true
                Toast.makeText(
                    getApplication(),
                    text(R.string.export_completed),
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "Library export failed.", error)
                Toast.makeText(
                    getApplication(),
                    friendlyError(error, R.string.export_failed),
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                if (!completed) withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    runCatching {
                        android.provider.DocumentsContract.deleteDocument(
                            getApplication<Application>().contentResolver, destination,
                        )
                    }
                }
                if (libraryExportJob === exportJob) {
                if (profileAtStart == activeProfileId) _uiState.update {
                    it.copy(
                        libraryTransfer = com.futo.platformplayer.compose.ui.LibraryTransferUiState(),
                    )
                }
                libraryExportJob = null
                }
            }
        }
    }

    fun cancelYoutubeImportJobs() {
        if (_uiState.value.youtubeImport.isRunning) dismissYoutubeImport()
        val background = _uiState.value.backgroundYoutubeImport
        val workId = background.workId ?: return
        YoutubeImportScheduler.cancelRunningAndReschedule(
            context = getApplication(),
            profileId = activeProfileId,
            workId = workId,
        )
    }

    private fun observeScheduledYoutubeImports() {
        observeHistoryClassification()
        youtubeImportWorkObservationJob?.cancel()
        val profileId = activeProfileId
        backgroundYoutubeImportWasRunning = false
        youtubeImportWorkObservationJob = viewModelScope.launch {
            val manager = WorkManager.getInstance(getApplication<Application>())
            while (isActive && profileId == activeProfileId) {
                val workInfos = try {
                    withContext(Dispatchers.IO) {
                        manager.getWorkInfosByTag(
                            YoutubeImportScheduler.profileTag(profileId),
                        ).get()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                    Log.w("GrayjayViewModel", "Could not observe background imports.", error)
                    delay(2_000L)
                    continue
                }
                if (profileId != activeProfileId) return@launch
                val running = workInfos.firstOrNull { it.state == WorkInfo.State.RUNNING }
                val hadRunningImport = backgroundYoutubeImportWasRunning
                backgroundYoutubeImportWasRunning = running != null
                val progress = running?.progress ?: androidx.work.Data.EMPTY
                val stage = progress.getString(YoutubeImportScheduler.KEY_STAGE)
                    ?.let { runCatching { YoutubeImportStageUi.valueOf(it) }.getOrNull() }
                _uiState.update { state ->
                    state.copy(
                        backgroundYoutubeImport = if (running == null) {
                            BackgroundYoutubeImportUiState()
                        } else {
                            BackgroundYoutubeImportUiState(
                                isRunning = true,
                                stage = stage,
                                completed = progress.getInt(
                                    YoutubeImportScheduler.KEY_COMPLETED,
                                    0,
                                ),
                                total = progress.keyValueMap
                                    .takeIf { YoutubeImportScheduler.KEY_TOTAL in it }
                                    ?.let {
                                        progress.getInt(YoutubeImportScheduler.KEY_TOTAL, 0)
                                    },
                                currentItemCompleted = progress.keyValueMap
                                    .takeIf { YoutubeImportScheduler.KEY_CURRENT_ITEM in it }
                                    ?.let {
                                        progress.getInt(
                                            YoutubeImportScheduler.KEY_CURRENT_ITEM,
                                            0,
                                        )
                                    },
                                workId = running.id.toString(),
                            )
                        },
                    )
                }
                if (hadRunningImport && running == null) {
                    val repository = libraryRepository
                    val importPreferences = preferences
                    val snapshot = withContext(Dispatchers.IO) {
                        repository.snapshot()
                    }
                    if (profileId != activeProfileId || repository !== libraryRepository) return@launch
                    followedCreatorIds = importPreferences.followedCreatorIds()
                    importPreferences.loadImportedChannels().forEach {
                        remoteChannels[it.id] = it
                    }
                    applyLibrarySnapshot(snapshot)
                    invalidateSubscriptionFeedCaches()
                    _uiState.update {
                        it.copy(
                            channels = visibleKnownChannels(),
                            followedCreatorIds = followedCreatorIds,
                        )
                    }
                }
                delay(if (running == null) 2_000L else 500L)
            }
        }
    }

    // In-app navigation is owned by the initiating tap. Resolving a source must not undo
    // a later minimize, back gesture or tab change while the request is still loading.
    fun openVideo(videoId: String) = openVideoInternal(videoId)

    /** Called only by the mounted phone-only Brainrot pager; empty means the session ended. */
    fun updateShortsPrefetchWindow(videoIds: List<String>) {
        if (!preferences.brainrotShortsEnabled || videoIds.isEmpty() || _uiState.value.home.selectedFeed != HomeFeedType.Shorts) {
            clearShortsPrefetch(); return
        }
        val allowedIds = _uiState.value.home.videos.filter { it.sourceId.equals("youtube", true) }.mapTo(HashSet()) { it.id }
        val videos = videoIds.distinct().take(3).filter { it in allowedIds }.mapNotNull(::findVideo)
        shortsPrefetch.update(shortsPrefetchContext(), videos)
        _uiState.value.nowPlaying.video?.takeIf { it.id in videoIds && !it.playbackFromDownload && it.playbackUrl.isNotBlank() }
            ?.let { shortsPrefetch.rememberPlayed(shortsPrefetchContext(), it) }
    }

    private fun shortsPrefetchContext(): String = listOf(activeProfileId, preferences.youtubeBackendMode.name,
        preferences.preferredAudioLanguage, preferences.preferOriginalAudio.toString(),
        preferences.preferredVideoQuality.toString()).joinToString("|")

    private fun clearShortsPrefetch() {
        if (shortsPrefetchDelegate.isInitialized()) shortsPrefetch.clear()
    }

    private fun openVideoInternal(
        videoId: String,
        publishNavigationWhenStarted: Boolean = false,
        playWhenReadyOverride: Boolean? = null,
        initialPositionMs: Long? = null,
    ) {
        val video = findVideo(videoId) ?: return
        if (video.scheduledStartAtMs > System.currentTimeMillis()) {
            showScheduledVideoDialog(video)
            return
        }
        val shouldRecheckPossibleScheduledLive =
            video.sourceId == "youtube" && video.title.contains("(live)", ignoreCase = true)
        if (!video.isAvailable && !shouldRecheckPossibleScheduledLive) {
            showVideoOpenDialog(video, permanentlyUnavailable = true)
            return
        }
        val resumePositionFraction = if (initialPositionMs != null) null else video.resumePositionFraction()
        seekPreviewPause.cancel()
        val profileAtStart = activeProfileId
        videoOpenRequestGeneration += 1L
        val requestGeneration = videoOpenRequestGeneration
        val previousNowPlaying = _uiState.value.nowPlaying
        pendingPlaybackVideoId = video.id
        resetSponsorBlockSession(video.id)
        detailsJob?.cancel()
        storyboardJob?.cancel()
        extrasPagingJobs.cancelAndClearJobs()
        commentRepliesJob?.cancel()
        engine.pausePlayback()
        _uiState.update { state ->
            state.copy(
                nowPlaying = NowPlayingUiState(
                    video = video,
                    isLoadingPlayback = true,
                    isLoadingExtras = true,
                    isFollowing = preferences.isCreatorFollowed(video.creatorKey()),
                    resumePositionFraction = resumePositionFraction,
                ),
            )
        }
        if (publishNavigationWhenStarted) {
            publishExternalNavigation(ExternalNavigationKind.Video, video.id)
        }
        detailsJob = viewModelScope.launch {
            try {
                val resolved = resolveForPlayback(video, profileAtStart).copy(
                    isAvailable = true,
                    scheduledStartAtMs = 0L,
                )
                if (
                    requestGeneration != videoOpenRequestGeneration ||
                    profileAtStart != activeProfileId ||
                    pendingPlaybackVideoId != video.id
                ) {
                    return@launch
                }
                val generation = invalidatePlaybackQueue()
                activePlaylistId = null
                _uiState.update { it.copy(playbackQueueVideos = listOf(resolved), temporaryPlaybackQueue = com.futo.platformplayer.compose.data.temporaryPlaybackQueue(
                    null, listOf(resolved.id), text(R.string.temporary_queue_title), "temporary-queue:$activeProfileId:$generation")) }
                // recordHistory below persists the resolved availability and schedule together.
                // Two standalone mutations here rewrote the whole library before the first frame.
                remoteVideos[resolved.id] = resolved
                registerRemoteChannel(resolved)
                recordHistory(resolved)
                // Only replace the current item after the source returned a playable descriptor.
                // This keeps the existing player and screen intact for removed/private videos.
                engine.pausePlayback()
                _uiState.update { current ->
                    if (
                        requestGeneration != videoOpenRequestGeneration ||
                        pendingPlaybackVideoId != video.id ||
                        profileAtStart != activeProfileId
                    ) {
                        current
                    } else current.copy(
                        channels = visibleKnownChannels(),
                        videos = current.videos.map { if (it.id == resolved.id) resolved else it },
                        search = current.search.copy(
                            videos = current.search.videos.map { if (it.id == resolved.id) resolved else it },
                        ),
                        nowPlaying = NowPlayingUiState(
                            video = resolved,
                            isLoadingPlayback = true,
                            isLoadingExtras = true,
                            isFollowing = preferences.isCreatorFollowed(resolved.creatorKey()),
                            resumePositionFraction = resumePositionFraction,
                        ),
                    )
                }
                scheduleResumePromptDismiss(resolved.id, resumePositionFraction)
                openLocallyOrCast(
                    video = resolved,
                    playWhenReady = playWhenReadyOverride ?: (resolved.playbackFromDownload || resolved.contentUrl.isNotBlank()),
                    castPositionMs = initialPositionMs ?: 0L,
                )
                _uiState.update { state ->
                    if (state.nowPlaying.video?.id != resolved.id) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(isLoadingPlayback = false),
                    )
                }
                if (pendingPlaybackVideoId == video.id) pendingPlaybackVideoId = null
                applyPlaybackPreferences()
                requestStoryboard(resolved, generation)
                requestSponsorBlockSegments(resolved)
                loadExtras(resolved)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                if (
                    requestGeneration != videoOpenRequestGeneration ||
                    pendingPlaybackVideoId != video.id
                ) {
                    return@launch
                }
                Log.e("GrayjayViewModel", "Could not resolve video from ${video.sourceId}.", error)
                if (pendingPlaybackVideoId == video.id) pendingPlaybackVideoId = null
                val scheduled = error.scheduledVideoException()
                if (scheduled != null) {
                    tryLibraryMutation { libraryRepository.setAvailable(video.id, true) }
                    tryLibraryMutation { libraryRepository.setScheduledStart(video.id, scheduled.scheduledStartAtMs) }
                    _uiState.update { state ->
                        updateVideoEverywhere(state, video.id) { current ->
                            current.copy(
                                isAvailable = true,
                                scheduledStartAtMs = scheduled.scheduledStartAtMs,
                                metadata = scheduledVideoDate(scheduled.scheduledStartAtMs),
                            )
                        }.copy(
                            nowPlaying = previousNowPlaying,
                            videoOpenDialog = videoOpenDialog(
                                video = video,
                                permanentlyUnavailable = false,
                                scheduledStartAtMs = scheduled.scheduledStartAtMs,
                            ),
                        )
                    }
                    saveHomeToSession()
                    requestSponsorBlockSegments(previousNowPlaying.video)
                    return@launch
                }
                val kind = classifyBackendFailure(error, video.sourceId)
                val permanentlyUnavailable = kind !in setOf(BackendFailureKind.YoutubeCheck, BackendFailureKind.YoutubeSession, BackendFailureKind.Login, BackendFailureKind.Membership,
                    BackendFailureKind.Network, BackendFailureKind.Timeout, BackendFailureKind.RateLimit) && isPermanentlyUnavailableVideo(
                    error = error,
                    videoTitle = video.title,
                    isLive = video.isLive,
                )
                if (permanentlyUnavailable) {
                    tryLibraryMutation { libraryRepository.setAvailable(video.id, false) }
                    _uiState.update { state ->
                        updateVideoEverywhere(state, video.id) { current ->
                            current.copy(isAvailable = false)
                        }.copy(
                            nowPlaying = previousNowPlaying,
                            videoOpenDialog = videoOpenDialog(
                                video = video,
                                permanentlyUnavailable = true,
                            ),
                        )
                    }
                    saveHomeToSession()
                    requestSponsorBlockSegments(previousNowPlaying.video)
                } else {
                    val message = friendlyBackendMessage(getApplication(), error, source = video.sourceId)
                    _uiState.update { state ->
                        state.copy(
                            nowPlaying = previousNowPlaying,
                            videoOpenDialog = videoOpenDialog(
                                video = video,
                                permanentlyUnavailable = false,
                                message = message,
                                failureKind = kind,
                            ),
                        )
                    }
                    requestSponsorBlockSegments(previousNowPlaying.video)
                }
            }
        }
    }

    fun dismissVideoOpenDialog() {
        _uiState.update { it.copy(videoOpenDialog = null) }
    }

    private fun showVideoOpenDialog(video: VideoUiModel, permanentlyUnavailable: Boolean) {
        _uiState.update {
            it.copy(videoOpenDialog = videoOpenDialog(video, permanentlyUnavailable))
        }
    }

    private fun showScheduledVideoDialog(video: VideoUiModel) {
        val profileAtSchedule = activeProfileId
        viewModelScope.launch(Dispatchers.IO) {
            com.futo.platformplayer.compose.background.LiveReminders.observe(getApplication(), profileAtSchedule, listOf(video))
        }
        _uiState.update {
            it.copy(
                videoOpenDialog = videoOpenDialog(
                    video = video,
                    permanentlyUnavailable = false,
                    scheduledStartAtMs = video.scheduledStartAtMs,
                ),
            )
        }
    }

    private fun videoOpenDialog(
        video: VideoUiModel,
        permanentlyUnavailable: Boolean,
        message: String? = null,
        scheduledStartAtMs: Long = 0L,
        failureKind: BackendFailureKind? = null,
    ) = com.futo.platformplayer.compose.ui.VideoOpenDialogUiModel(
        videoId = video.id,
        title = video.title,
        message = message ?: when {
            scheduledStartAtMs > 0L -> text(
                R.string.video_scheduled_message,
                scheduledVideoDate(scheduledStartAtMs),
            )
            permanentlyUnavailable -> text(R.string.video_no_longer_available_message)
            else -> text(R.string.video_details_load_failed)
        },
        permanentlyUnavailable = permanentlyUnavailable,
        scheduledStartAtMs = scheduledStartAtMs,
        headlineRes = failureKind?.title,
        showAsDialog = failureKind?.needsAction ?: true,
        noticeMessage = failureKind?.let {
            (if (it == BackendFailureKind.Source && !message.isNullOrBlank()) message.substringBefore(". ").trimEnd('.') else text(it.title)) +
                ". " + text(R.string.try_again)
        },
    )

    private fun scheduledVideoDate(startAtMs: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(startAtMs))

    private fun requestStoryboard(video: VideoUiModel, generation: Long, forceRefresh: Boolean = false) {
        if ((!forceRefresh && video.storyboard != null) || video.isLive || video.playbackAudioOnly) return
        storyboardJob?.cancel()
        storyboardJob = viewModelScope.launch {
            val storyboard = try {
                engine.loadStoryboard(video, forceRefresh)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.d("GrayjayViewModel", "Storyboard lookup failed for ${video.id}.", error)
                null
            } ?: return@launch
            if (
                generation != playbackGeneration ||
                _uiState.value.nowPlaying.video?.id != video.id
            ) return@launch
            val updated = video.copy(storyboard = storyboard)
            remoteVideos[updated.id] = updated
            _uiState.update { state ->
                if (state.nowPlaying.video?.id != video.id) state else state.copy(
                    nowPlaying = state.nowPlaying.copy(video = updated),
                )
            }
        }
    }

    fun refreshStoryboard(videoId: String) {
        val video = _uiState.value.nowPlaying.video?.takeIf { it.id == videoId } ?: return
        val now = System.currentTimeMillis()
        if (now - storyboardRefreshAt.getOrDefault(videoId, 0L) < 30_000L) return
        storyboardRefreshAt[videoId] = now
        val withoutExpiredStoryboard = video.copy(storyboard = null)
        remoteVideos[videoId] = withoutExpiredStoryboard
        _uiState.update { state ->
            if (state.nowPlaying.video?.id == videoId) state.copy(
                nowPlaying = state.nowPlaying.copy(video = withoutExpiredStoryboard),
            ) else state
        }
        requestStoryboard(withoutExpiredStoryboard, playbackGeneration, forceRefresh = true)
    }

    fun playQueue(videoIds: List<String>) {
        activePlaylistId = null
        startQueue(videoIds)
    }

    fun playQueuedVideo(videoId: String) {
        val ids = playbackQueueSession?.orderedVideoIds?.toList()
            ?: _uiState.value.temporaryPlaybackQueue?.videoIds
            ?: engine.playback.value.queueVideoIds
        if (videoId !in ids) return
        startQueue(playlistQueueFrom(ids, videoId))
    }

    fun setYoutubeAutoplayEnabled(enabled: Boolean) {
        val wasEnabled = preferences.youtubeAutoplayEnabled
        preferences.youtubeAutoplayEnabled = enabled
        _uiState.update { it.copy(youtubeAutoplayEnabled = enabled) }
        if (enabled && !wasEnabled) {
            autoplayCancelledFor = null
            autoplayRecommendations?.let { (videoId, recommendations) ->
                _uiState.value.nowPlaying.video?.takeIf { it.id == videoId }
                    ?.let { prepareYoutubeAutoplay(it, recommendations) }
            }
        }
        if (!enabled) {
            cancelYoutubeAutoplay()
            if (playbackQueueSession?.automatic == true) {
                playbackQueueSession = null
                publishLogicalQueue()
            }
        }
    }

    fun cancelYoutubeAutoplay() {
        autoplayCancelledFor = engine.playback.value.currentVideoId
        clearAutoplayPreparation()
    }

    private fun clearAutoplayPreparation() {
        autoplayRequests.next()
        autoplayJob?.cancel()
        autoplayCountdownJob?.cancel()
        autoplayPrepared = null
        _uiState.update { it.copy(youtubeAutoplay = null) }
    }

    private fun updateYoutubeAutoplayCountdown() {
        val prepared = autoplayPrepared ?: return
        val current = engine.playback.value.currentVideoId
        if (current != prepared.first || engine.player.playbackState != androidx.media3.common.Player.STATE_ENDED) {
            autoplayCountdownJob?.cancel()
            _uiState.update { if (it.youtubeAutoplay == null) it else it.copy(youtubeAutoplay = null) }
            return
        }
        if (!preferences.youtubeAutoplayEnabled || pendingPlaybackVideoId != null || activePlaylistId != null ||
            playbackQueueSession?.automatic != true || !engine.player.playWhenReady ||
            autoplayCancelledFor == current || autoplayCountdownJob?.isActive == true) return
        val generation = playbackGeneration
        val profile = activeProfileId
        val request = autoplayRequests.current()
        autoplayCountdownJob = viewModelScope.launch {
            val completed = youtubeAutoplayCountdown(
                delaySeconds = com.futo.platformplayer.compose.ui.InteractionFeatures(getApplication()).autoplayDelaySeconds,
                valid = {
                autoplayRequests.isCurrent(request) && generation == playbackGeneration && profile == activeProfileId &&
                    preferences.youtubeAutoplayEnabled && engine.playback.value.currentVideoId == current &&
                    engine.player.playbackState == androidx.media3.common.Player.STATE_ENDED &&
                    engine.player.playWhenReady && autoplayCancelledFor != current &&
                    activePlaylistId == null && pendingPlaybackVideoId == null &&
                    playbackQueueSession?.automatic == true && !engine.player.hasNextMediaItem()
            }, tick = { seconds ->
                _uiState.update { it.copy(youtubeAutoplay = YoutubeAutoplayUiState(prepared.second.title, seconds)) }
            })
            if (!completed) {
                _uiState.update { it.copy(youtubeAutoplay = null) }
                return@launch
            }
            val session = playbackQueueSession?.takeIf { it.automatic } ?: return@launch
            if (engine.player.hasNextMediaItem()) return@launch
            val next = prepared.second
            autoplayPrepared = null
            remoteVideos[next.id] = next
            session.knownVideoIds.add(next.id)
            session.orderedVideoIds.add(next.id)
            _uiState.update { it.copy(youtubeAutoplay = null) }
            try {
                engine.appendToQueue(listOf(next), session.orderedVideoIds.toList())
                publishLogicalQueue()
                engine.player.seekToNextMediaItem()
                engine.player.prepare()
                engine.resumePlayback()
            } catch (error: Exception) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                session.knownVideoIds.remove(next.id)
                session.orderedVideoIds.remove(next.id)
                autoplayCancelledFor = current
                publishLogicalQueue()
                Log.w("GrayjayViewModel", "Could not start automatic next video.", error)
            }
        }
    }

    private fun prepareYoutubeAutoplay(video: VideoUiModel, recommendations: List<VideoUiModel>) {
        if (!preferences.youtubeAutoplayEnabled || pendingPlaybackVideoId != null ||
            activePlaylistId != null || video.sourceId != "youtube" || video.isShort || video.isLive ||
            autoplayCancelledFor == video.id || engine.playback.value.currentVideoId != video.id ||
            (playbackQueueSession?.automatic == false) ||
            engine.player.hasNextMediaItem() || autoplayJob?.isActive == true) return
        val generation = playbackGeneration
        val profile = activeProfileId
        val request = autoplayRequests.next()
        val session = playbackQueueSession ?: PlaybackQueueSession(generation, profile, null,
            mutableListOf(), linkedSetOf(video.id), mutableListOf(video.id), automatic = true)
            .also { playbackQueueSession = it }
        val candidates = youtubeAutoplayCandidates(recommendations, session.knownVideoIds)
        autoplayJob = viewModelScope.launch {
            for (candidate in candidates.take(5)) {
                currentCoroutineContext().ensureActive()
                if (!autoplayRequests.isCurrent(request)) return@launch
                val resolved = try { kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                    resolveForPlayback(candidate, profile, EngineResolvePriority.Prefetch)
                } ?: continue }
                catch (error: CancellationException) { throw error }
                catch (error: Exception) { continue }
                currentCoroutineContext().ensureActive()
                if (!autoplayRequests.isCurrent(request) || !preferences.youtubeAutoplayEnabled || generation != playbackGeneration || profile != activeProfileId ||
                    playbackQueueSession !== session || engine.playback.value.currentVideoId != video.id ||
                    pendingPlaybackVideoId != null || engine.player.hasNextMediaItem()) return@launch
                autoplayPrepared = video.id to resolved
                updateYoutubeAutoplayCountdown()
                return@launch
            }
        }
    }

    fun playSearchResults(videoIds: List<String>) {
        val now = System.currentTimeMillis()
        val videos = videoIds.distinct().mapNotNull(::findVideo)
            .filter { it.isAvailable && it.scheduledStartAtMs <= now }
        if (videos.isEmpty()) return
        playQueue(videos.map(VideoUiModel::id))
        publishExternalNavigation(ExternalNavigationKind.Video, videos.first().id)
    }

    fun enqueueVideos(videoIds: List<String>) {
        cancelYoutubeAutoplay()
        val requested = videoIds.distinct().mapNotNull(::findVideo)
        if (requested.isEmpty()) return
        val requestedProfile = activeProfileId
        val requestedRepository = libraryRepository
        queueMutations.launch {
            if (activeProfileId != requestedProfile || libraryRepository !== requestedRepository) return@launch
            enqueueVideosWithoutBlockingUi(requested)
        }
    }

    fun playNext(videoId: String) {
        val currentId = engine.playback.value.currentVideoId ?: return
        if (videoId == currentId) return
        val session = playbackQueueSession
        if (session != null && videoId in session.orderedVideoIds) {
            session.orderedVideoIds.remove(videoId)
            val currentIndex = session.orderedVideoIds.indexOf(currentId)
            session.orderedVideoIds.add((currentIndex + 1).coerceAtLeast(0), videoId)
            session.pendingVideos.firstOrNull { it.id == videoId }?.let { pending ->
                session.pendingVideos.remove(pending)
                session.pendingVideos.add(0, pending)
            }
        }
        engine.moveQueueItemNext(videoId)
        publishLogicalQueue()
        prepareQueueLookAhead()
    }

    private fun enqueueVideosWithoutBlockingUi(requested: List<VideoUiModel>) {
        val profileAtStart = activeProfileId
        val generationAtStart = playbackGeneration
        val currentPlayback = engine.playback.value
        val currentSession = playbackQueueSession
        val additionIds = unqueuedVideoIds(
            requestedVideoIds = requested.map(VideoUiModel::id),
            activeQueueVideoIds = currentPlayback.queueVideoIds,
            knownQueueVideoIds = currentSession?.knownVideoIds.orEmpty(),
        ).toSet()
        val additions = requested.filter { it.id in additionIds }
        if (additions.isEmpty()) return

        val currentVideoId = currentPlayback.currentVideoId
            ?: _uiState.value.nowPlaying.video?.id
        if (pendingPlaybackVideoId != null && currentSession == null) {
            playQueue(listOfNotNull(pendingPlaybackVideoId) + requested.map(VideoUiModel::id))
            return
        }
        if (currentVideoId == null || engine.player.mediaItemCount == 0) {
            playQueue(requested.map(VideoUiModel::id))
            return
        }
        // Enqueue only changes the in-memory playback session, never a saved collection.
        val previousTemporaryQueue = _uiState.value.temporaryPlaybackQueue
        activePlaylistId = null
        _uiState.update { it.copy(temporaryPlaybackQueue = previousTemporaryQueue) }
        val queueSession = currentSession?.copy(playlistId = null, automatic = false)
            ?: PlaybackQueueSession(
                generation = generationAtStart,
                profileId = profileAtStart,
                playlistId = null,
                pendingVideos = mutableListOf(),
                knownVideoIds = currentPlayback.queueVideoIds.toMutableSet(),
                orderedVideoIds = currentPlayback.queueVideoIds.toMutableList(),
            )
        playbackQueueSession = queueSession
        // A look-ahead already resolving for the previous session object would discard its result
        // and leave nothing running; restart it for the session that now owns the queue.
        queuePreparation.cancel()
        additions.forEach { video ->
            if (queueSession.knownVideoIds.add(video.id)) {
                queueSession.pendingVideos += video
                queueSession.orderedVideoIds += video.id
            }
        }
        publishLogicalQueue()
        prepareQueueLookAhead()
    }

    fun playPlaylist(playlistId: String) {
        val playlist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        activePlaylistId = playlistId
        startQueue(playlistPlaybackOrder(playlist.videoIds, shuffle = playlistId in _uiState.value.shuffledPlaylistIds))
        rememberPlayedPlaylist(playlist)
    }

    fun playPlaylistFrom(playlistId: String, videoId: String) {
        val playlist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val queueIds = playlistPlaybackOrder(playlist.videoIds, videoId, playlistId in _uiState.value.shuffledPlaylistIds)
        if (queueIds.isEmpty()) return
        activePlaylistId = playlistId
        startQueue(queueIds)
        rememberPlayedPlaylist(playlist)
    }

    fun playPlaylistOrder(playlistId: String, draft: List<String>) {
        fun play(playlist: PlaylistUiModel, available: List<String>) {
            val ids = com.futo.platformplayer.compose.ui.screens.reconcileReorderDraft(draft, available)
            if (ids.isEmpty()) return
            activePlaylistId = playlist.id.takeIf { playlist.sourceId.isBlank() }
            _uiState.update { it.copy(playbackPlaylist = playlist) }
            startQueue(ids)
            rememberPlayedPlaylist(playlist)
            publishExternalNavigation(ExternalNavigationKind.Video, ids.first())
        }
        val remote = _uiState.value.remotePlaylistDetail.playlist
        if (remote?.id == playlistId && remote.sourceId.isNotBlank()) {
            launchRemotePlaylistFullLoad { playlist, videos ->
                if (playlist.id == playlistId) play(playlist, videos.map(VideoUiModel::id))
            }
        } else {
            val playlist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
            play(playlist, playlist.videoIds)
        }
    }

    fun setPlaylistShuffled(playlistId: String, shuffled: Boolean) {
        playlistPlaybackPreferences.setShuffled(playlistId, shuffled)
        _uiState.update { it.copy(shuffledPlaylistIds = playlistPlaybackPreferences.shuffledIds()) }
    }

    fun updatePlaylistPlaybackOrder(playlistId: String, orderedIds: List<String>) {
        val session = playbackQueueSession ?: return
        if (activePlaylistId != playlistId && _uiState.value.playbackPlaylist?.id != playlistId) return
        if (session.profileId != activeProfileId || session.generation != playbackGeneration || _uiState.value.playback.isCasting) return
        val current = engine.playback.value.currentVideoId ?: return
        val ids = orderedIds.distinct().filter { findVideo(it) != null }
        if (current !in ids) return
        queuePreparation.cancel()
        session.knownVideoIds.clear()
        session.knownVideoIds.addAll(ids)
        session.orderedVideoIds.clear()
        session.orderedVideoIds.addAll(ids)
        engine.reorderPreparedQueue(ids)
        val prepared = engine.playback.value.queueVideoIds.toSet()
        session.pendingVideos.clear()
        session.pendingVideos.addAll(ids.drop(ids.indexOf(current) + 1).filterNot(prepared::contains).mapNotNull(::findVideo))
        publishLogicalQueue()
        prepareQueueLookAhead()
    }

    private fun rememberPlayedPlaylist(playlist: PlaylistUiModel) {
        if (preferences.privateSessionEnabled) return
        playlistPlaybackPreferences.record(playlist)
        _uiState.update { it.copy(recentPlaylists = playlistPlaybackPreferences.recent()) }
    }

    private fun startQueue(videoIds: List<String>) {
        val queue = videoIds.distinct().mapNotNull(::findVideo)
        if (queue.isEmpty()) {
            invalidatePlaybackQueue()
            activePlaylistId = null
            return
        }
        val generation = invalidatePlaybackQueue()
        val profileAtStart = activeProfileId
        pendingPlaybackVideoId = queue.first().id
        resetSponsorBlockSession(queue.first().id)
        val playlistIdForQueue = activePlaylistId
        playbackQueueSession = PlaybackQueueSession(
            generation = generation,
            profileId = profileAtStart,
            playlistId = playlistIdForQueue,
            pendingVideos = queue.drop(1).toMutableList(),
            knownVideoIds = queue.mapTo(linkedSetOf(), VideoUiModel::id),
            orderedVideoIds = queue.mapTo(mutableListOf(), VideoUiModel::id),
        )
        publishLogicalQueue()
        detailsJob?.cancel()
        storyboardJob?.cancel()
        extrasPagingJobs.cancelAndClearJobs()
        engine.pausePlayback()
        _uiState.update {
            it.copy(
                nowPlaying = NowPlayingUiState(
                    video = queue.first(),
                    isLoadingPlayback = true,
                    isLoadingExtras = true,
                    isFollowing = preferences.isCreatorFollowed(queue.first().creatorKey()),
                    resumePositionFraction = queue.first().resumePositionFraction(),
                ),
            )
        }
        scheduleResumePromptDismiss(queue.first().id, queue.first().resumePositionFraction())
        detailsJob = viewModelScope.launch {
            val first = try {
                resolveForPlayback(queue.first(), profileAtStart)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                if (generation != playbackGeneration) return@launch
                Log.e(
                    "GrayjayViewModel",
                    "Could not resolve the first playlist video from ${queue.first().sourceId}.",
                    error,
                )
                playbackQueueSession = null
                recordHistory(queue.first())
                engine.setMusicPlaybackMode(_uiState.value.usesMusicPresentation())
                engine.open(listOf(queue.first()), queue.first().id, playWhenReady = false)
                if (pendingPlaybackVideoId == queue.first().id) pendingPlaybackVideoId = null
                _uiState.update { state ->
                    if (state.nowPlaying.video?.id != queue.first().id) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(
                            isLoadingPlayback = false,
                            isLoadingExtras = false,
                            errorMessage = friendlyBackendMessage(getApplication(), error, source = queue.first().sourceId),
                        ),
                    )
                }
                return@launch
            }
            if (
                generation != playbackGeneration ||
                profileAtStart != activeProfileId ||
                pendingPlaybackVideoId != first.id
            ) return@launch
            remoteVideos[first.id] = first
            registerRemoteChannel(first)
            recordHistory(first)
            _uiState.update { state ->
                state.copy(
                    nowPlaying = state.nowPlaying.copy(
                        video = first,
                        isFollowing = preferences.isCreatorFollowed(first.creatorKey()),
                    ),
                )
            }
            // Hand the selected item to Media3 before touching later entries. A slow, deleted,
            // restricted, or signed-out item farther down the playlist must never block startup.
            openLocallyOrCast(first, playWhenReady = true)
            _uiState.update { state ->
                if (state.nowPlaying.video?.id != first.id) state else state.copy(
                    nowPlaying = state.nowPlaying.copy(isLoadingPlayback = false),
                )
            }
            if (pendingPlaybackVideoId == first.id) pendingPlaybackVideoId = null
            applyPlaybackPreferences()
            requestStoryboard(first, generation)
            requestSponsorBlockSegments(first)
            prepareQueueLookAhead()
            loadExtras(first)
        }
    }

    /**
     * Keeps a small rolling window in Media3, matching Grayjay's prepare-near-playback behavior.
     * Resolving every playlist entry up front both blocks the first item and lets signed URLs for
     * later entries expire. Completed downloads resolve locally and are appended through the same
     * path, so mixed online/offline playlists retain one deterministic order.
     */
    private fun prepareQueueLookAhead(playback: EnginePlaybackState = engine.playback.value) {
        val session = playbackQueueSession ?: return
        if (System.currentTimeMillis() < queuePreparationBlockedUntilMs) return
        if (session.generation != playbackGeneration || session.profileId != activeProfileId) return
        if (pendingPlaybackVideoId != null) return
        if (playback.currentVideoId == null || engine.player.mediaItemCount == 0) return
        if (preparedQueueItemsAhead(playback.queueVideoIds, playback.currentVideoId) >= QUEUE_LOOKAHEAD) return
        if (session.pendingVideos.isEmpty() || queuePreparation.isRunning) return

        queuePreparation.launch {
            while (true) {
                val currentSession = playbackQueueSession
                if (
                    currentSession !== session ||
                    session.generation != playbackGeneration ||
                    session.profileId != activeProfileId ||
                    engine.player.mediaItemCount == 0
                ) return@launch
                val currentPlayback = engine.playback.value
                if (
                    preparedQueueItemsAhead(
                        currentPlayback.queueVideoIds,
                        currentPlayback.currentVideoId,
                    ) >= QUEUE_LOOKAHEAD
                ) return@launch
                val video = session.pendingVideos.firstOrNull() ?: return@launch
                val resolved = try {
                    resolveForPlayback(video, session.profileId)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                    if (error.hasMessageInChain("TOO_MANY_ACTIVE_STREAMS")) {
                        // Crunchyroll counts every resolved episode as an active stream. Keep the
                        // item pending and back off instead of walking the whole season and
                        // repeatedly exhausting the account's stream allowance.
                        queuePreparationBlockedUntilMs = System.currentTimeMillis() + 30_000L
                        Log.w(
                            "GrayjayViewModel",
                            "Queue look-ahead paused because the source rejected another active stream.",
                        )
                        return@launch
                    }
                    Log.w(
                        "GrayjayViewModel",
                        "Skipping unresolvable queued video ${video.id} from ${video.sourceId}.",
                        error,
                    )
                    if (playbackQueueSession === session) {
                        session.pendingVideos.remove(video)
                        session.orderedVideoIds.remove(video.id)
                        session.knownVideoIds.remove(video.id)
                        publishLogicalQueue()
                    }
                    continue
                }
                if (
                    playbackQueueSession !== session ||
                    session.generation != playbackGeneration ||
                    session.profileId != activeProfileId ||
                    engine.player.mediaItemCount == 0
                ) return@launch
                session.pendingVideos.remove(video)
                remoteVideos[resolved.id] = resolved
                registerRemoteChannel(resolved)
                try {
                    engine.appendToQueue(listOf(resolved), session.orderedVideoIds.toList())
                } catch (error: Throwable) {
                    com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                    Log.w(
                        "GrayjayViewModel",
                        "Could not append queued video ${resolved.id}; continuing with the queue.",
                        error,
                    )
                    session.orderedVideoIds.remove(resolved.id)
                    session.knownVideoIds.remove(resolved.id)
                    publishLogicalQueue()
                }
            }
        }
    }

    private fun invalidatePlaybackQueue(): Long {
        seekPreviewPause.cancel()
        audioLanguageJob?.cancel()
        clearAutoplayPreparation()
        autoplayRecommendations = null
        autoplayCancelledFor = null
        pendingVoicePlayback = null
        playbackRetryJob?.cancel()
        playbackGeneration += 1
        queuePreparationBlockedUntilMs = 0L
        queuePreparation.cancel()
        playbackQueueSession = null
        return playbackGeneration
    }

    fun togglePlayback() {
        seekPreviewPause.cancel()
        pendingVoicePlayback = null
        if (chromecastManager.state.value.isConnected) chromecastManager.togglePlayback()
        else engine.togglePlayback()
    }

    /** Authenticated MCP entry point; never accepts arbitrary intents, URLs, or profile changes. */
    internal fun releaseVoiceVolume(owner: String) = engine.setVoiceListeningVolume(owner, null)

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    internal suspend fun executeVoiceTool(name: String, arguments: org.json.JSONObject): org.json.JSONObject =
        withContext(Dispatchers.Main.immediate) {
            val voiceProfile = activeProfileId
            val voiceRevision = com.futo.platformplayer.compose.voice.VoiceAccess.sessionRevision(getApplication())
            fun verifyVoiceSession() {
                check(voiceProfile == activeProfileId && profileSwitchJob?.isActive != true && !_uiState.value.privateSessionEnabled &&
                    voiceRevision == com.futo.platformplayer.compose.voice.VoiceAccess.sessionRevision(getApplication()) &&
                    com.futo.platformplayer.compose.voice.VoiceAccess.enabled(getApplication()) &&
                    profileRepository.profiles().firstOrNull { it.id == activeProfileId }?.protection ==
                        com.futo.platformplayer.compose.ui.ProfileProtection.None) { "Voice session changed" }
            }
            check(profileSwitchJob?.isActive != true) { "Profile is changing" }
            check(com.futo.platformplayer.compose.voice.VoiceAccess.enabled(getApplication())) { "Voice control disabled" }
            check(!_uiState.value.privateSessionEnabled && profileRepository.profiles()
                .firstOrNull { it.id == activeProfileId }?.protection == com.futo.platformplayer.compose.ui.ProfileProtection.None) {
                "Voice control is unavailable in private or protected profiles"
            }
            if (name in setOf("list_playlists", "play_playlist", "play_named", "search_play", "play_local", "play_random_music", "download_audio", "play_artist", "play_same_artist")) libraryLoadJob?.join()
            verifyVoiceSession()
            val result = org.json.JSONObject()
            fun online() = com.futo.platformplayer.compose.voice.voiceInternetAvailable(getApplication())
            fun offline() = result.put("ok", false).put("networkUnavailable", true)
            suspend fun playableDownloads(): List<VideoUiModel> = withContext(Dispatchers.IO) {
                downloadStore.awaitInitialized()
                downloadStore.playbackDescriptorsFor(voiceProfile, _uiState.value.libraryVideos)
            }
            fun openVoiceVideo(video: VideoUiModel) {
                verifyVoiceSession()
                remoteVideos[video.id] = video
                registerRemoteChannel(video)
                openVideoInternal(video.id, publishNavigationWhenStarted = true)
            }
            when (name) {
                "play_artist", "play_same_artist" -> {
                    val currentId = pendingPlaybackVideoId ?: engine.player.currentMediaItem?.mediaId
                    val previous = voiceArtistSession?.takeIf { it.applies(voiceProfile, currentId, pendingPlaybackVideoId) }
                    val requested = if (name == "play_artist") arguments.optString("query").trim().take(120)
                        else previous?.artist ?: com.futo.platformplayer.compose.voice.inferVoiceArtist(_uiState.value.nowPlaying.video)
                    val artist = requested?.let { com.futo.platformplayer.compose.voice.cleanVoiceArtist(it) }
                    if (artist.isNullOrBlank()) return@withContext result.put("ok", false).put("needsArtist", true)
                    val session = previous?.takeIf { com.futo.platformplayer.compose.voice.VoiceNameMatcher.normalized(it.artist) ==
                        com.futo.platformplayer.compose.voice.VoiceNameMatcher.normalized(artist) }
                    val seen = session?.playedIds.orEmpty()
                    val seenTracks = session?.playedTracks.orEmpty()
                    val currentTrack = currentId?.let(::findVideo)?.takeIf {
                        com.futo.platformplayer.compose.voice.artistVideos(artist, listOf(it)).isNotEmpty()
                    }?.let { com.futo.platformplayer.compose.voice.artistTrackKey(it, artist) }
                    val local = playableDownloads()
                    verifyVoiceSession()
                    var candidates = session?.freshCandidates(System.currentTimeMillis()).orEmpty()
                    val localMatches = withContext(Dispatchers.Default) { com.futo.platformplayer.compose.voice.artistVideos(artist, local) }
                    fun choose(videos: List<VideoUiModel>, repeat: Boolean) = com.futo.platformplayer.compose.voice.chooseArtistVideo(
                        videos, seen, currentId, repeat, artist, seenTracks, currentTrack)
                    var selected = choose(localMatches, false)
                    if (selected == null && online() && !arguments.optBoolean("localOnly")) {
                        selected = choose(candidates, false)
                        if (selected == null) {
                            val results = try { engine.search("$artist official audio", setOf("youtube"), SearchCorpus(emptyList(), emptyList(), emptyList())).videos }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (error: Exception) {
                                if (!online()) return@withContext offline()
                                throw error
                            }
                            verifyVoiceSession()
                            candidates = withContext(Dispatchers.Default) { com.futo.platformplayer.compose.voice.artistVideos(artist, results.take(60)) }
                            selected = choose(candidates, true)
                        }
                    }
                    if (selected == null) selected = choose(localMatches, true)
                    if (selected == null) return@withContext if (!online() && localMatches.isEmpty() && !arguments.optBoolean("localOnly")) offline()
                        else result.put("ok", false).put("noOtherArtistTrack", true)
                    verifyVoiceSession()
                    val chosen = selected
                    voiceArtistSession = com.futo.platformplayer.compose.voice.VoiceArtistSession(
                        voiceProfile, artist, chosen.id, (seen + chosen.id).toList().takeLast(100).toSet(),
                        candidates, if (candidates === session?.candidates) session?.cachedAtMs ?: 0L else System.currentTimeMillis(),
                        (seenTracks + com.futo.platformplayer.compose.voice.artistTrackKey(chosen, artist)).toList().takeLast(100).toSet())
                    openVoiceVideo(chosen)
                    if (!chosen.playbackFromDownload && online()) downloadAudio(chosen.id, null)
                    result.put("ok", true).put("artist", artist).put("title", chosen.title).put("videoId", chosen.id)
                }
                "network_status" -> result.put("available", online())
                "download_audio" -> {
                    val video = findVideo(arguments.getString("videoId"))
                        ?.takeIf { it.sourceId == "youtube" && it.supportsOfflineDownload() }
                        ?: error("Unknown or unsupported video")
                    if (!online()) offline() else {
                        downloadAudio(video.id, null)
                        result.put("ok", true).put("videoId", video.id).put("queued", true)
                    }
                }
                "play_local", "play_random_music" -> {
                    val local = playableDownloads()
                    verifyVoiceSession()
                    val video = if (name == "play_random_music") {
                        com.futo.platformplayer.compose.voice.recentVoiceMusic(_uiState.value.libraryVideos, local,
                            !online() || arguments.optBoolean("localOnly"), engine.player.currentMediaItem?.mediaId).randomOrNull()
                    } else {
                        val query = arguments.getString("query").trim().take(200)
                        require(query.isNotBlank())
                        val playlists = _uiState.value.playlists
                        val ranked = com.futo.platformplayer.compose.voice.VoiceNameMatcher.rank(query, playlists.map {
                            com.futo.platformplayer.compose.voice.VoiceNameCandidate(it.id, it.title)
                        })
                        val playlist = com.futo.platformplayer.compose.voice.VoiceNameMatcher.automatic(ranked)
                            ?.let { match -> playlists.firstOrNull { it.id == match.id } }
                        val byId = local.associateBy { it.id }
                        val queue = playlist?.videoIds?.mapNotNull { byId[it] }.orEmpty()
                        if (playlist != null && queue.isEmpty()) return@withContext result.put("ok", false).put("noLocalContent", true)
                        if (queue.isNotEmpty()) {
                            queue.forEach { remoteVideos[it.id] = it }
                            val ids = playlistPlaybackOrder(queue.map { it.id }, shuffle = playlist?.id in _uiState.value.shuffledPlaylistIds)
                            activePlaylistId = playlist?.id
                            startQueue(ids)
                            playlist?.let(::rememberPlayedPlaylist)
                            publishExternalNavigation(ExternalNavigationKind.Video, ids.first())
                            return@withContext result.put("ok", true).put("title", playlist?.title).put("local", true)
                        }
                        com.futo.platformplayer.compose.voice.rankedVoiceVideos(query, local, VideoUiModel::id,
                            { "${it.creator} ${it.title}" }, VideoUiModel::viewCount, .80).firstOrNull()
                    }
                    if (video == null) result.put("ok", false).put(
                        if (name == "play_random_music" && online() && !arguments.optBoolean("localOnly")) "noRecentMusic" else "noLocalContent", true)
                    else {
                        openVoiceVideo(video)
                        if (online() && video.sourceId == "youtube" && !video.playbackFromDownload) downloadAudio(video.id, null)
                        result.put("ok", true).put("title", video.title)
                    }
                }
                "status" -> result.put("playing", _uiState.value.playback.isPlaying)
                    .put("playWhenReady", engine.player.playWhenReady)
                    .put("playerVolume", engine.player.volume)
                    .put("currentVideoId", engine.player.currentMediaItem?.mediaId.orEmpty())
                    .put("nowPlayingId", _uiState.value.nowPlaying.video?.id.orEmpty())
                    .put("mediaTitle", engine.player.mediaMetadata.title?.toString().orEmpty())
                    .put("notificationActive", com.futo.platformplayer.compose.playback.PlaybackNotificationService.hosts(engine.player))
                    .put("title", _uiState.value.nowPlaying.video?.title.orEmpty())
                "voice_volume" -> {
                    val percent = arguments.getInt("percent")
                    require(percent in -1..100)
                    val owner = arguments.getString("_voiceSession")
                    engine.setVoiceListeningVolume(owner, percent.takeIf { it >= 0 })
                    result.put("ok", true)
                }
                "list_playlists" -> {
                    val all = _uiState.value.playlists
                    val offset = arguments.optInt("offset", 0).coerceIn(0, all.size)
                    result.put("playlists", org.json.JSONArray(all.drop(offset).take(20).map {
                        org.json.JSONObject().put("id", it.id.take(128)).put("title", it.title.take(120))
                    })).put("total", all.size).put("nextOffset", (offset + 20).takeIf { it < all.size } ?: -1)
                }
                "play", "pause" -> {
                    val requested = name == "play"
                    val cast = chromecastManager.state.value
                    if (cast.isConnected) {
                        if (cast.isPlaying != requested) chromecastManager.togglePlayback()
                        result.put("ok", true)
                    } else if (requested && engine.player.mediaItemCount == 0 && pendingPlaybackVideoId == null) {
                        result.put("needsClarification", true).put("kind", "content")
                    } else {
                        pendingVoicePlayback = pendingPlaybackVideoId?.let { it to requested }
                        if (requested && pendingPlaybackVideoId == null) {
                            if (engine.player.playbackState == androidx.media3.common.Player.STATE_ENDED)
                                engine.player.seekToDefaultPosition()
                            engine.resumePlayback()
                        } else if (!requested) engine.pausePlayback()
                        result.put("ok", true)
                    }
                }
                "next" -> { skipToNext(); result.put("ok", true) }
                "previous" -> { skipToPrevious(); result.put("ok", true) }
                "seek" -> {
                    val seconds = arguments.optInt("seconds", 0)
                    require(seconds in -600..600)
                    seekPlaybackBy(seconds * 1000L); result.put("ok", true)
                }
                "volume" -> {
                    val steps = arguments.optInt("steps", 0)
                    require(steps in -5..5)
                    val audio = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                    val stream = android.media.AudioManager.STREAM_MUSIC
                    val maximum = audio.getStreamMaxVolume(stream)
                    val target = (audio.getStreamVolume(stream) + steps).coerceIn(0, maximum)
                    audio.setStreamVolume(stream, target, 0)
                    result.put("ok", true).put("level", target).put("maximum", maximum)
                }
                "play_playlist" -> {
                    val query = arguments.optString("query").trim().take(200)
                    require(query.isNotBlank())
                    val playlists = _uiState.value.playlists
                    val byId = playlists.firstOrNull { it.id == query }
                    val ranked = if (byId != null) emptyList() else withContext(Dispatchers.Default) {
                        com.futo.platformplayer.compose.voice.VoiceNameMatcher.rank(query, playlists.map {
                            com.futo.platformplayer.compose.voice.VoiceNameCandidate(it.id, it.title)
                        })
                    }
                    verifyVoiceSession()
                    val match = byId ?: com.futo.platformplayer.compose.voice.VoiceNameMatcher.automatic(ranked)
                        ?.let { selected -> playlists.firstOrNull { it.id == selected.id } }
                    if (match != null) {
                        if (match.videoIds.isNotEmpty()) {
                            if (!online()) return@withContext executeVoiceTool("play_local", org.json.JSONObject().put("query", match.title))
                            playPlaylist(match.id)
                            publishExternalNavigation(ExternalNavigationKind.Video, pendingPlaybackVideoId ?: match.videoIds.first())
                            result.put("ok", true).put("title", match.title)
                        } else result.put("needsClarification", true).put("kind", "empty")
                    } else {
                        val best = ranked.firstOrNull()?.score ?: 0.0
                        val nearby = ranked.filter { it.score >= maxOf(.55, best - .12) }.take(3)
                        result.put("needsClarification", true).put("kind", when (nearby.size) {
                            0 -> "missing"; 1 -> "confirm"; else -> "ambiguous"
                        }).put("choices", org.json.JSONArray(nearby.map { it.candidate.title.take(120) }))
                            .put("choiceIds", org.json.JSONArray(nearby.map { it.candidate.id }))
                    }
                }
                "search_play", "play_named" -> {
                    val query = arguments.optString("query").trim().take(200)
                    require(query.isNotBlank())
                    if (name == "play_named") {
                        val playlists = _uiState.value.playlists
                        val rankedPlaylists = withContext(Dispatchers.Default) {
                            com.futo.platformplayer.compose.voice.VoiceNameMatcher.rank(query, playlists.map {
                                com.futo.platformplayer.compose.voice.VoiceNameCandidate(it.id, it.title)
                            })
                        }
                        verifyVoiceSession()
                        if (com.futo.platformplayer.compose.voice.VoiceNameMatcher.automatic(rankedPlaylists) != null ||
                            (rankedPlaylists.firstOrNull()?.score ?: 0.0) >= .92) {
                            // Preserve empty/ambiguous playlist handling instead of silently searching online.
                            return@withContext executeVoiceTool("play_playlist", org.json.JSONObject().put("query", query))
                        }
                    }
                    val library = _uiState.value.libraryVideos
                    val video = try { com.futo.platformplayer.compose.voice.resolveVoiceYoutubeSearch(query,
                        search = { term ->
                            if (!online()) throw com.futo.platformplayer.compose.voice.VoiceOfflineException()
                            engine.search(term, setOf("youtube"), SearchCorpus(emptyList(), emptyList(), emptyList())).videos
                        },
                        suggestions = { term -> if (online()) engine.suggestions(term, setOf("youtube")) else emptyList() },
                        id = VideoUiModel::id, title = { "${it.creator} ${it.title}" }, views = VideoUiModel::viewCount,
                        downloaded = { withContext(Dispatchers.IO) {
                            downloadStore.awaitInitialized()
                            val complete = downloadStore.snapshotsFor(voiceProfile).filterValues { it.status == DownloadStatus.Completed }.keys
                            library.filter { it.sourceId == "youtube" && (it.id in complete || it.isDownloaded) }
                                .mapNotNull { downloadStore.playbackDescriptorFor(voiceProfile, it) }
                        } }) } catch (cancelled: CancellationException) { throw cancelled }
                        catch (error: Exception) {
                            if (!online() || error is com.futo.platformplayer.compose.voice.VoiceOfflineException) return@withContext offline()
                            throw error
                        }
                    if (video == null) return@withContext result.put("ok", false).put("noResults", true)
                    verifyVoiceSession()
                    remoteVideos[video.id] = video
                    registerRemoteChannel(video)
                    openVideoInternal(video.id, publishNavigationWhenStarted = true)
                    if (!video.playbackFromDownload) downloadAudio(video.id, null)
                    result.put("ok", true).put("title", video.title).put("videoId", video.id)
                }
                else -> error("Unknown voice tool")
            }
            result
        }

    suspend fun resolveRecognizedSong(query: String): VideoUiModel = withContext(Dispatchers.Main.immediate) {
        val profile = activeProfileId
        val results = engine.search(query.take(600), setOf("youtube"), SearchCorpus(emptyList(), emptyList(), emptyList()))
        if (activeProfileId != profile) throw CancellationException("Profile changed during song lookup")
        val video = results.videos.firstOrNull { it.isAvailable } ?: error("No playable result for recognized song")
        remoteVideos[video.id] = video
        registerRemoteChannel(video)
        video
    }

    fun openRecognizedSong(videoId: String, playWhenReady: Boolean) {
        check(findVideo(videoId) != null) { "Recognized song is no longer available in this profile" }
        pendingVoicePlayback = null
        openVideoInternal(videoId, publishNavigationWhenStarted = true, playWhenReadyOverride = playWhenReady)
    }

    fun skipToNext() {
        if (!chromecastManager.state.value.isConnected) {
            engine.skipToNext()
            return
        }
        if (!engine.player.hasNextMediaItem()) return
        engine.player.pause()
        engine.player.seekToNextMediaItem()
        castCurrentEngineItem(positionMs = 0L)
    }

    fun skipToPrevious() {
        val cast = chromecastManager.state.value
        if (!cast.isConnected) {
            engine.skipToPrevious()
            return
        }
        if (cast.positionMs > 5_000L || !engine.player.hasPreviousMediaItem()) {
            chromecastManager.seekTo(0L)
            return
        }
        engine.player.pause()
        engine.player.seekToPreviousMediaItem()
        castCurrentEngineItem(positionMs = 0L)
    }

    fun seekPlaybackBy(deltaMs: Long) {
        val cast = chromecastManager.state.value
        val positionMs = if (cast.isConnected) cast.positionMs else engine.player.currentPosition
        val durationMs = if (cast.isConnected) cast.durationMs else engine.player.duration
        val target = com.futo.platformplayer.compose.engine.clampedSeekPosition(
            positionMs, deltaMs, durationMs.takeIf { it > 0L },
        )
        markManualSponsorSeek(target)
        if (cast.isConnected) {
            chromecastManager.seekTo(target)
        } else engine.seekBy(deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = com.futo.platformplayer.compose.engine.normalizedPlaybackSpeed(speed)
        _uiState.value.nowPlaying.video?.let { video ->
            preferences.setVideoPlaybackSpeed(video.id, safeSpeed)
            _uiState.update { it.copy(videoPlaybackSpeeds = preferences.videoPlaybackSpeeds()) }
        }
        if (chromecastManager.state.value.isConnected) chromecastManager.setPlaybackSpeed(safeSpeed)
        else engine.setPlaybackSpeed(safeSpeed)
    }

    /**
     * Mirrors legacy Grayjay's hold gesture: temporarily play at 2x, then restore both the
     * previous speed and whether playback had been paused when the finger is released.
     */
    fun startSpeedHold() {
        if (!preferences.holdToSpeedEnabled || speedHoldSnapshot != null) return
        if (_uiState.value.playback.currentVideoId == null) return
        val cast = chromecastManager.state.value
        speedHoldSnapshot = SpeedHoldSnapshot(
            speed = _uiState.value.playback.playbackSpeed.coerceIn(0.25f, 3f),
            wasPlaying = if (cast.isConnected) cast.isPlaying else engine.player.isPlaying,
            wasCasting = cast.isConnected,
        )
        if (cast.isConnected) {
            chromecastManager.setPlaybackSpeed(2f)
            if (!cast.isPlaying) chromecastManager.togglePlayback()
        } else {
            engine.setPlaybackSpeed(2f)
            if (!engine.player.isPlaying) engine.resumePlayback()
        }
    }

    fun endSpeedHold() {
        val snapshot = speedHoldSnapshot ?: return
        speedHoldSnapshot = null
        val cast = chromecastManager.state.value
        if (snapshot.wasCasting && cast.isConnected) {
            chromecastManager.setPlaybackSpeed(snapshot.speed)
            if (!snapshot.wasPlaying && cast.isPlaying) chromecastManager.togglePlayback()
        } else {
            engine.setPlaybackSpeed(snapshot.speed)
            if (snapshot.wasPlaying) engine.resumePlayback() else engine.pausePlayback()
        }
    }

    fun useChannelPlaybackSpeedForCurrentVideo() {
        val video = _uiState.value.nowPlaying.video ?: return
        preferences.setVideoPlaybackSpeed(video.id, null)
        _uiState.update { it.copy(videoPlaybackSpeeds = preferences.videoPlaybackSpeeds()) }
        applyPlaybackSpeed(video)
    }

    fun setChannelPlaybackSpeed(channelId: String, speed: Float?) {
        preferences.setChannelPlaybackSpeed(channelId, speed)
        _uiState.update { it.copy(channelPlaybackSpeeds = preferences.channelPlaybackSpeeds()) }
        val current = _uiState.value.nowPlaying.video
        if (current?.creatorKey() == channelId && current.id !in preferences.videoPlaybackSpeeds()) {
            applyPlaybackSpeed(current)
        }
    }

    fun setVideoQuality(height: Int?) {
        try {
            engine.setVideoQuality(height)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
            Log.e("GrayjayViewModel", "Could not change the video quality", error)
            Toast.makeText(getApplication(), text(R.string.video_quality_change_failed), Toast.LENGTH_LONG).show()
            return
        }
        val cast = chromecastManager.state.value
        if (cast.isConnected) {
            _uiState.value.nowPlaying.video?.let { video ->
                chromecastManager.cast(
                    video,
                    _uiState.value.playback.copy(
                        selectedVideoQuality = height,
                        positionMs = cast.positionMs,
                        isPlaying = cast.isPlaying,
                    ),
                )
            }
        }
    }

    fun startChromecastDiscovery() = chromecastManager.startDiscovery()

    fun connectChromecast(deviceId: String) {
        val video = _uiState.value.nowPlaying.video ?: return
        val playback = _uiState.value.playback
        viewModelScope.launch {
            val castVideo = try {
                if (video.playbackFromDownload) resolveWithAudioPreferences(video.onlinePlaybackInput()) else video
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "Could not prepare online cast source.", error)
                return@launch
            }
            resumeLocalAfterFailedCast = playback.isPlaying
            engine.pausePlayback()
            chromecastManager.connect(deviceId, castVideo, playback)
        }
    }

    fun disconnectChromecast() = chromecastManager.disconnect(stopRemotePlayback = true)

    private fun openLocallyOrCast(
        video: VideoUiModel,
        playWhenReady: Boolean,
        castPositionMs: Long = 0L,
    ) {
        val voiceRequest = pendingVoicePlayback?.takeIf { it.first == video.id }
        if (voiceRequest != null) pendingVoicePlayback = null
        val requestedPlayback = voiceRequest?.second ?: playWhenReady
        val casting = chromecastManager.state.value.isConnected
        engine.setMusicPlaybackMode(_uiState.value.usesMusicPresentation())
        engine.open(listOf(video), video.id, playWhenReady = requestedPlayback && !casting)
        if (!casting && castPositionMs > 0L) engine.player.seekTo(castPositionMs)
        if (casting) {
            chromecastManager.cast(
                video,
                _uiState.value.playback.copy(
                    currentVideoId = video.id,
                    isPlaying = requestedPlayback,
                    positionMs = castPositionMs,
                    errorMessage = null,
                ),
            )
        }
    }

    private fun castCurrentEngineItem(positionMs: Long) {
        val videoId = engine.player.currentMediaItem?.mediaId.orEmpty()
        val video = findVideo(videoId) ?: return
        chromecastManager.cast(
            video,
            _uiState.value.playback.copy(
                currentVideoId = video.id,
                isPlaying = true,
                positionMs = positionMs,
                errorMessage = null,
            ),
        )
    }

    private fun handoffChromecastToLocal(cast: ChromecastUiState) {
        if (engine.player.mediaItemCount == 0) return
        val localPosition = engine.playback.value.positionMs
        engine.seekBy(cast.positionMs - localPosition)
        if (cast.isPlaying && !engine.playback.value.isPlaying) engine.togglePlayback()
    }

    fun setCaptionsEnabled(enabled: Boolean) {
        engine.setCaptionsEnabled(enabled)
        if (preferences.stickyCaptionsEnabled) preferences.captionsEnabled = enabled
    }

    fun setSubtitleLanguage(language: String?) {
        val selectedTrack = _uiState.value.nowPlaying.video?.subtitleTracks
            ?.withIndex()
            ?.firstOrNull { it.value.uri == language }
        if (selectedTrack != null) {
            engine.setSubtitleTrack(selectedTrack.index)
        } else {
            engine.setSubtitleLanguage(language)
        }
        if (preferences.stickyCaptionsEnabled) {
            preferences.captionsEnabled = language != null
            preferences.subtitleLanguage = selectedTrack?.value?.language ?: language
        }
    }

    fun setAudioLanguage(language: String?) {
        playbackRetryJob?.cancel()
        val video = _uiState.value.nowPlaying.video ?: return
        if (video.playbackFromDownload || video.contentUrl.isBlank()) {
            engine.setAudioLanguage(language)
            return
        }
        audioLanguageJob?.cancel()
        val profileAtStart = activeProfileId
        val currentVideoId = video.id
        val generation = playbackGeneration
        audioLanguageJob = viewModelScope.launch {
            try {
                val resolved = resolveWithAudioPreferences(
                    video = video.onlinePlaybackInput(),
                    audioLanguageOverride = language,
                ).withPersistedLibraryState()
                currentCoroutineContext().ensureActive()
                if (
                    generation != playbackGeneration ||
                    profileAtStart != activeProfileId ||
                    _uiState.value.nowPlaying.video?.id != currentVideoId
                ) {
                    return@launch
                }
                remoteVideos[resolved.id] = resolved
                registerRemoteChannel(resolved)
                _uiState.update { state ->
                    if (state.nowPlaying.video?.id != currentVideoId) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(video = resolved),
                    )
                }
                if (chromecastManager.state.value.isConnected) {
                    val playback = _uiState.value.playback
                    chromecastManager.cast(
                        resolved,
                        playback.copy(
                            currentVideoId = resolved.id,
                            positionMs = playback.positionMs,
                            isPlaying = playback.isPlaying,
                            errorMessage = null,
                        ),
                    )
                } else {
                    engine.replaceCurrent(
                        video = resolved,
                        positionMs = engine.player.currentPosition.coerceAtLeast(0L),
                        playWhenReady = engine.player.playWhenReady,
                    )
                    engine.setAudioLanguage(language)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                if (generation != playbackGeneration || profileAtStart != activeProfileId ||
                    _uiState.value.nowPlaying.video?.id != currentVideoId) return@launch
                Log.e("GrayjayViewModel", "Could not change audio language.", error)
                Toast.makeText(
                    getApplication(),
                    friendlyError(error, R.string.audio_language_change_failed),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun retryPlayback() {
        val video = _uiState.value.nowPlaying.video ?: return
        if (video.playbackFromDownload || video.contentUrl.isBlank()) {
            engine.retryPlayback()
            return
        }
        if (playbackRetryJob?.isActive == true) return
        audioLanguageJob?.cancel()
        val profile = activeProfileId
        val generation = playbackGeneration
        fun isCurrentRequest() = profile == activeProfileId &&
            generation == playbackGeneration && _uiState.value.nowPlaying.video?.id == video.id
        playbackRetryJob = viewModelScope.launch {
            val audioOverride = _uiState.value.playback.selectedAudioLanguage
                ?.takeIf { !_uiState.value.playback.audioLanguageAutomatic && it.isNotBlank() }
            var resumeWhenReady = true
            val intentListener = object : androidx.media3.common.Player.Listener {
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    resumeWhenReady = playWhenReady
                }
            }
            engine.player.addListener(intentListener)
            _uiState.update { it.copy(nowPlaying = it.nowPlaying.copy(isLoadingPlayback = true)) }
            try {
                // Signed stream URLs can expire. Resolve from the canonical content URL instead
                // of preparing the same failing media source again; keep the existing queue.
                val resolved = resolveWithAudioPreferences(video.onlinePlaybackInput(), audioLanguageOverride = audioOverride)
                    .withPersistedLibraryState()
                currentCoroutineContext().ensureActive()
                if (!isCurrentRequest()) return@launch
                remoteVideos[resolved.id] = resolved
                _uiState.update { it.copy(nowPlaying = it.nowPlaying.copy(video = resolved)) }
                if (chromecastManager.state.value.isConnected) {
                    chromecastManager.cast(
                        resolved,
                        _uiState.value.playback.copy(
                            positionMs = _uiState.value.playback.positionMs,
                            isPlaying = _uiState.value.playback.isPlaying,
                            errorMessage = null,
                        ),
                    )
                } else {
                    engine.replaceCurrent(resolved, engine.player.currentPosition.coerceAtLeast(0L), playWhenReady = resumeWhenReady)
                    if (audioOverride != null) engine.setAudioLanguage(audioOverride)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                if (isCurrentRequest()) {
                    Log.e("GrayjayViewModel", "Could not refresh playback source.", error)
                    Toast.makeText(getApplication(), friendlyError(error), Toast.LENGTH_LONG).show()
                }
            } finally {
                engine.player.removeListener(intentListener)
                if (isCurrentRequest()) {
                    _uiState.update { it.copy(nowPlaying = it.nowPlaying.copy(isLoadingPlayback = false)) }
                }
            }
        }
    }

    fun toggleFollowing() {
        val video = _uiState.value.nowPlaying.video ?: return
        val creatorKey = video.creatorKey()
        if (creatorKey.isBlank()) return
        setCreatorFollowed(creatorKey, !_uiState.value.nowPlaying.isFollowing)
    }

    fun setCreatorFollowed(creatorId: String, followed: Boolean) {
        if (creatorId.isBlank()) return
        tryLibraryMutation { preferences.setCreatorFollowed(creatorId, followed) } ?: return
        followedCreatorIds = if (followed) followedCreatorIds + creatorId else followedCreatorIds - creatorId
        _uiState.update { state ->
            val currentCreatorId = state.nowPlaying.video?.creatorKey()
            state.copy(
                followedCreatorIds = followedCreatorIds,
                nowPlaying = if (currentCreatorId == creatorId) {
                    state.nowPlaying.copy(isFollowing = followed)
                } else {
                    state.nowPlaying
                },
            )
        }
        invalidateSubscriptionFeedCaches()
        invalidateFollowingFeed()
        if (_uiState.value.home.selectedFeed.isSubscriptionBased()) refreshHome()
    }

    private fun clearNavigationContentCaches() {
        channelNavigationCache.clear()
        channelJob?.cancel()
        channelPagingJob?.cancel()
        channelSearchJob?.cancel()
        channelSearchPagingJob?.cancel()
        _uiState.update { it.copy(channelDetail = ChannelDetailUiState()) }
        clearRemotePlaylistNavigationCache()
    }

    fun loadChannel(channel: ChannelUiModel) {
        if (channel.id.isBlank()) return
        val currentDetail = _uiState.value.channelDetail
        if (
            currentDetail.channelId == channel.id &&
            (currentDetail.isLoading || currentDetail.isLoaded)
        ) return
        if (currentDetail.isLoaded) {
            currentDetail.channelId?.let { channelNavigationCache.put(it, currentDetail) }
        }
        val initialChannel = registerRemoteChannel(channel)
        channelJob?.cancel()
        channelPagingJob?.cancel()
        channelSearchJob?.cancel()
        channelSearchPagingJob?.cancel()
        val restored = channelNavigationCache.get(channel.id)
        if (restored != null) {
            _uiState.update { state -> state.copy(
                channels = visibleKnownChannels(),
                channelDetail = restored.copy(
                    isLoading = false, isLoadingMore = false,
                    isSearching = false, isSearchLoadingMore = false,
                    videos = restored.videos.map { it.withPersistedLibraryState() },
                    shorts = restored.shorts.map { it.withPersistedLibraryState() },
                    liveStreams = restored.liveStreams.map { it.withPersistedLibraryState() },
                    searchVideos = restored.searchVideos.map { it.withPersistedLibraryState() },
                ),
            ) }
            if (restored.selectedTab !in restored.loadedTabs) selectChannelTab(restored.selectedTab)
            if (restored.isSearching && restored.searchQuery.isNotBlank()) {
                setChannelSearchQuery(restored.searchQuery)
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                channels = visibleKnownChannels(),
                channelDetail = ChannelDetailUiState(
                    channelId = initialChannel.id,
                    channel = initialChannel,
                    isLoading = true,
                ),
            )
        }
        channelJob = viewModelScope.launch {
            try {
                val details = engine.loadChannel(initialChannel)
                currentCoroutineContext().ensureActive()
                val detailedChannel = registerRemoteChannel(details.channel)
                cacheChannelArtwork(detailedChannel)
                val channelVideos = details.videos
                    .map { it.withPersistedLibraryState() }
                    .distinctBy(VideoUiModel::id)
                    .withKnownChannelPresentation(listOf(detailedChannel))
                channelVideos.forEach { remoteVideos[it.id] = it }
                channelVideos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (state.channelDetail.channelId != initialChannel.id) state else state.copy(
                        channels = visibleKnownChannels(),
                        channelDetail = ChannelDetailUiState(
                            channelId = detailedChannel.id,
                            channel = detailedChannel,
                            videos = channelVideos,
                            isLoading = false,
                            isLoaded = true,
                            loadedTabs = setOf(ChannelContentTab.Videos),
                            continuationIds = details.continuationId?.let {
                                mapOf(ChannelContentTab.Videos to it)
                            }.orEmpty(),
                            tabsWithMore = setOf(ChannelContentTab.Videos)
                                .takeIf { details.hasMore }
                                .orEmpty(),
                            continuationId = details.continuationId,
                            hasMore = details.hasMore,
                            supportsShorts = details.supportsShorts,
                            supportsPlaylists = details.supportsPlaylists,
                            supportsReleases = details.supportsReleases,
                            liveContentType = details.liveContentType,
                            supportsPopularSort = details.supportsPopularSort,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update { state ->
                    if (state.channelDetail.channelId != initialChannel.id) state else state.copy(
                        channelDetail = state.channelDetail.copy(
                            isLoading = false,
                            errorMessage = friendlyError(error, R.string.creator_load_failed),
                        ),
                    )
                }
            }
        }
    }

    fun selectChannelTab(tab: ChannelContentTab) {
        val current = _uiState.value.channelDetail
        val channel = current.channel ?: return
        if (tab == current.selectedTab && (current.isLoading || tab in current.loadedTabs)) return
        if (tab == ChannelContentTab.Shorts && !current.supportsShorts) return
        if (tab == ChannelContentTab.Playlists && !current.supportsPlaylists) return
        if (tab == ChannelContentTab.Releases && !current.supportsReleases) return
        if (tab == ChannelContentTab.Live && current.liveContentType == null) return
        channelJob?.cancel()
        channelPagingJob?.cancel()
        channelSearchJob?.cancel()
        channelSearchPagingJob?.cancel()
        _uiState.update {
            it.copy(
                channelDetail = it.channelDetail.copy(
                    selectedTab = tab,
                    isLoading = tab !in it.channelDetail.loadedTabs,
                    isLoadingMore = false,
                    errorMessage = null,
                    continuationId = it.channelDetail.continuationIds[tab],
                    hasMore = tab in it.channelDetail.tabsWithMore,
                    searchQuery = "",
                    searchVideos = emptyList(),
                    isSearching = false,
                    searchIsRemote = false,
                    isSearchLoadingMore = false,
                    searchContinuationId = null,
                    searchHasMore = false,
                    searchErrorMessage = null,
                ),
            )
        }
        if (tab in current.loadedTabs) return
        channelJob?.cancel()
        channelPagingJob?.cancel()
        channelSearchJob?.cancel()
        channelSearchPagingJob?.cancel()
        channelJob = viewModelScope.launch {
            try {
                val page = engine.loadChannelPage(
                    channel = channel,
                    tab = tab,
                    contentType = current.liveContentType.takeIf {
                        tab == ChannelContentTab.Live
                    },
                )
                currentCoroutineContext().ensureActive()
                val videos = page.videos.map { it.withPersistedLibraryState() }
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (
                        state.channelDetail.channelId != channel.id ||
                        state.channelDetail.selectedTab != tab
                    ) state else state.copy(
                        channels = visibleKnownChannels(),
                        channelDetail = state.channelDetail.copy(
                            shorts = if (tab == ChannelContentTab.Shorts) videos else state.channelDetail.shorts,
                            liveStreams = if (tab == ChannelContentTab.Live) {
                                videos
                            } else {
                                state.channelDetail.liveStreams
                            },
                            playlists = if (tab == ChannelContentTab.Playlists) page.playlists else state.channelDetail.playlists,
                            releases = if (tab == ChannelContentTab.Releases) page.playlists else state.channelDetail.releases,
                            loadedTabs = state.channelDetail.loadedTabs + tab,
                            continuationIds = state.channelDetail.continuationIds
                                .toMutableMap()
                                .apply {
                                    if (page.continuationId == null) remove(tab)
                                    else put(tab, page.continuationId)
                                },
                            tabsWithMore = if (page.hasMore) {
                                state.channelDetail.tabsWithMore + tab
                            } else {
                                state.channelDetail.tabsWithMore - tab
                            },
                            isLoading = false,
                            continuationId = page.continuationId,
                            hasMore = page.hasMore,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update { state ->
                    if (state.channelDetail.channelId != channel.id || state.channelDetail.selectedTab != tab) state else state.copy(
                        channelDetail = state.channelDetail.copy(
                            isLoading = false,
                            errorMessage = friendlyError(error, R.string.creator_load_failed),
                        ),
                    )
                }
            }
        }
    }

    fun setChannelSearchQuery(value: String) {
        val query = value.take(160)
        val current = _uiState.value.channelDetail
        val channel = current.channel ?: return
        val tab = current.selectedTab
        channelSearchJob?.cancel()
        channelSearchPagingJob?.cancel()
        _uiState.update { state ->
            if (state.channelDetail.channelId != channel.id) state else state.copy(
                channelDetail = state.channelDetail.copy(
                    searchQuery = query,
                    searchVideos = emptyList(),
                    isSearching = query.isNotBlank() && !tab.isPlaylistTab,
                    searchIsRemote = false,
                    isSearchLoadingMore = false,
                    searchContinuationId = null,
                    searchHasMore = false,
                    searchErrorMessage = null,
                ),
            )
        }
        if (query.isBlank() || tab.isPlaylistTab) return
        channelSearchJob = viewModelScope.launch {
            delay(250L)
            try {
                val page = engine.searchChannel(
                    channel = channel,
                    tab = tab,
                    query = query.trim(),
                    contentType = current.liveContentType.takeIf {
                        tab == ChannelContentTab.Live
                    },
                )
                currentCoroutineContext().ensureActive()
                val videos = page?.videos.orEmpty().map { it.withPersistedLibraryState() }
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (
                        state.channelDetail.channelId != channel.id ||
                        state.channelDetail.selectedTab != tab ||
                        state.channelDetail.searchQuery != query
                    ) state else state.copy(
                        channels = visibleKnownChannels(),
                        channelDetail = state.channelDetail.copy(
                            searchVideos = videos,
                            isSearching = false,
                            searchIsRemote = page != null,
                            searchContinuationId = page?.continuationId,
                            searchHasMore = page?.hasMore == true,
                            searchErrorMessage = null,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.w("GrayjayViewModel", "Remote channel search failed; using local results.", error)
                _uiState.update { state ->
                    if (
                        state.channelDetail.channelId != channel.id ||
                        state.channelDetail.searchQuery != query
                    ) state else state.copy(
                        channelDetail = state.channelDetail.copy(
                            isSearching = false,
                            searchIsRemote = false,
                            searchErrorMessage = friendlyError(error),
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreChannelSearch() {
        val current = _uiState.value.channelDetail
        val channelId = current.channelId ?: return
        val query = current.searchQuery
        val continuationId = current.searchContinuationId ?: return
        if (
            query.isBlank() || !current.searchIsRemote || !current.searchHasMore ||
            current.isSearching || current.isSearchLoadingMore
        ) return
        channelSearchPagingJob?.cancel()
        _uiState.update {
            it.copy(channelDetail = it.channelDetail.copy(isSearchLoadingMore = true))
        }
        channelSearchPagingJob = viewModelScope.launch {
            try {
                val page = engine.loadMoreChannel(continuationId)
                currentCoroutineContext().ensureActive()
                val videos = page.videos.map { it.withPersistedLibraryState() }
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (
                        state.channelDetail.channelId != channelId ||
                        state.channelDetail.searchQuery != query ||
                        state.channelDetail.searchContinuationId != continuationId
                    ) state else state.copy(
                        channels = visibleKnownChannels(),
                        channelDetail = state.channelDetail.copy(
                            searchVideos = (state.channelDetail.searchVideos + videos)
                                .distinctBy(VideoUiModel::id),
                            isSearchLoadingMore = false,
                            searchContinuationId = page.continuationId,
                            searchHasMore = page.hasMore,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update { state ->
                    if (state.channelDetail.channelId != channelId) state else state.copy(
                        channelDetail = state.channelDetail.copy(
                            isSearchLoadingMore = false,
                            searchErrorMessage = friendlyError(error),
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreChannel() {
        val current = _uiState.value.channelDetail
        val tab = current.selectedTab
        val continuationId = current.continuationIds[tab]
        if (!current.hasMore || current.isLoading || current.isLoadingMore || continuationId == null) return
        val channelId = current.channelId ?: return
        channelPagingJob?.cancel()
        _uiState.update { it.copy(channelDetail = it.channelDetail.copy(isLoadingMore = true, errorMessage = null)) }
        channelPagingJob = viewModelScope.launch {
            try {
                val page = engine.loadMoreChannel(continuationId)
                currentCoroutineContext().ensureActive()
                val videos = page.videos.map { it.withPersistedLibraryState() }
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (
                        state.channelDetail.channelId != channelId ||
                        state.channelDetail.selectedTab != tab ||
                        state.channelDetail.continuationId != continuationId
                    ) state else state.copy(
                        channels = visibleKnownChannels(),
                        channelDetail = state.channelDetail.copy(
                            videos = if (tab == ChannelContentTab.Videos) {
                                (state.channelDetail.videos + videos).distinctBy(VideoUiModel::id)
                            } else state.channelDetail.videos,
                            shorts = if (tab == ChannelContentTab.Shorts) {
                                (state.channelDetail.shorts + videos).distinctBy(VideoUiModel::id)
                            } else state.channelDetail.shorts,
                            liveStreams = if (tab == ChannelContentTab.Live) {
                                (state.channelDetail.liveStreams + videos)
                                    .distinctBy(VideoUiModel::id)
                            } else state.channelDetail.liveStreams,
                            playlists = if (tab == ChannelContentTab.Playlists) {
                                (state.channelDetail.playlists + page.playlists).distinctBy(PlaylistUiModel::id)
                            } else state.channelDetail.playlists,
                            releases = if (tab == ChannelContentTab.Releases) {
                                (state.channelDetail.releases + page.playlists).distinctBy(PlaylistUiModel::id)
                            } else state.channelDetail.releases,
                            isLoadingMore = false,
                            continuationIds = state.channelDetail.continuationIds
                                .toMutableMap()
                                .apply {
                                    if (page.continuationId == null) remove(tab)
                                    else put(tab, page.continuationId)
                                },
                            tabsWithMore = if (page.hasMore) {
                                state.channelDetail.tabsWithMore + tab
                            } else state.channelDetail.tabsWithMore - tab,
                            continuationId = page.continuationId,
                            hasMore = page.hasMore,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update { state ->
                    if (state.channelDetail.channelId != channelId) state else state.copy(
                        channelDetail = state.channelDetail.copy(
                            isLoadingMore = false,
                            errorMessage = friendlyError(error, R.string.creator_load_failed),
                        ),
                    )
                }
            }
        }
    }

    private fun clearRemotePlaylistNavigationCache() {
        remotePlaylistGeneration++
        remotePlaylistJob?.cancel()
        remotePlaylistPagingJob?.cancel()
        remotePlaylistLoadingMediaType = null
        remotePlaylistPagingGuard = RemotePlaylistPagingGuard()
        remotePlaylistNavigationCache.clear()
        _uiState.update { it.copy(remotePlaylistDetail = RemotePlaylistDetailUiState()) }
    }

    private fun rememberRemotePlaylistNavigation() {
        val detail = _uiState.value.remotePlaylistDetail
        val id = detail.playlist?.id ?: return
        if (detail.isLoading || detail.errorMessage != null) return
        remotePlaylistNavigationCache.put(id, detail.copy(isLoadingMore = false, isLoadingAll = false))
    }

    private fun currentRemotePlaylist(playlistId: String, generation: Long): RemotePlaylistDetailUiState {
        val detail = _uiState.value.remotePlaylistDetail
        if (!remotePlaylistRequestMatches(detail, playlistId, generation, remotePlaylistGeneration)) {
            throw CancellationException("Remote playlist navigation changed")
        }
        return detail
    }

    private fun remotePlaylistFailureMessage(error: Throwable): String =
        if (error is RemotePlaylistPaginationException) text(R.string.playlist_load_failed)
        else friendlyError(error, R.string.playlist_load_failed)

    fun loadRemotePlaylist(playlist: PlaylistUiModel) {
        if (playlist.sourceId.isBlank()) return
        val current = _uiState.value.remotePlaylistDetail
        if (current.playlist?.id == playlist.id &&
            (current.isLoading || (current.videos.isNotEmpty() && current.errorMessage == null))) return
        if (current.playlist?.id != playlist.id) rememberRemotePlaylistNavigation()
        val generation = ++remotePlaylistGeneration
        remotePlaylistJob?.cancel()
        remotePlaylistPagingJob?.cancel()
        remotePlaylistLoadingMediaType = null
        remotePlaylistPagingGuard = RemotePlaylistPagingGuard()
        val cached = remotePlaylistNavigationCache.get(playlist.id)
            ?.takeIf { current.playlist?.id != playlist.id || current.errorMessage == null }
        if (cached != null) {
            val videos = cached.videos.map { it.withPersistedLibraryState() }
            videos.forEach { remoteVideos[it.id] = it }
            _uiState.update { state -> state.copy(remotePlaylistDetail = cached.copy(
                videos = videos, isLoading = false, isLoadingMore = false, isLoadingAll = false,
                activeDownloadMediaTypes = cached.activeDownloadMediaTypes.filterTo(mutableSetOf()) { type ->
                    videos.any { state.downloads[it.id]?.isActive(type) == true }
                },
            )) }
            return
        }
        _uiState.update {
            it.copy(
                remotePlaylistDetail = RemotePlaylistDetailUiState(
                    playlist = playlist,
                    isLoading = true,
                ),
            )
        }
        remotePlaylistJob = viewModelScope.launch {
            try {
                val details = engine.loadPlaylist(playlist)
                currentCoroutineContext().ensureActive()
                currentRemotePlaylist(playlist.id, generation)
                val videos = details.videos.map { it.withPersistedLibraryState() }.distinctBy(VideoUiModel::id)
                remotePlaylistPagingGuard.recordPage(0, videos.size, details.hasMore, details.continuationId)
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (!remotePlaylistRequestMatches(state.remotePlaylistDetail, playlist.id, generation, remotePlaylistGeneration)) state else state.copy(
                        channels = visibleKnownChannels(),
                        remotePlaylistDetail = RemotePlaylistDetailUiState(
                            playlist = details.playlist.copy(videoIds = videos.map(VideoUiModel::id)),
                            videos = videos,
                            continuationId = details.continuationId,
                            hasMore = details.hasMore,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "Loading remote playlist ${playlist.id} failed.", error)
                _uiState.update { state ->
                    if (!remotePlaylistRequestMatches(state.remotePlaylistDetail, playlist.id, generation, remotePlaylistGeneration)) state else state.copy(
                        remotePlaylistDetail = state.remotePlaylistDetail.copy(
                            isLoading = false,
                            errorMessage = remotePlaylistFailureMessage(error),
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreRemotePlaylist() {
        val current = _uiState.value.remotePlaylistDetail
        val playlistId = current.playlist?.id ?: return
        val continuationId = current.continuationId ?: return
        if (!current.hasMore || current.isLoading || current.isLoadingMore || current.isLoadingAll) return
        val generation = remotePlaylistGeneration
        remotePlaylistPagingJob?.cancel()
        _uiState.update {
            it.copy(remotePlaylistDetail = it.remotePlaylistDetail.copy(isLoadingMore = true))
        }
        remotePlaylistPagingJob = viewModelScope.launch {
            try {
                appendRemotePlaylistPage(playlistId, continuationId, generation)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "Loading another page for remote playlist $playlistId failed.", error)
                _uiState.update { state ->
                    if (!remotePlaylistRequestMatches(state.remotePlaylistDetail, playlistId, generation, remotePlaylistGeneration)) state else state.copy(
                        remotePlaylistDetail = state.remotePlaylistDetail.copy(
                            isLoadingMore = false,
                            hasMore = state.remotePlaylistDetail.hasMore && error !is RemotePlaylistPaginationException,
                            errorMessage = remotePlaylistFailureMessage(error),
                        ),
                    )
                }
            }
        }
    }

    private suspend fun appendRemotePlaylistPage(
        playlistId: String,
        continuationId: String,
        generation: Long,
    ): RemotePlaylistDetailUiState {
        currentRemotePlaylist(playlistId, generation)
        val page = engine.loadMoreChannel(continuationId)
        currentCoroutineContext().ensureActive()
        val current = currentRemotePlaylist(playlistId, generation)
        if (current.continuationId != continuationId) throw CancellationException("Remote playlist page was superseded")
        val videos = page.videos.map { it.withPersistedLibraryState() }
        val combined = (current.videos + videos).distinctBy(VideoUiModel::id)
        remotePlaylistPagingGuard.recordPage(current.videos.size, combined.size, page.hasMore, page.continuationId)
        videos.forEach { remoteVideos[it.id] = it }
        videos.forEach(::registerRemoteChannel)
        var updated = current
        _uiState.update { state ->
            if (!remotePlaylistRequestMatches(state.remotePlaylistDetail, playlistId, generation, remotePlaylistGeneration)) state else {
                updated = state.remotePlaylistDetail.copy(
                    playlist = requireNotNull(state.remotePlaylistDetail.playlist).copy(
                        videoIds = combined.map(VideoUiModel::id),
                    ),
                    videos = combined,
                    isLoadingMore = false,
                    continuationId = page.continuationId,
                    hasMore = page.hasMore,
                    errorMessage = null,
                )
                state.copy(
                    channels = visibleKnownChannels(),
                    remotePlaylistDetail = updated,
                )
            }
        }
        return updated
    }

    private suspend fun fullyLoadRemotePlaylist(playlistId: String, generation: Long): List<VideoUiModel> {
        var current = currentRemotePlaylist(playlistId, generation)
        while (current.hasMore) {
            currentCoroutineContext().ensureActive()
            val continuationId = current.continuationId
                ?: throw RemotePlaylistPaginationException("Playlist pagination returned no continuation.")
            current = appendRemotePlaylistPage(playlistId, continuationId, generation)
        }
        currentCoroutineContext().ensureActive()
        currentRemotePlaylist(playlistId, generation)
        return current.videos
    }

    private fun launchRemotePlaylistFullLoad(
        downloadMediaType: DownloadMediaType? = null,
        onLoaded: suspend (PlaylistUiModel, List<VideoUiModel>) -> Unit,
    ) {
        val current = _uiState.value.remotePlaylistDetail
        val playlist = current.playlist ?: return
        if (current.isLoading || current.isLoadingAll) return
        if (remotePlaylistPagingGuard.hasFailed) {
            loadRemotePlaylist(playlist)
            return
        }
        val generation = ++remotePlaylistGeneration
        remotePlaylistJob?.cancel()
        remotePlaylistPagingJob?.cancel()
        remotePlaylistLoadingMediaType = downloadMediaType
        _uiState.update { state -> state.copy(remotePlaylistDetail = current.copy(
            isLoadingAll = true, isLoadingMore = false, errorMessage = null,
            activeDownloadMediaTypes = current.activeDownloadMediaTypes + setOfNotNull(downloadMediaType),
        )) }
        remotePlaylistJob = viewModelScope.launch {
            var succeeded = false
            try {
                val videos = fullyLoadRemotePlaylist(playlist.id, generation)
                val loadedPlaylist = requireNotNull(currentRemotePlaylist(playlist.id, generation).playlist)
                onLoaded(loadedPlaylist, videos)
                succeeded = true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "Completing remote playlist ${playlist.id} failed.", error)
                _uiState.update { state ->
                    if (!remotePlaylistRequestMatches(state.remotePlaylistDetail, playlist.id, generation, remotePlaylistGeneration)) state
                    else state.copy(remotePlaylistDetail = state.remotePlaylistDetail.copy(
                        hasMore = state.remotePlaylistDetail.hasMore && error !is RemotePlaylistPaginationException,
                        errorMessage = remotePlaylistFailureMessage(error),
                    ))
                }
            } finally {
                if (remotePlaylistGeneration == generation) remotePlaylistLoadingMediaType = null
                _uiState.update { state ->
                    if (!remotePlaylistRequestMatches(state.remotePlaylistDetail, playlist.id, generation, remotePlaylistGeneration)) state
                    else state.copy(remotePlaylistDetail = state.remotePlaylistDetail.copy(
                        isLoadingAll = false,
                        activeDownloadMediaTypes = if (succeeded || downloadMediaType == null) {
                            state.remotePlaylistDetail.activeDownloadMediaTypes
                        } else state.remotePlaylistDetail.activeDownloadMediaTypes - downloadMediaType,
                    ))
                }
            }
        }
    }

    fun createLocalPlaylistFromRemote(title: String) = launchRemotePlaylistFullLoad { playlist, videos ->
        if (videos.isNotEmpty()) {
            val repository = libraryRepository
            val created = withContext(Dispatchers.IO) {
                val resolvedTitle = uniqueRemotePlaylistTitle(
                    requestedTitle = title.trim().ifBlank { playlist.title },
                    channelName = videos.firstOrNull()?.creator.orEmpty(),
                    existingTitles = repository.loadPlaylists().map(PlaylistUiModel::title),
                    fallbackTitle = text(R.string.imported_playlist),
                )
                repository.createPlaylist(resolvedTitle, videos)
            }
            if (created != null) reloadLibrary()
        }
    }

    fun downloadRemotePlaylist(mediaType: DownloadMediaType) {
        if (mediaType in _uiState.value.remotePlaylistDetail.activeDownloadMediaTypes) {
            Toast.makeText(getApplication(), R.string.playlist_already_downloading, Toast.LENGTH_SHORT).show()
            return
        }
        launchRemotePlaylistFullLoad(mediaType) { _, videos ->
            downloadVideos(videos.filter(VideoUiModel::supportsOfflineDownload).map(VideoUiModel::id), mediaType)
        }
    }

    fun cancelRemotePlaylistDownload(mediaType: DownloadMediaType) {
        val detail = _uiState.value.remotePlaylistDetail
        if (mediaType !in detail.activeDownloadMediaTypes) return
        val cancelsPreparation = detail.isLoadingAll && remotePlaylistLoadingMediaType == mediaType
        if (cancelsPreparation) {
            remotePlaylistGeneration++
            remotePlaylistJob?.cancel()
            remotePlaylistLoadingMediaType = null
        }
        _uiState.update {
            it.copy(
                remotePlaylistDetail = it.remotePlaylistDetail.copy(
                    isLoadingAll = if (cancelsPreparation) false else it.remotePlaylistDetail.isLoadingAll,
                    activeDownloadMediaTypes =
                        it.remotePlaylistDetail.activeDownloadMediaTypes - mediaType,
                ),
            )
        }
        val locallyOwned = offlinePlaylistStore.all(activeProfileId)
            .filter { it.mediaType == mediaType }
            .flatMapTo(mutableSetOf()) { it.managedVideoIds - it.excludedVideoIds }
        detail.videos
            .asSequence()
            .filter(VideoUiModel::supportsOfflineDownload)
            .filterNot { video ->
                _uiState.value.downloads[video.id]?.isComplete(mediaType) == true
            }
            .filterNot { it.id in locallyOwned }
            .forEach { performDownloadRemoval(it.id, mediaType) }
        syncDownloadState()
    }

    fun playRemotePlaylist() = launchRemotePlaylistFullLoad { playlist, videos ->
        if (videos.isNotEmpty()) {
            val ids = playlistPlaybackOrder(videos.map(VideoUiModel::id), shuffle = playlist.id in _uiState.value.shuffledPlaylistIds)
            activePlaylistId = null
            _uiState.update { it.copy(playbackPlaylist = playlist) }
            startQueue(ids)
            rememberPlayedPlaylist(playlist)
            publishExternalNavigation(ExternalNavigationKind.Video, ids.first())
        }
    }

    fun playRemotePlaylistFrom(videoId: String) = launchRemotePlaylistFullLoad { playlist, videos ->
        if (videos.any { it.id == videoId }) {
            val queueIds = playlistPlaybackOrder(videos.map(VideoUiModel::id), videoId, playlist.id in _uiState.value.shuffledPlaylistIds)
            activePlaylistId = null
            _uiState.update { it.copy(playbackPlaylist = playlist) }
            startQueue(queueIds)
            rememberPlayedPlaylist(playlist)
            publishExternalNavigation(ExternalNavigationKind.Video, queueIds.first())
        }
    }

    fun seekPlayback(fraction: Float) {
        if (!fraction.isFinite()) return
        val cast = chromecastManager.state.value
        val durationMs = if (cast.isConnected) cast.durationMs else engine.player.duration
        if (durationMs > 0L) markManualSponsorSeek((durationMs * fraction.coerceIn(0f, 1f)).toLong())
        if (cast.isConnected && cast.durationMs > 0L) {
            chromecastManager.seekTo((cast.durationMs * fraction.coerceIn(0f, 1f)).toLong())
        } else {
            engine.seekToFraction(fraction)
        }
        _uiState.value.playback.currentVideoId?.let { setWatchProgress(it, fraction) }
    }

    fun setSeekPreviewActive(videoId: String, active: Boolean) {
        val state = _uiState.value
        val cast = chromecastManager.state.value
        val currentId = if (cast.isConnected) state.playback.currentVideoId else engine.player.currentMediaItem?.mediaId
        val identity = com.futo.platformplayer.compose.playback.SeekPreviewIdentity(
            currentId.orEmpty(), activeProfileId, videoOpenRequestGeneration, playbackGeneration, cast.isConnected)
        if (active) {
            if (currentId != videoId || pendingPlaybackVideoId?.let { it != videoId } == true) return
            if (seekPreviewPause.begin(identity, if (cast.isConnected) cast.isPlaying else engine.player.playWhenReady)) {
                if (cast.isConnected) chromecastManager.togglePlayback() else engine.pausePlayback()
            }
        } else if (seekPreviewPause.finish(videoId, identity) && state.playback.errorMessage == null) {
            if (cast.isConnected) { if (!cast.isPlaying) chromecastManager.togglePlayback() }
            else if (engine.player.mediaItemCount > 0 && !engine.player.playWhenReady) engine.resumePlayback()
        }
    }

    fun resumePlaybackFromHistory() {
        val fraction = _uiState.value.nowPlaying.resumePositionFraction ?: return
        seekPlayback(fraction)
        dismissResumePrompt()
    }

    fun dismissResumePrompt() {
        resumePromptJob?.cancel()
        resumePromptJob = null
        _uiState.update {
            it.copy(nowPlaying = it.nowPlaying.copy(resumePositionFraction = null))
        }
    }

    private fun scheduleResumePromptDismiss(videoId: String, fraction: Float?) {
        resumePromptJob?.cancel()
        resumePromptJob = null
        if (fraction == null) return
        resumePromptJob = viewModelScope.launch {
            delay(10_000)
            _uiState.update { state ->
                if (
                    state.nowPlaying.video?.id != videoId ||
                    state.nowPlaying.resumePositionFraction != fraction
                ) state else state.copy(
                    nowPlaying = state.nowPlaying.copy(resumePositionFraction = null),
                )
            }
            resumePromptJob = null
        }
    }

    fun closePlayback() {
        clearShortsPrefetch()
        endSpeedHold()
        suppressChromecastHandoff = chromecastManager.state.value.isConnected
        chromecastManager.disconnect(stopRemotePlayback = true)
        resumePromptJob?.cancel()
        resumePromptJob = null
        invalidatePlaybackQueue()
        pendingPlaybackVideoId = null
        activePlaylistId = null
        persistCurrentPlaybackProgress()
        engine.closePlayback()
        detailsJob?.cancel()
        storyboardJob?.cancel()
        sponsorBlockJob?.cancel()
        sponsorBlockPlaybackMonitorJob?.cancel()
        sponsorBlockNoticeJob?.cancel()
        sponsorBlockVideoId = null
        manuallyAllowedSponsorSegments.clear()
        lastAutomaticallySkippedSponsorSegment = null
        _uiState.update { it.copy(nowPlaying = NowPlayingUiState()) }
    }

    fun setSearchQuery(query: String) {
        val request = searchRequests.next()
        val profile = activeProfileId
        searchJob?.cancel()
        searchPagingJob?.cancel()
        suggestionJob?.cancel()
        val normalizedQuery = query.take(160)
        if (normalizedQuery.isBlank()) {
            _uiState.update { it.copy(search = SearchUiState(query = normalizedQuery)) }
            return
        }

        _uiState.update {
            it.copy(
                search = SearchUiState(
                    query = normalizedQuery,
                    isLoadingSuggestions = true,
                ),
            )
        }
        suggestionJob = viewModelScope.launch {
            delay(120)
            try {
                val localSuggestions = if (preferences.searchHistoryEnabled) {
                    preferences.searchHistory().filter {
                        it.contains(normalizedQuery, ignoreCase = true)
                    }
                } else {
                    emptyList()
                }
                val suggestions = (localSuggestions + engine.suggestions(normalizedQuery, enabledSourceIds))
                    .distinctBy(String::lowercase)
                    .take(12)
                currentCoroutineContext().ensureActive()
                if (!searchRequests.isCurrent(request) || profile != activeProfileId) return@launch
                _uiState.update { state ->
                    if (state.search.query != normalizedQuery || state.search.hasSearched) state
                    else state.copy(
                        search = state.search.copy(
                            suggestions = suggestions,
                            isLoadingSuggestions = false,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("suggestions", error)
                currentCoroutineContext().ensureActive()
                if (!searchRequests.isCurrent(request) || profile != activeProfileId) return@launch
                _uiState.update { state ->
                    if (state.search.query != normalizedQuery) state else state.copy(
                        search = state.search.copy(isLoadingSuggestions = false),
                    )
                }
            }
        }
    }

    fun submitSearch(
        query: String,
        type: SearchContentType = SearchContentType.Videos,
        selectedSourceIds: Set<String> = enabledSourceIds,
    ) {
        val normalizedQuery = query.trim().take(160)
        if (normalizedQuery.isBlank()) { setSearchQuery(""); return }
        val request = searchRequests.next()
        val profile = activeProfileId
        suggestionJob?.cancel()
        searchJob?.cancel()
        searchPagingJob?.cancel()
        if (!_uiState.value.privateSessionEnabled) preferences.addSearchHistory(normalizedQuery)
        val searchSourceIds = selectedSourceIds.intersect(enabledSourceIds)
        if (searchSourceIds.isEmpty()) {
            _uiState.update {
                it.copy(
                    search = SearchUiState(
                        query = normalizedQuery,
                        hasSearched = true,
                        errorMessage = "Select at least one active source.",
                    ),
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                search = SearchUiState(
                    query = normalizedQuery,
                    suggestions = emptyList(),
                    isLoadingSuggestions = false,
                    isLoading = true,
                    hasSearched = false,
                    videos = emptyList(),
                    channels = emptyList(),
                    playlists = emptyList(),
                    errorMessage = null,
                ),
            )
        }
        searchJob = viewModelScope.launch {
            try {
                val result = engine.search(
                    query = normalizedQuery,
                    enabledSourceIds = searchSourceIds,
                    corpus = SearchCorpus(
                        videos = allVideos,
                        channels = content.channels,
                        playlists = content.playlists,
                    ),
                    type = type,
                    sourceFilters = selectedSourceFilters("search", searchSourceIds),
                )
                currentCoroutineContext().ensureActive()
                if (!searchRequests.isCurrent(request) || profile != activeProfileId) return@launch
                val resultVideos = result.videos.distinctBy(VideoUiModel::id).map { it.withPersistedLibraryState() }
                resultVideos.forEach { remoteVideos[it.id] = it }
                resultVideos.forEach(::registerRemoteChannel)
                val resultChannels = result.channels.distinctBy(ChannelUiModel::id)
                _uiState.update { state ->
                    if (state.search.query != normalizedQuery) state else state.copy(
                        channels = visibleKnownChannels(),
                        search = SearchUiState(
                            query = normalizedQuery,
                            isLoading = false,
                            hasSearched = true,
                            videos = resultVideos,
                            channels = resultChannels,
                            playlists = result.playlists.distinctBy(PlaylistUiModel::id),
                            continuationId = result.continuationId,
                            hasMore = result.hasMore,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                if (!searchRequests.isCurrent(request) || profile != activeProfileId) return@launch
                _uiState.update { state ->
                    if (state.search.query != normalizedQuery) state else state.copy(
                        search = state.search.copy(
                            isLoading = false,
                            hasSearched = true,
                            errorMessage = friendlyError(error, R.string.search_failed),
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreSearch() {
        val request = searchRequests.current()
        val profile = activeProfileId
        val current = _uiState.value.search
        val continuationId = current.continuationId
        if (!current.hasMore || current.isLoading || current.isLoadingMore || continuationId == null) return
        searchPagingJob?.cancel()
        _uiState.update { it.copy(search = it.search.copy(isLoadingMore = true)) }
        searchPagingJob = viewModelScope.launch {
            try {
                val result = engine.loadMoreSearch(continuationId)
                currentCoroutineContext().ensureActive()
                if (!searchRequests.isCurrent(request) || profile != activeProfileId ||
                    _uiState.value.search.continuationId != continuationId) return@launch
                val videos = result.videos.map { it.withPersistedLibraryState() }
                videos.forEach { remoteVideos[it.id] = it }
                videos.forEach(::registerRemoteChannel)
                result.channels.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    if (state.search.continuationId != continuationId) state else state.copy(
                        channels = visibleKnownChannels(),
                        search = state.search.copy(
                            videos = (state.search.videos + videos).distinctBy(VideoUiModel::id),
                            channels = (state.search.channels + result.channels)
                                .distinctBy(ChannelUiModel::id),
                            playlists = (state.search.playlists + result.playlists)
                                .distinctBy { it.id },
                            isLoadingMore = false,
                            continuationId = result.continuationId,
                            hasMore = result.hasMore,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                if (!searchRequests.isCurrent(request) || profile != activeProfileId) return@launch
                _uiState.update { state ->
                    if (state.search.continuationId != continuationId) state else state.copy(
                        search = state.search.copy(
                            isLoadingMore = false,
                            errorMessage = friendlyError(error, R.string.search_failed),
                        ),
                    )
                }
            }
        }
    }

    fun toggleWatchLater(videoId: String) {
        val video = findVideo(videoId) ?: return
        val enabled = !video.isWatchLater
        tryLibraryMutation {
            libraryRepository.saveVideo(video)
            libraryRepository.setWatchLater(videoId, enabled)
        } ?: return
        _uiState.update { state ->
            updateVideoEverywhere(state, videoId) { it.copy(isWatchLater = enabled) }
                .copy(libraryVideos = libraryRepository.loadSavedVideos())
        }
    }

    fun toggleDownloaded(videoId: String) {
        toggleDownloadType(videoId, DownloadMediaType.Video)
    }

    fun toggleAudioDownloaded(videoId: String) {
        toggleDownloadType(videoId, DownloadMediaType.Audio)
    }

    fun removeDownloads(videoIds: List<String>) {
        videoIds.distinct().forEach { videoId ->
            DownloadMediaType.entries.forEach { mediaType ->
                offlinePlaylistStore.excludeVideo(activeProfileId, videoId, mediaType)
                removeDownloadType(videoId, mediaType)
            }
        }
    }

    fun exportDownloads(
        videoIds: List<String>,
        mediaType: DownloadMediaType,
        directoryUri: Uri,
    ) {
        val profileAtStart = activeProfileId
        val videos = videoIds.distinct().mapNotNull(::findVideo)
        if (videos.isEmpty() || videos.size != videoIds.distinct().size) return
        val exportId = UUID.randomUUID().toString()
        _uiState.update { it.copy(mediaExports = it.mediaExports +
            com.futo.platformplayer.compose.ui.MediaExportUiState(
                id = exportId, mediaType = mediaType, total = videos.size,
            )) }
        viewModelScope.launchTracked(mediaExportJobs, exportId) {
            try {
                val exported = downloadExporter.export(
                    profileId = profileAtStart,
                    videos = videos,
                    mediaType = mediaType,
                    directoryUri = directoryUri,
                    onProgress = { progress ->
                        _uiState.update { state ->
                            if (state.activeProfileId != profileAtStart) state else state.copy(
                                mediaExports = state.mediaExports.map { job ->
                                    if (job.id != exportId) job else job.copy(
                                        completed = progress.completed,
                                        total = progress.total,
                                        currentTitle = progress.currentTitle,
                                        stage = progress.stage,
                                        progress = progress.fraction,
                                    )
                                },
                            )
                        }
                    },
                )
                Toast.makeText(
                    getApplication(),
                    getApplication<Application>().getString(R.string.downloads_exported, exported),
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.e("GrayjayViewModel", "Exporting downloads failed.", error)
                val storageFailure = error as? com.futo.platformplayer.compose.downloads.InsufficientStorageException
                if (storageFailure != null) {
                    downloadStore.refreshStorageStatus(force = true)
                    _uiState.update { state ->
                        if (state.activeProfileId != profileAtStart) state else state.copy(
                            downloadStorage = DownloadStorageUiState(
                                availableBytes = storageFailure.storageStatus.availableBytes,
                                requiredFreeBytes = storageFailure.storageStatus.requiredFreeBytes,
                                isWarning = true,
                                downloadsPaused = storageFailure.storageStatus.downloadsPaused,
                            ),
                        )
                    }
                }
                Toast.makeText(
                    getApplication(),
                    if (storageFailure == null) R.string.downloads_export_failed else R.string.download_paused_low_storage,
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                _uiState.update { state ->
                    state.copy(mediaExports = state.mediaExports.filterNot { it.id == exportId })
                }
            }
        }
    }

    fun cancelMediaExport(id: String) {
        mediaExportJobs.remove(id)?.cancel()
    }

    /** Starts or retries a video download using either the app default or an explicit height. */
    fun downloadVideo(videoId: String, targetVideoHeight: Int?) {
        if (findVideo(videoId)?.isLive != false) return
        val current = _uiState.value.downloads[videoId]
        if (
            current?.isComplete(DownloadMediaType.Video) == true ||
            current?.isActive(DownloadMediaType.Video) == true
        ) return
        startDownload(
            videoId = videoId,
            mediaType = DownloadMediaType.Video,
            replaceExisting = DownloadMediaType.Video in current?.failedMediaTypes.orEmpty(),
            targetVideoHeight = targetVideoHeight,
        )
    }

    /** Starts or retries an audio download using either the app default or an explicit bitrate. */
    fun downloadAudio(videoId: String, targetAudioBitrate: Int?) {
        if (findVideo(videoId)?.isLive != false) return
        val current = _uiState.value.downloads[videoId]
        if (
            current?.isComplete(DownloadMediaType.Audio) == true ||
            current?.isActive(DownloadMediaType.Audio) == true
        ) return
        startDownload(
            videoId = videoId,
            mediaType = DownloadMediaType.Audio,
            replaceExisting = DownloadMediaType.Audio in current?.failedMediaTypes.orEmpty(),
            targetAudioBitrate = targetAudioBitrate,
        )
    }

    private fun toggleDownloadType(videoId: String, mediaType: DownloadMediaType) {
        val currentDownload = _uiState.value.downloads[videoId]
        if (
            currentDownload?.isComplete(mediaType) == true ||
            currentDownload?.isActive(mediaType) == true
        ) {
            offlinePlaylistStore.excludeVideo(activeProfileId, videoId, mediaType)
            removeDownloadType(videoId, mediaType, currentDownload)
            return
        }
        if (findVideo(videoId)?.isLive != false) return

        startDownload(
            videoId = videoId,
            mediaType = mediaType,
            replaceExisting = mediaType in currentDownload?.failedMediaTypes.orEmpty(),
        )
    }

    private fun removeDownloadType(
        videoId: String,
        mediaType: DownloadMediaType,
        currentDownload: DownloadUiModel? = _uiState.value.downloads[videoId],
    ) {
        val state = _uiState.value
        val playingVideo = state.nowPlaying.video
        val removesActiveOfflineSource =
            playingVideo?.id == videoId &&
                state.playback.currentVideoId == videoId &&
                playingVideo.playbackFromDownload &&
                (
                    mediaType == DownloadMediaType.Video ||
                        currentDownload?.isComplete(DownloadMediaType.Video) != true
                    )
        if (removesActiveOfflineSource) {
            val profileAtStart = activeProfileId
            val resumePositionMs = state.playback.positionMs
            val resumePlaying = state.playback.isPlaying
            viewModelScope.launch {
                try {
                    val online = resolveWithAudioPreferences(playingVideo.onlinePlaybackInput())
                    if (
                        profileAtStart == activeProfileId &&
                        _uiState.value.playback.currentVideoId == videoId
                    ) {
                        remoteVideos[online.id] = online
                        registerRemoteChannel(online)
                        openLocallyOrCast(
                            video = online,
                            playWhenReady = resumePlaying,
                            castPositionMs = resumePositionMs,
                        )
                        if (
                            resumePositionMs > 0L &&
                            !chromecastManager.state.value.isConnected
                        ) engine.seekBy(resumePositionMs)
                        _uiState.update { current ->
                            if (current.nowPlaying.video?.id != videoId) current else current.copy(
                                nowPlaying = current.nowPlaying.copy(video = online),
                            )
                        }
                    }
                    // performDownloadRemoval acts on the active profile. After a profile switch
                    // it would delete the other profile's copy of this video instead.
                    if (profileAtStart != activeProfileId) return@launch
                    performDownloadRemoval(videoId, mediaType, currentDownload)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                    // Keep the complete offline item intact if a safe online hand-off cannot be
                    // prepared. Deleting underneath the active cache-only source would strand the
                    // player on PlaceholderDataSource.
                    _uiState.update { current ->
                        if (current.nowPlaying.video?.id != videoId) current else current.copy(
                            nowPlaying = current.nowPlaying.copy(
                                errorMessage = friendlyError(error, R.string.download_failed),
                            ),
                        )
                    }
                }
            }
            return
        }
        performDownloadRemoval(videoId, mediaType, currentDownload)
    }

    private fun performDownloadRemoval(
        videoId: String,
        mediaType: DownloadMediaType,
        currentDownload: DownloadUiModel? = _uiState.value.downloads[videoId],
    ) {
        val jobKey = downloadJobKey(activeProfileId, videoId, mediaType)
        downloadJobs.remove(jobKey)?.cancel()
        downloadPreparationStates.remove(jobKey)
        downloadQueue.remove(activeProfileId, videoId, mediaType)
        if (!downloadStore.hasDownloadRecord(activeProfileId, videoId, mediaType)) {
            syncDownloadState()
            return
        }
        val sharedOnly = downloadStore.isSharedDownload(activeProfileId, videoId, mediaType)
        downloadStore.remove(activeProfileId, videoId, mediaType)
        if (sharedOnly) {
            syncDownloadState()
            return
        }
        currentDownload?.let { download ->
            _uiState.update { state ->
                state.copy(
                    downloads = state.downloads + (
                        videoId to download.copy(
                            status = DownloadStatus.Removing,
                            mediaType = mediaType,
                            activeMediaTypes = download.activeMediaTypes + mediaType,
                        )
                    ),
                )
            }
        }
    }

    fun downloadVideos(videoIds: List<String>, mediaType: DownloadMediaType) {
        val profileAtStart = activeProfileId
        val repositoryAtStart = libraryRepository
        val knownDownloads = _uiState.value.downloads
        val candidates = videoIds.distinct().mapNotNull { videoId ->
            val video = findVideo(videoId)?.takeIf(VideoUiModel::supportsOfflineDownload)
                ?: return@mapNotNull null
            val existing = knownDownloads[videoId]
            if (existing?.isComplete(mediaType) == true || existing?.isActive(mediaType) == true) {
                null
            } else {
                video to (mediaType in existing?.failedMediaTypes.orEmpty())
            }
        }
        if (candidates.isEmpty()) return
        val batchKey = "$profileAtStart:${mediaType.name}:${UUID.randomUUID()}"
        val targetVideoHeight = preferences.preferredVideoQuality.takeIf {
            mediaType == DownloadMediaType.Video && it > 0
        }
        val targetAudioBitrate = preferences.preferredAudioBitrate.takeIf {
            mediaType == DownloadMediaType.Audio
        }
        viewModelScope.launchTracked(downloadBatchPreparationJobs, batchKey) {
            val batchCreatedAtMs = System.currentTimeMillis()
            val queuedDownloads = withContext(Dispatchers.Default) {
                candidates.mapIndexed { index, (video, _) ->
                    QueuedDownload(
                        profileId = profileAtStart,
                        videoId = video.id,
                        mediaType = mediaType,
                        status = DownloadStatus.Queued,
                        createdAtMs = batchCreatedAtMs + index,
                        targetVideoHeight = targetVideoHeight,
                        targetAudioBitrate = targetAudioBitrate,
                    )
                }
            }
            // Persisting a large compact queue can require JSON serialization and a filesystem
            // write; neither belongs in the playlist click or automatic-sync UI callback.
            withContext(Dispatchers.IO) { downloadQueue.putAll(queuedDownloads) }
            if (profileAtStart != activeProfileId) return@launchTracked
            val videoPersistence = asyncJobResult(Dispatchers.IO) {
                repositoryAtStart.saveVideos(candidates.map { it.first })
            }
            candidates.zip(queuedDownloads).forEachIndexed { index, (candidate, queued) ->
                val (video, replaceExisting) = candidate
                startDownload(
                    videoId = video.id,
                    mediaType = mediaType,
                    replaceExisting = replaceExisting,
                    restored = queued,
                    initialVideoPersistence = videoPersistence,
                )
                if (index % 8 == 7) yield()
            }
            // Publish the whole batch once after yielding between small chunks.
            syncDownloadState()
        }
    }

    fun downloadPlaylist(playlistId: String, mediaType: DownloadMediaType) {
        val pendingKey = playlistDownloadPreparationKey(activeProfileId, playlistId, mediaType)
        if (downloadBatchPreparationJobs[pendingKey]?.isActive == true ||
            _uiState.value.activePlaylistDownloads.any { it.playlistId == playlistId && it.mediaType == mediaType }) {
            Toast.makeText(getApplication(), R.string.playlist_already_downloading, Toast.LENGTH_SHORT).show()
            return
        }
        val playlist = _uiState.value.playlists.firstOrNull { it.id == playlistId }
            ?: return
        val downloadableIds = playlist.videoIds.filter {
            findVideo(it)?.supportsOfflineDownload() == true
        }
        val profileAtStart = activeProfileId
        val key = playlistDownloadPreparationKey(profileAtStart, playlistId, mediaType)
        val targetHeight = preferences.preferredVideoQuality.takeIf {
            mediaType == DownloadMediaType.Video && it > 0
        }
        viewModelScope.launchTracked(downloadBatchPreparationJobs, key) {
            withContext(Dispatchers.IO) {
                offlinePlaylistStore.register(
                    profileId = profileAtStart,
                    playlistId = playlistId,
                    mediaType = mediaType,
                    videoIds = downloadableIds,
                    targetVideoHeight = targetHeight,
                )
            }
            if (profileAtStart != activeProfileId) return@launchTracked
            syncDownloadState()
            downloadVideos(downloadableIds, mediaType)
        }
    }

    fun cancelPlaylistDownload(playlistId: String, mediaType: DownloadMediaType) {
        downloadBatchPreparationJobs.remove(
            playlistDownloadPreparationKey(activeProfileId, playlistId, mediaType),
        )?.cancel()
        val cancelled = offlinePlaylistStore.remove(activeProfileId, playlistId, mediaType)
            ?: return
        pendingPlaylistCancellationIds(
            cancelled = cancelled,
            remainingDescriptors = offlinePlaylistStore.all(activeProfileId),
            downloads = _uiState.value.downloads,
        )
            .asSequence()
            .forEach { videoId -> performDownloadRemoval(videoId, mediaType) }
        syncDownloadState()
    }

    fun setPlaylistAutomaticDownload(
        playlistId: String,
        mediaType: DownloadMediaType,
        enabled: Boolean,
    ) {
        if (enabled) {
            downloadPlaylist(playlistId, mediaType)
            return
        }
        val profileId = activeProfileId
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                offlinePlaylistStore.remove(profileId, playlistId, mediaType)
            }
            if (profileId == activeProfileId) syncDownloadState()
        }
    }

    /** Cancels pending/active transfers while deliberately retaining every completed media type. */
    fun cancelActiveDownloads() {
        val profileId = activeProfileId
        offlinePlaylistSyncJob?.cancel()
        downloadQueueRestoreJob?.cancel()
        downloadBatchPreparationJobs.cancelAndClearJobs()
        val activePairs = cancellableDownloadPairs(
            queued = downloadQueue.all(profileId),
            downloads = _uiState.value.downloads.values + downloadStore.snapshotsFor(profileId).values,
        )
        if (activePairs.isEmpty()) return

        // Detach automatic playlist ownership first, otherwise its synchronizer would enqueue the
        // same cancelled work again. This never removes already completed media.
        offlinePlaylistStore.all(profileId)
            .filter { descriptor ->
                (descriptor.managedVideoIds - descriptor.excludedVideoIds).any { videoId ->
                    videoId to descriptor.mediaType in activePairs
                }
            }
            .forEach(offlinePlaylistStore::remove)
        activePairs.forEach { (videoId, mediaType) ->
            performDownloadRemoval(videoId, mediaType)
        }
        syncDownloadState()
    }

    private fun playlistDownloadPreparationKey(
        profileId: String,
        playlistId: String,
        mediaType: DownloadMediaType,
    ): String = "playlist:$profileId:$playlistId:${mediaType.name}"

    private fun scheduleOfflinePlaylistSync() {
        offlinePlaylistSyncJob?.cancel()
        if (!preferences.automaticPlaylistDownloadsEnabled) return
        val profileAtStart = activeProfileId
        offlinePlaylistSyncJob = viewModelScope.launch {
            delay(STARTUP_BACKGROUND_WORK_DELAY_MS)
            withContext(Dispatchers.IO) { downloadStore }
            while (!downloadStore.isInitialized()) delay(100L)
            if (profileAtStart != activeProfileId) return@launch

            val playlists = withContext(Dispatchers.IO) {
                libraryRepository.loadPlaylists().associateBy { it.id }
            }
            val descriptors = withContext(Dispatchers.IO) {
                offlinePlaylistStore.all(profileAtStart)
            }
            val removedCandidates = mutableListOf<Pair<String, DownloadMediaType>>()
            val downloadCandidates = mutableListOf<Pair<String, DownloadMediaType>>()
            val updatedDescriptors = mutableListOf<OfflinePlaylistDownload>()

            descriptors.forEach { descriptor ->
                val playlist = playlists[descriptor.playlistId]
                if (playlist == null) {
                    // Missing library metadata (for example during recovery/import) is not
                    // authorization to discard download settings. Explicit collection deletion
                    // already removes its descriptor in removePlaylists().
                    updatedDescriptors += descriptor
                    return@forEach
                }
                val currentIds = playlist.videoIds
                    .filter(String::isNotBlank)
                    .toSet()
                (descriptor.managedVideoIds - currentIds).forEach {
                    removedCandidates += it to descriptor.mediaType
                }
                val updated = descriptor.copy(
                    managedVideoIds = currentIds,
                    excludedVideoIds = descriptor.excludedVideoIds.intersect(currentIds),
                )
                updatedDescriptors += updated
                (currentIds - updated.excludedVideoIds).forEach {
                    downloadCandidates += it to updated.mediaType
                }
            }

            val reconciled = withContext(Dispatchers.IO) {
                offlinePlaylistStore.replaceProfileIfUnchanged(profileAtStart, descriptors, updatedDescriptors)
            }
            if (profileAtStart != activeProfileId) return@launch
            if (!reconciled) {
                scheduleOfflinePlaylistSync()
                return@launch
            }

            removedCandidates.distinct().forEachIndexed { index, (videoId, mediaType) ->
                ensureActive()
                if (profileAtStart != activeProfileId) return@launch
                if (!com.futo.platformplayer.compose.downloads.offlinePlaylistHasOwner(
                        offlinePlaylistStore.all(profileAtStart), profileAtStart, videoId, mediaType)) {
                    removeDownloadType(videoId, mediaType)
                }
                if (index % 8 == 7) yield()
            }
            downloadCandidates.distinct().forEachIndexed { index, (videoId, mediaType) ->
                ensureActive()
                if (profileAtStart != activeProfileId) return@launch
                if (findVideo(videoId)?.supportsOfflineDownload() != true) {
                    return@forEachIndexed
                }
                val current = _uiState.value.downloads[videoId]
                val eligible = com.futo.platformplayer.compose.downloads.automaticPlaylistDownloadCandidate(
                    offlinePlaylistStore.all(profileAtStart), profileAtStart, videoId, mediaType, current)
                if (eligible != null) {
                    startDownload(
                        videoId = videoId,
                        mediaType = mediaType,
                        replaceExisting = mediaType in current?.failedMediaTypes.orEmpty(),
                        targetVideoHeight = eligible.targetVideoHeight,
                    )
                }
                if (index % 8 == 7) yield()
            }
        }
    }

    private fun restoreDownloadQueue() {
        downloadQueueRestoreJob?.cancel()
        val profileAtStart = activeProfileId
        downloadQueueRestoreJob = viewModelScope.launch {
            delay(STARTUP_BACKGROUND_WORK_DELAY_MS)
            libraryLoadJob?.join()
            withContext(Dispatchers.IO) { downloadStore }
            while (!downloadStore.isInitialized()) delay(100L)
            if (profileAtStart != activeProfileId) return@launch
            val unsupportedDownloadIds = downloadStore.snapshotsFor(profileAtStart)
                .keys
                .filter { videoId ->
                    findVideo(videoId)?.supportsOfflineDownload() == false
                }
            if (unsupportedDownloadIds.isNotEmpty()) {
                unsupportedDownloadIds.forEach { videoId ->
                    downloadStore.remove(profileAtStart, videoId)
                    DownloadMediaType.entries.forEach { mediaType ->
                        downloadQueue.remove(profileAtStart, videoId, mediaType)
                    }
                    tryLibraryMutation { libraryRepository.clearDownloadDescriptor(videoId) }
                }
                reloadLibrary()
            }
            val recoveryCandidates = downloadStore.recoveryCandidates(profileAtStart)
            val recoveryKeys = recoveryCandidates
                .mapTo(mutableSetOf()) { it.videoId to it.mediaType }
            val persistedQueue = downloadQueue.all(profileAtStart)
                .associateBy { it.videoId to it.mediaType }

            // Media3 persists the request and partial cache, but a plugin's JS transport lives only
            // in memory. Re-resolve those requests after every process/device restart and replace
            // the same deterministic request IDs so completed parts and cached ranges survive.
            recoveryCandidates.forEach { candidate ->
                val video = findVideo(candidate.videoId) ?: return@forEach
                val queued = persistedQueue[candidate.videoId to candidate.mediaType]
                    ?: QueuedDownload(
                        profileId = profileAtStart,
                        videoId = candidate.videoId,
                        mediaType = candidate.mediaType,
                        status = DownloadStatus.Queued,
                        createdAtMs = candidate.preparedAtMs?.takeIf { it > 0L }
                            ?: System.currentTimeMillis(),
                        targetVideoHeight = candidate.targetVideoHeight,
                        targetAudioBitrate = candidate.targetAudioBitrate,
                    ).also(downloadQueue::put)
                downloadPreparationStates[
                    downloadJobKey(profileAtStart, queued.videoId, queued.mediaType)
                ] = candidate.copy(
                    status = DownloadStatus.Queued,
                    errorMessage = null,
                    activeMediaTypes = setOf(queued.mediaType),
                    failedMediaTypes = candidate.failedMediaTypes - queued.mediaType,
                )
                startDownload(
                    videoId = video.id,
                    mediaType = queued.mediaType,
                    replaceExisting = false,
                    restored = queued,
                )
            }

            persistedQueue.values.forEach { queued ->
                if (queued.videoId to queued.mediaType in recoveryKeys) return@forEach
                if (downloadStore.hasDownloadRecord(
                        profileAtStart,
                        queued.videoId,
                        queued.mediaType,
                    )
                ) {
                    // The process stopped after handing the transfer to Media3 but before
                    // removing its pre-transfer row. Media3 owns it from this point onward.
                    downloadQueue.remove(profileAtStart, queued.videoId, queued.mediaType)
                    return@forEach
                }
                val video = findVideo(queued.videoId) ?: return@forEach
                downloadPreparationStates[
                    downloadJobKey(queued.profileId, queued.videoId, queued.mediaType)
                ] = DownloadUiModel(
                    profileId = queued.profileId,
                    videoId = queued.videoId,
                    mediaType = queued.mediaType,
                    status = DownloadStatus.Queued,
                    errorMessage = null,
                    activeMediaTypes = setOf(queued.mediaType),
                    targetVideoHeight = queued.targetVideoHeight,
                    targetAudioBitrate = queued.targetAudioBitrate,
                )
                startDownload(
                    videoId = video.id,
                    mediaType = queued.mediaType,
                    replaceExisting = false,
                    restored = queued,
                )
            }
            // Restoring many unfinished transfers used to refresh and persist the complete
            // library once per item. A large imported library could therefore monopolize the
            // main thread for several seconds and trigger an ANR during app startup.
            syncDownloadState()
            // Application startup deliberately holds Media3 downloads. Release them only after
            // queued items have been reconstructed and plugin-backed requests are being
            // rehydrated, so a crash/service restart cannot resume with missing runtime state.
            downloadStore.resumeAfterAppRestore()
        }
    }

    private fun startDownload(
        videoId: String,
        mediaType: DownloadMediaType,
        replaceExisting: Boolean = false,
        restored: QueuedDownload? = null,
        targetVideoHeight: Int? = null,
        targetAudioBitrate: Int? = null,
        initialVideoPersistence: Deferred<Result<Unit>>? = null,
    ) {
        val video = findVideo(videoId) ?: return
        if (jobsNeedRestoration && restored == null) {
            jobsNeedRestoration = false
            _uiState.update { it.copy(backgroundJobsSuspended = false) }
            restoreDownloadQueue()
        }
        val profileAtStart = activeProfileId
        val repositoryAtStart = libraryRepository
        val isRestoredDownload = restored != null
        val jobKey = downloadJobKey(profileAtStart, videoId, mediaType)
        if (downloadJobs[jobKey]?.isActive == true) return
        val createdAtMs = restored?.createdAtMs ?: System.currentTimeMillis()
        val selectedVideoHeight = if (mediaType == DownloadMediaType.Video) {
            targetVideoHeight
                ?: restored?.targetVideoHeight
                ?: preferences.preferredVideoQuality.takeIf { it > 0 }
        } else {
            null
        }
        val selectedAudioBitrate = if (mediaType == DownloadMediaType.Audio) {
            targetAudioBitrate
                ?: restored?.targetAudioBitrate
                ?: preferences.preferredAudioBitrate
        } else {
            null
        }
        if (video.isLive) {
            downloadPreparationStates.remove(jobKey)
            downloadQueue.remove(activeProfileId, videoId, mediaType)
            syncDownloadState()
            return
        }

        downloadJobs.remove(jobKey)?.cancel()
        if (!isRestoredDownload) {
            downloadQueue.put(
                QueuedDownload(
                    profileId = activeProfileId,
                    videoId = videoId,
                    mediaType = mediaType,
                    status = DownloadStatus.Queued,
                    createdAtMs = createdAtMs,
                    targetVideoHeight = selectedVideoHeight,
                    targetAudioBitrate = selectedAudioBitrate,
                ),
            )
        }
        downloadPreparationStates[jobKey] = DownloadUiModel(
            profileId = activeProfileId,
            videoId = videoId,
            mediaType = mediaType,
            status = DownloadStatus.Queued,
            activeMediaTypes = setOf(mediaType),
            targetVideoHeight = selectedVideoHeight,
            targetAudioBitrate = selectedAudioBitrate,
        )
        if (!isRestoredDownload) syncDownloadState()
        viewModelScope.launchTracked(downloadJobs, jobKey) download@{
            fun markWaitingForNetwork() {
                downloadPreparationStates[jobKey] = DownloadUiModel(
                    profileId = profileAtStart,
                    videoId = videoId,
                    mediaType = mediaType,
                    status = DownloadStatus.Paused,
                    errorMessage = text(R.string.download_waiting_for_network),
                    activeMediaTypes = setOf(mediaType),
                    targetVideoHeight = selectedVideoHeight,
                    targetAudioBitrate = selectedAudioBitrate,
                )
                downloadQueue.put(
                    QueuedDownload(
                        profileId = profileAtStart,
                        videoId = videoId,
                        mediaType = mediaType,
                        status = DownloadStatus.Paused,
                        createdAtMs = createdAtMs,
                        targetVideoHeight = selectedVideoHeight,
                        targetAudioBitrate = selectedAudioBitrate,
                        errorMessage = text(R.string.download_waiting_for_network),
                    ),
                )
                syncDownloadState()
            }

            fun markWaitingForStorage() {
                downloadPreparationStates[jobKey] = DownloadUiModel(
                    profileId = profileAtStart,
                    videoId = videoId,
                    mediaType = mediaType,
                    status = DownloadStatus.Paused,
                    errorMessage = text(R.string.download_paused_low_storage),
                    activeMediaTypes = setOf(mediaType),
                    targetVideoHeight = selectedVideoHeight,
                    targetAudioBitrate = selectedAudioBitrate,
                )
                downloadQueue.put(
                    QueuedDownload(
                        profileId = profileAtStart,
                        videoId = videoId,
                        mediaType = mediaType,
                        status = DownloadStatus.Paused,
                        createdAtMs = createdAtMs,
                        targetVideoHeight = selectedVideoHeight,
                        targetAudioBitrate = selectedAudioBitrate,
                        errorMessage = text(R.string.download_paused_low_storage),
                    ),
                )
                syncDownloadState()
            }

            try {
                initialVideoPersistence?.await()?.getOrThrow()
                if (profileAtStart != activeProfileId) return@download
                if (!isRestoredDownload) {
                    // Saving a video serializes the complete SharedPreferences-backed library.
                    // Keep that work away from Compose's main thread, especially after imports.
                    withContext(Dispatchers.IO) {
                        repositoryAtStart.saveVideo(video)
                    }
                    if (profileAtStart != activeProfileId) return@download
                }
                var connectivityRetry = 0
                var preparationTimeoutRetry = 0
                while (true) {
                    if (downloadStore.storageStatus.value.downloadsPaused) {
                        markWaitingForStorage()
                        downloadStore.storageStatus.first { !it.downloadsPaused }
                        if (profileAtStart != activeProfileId) return@download
                    }
                    if (!networkMonitor.isAvailable()) {
                        markWaitingForNetwork()
                        networkMonitor.awaitAvailable()
                        if (profileAtStart != activeProfileId) return@download
                    }
                    try {
                        downloadPreparationSemaphore.withPermit {
                            if (replaceExisting) {
                                withTimeout(DOWNLOAD_ENQUEUE_TIMEOUT_MS) {
                                    downloadStore.remove(profileAtStart, videoId, mediaType)
                                    while (downloadStore.hasDownloadRecord(profileAtStart, videoId, mediaType)) {
                                        delay(100L)
                                    }
                                }
                            }
                            // A process restart leaves the same deterministic Media3 request in
                            // the index while its plugin transport is rebuilt. Waiting for every
                            // active request used to include that very request, permanently
                            // leaving it shown as Paused. Serialize against other transfers only.
                            while (
                                downloadStore.hasActiveTransfer(
                                    profileId = profileAtStart,
                                    excludingVideoId = videoId,
                                    excludingMediaType = mediaType,
                                )
                            ) {
                                delay(250L)
                            }
                            if (profileAtStart != activeProfileId) return@download
                            downloadPreparationStates[jobKey] = downloadPreparationStates[jobKey]
                                ?.copy(status = DownloadStatus.Preparing)
                                ?: return@download
                            downloadQueue.put(
                                QueuedDownload(
                                    profileId = profileAtStart,
                                    videoId = videoId,
                                    mediaType = mediaType,
                                    status = DownloadStatus.Preparing,
                                    createdAtMs = createdAtMs,
                                    targetVideoHeight = selectedVideoHeight,
                                    targetAudioBitrate = selectedAudioBitrate,
                                ),
                            )
                            syncDownloadState()
                            val freshVideo = video.copy(
                                playbackFromDownload = false,
                                playbackAudioOnly = false,
                                playbackCacheNamespace = "",
                                audioCacheNamespace = "",
                                playbackStreamKeys = emptyList(),
                                audioStreamKeys = emptyList(),
                                playbackUrl = "",
                                playbackMimeType = "",
                                playbackManifest = "",
                                audioUrl = "",
                                audioRequestHeaders = emptyMap(),
                                audioDataSourceFactory = null,
                                playbackRequestHeaders = emptyMap(),
                                playbackDataSourceFactory = null,
                                subtitleTracks = emptyList(),
                                qualityVariants = emptyList(),
                                audioQualityVariants = emptyList(),
                            )
                            val resolved = withTimeout(DOWNLOAD_RESOLVE_TIMEOUT_MS) {
                                resolveWithAudioPreferences(
                                    freshVideo,
                                    priority = EngineResolvePriority.Download,
                                )
                            }
                            if (profileAtStart != activeProfileId) return@download
                            val storedDescriptor = if (mediaType == DownloadMediaType.Audio) {
                                resolved.asAudioDownloadDescriptor(selectedAudioBitrate)
                            } else {
                                resolved.downloadDescriptor(selectedVideoHeight)
                            }
                            withContext(Dispatchers.IO) {
                                repositoryAtStart.saveDownloadDescriptor(storedDescriptor)
                            }
                            if (profileAtStart != activeProfileId) return@download
                            reloadLibrary()
                            withTimeout(DOWNLOAD_ENQUEUE_TIMEOUT_MS) {
                                downloadStore.enqueue(
                                    profileId = profileAtStart,
                                    video = storedDescriptor,
                                    mediaType = mediaType,
                                    preferredVideoHeight = selectedVideoHeight,
                                    preferredAudioBitrate = selectedAudioBitrate,
                                )
                                while (!downloadStore.hasDownloadRecord(
                                        profileAtStart,
                                        videoId,
                                        mediaType,
                                    )
                                ) {
                                    delay(50L)
                                }
                            }
                            downloadQueue.remove(profileAtStart, videoId, mediaType)
                        }
                        break
                    } catch (timeout: TimeoutCancellationException) {
                        currentCoroutineContext().ensureActive()
                        preparationTimeoutRetry += 1
                        if (preparationTimeoutRetry >= DOWNLOAD_PREPARATION_MAX_ATTEMPTS) {
                            throw IllegalStateException(
                                text(R.string.download_preparation_timed_out),
                                timeout,
                            )
                        }
                        Log.w(
                            "GrayjayViewModel",
                            "Download preparation timed out for $videoId; allowing the next " +
                                "queued item to run before retry $preparationTimeoutRetry.",
                            timeout,
                        )
                        downloadPreparationStates[jobKey] = downloadPreparationStates[jobKey]
                            ?.copy(status = DownloadStatus.Queued)
                            ?: return@download
                        downloadQueue.put(
                            QueuedDownload(
                                profileId = profileAtStart,
                                videoId = videoId,
                                mediaType = mediaType,
                                status = DownloadStatus.Queued,
                                createdAtMs = createdAtMs,
                                targetVideoHeight = selectedVideoHeight,
                                targetAudioBitrate = selectedAudioBitrate,
                            ),
                        )
                        syncDownloadState()
                        delay(DOWNLOAD_PREPARATION_RETRY_DELAY_MS * preparationTimeoutRetry)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Throwable) {
                        com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                        currentCoroutineContext().ensureActive()
                        if (networkMonitor.isAvailable() && !error.isRecoverableConnectivityFailure()) {
                            throw error
                        }
                        if (downloadStore.snapshotsFor(profileAtStart)[videoId] == null) {
                            tryLibraryMutation { libraryRepository.clearDownloadDescriptor(videoId) }
                            reloadLibrary()
                        }
                        markWaitingForNetwork()
                        networkMonitor.awaitRecovery(connectivityRetry++)
                        if (profileAtStart != activeProfileId) return@download
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                if (profileAtStart != activeProfileId) return@download
                Log.e(
                    "GrayjayViewModel",
                    "Download preparation failed for $videoId ($mediaType).",
                    error,
                )
                if (downloadStore.snapshotsFor(profileAtStart)[videoId] == null) {
                    tryLibraryMutation { libraryRepository.clearDownloadDescriptor(videoId) }
                    reloadLibrary()
                }
                val errorMessage = when {
                    error.message == "Live streams cannot be downloaded." ->
                        text(R.string.live_download_unsupported)
                    error.message == "This source returned no downloadable media." ->
                        text(R.string.download_no_media)
                    error.message == "This source returned no downloadable audio." ->
                        text(R.string.download_no_audio)
                    error.message == "DRM-protected streams cannot be downloaded." ->
                        text(R.string.download_drm_unsupported)
                    error is IllegalStateException &&
                        error.cause is TimeoutCancellationException ->
                        text(R.string.download_preparation_timed_out)
                    else -> friendlyError(error, R.string.download_failed_retry_source)
                }
                downloadPreparationStates[jobKey] = DownloadUiModel(
                    profileId = profileAtStart,
                    videoId = videoId,
                    mediaType = mediaType,
                    status = DownloadStatus.Failed,
                    errorMessage = errorMessage,
                    failedMediaTypes = setOf(mediaType),
                    targetVideoHeight = selectedVideoHeight,
                    targetAudioBitrate = selectedAudioBitrate,
                )
                downloadQueue.put(
                    QueuedDownload(
                        profileId = profileAtStart,
                        videoId = videoId,
                        mediaType = mediaType,
                        status = DownloadStatus.Failed,
                        createdAtMs = createdAtMs,
                        targetVideoHeight = selectedVideoHeight,
                        targetAudioBitrate = selectedAudioBitrate,
                        errorMessage = errorMessage,
                    ),
                )
                syncDownloadState()
            }
        }
    }

    private val likeMutations = kotlinx.coroutines.sync.Mutex()
    private var likeMutationSequence = 0L
    fun toggleLiked(videoId: String) {
        val video = findVideo(videoId) ?: return
        val enabled = !video.isLiked
        val repository = libraryRepository
        val profile = activeProfileId
        val sequence = ++likeMutationSequence
        remoteVideos[videoId] = video.copy(isLiked = enabled)
        _uiState.update { state -> updateVideoEverywhere(state, videoId) { it.copy(isLiked = enabled) } }
        viewModelScope.launch {
            likeMutations.withLock {
                try {
                    val snapshot = withContext(Dispatchers.IO) {
                        repository.saveVideo(video)
                        repository.setLiked(videoId, enabled)
                        repository.snapshot()
                    }
                    if (sequence == likeMutationSequence && profile == activeProfileId && repository === libraryRepository && findVideo(videoId)?.isLiked == enabled) {
                        applyLibrarySnapshot(snapshot)
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) {
                    Log.e("GrayjayViewModel", "Could not save local like", error)
                    if (profile == activeProfileId && findVideo(videoId)?.isLiked == enabled) {
                        remoteVideos[videoId] = video
                        _uiState.update { state -> updateVideoEverywhere(state, videoId) { it.copy(isLiked = video.isLiked) } }
                    }
                }
            }
        }
    }

    fun createPlaylist(title: String, videoIds: List<String>) {
        val videos = videoIds.distinct().mapNotNull(::findVideo)
        if (videos.isEmpty()) return
        val profileAtStart = activeProfileId
        val repositoryAtStart = libraryRepository
        viewModelScope.launch {
            val snapshot = tryLibraryMutation { withContext(Dispatchers.IO) {
                repositoryAtStart.createPlaylist(title, videos) ?: return@withContext null
                repositoryAtStart.snapshot()
            } } ?: return@launch
            if (
                profileAtStart == activeProfileId &&
                repositoryAtStart === libraryRepository
            ) {
                applyLibrarySnapshot(snapshot)
            }
        }
    }

    fun renamePlaylist(playlistId: String, title: String) {
        tryLibraryMutation { libraryRepository.renamePlaylist(playlistId, title) } ?: return
        reloadLibrary()
    }

    fun removePlaylists(playlistIds: List<String>) {
        val removedIds = playlistIds.distinct().toSet()
        if ((tryLibraryMutation { libraryRepository.removePlaylists(removedIds) } ?: 0) == 0) return
        // Deleting a collection must not also delete media the user explicitly downloaded.
        // Detach the automatic playlist-download records before a later sync sees the missing
        // playlist and treats all of its offline media as orphaned.
        offlinePlaylistStore.all(activeProfileId)
            .filter { it.playlistId in removedIds }
            .forEach(offlinePlaylistStore::remove)
        reloadLibrary()
    }

    fun addVideosToPlaylist(playlistId: String, videoIds: List<String>) {
        val videos = videoIds.distinct().mapNotNull(::findVideo)
        if (videos.isEmpty()) return
        val profileAtStart = activeProfileId
        val repositoryAtStart = libraryRepository
        viewModelScope.launch {
            val result = tryLibraryMutation { withContext(Dispatchers.IO) {
                val existingIds = repositoryAtStart.loadPlaylists()
                    .firstOrNull { it.id == playlistId }
                    ?.videoIds
                    ?.toSet()
                    ?: return@withContext null
                val addedVideos = videos.filterNot { it.id in existingIds }
                repositoryAtStart.addVideosToPlaylist(playlistId, videos)
                    ?: return@withContext null
                addedVideos to repositoryAtStart.snapshot()
            } } ?: return@launch
            if (
                profileAtStart != activeProfileId ||
                repositoryAtStart !== libraryRepository
            ) return@launch
            applyLibrarySnapshot(result.second)
            scheduleOfflinePlaylistSync()
            val session = playbackQueueSession
            if (
                playlistId == activePlaylistId &&
                session?.playlistId == playlistId &&
                session.generation == playbackGeneration &&
                result.first.isNotEmpty()
            ) {
                result.first.forEach { video ->
                    if (session.knownVideoIds.add(video.id)) {
                        session.pendingVideos += video
                        session.orderedVideoIds += video.id
                    }
                }
                publishLogicalQueue()
                prepareQueueLookAhead()
            }
        }
    }

    fun removeVideosFromPlaylist(playlistId: String, videoIds: List<String>) {
        if (videoIds.isEmpty()) return
        tryLibraryMutation { libraryRepository.removeVideosFromPlaylist(playlistId, videoIds) } ?: return
        reloadLibrary()
        scheduleOfflinePlaylistSync()
    }

    fun reorderPlaylist(playlistId: String, orderedVideoIds: List<String>) {
        val remote = _uiState.value.remotePlaylistDetail
        if (remote.playlist?.id == playlistId && remote.playlist.sourceId.isNotBlank()) {
            val byId = remote.videos.associateBy(VideoUiModel::id)
            val ids = com.futo.platformplayer.compose.ui.screens.reconcileReorderDraft(orderedVideoIds, remote.videos.map(VideoUiModel::id))
            _uiState.update { state ->
                if (state.remotePlaylistDetail.playlist?.id != playlistId) state else state.copy(
                    remotePlaylistDetail = state.remotePlaylistDetail.copy(videos = ids.mapNotNull(byId::get)))
            }
            rememberRemotePlaylistNavigation()
            return
        }
        val profile = activeProfileId
        val repository = libraryRepository
        _uiState.update { state -> state.copy(playlists = state.playlists.map { playlist ->
            if (playlist.id != playlistId) playlist else playlist.copy(videoIds =
                com.futo.platformplayer.compose.ui.screens.reconcileReorderDraft(orderedVideoIds, playlist.videoIds))
        }) }
        viewModelScope.launch {
            val snapshot = tryLibraryMutation { withContext(Dispatchers.IO) {
                repository.reorderPlaylist(playlistId, orderedVideoIds) ?: return@withContext null
                repository.snapshot()
            } }
            if (profile == activeProfileId && repository === libraryRepository) {
                if (snapshot != null) applyLibrarySnapshot(snapshot) else reloadLibrary()
            }
        }
    }

    fun requestHistoryMusicClassification(videoIds: List<String>) {
        if (videoIds.isNotEmpty()) com.futo.platformplayer.compose.background.HistoryMusicClassifier
            .schedule(getApplication(), activeProfileId)
    }

    private fun observeHistoryClassification() {
        historyMusicScanJob?.cancel()
        val profile = activeProfileId
        val repository = libraryRepository
        val classifier = com.futo.platformplayer.compose.background.HistoryMusicClassifier
        classifier.schedule(getApplication(), profile)
        historyMusicScanJob = viewModelScope.launch {
            var lastLibraryCheckpoint: Triple<UUID?, Long, Boolean>? = null
            WorkManager.getInstance(getApplication<Application>()).getWorkInfosForUniqueWorkFlow(classifier.tag(profile))
                .collect { infos ->
                    if (profile != activeProfileId || repository !== libraryRepository) return@collect
                    val work = infos.firstOrNull { it.state == WorkInfo.State.RUNNING }
                        ?: infos.lastOrNull { !it.state.isFinished } ?: infos.lastOrNull()
                    val progress = work?.progress ?: androidx.work.Data.EMPTY
                    _uiState.update { it.copy(historyMusicScan = com.futo.platformplayer.compose.ui.HistoryMusicScanUiState(
                        isRunning = work?.state == WorkInfo.State.RUNNING,
                        completed = progress.getInt(classifier.COMPLETED, 0),
                        total = progress.getInt(classifier.TOTAL, 0),
                    )) }
                    val checkpoint = Triple(work?.id, progress.getLong(classifier.PERSISTED, 0L), work?.state?.isFinished == true)
                    if (checkpoint == lastLibraryCheckpoint) return@collect
                    lastLibraryCheckpoint = checkpoint
                    while (ForegroundWorkBudget.shouldYield()) delay(250L)
                    val snapshot = withContext(Dispatchers.IO) {
                        repository.snapshot()
                    }
                    if (profile == activeProfileId && repository === libraryRepository) {
                        applyLibrarySnapshot(snapshot)
                    }
                }
        }
    }

    fun removeVideosFromHistory(videoIds: List<String>) {
        tryLibraryMutation { libraryRepository.removeFromHistory(videoIds) } ?: return
        reloadLibrary()
    }

    fun setWatchProgress(videoId: String, progress: Float) {
        if (_uiState.value.privateSessionEnabled) return
        val normalizedProgress = com.futo.platformplayer.compose.data.normalizedLibraryProgress(progress)
        _uiState.update { state ->
            if (state.privateSessionEnabled) state else {
                updateVideoEverywhere(state, videoId) {
                    if (it.watchProgress == normalizedProgress) it
                    else it.copy(watchProgress = normalizedProgress)
                }
            }
        }

        // History can contain hundreds or thousands of entries. SharedPreferencesLibraryRepository
        // stores it as one JSON document, so parsing and serialising it from this method used to
        // stop the main thread every five seconds during playback. recordHistory() has already
        // ensured that the item exists; persist only the changed fraction, off the playback/UI
        // path, and collapse rapid seek updates into one write.
        val repositoryAtScheduleTime = libraryRepository
        watchProgressWriteJob?.cancel()
        watchProgressWriteJob = viewModelScope.launch(Dispatchers.IO) {
            delay(WATCH_PROGRESS_WRITE_DEBOUNCE_MS)
            tryLibraryMutation { repositoryAtScheduleTime.setWatchProgress(videoId, normalizedProgress) }
        }
    }

    fun setSourceEnabled(sourceId: String, enabled: Boolean) {
        if (profileRepository.boundSourceId(activeProfileId) != null) return
        val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        if (source.availability == SourceAvailability.MissingPlugin) return

        sourceRepository.setEnabled(sourceId, enabled)
        enabledSourceIds = if (enabled) enabledSourceIds + sourceId else enabledSourceIds - sourceId
        val visibleContent = visibleContentForSources(
            videos = content.videos,
            channels = content.channels,
            playlists = content.playlists,
            enabledSourceIds = enabledSourceIds,
        )
        val shouldClosePlayback = _uiState.value.playback.currentVideoId?.let { currentId ->
            !enabled && findVideo(currentId)?.sourceId == sourceId
        } ?: false
        _uiState.update { state ->
            state.copy(
                videos = visibleContent.videos,
                channels = visibleKnownChannels(),
                sources = state.sources.map {
                    if (it.id == sourceId) it.copy(isEnabled = enabled) else it
                },
            )
        }
        if (shouldClosePlayback) engine.closePlayback()
        _uiState.value.search.let { search ->
            search.query.takeIf(String::isNotBlank)?.let { query ->
                if (search.hasSearched) submitSearch(query) else setSearchQuery(query)
            }
        }
        homeFeedCache.clear()
        youtubeChartPages.clear()
        invalidateFollowingFeed()
        refreshHome()
    }

    fun installSource(configUrl: String) {
        val bound = profileRepository.boundSourceId(activeProfileId)
        if (bound != null && _uiState.value.sources.none { it.id == bound && it.pluginConfigUrl == configUrl }) {
            _uiState.update { it.copy(sourceOperationMessage = text(R.string.source_profile_locked)) }
            return
        }
        if (_uiState.value.sourceOperationInProgress) return
        _uiState.update {
            it.copy(
                sourceOperationInProgress = true,
                sourceOperationMessage = text(R.string.installing_source),
            )
        }
        viewModelScope.launch {
            try {
                completeSourceInstallation(engine.installSource(configUrl), announce = true)
            } catch (error: GrayjaySignatureMismatchException) {
                val plugin = error.plugin
                _uiState.update {
                    it.copy(
                        sourceOperationInProgress = false,
                        sourceOperationMessage = null,
                        sourceTrustRequest = SourceTrustRequestUiModel(
                            token = plugin.token,
                            pluginName = plugin.pluginName,
                            publisher = plugin.publisher,
                            publisherUrl = plugin.publisherUrl,
                            configUrl = plugin.configUrl,
                            publicKeyFingerprint = plugin.publicKeyFingerprint,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update {
                    it.copy(
                        sourceOperationInProgress = false,
                        sourceOperationMessage = friendlyError(error, R.string.source_install_failed),
                    )
                }
            }
        }
    }

    fun installSourceFromQr(content: String) {
        val pluginUrl = pluginUrlFromQrContent(content)
        if (pluginUrl == null) {
            _uiState.update { it.copy(sourceOperationMessage = text(R.string.invalid_source_qr)) }
        } else {
            installSource(pluginUrl)
        }
    }

    fun trustUnverifiedSource() {
        val request = _uiState.value.sourceTrustRequest ?: return
        if (_uiState.value.sourceOperationInProgress) return
        _uiState.update {
            it.copy(
                sourceOperationInProgress = true,
                sourceOperationMessage = text(R.string.installing_trusted_source),
            )
        }
        viewModelScope.launch {
            try {
                completeSourceInstallation(engine.trustInstallSource(request.token), announce = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                _uiState.update {
                    it.copy(
                        sourceOperationInProgress = false,
                        sourceTrustRequest = null,
                        sourceOperationMessage = friendlyError(error, R.string.trusted_source_install_failed),
                    )
                }
            }
        }
    }

    fun rejectUnverifiedSource() {
        val request = _uiState.value.sourceTrustRequest ?: return
        engine.discardUntrustedSource(request.token)
        _uiState.update {
            it.copy(
                sourceTrustRequest = null,
                sourceOperationInProgress = false,
                sourceOperationMessage = text(R.string.source_not_installed, request.pluginName),
            )
        }
    }

    fun refreshSource(sourceId: String) {
        val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        if (source.pluginConfigUrl.isBlank()) return
        installSource(source.pluginConfigUrl)
    }

    fun clearSourceCache(sourceId: String) {
        val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        clearNavigationContentCaches()
        engine.clearSourceCache(sourceId)
        _uiState.update {
            it.copy(sourceOperationMessage = text(R.string.source_cache_cleared, source.name))
        }
    }

    fun rebuildContentCaches() {
        if (_uiState.value.rebuildingCaches) return
        val profile = activeProfileId
        val store = channelArtworkStore
        _uiState.update { it.copy(rebuildingCaches = true) }
        viewModelScope.launch {
            try {
                channelArtworkJobs.values.toList().forEach(Job::cancel)
                channelArtworkJobs.clear()
                channelArtworkChecks.clear()
                channelArtworkRepairs.clear()
                channelJob?.cancel(); channelPagingJob?.cancel(); channelSearchJob?.cancel(); channelSearchPagingJob?.cancel()
                com.bumptech.glide.Glide.get(getApplication<Application>()).clearMemory()
                withContext(Dispatchers.IO) {
                    com.bumptech.glide.Glide.get(getApplication<Application>()).clearDiskCache()
                    com.futo.platformplayer.compose.images.ArtworkCache.get(getApplication()).invalidate()
                    store.clear()
                    engine.invalidateContentCaches()
                }
                if (profile != activeProfileId) return@launch
                _uiState.update { it.copy(channelDetail = ChannelDetailUiState(), remotePlaylistDetail = RemotePlaylistDetailUiState()) }
                invalidateBackendDependentContent()
                com.futo.platformplayer.compose.jobs.notifyJobFinished(getApplication(), R.string.rebuild_content_caches)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.w("GrayjayViewModel", "Content cache rebuild failed.", error)
                Toast.makeText(getApplication(), friendlyError(error, R.string.home_feed_refresh_failed), Toast.LENGTH_LONG).show()
            } finally {
                _uiState.update { it.copy(rebuildingCaches = false) }
            }
        }
    }

    private fun cacheChannelArtwork(channel: ChannelUiModel) {
        // Empty extraction is not a successful refresh: allow the bounded retry to run again.
        if (channel.thumbnailUrl.isBlank()) return
        val now = System.currentTimeMillis()
        channelArtworkChecks["${channel.sourceId}|${channel.id}"] = now
        val store = channelArtworkStore
        viewModelScope.launch(Dispatchers.IO) { store.save(channel, now) }
    }

    fun hydrateChannelArtwork(videoId: String, failedUrl: String? = null) {
        if (!appIsForeground || _uiState.value.rebuildingCaches) return
        val video = findVideo(videoId) ?: return
        val channel = channelForVideo(video)
        if (!channel.id.startsWith("http") || channel.sourceId !in enabledSourceIds) {
            if (video.authorThumbnailUrl.isBlank()) hydrateVideoMetadata(videoId)
            return
        }
        val key = "${channel.sourceId}|${channel.id}"
        val now = System.currentTimeMillis()
        val repairing = !failedUrl.isNullOrBlank()
        if (repairing) {
            val previousRepair = channelArtworkRepairs[key]
            if (previousRepair != null && now - previousRepair in 0 until java.util.concurrent.TimeUnit.MINUTES.toMillis(15)) return
        }
        val last = channelArtworkChecks[key] ?: 0L
        if (!repairing && last == 0L && (channel.thumbnailUrl.isNotBlank() || video.authorThumbnailUrl.isNotBlank())) {
            cacheChannelArtwork(channel.copy(thumbnailUrl = channel.thumbnailUrl.ifBlank { video.authorThumbnailUrl }))
            return
        }
        if ((!repairing && now - last in 0 until java.util.concurrent.TimeUnit.DAYS.toMillis(7)) || channelArtworkJobs[key]?.isActive == true) return
        if (repairing) channelArtworkRepairs[key] = now
        val profile = activeProfileId
        channelArtworkChecks[key] = now - java.util.concurrent.TimeUnit.DAYS.toMillis(7) + java.util.concurrent.TimeUnit.MINUTES.toMillis(15)
        viewModelScope.launchTracked(channelArtworkJobs, key) {
            try {
                val details = channelArtworkSemaphore.withPermit { engine.loadChannel(channel) }
                if (activeProfileId != profile) return@launchTracked
                val resolved = registerRemoteChannel(details.channel)
                // Keep the request's alias too: channel tabs may expose either a handle or an ID.
                if (resolved.thumbnailUrl.isNotBlank()) registerRemoteChannel(channel.copy(thumbnailUrl = resolved.thumbnailUrl))
                cacheChannelArtwork(resolved)
                cacheChannelArtwork(channel.copy(thumbnailUrl = resolved.thumbnailUrl))
                _uiState.update { state ->
                    val shown = state.channelDetail.channel
                    val updated = if (shown != null && shown.id in setOf(channel.id, resolved.id) && resolved.thumbnailUrl.isNotBlank())
                        shown.copy(thumbnailUrl = resolved.thumbnailUrl) else shown
                    state.copy(channels = visibleKnownChannels(), channelDetail = state.channelDetail.copy(channel = updated))
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error) /* Keep the old artwork until retry. */ }
        }
    }

    fun removeSource(sourceId: String) {
        if (profileRepository.boundSourceId(activeProfileId) == sourceId) return
        val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        if (!source.isCustom) return
        if (_uiState.value.playback.currentVideoId?.let(::findVideo)?.sourceId == sourceId) {
            closePlayback()
        }
        engine.removeSource(sourceId)
        sourceRepository.removeCustomSource(sourceId)
        sourceFilterSelections.remove(sourceId)
        enabledSourceIds -= sourceId
        remoteVideos.entries.removeAll { it.value.sourceId == sourceId }
        remoteChannels.entries.removeAll { it.value.sourceId == sourceId }
        _uiState.update { state ->
            state.copy(
                sources = state.sources.filterNot { it.id == sourceId },
                sourceFilterSelections = sourceFilterSelections.snapshot(),
                channels = state.channels.filterNot { it.sourceId == sourceId },
                search = state.search.copy(
                    videos = state.search.videos.filterNot { it.sourceId == sourceId },
                    channels = state.search.channels.filterNot { it.sourceId == sourceId },
                ),
                sourceOperationMessage = text(R.string.source_removed, source.name),
            )
        }
        homeFeedCache.clear()
        youtubeChartPages.clear()
        refreshHome()
    }

    fun prepareDatabaseImport(uri: Uri, password: String? = null) {
        databaseImportJobs.cancelAndClearJobs()
        pendingDatabaseImportUri = uri
        pendingDatabaseImport = null
        pendingNewPipeImport = null
        val fileName = importDisplayName(uri)
        _uiState.update {
            it.copy(
                databaseImport = DatabaseImportUiState(
                    isBusy = true,
                    fileName = fileName,
                ),
            )
        }
        viewModelScope.launchTracked(databaseImportJobs, "current") {
            try {
                val backup = withContext(Dispatchers.IO) {
                    val bytes = getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.use {
                            it.readImportBytes(
                                maxBytes = MAX_GRAYJAY_IMPORT_BYTES,
                                tooLargeMessage = "The selected backup is larger than 128 MB.",
                            )
                        }
                        ?: error(text(R.string.backup_open_failed))
                    val importContext = currentCoroutineContext()
                    LegacyGrayjayBackupParser.parse(bytes, password) { importContext.ensureActive() }
                }
                pendingDatabaseImport = backup
                _uiState.update {
                    it.copy(
                        databaseImport = DatabaseImportUiState(
                            preview = DatabaseImportPreviewUiModel(
                                fileName = fileName,
                                sourceCount = backup.pluginConfigUrls.size,
                                pluginSettingsCount = backup.pluginSettings.size,
                                subscriptionCount = backup.subscriptionUrls.size,
                                watchLaterCount = backup.watchLaterUrls.size,
                                playlistCount = backup.playlists.size,
                                historyCount = backup.history.size,
                                hasLegacySettings = backup.hasSettings,
                            ),
                            fileName = fileName,
                        ),
                    )
                }
            } catch (error: LegacyBackupPasswordRequiredException) {
                currentCoroutineContext().ensureActive()
                _uiState.update {
                    it.copy(
                        databaseImport = DatabaseImportUiState(
                            passwordRequired = true,
                            fileName = fileName,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                _uiState.update {
                    it.copy(
                        databaseImport = DatabaseImportUiState(
                            fileName = fileName,
                            passwordRequired = password != null,
                            errorMessage = localizedBackupError(error),
                        ),
                    )
                }
            }
        }
    }

    fun prepareNewPipeImport(uri: Uri) {
        databaseImportJobs.cancelAndClearJobs()
        pendingDatabaseImportUri = null
        pendingDatabaseImport = null
        pendingNewPipeImport = null
        val fileName = importDisplayName(uri)
        _uiState.update {
            it.copy(
                databaseImport = DatabaseImportUiState(
                    isBusy = true,
                    fileName = fileName,
                    format = DatabaseImportFormat.NewPipe,
                ),
            )
        }
        viewModelScope.launchTracked(databaseImportJobs, "current") {
            try {
                val backup = withContext(Dispatchers.IO) {
                    val context = currentCoroutineContext()
                    getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.use {
                            NewPipeBackupParser.parse(it, getApplication<Application>().cacheDir) {
                                context.ensureActive()
                            }
                        }
                        ?: error(text(R.string.backup_open_failed))
                }
                pendingNewPipeImport = backup
                _uiState.update {
                    it.copy(
                        databaseImport = DatabaseImportUiState(
                            preview = DatabaseImportPreviewUiModel(
                                fileName = fileName,
                                sourceCount = 0,
                                pluginSettingsCount = 0,
                                subscriptionCount = backup.subscriptions.size,
                                watchLaterCount = 0,
                                playlistCount = backup.playlists.size,
                                historyCount = backup.history.size,
                                hasLegacySettings = false,
                                format = DatabaseImportFormat.NewPipe,
                            ),
                            fileName = fileName,
                            format = DatabaseImportFormat.NewPipe,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                _uiState.update {
                    it.copy(
                        databaseImport = DatabaseImportUiState(
                            fileName = fileName,
                            errorMessage = localizedNewPipeError(error),
                            format = DatabaseImportFormat.NewPipe,
                        ),
                    )
                }
            }
        }
    }

    fun retryDatabaseImport(password: String) {
        pendingDatabaseImportUri?.let { prepareDatabaseImport(it, password) }
    }

    fun dismissDatabaseImport() {
        databaseImportJobs.cancelAndClearJobs()
        pendingDatabaseImport = null
        pendingNewPipeImport = null
        pendingDatabaseImportUri = null
        _uiState.update { it.copy(databaseImport = DatabaseImportUiState()) }
    }

    fun confirmDatabaseImport(selection: DatabaseImportSelection) {
        if (_uiState.value.databaseImport.isBusy) return
        pendingNewPipeImport?.let { backup ->
            confirmNewPipeImport(backup, selection)
            return
        }
        val backup = pendingDatabaseImport ?: return
        _uiState.update {
            it.copy(databaseImport = it.databaseImport.copy(isBusy = true, errorMessage = null))
        }
        viewModelScope.launchTracked(databaseImportJobs, "current") {
            val repository = libraryRepository
            val importPreferences = preferences
            val warnings = mutableListOf<String>()
            try {
                if (selection.importSources) {
                    backup.pluginConfigUrls.forEach { (pluginId, configUrl) ->
                        currentCoroutineContext().ensureActive()
                        val existing = _uiState.value.sources.firstOrNull { it.engineId == pluginId }
                        if (existing != null) {
                            if (!existing.isEnabled) setSourceEnabled(existing.id, true)
                        } else {
                            runCatching { installSourceForImport(configUrl) }
                                .onFailure { error ->
                                    if (error is CancellationException) throw error
                                    if (error is GrayjaySignatureMismatchException) {
                                        engine.discardUntrustedSource(error.plugin.token)
                                    }
                                    warnings += text(
                                        R.string.source_warning,
                                        pluginId,
                                        friendlyError(error, R.string.source_install_failed),
                                    )
                                }
                        }
                    }
                }
                if (selection.importPluginSettings) {
                    withContext(Dispatchers.IO) {
                        backup.pluginSettings.forEach { (id, settings) ->
                            currentCoroutineContext().ensureActive()
                            engine.setPluginSettings(id, settings)
                        }
                    }
                }

                val (importedVideos, parsedPlaylists) = withContext(Dispatchers.Default) {
                    backup.buildImportLibrary(
                        includeWatchLater = selection.importWatchLater,
                        includePlaylists = selection.importPlaylists,
                        includeHistory = selection.importHistory,
                        importedDescription = text(R.string.imported_from_grayjay),
                    )
                }
                val remappedVideos = importedVideos.map(::remapImportedVideo)
                val importedPlaylists = parsedPlaylists.map { playlist ->
                    playlist.copy(
                        title = playlist.title.takeUnless { it == "Imported playlist" }
                            ?: text(R.string.imported_playlist),
                    )
                }

                val importedChannels = if (selection.importSubscriptions) {
                    backup.subscriptionUrls.map { url ->
                        backup.cachedChannels[url] ?: ChannelUiModel(
                            id = url,
                            name = url.substringAfter("://").substringBefore('/').ifBlank {
                                text(R.string.imported_creator)
                            },
                            sourceId = inferImportedSourceId(url),
                            source = "",
                            unreadCount = 0,
                            followerCount = text(R.string.creator),
                            description = text(R.string.imported_from_grayjay),
                        )
                    }.map(::remapImportedChannel).distinctBy(ChannelUiModel::id)
                } else {
                    emptyList()
                }
                val snapshot = withContext(Dispatchers.IO) {
                    repository.mergeImportedData(remappedVideos, importedPlaylists)
                    importPreferences.mergeImportedSubscriptions(importedChannels)
                    repository.snapshot()
                }
                importedChannels.forEach { remoteChannels[it.id] = it }
                followedCreatorIds = preferences.followedCreatorIds()
                applyLibrarySnapshot(snapshot)
                allVideos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    state.copy(
                        channels = visibleKnownChannels(),
                        followedCreatorIds = followedCreatorIds,
                        databaseImport = DatabaseImportUiState(
                            resultMessage = buildString {
                                append(
                                    text(
                                        R.string.import_summary,
                                        remappedVideos.size,
                                        importedPlaylists.size,
                                        importedChannels.size,
                                    ),
                                )
                                if (warnings.isNotEmpty()) {
                                    append(". ")
                                    append(
                                        quantityText(
                                            R.plurals.source_warnings,
                                            warnings.size,
                                            warnings.size,
                                        ),
                                    )
                                }
                            },
                        ),
                    )
                }
                pendingDatabaseImport = null
                pendingDatabaseImportUri = null
                homeFeedCache.clear()
                youtubeChartPages.clear()
                refreshHome()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                _uiState.update {
                    it.copy(
                        databaseImport = it.databaseImport.copy(
                            isBusy = false,
                            errorMessage = friendlyError(error, R.string.database_import_failed),
                        ),
                    )
                }
            }
        }
    }

    private fun confirmNewPipeImport(
        backup: NewPipeBackup,
        selection: DatabaseImportSelection,
    ) {
        _uiState.update {
            it.copy(databaseImport = it.databaseImport.copy(isBusy = true, errorMessage = null))
        }
        viewModelScope.launchTracked(databaseImportJobs, "current") {
            val repository = libraryRepository
            val importPreferences = preferences
            try {
                val (importedVideos, parsedPlaylists) = withContext(Dispatchers.Default) {
                    backup.buildImportLibrary(
                        includePlaylists = selection.importPlaylists,
                        includeHistory = selection.importHistory,
                        importedDescription = text(R.string.imported_from_newpipe),
                    )
                }
                val remappedVideos = importedVideos.map(::remapImportedVideo)
                val importedPlaylists = parsedPlaylists.map { playlist ->
                    playlist.copy(
                        title = playlist.title.takeUnless { it == "Imported playlist" }
                            ?: text(R.string.imported_playlist),
                    )
                }

                val importedChannels = if (selection.importSubscriptions) {
                    backup.subscriptionChannels(text(R.string.imported_from_newpipe))
                        .map(::remapImportedChannel)
                        .distinctBy(ChannelUiModel::id)
                } else {
                    emptyList()
                }
                val snapshot = withContext(Dispatchers.IO) {
                    repository.mergeImportedData(remappedVideos, importedPlaylists)
                    importPreferences.mergeImportedSubscriptions(importedChannels)
                    repository.snapshot()
                }
                importedChannels.forEach { remoteChannels[it.id] = it }
                followedCreatorIds = preferences.followedCreatorIds()
                applyLibrarySnapshot(snapshot)
                allVideos.forEach(::registerRemoteChannel)
                _uiState.update { state ->
                    state.copy(
                        channels = visibleKnownChannels(),
                        followedCreatorIds = followedCreatorIds,
                        databaseImport = DatabaseImportUiState(
                            resultMessage = text(
                                R.string.newpipe_import_summary,
                                remappedVideos.size,
                                importedPlaylists.size,
                                importedChannels.size,
                            ),
                            format = DatabaseImportFormat.NewPipe,
                        ),
                    )
                }
                pendingNewPipeImport = null
                homeFeedCache.clear()
                youtubeChartPages.clear()
                refreshHome()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                _uiState.update {
                    it.copy(
                        databaseImport = it.databaseImport.copy(
                            isBusy = false,
                            errorMessage = localizedNewPipeError(error),
                        ),
                    )
                }
            }
        }
    }

    override fun onCleared() {
        resetMetadataHydration()
        historyMusicScanJob?.cancel()
        clearShortsPrefetch()
        mediaExportJobs.cancelAndClearJobs()
        CrashLogStore.setBeforeCrashHook(null)
        com.futo.platformplayer.compose.jobs.RunningJobs.unregister(crashPauseHook)
        com.futo.platformplayer.compose.jobs.GrayjoyActiveJobsService.stop(getApplication())
        sponsorBlockJob?.cancel()
        sponsorBlockPlaybackMonitorJob?.cancel()
        sponsorBlockNoticeJob?.cancel()
        engine.player.removeListener(sponsorSeekListener)
        suppressChromecastHandoff = true
        chromecastManager.release()
        searchJob?.cancel()
        searchPagingJob?.cancel()
        suggestionJob?.cancel()
        detailsJob?.cancel()
        queuePreparation.cancel()
        queueMutations.cancel()
        extrasPagingJobs.cancelAndClearJobs()
        channelJob?.cancel()
        channelPagingJob?.cancel()
        channelSearchJob?.cancel()
        channelSearchPagingJob?.cancel()
        remotePlaylistJob?.cancel()
        remotePlaylistPagingJob?.cancel()
        resumePromptJob?.cancel()
        homeJob?.cancel()
        homePagingJob?.cancel()
        followingFeedJob?.cancel()
        downloadBatchPreparationJobs.cancelAndClearJobs()
        libraryExportJob?.cancel()
        // viewModelScope is cancelled as this method returns, so a newly scheduled debounced write
        // would never run. A final synchronous write here is safe and preserves the last position.
        watchProgressWriteJob?.cancel()
        historyWriteJobs.values.forEach(Job::cancel)
        historyWriteJobs.clear()
        persistCurrentPlaybackProgressImmediately()
        networkMonitor.close()
        engine.release()
        super.onCleared()
    }

    private fun pauseJobsForTermination() {
        downloadQueue.pauseActive(activeProfileId)
        GrayjoyDownloadStore.holdUntilAppRestore(getApplication())
        GrayjoyDownloadStore.pauseIfCreated()
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { pauseJobsOnMain() }
        } else {
            pauseJobsOnMain()
        }
    }

    private fun pauseJobsOnMain() {
        sourceProfileJob?.cancel()
        requestHistoryMusicClassification(emptyList())
        mediaExportJobs.cancelAndClearJobs()
        jobsNeedRestoration = true
        downloadJobs.cancelAndClearJobs()
        downloadBatchPreparationJobs.cancelAndClearJobs()
        downloadQueueRestoreJob?.cancel()
        offlinePlaylistSyncJob?.cancel()
        downloadPreparationStates.replaceAll { _, value ->
            if (value.isActive) value.copy(status = DownloadStatus.Paused) else value
        }
        cancelYoutubeImportJobs()
        libraryExportJob?.cancel()
        databaseImportJobs.cancelAndClearJobs()
        _uiState.update { it.copy(
            backgroundJobsSuspended = true,
            databaseImport = it.databaseImport.copy(isBusy = false),
        ) }
        syncDownloadState()
    }

    private suspend fun installSourceForImport(configUrl: String): SourceUiModel {
        return completeSourceInstallation(engine.installSource(configUrl), announce = false)
    }

    private fun completeSourceInstallation(
        installed: SourceUiModel,
        announce: Boolean,
    ): SourceUiModel {
        val bound = profileRepository.boundSourceId(activeProfileId)
        require(bound == null || installed.id == bound || _uiState.value.sources.any {
            it.id == bound && it.engineId == installed.engineId
        }) { text(R.string.source_profile_locked) }
        clearNavigationContentCaches()
        val current = _uiState.value.sources.firstOrNull {
            it.id == installed.id || it.engineId == installed.engineId
        }
        val source = installed.copy(
            id = current?.id ?: installed.id,
            isCustom = current?.isCustom ?: installed.isCustom,
            isEnabled = true,
            isLocked = bound != null,
            isAuthenticated = engine.isSourceAuthenticated(current?.id ?: installed.id),
            accountName = engine.sourceAccountName(current?.id ?: installed.id),
        )
        if (source.isCustom) sourceRepository.saveCustomSource(source)
        sourceRepository.setEnabled(source.id, true)
        enabledSourceIds += source.id
        engine.registerSources(listOf(source))
        engineSources = (engineSources.filterNot { it.id == source.id } + source)
        val previousSelections = sourceFilterSelections[source.id].orEmpty()
        sourceFilterSelections[source.id] = source.filterGroups.associateTo(mutableMapOf()) { group ->
            val retained = previousSelections[group.id]
                ?.takeIf { value -> group.options.any { it.value == value } }
            group.id to (retained ?: group.defaultValue)
        }
        if (source.filterGroups.isEmpty()) sourceFilterSelections.remove(source.id)
        _uiState.update { state ->
            state.copy(
                sources = state.sources
                    .filterNot { it.id == source.id || it.engineId == source.engineId }
                    .plus(source)
                    .sortedBy { it.name.lowercase() },
                sourceFilterSelections = sourceFilterSelections.snapshot(),
                sourceProfileCatalog = (state.sourceProfileCatalog.filterNot { it.id == source.id } + source),
                sourceOperationInProgress = false,
                sourceTrustRequest = null,
                sourceOperationMessage = if (announce) {
                    text(R.string.source_installed_enabled, source.name)
                } else {
                    state.sourceOperationMessage
                },
            )
        }
        if (announce) {
            homeFeedCache.clear()
            youtubeChartPages.clear()
            refreshHome()
        }
        return source
    }

    private fun remapImportedVideo(video: VideoUiModel): VideoUiModel {
        val sourceUrl = video.contentUrl.ifBlank { video.shareUrl }
        val source = importedSource(video.sourceId, sourceUrl)
        return video.copy(
            sourceId = source?.id ?: inferImportedSourceId(sourceUrl),
            sourceName = source?.name.orEmpty(),
            sourceIconUrl = source?.iconUrl.orEmpty(),
            creator = video.creator.takeUnless { it == "Unknown creator" }
                ?: text(R.string.unknown_creator),
            metadata = when {
                video.metadata == "Imported from Grayjay" -> text(R.string.imported_from_grayjay)
                video.metadata.endsWith(" views") -> text(
                    R.string.views_count_compact,
                    video.metadata.removeSuffix(" views"),
                )
                else -> video.metadata
            },
        )
    }

    private fun remapImportedChannel(channel: ChannelUiModel): ChannelUiModel {
        val source = importedSource(channel.sourceId, channel.id)
        return channel.copy(
            sourceId = source?.id ?: inferImportedSourceId(channel.id),
            source = source?.name.orEmpty().ifBlank { channel.source },
            name = channel.name.takeUnless { it == "Imported creator" }
                ?: text(R.string.imported_creator),
            followerCount = when {
                channel.followerCount == "Creator" -> text(R.string.creator)
                channel.followerCount.endsWith(" followers") -> quantityText(
                    R.plurals.followers_count,
                    2,
                    channel.followerCount.removeSuffix(" followers"),
                )
                else -> channel.followerCount
            },
            description = channel.description.takeUnless { it == "Imported from Grayjay" }
                ?: text(R.string.imported_from_grayjay),
        )
    }

    private fun importedSource(rawSourceId: String, url: String): SourceUiModel? {
        val sources = _uiState.value.sources
        val known = sources.firstOrNull { it.id == rawSourceId || it.engineId == rawSourceId }
        val hint = com.futo.platformplayer.compose.engine.sourceIdHintForUrl(url)
        // Older imports used YouTube as a default even for another provider's URL.
        // Explicit custom sources retain ownership; only that legacy default is repaired.
        if (hint != null && hint != "youtube" && known?.id == "youtube") {
            return sources.firstOrNull { it.id == hint }
        }
        return known ?: sources.firstOrNull { it.id == hint }
    }

    private fun importDisplayName(uri: Uri): String = runCatching {
        getApplication<Application>().contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull().orEmpty().ifBlank { uri.lastPathSegment ?: text(R.string.grayjay_backup) }

    private fun friendlyError(error: Throwable, fallback: Int = R.string.friendly_source_body): String =
        friendlyBackendMessage(getApplication(), error, fallback, music = musicWordsEnabled())

    private fun localizedBackupError(error: Throwable): String {
        val message = error.localizedMessage.orEmpty()
        return when {
            message == "The backup password is incorrect." -> text(R.string.incorrect_backup_password)
            message == "The selected backup is empty." -> text(R.string.backup_empty)
            message == "The selected backup is larger than 128 MB." -> text(R.string.backup_over_128_mb)
            message.startsWith("Unsupported Grayjay automatic backup version:") -> text(
                R.string.unsupported_automatic_backup_version,
                message.substringAfter(':').filter(Char::isDigit).toIntOrNull() ?: 0,
            )
            message == "This newer encrypted Grayjay backup format is not supported by the legacy app either." ->
                text(R.string.newer_encrypted_backup_unsupported)
            message == "The automatic backup header is incomplete." -> text(R.string.backup_header_incomplete)
            message.startsWith("Unsupported legacy encryption version:") -> text(
                R.string.unsupported_encryption_version,
                message.substringAfter(':').filter { it.isDigit() || it == '-' }.toIntOrNull() ?: 0,
            )
            message == "The backup contains too many files." -> text(R.string.backup_too_many_files)
            message == "The backup expands beyond the safe import limit." -> text(R.string.backup_too_large)
            message == "This is not a Grayjay export database." -> text(R.string.not_grayjay_export)
            message == "The decrypted data is not a valid Grayjay export." -> text(R.string.decrypted_data_invalid)
            message.isNotBlank() -> friendlyError(error, R.string.backup_read_failed)
            else -> text(R.string.backup_read_failed)
        }
    }

    private fun localizedNewPipeError(error: Throwable): String {
        return friendlyError(error, R.string.newpipe_import_failed)
    }

    private fun EnginePlaybackState.toUiState(
        fullQueueVideoIds: List<String> = emptyList(),
    ) = PlaybackUiState(
        currentVideoId = currentVideoId,
        queueVideoIds = queueVideoIds,
        fullQueueVideoIds = fullQueueVideoIds.ifEmpty { queueVideoIds },
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        positionMs = positionMs,
        durationMs = durationMs,
        bufferedPercentage = bufferedPercentage,
        playbackSpeed = playbackSpeed,
        captionsEnabled = captionsEnabled,
        availableVideoQualities = availableVideoQualities,
        selectedVideoQuality = selectedVideoQuality,
        currentVideoWidth = currentVideoWidth,
        currentVideoHeight = currentVideoHeight,
        selectedSubtitleLanguage = selectedSubtitleLanguage,
        selectedSubtitleTrackIndex = selectedSubtitleTrackIndex,
        availableAudioLanguages = availableAudioLanguages,
        selectedAudioLanguage = selectedAudioLanguage,
        audioLanguageAutomatic = audioLanguageAutomatic,
        errorMessage = errorMessage,
        audioSpectrum = audioSpectrum,
    )

    private fun PlaybackUiState.withChromecast(cast: ChromecastUiState): PlaybackUiState =
        if (!cast.isConnected) copy(isCasting = false) else copy(
            isCasting = true,
            isPlaying = cast.isPlaying,
            isBuffering = cast.isConnecting,
            positionMs = cast.positionMs,
            durationMs = cast.durationMs.takeIf { it > 0L } ?: durationMs,
            errorMessage = cast.errorMessage,
        )

    private suspend fun loadExtras(video: VideoUiModel) {
        val generation = playbackGeneration
        val profile = activeProfileId
        try {
            val extras = engine.loadExtras(video)
            currentCoroutineContext().ensureActive()
            if (generation != playbackGeneration || profile != activeProfileId || _uiState.value.nowPlaying.video?.id != video.id) return
            autoplayRecommendations = video.id to extras.recommendations
            prepareYoutubeAutoplay(video, extras.recommendations)
            val recommendations = if (!preferences.showRecommendations) {
                emptyList()
            } else {
                extras.recommendations
                    .map { it.withPersistedLibraryState() }
                    .ifEmpty {
                        if (extras.recommendationsAvailable) emptyList()
                        else allVideos.filter { it.id != video.id && it.sourceId == video.sourceId }.take(8)
                    }
            }
            recommendations.forEach { remoteVideos[it.id] = it }
            recommendations.forEach(::registerRemoteChannel)
            _uiState.update { state ->
                if (state.nowPlaying.video?.id != video.id) state else state.copy(
                    channels = visibleKnownChannels(),
                    nowPlaying = state.nowPlaying.copy(
                        isLoadingExtras = false,
                        recommendations = recommendations,
                        comments = extras.comments,
                        recommendationsAvailable = preferences.showRecommendations &&
                            (extras.recommendationsAvailable || recommendations.isNotEmpty()),
                        commentsAvailable = extras.commentsAvailable,
                        recommendationContinuationId = extras.recommendationContinuationId,
                        commentsContinuationId = extras.commentsContinuationId,
                        hasMoreRecommendations = extras.hasMoreRecommendations,
                        hasMoreComments = extras.hasMoreComments,
                        errorMessage = null,
                    ),
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
            _uiState.update { state ->
                if (state.nowPlaying.video?.id != video.id) state else state.copy(
                    nowPlaying = state.nowPlaying.copy(
                        isLoadingExtras = false,
                        errorMessage = friendlyError(error, R.string.more_from_source_load_failed),
                    ),
                )
            }
        }
    }

    fun loadMoreRecommendations() = loadMoreExtras(comments = false)

    fun loadMoreComments() = loadMoreExtras(comments = true)

    fun openCommentReplies(commentId: String) {
        val parent = _uiState.value.nowPlaying.comments.firstOrNull { it.id == commentId }
            ?: return
        if (parent.id.isBlank() || (parent.replyCount ?: 0) <= 0) return
        commentRepliesJob?.cancel()
        val request = commentReplyRequests.next()
        val playbackAtStart = playbackGeneration
        _uiState.update { state ->
            state.copy(
                nowPlaying = state.nowPlaying.copy(
                    commentReplies = CommentRepliesUiState(
                        parent = parent,
                        isVisible = true,
                        isLoading = true,
                    ),
                ),
            )
        }
        commentRepliesJob = viewModelScope.launch {
            try {
                val page = engine.loadCommentReplies(commentId)
                currentCoroutineContext().ensureActive()
                if (!commentReplyRequests.isCurrent(request) || playbackAtStart != playbackGeneration) return@launch
                _uiState.update { state ->
                    val replies = state.nowPlaying.commentReplies
                    if (!replies.isVisible || replies.parent?.id != commentId) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(
                            commentReplies = replies.copy(
                                replies = page.comments,
                                isLoading = false,
                                continuationId = page.continuationId,
                                hasMore = page.hasMore,
                                errorMessage = null,
                            ),
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                if (!commentReplyRequests.isCurrent(request) || playbackAtStart != playbackGeneration) return@launch
                _uiState.update { state ->
                    val replies = state.nowPlaying.commentReplies
                    if (!replies.isVisible || replies.parent?.id != commentId) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(
                            commentReplies = replies.copy(
                                isLoading = false,
                                errorMessage = friendlyError(error, R.string.comment_replies_load_failed),
                            ),
                        ),
                    )
                }
            }
        }
    }

    fun dismissCommentReplies() {
        commentReplyRequests.next()
        commentRepliesJob?.cancel()
        _uiState.update { state ->
            state.copy(
                nowPlaying = state.nowPlaying.copy(
                    commentReplies = CommentRepliesUiState(),
                ),
            )
        }
    }

    fun loadMoreCommentReplies() {
        val current = _uiState.value.nowPlaying.commentReplies
        val parentId = current.parent?.id ?: return
        val continuationId = current.continuationId ?: return
        if (!current.isVisible || !current.hasMore || current.isLoading || current.isLoadingMore) {
            return
        }
        commentRepliesJob?.cancel()
        val request = commentReplyRequests.next()
        val playbackAtStart = playbackGeneration
        _uiState.update { state ->
            state.copy(
                nowPlaying = state.nowPlaying.copy(
                    commentReplies = state.nowPlaying.commentReplies.copy(isLoadingMore = true),
                ),
            )
        }
        commentRepliesJob = viewModelScope.launch {
            try {
                val page = engine.loadMoreComments(continuationId)
                currentCoroutineContext().ensureActive()
                if (!commentReplyRequests.isCurrent(request) || playbackAtStart != playbackGeneration) return@launch
                _uiState.update { state ->
                    val replies = state.nowPlaying.commentReplies
                    if (!replies.isVisible || replies.parent?.id != parentId) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(
                            commentReplies = replies.copy(
                                replies = (replies.replies + page.comments).distinctBy { reply ->
                                    reply.id.ifBlank {
                                        "${reply.author}|${reply.age}|${reply.message}"
                                    }
                                },
                                isLoadingMore = false,
                                continuationId = page.continuationId,
                                hasMore = page.hasMore,
                                errorMessage = null,
                            ),
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                if (!commentReplyRequests.isCurrent(request) || playbackAtStart != playbackGeneration) return@launch
                _uiState.update { state ->
                    val replies = state.nowPlaying.commentReplies
                    if (!replies.isVisible || replies.parent?.id != parentId) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(
                            commentReplies = replies.copy(
                                isLoadingMore = false,
                                errorMessage = friendlyError(error, R.string.comment_replies_load_failed),
                            ),
                        ),
                    )
                }
            }
        }
    }

    private fun loadMoreExtras(comments: Boolean) {
        val current = _uiState.value.nowPlaying
        val videoId = current.video?.id ?: return
        val continuationId = if (comments) {
            current.commentsContinuationId
        } else {
            current.recommendationContinuationId
        } ?: return
        val canLoad = if (comments) {
            current.hasMoreComments && !current.isLoadingMoreComments
        } else {
            current.hasMoreRecommendations && !current.isLoadingMoreRecommendations
        }
        if (!canLoad || current.isLoadingExtras) return
        extrasPagingJobs.remove(comments)?.cancel()
        _uiState.update { state ->
            state.copy(
                nowPlaying = if (comments) {
                    state.nowPlaying.copy(isLoadingMoreComments = true)
                } else {
                    state.nowPlaying.copy(isLoadingMoreRecommendations = true)
                },
            )
        }
        viewModelScope.launchTracked(extrasPagingJobs, comments) {
            try {
                if (comments) {
                    val page = engine.loadMoreComments(continuationId)
                    currentCoroutineContext().ensureActive()
                    _uiState.update { state ->
                        if (state.nowPlaying.video?.id != videoId) state else state.copy(
                            nowPlaying = state.nowPlaying.copy(
                                comments = (state.nowPlaying.comments + page.comments).distinctBy {
                                    "${it.author}|${it.age}|${it.message}"
                                },
                                isLoadingMoreComments = false,
                                commentsContinuationId = page.continuationId,
                                hasMoreComments = page.hasMore,
                            ),
                        )
                    }
                } else {
                    val page = engine.loadMoreRecommendations(continuationId)
                    currentCoroutineContext().ensureActive()
                    val videos = page.videos.map { it.withPersistedLibraryState() }
                    videos.forEach { remoteVideos[it.id] = it }
                    videos.forEach(::registerRemoteChannel)
                    _uiState.update { state ->
                        if (state.nowPlaying.video?.id != videoId) state else state.copy(
                            channels = visibleKnownChannels(),
                            nowPlaying = state.nowPlaying.copy(
                                recommendations = (state.nowPlaying.recommendations + videos)
                                    .distinctBy(VideoUiModel::id),
                                isLoadingMoreRecommendations = false,
                                recommendationContinuationId = page.continuationId,
                                hasMoreRecommendations = page.hasMore,
                            ),
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                currentCoroutineContext().ensureActive()
                _uiState.update { state ->
                    if (state.nowPlaying.video?.id != videoId) state else state.copy(
                        nowPlaying = if (comments) {
                            state.nowPlaying.copy(isLoadingMoreComments = false)
                        } else {
                            state.nowPlaying.copy(isLoadingMoreRecommendations = false)
                        },
                    )
                }
            }
        }
    }

    private fun VideoUiModel.withPersistedLibraryState(savedState: Map<String, VideoUiModel> = savedVideosById): VideoUiModel {
        // allVideos is the in-memory mirror of the active profile's library. The former helper
        // called LibraryRepository.load() here, which reparsed the complete history JSON once per
        // search/home/channel result (80 full parses after a typical subscription refresh) and
        // twice while opening a video.
        val saved = savedState[id] ?: return this
        if (
            isWatchLater == saved.isWatchLater && isDownloaded == saved.isDownloaded &&
            watchProgress == saved.watchProgress && isLiked == saved.isLiked &&
            isAvailable == saved.isAvailable && scheduledStartAtMs == saved.scheduledStartAtMs &&
            lastWatchedAt == saved.lastWatchedAt && historyPlaylistOrigin == saved.historyPlaylistOrigin && playlistNames == saved.playlistNames &&
            (isMusic ?: saved.isMusic) == isMusic
        ) return this
        return copy(
            isWatchLater = saved.isWatchLater,
            isDownloaded = saved.isDownloaded,
            watchProgress = saved.watchProgress,
            isLiked = saved.isLiked,
            isAvailable = saved.isAvailable,
            scheduledStartAtMs = saved.scheduledStartAtMs,
            lastWatchedAt = saved.lastWatchedAt,
            historyPlaylistOrigin = saved.historyPlaylistOrigin,
            playlistNames = saved.playlistNames,
            isMusic = isMusic ?: saved.isMusic,
        )
    }

    private fun VideoUiModel.withPresentationFallback(previous: VideoUiModel?): VideoUiModel {
        if (previous == null) return this
        return copy(
            isMusic = isMusic ?: previous.isMusic,
            thumbnailUrl = thumbnailUrl.ifBlank { previous.thumbnailUrl },
            authorThumbnailUrl = authorThumbnailUrl.ifBlank { previous.authorThumbnailUrl },
            sourceIconUrl = sourceIconUrl.ifBlank { previous.sourceIconUrl },
            duration = duration.ifBlank { previous.duration },
            creator = creator.ifBlank { previous.creator },
            metadata = metadata.ifBlank { previous.metadata },
        )
    }

    /**
     * YouTube's fast Atom subscription feed intentionally has no channel-avatar field. Reuse the
     * already persisted subscription metadata instead of issuing another request per video.
     */
    private fun List<VideoUiModel>.withKnownChannelPresentation(
        extraChannels: List<ChannelUiModel> = emptyList(),
        knownChannelsSnapshot: List<ChannelUiModel>? = null,
    ): List<VideoUiModel> {
        if (isEmpty() || all { it.authorThumbnailUrl.isNotBlank() }) return this
        val knownChannels = (knownChannelsSnapshot?.asSequence() ?: sequenceOf(
            extraChannels.asSequence(),
            remoteChannels.values.asSequence(),
            content.channels.asSequence(),
        ).flatten()).filter { it.thumbnailUrl.isNotBlank() }.distinctBy(ChannelUiModel::id).toList()
        if (knownChannels.isEmpty()) return this

        val byReference = HashMap<String, ChannelUiModel>(knownChannels.size * 2)
        val byName = HashMap<String, ChannelUiModel>(knownChannels.size)
        knownChannels.forEach { channel ->
            creatorReferenceKey(channel.sourceId, channel.id)?.let { key ->
                byReference.putIfAbsent(key, channel)
            }
            channel.name.trim().takeIf(String::isNotEmpty)?.let { name ->
                byName.putIfAbsent(
                    "${channel.sourceId.lowercase(Locale.ROOT)}|${name.lowercase(Locale.ROOT)}",
                    channel,
                )
            }
        }
        return mapIfChanged { video ->
            if (video.authorThumbnailUrl.isNotBlank()) return@mapIfChanged video
            val channel = sequenceOf(video.authorUrl, video.channelId)
                .mapNotNull { creatorReferenceKey(video.sourceId, it) }
                .mapNotNull(byReference::get)
                .firstOrNull()
                ?: byName[
                    "${video.sourceId.lowercase(Locale.ROOT)}|" +
                        video.creator.trim().lowercase(Locale.ROOT)
                ]
            channel?.thumbnailUrl?.takeIf(String::isNotBlank)?.let { thumbnail ->
                video.copy(authorThumbnailUrl = thumbnail)
            } ?: video
        }
    }

    private fun creatorReferenceKey(sourceId: String, rawReference: String): String? {
        val reference = rawReference.trim().trimEnd('/').takeIf(String::isNotEmpty) ?: return null
        val source = sourceId.lowercase(Locale.ROOT)
        val parsed = runCatching { Uri.parse(reference) }.getOrNull()
        val host = parsed?.host?.lowercase(Locale.ROOT)
        if (!host.isNullOrBlank()) {
            val path = parsed.path.orEmpty().trimEnd('/')
            val segments = parsed.pathSegments
            val channelIndex = segments.indexOf("channel")
            if (channelIndex >= 0 && channelIndex < segments.lastIndex) {
                return "$source|channel:${segments[channelIndex + 1]}"
            }
            return "$source|$host$path"
        }
        return "$source|$reference"
    }

    private suspend fun resolveForPlayback(
        video: VideoUiModel,
        profileId: String,
        priority: EngineResolvePriority = EngineResolvePriority.UserPlayback,
    ): VideoUiModel {
        val persisted = video.withPersistedLibraryState()
        if (persisted.isDownloaded && !downloadStore.isInitialized()) {
            downloadStore.awaitInitialized()
        }
        downloadStore.playbackDescriptorFor(profileId, persisted)?.let { return it }
        if (shortsPrefetchDelegate.isInitialized() && profileId == activeProfileId) {
            shortsPrefetch.playback(shortsPrefetchContext(), video.id)?.let { return it.withPersistedLibraryState() }
        }

        // Grayjay only promotes a download to VideoLocal after every selected source has
        // completed and validated. If this record is failed/incomplete (or the old persisted
        // flag is stale), discard its signed URLs and resolve an ordinary online source.
        val resolveInput = if (shortsPrefetchDelegate.isInitialized() && shortsPrefetch.contains(shortsPrefetchContext(), video.id)) {
            video.onlinePlaybackInput()
        } else if (
            persisted.isDownloaded || downloadStore.hasDownloadRecord(profileId, persisted.id)
        ) {
            video.copy(
                playbackFromDownload = false,
                playbackAudioOnly = false,
                playbackCacheNamespace = "",
                audioCacheNamespace = "",
                playbackStreamKeys = emptyList(),
                audioStreamKeys = emptyList(),
                playbackUrl = "",
                playbackMimeType = "",
                playbackManifest = "",
                audioUrl = "",
                audioRequestHeaders = emptyMap(),
                audioDataSourceFactory = null,
                playbackRequestHeaders = emptyMap(),
                playbackDataSourceFactory = null,
                subtitleTracks = emptyList(),
                qualityVariants = emptyList(),
                audioQualityVariants = emptyList(),
            )
        } else {
            video.onlinePlaybackInput()
        }
        val resolved = resolveWithAudioPreferences(resolveInput, priority = priority).withPersistedLibraryState()
        val playable = downloadStore.playbackDescriptorFor(profileId, resolved) ?: resolved
        return if (shortsPrefetchDelegate.isInitialized() && profileId == activeProfileId) {
            shortsPrefetch.rememberPlayed(shortsPrefetchContext(), playable)
        } else playable
    }

    private suspend fun resolveWithAudioPreferences(
        video: VideoUiModel,
        audioLanguageOverride: String? = null,
        priority: EngineResolvePriority = EngineResolvePriority.UserPlayback,
    ): VideoUiModel = engine.resolve(
        video = video,
        preferredAudioLanguage = audioLanguageOverride ?: preferences.preferredAudioLanguage,
        preferOriginalAudio = audioLanguageOverride == null && preferences.preferOriginalAudio,
        priority = priority,
    )

    private fun VideoUiModel.downloadDescriptor(preferredHeight: Int?): VideoUiModel {
        require(!isDrmProtected) { "DRM-protected streams cannot be downloaded." }
        val variant = when {
            qualityVariants.isEmpty() -> null
            playbackUrl.isBlank() && playbackManifest.isBlank() ->
                qualityVariants.maxByOrNull { it.height }
            preferredHeight != null -> qualityVariants
                .filter { it.height <= preferredHeight }
                .maxByOrNull { it.height }
                ?: qualityVariants.minByOrNull { it.height }
            else -> null
        }
        return if (variant == null) {
            copy(
                playbackFromDownload = false,
                playbackAudioOnly = false,
                playbackCacheNamespace = "",
                audioCacheNamespace = "",
                playbackStreamKeys = emptyList(),
                audioStreamKeys = emptyList(),
                subtitleTracks = emptyList(),
                qualityVariants = emptyList(),
                audioQualityVariants = emptyList(),
            )
        } else {
            copy(
                playbackFromDownload = false,
                playbackAudioOnly = false,
                playbackCacheNamespace = "",
                audioCacheNamespace = "",
                playbackStreamKeys = emptyList(),
                audioStreamKeys = emptyList(),
                playbackUrl = variant.playbackUrl,
                playbackMimeType = variant.playbackMimeType,
                playbackManifest = variant.playbackManifest,
                playbackRequestHeaders = variant.playbackRequestHeaders
                    .ifEmpty { playbackRequestHeaders },
                playbackDataSourceFactory = variant.playbackDataSourceFactory,
                subtitleTracks = emptyList(),
                qualityVariants = emptyList(),
                audioQualityVariants = emptyList(),
            )
        }
    }

    private fun syncDownloadState() {
        // DownloadManager publishes on IO; preparation/repair jobs and UI state are main-owned.
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            viewModelScope.launch { syncDownloadState() }
            return
        }
        val managerStates = downloadStore.snapshotsFor(activeProfileId)
        managerStates.values
            .takeIf { appIsForeground }
            .orEmpty()
            .filter { download ->
                download.status == DownloadStatus.Failed &&
                    (download.requiresPluginTransport ||
                        download.preparedAtMs == null ||
                        download.preparedAtMs <= 0L ||
                        System.currentTimeMillis() - download.preparedAtMs >= DOWNLOAD_PREPARATION_TTL_MS)
            }
            .forEach(::scheduleDownloadRepair)
        managerStates.forEach { (videoId, managerState) ->
            val preparationKey = downloadJobKey(
                managerState.profileId,
                videoId,
                managerState.mediaType,
            )
            val preparation = downloadPreparationStates[preparationKey]
            if (
                preparation?.status == DownloadStatus.Preparing &&
                managerState.status == DownloadStatus.Failed
            ) {
                return@forEach
            }
            if (managerState.status != DownloadStatus.Failed || preparation == null) {
                downloadPreparationStates.remove(preparationKey)
            }
        }
        val visibleDownloads = managerStates.toMutableMap().apply {
            downloadPreparationStates.values
                .filter { it.profileId == activeProfileId }
                .forEach { pending ->
                    this[pending.videoId] = this[pending.videoId]?.let { existing ->
                        mergeDownloadSnapshots(existing, pending)
                    } ?: pending
                }
        }
        val activePlaylistDownloads = activePlaylistDownloadBatches(
            descriptors = offlinePlaylistStore.all(activeProfileId),
            downloads = visibleDownloads,
        )
        val automaticPlaylistDownloads = offlinePlaylistStore.all(activeProfileId)
            .mapTo(mutableSetOf()) {
                PlaylistDownloadBatchUiModel(it.playlistId, it.mediaType)
            }
        val batchProgress = if (downloadStore.isInitialized()) {
            downloadBatchProgressStore.update(activeProfileId, visibleDownloads.values, downloadQueue.all(activeProfileId))
        } else _uiState.value.downloadBatchProgress
        val completionGeneration = downloadStore.completionGeneration(activeProfileId)
        _uiState.update { state ->
            val remoteDownloadTypes = if (state.remotePlaylistDetail.isLoadingAll) {
                state.remotePlaylistDetail.activeDownloadMediaTypes
            } else {
                state.remotePlaylistDetail.activeDownloadMediaTypes.filterTo(mutableSetOf()) { type ->
                    state.remotePlaylistDetail.videos
                        .filter(VideoUiModel::supportsOfflineDownload)
                        .any { video ->
                            val download = visibleDownloads[video.id]
                            download?.isComplete(type) != true && type !in download?.failedMediaTypes.orEmpty() &&
                                !(download?.status == DownloadStatus.Failed && download.mediaType == type)
                        }
                }
            }
            if (
                state.downloads == visibleDownloads &&
                state.downloadBatchProgress == batchProgress &&
                state.downloadCompletionGeneration == completionGeneration &&
                state.activePlaylistDownloads == activePlaylistDownloads &&
                state.automaticPlaylistDownloads == automaticPlaylistDownloads &&
                state.remotePlaylistDetail.activeDownloadMediaTypes == remoteDownloadTypes
            ) {
                state
            } else {
                state.copy(
                    downloads = visibleDownloads,
                    downloadBatchProgress = batchProgress,
                    downloadCompletionGeneration = completionGeneration,
                    activePlaylistDownloads = activePlaylistDownloads,
                    automaticPlaylistDownloads = automaticPlaylistDownloads,
                    remotePlaylistDetail = state.remotePlaylistDetail.copy(
                        activeDownloadMediaTypes = remoteDownloadTypes,
                    ),
                )
            }
        }

        if (!downloadStore.isInitialized()) return
        val completedIds = managerStates.values
            .filter(DownloadUiModel::isComplete)
            .mapTo(mutableSetOf(), DownloadUiModel::videoId)
        val managedIds = managerStates.keys
        val signature = completedIds to managedIds
        if (appliedDownloadIndexSignature == signature) return
        appliedDownloadIndexSignature = signature
        val repository = libraryRepository
        val profile = activeProfileId
        downloadLibrarySyncJob?.cancel()
        downloadLibrarySyncJob = viewModelScope.launch {
            try {
                delay(150)
                val snapshot = withContext(Dispatchers.IO) {
                    repository.reconcileDownloads(completedIds)
                    repository.snapshot()
                }
                if (activeProfileId == profile && libraryRepository === repository &&
                    appliedDownloadIndexSignature == signature) {
                    applyLibrarySnapshot(snapshot)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                if (activeProfileId == profile && appliedDownloadIndexSignature == signature) {
                    appliedDownloadIndexSignature = null
                }
                Log.w("GrayjayViewModel", "Could not reconcile downloaded library items.", error)
            }
        }
    }

    private fun scheduleDownloadRepair(download: DownloadUiModel) {
        val repairKey = "${download.profileId}:${download.videoId}:${download.mediaType}"
        if (!autoRepairedDownloadKeys.add(repairKey)) return
        val profileAtStart = activeProfileId
        downloadPreparationStates[
            downloadJobKey(profileAtStart, download.videoId, download.mediaType)
        ] = download.copy(
            status = DownloadStatus.Preparing,
            progress = null,
            errorMessage = null,
            activeMediaTypes = setOf(download.mediaType),
            failedMediaTypes = download.failedMediaTypes - download.mediaType,
        )
        if (profileAtStart == activeProfileId) {
            startDownload(
                videoId = download.videoId,
                mediaType = download.mediaType,
                targetVideoHeight = download.targetVideoHeight,
                targetAudioBitrate = download.targetAudioBitrate,
            )
        }
    }

    private fun recordHistory(video: VideoUiModel) {
        if (_uiState.value.privateSessionEnabled) { historyPlaylistRuns.reset(); return }
        val repositoryAtScheduleTime = libraryRepository
        val profileAtScheduleTime = activeProfileId
        val (watchedAt, origin) = historyPlaylistRuns.record(profileAtScheduleTime,
            _uiState.value.playbackPlaylist, System.currentTimeMillis())
        val recorded = video.copy(historyPlaylistOrigin = origin)
        lastHistoryPlayback = RecordedHistoryPlayback(profileAtScheduleTime, video.id, watchedAt, origin)
        historyWriteJobs.remove(video.id)?.cancel()
        historyWriteJobs[video.id] = viewModelScope.launch(Dispatchers.IO) {
            val writeJob = currentCoroutineContext()[Job]
            val saved = synchronized(repositoryAtScheduleTime.transactionLock) {
                // A cancelled write may already be waiting on an import's monitor. Check after
                // acquiring it so that an old visit cannot overwrite a newer run of the same video.
                if (writeJob?.isActive != true) false else tryLibraryMutation {
                    repositoryAtScheduleTime.recordHistory(recorded, watchedAt = watchedAt)
                    true
                } ?: false
            }
            if (!saved) return@launch
            if (com.futo.platformplayer.compose.background.needsMusicClassification(video)) {
                com.futo.platformplayer.compose.background.HistoryMusicClassifier
                    .schedule(getApplication(), profileAtScheduleTime)
            }
            val snapshot = repositoryAtScheduleTime.snapshot()
            withContext(Dispatchers.Main) {
                if (
                    profileAtScheduleTime == activeProfileId &&
                    repositoryAtScheduleTime === libraryRepository
                ) {
                    applyLibrarySnapshot(snapshot)
                }
            }
        }
    }

    private fun reloadLibrary() {
        applyLibrarySnapshot(libraryRepository.snapshot())
    }

    fun setPlaybackVisualizationVisible(visible: Boolean) {
        playbackVisualizationVisible = visible
        engine.setAudioVisualizationVisible(appIsForeground && visible && !_uiState.value.usesMusicPresentation())
    }

    private fun applyLibrarySnapshot(
        snapshot: com.futo.platformplayer.compose.data.LibrarySnapshot,
    ) {
        if (!librarySnapshots.accept(snapshot.sequence)) return
        val savedVideos = snapshot.videos
        val playlists = snapshot.playlists
        if (savedVideos === allVideos && playlists === _uiState.value.playlists) return
        val missingMusic = savedVideos.asSequence().filter { com.futo.platformplayer.compose.background.needsMusicClassification(it) }
            .map(VideoUiModel::id).filter { it !in scheduledHistoryMusicIds }.toList()
        if (missingMusic.isNotEmpty()) {
            scheduledHistoryMusicIds.addAll(missingMusic)
            val profile = activeProfileId
            viewModelScope.launch(Dispatchers.IO) {
                com.futo.platformplayer.compose.background.HistoryMusicClassifier.schedule(getApplication(), profile)
            }
        }
        allVideos = savedVideos
        val saved = allVideos.associateBy(VideoUiModel::id)
        savedVideosById = saved
        fun merge(video: VideoUiModel): VideoUiModel = saved[video.id]?.let { stored ->
            if (
                video.isWatchLater == stored.isWatchLater &&
                video.isDownloaded == stored.isDownloaded &&
                video.isLiked == stored.isLiked &&
                video.watchProgress == stored.watchProgress &&
                video.lastWatchedAt == stored.lastWatchedAt &&
                video.historyPlaylistOrigin == stored.historyPlaylistOrigin &&
                video.playlistNames == stored.playlistNames &&
                (video.isMusic ?: stored.isMusic) == video.isMusic
            ) video else video.copy(
                isWatchLater = stored.isWatchLater,
                isDownloaded = stored.isDownloaded,
                isLiked = stored.isLiked,
                watchProgress = stored.watchProgress,
                lastWatchedAt = stored.lastWatchedAt,
                historyPlaylistOrigin = stored.historyPlaylistOrigin,
                playlistNames = stored.playlistNames,
                isMusic = video.isMusic ?: stored.isMusic,
            )
        } ?: video
        remoteVideos.replaceAll { _, video -> merge(video) }
        homeFeedCache.replaceAll { _, videos -> videos.mapIfChanged(::merge) }
        _uiState.update { state ->
            state.copy(
                videos = state.videos.mapIfChanged(::merge),
                subscriptionVideos = state.subscriptionVideos.mapIfChanged(::merge),
                followingVideos = state.followingVideos.mapIfChanged(::merge),
                home = state.home.copy(videos = state.home.videos.mapIfChanged(::merge)),
                libraryVideos = allVideos,
                playbackQueueVideos = state.playbackQueueVideos.mapIfChanged(::merge),
                playlists = playlists,
                playbackPlaylist = activePlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
                    ?: state.playbackPlaylist?.takeIf { activePlaylistId == null },
                search = state.search.copy(videos = state.search.videos.mapIfChanged(::merge)),
                channelDetail = state.channelDetail.copy(
                    videos = state.channelDetail.videos.mapIfChanged(::merge),
                    shorts = state.channelDetail.shorts.mapIfChanged(::merge),
                    liveStreams = state.channelDetail.liveStreams.mapIfChanged(::merge),
                    searchVideos = state.channelDetail.searchVideos.mapIfChanged(::merge),
                ),
                remotePlaylistDetail = state.remotePlaylistDetail.copy(
                    videos = state.remotePlaylistDetail.videos.mapIfChanged(::merge),
                ),
                nowPlaying = state.nowPlaying.copy(
                    video = state.nowPlaying.video?.let(::merge),
                    recommendations = state.nowPlaying.recommendations.mapIfChanged(::merge),
                ),
            )
        }
    }

    private fun updateVideoEverywhere(
        state: GrayjayUiState,
        videoId: String,
        transform: (VideoUiModel) -> VideoUiModel,
    ): GrayjayUiState = updateVideosEverywhere(state, setOf(videoId), transform)

    private fun updateVideosEverywhere(
        state: GrayjayUiState,
        videoIds: Set<String>,
        transform: (VideoUiModel) -> VideoUiModel,
    ): GrayjayUiState {
        val previousLibrary = allVideos
        allVideos = allVideos.mapIfChanged { if (it.id in videoIds) transform(it) else it }
        if (allVideos !== previousLibrary) savedVideosById = allVideos.associateBy(VideoUiModel::id)
        videoIds.forEach { id -> remoteVideos[id]?.let { remoteVideos[id] = transform(it) } }
        homeFeedCache.replaceAll { _, videos ->
            videos.mapIfChanged { if (it.id in videoIds) transform(it) else it }
        }
        return state.copy(
            videos = state.videos.mapIfChanged { if (it.id in videoIds) transform(it) else it },
            subscriptionVideos = state.subscriptionVideos.mapIfChanged {
                if (it.id in videoIds) transform(it) else it
            },
            followingVideos = state.followingVideos.mapIfChanged {
                if (it.id in videoIds) transform(it) else it
            },
            home = state.home.copy(
                videos = state.home.videos.mapIfChanged {
                    if (it.id in videoIds) transform(it) else it
                },
            ),
            libraryVideos = state.libraryVideos.mapIfChanged {
                if (it.id in videoIds) transform(it) else it
            },
            playbackQueueVideos = state.playbackQueueVideos.mapIfChanged {
                if (it.id in videoIds) transform(it) else it
            },
            search = state.search.copy(
                videos = state.search.videos.mapIfChanged { if (it.id in videoIds) transform(it) else it },
            ),
            channelDetail = state.channelDetail.copy(
                videos = state.channelDetail.videos.mapIfChanged {
                    if (it.id in videoIds) transform(it) else it
                },
                shorts = state.channelDetail.shorts.mapIfChanged {
                    if (it.id in videoIds) transform(it) else it
                },
                liveStreams = state.channelDetail.liveStreams.mapIfChanged {
                    if (it.id in videoIds) transform(it) else it
                },
                searchVideos = state.channelDetail.searchVideos.mapIfChanged {
                    if (it.id in videoIds) transform(it) else it
                },
            ),
            remotePlaylistDetail = state.remotePlaylistDetail.copy(
                videos = state.remotePlaylistDetail.videos.mapIfChanged {
                    if (it.id in videoIds) transform(it) else it
                },
            ),
            nowPlaying = state.nowPlaying.copy(
                video = state.nowPlaying.video?.let { if (it.id in videoIds) transform(it) else it },
                recommendations = state.nowPlaying.recommendations.mapIfChanged {
                    if (it.id in videoIds) transform(it) else it
                },
            ),
        )
    }

    private fun publishLogicalQueue() {
        val logicalIds = playbackQueueSession?.orderedVideoIds?.toList().orEmpty()
        _uiState.update { state ->
            val ids = logicalIds.ifEmpty { state.playback.queueVideoIds }
            state.copy(
                playbackQueueVideos = ids.mapNotNull(::findVideo),
                temporaryPlaybackQueue = if (state.playbackPlaylist == null && ids.isNotEmpty())
                    com.futo.platformplayer.compose.data.temporaryPlaybackQueue(
                        state.temporaryPlaybackQueue, ids, text(R.string.temporary_queue_title),
                        "temporary-queue:$activeProfileId:$playbackGeneration") else null,
                playback = state.playback.copy(
                    fullQueueVideoIds = ids,
                ),
            )
        }
    }

    private fun VideoUiModel.creatorKey(): String = authorUrl.ifBlank {
        channelId.takeIf(String::isNotBlank)?.let { reference ->
            if (
                sourceId.equals("youtube", ignoreCase = true) &&
                reference.startsWith("UC") &&
                '/' !in reference
            ) {
                "https://www.youtube.com/channel/$reference"
            } else {
                reference
            }
        } ?: "$sourceId:$creator"
    }

    private fun registerRemoteChannel(video: VideoUiModel) {
        val channel = channelForVideo(video)
        // Feed/history snapshots can be older than the independently refreshed channel cache.
        registerRemoteChannel(channel.copy(thumbnailUrl =
            remoteChannels[channel.id]?.thumbnailUrl?.takeIf(String::isNotBlank) ?: channel.thumbnailUrl))
    }

    private fun registerRemoteChannel(channel: ChannelUiModel): ChannelUiModel {
        if (channel.id.isBlank()) return channel
        val previous = remoteChannels[channel.id]
        val merged = if (previous == null) channel else channel.copy(
            thumbnailUrl = channel.thumbnailUrl.ifBlank { previous.thumbnailUrl },
            bannerUrl = channel.bannerUrl.ifBlank { previous.bannerUrl },
            followerCount = channel.followerCount.takeUnless { it.isBlank() || it == text(R.string.creator) }
                ?: previous.followerCount,
            description = channel.description.ifBlank { previous.description },
            links = channel.links.ifEmpty { previous.links },
        )
        remoteChannels[channel.id] = merged
        return merged
    }

    private fun channelForVideo(video: VideoUiModel): ChannelUiModel {
        val sourceName = video.sourceName.ifBlank {
            _uiState.value.sources.firstOrNull { it.id == video.sourceId }?.name
                ?: engineSources.firstOrNull { it.id == video.sourceId }?.name
            ?: video.sourceId.replaceFirstChar(Char::uppercase)
        }
        return ChannelUiModel(
            id = video.creatorKey(),
            name = video.creator,
            sourceId = video.sourceId,
            source = sourceName,
            unreadCount = 0,
            followerCount = video.authorSubscriberCount?.let { count ->
                quantityText(
                    R.plurals.followers_count,
                    count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    formatCompactCount(count),
                )
            } ?: text(R.string.creator),
            description = "",
            thumbnailUrl = video.authorThumbnailUrl,
        )
    }

    private fun visibleKnownChannels(): List<ChannelUiModel> =
        com.futo.platformplayer.compose.ui.mergeKnownChannelArtwork(content.channels, remoteChannels.values)
            .filter { it.sourceId in enabledSourceIds }

    private fun persistCurrentPlaybackProgress() {
        currentPlaybackProgress()?.let { (videoId, progress) ->
            setWatchProgress(videoId, progress)
        }
    }

    @Volatile private var lastLibraryRecoveryNoticeAt = 0L

    private inline fun <T> tryProfileMutation(action: () -> T): T? = try {
        tryLibraryMutation(action)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
        Log.e("GrayjayViewModel", "Could not complete the profile operation", error)
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            Toast.makeText(getApplication(), R.string.profile_operation_failed, Toast.LENGTH_LONG).show()
        }
        null
    }

    private inline fun <T> tryLibraryMutation(action: () -> T): T? = try {
        action()
    } catch (error: com.futo.platformplayer.compose.data.ProfileDataUnavailableException) {
        Log.e("GrayjayViewModel", "Profile changes blocked to preserve unreadable data", error)
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            Toast.makeText(getApplication(), R.string.profile_data_unavailable, Toast.LENGTH_LONG).show()
        }
        null
    } catch (error: com.futo.platformplayer.compose.data.DeletedProfileException) {
        Log.w("GrayjayViewModel", "Discarded a mutation for a deleted profile", error)
        null
    } catch (error: com.futo.platformplayer.compose.data.LibraryDataUnavailableException) {
        Log.e("GrayjayViewModel", "Library write blocked to preserve unreadable data", error)
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastLibraryRecoveryNoticeAt >= 30_000L) {
            lastLibraryRecoveryNoticeAt = now
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(getApplication(), R.string.library_unreadable_write_blocked, Toast.LENGTH_LONG).show()
            }
        }
        null
    } catch (error: com.futo.platformplayer.compose.data.AccountImportRecoveryBlockedException) {
        Log.e("GrayjayViewModel", "Library changes are blocked to preserve import recovery data", error)
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastLibraryRecoveryNoticeAt >= 30_000L) {
            lastLibraryRecoveryNoticeAt = now
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(getApplication(), R.string.library_recovery_write_blocked, Toast.LENGTH_LONG).show()
            }
        }
        null
    }

    private fun persistCurrentPlaybackProgressImmediately() {
        if (_uiState.value.privateSessionEnabled) return
        val (videoId, progress) = currentPlaybackProgress() ?: return
        val currentVideo = _uiState.value.nowPlaying.video?.takeIf { it.id == videoId }
        val recorded = lastHistoryPlayback?.takeIf { it.videoId == videoId && it.profileId == activeProfileId }
        tryLibraryMutation {
            // Flush a possibly unfinished history write without inventing a later visit or origin.
            if (currentVideo != null && recorded != null) libraryRepository.recordHistory(
                currentVideo.copy(historyPlaylistOrigin = recorded.origin), progress, recorded.watchedAt)
            else libraryRepository.setWatchProgress(videoId, progress)
        }
    }

    private fun currentPlaybackProgress(): Pair<String, Float>? {
        val durationMs = engine.player.duration.takeIf { it > 0L } ?: return null
        val videoId = engine.player.currentMediaItem?.mediaId
            ?: engine.playback.value.currentVideoId
            ?: return null
        return videoId to (engine.player.currentPosition.toFloat() / durationMs).coerceIn(0f, 1f)
    }

    private fun applyPlaybackPreferences() {
        engine.setMusicPlaybackMode(_uiState.value.usesMusicPresentation())
        engine.setAudioNormalizationEnabled(preferences.audioNormalizationEnabled)
        applyPlaybackSpeed(_uiState.value.nowPlaying.video)
        engine.setOtherAudioDucking(
            preferences.otherAudioDuckingEnabled,
            preferences.otherAudioDuckVolumePercent,
        )
        engine.setVideoQuality(playbackQuality(getApplication(), preferences.preferredVideoQuality).takeIf { it > 0 })
        if (preferences.stickyCaptionsEnabled && preferences.captionsEnabled) {
            val language = preferences.subtitleLanguage
            if (language == null) engine.setCaptionsEnabled(true)
            else engine.setSubtitleLanguage(language)
        }
    }

    private fun applyPlaybackSpeed(video: VideoUiModel?) {
        val speed = resolvedPlaybackSpeed(
            videoId = video?.id,
            channelId = video?.creatorKey(),
            defaultSpeed = preferences.defaultPlaybackSpeed,
            perChannelEnabled = preferences.perChannelPlaybackSpeedEnabled,
            videoSpeeds = preferences.videoPlaybackSpeeds(),
            channelSpeeds = preferences.channelPlaybackSpeeds(),
        )
        if (chromecastManager.state.value.isConnected) chromecastManager.setPlaybackSpeed(speed)
        else engine.setPlaybackSpeed(speed)
    }

    private fun sponsorBlockRuleFor(video: VideoUiModel): SponsorBlockRule =
        effectiveSponsorBlockRule(
            global = SponsorBlockRule(
                enabled = preferences.sponsorBlockEnabled,
                categories = preferences.sponsorBlockCategories,
            ),
            channelOverride = preferences.channelSponsorBlockOverrides()[video.creatorKey()],
            videoOverride = preferences.videoSponsorBlockOverrides()[video.id],
        )

    private fun requestSponsorBlockSegments(video: VideoUiModel?) {
        _uiState.update { if (it.sponsorBlockManualSegment == null) it else it.copy(sponsorBlockManualSegment = null) }
        sponsorBlockJob?.cancel()
        sponsorBlockPlaybackMonitorJob?.cancel()
        sponsorBlockPlaybackMonitorJob = null
        if (video?.id != sponsorBlockVideoId) {
            sponsorBlockVideoId = video?.id
            manuallyAllowedSponsorSegments.clear()
            manualSponsorSeekPositions.clear()
            lastAutomaticallySkippedSponsorSegment = null
        }
        if (video == null || !video.sourceId.equals("youtube", ignoreCase = true)) {
            _uiState.update { it.copy(nowPlaying = it.nowPlaying.copy(sponsorBlockSegments = emptyList(), sponsorBlockLoading = false)) }
            return
        }
        val rule = sponsorBlockRuleFor(video)
        val remoteId = sequenceOf(video.contentUrl, video.shareUrl, video.id)
            .mapNotNull(::youtubeVideoId)
            .firstOrNull()
        if (!rule.enabled || rule.categories.isEmpty() || remoteId == null) {
            _uiState.update { it.copy(nowPlaying = it.nowPlaying.copy(sponsorBlockSegments = emptyList(), sponsorBlockLoading = false)) }
            return
        }
        _uiState.update { state ->
            if (state.nowPlaying.video?.id != video.id) state else state.copy(
                nowPlaying = state.nowPlaying.copy(sponsorBlockLoading = true, sponsorBlockSegments = emptyList()),
            )
        }
        sponsorBlockJob = viewModelScope.launch(Dispatchers.IO) {
            val segments = try {
                sponsorBlockClient.load(remoteId, rule.categories)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                com.futo.platformplayer.compose.errors.BackendDiagnostics.failure("request", error)
                Log.w("SponsorBlock", "Could not load skip segments.", error)
                emptyList()
            }
            withContext(Dispatchers.Main.immediate) {
                if (_uiState.value.nowPlaying.video?.id != video.id) return@withContext
                segments.filter { segment -> manualSponsorSeekPositions.any(segment::contains) }
                    .forEach { manuallyAllowedSponsorSegments += it.id }
                _uiState.update { state ->
                    if (state.nowPlaying.video?.id != video.id) state else state.copy(
                        nowPlaying = state.nowPlaying.copy(
                            sponsorBlockSegments = segments,
                            sponsorBlockLoading = false,
                        ),
                    )
                }
                if (segments.isNotEmpty() && _uiState.value.nowPlaying.video?.id == video.id) {
                    startSponsorBlockPlaybackMonitor(video.id)
                }
            }
        }
    }

    private fun resetSponsorBlockSession(videoId: String) {
        _uiState.update { if (it.sponsorBlockManualSegment == null) it else it.copy(sponsorBlockManualSegment = null) }
        sponsorBlockJob?.cancel()
        sponsorBlockPlaybackMonitorJob?.cancel()
        sponsorBlockNoticeJob?.cancel()
        sponsorBlockVideoId = videoId
        manuallyAllowedSponsorSegments.clear()
        manualSponsorSeekPositions.clear()
        automaticSponsorSeekTarget = null
        lastAutomaticallySkippedSponsorSegment = null
    }

    private fun startSponsorBlockPlaybackMonitor(videoId: String) {
        sponsorBlockPlaybackMonitorJob?.cancel()
        sponsorBlockPlaybackMonitorJob = viewModelScope.launch {
            while (isActive && _uiState.value.nowPlaying.video?.id == videoId) {
                val cast = chromecastManager.state.value
                if (cast.isConnected) {
                    maybeSkipSponsorSegment(cast.positionMs, cast.durationMs)
                } else if (engine.player.currentMediaItem?.mediaId == videoId) {
                    maybeSkipSponsorSegment(engine.player.currentPosition, engine.player.duration)
                }
                delay(if (cast.isPlaying || engine.player.isPlaying) SPONSORBLOCK_MONITOR_INTERVAL_MS else 1_000L)
            }
        }
    }

    private fun markManualSponsorSeek(targetPositionMs: Long) {
        if (pendingPlaybackVideoId != null) return
        _uiState.update { if (it.sponsorBlockManualSegment == null) it else it.copy(sponsorBlockManualSegment = null) }
        manualSponsorSeekPositions += targetPositionMs
        if (manualSponsorSeekPositions.size > 32) manualSponsorSeekPositions.removeAt(0)
        _uiState.value.nowPlaying.sponsorBlockSegments
            .filter { it.contains(targetPositionMs) }
            .forEach { manuallyAllowedSponsorSegments += it.id }
    }

    private fun maybeSkipSponsorSegment(positionMs: Long, durationMs: Long) {
        val video = _uiState.value.nowPlaying.video ?: return
        if (pendingPlaybackVideoId != null || video.id != sponsorBlockVideoId) return
        _uiState.value.sponsorBlockManualSegment?.let { segment ->
            if (!segment.contains(positionMs)) _uiState.update { it.copy(sponsorBlockManualSegment = null) }
        }
        val cast = chromecastManager.state.value
        if (cast.isConnected) {
            if (!cast.isPlaying) return
        } else if (engine.player.currentMediaItem?.mediaId != video.id || !engine.player.isPlaying) {
            return
        }
        val segments = _uiState.value.nowPlaying.sponsorBlockSegments
        val lastSkipped = lastAutomaticallySkippedSponsorSegment
        if (lastSkipped != null && segments.any { it.id == lastSkipped && it.contains(positionMs) }) {
            return
        }
        val segment = sponsorSegmentToSkip(
            segments = segments,
            positionMs = positionMs,
            durationMs = durationMs,
            manuallyAllowedIds = manuallyAllowedSponsorSegments,
            lastSkippedId = lastAutomaticallySkippedSponsorSegment,
        ) ?: run {
            lastAutomaticallySkippedSponsorSegment = null
            _uiState.update { if (it.sponsorBlockManualSegment == null) it else it.copy(sponsorBlockManualSegment = null) }
            return
        }
        if (!preferences.sponsorBlockAutomaticSkip) {
            _uiState.update { if (it.sponsorBlockManualSegment == segment) it else it.copy(sponsorBlockManualSegment = segment) }
            return
        }
        lastAutomaticallySkippedSponsorSegment = segment.id
        val target = segment.endMs.coerceAtMost(durationMs)
        if (cast.isConnected) chromecastManager.seekTo(target)
        else {
            automaticSponsorSeekTarget = video.id to target
            engine.player.seekTo(target)
        }
        showSponsorBlockSkipNotice(segment.category)
    }

    private fun showSponsorBlockSkipNotice(category: SponsorBlockCategory) {
        if (!preferences.sponsorBlockSkipNoticesEnabled) return
        sponsorBlockNoticeSequence += 1L
        val sequence = sponsorBlockNoticeSequence
        sponsorBlockNoticeJob?.cancel()
        _uiState.update { state ->
            state.copy(
                nowPlaying = state.nowPlaying.copy(
                    sponsorBlockSkipNotice = SponsorBlockSkipNoticeUiModel(category, sequence),
                ),
            )
        }
        sponsorBlockNoticeJob = viewModelScope.launch {
            delay(SPONSORBLOCK_NOTICE_DURATION_MS)
            _uiState.update { state ->
                if (state.nowPlaying.sponsorBlockSkipNotice?.sequence != sequence) state
                else state.copy(
                    nowPlaying = state.nowPlaying.copy(sponsorBlockSkipNotice = null),
                )
            }
        }
    }

    private fun findVideo(videoId: String): VideoUiModel? {
        val state = _uiState.value
        return remoteVideos[videoId]
            ?: state.channelDetail.videos.firstOrNull { it.id == videoId }
            ?: state.channelDetail.shorts.firstOrNull { it.id == videoId }
            ?: state.channelDetail.liveStreams.firstOrNull { it.id == videoId }
            ?: state.remotePlaylistDetail.videos.firstOrNull { it.id == videoId }
            ?: state.search.videos.firstOrNull { it.id == videoId }
            ?: state.home.videos.firstOrNull { it.id == videoId }
            ?: state.subscriptionVideos.firstOrNull { it.id == videoId }
            ?: state.videos.firstOrNull { it.id == videoId }
            ?: savedVideosById[videoId]
            ?: state.libraryVideos.firstOrNull { it.id == videoId }
            ?: state.nowPlaying.video?.takeIf { it.id == videoId }
            ?: state.nowPlaying.recommendations.firstOrNull { it.id == videoId }
    }
}

private fun PcLinkSnapshot.toUiState(): PcLinkUiState {
    val now = System.currentTimeMillis()
    return PcLinkUiState(
        pairedComputers = pairedComputers.map { computer ->
            PairedComputerUiModel(
                id = computer.id,
                name = computer.name,
                lastSeenAtMs = computer.lastSeenAtMs,
                isConnected = now - computer.lastSeenAtMs <= PcLinkProtocol.STATE_STALE_AFTER_MS,
            )
        },
        activePlayback = activePlayback?.let { playback ->
            PcPlaybackUiModel(
                computerId = playback.computerId,
                computerName = playback.computerName,
                isPlaylist = playback.kind == PcMediaKind.Playlist,
                title = playback.title,
                videoTitle = playback.videoTitle,
                isPlaying = playback.isPlaying,
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
                receivedAtMs = playback.receivedAtMs,
            )
        },
        serverAddresses = serverAddresses,
    )
}

private fun sameYoutubeVideo(first: String, second: String): Boolean {
    if (first.isBlank() || second.isBlank()) return false
    val firstId = youtubeVideoId(first)
    val secondId = youtubeVideoId(second)
    return if (firstId != null && secondId != null) firstId == secondId
    else first.trimEnd('/') == second.trimEnd('/')
}

private fun youtubeVideoId(value: String): String? = runCatching {
    val uri = Uri.parse(value)
    val host = uri.host.orEmpty().lowercase()
    when {
        host == "youtu.be" || host.endsWith(".youtu.be") ->
            uri.pathSegments.firstOrNull()
        host == "youtube.com" || host.endsWith(".youtube.com") -> when {
            uri.pathSegments.firstOrNull() in setOf("shorts", "live", "embed") ->
                uri.pathSegments.getOrNull(1)
            else -> uri.getQueryParameter("v")
        }
        else -> null
    }?.takeIf(String::isNotBlank)
}.getOrNull()

internal fun VideoUiModel.resumePositionFraction(): Float? = watchProgress
    .takeIf { progress -> !isLive && progress >= 0.002f && progress < 0.95f }

private fun HomeFeedType.isSubscriptionBased(): Boolean =
    this == HomeFeedType.Subscriptions || this == HomeFeedType.Shorts

internal fun videosForHomeFeed(
    feed: HomeFeedType,
    videos: List<VideoUiModel>,
): List<VideoUiModel> = when (feed) {
    HomeFeedType.Subscriptions -> videos.filterNot { video ->
        video.sourceId.equals("youtube", ignoreCase = true) && video.isShort
    }
    HomeFeedType.Shorts -> videos.filter { video ->
        video.sourceId.equals("youtube", ignoreCase = true) && video.isShort
    }
    HomeFeedType.ForYou -> videos.filter { !it.isLive && it.scheduledStartAtMs <= System.currentTimeMillis() }
    else -> videos
}

internal fun pluginUrlFromQrContent(content: String): String? {
    val value = content.trim()
    if (value.isBlank()) return null
    return when {
        value.startsWith("grayjay://plugin/", ignoreCase = true) ->
            value.takeIf { it.substringAfter("grayjay://plugin/").isNotBlank() }
        value.startsWith("vfuto://", ignoreCase = true) ->
            value.takeIf { it.substringAfter("vfuto://").isNotBlank() }
        value.startsWith("https://", ignoreCase = true) -> value.takeIf {
            runCatching { URI.create(it).host?.isNotBlank() == true }.getOrDefault(false)
        }
        else -> null
    }
}

private fun formatCompactCount(value: Long): String = when {
    value >= 1_000_000_000 -> "%.1f".format(value / 1_000_000_000.0).removeSuffix("0").trimEnd('.', ',') + "B"
    value >= 1_000_000 -> "%.1f".format(value / 1_000_000.0).removeSuffix("0").trimEnd('.', ',') + "M"
    value >= 1_000 -> "%.1f".format(value / 1_000.0).removeSuffix("0").trimEnd('.', ',') + "K"
    else -> value.toString()
}

private fun inferImportedSourceId(url: String): String =
    com.futo.platformplayer.compose.engine.sourceIdHintForUrl(url) ?: "unknown"

internal fun externalContentLabel(url: String): String =
    runCatching {
        Uri.parse(url).lastPathSegment
            ?.let(Uri::decode)
            ?.trim()
            ?.takeIf(String::isNotBlank)
    }.getOrNull() ?: url

private const val DOWNLOAD_PREPARATION_TTL_MS = 15L * 60L * 1_000L
private const val DOWNLOAD_RESOLVE_TIMEOUT_MS = 60_000L
private const val DOWNLOAD_ENQUEUE_TIMEOUT_MS = 60_000L
private const val DOWNLOAD_PREPARATION_RETRY_DELAY_MS = 1_500L
private const val DOWNLOAD_PREPARATION_MAX_ATTEMPTS = 2
private const val STARTUP_BACKGROUND_WORK_DELAY_MS = 750L
private const val PLUGIN_UPDATE_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1_000L
private const val MAX_GRAYJAY_IMPORT_BYTES = 128 * 1024 * 1024

private fun downloadJobKey(
    profileId: String,
    videoId: String,
    mediaType: DownloadMediaType,
): String = "$profileId\u0000$videoId\u0000${mediaType.name}"

private fun downloadJobPrefix(profileId: String, videoId: String): String =
    "$profileId\u0000$videoId\u0000"

internal fun mergeDownloadSnapshots(
    first: DownloadUiModel,
    second: DownloadUiModel,
): DownloadUiModel {
    require(first.profileId == second.profileId && first.videoId == second.videoId)
    val completed = first.completedMediaTypes + second.completedMediaTypes
    val active = first.activeMediaTypes + second.activeMediaTypes
    val failed = (first.failedMediaTypes + second.failedMediaTypes) - active
    val display = when {
        second.status in DOWNLOAD_ACTIVE_UI_STATES -> second
        first.status in DOWNLOAD_ACTIVE_UI_STATES -> first
        second.status == DownloadStatus.Failed -> second
        else -> first
    }
    val status = when {
        display.status in DOWNLOAD_ACTIVE_UI_STATES -> display.status
        failed.isNotEmpty() -> DownloadStatus.Failed
        completed.isNotEmpty() -> DownloadStatus.Completed
        else -> display.status
    }
    return display.copy(
        status = status,
        completedMediaTypes = completed,
        activeMediaTypes = active,
        failedMediaTypes = failed,
    )
}

private val DOWNLOAD_ACTIVE_UI_STATES = setOf(
    DownloadStatus.Preparing,
    DownloadStatus.Queued,
    DownloadStatus.Downloading,
    DownloadStatus.Paused,
    DownloadStatus.Removing,
)

private suspend fun InputStream.readImportBytes(
    maxBytes: Int,
    tooLargeMessage: String,
): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        currentCoroutineContext().ensureActive()
        val read = read(buffer)
        if (read < 0) break
        if (output.size() + read > maxBytes) {
            throw IllegalArgumentException(tooLargeMessage)
        }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}
