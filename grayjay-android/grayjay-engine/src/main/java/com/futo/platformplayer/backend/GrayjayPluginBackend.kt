package com.futo.platformplayer.backend

import android.content.Context
import android.util.AtomicFile
import com.futo.platformplayer.backend.BackendLog as Log
import androidx.media3.datasource.HttpDataSource
import com.futo.platformplayer.api.media.models.contents.IPlatformContent
import com.futo.platformplayer.api.media.models.IPlatformChannelContent
import com.futo.platformplayer.api.media.models.ResultCapabilities
import com.futo.platformplayer.api.media.models.playlists.IPlatformPlaylist
import com.futo.platformplayer.api.media.models.comments.IPlatformComment
import com.futo.platformplayer.api.media.models.playback.IPlaybackTracker
import com.futo.platformplayer.api.media.models.ratings.IRating
import com.futo.platformplayer.api.media.models.ratings.RatingLikeDislikes
import com.futo.platformplayer.api.media.models.ratings.RatingLikes
import com.futo.platformplayer.api.media.models.ratings.RatingScaler
import com.futo.platformplayer.api.media.models.streams.VideoUnMuxedSourceDescriptor
import com.futo.platformplayer.api.media.models.streams.sources.IDashManifestSource
import com.futo.platformplayer.api.media.models.streams.sources.IHLSManifestAudioSource
import com.futo.platformplayer.api.media.models.streams.sources.IHLSManifestSource
import com.futo.platformplayer.api.media.models.streams.sources.IAudioSource
import com.futo.platformplayer.api.media.models.streams.sources.IAudioUrlSource
import com.futo.platformplayer.api.media.models.streams.sources.IVideoSource
import com.futo.platformplayer.api.media.models.streams.sources.IVideoUrlSource
import com.futo.platformplayer.api.media.models.streams.sources.IWidevineSource
import com.futo.platformplayer.api.media.models.video.IPlatformVideo
import com.futo.platformplayer.api.media.models.video.IPlatformVideoDetails
import com.futo.platformplayer.api.media.PlatformMultiClientPool
import com.futo.platformplayer.api.media.IPlatformClient
import com.futo.platformplayer.api.media.structures.IPager
import com.futo.platformplayer.api.media.structures.PlatformContentPager
import com.futo.platformplayer.api.media.platforms.js.JSClient
import com.futo.platformplayer.api.media.platforms.js.SourcePluginConfig
import com.futo.platformplayer.api.media.platforms.js.SourcePluginDescriptor
import com.futo.platformplayer.api.media.platforms.js.internal.JSHttpClient
import com.futo.platformplayer.api.media.platforms.js.models.sources.JSSource
import com.futo.platformplayer.api.media.platforms.js.models.sources.JSDashManifestMergingRawSource
import com.futo.platformplayer.api.media.platforms.js.models.sources.JSDashManifestRawAudioSource
import com.futo.platformplayer.api.media.platforms.js.models.sources.JSDashManifestRawSource
import com.futo.platformplayer.api.media.platforms.js.models.sources.JSAudioUrlRangeSource
import com.futo.platformplayer.api.media.platforms.js.models.sources.JSVideoUrlRangeSource
import com.futo.platformplayer.api.media.platforms.js.models.JSRequestExecutor
import com.futo.platformplayer.api.media.platforms.js.models.JSContent
import com.futo.platformplayer.builders.DashBuilder
import com.futo.platformplayer.engine.exceptions.ScriptLoginRequiredException
import com.futo.platformplayer.states.StateApp
import com.futo.platformplayer.states.StatePlugins
import com.futo.platformplayer.views.video.datasources.JSHttpDataSource
import com.google.gson.JsonParser
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.File
import java.io.StringReader
import java.net.URI
import java.security.MessageDigest
import java.time.OffsetDateTime
import java.time.Duration
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private const val MAX_USER_IMPORT_EMPTY_PAGES = 2
private const val MAX_COMMENT_HANDLES = 2_000
private const val PLUGIN_UPDATE_CONCURRENCY = 4

data class GrayjaySearchItem(
    val id: String,
    val url: String,
    val sourceId: String,
    val pluginId: String,
    val title: String,
    val authorName: String,
    val authorUrl: String,
    val authorThumbnailUrl: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long,
    val viewCount: Long,
    val datetime: OffsetDateTime?,
    val isLive: Boolean,
    val isShort: Boolean = false,
    val playbackTimeSeconds: Long = -1,
    val playbackDate: OffsetDateTime? = null,
)

data class GrayjaySearchChannel(
    val id: String,
    val url: String,
    val sourceId: String,
    val pluginId: String,
    val name: String,
    val thumbnailUrl: String?,
    val subscribers: Long?,
)

data class GrayjayChannelDetails(
    val url: String,
    val name: String,
    val thumbnailUrl: String?,
    val bannerUrl: String?,
    val subscribers: Long,
    val description: String?,
    val links: Map<String, String>,
    val videos: List<GrayjaySearchItem>,
    val continuationId: String? = null,
    val hasMore: Boolean = false,
    val supportsShorts: Boolean = false,
    val supportsPlaylists: Boolean = false,
    val supportsReleases: Boolean = false,
    val liveContentType: String? = null,
    val supportsPopularSort: Boolean = false,
)

data class GrayjayChannelPage(
    val videos: List<GrayjaySearchItem> = emptyList(),
    val playlists: List<GrayjaySearchPlaylist> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

data class GrayjayPlaylistDetails(
    val playlist: GrayjaySearchPlaylist,
    val videos: List<GrayjaySearchItem>,
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

enum class GrayjayUserImportStage {
    Connecting,
    Subscriptions,
    History,
    Playlists,
}

data class GrayjayUserImportSelection(
    val subscriptions: Boolean = true,
    val history: Boolean = true,
    val playlists: Boolean = true,
    val likedVideos: Boolean = true,
    val knownSubscriptionUrls: Set<String> = emptySet(),
    val knownHistoryVideoUrls: Set<String> = emptySet(),
    val knownPlaylistVideoUrls: Map<String, Set<String>> = emptyMap(),
)

data class GrayjayUserImportProgress(
    val stage: GrayjayUserImportStage,
    val completed: Int = 0,
    val total: Int? = null,
    val currentItemCompleted: Int? = null,
)

data class GrayjayUserImportResult(
    val subscriptions: List<GrayjaySearchChannel> = emptyList(),
    val history: List<GrayjaySearchItem> = emptyList(),
    val playlists: List<GrayjayPlaylistDetails> = emptyList(),
    val warnings: List<String> = emptyList(),
)

data class GrayjayChannelRequest(
    val sourceId: String,
    val url: String,
    val name: String = "",
    val thumbnailUrl: String = "",
)

data class GrayjaySearchPlaylist(
    val id: String,
    val url: String,
    val sourceId: String,
    val pluginId: String,
    val title: String,
    val author: String,
    val thumbnailUrl: String?,
    val videoCount: Int,
)

data class GrayjayPluginSearchResult(
    val videos: List<GrayjaySearchItem> = emptyList(),
    val channels: List<GrayjaySearchChannel> = emptyList(),
    val playlists: List<GrayjaySearchPlaylist> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

data class GrayjayVideoPage(
    val videos: List<GrayjaySearchItem> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

enum class GrayjaySearchType { Videos, Creators, Playlists }

enum class GrayjayUrlKind { Video, Channel, Playlist }

data class GrayjayUrlRoute(
    val sourceId: String,
    val pluginId: String,
    val kind: GrayjayUrlKind,
)

class GrayjayScheduledVideoException(
    val scheduledStartAtMs: Long,
) : IllegalStateException("This live event is scheduled for a future time.")

private val YOUTUBE_UPCOMING_REGEX = Regex("\\\"isUpcoming\\\"\\s*:\\s*true")
private val YOUTUBE_START_TIMESTAMP_REGEX =
    Regex("\\\"startTimestamp\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"")

internal fun parseYouTubeScheduledStartMs(html: String): Long? {
    if (!YOUTUBE_UPCOMING_REGEX.containsMatchIn(html)) return null
    val timestamp = YOUTUBE_START_TIMESTAMP_REGEX.find(html)?.groupValues?.getOrNull(1)
        ?: return null
    return runCatching { OffsetDateTime.parse(timestamp).toInstant().toEpochMilli() }.getOrNull()
}

data class GrayjayPlaybackSource(
    val contentUrl: String,
    val shareUrl: String,
    val videoUrl: String,
    val streamType: GrayjayStreamType,
    val audioUrl: String? = null,
    val audioRequestHeaders: Map<String, String> = emptyMap(),
    val audioDataSourceFactory: HttpDataSource.Factory? = null,
    val audioDownloadUrl: String? = null,
    val audioDownloadStreamType: GrayjayStreamType? = null,
    val audioDownloadRawDashManifest: String? = null,
    val audioDownloadRequestHeaders: Map<String, String> = emptyMap(),
    val audioDownloadDataSourceFactory: HttpDataSource.Factory? = null,
    val title: String,
    val author: String,
    val authorUrl: String,
    val authorThumbnailUrl: String? = null,
    val authorSubscribers: Long? = null,
    val description: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long = 0,
    val viewCount: Long = 0,
    val datetime: OffsetDateTime? = null,
    val likeCount: Long? = null,
    val dislikeCount: Long? = null,
    val subtitles: List<GrayjaySubtitleTrack> = emptyList(),
    val requestHeaders: Map<String, String> = emptyMap(),
    val rawDashManifest: String? = null,
    val dataSourceFactory: HttpDataSource.Factory? = null,
    val videoVariants: List<GrayjayVideoVariant> = emptyList(),
    val audioVariants: List<GrayjayAudioVariant> = emptyList(),
    val audioLanguages: List<GrayjayAudioLanguage> = emptyList(),
    val selectedAudioLanguage: String? = null,
    val selectedAudioIsOriginal: Boolean = false,
    val storyboard: GrayjayStoryboard? = null,
    val isDrmProtected: Boolean = false,
    val drmLicenseUri: String? = null,
    val drmLicenseRequestExecutor: JSRequestExecutor? = null,
    val playbackTracker: IPlaybackTracker? = null,
    val isLive: Boolean = false,
    val isAudioOnly: Boolean = false,
    /** The selected video representation already contains its audio track. */
    val videoHasMuxedAudio: Boolean = false,
    val isMusic: Boolean? = null,
)

enum class GrayjayStreamType { Hls, Dash, Progressive }

data class GrayjayVideoVariant(
    val height: Int,
    val videoUrl: String,
    val streamType: GrayjayStreamType,
    val requestHeaders: Map<String, String> = emptyMap(),
    val rawDashManifest: String? = null,
    val dataSourceFactory: HttpDataSource.Factory? = null,
)

data class GrayjayAudioVariant(
    val bitrate: Int,
    val name: String,
    val audioUrl: String,
    val streamType: GrayjayStreamType,
    val language: String? = null,
    val isOriginal: Boolean = false,
    val isPriority: Boolean = false,
    val requestHeaders: Map<String, String> = emptyMap(),
    val rawDashManifest: String? = null,
    val dataSourceFactory: HttpDataSource.Factory? = null,
)

data class GrayjayAudioLanguage(
    val language: String,
    val name: String,
    val isOriginal: Boolean,
)

internal data class AudioSourcePreference(
    val language: String?,
    val isOriginal: Boolean,
    val isPriority: Boolean,
    val bitrate: Int,
)

internal data class VideoSourcePreference(
    val language: String?,
    val isOriginal: Boolean,
    val isPriority: Boolean,
    val height: Int,
    val bitrate: Int,
)

internal fun selectPreferredVideoSourceIndex(
    sources: List<VideoSourcePreference>,
    preferredLanguage: String?,
    preferOriginal: Boolean,
): Int? {
    if (sources.isEmpty()) return null
    var candidates = sources.indices.toList()
    if (preferOriginal && candidates.any { sources[it].isOriginal }) {
        candidates = candidates.filter { sources[it].isOriginal }
    } else {
        val requestedLanguage = preferredLanguage?.takeIf(String::isNotBlank)
        val selectedLanguage = when {
            requestedLanguage != null && candidates.any {
                sources[it].language.matchesAudioLanguage(requestedLanguage)
            } -> requestedLanguage
            candidates.any { sources[it].language.matchesAudioLanguage("en") } -> "en"
            else -> null
        }
        if (selectedLanguage != null) {
            candidates = candidates.filter {
                sources[it].language.matchesAudioLanguage(selectedLanguage)
            }
        }
    }
    if (candidates.any { sources[it].isPriority }) {
        candidates = candidates.filter { sources[it].isPriority }
    }
    return candidates.maxWithOrNull(
        compareBy<Int> { sources[it].height }
            .thenBy { sources[it].bitrate },
    )
}

internal fun selectPreferredAudioSourceIndex(
    sources: List<AudioSourcePreference>,
    preferredLanguage: String?,
    preferOriginal: Boolean,
): Int? {
    if (sources.isEmpty()) return null
    var candidates = sources.indices.toList()
    // An explicit "prefer original" choice is stronger than the plugin's default/priority
    // marker. YouTube can mark an auto-dub as the account-locale default; filtering priority
    // first used to discard the genuine original track before this preference was evaluated.
    if (preferOriginal && candidates.any { sources[it].isOriginal }) {
        candidates = candidates.filter { sources[it].isOriginal }
    }
    if (candidates.any { sources[it].isPriority }) {
        candidates = candidates.filter { sources[it].isPriority }
    }
    val requestedLanguage = preferredLanguage
        ?.takeIf(String::isNotBlank)
        ?.lowercase(Locale.ROOT)
    val selectedLanguage = when {
        requestedLanguage != null && candidates.any {
            sources[it].language.matchesAudioLanguage(requestedLanguage)
        } -> requestedLanguage
        candidates.any { sources[it].language.matchesAudioLanguage("en") } -> "en"
        else -> null
    }
    if (selectedLanguage != null) {
        candidates = candidates.filter {
            sources[it].language.matchesAudioLanguage(selectedLanguage)
        }
    }
    return candidates.maxWithOrNull(
        compareBy<Int> { if (sources[it].isPriority) 1 else 0 }
            .thenBy { if (sources[it].isOriginal) 1 else 0 }
            .thenBy { sources[it].bitrate },
    )
}

private fun String?.matchesAudioLanguage(requestedLanguage: String): Boolean {
    val actual = this?.trim()?.replace('_', '-')?.lowercase(Locale.ROOT).orEmpty()
    val requested = requestedLanguage.trim().replace('_', '-').lowercase(Locale.ROOT)
    return actual == requested ||
        actual.substringBefore('-') == requested.substringBefore('-')
}

data class GrayjaySubtitleTrack(
    val name: String,
    val language: String?,
    val uri: String,
    val mimeType: String,
)

data class GrayjayComment(
    val id: String,
    val author: String,
    val authorThumbnailUrl: String?,
    val message: String,
    val age: String,
    val likeCount: Long?,
    val replyCount: Int?,
)

data class GrayjayContentExtras(
    val recommendations: List<GrayjaySearchItem>,
    val comments: List<GrayjayComment>,
    val recommendationsAvailable: Boolean,
    val commentsAvailable: Boolean,
    val recommendationContinuationId: String? = null,
    val commentsContinuationId: String? = null,
    val hasMoreRecommendations: Boolean = false,
    val hasMoreComments: Boolean = false,
)

data class GrayjayCommentPage(
    val comments: List<GrayjayComment> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

data class GrayjayPluginMetadata(
    val pluginId: String,
    val name: String,
    val description: String,
    val configUrl: String,
    val iconUrl: String,
    val version: Int,
    val warnings: List<String>,
    val filterGroups: List<GrayjayPluginFilterGroup> = emptyList(),
    val imageRequestHeaders: Map<String, String> = emptyMap(),
)

data class GrayjayPluginFilterGroup(
    val id: String,
    val label: String,
    val scopes: Set<String>,
    val defaultValue: String,
    val options: List<GrayjayPluginFilterOption>,
)

data class GrayjayPluginFilterOption(
    val id: String,
    val label: String,
    val value: String,
)

internal fun parseFilterGroups(text: String): List<GrayjayPluginFilterGroup> = runCatching {
    val root = JsonParser.parseString(text).asJsonObject
    if (root.get("version")?.asInt != 1) return@runCatching emptyList()
    val groups = root.getAsJsonArray("filters") ?: return@runCatching emptyList()
    buildList {
        groups.take(12).forEach { groupElement ->
            val group = groupElement.asJsonObject
            val id = group.get("id")?.asString.orEmpty().trim()
            val label = group.get("label")?.asString.orEmpty().trim()
            if (!id.matches(Regex("[A-Za-z0-9_.-]{1,64}")) || label.isBlank()) return@forEach
            val scopes = group.getAsJsonArray("scopes")
                ?.mapNotNull { it.asString.trim().lowercase().takeIf { scope ->
                    scope == "home" || scope == "search"
                } }
                ?.toSet()
                .orEmpty()
            if (scopes.isEmpty()) return@forEach
            val rawOptions = group.getAsJsonArray("options") ?: return@forEach
            val options = rawOptions.take(256).mapNotNull { optionElement ->
                val option = optionElement.asJsonObject
                val optionId = option.get("id")?.asString.orEmpty().trim()
                val optionLabel = option.get("label")?.asString.orEmpty().trim()
                if (
                    optionId.matches(Regex("[A-Za-z0-9_.-]{1,64}")) &&
                    optionLabel.isNotBlank()
                ) {
                    GrayjayPluginFilterOption(
                        id = optionId,
                        label = optionLabel,
                        value = option.get("value")?.asString.orEmpty(),
                    )
                } else {
                    null
                }
            }.distinctBy(GrayjayPluginFilterOption::id)
            if (options.isEmpty()) return@forEach
            val requestedDefault = group.get("default")?.asString.orEmpty()
            add(
                GrayjayPluginFilterGroup(
                    id = id,
                    label = label,
                    scopes = scopes,
                    defaultValue = requestedDefault.takeIf { requested ->
                        options.any { it.value == requested }
                    } ?: options.first().value,
                    options = options,
                ),
            )
        }
    }.distinctBy(GrayjayPluginFilterGroup::id)
}.getOrDefault(emptyList())

internal fun parseImageRequestHeaders(text: String): Map<String, String> = runCatching {
    val headers = JsonParser.parseString(text).asJsonObject.getAsJsonObject("imageRequestHeaders")
        ?: return@runCatching emptyMap()
    headers.entrySet()
        .asSequence()
        .take(16)
        .mapNotNull { (name, value) ->
            val normalizedName = name.trim()
            val normalizedValue = value.asString.trim().take(1_024)
            if (
                normalizedName.matches(Regex("[A-Za-z0-9-]{1,64}")) &&
                normalizedValue.isNotBlank()
            ) normalizedName to normalizedValue else null
        }
        .toMap()
}.getOrDefault(emptyMap())

internal fun cleanPluginDescription(value: String?): String {
    val text = value.orEmpty().trim()
    if (text.isBlank()) return text
    val containsMarkup = Regex("<[/a-zA-Z][^>]*>").containsMatchIn(text) ||
        Regex("&(?:#[0-9]+|#x[0-9a-fA-F]+|[A-Za-z][A-Za-z0-9]+);").containsMatchIn(text)
    if (!containsMarkup) return text
    val document = Jsoup.parseBodyFragment(text)
    document.select("br").after("\\n")
    document.select("li").forEach { item -> item.prepend("• ") }
    document.select("p,div,li,h1,h2,h3,h4,blockquote").forEach { element ->
        element.before("\\n")
        element.after("\\n")
    }
    document.select("a[href]").forEach { link ->
        val href = link.attr("href").trim()
        if (href.isNotBlank() && !link.text().contains(href)) link.after(" ($href)")
    }
    return document.wholeText()
        .replace("\\n", "\n")
        .lineSequence()
        .map(String::trim)
        .fold(mutableListOf<String>()) { lines, line ->
            if (line.isNotBlank() || lines.lastOrNull()?.isNotBlank() == true) lines += line
            lines
        }
        .joinToString("\n")
        .replace(Regex("(?m)(^• [^\n]+)\n{2,}(?=• )"), "$1\n")
        .trim()
}

data class GrayjayPluginUpdateSummary(
    val checked: Int,
    val updatedVersions: Map<String, Int>,
    val failures: Int,
)

data class GrayjayUntrustedPlugin(
    val token: String,
    val pluginId: String,
    val pluginName: String,
    val publisher: String,
    val publisherUrl: String,
    val configUrl: String,
    val publicKeyFingerprint: String,
)

class GrayjaySignatureMismatchException(
    val plugin: GrayjayUntrustedPlugin,
) : SecurityException("Plugin signature validation failed for ${plugin.pluginName}.")

private data class PendingUntrustedPlugin(
    val config: SourcePluginConfig,
    val configText: String,
    val scriptText: String,
)

private enum class PagerContentKind { Videos, Creators, Playlists, Comments }

private data class SourcePagerSession(
    val sourceId: String,
    val pluginId: String,
    val pager: IPager<*>,
    val commentClient: IPlatformClient? = null,
    val emittedKeys: MutableSet<String> = linkedSetOf(),
)

private data class PagerSession(
    val kind: PagerContentKind,
    val sources: List<SourcePagerSession>,
    val newestFirst: Boolean = false,
    val mutex: Mutex = Mutex(),
)

private data class PagerBatch(
    val videos: List<GrayjaySearchItem> = emptyList(),
    val channels: List<GrayjaySearchChannel> = emptyList(),
    val playlists: List<GrayjaySearchPlaylist> = emptyList(),
    val comments: List<GrayjayComment> = emptyList(),
    val continuationId: String? = null,
    val hasMore: Boolean = false,
)

private data class UncommittedSourceBatch(val page: UncommittedPluginPage, val batch: PagerBatch)

private data class SubscriptionLoadOutcome(
    val sourcePager: SourcePagerSession? = null,
    val directVideos: List<GrayjaySearchItem> = emptyList(),
)

private data class CachedStoryboard(
    val storyboard: GrayjayStoryboard,
    val cachedAtMs: Long,
)

private data class CachedVideoDetails(
    val plugin: JSClient,
    val details: IPlatformVideoDetails,
    val cachedAtMs: Long,
)

private data class CommentHandle(
    val comment: IPlatformComment,
    val client: IPlatformClient,
    val sourceId: String,
    val pluginId: String,
)

/**
 * Headless host for Grayjay's existing JSClient/V8 plugin machinery. Only the
 * legacy Fragment/View dependencies are replaced; plugin execution, packages,
 * HTTP bridge, model conversion, paging, and URL resolution are unchanged.
 */
class GrayjayPluginBackend(
    context: Context,
    private val enforcePluginSignatures: Boolean = false,
    private val constrainedResources: Boolean = false,
    private val authenticatedYoutubePlayback: Boolean = false,
) {
    private val appContext = context.applicationContext
    private val client = OkHttpClient.Builder().build()
    private val youtubeReleases by lazy { YoutubeChannelReleasesBackend(client) }
    private val clients = ConcurrentHashMap<String, JSClient>()
    private val sourceAliases = ConcurrentHashMap<String, String>()
    private val pendingUntrustedPlugins = ConcurrentHashMap<String, PendingUntrustedPlugin>()
    private val pagerSessions = BoundedSessionCache<String, PagerSession>(64)
    // JS execution is protected by one lock per client. Running subscription coroutines against
    // the same client therefore remains completely serial. Legacy Grayjay uses a six-client pool
    // for channel refreshes; share that machinery here so independent RSS/channel requests can
    // actually progress concurrently without making the plugin runtime unsafe.
    private val subscriptionClientPool = PlatformMultiClientPool(
        "Compose subscriptions",
        if (constrainedResources) 2 else SUBSCRIPTION_CONCURRENCY,
    )
    // Match StatePlatform's user-critical pool. A plugin call is synchronous once it enters V8,
    // so cancelling its coroutine cannot necessarily stop an in-flight browser/network promise.
    // Keeping two credentialed clients prevents that stale call from blocking the next video for
    // the V8 lock timeout (65 seconds).
    private val mainClientPool = PlatformMultiClientPool(
        "Compose main",
        MAIN_CLIENT_CONCURRENCY,
    )
    // Visible-card hydration must not occupy the clients used for a video the user just tapped.
    private val metadataClientPool = PlatformMultiClientPool(
        "Compose metadata",
        METADATA_CLIENT_CONCURRENCY,
    )
    // Account imports can spend a long time traversing a plugin-owned pager. Keep them off the
    // primary client so a bad continuation cannot block playback, search, or normal navigation.
    // A second slot lets a new import start after a cancelled V8 call that ignored interruption.
    private val accountImportClientPool = PlatformMultiClientPool(
        "Compose account import",
        ACCOUNT_IMPORT_CLIENT_CONCURRENCY,
    )
    private val storyboardCache = BoundedSessionCache<String, CachedStoryboard>(16)
    private val storyboardFailures = BoundedSessionCache<String, Long>(128)
    private val storyboardDurations = BoundedSessionCache<String, Long>(128)
    private val resolvedVideoDetails = BoundedSessionCache<String, CachedVideoDetails>(24)
    private val commentHandles = ConcurrentHashMap<String, CommentHandle>()
    private val loadMutex = Mutex()
    private val clientEpoch = PluginClientEpoch()
    @Volatile
    private var profileId: String = "main"
    @Volatile
    private var preferOriginalVideoTitles: Boolean = true
    @Volatile
    private var videoTitleLanguageTag: String = "en-US"
    private val pluginDirectory = File(appContext.filesDir, "grayjay-js-plugins").apply { mkdirs() }
    private val pluginSettings = appContext.getSharedPreferences(
        "grayjay-js-plugin-settings",
        Context.MODE_PRIVATE,
    )
    private val pluginTrust = appContext.getSharedPreferences(
        "grayjay-js-plugin-trust",
        Context.MODE_PRIVATE,
    )

    init {
        StateApp.instance.attach(appContext)
    }

    fun configureVideoTitleLanguage(preferOriginal: Boolean, languageTag: String) {
        val normalized = languageTag.ifBlank { "en-US" }
        val changed = preferOriginalVideoTitles != preferOriginal ||
            videoTitleLanguageTag != normalized
        preferOriginalVideoTitles = preferOriginal
        videoTitleLanguageTag = normalized
        if (!changed) return

        // Runtime localization is injected when the YouTube script is registered. Drop only
        // that parent client so the next request gets the new language without touching other
        // sources or the active Media3 playback item.
        invalidateRuntimeClient(YOUTUBE_PLUGIN_ID)
    }

    suspend fun search(
        query: String,
        enabledSources: Map<String, PluginEndpoint>,
        type: GrayjaySearchType = GrayjaySearchType.Videos,
        pageSize: Int = 30,
        filtersBySource: Map<String, Map<String, List<String>>> = emptyMap(),
        background: Boolean = false,
    ): GrayjayPluginSearchResult = withContext(Dispatchers.IO) {
        val outcomes = coroutineScope {
            enabledSources.entries.map { (alias, endpoint) ->
                async {
                    runCatching {
                        val parent = getOrLoad(alias, endpoint)
                        val plugin = if (background) metadataClientPool.getClientPooled(parent, METADATA_CLIENT_CONCURRENCY) as JSClient else parent
                        val pager = when (type) {
                            GrayjaySearchType.Videos -> filtersBySource[alias]
                                ?.takeIf(Map<*, *>::isNotEmpty)
                                ?.let { plugin.search(query, filters = it) }
                                ?: plugin.search(query)
                            GrayjaySearchType.Creators -> if (plugin.capabilities.hasChannelSearch) {
                                plugin.searchChannelsAsContent(query)
                            } else null
                            GrayjaySearchType.Playlists -> if (plugin.capabilities.hasSearchPlaylists) {
                                plugin.searchPlaylists(query)
                            } else null
                        }
                        pager?.let { SourcePagerSession(alias, plugin.id, it) }
                    }.onFailure { error ->
                        Log.e(TAG, "Search failed for source $alias (${endpoint.pluginId}).", error)
                    }
                }
            }.awaitAll()
        }
        if (outcomes.isNotEmpty() && outcomes.all { it.isFailure }) {
            throw outcomes.firstNotNullOf { it.exceptionOrNull() }
        }
        val session = PagerSession(
            kind = when (type) {
                GrayjaySearchType.Videos -> PagerContentKind.Videos
                GrayjaySearchType.Creators -> PagerContentKind.Creators
                GrayjaySearchType.Playlists -> PagerContentKind.Playlists
            },
            sources = outcomes.mapNotNull { it.getOrNull() },
        )
        readNewSession(session, pageSize).toSearchResult()
    }

    suspend fun loadMoreSearch(
        continuationId: String,
        pageSize: Int = 30,
    ): GrayjayPluginSearchResult = withContext(Dispatchers.IO) {
        readExistingSession(continuationId, pageSize).toSearchResult()
    }

    /**
     * Migrates sources installed by the first consent-dialog build, which cached
     * the approved bytes but did not yet persist their digest. Only the already
     * cached payload is adopted; future changed bytes still need fresh consent.
     */
    fun rememberPreviouslyApprovedPlugin(pluginId: String) {
        if (pluginTrust.contains(pluginId)) return
        val (configText, scriptText) = cachedPlugin(pluginId) ?: return
        val config = runCatching { SourcePluginConfig.fromJson(configText, "") }.getOrNull() ?: return
        if (
            config.id == pluginId &&
            pluginSignatureState(config.scriptSignature, config.scriptPublicKey) ==
                PluginSignatureState.Signed &&
            !config.validate(scriptText)
        ) {
            trustPluginPayload(pluginId, configText, scriptText)
        }
    }

    private data class LoadedPluginPayload(
        val config: SourcePluginConfig,
        val configText: String,
        val scriptText: String,
    )

    private fun validatePluginPayload(
        endpoint: PluginEndpoint,
        payload: Pair<String, String>,
    ): LoadedPluginPayload {
        val (configText, scriptText) = payload
        val config = SourcePluginConfig.fromJson(configText, endpoint.configUrl)
        require(config.id == endpoint.pluginId) {
            "Plugin ID mismatch for ${config.name}: expected ${endpoint.pluginId}, received ${config.id}."
        }
        if (enforcePluginSignatures) {
            when (pluginSignatureState(config.scriptSignature, config.scriptPublicKey)) {
                PluginSignatureState.Unsigned -> Unit
                PluginSignatureState.Incomplete -> error(
                    "Plugin signature metadata is incomplete for ${config.name}.",
                )
                PluginSignatureState.Signed -> {
                    require(
                        config.validate(scriptText) ||
                            isTrustedPluginPayload(config.id, configText, scriptText),
                    ) { "Plugin signature validation failed for ${config.name}." }
                }
            }
        }
        return LoadedPluginPayload(config, configText, scriptText)
    }

    private fun loadPluginPayload(endpoint: PluginEndpoint): LoadedPluginPayload {
        // Automatic updates populate the cache without starting V8. Pick the newest valid local
        // generation so a newer APK can supersede an old cache, while a freshly downloaded plugin
        // can supersede the embedded fallback. Network is only on the critical path when neither
        // local generation exists.
        val localCandidates = buildList {
            cachedPlugin(endpoint.pluginId)?.let { payload ->
                runCatching { validatePluginPayload(endpoint, payload) }.getOrNull()?.let(::add)
            }
            endpoint.configAssetPath?.let { assetPath ->
                runCatching {
                    validatePluginPayload(endpoint, loadEmbeddedPlugin(assetPath))
                }.getOrNull()?.let(::add)
            }
        }
        localCandidates.maxByOrNull { it.config.version }?.let { return it }

        val downloaded = downloadPlugin(endpoint.configUrl)
        return validatePluginPayload(endpoint, downloaded).also { payload ->
            cachePlugin(payload.config.id, payload.configText, payload.scriptText)
        }
    }

    /**
     * Checks every registered source without initializing a JSClient/V8 runtime. Each payload is
     * downloaded completely, parsed, and ID-checked before an AtomicFile commit. A bad network
     * response therefore leaves the previous cache (and the APK fallback) untouched.
     */
    suspend fun updatePlugins(
        endpoints: Map<String, PluginEndpoint>,
    ): GrayjayPluginUpdateSummary = withContext(Dispatchers.IO) {
        val candidates = endpoints.filterValues { it.configUrl.startsWith("https://", true) }
        val slots = Semaphore(if (constrainedResources) 2 else PLUGIN_UPDATE_CONCURRENCY)
        val outcomes = coroutineScope {
            candidates.map { (alias, endpoint) ->
                async {
                    slots.withPermit {
                        runCatching {
                            val remotePair = downloadPlugin(endpoint.configUrl)
                            val remote = validatePluginPayload(endpoint, remotePair)
                            val cachedPair = cachedPlugin(endpoint.pluginId)
                            val embeddedPair = endpoint.configAssetPath?.let { assetPath ->
                                runCatching { loadEmbeddedPlugin(assetPath) }.getOrNull()
                            }
                            val currentPair = listOfNotNull(cachedPair, embeddedPair)
                                .maxByOrNull { (configText, _) ->
                                    runCatching {
                                        SourcePluginConfig.fromJson(configText).version
                                    }.getOrDefault(Int.MIN_VALUE)
                                }
                            val currentVersion = currentPair?.first?.let { configText ->
                                runCatching { SourcePluginConfig.fromJson(configText).version }
                                    .getOrDefault(Int.MIN_VALUE)
                            } ?: Int.MIN_VALUE
                            require(remote.config.version >= currentVersion) {
                                "Refusing to downgrade ${remote.config.name} from " +
                                    "$currentVersion to ${remote.config.version}."
                            }
                            val changed = cachedPair != remotePair
                            if (changed) {
                                cachePlugin(remote.config.id, remote.configText, remote.scriptText)
                                Log.i(
                                    TAG,
                                    "Updated source $alias from version $currentVersion " +
                                        "to ${remote.config.version}; it will be used on next load.",
                                )
                            }
                            Triple(alias, remote.config.version, changed)
                        }.onFailure { error ->
                            Log.w(TAG, "Could not update source $alias.", error)
                        }
                    }
                }
            }.awaitAll()
        }
        val successful = outcomes.mapNotNull(Result<Triple<String, Int, Boolean>>::getOrNull)
        GrayjayPluginUpdateSummary(
            checked = candidates.size,
            updatedVersions = successful
                .filter { it.third }
                .associate { it.first to it.second },
            failures = outcomes.count { it.isFailure },
        )
    }

    /**
     * Loads a plugin shipped in the APK through the same JSClient path as downloaded plugins.
     * Keeping this in the backend (instead of special-casing station data in Compose) means the
     * source remains a real Grayjay JavaScript plugin with the standard models and capabilities.
     */
    private fun loadEmbeddedPlugin(configAssetPath: String): Pair<String, String> {
        val normalizedConfigPath = configAssetPath.normalizedAssetPath()
        val configText = appContext.assets.open(normalizedConfigPath)
            .bufferedReader()
            .use { it.readText() }
        val config = SourcePluginConfig.fromJson(configText)
        val scriptUrl = config.scriptUrl.trim()
        require(!scriptUrl.contains("://")) {
            "Embedded plugin ${config.name} must use a relative script URL."
        }
        val configDirectory = normalizedConfigPath.substringBeforeLast('/', "")
        val scriptPath = sequenceOf(configDirectory, scriptUrl.removePrefix("./"))
            .filter(String::isNotBlank)
            .joinToString("/")
            .normalizedAssetPath()
        val scriptText = appContext.assets.open(scriptPath)
            .bufferedReader()
            .use { it.readText() }
        return configText to scriptText
    }

    private fun String.normalizedAssetPath(): String {
        val normalized = replace('\\', '/').trimStart('/')
        require(normalized.isNotBlank() && normalized.split('/').none { it == ".." }) {
            "Invalid embedded plugin asset path."
        }
        return normalized
    }

    private fun isTrustedPluginPayload(
        pluginId: String,
        configText: String,
        scriptText: String,
    ): Boolean = pluginTrust.getString(pluginId, null) == pluginPayloadDigest(configText, scriptText)

    private fun trustPluginPayload(pluginId: String, configText: String, scriptText: String) {
        check(
            pluginTrust.edit()
                .putString(pluginId, pluginPayloadDigest(configText, scriptText))
                .commit(),
        ) { "Could not remember the source trust decision." }
    }

    private fun clearPluginTrust(pluginId: String) {
        pluginTrust.edit().remove(pluginId).apply()
    }

    private fun pluginPayloadDigest(configText: String, scriptText: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(configText.toByteArray())
        digest.update(0)
        digest.update(scriptText.toByteArray())
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    companion object {
        private const val TAG = "GrayjayPluginBackend"
        private const val YOUTUBE_PLUGIN_ID = "35ae969a-a7db-11ed-afa1-0242ac120002"
        private const val YOUTUBE_LIKED_PLAYLIST_ID = "LL"
        private const val YOUTUBE_LIKED_PLAYLIST_URL =
            "https://www.youtube.com/playlist?list=$YOUTUBE_LIKED_PLAYLIST_ID"
        private const val MAX_USER_IMPORT_SUBSCRIPTIONS = 5_000
        private const val MAX_USER_IMPORT_PLAYLISTS = 2_000
        private const val MAX_USER_IMPORT_PLAYLIST_VIDEOS = 20_000
        private const val MAX_USER_IMPORT_HISTORY = 20_000
        private const val MAX_USER_IMPORT_PAGES = 2_000
        private const val SUBSCRIPTION_CONCURRENCY = 6
        private const val SUBSCRIPTION_NETWORK_CONCURRENCY = 8
        private const val MAIN_CLIENT_CONCURRENCY = 2
        private const val METADATA_CLIENT_CONCURRENCY = 1
        private const val ACCOUNT_IMPORT_CLIENT_CONCURRENCY = 2
        const val CHANNEL_PLAYLISTS_TYPE = "PLAYLISTS"
        private const val STORYBOARD_CACHE_TTL_MS = 30L * 60L * 1_000L
        private const val STORYBOARD_FAILURE_TTL_MS = 2L * 60L * 1_000L
        private const val VIDEO_DETAILS_CACHE_TTL_MS = 2L * 60L * 1_000L
        private const val STORYBOARD_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "Chrome/130.0.0.0 Mobile Safari/537.36"
        private val YOUTUBE_VIDEO_ID_REGEX = Regex("[A-Za-z0-9_-]{6,32}")
        private val YOUTUBE_CHANNEL_ID_REGEX = Regex("UC[A-Za-z0-9_-]{20,32}")
    }

    suspend fun suggestions(
        query: String,
        enabledSources: Map<String, PluginEndpoint>,
        limit: Int = 12,
    ): List<String> = withContext(Dispatchers.IO) {
        enabledSources.entries.flatMap { (alias, endpoint) ->
            runCatching { getOrLoad(alias, endpoint).searchSuggestions(query).asList() }
                .getOrDefault(emptyList())
        }.asSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinctBy(String::lowercase)
            .take(limit)
            .toList()
    }

    suspend fun home(
        enabledSources: Map<String, PluginEndpoint>,
        pageSize: Int = 30,
        filtersBySource: Map<String, Map<String, List<String>>> = emptyMap(),
    ): GrayjayVideoPage = withContext(Dispatchers.IO) {
        val outcomes = coroutineScope {
            enabledSources.entries.map { (sourceId, endpoint) ->
                async {
                    runCatching {
                        readWithSession(sourceId, endpoint) { plugin ->
                            val filters = filtersBySource[sourceId].orEmpty()
                            if (!plugin.enableInHome && filters.isEmpty()) return@readWithSession null
                            val pager = if (filters.isEmpty()) plugin.getHome() else plugin.search("", filters = filters)
                            SourcePagerSession(sourceId, plugin.id, pager)
                        }
                    }.onFailure { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        Log.e(TAG, "Home failed for source $sourceId (${endpoint.pluginId}).", error)
                    }
                }
            }.awaitAll()
        }
        if (outcomes.isNotEmpty() && outcomes.all { it.isFailure }) {
            throw outcomes.firstNotNullOf { it.exceptionOrNull() }
        }
        readNewSession(
            PagerSession(
                kind = PagerContentKind.Videos,
                sources = outcomes.mapNotNull { it.getOrNull() },
            ),
            pageSize,
        ).toVideoPage()
    }

    suspend fun legacyYoutubeTrending(endpoint: PluginEndpoint, pageSize: Int = 30): GrayjayVideoPage =
        withContext(Dispatchers.IO) {
            require(endpoint.pluginId == YOUTUBE_PLUGIN_ID)
            val plugin = getOrLoad("youtube", endpoint)
            val pager = plugin.getLegacyTrending()
            readNewSession(PagerSession(PagerContentKind.Videos,
                listOf(SourcePagerSession("youtube", plugin.id, pager))), pageSize).toVideoPage()
        }

    suspend fun subscriptionFeed(
        channels: List<GrayjayChannelRequest>,
        enabledSources: Map<String, PluginEndpoint>,
        perChannelLimit: Int = 12,
        resultLimit: Int = 80,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
        shortsOnly: Boolean = false,
        forceComplete: Boolean = false,
    ): GrayjayVideoPage = withContext(Dispatchers.IO) {
        val requests = channels
            .filter { it.url.isNotBlank() && it.sourceId in enabledSources }
            .distinctBy { "${it.sourceId}:${it.url}" }
        val startedAtNs = System.nanoTime()
        val completedRequests = AtomicInteger(0)
        val fullRequests = AtomicInteger(0)
        val peekRequests = AtomicInteger(0)
        val directRequests = AtomicInteger(0)
        val completeConcurrency = if (constrainedResources) 2 else (
            Runtime.getRuntime().availableProcessors().coerceAtLeast(2) / 2
            ).coerceIn(2, 4)
        val networkConcurrency = if (constrainedResources) 3 else if (forceComplete) {
            completeConcurrency
        } else {
            SUBSCRIPTION_NETWORK_CONCURRENCY
        }
        val clientConcurrency = if (constrainedResources) 2 else if (forceComplete) {
            completeConcurrency
        } else {
            SUBSCRIPTION_CONCURRENCY
        }
        val networkSlots = Semaphore(networkConcurrency)
        onProgress(0, requests.size)
        val outcomes = coroutineScope {
            requests.map { request ->
                async {
                    val outcome = networkSlots.withPermit { runCatching {
                        val endpoint = requireNotNull(enabledSources[request.sourceId])
                        if (
                            endpoint.pluginId == YOUTUBE_PLUGIN_ID &&
                            !forceComplete &&
                            (preferOriginalVideoTitles || shortsOnly)
                        ) {
                            loadYouTubeSubscriptionFeed(request, endpoint)
                                .let { videos ->
                                    if (shortsOnly) videos.filter(GrayjaySearchItem::isShort)
                                    else videos
                                }
                                .takeIf(List<GrayjaySearchItem>::isNotEmpty)
                                ?.let { videos ->
                                    directRequests.incrementAndGet()
                                    return@runCatching SubscriptionLoadOutcome(directVideos = videos)
                                }
                        }
                        val basePlugin = getOrLoad(request.sourceId, endpoint)
                        val plugin = subscriptionClientPool.getClientPooled(
                            basePlugin,
                            clientConcurrency,
                        )
                        // Prefer the plugin's dedicated lightweight feed for every channel.
                        // The previous threshold made all normal-sized YouTube subscription
                        // lists parse full channel HTML. This mirrors NewPipe's dedicated feed
                        // extractor while preserving a full-page fallback for plugins/URLs that
                        // cannot peek. YouTube's Atom/peek feed deliberately carries creator-
                        // supplied titles, so app-language mode uses the localized full response.
                        val canUseOriginalTitleFeed =
                            endpoint.pluginId != YOUTUBE_PLUGIN_ID || preferOriginalVideoTitles
                        val peekType = if (
                            !shortsOnly &&
                            !forceComplete &&
                            canUseOriginalTitleFeed &&
                            basePlugin.capabilities.hasPeekChannelContents
                        ) {
                            basePlugin.getPeekChannelTypes().let { types ->
                                when {
                                    ResultCapabilities.TYPE_MIXED in types ->
                                        ResultCapabilities.TYPE_MIXED
                                    ResultCapabilities.TYPE_VIDEOS in types ->
                                        ResultCapabilities.TYPE_VIDEOS
                                    else -> null
                                }
                            }
                        } else null
                        val peekContents = peekType?.let { type ->
                            runCatching { plugin.peekChannelContents(request.url, type) }
                                .onFailure { error ->
                                    Log.d(TAG, "Lightweight subscription feed unavailable for ${request.url}.", error)
                                }
                                .getOrNull()
                                ?.takeIf { it.isNotEmpty() }
                        }
                        val pager = if (peekContents != null) {
                            peekRequests.incrementAndGet()
                            PlatformContentPager(peekContents, perChannelLimit.coerceAtLeast(1))
                        } else {
                            fullRequests.incrementAndGet()
                            if (shortsOnly) {
                                plugin.getChannelContents(
                                    request.url,
                                    ResultCapabilities.TYPE_SHORTS,
                                )
                            } else {
                                plugin.getChannelContents(request.url)
                            }
                        }
                        SubscriptionLoadOutcome(
                            sourcePager = SourcePagerSession(
                                request.sourceId,
                                basePlugin.id,
                                pager,
                            ),
                        )
                    }.onFailure { error ->
                        Log.e(TAG, "Subscription feed failed for ${request.url}.", error)
                    } }
                    onProgress(completedRequests.incrementAndGet(), requests.size)
                    outcome
                }
            }.awaitAll()
        }
        Log.i(
            TAG,
            "Subscription refresh completed with ${fullRequests.get()} full and " +
                "${peekRequests.get()} plugin peek and ${directRequests.get()} direct feed requests in " +
                "${(System.nanoTime() - startedAtNs) / 1_000_000L} ms.",
        )
        if (outcomes.isNotEmpty() && outcomes.all { it.isFailure }) {
            throw outcomes.firstNotNullOf { it.exceptionOrNull() }
        }
        val successful = outcomes.mapNotNull { it.getOrNull() }
        val pluginSources = successful.mapNotNull(SubscriptionLoadOutcome::sourcePager)
        val pluginPage = if (pluginSources.isEmpty()) {
            GrayjayVideoPage()
        } else {
            readNewSession(
                PagerSession(
                    kind = PagerContentKind.Videos,
                    sources = pluginSources,
                    newestFirst = true,
                ),
                minOf(perChannelLimit, resultLimit),
            ).toVideoPage(limit = resultLimit)
        }
        GrayjayVideoPage(
            videos = (successful.flatMap(SubscriptionLoadOutcome::directVideos) + pluginPage.videos)
                .let { videos ->
                    if (shortsOnly) videos.filter(GrayjaySearchItem::isShort) else videos
                }
                .distinctBy(GrayjaySearchItem::url)
                .sortedByDescending { it.datetime }
                .take(resultLimit),
            continuationId = pluginPage.continuationId,
            hasMore = pluginPage.hasMore,
        )
    }

    private fun loadYouTubeSubscriptionFeed(
        request: GrayjayChannelRequest,
        endpoint: PluginEndpoint,
    ): List<GrayjaySearchItem> {
        val channelId = youtubeChannelId(request.url) ?: return emptyList()
        val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
        val response = client.newCall(
            Request.Builder()
                .url(feedUrl)
                .header("Accept-Language", "en-US,en;q=0.5")
                .get()
                .build(),
        ).execute()
        response.use {
            if (!it.isSuccessful) return emptyList()
            val xml = it.body.string()
            val parser = org.xmlpull.v1.XmlPullParserFactory.newInstance()
                .newPullParser()
                .apply {
                    setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                    setInput(StringReader(xml))
                }
            val videos = mutableListOf<GrayjaySearchItem>()
            var inEntry = false
            var inAuthor = false
            var videoId = ""
            var title = ""
            var authorName = ""
            var authorUrl = ""
            var videoUrl = ""
            var thumbnailUrl: String? = null
            var published: OffsetDateTime? = null
            var views = 0L
            while (parser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    org.xmlpull.v1.XmlPullParser.START_TAG -> when (parser.name) {
                        "entry" -> {
                            inEntry = true
                            videoId = ""
                            title = ""
                            authorName = ""
                            authorUrl = ""
                            videoUrl = ""
                            thumbnailUrl = null
                            published = null
                            views = 0L
                        }
                        "author" -> if (inEntry) inAuthor = true
                        "videoId" -> if (inEntry) videoId = parser.nextText().trim()
                        "title" -> if (inEntry) title = parser.nextText().trim()
                        "name" -> if (inEntry && inAuthor) authorName = parser.nextText().trim()
                        "uri" -> if (inEntry && inAuthor) authorUrl = parser.nextText().trim()
                        "published" -> if (inEntry) {
                            published = runCatching { OffsetDateTime.parse(parser.nextText().trim()) }
                                .getOrNull()
                        }
                        "link" -> if (inEntry && parser.getAttributeValue(null, "rel") == "alternate") {
                            videoUrl = parser.getAttributeValue(null, "href").orEmpty()
                        }
                        "thumbnail" -> if (inEntry) {
                            thumbnailUrl = parser.getAttributeValue(null, "url")
                        }
                        "statistics" -> if (inEntry) {
                            views = parser.getAttributeValue(null, "views")?.toLongOrNull() ?: 0L
                        }
                    }
                    org.xmlpull.v1.XmlPullParser.END_TAG -> when (parser.name) {
                        "author" -> inAuthor = false
                        "entry" -> {
                            inEntry = false
                            val resolvedUrl = videoUrl.ifBlank {
                                videoId.takeIf(String::isNotBlank)?.let {
                                    "https://www.youtube.com/watch?v=$it"
                                }.orEmpty()
                            }
                            if (resolvedUrl.isNotBlank() && title.isNotBlank()) {
                                videos += GrayjaySearchItem(
                                    id = resolvedUrl,
                                    url = resolvedUrl,
                                    sourceId = request.sourceId,
                                    pluginId = endpoint.pluginId,
                                    title = title,
                                    authorName = authorName,
                                    authorUrl = authorUrl.ifBlank {
                                        "https://www.youtube.com/channel/$channelId"
                                    },
                                    authorThumbnailUrl = null,
                                    thumbnailUrl = thumbnailUrl,
                                    durationSeconds = 0L,
                                    viewCount = views,
                                    datetime = published,
                                    isLive = false,
                                    isShort = resolvedUrl.contains("/shorts/", ignoreCase = true),
                                )
                            }
                        }
                    }
                }
                parser.next()
            }
            return videos
        }
    }

    private fun youtubeChannelId(url: String): String? {
        val parsed = runCatching { android.net.Uri.parse(url) }.getOrNull()
        val candidate = when {
            url.matches(YOUTUBE_CHANNEL_ID_REGEX) -> url
            parsed == null -> null
            else -> parsed.getQueryParameter("channel_id")
                ?: parsed.pathSegments.zipWithNext().firstOrNull { (prefix, _) ->
                    prefix == "channel"
                }?.second
        }
        return candidate?.takeIf { it.matches(YOUTUBE_CHANNEL_ID_REGEX) }
    }

    suspend fun loadMoreVideos(
        continuationId: String,
        pageSize: Int = 30,
    ): GrayjayVideoPage = withContext(Dispatchers.IO) {
        readExistingSession(continuationId, pageSize).toVideoPage()
    }

    suspend fun loadMoreChannelPage(
        continuationId: String,
        pageSize: Int = 30,
    ): GrayjayChannelPage = withContext(Dispatchers.IO) {
        if (continuationId.startsWith("yr:")) return@withContext youtubeReleases.loadMore(continuationId)
        readExistingSession(continuationId, pageSize).toChannelPage()
    }

    suspend fun loadChannel(
        sourceId: String,
        channelUrl: String,
        endpoint: PluginEndpoint,
        videoLimit: Int = 30,
    ): GrayjayChannelDetails = withContext(Dispatchers.IO) {
        require(channelUrl.isNotBlank()) { "This video did not provide a creator URL." }
        val releases = if (sourceId.equals("youtube", true)) async {
            runCatching { youtubeReleases.firstPage(channelUrl).available }.getOrDefault(false)
        } else null
        val plugin = getOrLoad(sourceId, endpoint)
        val channel = plugin.getChannel(channelUrl)
        val capabilities = plugin.getChannelCapabilities()
        val resolvedUrl = channel.url.ifBlank { channelUrl }
        val pager = if (capabilities.hasType(ResultCapabilities.TYPE_VIDEOS)) {
            plugin.getChannelContents(resolvedUrl, ResultCapabilities.TYPE_VIDEOS)
        } else {
            channel.getContents(plugin)
        }
        val page = readNewSession(
            PagerSession(
                kind = PagerContentKind.Videos,
                sources = listOf(SourcePagerSession(sourceId, plugin.id, pager)),
            ),
            videoLimit,
        )

        GrayjayChannelDetails(
            url = channel.url.ifBlank { channelUrl },
            name = channel.name,
            thumbnailUrl = channel.thumbnail,
            bannerUrl = channel.banner,
            subscribers = channel.subscribers,
            description = cleanPluginDescription(channel.description),
            links = channel.links,
            videos = page.videos,
            continuationId = page.continuationId,
            hasMore = page.hasMore,
            supportsShorts = capabilities.hasType(ResultCapabilities.TYPE_SHORTS),
            supportsPlaylists = plugin.capabilities.hasGetChannelPlaylists,
            supportsReleases = releases?.await() == true,
            liveContentType = when {
                capabilities.hasType(ResultCapabilities.TYPE_STREAMS) ->
                    ResultCapabilities.TYPE_STREAMS
                capabilities.hasType(ResultCapabilities.TYPE_LIVE) ->
                    ResultCapabilities.TYPE_LIVE
                else -> null
            },
            supportsPopularSort = capabilities.sorts.any { sort ->
                sort.contains("popular", ignoreCase = true) ||
                    sort.contains("view", ignoreCase = true)
            },
        )
    }

    suspend fun loadChannelPage(
        sourceId: String,
        channelUrl: String,
        endpoint: PluginEndpoint,
        type: String,
        pageSize: Int = 30,
    ): GrayjayChannelPage = withContext(Dispatchers.IO) {
        if (sourceId.equals("youtube", true) && type == "RELEASES") return@withContext youtubeReleases.firstPage(channelUrl).page
        val plugin = getOrLoad(sourceId, endpoint)
        val isPlaylists = type == CHANNEL_PLAYLISTS_TYPE
        val pager = if (isPlaylists) {
            require(plugin.capabilities.hasGetChannelPlaylists) {
                "This source does not expose channel playlists."
            }
            plugin.getChannelPlaylists(channelUrl)
        } else {
            plugin.getChannelContents(channelUrl, type)
        }
        val page = readNewSession(
            PagerSession(
                kind = if (isPlaylists) PagerContentKind.Playlists else PagerContentKind.Videos,
                sources = listOf(SourcePagerSession(sourceId, plugin.id, pager)),
            ),
            pageSize,
        )
        page.toChannelPage()
    }

    suspend fun searchChannelPage(
        sourceId: String,
        channelUrl: String,
        endpoint: PluginEndpoint,
        query: String,
        type: String,
        pageSize: Int = 30,
    ): GrayjayChannelPage? = withContext(Dispatchers.IO) {
        val plugin = getOrLoad(sourceId, endpoint)
        if (!plugin.capabilities.hasSearchChannelContents) return@withContext null
        val pager = plugin.searchChannelContents(
            channelUrl,
            query,
            type,
            null,
            null,
        )
        readNewSession(
            PagerSession(
                kind = PagerContentKind.Videos,
                sources = listOf(SourcePagerSession(sourceId, plugin.id, pager)),
            ),
            pageSize,
        ).toChannelPage()
    }

    suspend fun loadPlaylist(
        sourceId: String,
        playlistUrl: String,
        endpoint: PluginEndpoint,
        videoLimit: Int = 30,
    ): GrayjayPlaylistDetails = withContext(Dispatchers.IO) {
        require(playlistUrl.isNotBlank()) { "The source playlist URL is missing." }
        val plugin = getOrLoad(sourceId, endpoint)
        require(plugin.capabilities.hasGetPlaylist) {
            "This source does not support opening playlists."
        }
        val playlist = plugin.getPlaylist(playlistUrl)
        val page = readNewSession(
            PagerSession(
                kind = PagerContentKind.Videos,
                sources = listOf(SourcePagerSession(sourceId, plugin.id, playlist.contents)),
            ),
            videoLimit,
        )
        GrayjayPlaylistDetails(
            playlist = playlist.toSearchPlaylist(sourceId, plugin.id),
            videos = page.videos,
            continuationId = page.continuationId,
            hasMore = page.hasMore,
        )
    }

    /**
     * Imports the authenticated account through the source's own migration APIs. This is the same
     * machinery used by legacy Grayjay: no YouTube page markup is scraped in Compose, and the
     * plugin remains responsible for authenticated requests, cookies, continuations, and models.
     */
    suspend fun importUserData(
        sourceId: String,
        endpoint: PluginEndpoint,
        selection: GrayjayUserImportSelection,
        onProgress: (GrayjayUserImportProgress) -> Unit = {},
    ): GrayjayUserImportResult = withContext(Dispatchers.IO) {
        require(isAuthenticated(endpoint.pluginId)) {
            "Sign in to this source before importing account data."
        }
        onProgress(GrayjayUserImportProgress(GrayjayUserImportStage.Connecting))
        val plugin = accountImportClientPool.getClientPooled(
            getOrLoad(sourceId, endpoint),
            ACCOUNT_IMPORT_CLIENT_CONCURRENCY,
        )
        val warnings = mutableListOf<String>()

        val subscriptions = if (
            selection.subscriptions &&
            plugin.capabilities.hasGetUserSubscriptions
        ) {
            val urls = runUserImportCatching {
                plugin.getUserSubscriptions()
                    .asSequence()
                    .map(String::trim)
                    .filter(String::isNotBlank)
                    .filterNot(selection.knownSubscriptionUrls::contains)
                    .distinct()
                    .take(MAX_USER_IMPORT_SUBSCRIPTIONS)
                    .toList()
            }.onFailure { error ->
                Log.w(TAG, "Could not list account subscriptions.", error)
                warnings += "Subscriptions: ${error.userImportMessage()}"
            }.getOrDefault(emptyList())
            onProgress(
                GrayjayUserImportProgress(
                    GrayjayUserImportStage.Subscriptions,
                    completed = 0,
                    total = urls.size,
                ),
            )
            buildList {
                urls.forEachIndexed { index, url ->
                    currentCoroutineContext().ensureActive()
                    runUserImportCatching { plugin.getChannel(url) }
                        .onSuccess { channel ->
                            add(
                                GrayjaySearchChannel(
                                    id = channel.url.ifBlank { channel.id.value.orEmpty() },
                                    url = channel.url.ifBlank { url },
                                    sourceId = sourceId,
                                    pluginId = plugin.id,
                                    name = channel.name,
                                    thumbnailUrl = channel.thumbnail,
                                    subscribers = channel.subscribers.takeIf { it >= 0 },
                                ),
                            )
                        }
                        .onFailure { error ->
                            Log.w(TAG, "Could not import subscription $url.", error)
                            warnings += "Subscription $url: ${error.userImportMessage()}"
                        }
                    onProgress(
                        GrayjayUserImportProgress(
                            GrayjayUserImportStage.Subscriptions,
                            completed = index + 1,
                            total = urls.size,
                        ),
                    )
                }
            }
        } else {
            if (selection.subscriptions) {
                warnings += "Subscriptions: this source does not support account import."
            }
            emptyList()
        }

        val history = if (selection.history && plugin.capabilities.hasGetUserHistory) {
            runUserImportCatching { plugin.getUserHistory() }
                .onFailure { error ->
                    Log.w(TAG, "Could not open account watch history.", error)
                    warnings += "Watch history: ${error.userImportMessage()}"
                }
                .getOrNull()
                ?.let { pager ->
                    drainVideoPager(
                        pager = pager,
                        maxItems = MAX_USER_IMPORT_HISTORY,
                        maxPages = MAX_USER_IMPORT_PAGES,
                        stopAtKnownUrls = selection.knownHistoryVideoUrls,
                        onProgress = { count ->
                            onProgress(
                                GrayjayUserImportProgress(
                                    GrayjayUserImportStage.History,
                                    completed = count,
                                ),
                            )
                        },
                        onFailure = { error ->
                            Log.w(TAG, "Watch history import stopped after a partial page.", error)
                            warnings += "Watch history: ${error.userImportMessage()}"
                        },
                    ).map { it.toSearchItem(sourceId, plugin.id) }
                }
                .orEmpty()
        } else {
            if (selection.history) {
                warnings += "Watch history: this source does not support account import."
            }
            emptyList()
        }

        val playlistUrls = if (
            selection.playlists &&
            plugin.capabilities.hasGetUserPlaylists &&
            plugin.capabilities.hasGetPlaylist
        ) {
            runUserImportCatching {
                plugin.getUserPlaylists()
                    .asSequence()
                    .map(String::trim)
                    .filter(String::isNotBlank)
                    .filterNot { it.youtubePlaylistId() == YOUTUBE_LIKED_PLAYLIST_ID }
                    .distinct()
                    .take(MAX_USER_IMPORT_PLAYLISTS)
                    .toMutableList()
            }.onFailure { error ->
                Log.w(TAG, "Could not list account playlists.", error)
                warnings += "Playlists: ${error.userImportMessage()}"
            }.getOrDefault(mutableListOf())
        } else {
            if (selection.playlists) {
                warnings += "Playlists: this source does not support account import."
            }
            mutableListOf()
        }
        if (
            selection.likedVideos &&
            endpoint.pluginId == YOUTUBE_PLUGIN_ID &&
            plugin.capabilities.hasGetPlaylist
        ) {
            playlistUrls += YOUTUBE_LIKED_PLAYLIST_URL
        }

        onProgress(
            GrayjayUserImportProgress(
                GrayjayUserImportStage.Playlists,
                completed = 0,
                total = playlistUrls.size,
            ),
        )
        val playlists = buildList {
            playlistUrls.distinct().forEachIndexed { index, url ->
                currentCoroutineContext().ensureActive()
                runUserImportCatching {
                    val playlist = plugin.getPlaylist(url)
                    val videos = drainVideoPager(
                        pager = playlist.contents,
                        maxItems = MAX_USER_IMPORT_PLAYLIST_VIDEOS,
                        maxPages = MAX_USER_IMPORT_PAGES,
                        stopAtKnownUrls = selection.knownPlaylistVideoUrls[url].orEmpty(),
                        onProgress = { videoCount ->
                            onProgress(
                                GrayjayUserImportProgress(
                                    GrayjayUserImportStage.Playlists,
                                    completed = index,
                                    total = playlistUrls.size,
                                    currentItemCompleted = videoCount,
                                ),
                            )
                        },
                        onFailure = { error ->
                            Log.w(TAG, "Playlist $url stopped after a partial page.", error)
                            warnings += "Playlist $url: ${error.userImportMessage()}"
                        },
                    ).map { it.toSearchItem(sourceId, plugin.id) }
                    val playlistModel = playlist.toSearchPlaylist(sourceId, plugin.id)
                    GrayjayPlaylistDetails(
                        playlist = playlistModel.copy(
                            id = playlistModel.id.ifBlank { url },
                            url = playlistModel.url.ifBlank { url },
                        ),
                        videos = videos,
                    )
                }.onSuccess(::add)
                    .onFailure { error ->
                        Log.w(TAG, "Could not import playlist $url.", error)
                        // A YouTube account may have no liked videos or may keep them private.
                        // That is not fatal to the rest of the account migration.
                        warnings += "Playlist $url: ${error.userImportMessage()}"
                    }
                onProgress(
                    GrayjayUserImportProgress(
                        GrayjayUserImportStage.Playlists,
                        completed = index + 1,
                        total = playlistUrls.size,
                    ),
                )
            }
        }

        GrayjayUserImportResult(
            subscriptions = subscriptions.distinctBy(GrayjaySearchChannel::url),
            history = history.distinctBy(GrayjaySearchItem::url),
            playlists = playlists.distinctBy { it.playlist.url },
            warnings = warnings,
        )
    }

    /**
     * Asks each enabled plugin whether it owns [url], using the same video -> channel -> playlist
     * priority as legacy Grayjay's StatePlatform URL router. URL predicates are plugin code, so
     * this also supports custom sources received through Android's Share sheet.
     */
    suspend fun routeUrl(
        url: String,
        endpoints: Map<String, PluginEndpoint>,
    ): GrayjayUrlRoute? = withContext(Dispatchers.IO) {
        endpoints.entries.firstNotNullOfOrNull { (sourceId, endpoint) ->
            val plugin = runCatching { getOrLoad(sourceId, endpoint) }
                .onFailure { error ->
                    Log.w(TAG, "Could not load $sourceId while routing an external URL.", error)
                }
                .getOrNull()
                ?: return@firstNotNullOfOrNull null
            val kind = when {
                runCatching { plugin.isContentDetailsUrl(url) }.getOrDefault(false) ->
                    GrayjayUrlKind.Video
                runCatching { plugin.isChannelUrl(url) }.getOrDefault(false) ->
                    GrayjayUrlKind.Channel
                runCatching { plugin.isPlaylistUrl(url) }.getOrDefault(false) ->
                    GrayjayUrlKind.Playlist
                else -> null
            }
            kind?.let { GrayjayUrlRoute(sourceId, plugin.id, it) }
        }
    }

    suspend fun resolve(
        sourceId: String,
        contentUrl: String,
        endpoint: PluginEndpoint,
        preferredAudioLanguage: String? = "en",
        preferOriginalAudio: Boolean = true,
        backgroundMetadata: Boolean = false,
    ): GrayjayPlaybackSource = withContext(Dispatchers.IO) {
        if (endpoint.pluginId == YOUTUBE_PLUGIN_ID && !isAuthenticated(endpoint.pluginId)) {
            val settings = loadPluginSettings(endpoint.pluginId)
            if (settings.remove("composeLegacyAgeFallback") != null) {
                setPluginSettings(endpoint.pluginId, settings)
            }
        }
        val resolvePool = if (backgroundMetadata) metadataClientPool else mainClientPool
        val resolveConcurrency = if (backgroundMetadata) {
            METADATA_CLIENT_CONCURRENCY
        } else {
            MAIN_CLIENT_CONCURRENCY
        }
        var sourceGeneration = clientEpoch.snapshot()
        val resolutionProfile = clientEpoch.current(sourceGeneration) { profileId }
        lateinit var plugin: JSClient
        var readingDetails = false
        val detailsResult = runCatching {
            readWithSession(sourceId, endpoint) { parent ->
                plugin = resolvePool.getClientPooled(parent, resolveConcurrency) as JSClient
                readingDetails = true
                plugin.getContentDetails(contentUrl)
            }
        }
        currentCoroutineContext().ensureActive()
        clientEpoch.current(sourceGeneration) { Unit }
        val rawDetails = detailsResult.getOrElse { error ->
            if (!readingDetails || error is CancellationException || error is SourceSessionChangedException ||
                (error is ScriptLoginRequiredException && youtubeSessionRejected(error.message.orEmpty()))) throw error
            if (endpoint.pluginId == YOUTUBE_PLUGIN_ID) {
                youtubeScheduledStartMs(contentUrl)?.let { startAtMs ->
                    throw GrayjayScheduledVideoException(startAtMs)
                }
            }
            if (
                endpoint.pluginId == YOUTUBE_PLUGIN_ID &&
                error is ScriptLoginRequiredException &&
                error.message.orEmpty().contains("confirm your age", ignoreCase = true)
            ) {
                val updatedSettings = loadPluginSettings(endpoint.pluginId).apply {
                    put("allowAgeRestricted", "true")
                    put("composeLegacyAgeFallback", "true")
                }
                setPluginSettings(endpoint.pluginId, updatedSettings)
                sourceGeneration = clientEpoch.snapshot()
                clientEpoch.current(sourceGeneration) {
                    if (profileId != resolutionProfile) {
                        throw SourceSessionChangedException()
                    }
                }
                plugin = resolvePool.getClientPooled(
                    getOrLoad(sourceId, endpoint),
                    resolveConcurrency,
                ) as JSClient
                runCatching { plugin.getContentDetails(contentUrl) }.getOrElse { fallbackError ->
                    Log.w(TAG, "Anonymous age-restriction fallback failed; source login is required.", fallbackError)
                    val restoredSettings = loadPluginSettings(endpoint.pluginId).apply {
                        remove("composeLegacyAgeFallback")
                    }
                    setPluginSettings(endpoint.pluginId, restoredSettings)
                    throw error
                }
            } else {
                throw error
            }
        }
        val details = rawDetails as? IPlatformVideoDetails
            ?: error("The source returned content that is not playable video.")
        currentCoroutineContext().ensureActive()
        clientEpoch.current(sourceGeneration) {
            // Synchronous plugin code can finish after cancellation/profile change. Never
            // cache its credentials or result under whichever profile happens to be current.
            resolvedVideoDetails[
                "$resolutionProfile:$sourceId:${details.url.ifBlank { contentUrl }}"
            ] = CachedVideoDetails(
                plugin = plugin,
                details = details,
                cachedAtMs = System.currentTimeMillis(),
            )
            if (endpoint.pluginId == YOUTUBE_PLUGIN_ID && details.duration > 0L) {
                storyboardDurations["$resolutionProfile:${youtubeVideoId(contentUrl).orEmpty()}"] =
                    details.duration
            }
        }

        val descriptorSources = details.video.videoSources
        val hlsSource = details.hls ?: descriptorSources
            .filterIsInstance<IHLSManifestSource>()
            .filter { it.url.isNotBlank() }
            .selectPreferredVideoSource(preferredAudioLanguage, preferOriginalAudio)
        val dashSource = details.dash ?: descriptorSources
            .filterIsInstance<IDashManifestSource>()
            .filter { it.url.isNotBlank() }
            .selectPreferredVideoSource(preferredAudioLanguage, preferOriginalAudio)
        val liveSource = details.live as? IVideoUrlSource
        val hlsUrl = hlsSource?.url?.takeIf(String::isNotBlank)
        val dashUrl = dashSource?.url?.takeIf(String::isNotBlank)
        val liveUrl = liveSource
            ?.getVideoUrl()
            ?.takeIf(String::isNotBlank)
        val manifestUrl = hlsUrl ?: dashUrl ?: liveUrl
        val unMuxedDescriptor = details.video as? VideoUnMuxedSourceDescriptor
        val rawVideoSources = if (manifestUrl == null) {
            descriptorSources.filterIsInstance<JSDashManifestRawSource>()
                .filterNot { it is IWidevineSource }
                .filter { it.url?.isNotBlank() == true || it.manifest?.isNotBlank() == true || it.hasGenerate }
        } else {
            emptyList()
        }
        val rawVideoSource = rawVideoSources.selectPreferredVideoSource(
            preferredAudioLanguage,
            preferOriginalAudio,
        )
        val supportedAudioSources = unMuxedDescriptor
            ?.audioSources
            .orEmpty()
            .filterNot { it is IWidevineSource }
            .filter {
                it is JSDashManifestRawAudioSource ||
                    it is IAudioUrlSource ||
                    it is IHLSManifestAudioSource
            }
        val selectedAudioSource = supportedAudioSources.selectPreferredAudioSource(
            preferredLanguage = preferredAudioLanguage,
            preferOriginal = preferOriginalAudio,
        )
        val rawAudioSource = selectedAudioSource as? JSDashManifestRawAudioSource
        val rawDashSource = if (rawVideoSource != null && rawAudioSource != null) {
            rawVideoSource.getUnderlyingPlugin()?.busy {
                JSDashManifestMergingRawSource(rawVideoSource, rawAudioSource)
            } ?: rawVideoSource
        } else {
            rawVideoSource
        }
        val rawDashManifest = rawDashSource
            ?.generate()
            ?.takeIf(String::isNotBlank)
        val rawDataSourceFactory = rawDashSource?.dataSourceFactoryOrNull()
        val video = if (manifestUrl == null && rawDashManifest == null) {
            descriptorSources.bestVideoUrl(preferredAudioLanguage, preferOriginalAudio)
        } else {
            null
        }
        val audioUrlSource = selectedAudioSource as? IAudioUrlSource
        val hlsAudioSource = (selectedAudioSource as? IHLSManifestAudioSource)
            ?.takeIf { it.url.isNotBlank() }
        val playbackAudioSource: IAudioSource? = audioUrlSource ?: hlsAudioSource
        val audioDataSourceFactory = playbackAudioSource?.dataSourceFactoryOrNull()
        val audioRequestUrl = when (playbackAudioSource) {
            is IAudioUrlSource -> playbackAudioSource.getAudioUrl()
            is IHLSManifestAudioSource -> playbackAudioSource.url
            else -> null
        }
        val audioRequest = audioRequestUrl?.takeIf(String::isNotBlank)?.let { url ->
            if (audioDataSourceFactory == null) requireNotNull(playbackAudioSource).resolveRequest(url)
            else ResolvedRequest(url, emptyMap())
        }
        val audio = audioRequest?.url
        val rawAudioDownloadManifest = rawAudioSource
            ?.generate()
            ?.takeIf(String::isNotBlank)
        val rawAudioDownloadFactory = rawAudioSource?.dataSourceFactoryOrNull()
        val rawAudioDownloadUrl = rawAudioSource?.url
            ?.takeIf(String::isNotBlank)
            ?: contentUrl.takeIf { rawAudioDownloadManifest != null }
        val audioDownloadUrl = rawAudioDownloadUrl ?: audio
        val audioDownloadStreamType = when {
            rawAudioDownloadManifest != null -> GrayjayStreamType.Dash
            playbackAudioSource is IHLSManifestAudioSource -> GrayjayStreamType.Hls
            audioDownloadUrl != null -> inferStreamType(audioDownloadUrl)
            else -> null
        }
        val rangeDashManifest = video?.rangeDashManifestOrNull(audioUrlSource)
        val subtitles = details.subtitles.mapNotNull { subtitle ->
            try {
                subtitle.getSubtitlesURI()?.toString()?.takeIf(String::isNotBlank)?.let { uri ->
                    GrayjaySubtitleTrack(
                        name = subtitle.name,
                        language = subtitle.language,
                        uri = uri,
                        mimeType = subtitleMimeType(subtitle.format),
                    )
                }
            } catch (_: Throwable) {
                null
            }
        }
        val (likeCount, dislikeCount) = details.rating.counts()

        // A plugin can return one URL per rendition instead of one adaptive
        // manifest. Keep every distinct rendition so the Compose player can
        // display and select the complete plugin-provided quality list.
        val urlVideoVariants = descriptorSources
            .filterIsInstance<IVideoUrlSource>()
            .filterNot { it is IHLSManifestSource || it is IDashManifestSource }
            .filterNot { it is JSDashManifestRawSource }
            .filterNot { it is IWidevineSource }
            .filter { it.height > 0 && it.getVideoUrl().isNotBlank() }
            .groupBy(IVideoSource::height)
            .values
            .mapNotNull { sameHeight ->
                sameHeight.selectPreferredVideoSource(preferredAudioLanguage, preferOriginalAudio)
            }
            .map { source ->
                val dataSourceFactory = source.dataSourceFactoryOrNull()
                val rangeManifest = source.rangeDashManifestOrNull(audioUrlSource)
                val variantRequest = if (dataSourceFactory == null) {
                    source.resolveRequest(source.getVideoUrl())
                } else {
                    ResolvedRequest(source.getVideoUrl(), emptyMap())
                }
                GrayjayVideoVariant(
                    height = source.height,
                    videoUrl = variantRequest.url,
                    streamType = if (rangeManifest == null) {
                        inferStreamType(variantRequest.url)
                    } else {
                        GrayjayStreamType.Dash
                    },
                    requestHeaders = variantRequest.headers,
                    rawDashManifest = rangeManifest,
                    dataSourceFactory = dataSourceFactory,
                )
            }
            .sortedByDescending(GrayjayVideoVariant::height)
        val rawVideoVariants = rawVideoSources
            .filter { it.height > 0 }
            .groupBy(IVideoSource::height)
            .values
            .mapNotNull { sameHeight ->
                sameHeight.selectPreferredVideoSource(preferredAudioLanguage, preferOriginalAudio)
            }
            .mapNotNull { rawSource ->
                val variantSource = if (rawSource === rawVideoSource) {
                    rawDashSource ?: rawSource
                } else if (rawAudioSource != null) {
                    rawSource.getUnderlyingPlugin()?.busy {
                        JSDashManifestMergingRawSource(rawSource, rawAudioSource)
                    } ?: rawSource
                } else {
                    rawSource
                }
                val manifest = if (rawSource === rawVideoSource) {
                    rawDashManifest
                } else {
                    runCatching { variantSource.generate() }.getOrNull()
                }?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                GrayjayVideoVariant(
                    height = rawSource.height,
                    videoUrl = variantSource.url?.takeIf(String::isNotBlank) ?: contentUrl,
                    streamType = GrayjayStreamType.Dash,
                    rawDashManifest = manifest,
                    dataSourceFactory = variantSource.dataSourceFactoryOrNull(),
                )
            }
            .sortedByDescending(GrayjayVideoVariant::height)
        val videoVariants = (rawVideoVariants + urlVideoVariants)
            .distinctBy(GrayjayVideoVariant::height)
            .sortedByDescending(GrayjayVideoVariant::height)

        // Preserve the plugin's distinct audio renditions just like video renditions. Old
        // Grayjay selects the source nearest the requested target bitrate; collapsing this list
        // here made an audio-quality picker impossible in the Compose UI.
        val audioVariants = supportedAudioSources
            .groupBy { source -> source.language.orEmpty().lowercase(Locale.ROOT) to source.bitrate }
            .values
            .mapNotNull { sameBitrate ->
                sameBitrate.maxWithOrNull(
                    compareBy<IAudioSource> { if (it.priority) 1 else 0 }
                        .thenBy { if (it.original) 1 else 0 },
                )
            }
            .mapNotNull { source ->
                when (source) {
                    is JSDashManifestRawAudioSource -> {
                        val manifest = runCatching { source.generate() }
                            .getOrNull()
                            ?.takeIf(String::isNotBlank)
                            ?: return@mapNotNull null
                        GrayjayAudioVariant(
                            bitrate = source.bitrate,
                            name = source.name,
                            language = source.language,
                            isOriginal = source.original,
                            isPriority = source.priority,
                            audioUrl = source.url?.takeIf(String::isNotBlank) ?: contentUrl,
                            streamType = GrayjayStreamType.Dash,
                            rawDashManifest = manifest,
                            dataSourceFactory = source.dataSourceFactoryOrNull(),
                        )
                    }
                    is IAudioUrlSource -> {
                        val factory = source.dataSourceFactoryOrNull()
                        val request = if (factory == null) {
                            source.resolveRequest(source.getAudioUrl())
                        } else {
                            ResolvedRequest(source.getAudioUrl(), emptyMap())
                        }
                        GrayjayAudioVariant(
                            bitrate = source.bitrate,
                            name = source.name,
                            language = source.language,
                            isOriginal = source.original,
                            isPriority = source.priority,
                            audioUrl = request.url,
                            streamType = inferStreamType(request.url),
                            requestHeaders = request.headers,
                            dataSourceFactory = factory,
                        )
                    }
                    is IHLSManifestAudioSource -> {
                        val factory = source.dataSourceFactoryOrNull()
                        val request = if (factory == null) {
                            source.resolveRequest(source.url)
                        } else {
                            ResolvedRequest(source.url, emptyMap())
                        }
                        GrayjayAudioVariant(
                            bitrate = source.bitrate,
                            name = source.name,
                            language = source.language,
                            isOriginal = source.original,
                            isPriority = source.priority,
                            audioUrl = request.url,
                            streamType = GrayjayStreamType.Hls,
                            requestHeaders = request.headers,
                            dataSourceFactory = factory,
                        )
                    }
                    else -> null
                }
            }
            .filter { it.audioUrl.isNotBlank() }
            .distinctBy { it.language.orEmpty().lowercase(Locale.ROOT) to it.bitrate }
            .sortedWith(
                compareByDescending<GrayjayAudioVariant> { it.isOriginal }
                    .thenByDescending { it.isPriority }
                    .thenBy { it.language.orEmpty() }
                    .thenByDescending { it.bitrate },
            )
        val audioLanguages = buildList {
            supportedAudioSources.forEach { source ->
                if (!source.language.isNullOrBlank()) {
                    add(GrayjayAudioLanguage(source.language, source.name, source.original))
                }
            }
            descriptorSources.forEach { source ->
                if (!source.language.isNullOrBlank()) {
                    add(
                        GrayjayAudioLanguage(
                            language = requireNotNull(source.language),
                            name = source.language.orEmpty(),
                            isOriginal = source.original == true,
                        ),
                    )
                }
            }
        }
            .groupBy { it.language.lowercase(Locale.ROOT) }
            .map { (language, sources) ->
                val representative = sources.maxWithOrNull(
                    compareBy<GrayjayAudioLanguage> { if (it.isOriginal) 1 else 0 },
                )
                GrayjayAudioLanguage(
                    language = language,
                    name = representative?.name.orEmpty().ifBlank { language.uppercase(Locale.ROOT) },
                    isOriginal = sources.any(GrayjayAudioLanguage::isOriginal),
                )
            }
            .sortedWith(
                compareByDescending<GrayjayAudioLanguage>(GrayjayAudioLanguage::isOriginal)
                    .thenBy(GrayjayAudioLanguage::language),
            )

        val selectedVideoSource: IVideoSource? =
            hlsSource ?: dashSource ?: liveSource ?: rawDashSource ?: video
        val isAudioOnly = selectedVideoSource == null && playbackAudioSource != null
        if (selectedVideoSource == null && !isAudioOnly && endpoint.pluginId == YOUTUBE_PLUGIN_ID) {
            youtubeScheduledStartMs(contentUrl)?.let { startAtMs ->
                throw GrayjayScheduledVideoException(startAtMs)
            }
        }
        require(selectedVideoSource != null || isAudioOnly) {
            "The plugin returned no supported video or audio stream."
        }
        val playbackDashManifest = if (isAudioOnly) null else rawDashManifest ?: rangeDashManifest
        val requestUrl = if (isAudioOnly) {
            requireNotNull(audioRequest).url
        } else {
            manifestUrl
                ?: rawDashSource?.url?.takeIf(String::isNotBlank)
                ?: video?.getVideoUrl()
                ?: contentUrl
        }
        val selectedDataSourceFactory = if (isAudioOnly) {
            audioDataSourceFactory
        } else {
            rawDataSourceFactory ?: requireNotNull(selectedVideoSource).dataSourceFactoryOrNull()
        }
        // Custom request modifiers are stateful and must see every manifest, segment, and byte
        // range request. Keep the original URL here and let the playback data source invoke them.
        val request = if (isAudioOnly) {
            requireNotNull(audioRequest)
        } else if (selectedDataSourceFactory == null) {
            requireNotNull(selectedVideoSource).resolveRequest(requestUrl)
        } else {
            ResolvedRequest(requestUrl, emptyMap())
        }
        val resolvedVideoUrl = request.url
        val streamType = when {
            isAudioOnly && playbackAudioSource is IHLSManifestAudioSource -> GrayjayStreamType.Hls
            hlsUrl != null -> GrayjayStreamType.Hls
            dashUrl != null || playbackDashManifest != null -> GrayjayStreamType.Dash
            else -> inferStreamType(resolvedVideoUrl)
        }
        val widevineSource = selectedVideoSource as? IWidevineSource
        val drmLicenseRequestExecutor = widevineSource
            ?.takeIf(IWidevineSource::hasLicenseRequestExecutor)
            ?.let { source -> runCatching(source::getLicenseRequestExecutor).getOrNull() }
        val playbackTracker = runCatching(details::getPlaybackTracker)
            .onFailure { error ->
                Log.w(TAG, "Could not create playback tracker for ${details.url}.", error)
            }
            .getOrNull()

        currentCoroutineContext().ensureActive()
        val cachedStoryboard = clientEpoch.current(sourceGeneration) {
            cachedYouTubeStoryboard(contentUrl)
        }

        GrayjayPlaybackSource(
            contentUrl = details.url.ifBlank { contentUrl },
            shareUrl = details.shareUrl.ifBlank { details.url.ifBlank { contentUrl } },
            videoUrl = resolvedVideoUrl,
            streamType = streamType,
            audioUrl = audio.takeIf {
                !isAudioOnly &&
                rangeDashManifest == null && rawDashManifest == null
            },
            audioRequestHeaders = audioRequest?.headers.orEmpty(),
            audioDataSourceFactory = audioDataSourceFactory,
            audioDownloadUrl = audioDownloadUrl,
            audioDownloadStreamType = audioDownloadStreamType,
            audioDownloadRawDashManifest = rawAudioDownloadManifest,
            audioDownloadRequestHeaders = if (rawAudioDownloadManifest != null) {
                emptyMap()
            } else audioRequest?.headers.orEmpty(),
            audioDownloadDataSourceFactory = rawAudioDownloadFactory ?: audioDataSourceFactory,
            title = details.name,
            author = details.author.name,
            authorUrl = details.author.url,
            authorThumbnailUrl = details.author.thumbnail,
            authorSubscribers = details.author.subscribers,
            description = cleanPluginDescription(details.description),
            isMusic = if (endpoint.pluginId == YOUTUBE_PLUGIN_ID) {
                runCatching {
                    plugin.busy {
                        youtubeMusicClassification((details as? JSContent)?.getUnderlyingObject()
                            ?.getString("__grayjoyYoutubeCategory"))
                    }
                }.getOrNull()
            } else null,
            thumbnailUrl = details.thumbnails.getHQThumbnail(),
            durationSeconds = details.duration,
            viewCount = details.viewCount,
            datetime = details.datetime,
            likeCount = likeCount,
            dislikeCount = dislikeCount,
            subtitles = subtitles,
            requestHeaders = request.headers,
            rawDashManifest = playbackDashManifest,
            dataSourceFactory = selectedDataSourceFactory,
            videoVariants = videoVariants,
            audioVariants = audioVariants,
            audioLanguages = audioLanguages,
            selectedAudioLanguage = selectedAudioSource?.language ?: selectedVideoSource?.language,
            selectedAudioIsOriginal =
                selectedAudioSource?.original == true || selectedVideoSource?.original == true,
            // Seek previews are auxiliary UI. Never hold playback behind a second watch-page
            // request; return a warm cache hit now and let Compose request a miss after Media3
            // has started preparing the stream.
            storyboard = cachedStoryboard,
            isDrmProtected = widevineSource != null,
            drmLicenseUri = widevineSource?.licenseUri,
            drmLicenseRequestExecutor = drmLicenseRequestExecutor,
            playbackTracker = playbackTracker,
            isLive = details.isLive,
            isAudioOnly = isAudioOnly,
            videoHasMuxedAudio = !isAudioOnly && !details.video.isUnMuxed,
        )
    }

    suspend fun loadExtras(
        sourceId: String,
        contentUrl: String,
        endpoint: PluginEndpoint,
        recommendationLimit: Int = 20,
        commentLimit: Int = 40,
    ): GrayjayContentExtras = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = resolvedVideoDetails.remove(videoDetailsCacheKey(sourceId, contentUrl))
            ?.takeIf { now - it.cachedAtMs <= VIDEO_DETAILS_CACHE_TTL_MS }
        val plugin = cached?.plugin ?: mainClientPool.getClientPooled(
            getOrLoad(sourceId, endpoint),
            MAIN_CLIENT_CONCURRENCY,
        ) as JSClient
        val details = cached?.details
            ?: (plugin.getContentDetails(contentUrl) as? IPlatformVideoDetails)
            ?: return@withContext GrayjayContentExtras(emptyList(), emptyList(), false, false)

        var recommendationsAvailable = false
        val recommendationPage = runCatching {
            val pager = details.getContentRecommendations(plugin)
                ?: if (plugin.capabilities.hasGetContentRecommendations) {
                    plugin.getContentRecommendations(details.url)
                } else {
                    null
                }
            recommendationsAvailable = pager != null
            pager?.let {
                readNewSession(
                    PagerSession(
                        kind = PagerContentKind.Videos,
                        sources = listOf(SourcePagerSession(sourceId, plugin.id, it)),
                    ),
                    recommendationLimit,
                )
            } ?: PagerBatch()
        }.getOrDefault(PagerBatch())

        // Comment handles retain the plugin-owned objects required by getReplies(). They are
        // scoped to the active video's comment tree so old channels/videos cannot accumulate
        // V8-backed objects indefinitely.
        commentHandles.clear()
        var commentsAvailable = false
        val commentsPage = runCatching {
            val pager = details.getComments(plugin)
                ?: if (plugin.capabilities.hasGetComments) plugin.getComments(details.url) else null
            commentsAvailable = pager != null
            pager?.let {
                readNewSession(
                    PagerSession(
                        kind = PagerContentKind.Comments,
                        sources = listOf(
                            SourcePagerSession(
                                sourceId = sourceId,
                                pluginId = plugin.id,
                                pager = it,
                                commentClient = plugin,
                            ),
                        ),
                    ),
                    commentLimit,
                )
            } ?: PagerBatch()
        }.onFailure { error ->
            Log.w(TAG, "Failed to load comments for source $sourceId.", error)
        }.getOrDefault(PagerBatch())

        GrayjayContentExtras(
            recommendations = recommendationPage.videos,
            comments = commentsPage.comments,
            recommendationsAvailable = recommendationsAvailable,
            commentsAvailable = commentsAvailable,
            recommendationContinuationId = recommendationPage.continuationId,
            commentsContinuationId = commentsPage.continuationId,
            hasMoreRecommendations = recommendationPage.hasMore,
            hasMoreComments = commentsPage.hasMore,
        )
    }

    suspend fun loadMoreRecommendations(
        continuationId: String,
        pageSize: Int = 20,
    ): GrayjayVideoPage = withContext(Dispatchers.IO) {
        readExistingSession(continuationId, pageSize).toVideoPage()
    }

    suspend fun loadMoreComments(
        continuationId: String,
        pageSize: Int = 40,
    ): GrayjayCommentPage = withContext(Dispatchers.IO) {
        readExistingSession(continuationId, pageSize).toCommentPage()
    }

    suspend fun loadCommentReplies(
        commentId: String,
        pageSize: Int = 40,
    ): GrayjayCommentPage = withContext(Dispatchers.IO) {
        val handle = commentHandles[commentId] ?: return@withContext GrayjayCommentPage()
        val pager = handle.comment.getReplies(handle.client)
            ?: return@withContext GrayjayCommentPage()
        readNewSession(
            PagerSession(
                kind = PagerContentKind.Comments,
                sources = listOf(
                    SourcePagerSession(
                        sourceId = handle.sourceId,
                        pluginId = handle.pluginId,
                        pager = pager,
                        commentClient = handle.client,
                    ),
                ),
            ),
            pageSize,
        ).toCommentPage()
    }

    private suspend fun readNewSession(session: PagerSession, pageSize: Int): PagerBatch {
        if (session.sources.isEmpty()) return PagerBatch()
        val continuationId = UUID.randomUUID().toString()
        pagerSessions[continuationId] = session
        return readExistingSession(continuationId, pageSize)
    }

    private suspend fun readExistingSession(
        continuationId: String,
        pageSize: Int,
    ): PagerBatch {
        val session = pagerSessions[continuationId] ?: throw SourceSessionChangedException()
        return session.mutex.withLock {
            if (pagerSessions[continuationId] !== session) throw SourceSessionChangedException()
            var pageFailure: Exception? = null
            val staged = session.sources.map { source ->
                try {
                    readSourcePage(session.kind, source, pageSize.coerceAtLeast(1))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (pageFailure == null) pageFailure = error
                    null
                }
            }
            currentCoroutineContext().ensureActive()
            if (pagerSessions[continuationId] !== session) throw SourceSessionChangedException()
            val successful = staged.filterNotNull()
            // Keep successful sources visible, but do not silently turn a failed next page into
            // end-of-list or emit endless empty pages. The same handle remains available to retry.
            if (successful.none { it.page.items.isNotEmpty() }) pageFailure?.let { throw it }
            staged.forEachIndexed { index, source -> source?.let { session.sources[index].emittedKeys.addAll(it.page.keys) } }
            val sourceBatches = successful.map(UncommittedSourceBatch::batch)
            val hasMore = pageFailure != null || successful.any { it.page.hasMore }
            if (!hasMore) pagerSessions.remove(continuationId, session)
            PagerBatch(
                videos = if (session.newestFirst) {
                    sourceBatches.flatMap(PagerBatch::videos)
                        .distinctBy(GrayjaySearchItem::url)
                        .sortedByDescending { it.datetime ?: OffsetDateTime.MIN }
                } else {
                    interleaveSourceResults(sourceBatches.map(PagerBatch::videos))
                        .distinctBy(GrayjaySearchItem::url)
                },
                channels = interleaveSourceResults(sourceBatches.map(PagerBatch::channels))
                    .distinctBy(GrayjaySearchChannel::url),
                playlists = interleaveSourceResults(sourceBatches.map(PagerBatch::playlists))
                    .distinctBy(GrayjaySearchPlaylist::url),
                comments = interleaveSourceResults(sourceBatches.map(PagerBatch::comments)),
                continuationId = continuationId.takeIf { hasMore },
                hasMore = hasMore,
            )
        }
    }

    private suspend fun readSourcePage(
        kind: PagerContentKind,
        source: SourcePagerSession,
        pageSize: Int,
    ): UncommittedSourceBatch {
        val page = readUncommittedPluginPage(source.pager, source.emittedKeys, pageSize, ::pagerItemKey)
        val rawItems = page.items
        val batch = when (kind) {
            PagerContentKind.Videos -> PagerBatch(
                videos = rawItems.filterIsInstance<IPlatformVideo>()
                    .map { it.toSearchItem(source.sourceId, source.pluginId) },
            )
            PagerContentKind.Creators -> PagerBatch(
                channels = rawItems.filterIsInstance<IPlatformChannelContent>()
                    .map { it.toSearchChannel(source.sourceId, source.pluginId) },
            )
            PagerContentKind.Playlists -> PagerBatch(
                playlists = rawItems.filterIsInstance<IPlatformPlaylist>()
                    .map { it.toSearchPlaylist(source.sourceId, source.pluginId) },
            )
            PagerContentKind.Comments -> PagerBatch(
                comments = rawItems.filterIsInstance<IPlatformComment>()
                    .map { it.toComment(source) },
            )
        }
        return UncommittedSourceBatch(page, batch)
    }

    private fun pagerItemKey(item: Any): String = when (item) {
        is IPlatformVideo -> "video:${item.url.ifBlank { item.id.value.orEmpty() }}"
        is IPlatformChannelContent -> "channel:${item.url.ifBlank { item.id.value.orEmpty() }}"
        is IPlatformPlaylist -> "playlist:${item.url.ifBlank { item.id.value.orEmpty() }}"
        is IPlatformComment -> "comment:${item.author.url}|${item.date}|${item.message}"
        else -> "${item::class.java.name}:${item.hashCode()}"
    }

    private fun PagerBatch.toSearchResult() = GrayjayPluginSearchResult(
        videos = videos,
        channels = channels,
        playlists = playlists,
        continuationId = continuationId,
        hasMore = hasMore,
    )

    private fun PagerBatch.toChannelPage() = GrayjayChannelPage(
        videos = videos,
        playlists = playlists,
        continuationId = continuationId,
        hasMore = hasMore,
    )

    private fun PagerBatch.toVideoPage(limit: Int = Int.MAX_VALUE) = GrayjayVideoPage(
        videos = videos.take(limit),
        continuationId = continuationId,
        hasMore = hasMore,
    )

    private fun PagerBatch.toCommentPage() = GrayjayCommentPage(
        comments = comments,
        continuationId = continuationId,
        hasMore = hasMore,
    )

    suspend fun installPlugin(configUrl: String): GrayjayPluginMetadata =
        withContext(Dispatchers.IO) {
            require(configUrl.startsWith("https://", ignoreCase = true)) {
                "Source configuration URLs must use HTTPS."
            }
            val (configText, scriptText) = downloadPlugin(configUrl)
            val config = SourcePluginConfig.fromJson(configText, configUrl)
            if (enforcePluginSignatures) {
                when (pluginSignatureState(config.scriptSignature, config.scriptPublicKey)) {
                    PluginSignatureState.Unsigned -> Unit
                    PluginSignatureState.Incomplete -> error(
                        "Plugin signature metadata is incomplete for ${config.name}.",
                    )
                    PluginSignatureState.Signed -> if (!config.validate(scriptText)) {
                        pendingUntrustedPlugins.entries.removeAll {
                            it.value.config.sourceUrl == configUrl
                        }
                        val token = UUID.randomUUID().toString()
                        pendingUntrustedPlugins[token] = PendingUntrustedPlugin(
                            config = config,
                            configText = configText,
                            scriptText = scriptText,
                        )
                        throw GrayjaySignatureMismatchException(
                            GrayjayUntrustedPlugin(
                                token = token,
                                pluginId = config.id,
                                pluginName = config.name,
                                publisher = config.author,
                                publisherUrl = config.authorUrl,
                                configUrl = configUrl,
                                publicKeyFingerprint = config.scriptPublicKey.orEmpty().fingerprint(),
                            ),
                        )
                    }
                }
            }
            finishPluginInstallation(config, configText, scriptText)
        }

    suspend fun trustInstallPlugin(token: String): GrayjayPluginMetadata =
        withContext(Dispatchers.IO) {
            val pending = pendingUntrustedPlugins.remove(token)
                ?: error("The pending untrusted source is no longer available. Please add it again.")
            finishPluginInstallation(
                pending.config,
                pending.configText,
                pending.scriptText,
                trustSignatureMismatch = true,
            )
        }

    fun discardUntrustedPlugin(token: String) {
        pendingUntrustedPlugins.remove(token)
    }

    /** Drops pagers/comment handles without disabling clients or interrupting active playback. */
    fun resetTransientSessions() {
        pagerSessions.clear()
        commentHandles.clear()
        youtubeReleases.clear()
    }

    fun clearPlugin(alias: String, pluginId: String) {
        invalidateRuntimeClient(pluginId, alias)
        clearPluginTrust(pluginId)
        val root = pluginDirectory.canonicalFile
        val target = File(root, pluginId).canonicalFile
        if (target.parentFile == root) target.deleteRecursively()
    }

    fun setPluginSettings(pluginId: String, settings: Map<String, String?>) {
        val json = JSONObject().apply {
            settings.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) }
        }
        pluginSettings.edit().putString(profileKey(pluginId), json.toString()).apply()
        invalidateRuntimeClient(pluginId)
    }

    fun setProfile(profileId: String) {
        if (this.profileId == profileId) return
        val obsolete = clientEpoch.invalidate {
            clients.values.toList().also {
                clients.clear()
                sourceAliases.clear()
                invalidateContentCaches()
                commentHandles.clear()
                this.profileId = profileId
            }
        }
        obsolete.forEach { runCatching { it.disable() } }
    }

    fun invalidateContentCaches() {
        pagerSessions.clear()
        storyboardCache.clear()
        storyboardFailures.clear()
        storyboardDurations.clear()
        resolvedVideoDetails.clear()
    }

    fun clearProfileData(targetProfileId: String) {
        if (targetProfileId.isBlank() || targetProfileId == profileId) return
        GrayjayPluginAuthStore.clearProfile(appContext, targetProfileId)
        val prefix = "$targetProfileId:"
        pluginSettings.edit().apply {
            pluginSettings.all.keys.filter { it.startsWith(prefix) }.forEach(::remove)
        }.apply()
    }

    fun reloadAuthentication(alias: String, pluginId: String) {
        invalidateContentCaches()
        invalidateRuntimeClient(pluginId, alias)
        if (isAuthenticated(pluginId)) {
            val settings = loadPluginSettings(pluginId)
            if (settings.remove("composeLegacyAgeFallback") != null) {
                val json = JSONObject().apply {
                    settings.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) }
                }
                pluginSettings.edit().putString(profileKey(pluginId), json.toString()).apply()
            }
        }
    }

    fun isAuthenticated(pluginId: String): Boolean =
        GrayjayPluginAuthStore.has(appContext, profileId, pluginId)

    fun clearAuthentication(alias: String, pluginId: String) {
        GrayjayPluginAuthStore.clear(appContext, profileId, pluginId)
        reloadAuthentication(alias, pluginId)
    }

    fun release() {
        val obsolete = clientEpoch.invalidate {
            clients.values.toList().also {
                clients.clear()
                sourceAliases.clear()
            }
        }
        obsolete.forEach { runCatching { it.disable() } }
        pendingUntrustedPlugins.clear()
        pagerSessions.clear()
        storyboardCache.clear()
        storyboardFailures.clear()
        storyboardDurations.clear()
        resolvedVideoDetails.clear()
    }

    suspend fun loadStoryboard(
        sourceId: String,
        contentUrl: String,
        endpoint: PluginEndpoint,
        forceRefresh: Boolean = false,
    ): GrayjayStoryboard? = withContext(Dispatchers.IO) {
        if (endpoint.pluginId != YOUTUBE_PLUGIN_ID) return@withContext null
        if (forceRefresh) {
            val videoId = youtubeVideoId(contentUrl)
            if (videoId != null) {
                val key = "$profileId:$videoId"
                storyboardCache.remove(key)
                storyboardFailures.remove(key)
            }
        }
        val duration = storyboardDurations[storyboardCacheKey(contentUrl)] ?: 0L
        loadYouTubeStoryboard(contentUrl, duration)
    }

    private fun loadYouTubeStoryboard(
        contentUrl: String,
        durationSeconds: Long,
    ): GrayjayStoryboard? {
        val videoId = youtubeVideoId(contentUrl) ?: return null
        val lookupProfile = profileId
        val cacheKey = "$lookupProfile:$videoId"
        val now = System.currentTimeMillis()
        storyboardCache[cacheKey]?.takeIf {
            now - it.cachedAtMs < STORYBOARD_CACHE_TTL_MS
        }?.let { return it.storyboard }
        storyboardFailures[cacheKey]?.takeIf {
            now - it < STORYBOARD_FAILURE_TTL_MS
        }?.let { return null }

        val storyboard = runCatching {
            // Use the same profile-scoped auth/cookie machinery as the JS source host.
            // Storyboard sprite URLs themselves are signed and are then cached by Glide.
            val descriptor = StatePlugins.instance.getPlugin(YOUTUBE_PLUGIN_ID)
            // The global descriptor can outlive a profile switch or source logout.
            val auth = descriptor?.let {
                GrayjayPluginAuthStore.load(appContext, lookupProfile, YOUTUBE_PLUGIN_ID)
            }
            val watchUrl = "https://www.youtube.com/watch?v=$videoId" +
                "&hl=en&bpctr=9999999999&has_verified=1"
            val authenticatedHtml = auth?.let {
                runCatching {
                    val http = JSHttpClient(
                        jsClient = null,
                        auth = auth,
                        captcha = null,
                        config = descriptor.config,
                    ).apply {
                        user_agent = auth.userAgent?.takeIf { it.isNotBlank() }
                            ?: STORYBOARD_USER_AGENT
                        rebuildClient { builder ->
                            builder
                                .connectTimeout(Duration.ofSeconds(3))
                                .readTimeout(Duration.ofSeconds(4))
                                .callTimeout(Duration.ofSeconds(5))
                        }
                    }
                    http.get(
                        watchUrl,
                        hashMapOf("Accept-Language" to "en-US,en;q=0.9"),
                    ).takeIf { response -> response.isOk }
                        ?.body
                        ?.use { body -> body.string() }
                }.onFailure { error ->
                    Log.d(TAG, "Authenticated storyboard watch page unavailable; using public page.", error)
                }.getOrNull()
            }
            val html = authenticatedHtml ?: client.newCall(
                Request.Builder()
                    .url(watchUrl)
                    .header("User-Agent", STORYBOARD_USER_AGENT)
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Cookie", "CONSENT=YES+cb")
                    .get()
                    .build(),
            ).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body.string()
            }
            html?.let { YouTubeStoryboardParser.parseWatchHtml(it, durationSeconds) }
        }.onFailure { error ->
            Log.d(TAG, "Storyboard lookup failed for YouTube video $videoId.", error)
        }.getOrNull()

        if (storyboard == null) {
            storyboardFailures[cacheKey] = now
        } else {
            storyboardFailures.remove(cacheKey)
            storyboardCache[cacheKey] = CachedStoryboard(storyboard, now)
        }
        return storyboard
    }

    private fun youtubeScheduledStartMs(contentUrl: String): Long? = runCatching {
        client.newCall(
            Request.Builder()
                .url(contentUrl)
                .header("User-Agent", STORYBOARD_USER_AGENT)
                .header("Accept-Language", videoTitleLanguageTag)
                .header("Cookie", "CONSENT=YES+cb")
                .get()
                .build(),
        ).execute().use { response ->
            if (!response.isSuccessful) return@use null
            parseYouTubeScheduledStartMs(response.body.string())
        }
    }.onFailure { error ->
        Log.d(TAG, "Could not inspect YouTube live schedule.", error)
    }.getOrNull()

    private fun storyboardCacheKey(contentUrl: String): String =
        "$profileId:${youtubeVideoId(contentUrl).orEmpty()}"

    private fun videoDetailsCacheKey(sourceId: String, contentUrl: String): String =
        "$profileId:$sourceId:$contentUrl"

    private fun cachedYouTubeStoryboard(contentUrl: String): GrayjayStoryboard? {
        val cacheKey = storyboardCacheKey(contentUrl)
        val now = System.currentTimeMillis()
        return storyboardCache[cacheKey]
            ?.takeIf { now - it.cachedAtMs < STORYBOARD_CACHE_TTL_MS }
            ?.storyboard
    }

    private fun youtubeVideoId(url: String): String? {
        val parsed = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return null
        val host = parsed.host?.lowercase(Locale.ROOT).orEmpty()
        val candidate = when {
            host == "youtu.be" || host.endsWith(".youtu.be") -> parsed.pathSegments.firstOrNull()
            host == "youtube.com" || host.endsWith(".youtube.com") -> {
                parsed.getQueryParameter("v")
                    ?: parsed.pathSegments.zipWithNext().firstOrNull { (prefix, _) ->
                        prefix in setOf("shorts", "embed", "live")
                    }?.second
            }
            else -> null
        }
        return candidate?.takeIf { it.matches(YOUTUBE_VIDEO_ID_REGEX) }
    }

    private suspend fun getOrLoad(alias: String, endpoint: PluginEndpoint): JSClient =
        clients[alias] ?: readWithSession(alias, endpoint) { it }

    // Both enable() itself and an already running plugin can report a signed-out
    // session. Retry the original read once, never a write, and never another profile.
    private suspend fun <T> readWithSession(alias: String, endpoint: PluginEndpoint, read: (JSClient) -> T): T {
        val generation = clientEpoch.snapshot()
        val owner = clientEpoch.current(generation) { profileId }
        val session = if (endpoint.pluginId == YOUTUBE_PLUGIN_ID)
            GrayjayPluginAuthStore.session(appContext, owner, YOUTUBE_PLUGIN_ID) else null
        var parent: JSClient? = null
        try {
            return read(loadClient(alias, endpoint, generation).also { parent = it })
        } catch (error: ScriptLoginRequiredException) {
            if (session == null || !youtubeSessionRejected(error.message.orEmpty())) throw error
            currentCoroutineContext().ensureActive()
            clientEpoch.current(generation) { Unit }
            val stale = parent
            // Another runtime may already have renewed this same login.
            if (stale == null || stale.descriptor.getAuth() == session.auth) {
                val renewed = YoutubeSessionRenewal.gate.refresh(owner, session,
                    current = { GrayjayPluginAuthStore.session(appContext, owner, YOUTUBE_PLUGIN_ID) },
                    rotate = YoutubeSessionRenewal::rotate,
                    commit = { refreshed -> clientEpoch.current(generation) {
                        GrayjayPluginAuthStore.saveRotation(appContext, owner, YOUTUBE_PLUGIN_ID, session, refreshed)
                    } })
                if (!renewed) throw error
            }
            currentCoroutineContext().ensureActive()
            val removed = clientEpoch.current(generation) {
                stale != null && clients.remove(alias, stale)
            }
            if (removed) runCatching { stale?.disable() }
            val latest = GrayjayPluginAuthStore.session(appContext, owner, YOUTUBE_PLUGIN_ID)
            if (latest == null || latest.loginId != session.loginId) throw SourceSessionChangedException()
            val replacement = loadClient(alias, endpoint, generation)
            if (replacement.descriptor.getAuth() != latest.auth) throw SourceSessionChangedException()
            return read(replacement)
        }
    }

    private suspend fun loadClient(alias: String, endpoint: PluginEndpoint, generation: Long): JSClient {
        NativeHttpRuntime.ensureInitialized(appContext)
        clientEpoch.current(generation) { clients[alias] }?.let { return it }
        return loadMutex.withLock {
            val currentProfile = clientEpoch.current(generation) {
                clients[alias] to profileId
            }
            currentProfile.first?.let { return@withLock it }
            val (config, configText, scriptText) = loadPluginPayload(endpoint)
            currentCoroutineContext().ensureActive()
            cachePlugin(config.id, configText, scriptText)
            val auth = GrayjayPluginAuthStore.load(appContext, currentProfile.second, config.id)
            val descriptor = SourcePluginDescriptor(
                config,
                auth = auth,
                flags = listOf(SourcePluginDescriptor.FLAG_EMBEDDED),
                settings = youtubeAuthenticatedSettings(loadPluginSettings(config.id, currentProfile.second),
                    authenticatedYoutubePlayback && config.id == YOUTUBE_PLUGIN_ID && auth != null).apply {
                    // For You must remain the account's Home, including an honestly empty Home
                    // when watch history is disabled. Charts have their own dedicated tab.
                    if (config.id == YOUTUBE_PLUGIN_ID) put("fallback_home_trending", "false")
                },
            )
            val runtimeScript = scriptText.withComposeCompatibility(endpoint.pluginId).let {
                if (authenticatedYoutubePlayback && config.id == YOUTUBE_PLUGIN_ID && auth != null) it.withAuthenticatedYoutubeSearch() else it
            }
            val plugin = JSClient(appContext, descriptor, null, runtimeScript)
            try {
                clientEpoch.current(generation) { Unit }
                plugin.initialize()
                plugin.enable()
                currentCoroutineContext().ensureActive()
                clientEpoch.current(generation) {
                    StatePlugins.instance.register(descriptor, runtimeScript)
                    clients[alias] = plugin
                    sourceAliases[plugin.id] = alias
                }
                plugin
            } catch (error: Throwable) {
                runCatching { plugin.disable() }
                throw error
            }
        }
    }

    private fun invalidateRuntimeClient(pluginId: String, alias: String? = null) {
        val obsolete = clientEpoch.invalidate {
            val knownAlias = sourceAliases.remove(pluginId)
            listOfNotNull(alias, knownAlias).distinct().mapNotNull(clients::remove)
        }
        obsolete.forEach { runCatching { it.disable() } }
    }

    private fun downloadPlugin(configUrl: String): Pair<String, String> {
        val configText = executeFreshText(configUrl)
        val config = SourcePluginConfig.fromJson(configText, configUrl)
        return configText to executeFreshText(config.absoluteScriptUrl)
    }

    private fun finishPluginInstallation(
        config: SourcePluginConfig,
        configText: String,
        scriptText: String,
        trustSignatureMismatch: Boolean = false,
    ): GrayjayPluginMetadata {
        cachePlugin(config.id, configText, scriptText)
        if (trustSignatureMismatch) {
            trustPluginPayload(config.id, configText, scriptText)
        } else {
            clearPluginTrust(config.id)
        }
        invalidateRuntimeClient(config.id)
        val companionConfiguration = loadOptionalCompanionConfiguration(config.sourceUrl.orEmpty())
        return GrayjayPluginMetadata(
            pluginId = config.id,
            name = config.name,
            description = config.description,
            configUrl = config.sourceUrl.orEmpty(),
            iconUrl = config.absoluteIconUrl.orEmpty(),
            version = config.version,
            warnings = config.getWarnings(scriptText).map { (title, detail) ->
                "$title: $detail"
            },
            filterGroups = companionConfiguration?.let(::parseFilterGroups).orEmpty(),
            imageRequestHeaders = companionConfiguration
                ?.let(::parseImageRequestHeaders)
                .orEmpty(),
        )
    }

    private fun loadOptionalCompanionConfiguration(configUrl: String): String? {
        if (configUrl.isBlank()) return null
        val companionUrl = runCatching { URI(configUrl).resolve("grayjoy.conf").toString() }
            .getOrNull()
            ?: return null
        val response = runCatching {
            client.newCall(
                Request.Builder()
                    .url(cacheBustedUrl(companionUrl))
                    .header("Cache-Control", "no-cache, no-store")
                    .header("Pragma", "no-cache")
                    .get()
                    .build(),
            ).execute()
        }.getOrNull() ?: return null
        return response.use {
            if (!it.isSuccessful) return@use null
            it.body.string()
        }
    }

    private fun executeText(url: String): String {
        val response = client.newCall(Request.Builder().url(url).get().build()).execute()
        response.use {
            if (!it.isSuccessful) error("Plugin request failed (${it.code}) for $url")
            return it.body.string()
        }
    }

    private fun executeFreshText(url: String): String {
        val request = Request.Builder()
            .url(cacheBustedUrl(url))
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
            .get()
            .build()
        val response = client.newCall(request).execute()
        response.use {
            if (!it.isSuccessful) error("Plugin request failed (${it.code}) for $url")
            return it.body.string()
        }
    }

    private fun cacheBustedUrl(url: String): String {
        val fragmentIndex = url.indexOf('#')
        val base = if (fragmentIndex >= 0) url.substring(0, fragmentIndex) else url
        val fragment = if (fragmentIndex >= 0) url.substring(fragmentIndex) else ""
        val separator = if ('?' in base) '&' else '?'
        return "$base${separator}_grayjoy=${System.currentTimeMillis()}$fragment"
    }

    private fun cachedPlugin(id: String): Pair<String, String>? {
        val directory = File(pluginDirectory, id)
        val atomicPayload = AtomicFile(File(directory, "payload.json"))
        runCatching {
            atomicPayload.openRead().bufferedReader().use { reader ->
                val json = JSONObject(reader.readText())
                json.getString("config") to json.getString("script")
            }
        }.getOrNull()?.let { return it }
        val config = File(directory, "config.json")
        val script = File(directory, "script.js")
        if (!config.isFile || !script.isFile) return null
        return config.readText() to script.readText()
    }

    private fun cachePlugin(id: String, config: String, script: String) {
        val directory = File(pluginDirectory, id).apply { mkdirs() }
        val atomicPayload = AtomicFile(File(directory, "payload.json"))
        val output = atomicPayload.startWrite()
        try {
            output.write(
                JSONObject()
                    .put("config", config)
                    .put("script", script)
                    .toString()
                    .toByteArray(),
            )
            atomicPayload.finishWrite(output)
        } catch (error: Throwable) {
            atomicPayload.failWrite(output)
            throw error
        }
        // Keep the legacy files for diagnostics and compatibility with older Grayjoy builds. The
        // runtime reads the atomically committed payload above, never a half-written pair.
        runCatching {
            File(directory, "config.json").writeText(config)
            File(directory, "script.js").writeText(script)
        }.onFailure { error ->
            Log.w(TAG, "Could not update legacy diagnostic files for plugin $id.", error)
        }
    }

    private fun loadPluginSettings(pluginId: String, targetProfile: String = profileId): HashMap<String, String?> {
        val json = runCatching {
            val raw = pluginSettings.getString("$targetProfile:$pluginId", null)
                ?: if (targetProfile == "main") pluginSettings.getString(pluginId, "{}") else "{}"
            JSONObject(raw ?: "{}")
        }.getOrElse { JSONObject() }
        return hashMapOf<String, String?>().apply {
            json.keys().forEach { key ->
                this[key] = if (json.isNull(key)) null else json.optString(key)
            }
        }
    }

    private fun profileKey(pluginId: String) = "$profileId:$pluginId"

    private fun String.withComposeCompatibility(pluginId: String): String {
        if (pluginId != YOUTUBE_PLUGIN_ID) return this
        var patched = withYoutubeMusicMetadata().replace(
            "true/*_settings?.use_session_client*/ && canBatchDummy",
            "!(_settings?.composeLegacyAgeFallback) && canBatchDummy",
        )
        if (preferOriginalVideoTitles) return patched

        val locale = Locale.forLanguageTag(videoTitleLanguageTag)
        val language = locale.language.takeIf(String::isNotBlank) ?: "en"
        val region = locale.country.takeIf(String::isNotBlank) ?: when (language) {
            "it" -> "IT"
            "de" -> "DE"
            "es" -> "ES"
            "fr" -> "FR"
            "pt" -> "PT"
            "ru" -> "RU"
            "tr" -> "TR"
            "ja" -> "JP"
            "ko" -> "KR"
            "zh" -> "CN"
            else -> "US"
        }
        val displayRegion = "$language-$region"
        patched = patched
            .replace("var langDisplayRegion = \"en-US\";", "var langDisplayRegion = \"$displayRegion\";")
            .replace("var langDisplay = \"en\";", "var langDisplay = \"$language\";")
            .replace("var langRegion = \"US\";", "var langRegion = \"$region\";")
            .replace("PREF=hl=en&gl=US", "PREF=hl=$language&gl=$region")
            .replace("en-US, en;q=0.9", "$displayRegion, $language;q=0.9")
            .replace("en-US,en;q=0.9", "$displayRegion,$language;q=0.9")
            .replace("\"Accept-Language\": \"en-US\"", "\"Accept-Language\": \"$displayRegion\"")
            .replace("[\"Accept-Language\"] = \"en-US\"", "[\"Accept-Language\"] = \"$displayRegion\"")
        return patched
    }

    private fun IPlatformVideo.toSearchItem(alias: String, pluginId: String) = GrayjaySearchItem(
        id = url,
        url = url,
        sourceId = alias,
        pluginId = pluginId,
        title = name,
        authorName = author.name,
        authorUrl = author.url,
        authorThumbnailUrl = author.thumbnail,
        thumbnailUrl = thumbnails.getHQThumbnail(),
        durationSeconds = duration,
        viewCount = viewCount,
        datetime = datetime,
        isLive = isLive,
        isShort = isShort || url.contains("/shorts/", ignoreCase = true),
        playbackTimeSeconds = playbackTime,
        playbackDate = playbackDate,
    )

    private fun IPlatformChannelContent.toSearchChannel(
        alias: String,
        pluginId: String,
    ) = GrayjaySearchChannel(
        id = url.ifBlank { id.value.orEmpty() },
        url = url,
        sourceId = alias,
        pluginId = pluginId,
        name = name,
        thumbnailUrl = thumbnail,
        subscribers = subscribers,
    )

    private fun IPlatformPlaylist.toSearchPlaylist(
        alias: String,
        pluginId: String,
    ) = GrayjaySearchPlaylist(
        id = url.ifBlank { id.value.orEmpty() },
        url = url,
        sourceId = alias,
        pluginId = pluginId,
        title = name,
        author = author.name,
        thumbnailUrl = thumbnail,
        videoCount = videoCount,
    )

    private fun Array<IVideoSource>.bestVideoUrl(
        preferredLanguage: String?,
        preferOriginal: Boolean,
    ): IVideoUrlSource? =
        filterIsInstance<IVideoUrlSource>()
            .filter { it.getVideoUrl().isNotBlank() }
            .selectPreferredVideoSource(preferredLanguage, preferOriginal)

    private fun <T : IVideoSource> List<T>.bestSource(): T? =
        maxWithOrNull(
            compareBy<T> { it.priority }
                .thenBy { it.height }
                .thenBy { it.bitrate ?: 0 },
        )

    private fun <T : IVideoSource> List<T>.selectPreferredVideoSource(
        preferredLanguage: String?,
        preferOriginal: Boolean,
    ): T? = selectPreferredVideoSourceIndex(
        sources = map { source ->
            VideoSourcePreference(
                language = source.language,
                isOriginal = source.original == true,
                isPriority = source.priority,
                height = source.height,
                bitrate = source.bitrate ?: 0,
            )
        },
        preferredLanguage = preferredLanguage,
        preferOriginal = preferOriginal,
    )?.let(::get)

    /**
     * Mirrors legacy Grayjay's audio-source hierarchy: priority sources, original audio when
     * requested, the configured primary language when present, English, then the best remaining
     * rendition. Keeping language in this decision prevents same-bitrate dubbed tracks from
     * replacing the original merely because the plugin returned them later.
     */
    private fun List<IAudioSource>.selectPreferredAudioSource(
        preferredLanguage: String?,
        preferOriginal: Boolean,
    ): IAudioSource? = selectPreferredAudioSourceIndex(
        sources = map { source ->
            AudioSourcePreference(
                language = source.language,
                isOriginal = source.original,
                isPriority = source.priority,
                bitrate = source.bitrate,
            )
        },
        preferredLanguage = preferredLanguage,
        preferOriginal = preferOriginal,
    )?.let(::get)

    private data class ResolvedRequest(
        val url: String,
        val headers: Map<String, String>,
    )

    private fun IVideoSource.resolveRequest(url: String): ResolvedRequest {
        val modified = (this as? JSSource)
            ?.getRequestModifier()
            ?.let { modifier -> runCatching { modifier.modifyRequest(url, emptyMap()) }.getOrNull() }
        return ResolvedRequest(
            url = modified?.url?.takeIf(String::isNotBlank) ?: url,
            headers = modified?.headers.orEmpty(),
        )
    }

    private fun IAudioSource.resolveRequest(url: String): ResolvedRequest {
        val modified = (this as? JSSource)
            ?.getRequestModifier()
            ?.let { modifier -> runCatching { modifier.modifyRequest(url, emptyMap()) }.getOrNull() }
        return ResolvedRequest(
            url = modified?.url?.takeIf(String::isNotBlank) ?: url,
            headers = modified?.headers.orEmpty(),
        )
    }

    /**
     * Old Grayjay does not play YouTube's VideoUrlRangeSource as one progressive response.
     * It uses the supplied initialization/index byte ranges to create an on-demand DASH
     * manifest, allowing Media3 to request bounded media ranges without CDN backoff stalls.
     */
    private fun IVideoUrlSource.rangeDashManifestOrNull(
        audioSource: IAudioUrlSource?,
    ): String? {
        val rangeVideo = this as? JSVideoUrlRangeSource ?: return null
        if (!rangeVideo.hasItag) return null
        val rangeAudio = when (audioSource) {
            null -> null
            is JSAudioUrlRangeSource -> audioSource.takeIf { it.hasItag } ?: return null
            else -> return null
        }
        return runCatching {
            DashBuilder.generateOnDemandDash(
                rangeVideo,
                rangeVideo.getVideoUrl(),
                rangeAudio,
                rangeAudio?.getAudioUrl(),
                null,
                null,
            )
        }.onFailure { error ->
            Log.w(TAG, "Failed to create range-based DASH manifest; using progressive media.", error)
        }.getOrNull()
    }

    private fun IVideoSource.dataSourceFactoryOrNull(): HttpDataSource.Factory? {
        val jsSource = this as? JSSource ?: return null
        if (!jsSource.requiresCustomDatasource) return null
        val requestExecutor = jsSource.getRequestExecutor()
        val requestModifier = jsSource.getRequestModifier()
        val secondaryExecutor = (this as? JSDashManifestMergingRawSource)
            ?.audio
            ?.getRequestExecutor()
        return if (requestExecutor == null && requestModifier == null && secondaryExecutor == null) {
            null
        } else {
            JSHttpDataSource.Factory()
                .setRequestExecutor(requestExecutor)
                .setRequestExecutor2(secondaryExecutor)
                .setRequestModifier(requestModifier)
        }
    }

    private fun IAudioSource.dataSourceFactoryOrNull(): HttpDataSource.Factory? {
        val jsSource = this as? JSSource ?: return null
        if (!jsSource.requiresCustomDatasource) return null
        val requestExecutor = jsSource.getRequestExecutor()
        val requestModifier = jsSource.getRequestModifier()
        return if (requestExecutor == null && requestModifier == null) null else {
            JSHttpDataSource.Factory()
                .setRequestExecutor(requestExecutor)
                .setRequestModifier(requestModifier)
        }
    }

    private fun IPlatformComment.toComment(source: SourcePagerSession): GrayjayComment {
        val (likes, _) = rating.counts()
        val commentId = source.commentClient?.let { client ->
            UUID.randomUUID().toString().also { id ->
                commentHandles[id] = CommentHandle(
                    comment = this,
                    client = client,
                    sourceId = source.sourceId,
                    pluginId = source.pluginId,
                )
                if (commentHandles.size > MAX_COMMENT_HANDLES) {
                    commentHandles.keys.firstOrNull()?.let(commentHandles::remove)
                }
            }
        }.orEmpty()
        return GrayjayComment(
            id = commentId,
            author = author.name,
            authorThumbnailUrl = author.thumbnail,
            message = message,
            age = formatRelativeDate(date, Locale.forLanguageTag(videoTitleLanguageTag)),
            likeCount = likes,
            replyCount = replyCount,
        )
    }
}

internal fun <T> interleaveSourceResults(sourceResults: List<List<T>>): List<T> {
    val largestSource = sourceResults.maxOfOrNull(List<T>::size) ?: return emptyList()
    return buildList(sourceResults.sumOf(List<T>::size)) {
        repeat(largestSource) { index ->
            sourceResults.forEach { results ->
                results.getOrNull(index)?.let(::add)
            }
        }
    }
}

internal enum class PluginSignatureState {
    Unsigned,
    Signed,
    Incomplete,
}

internal fun pluginSignatureState(
    signature: String?,
    publicKey: String?,
): PluginSignatureState {
    val hasSignature = !signature.isNullOrBlank()
    val hasPublicKey = !publicKey.isNullOrBlank()
    return when {
        !hasSignature && !hasPublicKey -> PluginSignatureState.Unsigned
        hasSignature && hasPublicKey -> PluginSignatureState.Signed
        else -> PluginSignatureState.Incomplete
    }
}

data class PluginEndpoint(
    val pluginId: String,
    val configUrl: String,
    val iconUrl: String = "",
    val configAssetPath: String? = null,
    val imageRequestHeaders: Map<String, String> = emptyMap(),
)

private fun IRating.counts(): Pair<Long?, Long?> = when (this) {
    is RatingLikes -> likes to null
    is RatingLikeDislikes -> likes to dislikes
    is RatingScaler -> null to null
    else -> null to null
}

private fun subtitleMimeType(format: String?): String {
    val normalized = format?.trim()?.lowercase()?.substringBefore(';').orEmpty()
    return when (normalized) {
        "vtt", "webvtt" -> "text/vtt"
        "srt", "subrip" -> "application/x-subrip"
        "ttml", "dfxp", "xml", "text/xml" -> "application/ttml+xml"
        "ssa", "ass" -> "text/x-ssa"
        "text/vtt", "application/x-subrip", "application/ttml+xml", "text/x-ssa" ->
            normalized
        else -> "text/vtt"
    }
}

private fun inferStreamType(url: String): GrayjayStreamType {
    val normalized = url.substringBefore('?').substringBefore('#').lowercase()
    return when {
        normalized.endsWith(".m3u8") -> GrayjayStreamType.Hls
        normalized.endsWith(".mpd") -> GrayjayStreamType.Dash
        else -> GrayjayStreamType.Progressive
    }
}

/** [locale] is the language chosen in the app, which can differ from the device default. */
fun formatRelativeDate(value: OffsetDateTime?, locale: Locale = Locale.getDefault()): String {
    if (value == null || value == OffsetDateTime.MIN || value == OffsetDateTime.MAX) return ""
    val now = OffsetDateTime.now()
    val hours = ChronoUnit.HOURS.between(value, now).coerceAtLeast(0)
    if (locale.language == Locale.ITALIAN.language) {
        val months = hours / (24 * 30)
        val years = hours / (24 * 365)
        return when {
            hours < 1 -> "adesso"
            hours < 24 -> "${hours} h fa"
            hours < 24 * 7 -> "${hours / 24} g fa"
            hours < 24 * 30 -> "${hours / (24 * 7)} sett fa"
            hours < 24 * 365 -> if (months == 1L) "1 mese fa" else "$months mesi fa"
            else -> if (years == 1L) "1 anno fa" else "$years anni fa"
        }
    }
    return when {
        hours < 1 -> "just now"
        hours < 24 -> "${hours}h ago"
        hours < 24 * 7 -> "${hours / 24}d ago"
        hours < 24 * 30 -> "${hours / (24 * 7)}w ago"
        hours < 24 * 365 -> "${hours / (24 * 30)}mo ago"
        else -> "${hours / (24 * 365)}y ago"
    }
}

private fun String.fingerprint(): String = MessageDigest.getInstance("SHA-256")
    .digest(toByteArray())
    .take(8)
    .joinToString(":") { byte -> "%02X".format(byte.toInt() and 0xFF) }

private fun String.youtubePlaylistId(): String? = runCatching {
    android.net.Uri.parse(this).getQueryParameter("list")
}.getOrNull()

private fun Throwable.userImportMessage(): String {
    Log.w("AccountImport", "A source item could not be imported", this)
    return localizedMessage?.takeIf(String::isNotBlank) ?: javaClass.simpleName
}

private inline fun <T> runUserImportCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (error: CancellationException) {
    throw error
} catch (error: Throwable) {
    Result.failure(error)
}

internal suspend fun <T> drainUniquePager(
    pager: IPager<*>,
    maxItems: Int,
    maxPages: Int,
    maxConsecutiveEmptyPages: Int,
    itemOf: (Any?) -> T?,
    keyOf: (T) -> String,
    onProgress: (Int) -> Unit = {},
    onFailure: (Throwable) -> Unit = {},
): List<T> {
    val items = linkedMapOf<String, T>()
    var pages = 0
    var consecutiveEmptyPages = 0
    while (pages < maxPages && items.size < maxItems) {
        currentCoroutineContext().ensureActive()
        val results = runUserImportCatching { pager.getResults() }
            .onFailure(onFailure)
            .getOrNull()
            ?: break
        val sizeBeforePage = items.size
        results
            .mapNotNull(itemOf)
            .forEach { item ->
                val key = keyOf(item)
                if (key.isNotBlank() && key !in items) items[key] = item
            }
        pages += 1
        onProgress(items.size)
        consecutiveEmptyPages = if (items.size == sizeBeforePage) {
            consecutiveEmptyPages + 1
        } else {
            0
        }
        if (
            items.size >= maxItems ||
            consecutiveEmptyPages >= maxConsecutiveEmptyPages.coerceAtLeast(1)
        ) {
            break
        }
        currentCoroutineContext().ensureActive()
        val hasMore = runUserImportCatching { pager.hasMorePages() }
            .onFailure(onFailure)
            .getOrNull()
            ?: break
        if (!hasMore) break
        currentCoroutineContext().ensureActive()
        if (runUserImportCatching { pager.nextPage() }.onFailure(onFailure).isFailure) break
    }
    return items.values.take(maxItems)
}

private suspend fun GrayjayPluginBackend.drainVideoPager(
    pager: IPager<*>,
    maxItems: Int,
    maxPages: Int,
    stopAtKnownUrls: Set<String> = emptySet(),
    onProgress: (Int) -> Unit = {},
    onFailure: (Throwable) -> Unit = {},
): List<IPlatformVideo> {
    if (stopAtKnownUrls.isEmpty()) return drainUniquePager(
        pager = pager,
        maxItems = maxItems,
        maxPages = maxPages,
        maxConsecutiveEmptyPages = MAX_USER_IMPORT_EMPTY_PAGES,
        itemOf = { item -> item as? IPlatformVideo },
        keyOf = { video -> video.url.ifBlank { video.id.value.orEmpty() } },
        onProgress = onProgress,
        onFailure = onFailure,
    )

    val imported = linkedMapOf<String, IPlatformVideo>()
    var pages = 0
    while (pages < maxPages && imported.size < maxItems) {
        currentCoroutineContext().ensureActive()
        val results = runUserImportCatching { pager.getResults() }
            .onFailure(onFailure)
            .getOrNull()
            ?: break
        var reachedKnownItem = false
        for (item in results) {
            val video = item as? IPlatformVideo ?: continue
            val key = video.url.ifBlank { video.id.value.orEmpty() }
            if (key in stopAtKnownUrls) {
                reachedKnownItem = true
                break
            }
            if (key.isNotBlank()) imported.putIfAbsent(key, video)
            if (imported.size >= maxItems) break
        }
        pages += 1
        onProgress(imported.size)
        if (reachedKnownItem || imported.size >= maxItems) break
        val hasMore = runUserImportCatching { pager.hasMorePages() }
            .onFailure(onFailure)
            .getOrNull()
            ?: break
        if (!hasMore) break
        if (runUserImportCatching { pager.nextPage() }.onFailure(onFailure).isFailure) break
    }
    return imported.values.toList()
}
