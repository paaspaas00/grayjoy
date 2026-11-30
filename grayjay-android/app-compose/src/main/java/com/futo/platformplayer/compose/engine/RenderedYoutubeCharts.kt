package com.futo.platformplayer.compose.engine

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.webkit.*
import com.futo.platformplayer.backend.*
import com.futo.platformplayer.compose.GrayjayPreferences
import com.futo.platformplayer.compose.data.ProfileRepository
import com.futo.platformplayer.compose.data.YOUTUBE_ACCOUNT_PLUGIN_ID
import com.futo.platformplayer.compose.ui.ProfileProtection
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import kotlin.coroutines.resume

/** A normal, bounded page load; no verification tokens are read, forged, or replayed. */
internal class RenderedYoutubeCharts(context: Context, private val currentProfile: () -> String) {
    private val app = context.applicationContext

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun load(category: YoutubeChartCategory, country: String): GrayjayVideoPage = gate.withLock {
        val profile = currentProfile()
        val auth = GrayjayPluginAuthStore.load(app, profile, YOUTUBE_ACCOUNT_PLUGIN_ID)
        fun checkSession() {
            if (profile != currentProfile()) throw CancellationException("Chart profile changed")
            val owner = ProfileRepository(app).allProfiles().firstOrNull { it.id == profile }
            if (owner?.protection != ProfileProtection.None || profile == "private" ||
                GrayjayPreferences(app, profile).privateSessionEnabled ||
                GrayjayPluginAuthStore.load(app, profile, YOUTUBE_ACCOUNT_PLUGIN_ID) != auth)
                throw YoutubeChartUnavailableException(403, "Chart browser session is no longer available")
        }
        checkSession()
        val memory = ActivityManager.MemoryInfo()
        app.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        if (memory.lowMemory) throw YoutubeChartUnavailableException(503, "Not enough memory for the chart page")
        val url = renderedChartUrl(category, country)
        var failure: Exception? = null
        val web = withContext(Dispatchers.Main.immediate) {
            val cookies = CookieManager.getInstance().getCookie("https://charts.youtube.com").orEmpty()
            val expected = auth?.cookieMap.orEmpty().filterKeys {
                it.trimStart('.').lowercase(Locale.ROOT).let { host -> host == "youtube.com" || host.endsWith(".youtube.com") }
            }.values.flatMap { it.entries }.associate { it.key to it.value }
            if (!chartBrowserIdentityCompatible(cookies, expected))
                throw YoutubeChartUnavailableException(403, "Chart browser belongs to a different session")
            WebView(app).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowContentAccess = false
                settings.allowFileAccess = false
                settings.blockNetworkImage = true
                settings.mediaPlaybackRequiresUserGesture = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36"
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest) { request.deny() }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (request.isForMainFrame && (request.url.scheme != "https" || request.url.host != "charts.youtube.com")) {
                            failure = YoutubeChartUnavailableException(403, "Charts requires an interactive navigation")
                            return true
                        }
                        return false
                    }
                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) failure = YoutubeChartUnavailableException(503, "Chart document load failed (${error.errorCode})")
                    }
                    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                        if (request.isForMainFrame) failure = YoutubeChartUnavailableException(response.statusCode, "Chart document HTTP ${response.statusCode}")
                    }
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        failure = YoutubeChartUnavailableException(503, "Chart renderer was reclaimed")
                        return true
                    }
                }
                layout(0, 0, 1280, 800)
            }
        }
        try {
            withContext(Dispatchers.Main.immediate) { web.loadUrl(url) }
            withTimeout(25_000) {
                var previous = ""
                while (true) {
                    delay(400)
                    checkSession()
                    val value = withContext(Dispatchers.Main.immediate) {
                        failure?.let { throw it }
                        suspendCancellableCoroutine<String?> { continuation ->
                            web.evaluateJavascript(SCRIPT) { if (continuation.isActive) continuation.resume(it) }
                        }
                    }
                    if (value != null && value.length <= 1_048_576) {
                        val text = JSONArray("[$value]").optString(0)
                        val root = JSONObject(text)
                        if (root.optBoolean("verification")) throw YoutubeChartUnavailableException(403, "Chart verification requires user interaction")
                        val rows = parseRenderedChart(root, category, country)
                        val signature = rows.joinToString("|") { it.url }
                        if (rows.isNotEmpty() && signature == previous) {
                            checkSession()
                            return@withTimeout GrayjayVideoPage(videos = rows)
                        }
                        previous = signature
                    }
                }
                @Suppress("UNREACHABLE_CODE") GrayjayVideoPage()
            }
        } finally {
            withContext(NonCancellable + Dispatchers.Main.immediate) { web.stopLoading(); web.destroy() }
        }
    }

    companion object {
        private val gate = Mutex()
        private const val SCRIPT = """
        (function(){
          function all(selector,root=document){const result=[],todo=[root],seen=new Set();while(todo.length){const r=todo.pop();if(seen.has(r))continue;seen.add(r);if(r.shadowRoot)todo.push(r.shadowRoot);if(r.querySelectorAll){result.push(...r.querySelectorAll(selector));r.querySelectorAll('*').forEach(e=>{if(e.shadowRoot)todo.push(e.shadowRoot);});}}return result;}
          function endpoint(el){try{return JSON.parse(el.getAttribute('endpoint')||'{}').urlEndpoint?.url||'';}catch(e){return '';}}
          const verification=all('iframe').some(f=>{const r=f.getBoundingClientRect(),s=getComputedStyle(f);return /challenge|verifica.*scad|verification/i.test(f.title||'')&&r.width>250&&r.height>150&&r.right>0&&r.bottom>0&&r.left<innerWidth&&r.top<innerHeight&&s.display!=='none'&&s.visibility!=='hidden';});
          const rows=all('ytmc-entry-row').slice(0,100).map(row=>{
            const title=all('#entity-title',row)[0],author=all('#channel-name [endpoint]',row)[0],subtitle=all('.subtitle',row)[0];
            return {title:title?.textContent.trim()||'',url:title?endpoint(title):'',author:(author||subtitle)?.textContent.trim()||'',authorUrl:author?endpoint(author):'',thumbnail:all('img',row)[0]?.src||'',position:row.getBoundingClientRect().top};
          }).filter(row=>row.url.indexOf('https://www.youtube.com/watch?')===0).sort((a,b)=>a.position-b.position);
          return JSON.stringify({url:location.href,verification:verification,rows:rows});
        })()
        """
    }
}

internal fun renderedChartUrl(category: YoutubeChartCategory, country: String): String {
    require(country.matches(Regex("[A-Z]{2}")))
    val page = when (category) {
        YoutubeChartCategory.Music -> "TrendingVideos"
        YoutubeChartCategory.Trailers -> "TrendingTrailers"
        else -> error("This category has a native extractor")
    }
    return "https://charts.youtube.com/charts/$page/${country.lowercase(Locale.ROOT)}"
}

internal fun chartBrowserIdentityCompatible(cookieHeader: String, expected: Map<String, String>): Boolean {
    val cookies = cookieHeader.split(';').mapNotNull {
        val parts = it.trim().split('=', limit = 2)
        if (parts.size == 2) parts[0] to parts[1] else null
    }.toMap()
    val identity = setOf("SAPISID", "__Secure-1PAPISID", "__Secure-3PAPISID").filter(cookies::containsKey)
    return if (identity.isNotEmpty()) identity.all { cookies[it] == expected[it] }
        else cookies.keys.none { it in setOf("SID", "HSID", "SSID", "__Secure-1PSID", "__Secure-3PSID") }
}

internal fun parseRenderedChart(root: JSONObject, category: YoutubeChartCategory, country: String): List<GrayjaySearchItem> {
    val actual = runCatching { URI(root.optString("url")) }.getOrNull() ?: return emptyList()
    val expected = URI(renderedChartUrl(category, country))
    if (actual.scheme != "https" || actual.host != expected.host || actual.userInfo != null ||
        actual.path.trimEnd('/') != expected.path) return emptyList()
    val rows = root.optJSONArray("rows") ?: return emptyList()
    return (0 until minOf(rows.length(), 100)).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val uri = runCatching { URI(row.optString("url")) }.getOrNull() ?: return@mapNotNull null
        if (uri.scheme != "https" || uri.host != "www.youtube.com" || uri.path != "/watch" || uri.userInfo != null) return@mapNotNull null
        val id = uri.rawQuery.orEmpty().split('&').firstOrNull { it.substringBefore('=') == "v" }
            ?.substringAfter('=')?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            ?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) } ?: return@mapNotNull null
        val title = row.optString("title").trim().take(512).takeIf(String::isNotBlank) ?: return@mapNotNull null
        val author = row.optString("author").replace(Regex("\\s+"), " ").trim().take(256).ifBlank { "YouTube" }
        val authorUrl = row.optString("authorUrl").takeIf { value -> runCatching {
            val u=URI(value); u.scheme=="https" && u.host=="www.youtube.com" && u.userInfo==null &&
                (u.path.startsWith("/channel/") || u.path.startsWith("/@"))
        }.getOrDefault(false) }.orEmpty()
        val thumbnail = row.optString("thumbnail").takeIf { value -> runCatching {
            val u=URI(value); u.scheme=="https" && u.userInfo==null && u.host in setOf("i.ytimg.com", "yt3.ggpht.com", "yt3.googleusercontent.com")
        }.getOrDefault(false) }
        val url = "https://www.youtube.com/watch?v=$id"
        GrayjaySearchItem(id, url, "youtube", YOUTUBE_ACCOUNT_PLUGIN_ID, title, author, authorUrl, null, thumbnail, 0, 0, null, false)
    }.distinctBy { it.url }
}
