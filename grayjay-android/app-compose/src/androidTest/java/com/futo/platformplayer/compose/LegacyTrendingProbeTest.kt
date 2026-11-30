package com.futo.platformplayer.compose

import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.backend.GrayjayPluginBackend
import com.futo.platformplayer.backend.GrayjayVideoPage
import com.futo.platformplayer.backend.NewPipeYoutubeContentBackend
import com.futo.platformplayer.backend.NewPipeYoutubePlaybackBackend
import com.futo.platformplayer.compose.data.ProfileRepository
import com.futo.platformplayer.compose.engine.officialPluginEndpoints
import com.futo.platformplayer.compose.ui.ProfileProtection
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Live, read-only probe: diagnostic fixtures never import or alter the signed-in account. */
class LegacyTrendingProbeTest {
    @Test fun compareBothLegacyEndpoints() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val profiles = ProfileRepository(context)
        val profile = profiles.activeProfileId()
        assumeTrue(profiles.allProfiles().first { it.id == profile }.protection == ProfileProtection.None)
        val results = JSONArray()
        suspend fun probe(name: String, request: suspend () -> GrayjayVideoPage) {
            val started = System.nanoTime()
            val json = JSONObject().put("backend", name)
            try {
                val page = withTimeout(90_000) { request() }
                json.put("count", page.videos.size).put("liveCount", page.videos.count { it.isLive })
                    .put("hasMore", page.hasMore).put("items", JSONArray().apply {
                        page.videos.forEach { video -> put(JSONObject().put("url", video.url).put("title", video.title)
                            .put("author", video.authorName).put("live", video.isLive).put("views", video.viewCount)
                            .put("published", video.datetime?.toString())) }
                    })
            } catch (error: Exception) {
                json.put("errorType", error.javaClass.name).put("error", error.message.orEmpty().take(2000))
            }
            json.put("elapsedMs", (System.nanoTime() - started) / 1_000_000)
            results.put(json)
            File(context.getExternalFilesDir(null), "legacy-trending-probe.json").writeText(results.toString(2))
        }
        val playback = NewPipeYoutubePlaybackBackend()
        playback.configureLanguage(context.resources.configuration.locales[0].toLanguageTag())
        val content = NewPipeYoutubeContentBackend(playback::ensureInitialized)
        probe("NewPipe") { content.loadLegacyTrending() }
        val plugin = GrayjayPluginBackend(context).apply { setProfile(profile) }
        try { probe("Grayjay") { plugin.legacyYoutubeTrending(officialPluginEndpoints.getValue("youtube")) } }
        finally { withContext(Dispatchers.IO) { plugin.release() } }
    }
}
