package com.futo.platformplayer.compose

import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.backend.GrayjayPluginAuthStore
import com.futo.platformplayer.compose.data.ProfileRepository
import com.futo.platformplayer.compose.data.YOUTUBE_ACCOUNT_PLUGIN_ID
import com.futo.platformplayer.compose.ui.ProfileProtection
import com.futo.platformplayer.api.media.platforms.js.internal.JSHttpClient
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.concurrent.TimeUnit

class YoutubeChartsAuthProbeTest {
    @Test fun compareAuthenticationAndCurrentClient() = runBlocking(Dispatchers.IO) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val profiles = ProfileRepository(context)
        val profile = profiles.activeProfileId()
        assumeTrue(profiles.allProfiles().first { it.id == profile }.protection == ProfileProtection.None)
        val auth = GrayjayPluginAuthStore.load(context, profile, YOUTUBE_ACCOUNT_PLUGIN_ID)
        assumeTrue(auth != null)
        val session = JSHttpClient(jsClient = null, auth = auth)
        val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(15, TimeUnit.SECONDS).build()
        fun request(builder: Request.Builder, authenticated: Boolean): Pair<Int, String> {
            val raw = builder.header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36").build()
            val prepared = if (authenticated) session.beforeRequest(raw) else raw
            return http.newCall(prepared).execute().use { it.code to it.body?.string().orEmpty() }
        }
        fun configValue(html: String, key: String): String? = Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"")
            .find(html)?.groupValues?.get(1)
        val chartHtml = request(Request.Builder().url("https://charts.youtube.com/charts/TrendingVideos/IT")
            .header("X-Origin", "https://charts.youtube.com"), true).second
        val currentVersion = configValue(chartHtml, "INNERTUBE_CLIENT_VERSION") ?: "2.0"
        val webHtml = request(Request.Builder().url("https://www.youtube.com/?hl=it&app=desktop&persist_app=1")
            .header("X-Origin", "https://www.youtube.com"), true).second
        val publicWebKey = configValue(webHtml, "INNERTUBE_API_KEY")
        val chartLoggedIn = Regex("\"LOGGED_IN\"\\s*:\\s*(true|false)").find(chartHtml)?.groupValues?.get(1)
        val webLoggedIn = Regex("\"LOGGED_IN\"\\s*:\\s*(true|false)").find(webHtml)?.groupValues?.get(1)
        val results = JSONArray()
        for (type in listOf("TRENDING_VIDEOS", "TRENDING_MOVIES")) {
            for ((name, logged, version, key, host) in listOf(
                Variant("newpipe-anonymous", false, "2.0", null),
                Variant("newpipe-authenticated", true, "2.0", null),
                Variant("current-authenticated", true, currentVersion, null),
                Variant("web-key-anonymous", false, "2.0", publicWebKey),
                Variant("web-key-authenticated", true, "2.0", publicWebKey),
                Variant("current-key-authenticated", true, currentVersion, publicWebKey),
                Variant("music-host-anonymous", false, "2.0", null, "music.youtube.com"),
                Variant("youtube-host-anonymous", false, "2.0", null, "www.youtube.com"),
                Variant("music-host-authenticated", true, "2.0", publicWebKey, "music.youtube.com"),
                Variant("youtube-host-authenticated", true, "2.0", publicWebKey, "www.youtube.com"))) {
                val result = JSONObject().put("chartType", type).put("variant", name)
                    .put("authenticated", logged).put("clientVersion", version).put("publicWebKeyAvailable", key != null)
                    .put("host", host).put("chartSessionLoggedIn", chartLoggedIn).put("webSessionLoggedIn", webLoggedIn)
                val started = System.nanoTime()
                try {
                    val body = JSONObject().put("context", JSONObject().put("client", JSONObject()
                        .put("clientName", "WEB_MUSIC_ANALYTICS").put("clientVersion", version).put("hl", "it")
                        .put("gl", "IT").put("utcOffsetMinutes", 0)))
                        .put("browseId", "FEmusic_analytics_charts_home")
                        .put("query", "perspective=CHART_DETAILS&chart_params_country_code=IT&chart_params_chart_type=$type")
                    val url = okhttp3.HttpUrl.Builder().scheme("https").host(host)
                        .addPathSegments("youtubei/v1/browse").addQueryParameter("alt", "json")
                        .addQueryParameter("prettyPrint", "false").apply { key?.let { addQueryParameter("key", it) } }.build()
                    val (status, payload) = request(Request.Builder().url(url)
                        .header("Origin", "https://$host").header("X-Origin", "https://$host")
                        .header("Referer", "https://$host/").header("X-YouTube-Client-Name", "31")
                        .header("X-YouTube-Client-Version", version).header("X-Goog-AuthUser", "0")
                        .post(body.toString().toRequestBody("application/json".toMediaType())), logged)
                    val json = JSONObject(payload)
                    val videos = json.optJSONObject("contents")?.optJSONObject("sectionListRenderer")?.optJSONArray("contents")
                        ?.optJSONObject(0)?.optJSONObject("musicAnalyticsSectionRenderer")?.optJSONObject("content")
                        ?.optJSONArray("videos")?.optJSONObject(0)?.optJSONArray("videoViews")
                    result.put("http", status).put("apiError", json.optJSONObject("error")?.optString("message"))
                        .put("count", videos?.length() ?: 0).put("firstTitle", videos?.optJSONObject(0)?.optString("title"))
                } catch (error: Exception) { result.put("error", error.javaClass.simpleName) }
                results.put(result.put("elapsedMs", (System.nanoTime() - started) / 1_000_000))
                File(context.getExternalFilesDir(null), "youtube-charts-auth-probe.json").writeText(results.toString(2))
            }
        }
    }
    private data class Variant(val name: String, val authenticated: Boolean, val version: String, val key: String?, val host: String = "charts.youtube.com")
}
