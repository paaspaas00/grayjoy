package com.futo.platformplayer.compose

import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.backend.NewPipeYoutubeContentBackend
import com.futo.platformplayer.backend.NewPipeYoutubePlaybackBackend
import com.futo.platformplayer.backend.YoutubeChartCategory
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class YoutubeChartsProbeTest {
    @Test fun probeAllCategoriesForTheDeviceCountry() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val playback = NewPipeYoutubePlaybackBackend()
        playback.configureLanguage(context.resources.configuration.locales[0].toLanguageTag())
        val backend = NewPipeYoutubeContentBackend(playback::ensureInitialized)
        val country = youtubeChartCountry(context)
        val results = JSONArray()
        var usable = 0
        for (category in YoutubeChartCategory.entries) {
            val result = JSONObject().put("category", category.name).put("country", country)
            val started = System.nanoTime()
            try {
                val page = withTimeout(60_000) { backend.loadChart(category, country) }
                if (page.videos.isNotEmpty()) usable++
                result.put("count", page.videos.size).put("liveCount", page.videos.count { it.isLive })
                    .put("hasMore", page.hasMore).put("items", JSONArray().apply {
                        page.videos.forEach { video -> put(JSONObject().put("title", video.title).put("url", video.url)
                            .put("author", video.authorName).put("views", video.viewCount).put("live", video.isLive)) }
                    })
            } catch (error: Exception) {
                result.put("errorType", error.javaClass.name).put("error", error.message.orEmpty().take(1000))
            }
            result.put("elapsedMs", (System.nanoTime() - started) / 1_000_000)
            results.put(result)
            File(context.getExternalFilesDir(null), "youtube-charts-probe.json").writeText(results.toString(2))
        }
        assertTrue("No usable chart for $country; inspect youtube-charts-probe.json", usable > 0)
    }
}
