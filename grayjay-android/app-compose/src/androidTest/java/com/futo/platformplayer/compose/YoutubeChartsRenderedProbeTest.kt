package com.futo.platformplayer.compose

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.backend.GrayjayPluginAuthStore
import com.futo.platformplayer.compose.data.ProfileRepository
import com.futo.platformplayer.compose.data.YOUTUBE_ACCOUNT_PLUGIN_ID
import com.futo.platformplayer.compose.ui.ProfileProtection
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.coroutines.resume

class YoutubeChartsRenderedProbeTest {
    @get:Rule val activityRule = ActivityScenarioRule(ComponentActivity::class.java)
    @Test fun ordinaryPageRenderingLoadsPublicChartsWithoutExtractingVerificationTokens() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val profiles = ProfileRepository(context)
        val profile = profiles.activeProfileId()
        assumeTrue(profiles.allProfiles().first { it.id == profile }.protection == ProfileProtection.None &&
            !GrayjayPreferences(context, profile).privateSessionEnabled)
        val auth = GrayjayPluginAuthStore.load(context, profile, YOUTUBE_ACCOUNT_PLUGIN_ID)
        val results = JSONArray()
        lateinit var activity: ComponentActivity
        activityRule.scenario.onActivity { activity = it }
        val web = withContext(Dispatchers.Main) {
            val cookies = CookieManager.getInstance().getCookie("https://charts.youtube.com").orEmpty().split(';')
                .mapNotNull { val p=it.trim().split('=',limit=2); if(p.size==2)p[0] to p[1] else null }.toMap()
            val expected = auth?.cookieMap?.values?.flatMap { it.entries }?.associate { it.key to it.value }.orEmpty()
            val identity = listOf("SAPISID", "__Secure-1PAPISID", "__Secure-3PAPISID")
            val authenticated = identity.any { cookies.containsKey(it) }
            assertTrue("Browser cookies do not belong to the current profile", if(authenticated)
                identity.filter { cookies.containsKey(it) }.all { cookies[it] == expected[it] }
                else cookies.keys.none { it in setOf("SID", "__Secure-1PSID", "__Secure-3PSID") })
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36"
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.allowContentAccess = false
                settings.allowFileAccess = false
                settings.blockNetworkImage = true
                settings.mediaPlaybackRequiresUserGesture = true
                webViewClient = WebViewClient()
                layout(0, 0, 1280, 800)
            }
        }
        try {
            for (category in listOf("TrendingVideos", "TrendingTrailers")) {
                val start = System.nanoTime()
                withContext(Dispatchers.Main) { web.loadUrl("https://charts.youtube.com/charts/$category/it") }
                var payload = JSONObject()
                try { withTimeout(30_000) {
                    while(true) {
                        delay(400)
                        val value = withContext(Dispatchers.Main) { suspendCancellableCoroutine<String?> { continuation ->
                            web.evaluateJavascript(SCRIPT) { if(continuation.isActive) continuation.resume(it) }
                        } }
                        val decoded = value?.let { JSONArray("[$it]").optString(0) }.orEmpty()
                        payload = runCatching { JSONObject(decoded) }.getOrDefault(JSONObject())
                        if(payload.optJSONArray("rows")?.length()?.let { it > 0 } == true || payload.optString("playlist").isNotEmpty()) break
                    }
                } } catch(error: Exception) { payload.put("error", error.javaClass.simpleName) }
                payload.put("category", category).put("elapsedMs", (System.nanoTime()-start)/1_000_000)
                results.put(payload)
                File(context.getExternalFilesDir(null),"youtube-charts-rendered-probe.json").writeText(results.toString(2))
            }
        } finally { withContext(NonCancellable+Dispatchers.Main) { web.stopLoading(); web.destroy() } }
    }
    companion object { const val SCRIPT = """
        (function(){
          if(location.hostname!=='charts.youtube.com')return JSON.stringify({error:'navigation',host:location.hostname});
          function all(selector,root=document){const result=[],todo=[root],seen=new Set();while(todo.length){const r=todo.pop();if(seen.has(r))continue;seen.add(r);if(r.shadowRoot)todo.push(r.shadowRoot);if(r.querySelectorAll){result.push(...r.querySelectorAll(selector));r.querySelectorAll('*').forEach(e=>{if(e.shadowRoot)todo.push(e.shadowRoot);});}}return result;}
          function endpoint(el){try{return JSON.parse(el.getAttribute('endpoint')||'{}').urlEndpoint?.url||'';}catch(e){return '';}}
          const rows=all('ytmc-entry-row').map(row=>{
            const title=all('#entity-title',row)[0];
            const author=all('#channel-name [endpoint]',row)[0];
            return {title:title?.textContent.trim()||'',url:title?endpoint(title):'',author:author?.textContent.trim()||'',authorUrl:author?endpoint(author):'',thumbnail:all('img',row)[0]?.src||''};
          }).filter(row=>row.url.indexOf('https://www.youtube.com/watch?')===0);
          const playlist=all('#playlist-link-button')[0];
          return JSON.stringify({rows:rows,playlist:playlist?endpoint(playlist):'',url:location.href,title:document.title,endpoints:all('[endpoint]').length,frames:all('iframe').map(f=>f.title)});
        })()
    """ }
}
