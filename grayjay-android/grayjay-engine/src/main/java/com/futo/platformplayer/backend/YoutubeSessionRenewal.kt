package com.futo.platformplayer.backend

import com.futo.platformplayer.api.media.platforms.js.SourceAuth
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Cookie
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Only a signed-out YouTube session qualifies. A single video's access policy does not. */
fun youtubeSessionRejected(message: String): Boolean = listOf(
    "YouTube initialization authentication expired", "YouTube initialization is signed out",
    "YouTube Home is signed out", "YouTube returned a signed-out response",
    "YouTube browse authentication expired", "YouTube page authentication expired",
    "Cookies expired, please relog",
).any { message.contains(it, ignoreCase = true) }

/**
 * Home and playback run in separate plugin runtimes. Share the renewal decision, not
 * the credentials: a waiter reloads its own profile and can reuse the winner's result.
 */
internal class YoutubeRenewalGate(private val now: () -> Long = System::nanoTime) {
    private val lock = Mutex()
    private class Attempt(val time: Long, val transientFailure: Boolean)
    private val attempts = linkedMapOf<Pair<String, String?>, Attempt>()

    suspend fun refresh(
        owner: String, expected: GrayjayPluginAuthStore.Session,
        current: () -> GrayjayPluginAuthStore.Session?,
        rotate: suspend (SourceAuth) -> SourceAuth?,
        commit: (SourceAuth) -> Boolean,
    ): Boolean = lock.withLock {
        val latest = current()
        if (latest == null || latest.loginId != expected.loginId) throw SourceSessionChangedException()
        if (latest.auth != expected.auth) return@withLock true
        val key = owner to expected.loginId
        val time = now()
        val previous = attempts[key]
        if (previous != null) {
            val seconds = if (previous.transientFailure) 15L else 120L
            if (time - previous.time in 0 until TimeUnit.SECONDS.toNanos(seconds)) {
                if (previous.transientFailure) throw IOException("YouTube session service temporarily unavailable")
                return@withLock false
            }
        }
        currentCoroutineContext().ensureActive()
        val updated = try {
            rotate(latest.auth)
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            remember(key, true)
            throw e
        }
        currentCoroutineContext().ensureActive()
        if (updated != null && !commit(updated)) throw SourceSessionChangedException()
        remember(key, false)
        updated != null
    }

    private fun remember(key: Pair<String, String?>, transient: Boolean) {
        attempts.remove(key)
        attempts[key] = Attempt(now(), transient)
        if (attempts.size > 32) attempts.remove(attempts.keys.first())
    }
}

/**
 * Native equivalent of the YouTube source's same-site renewal. No plugin-selected URLs,
 * redirects, WebView cookie jar or Google account cookies. Never replace identity cookies.
 */
object YoutubeSessionRenewal {
    internal val gate = YoutubeRenewalGate()
    private const val page = "https://accounts.youtube.com/RotateCookiesPage?origin=https://www.youtube.com&yt_pid=1"
    private const val endpoint = "https://accounts.youtube.com/RotateCookies"
    private const val maxPage = 512L * 1024
    private val init = Regex("""\binit\(\s*(["'])(-?\d{1,32})\1\s*,""")
    private val http by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).callTimeout(4, TimeUnit.SECONDS).build()
    }

    internal fun rotationId(html: String): String? =
        init.findAll(html).take(2).singleOrNull()?.groupValues?.get(2)

    internal fun updatedSession(auth: SourceAuth, cookies: List<Cookie>, now: Long): SourceAuth? {
        val domains = auth.cookieMap ?: return null
        val original = domains[".youtube.com"] ?: return null
        val updates = cookies.filter {
            it.name in setOf("__Secure-1PSIDTS", "__Secure-3PSIDTS") &&
                it.secure && !it.hostOnly && it.domain == "youtube.com" && it.path == "/" &&
                it.expiresAt > now && it.value.isNotBlank() && it.value != "deleted"
        }.associate { it.name to it.value }
        val stamp = updates["__Secure-1PSIDTS"] ?: return null
        if (stamp == original["__Secure-1PSIDTS"]) return null
        return auth.copy(cookieMap = HashMap(domains).apply {
            put(".youtube.com", HashMap(original).apply { putAll(updates) })
        })
    }

    fun fromResponse(auth: SourceAuth, headers: Headers): SourceAuth? =
        updatedSession(auth, Cookie.parseAll(endpoint.toHttpUrl(), headers), System.currentTimeMillis())

    internal suspend fun rotate(auth: SourceAuth): SourceAuth? =
        requestRotation(auth, http)?.let { fromResponse(auth, it) }

    internal suspend fun requestRotation(auth: SourceAuth, transport: okhttp3.Call.Factory): Headers? {
        val cookies = auth.cookieMap?.get(".youtube.com") ?: return null
        if (cookies["__Secure-1PSID"].isNullOrBlank() && cookies["SID"].isNullOrBlank()) return null
        val cookie = cookies.entries.joinToString("; ") { (key, value) -> "$key=$value" }
        if (cookie.any { it !in ' '..'~' }) return null
        fun request(url: String) = Request.Builder().url(url)
            .header("Cookie", cookie)
            .header("User-Agent", auth.userAgent?.takeIf { ua -> ua.isNotBlank() && ua.all { it in ' '..'~' } }
                ?: "Mozilla/5.0 (Android) AppleWebKit/537.36 Chrome/140.0 Mobile Safari/537.36")
        val prepare = request(page).header("Referer", "https://www.youtube.com/").build()
        val id = transport.newCall(prepare).execute().use { response ->
            if (response.code == 429 || response.code >= 500) throw IOException("YouTube session service HTTP ${response.code}")
            if (!response.isSuccessful || response.body.contentLength() > maxPage) return null
            val source = response.body.source()
            if (source.request(maxPage + 1)) return null
            rotationId(source.readUtf8()) ?: return null
        }
        currentCoroutineContext().ensureActive()
        val post = request(endpoint).header("Origin", "https://accounts.youtube.com").header("Referer", page)
            .post("""[null,"$id",1]""".toRequestBody("application/json".toMediaType())).build()
        return transport.newCall(post).execute().use { response ->
            if (response.code == 429 || response.code >= 500) throw IOException("YouTube session service HTTP ${response.code}")
            response.headers.takeIf { response.isSuccessful }
        }
    }
}
