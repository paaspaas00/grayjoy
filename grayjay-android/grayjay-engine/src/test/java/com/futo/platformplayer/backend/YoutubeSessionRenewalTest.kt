package com.futo.platformplayer.backend

import com.futo.platformplayer.api.media.platforms.js.SourceAuth
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class YoutubeSessionRenewalTest {
    private val stamp = "__Secure-1PSIDTS"
    private val auth = SourceAuth(hashMapOf(
        ".youtube.com" to hashMapOf("SID" to "fixture", stamp to "old"),
        ".unrelated.test" to hashMapOf("other" to "never_send"),
    ))
    private val original = GrayjayPluginAuthStore.Session(auth, "old-login")

    @Test fun onlyExplicitSignedOutFailuresRequestRotation() {
        for (msg in listOf("YouTube initialization is signed out", "YouTube initialization authentication expired",
                "YouTube Home is signed out", "YouTube browse authentication expired", "Cookies expired, please relog"))
            assertTrue(youtubeSessionRejected("[Youtube] P:$msg"))
        for (msg in listOf("Login required", "Sign in to confirm your age", "not a bot", "HTTP 403",
                "Failed to browse [500]", "members-only", "LOGIN_REQUIRED: private")) assertFalse(youtubeSessionRejected(msg))
    }

    private fun transport(answer: (Request, Response.Builder) -> Unit): OkHttpClient =
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("accounts.youtube.com", request.url.host)
            assertTrue(request.isHttps)
            assertNull(request.header("Authorization"))
            assertFalse(request.header("Cookie")!!.contains("never_send"))
            val response = Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body("init('123', 0);".toResponseBody())
            answer(request, response)
            response.build()
        }.build()

    @Test fun onlyAcceptsFreshSecureScopedSessionUpdates() = runBlocking {
        val calls = mutableListOf<String>()
        val fake = transport { request, response ->
            calls += request.method + " " + request.url.encodedPath
            if (request.method == "POST") {
                response.addHeader("Set-Cookie", "$stamp=new; Secure; Domain=.youtube.com; Path=/")
                response.addHeader("Set-Cookie", "SID=changed; Secure; Domain=.youtube.com; Path=/")
            }
        }
        val headers = YoutubeSessionRenewal.requestRotation(auth, fake)!!
        assertEquals(listOf("GET /RotateCookiesPage", "POST /RotateCookies"), calls)
        assertEquals(2, headers.values("Set-Cookie").size)
        fun cookie(domain: String, value: String, secure: Boolean = true, name: String = stamp) =
            Cookie.Builder().name(name).value(value).domain(domain).path("/").apply { if (secure) secure() }.build()
        val renewed = YoutubeSessionRenewal.updatedSession(auth, listOf(cookie("youtube.com", "new"),
            cookie("youtube.com", "changed", name = "SID")), 1L)!!
        assertEquals("new", renewed.cookieMap!![".youtube.com"]!![stamp])
        assertEquals("fixture", renewed.cookieMap!![".youtube.com"]!!["SID"])
        assertEquals("old", auth.cookieMap!![".youtube.com"]!![stamp])
        for (invalid in listOf(cookie("youtube.com", "new", false), cookie("youtube.com", "old"),
            cookie("example.org", "new"))) {
            assertNull(YoutubeSessionRenewal.updatedSession(auth, listOf(invalid), 1L))
        }
    }

    @Test fun unexpectedPagesNeverSendASecondRequest() = runBlocking {
        for (html in listOf("Sign in", "init('123',0);init('456',0)", "init('invalid',0)", "x".repeat(530000))) {
            var calls = 0
            assertNull(YoutubeSessionRenewal.requestRotation(auth, transport { _, r -> calls++; r.body(html.toResponseBody()) }))
            assertEquals(1, calls)
        }
    }

    @Test fun concurrentRequestsShareOneRenewalAndRespectCooldown() = runBlocking {
        var time = 10L
        val gate = YoutubeRenewalGate { time }
        var state = original
        var calls = 0
        suspend fun refresh(expected: GrayjayPluginAuthStore.Session) =
            gate.refresh("owner", expected, { state }, {
                calls++
                yield()
                auth.copy(userAgent = "renewed")
            }, { state = GrayjayPluginAuthStore.Session(it, expected.loginId); true })
        val requests = List(25) { async { refresh(original) } }
        assertTrue(requests.awaitAll().all { it })
        assertFalse(refresh(state))
        assertEquals(1, calls)
        time += TimeUnit.MINUTES.toNanos(3)
        assertTrue(refresh(state))
        assertEquals(2, calls)
    }

    @Test fun failedOrCancelledRenewalsCannotOverwriteALogoutOrNewLogin() = runBlocking {
        val gate = YoutubeRenewalGate()
        val replaced = GrayjayPluginAuthStore.Session(auth, "new-login")
        for (current in listOf(null, replaced)) {
            val result = runCatching { gate.refresh("owner", original, { current },
                { error("must not call renewal") }, { error("unexpected write") }) }
            assertTrue(result.exceptionOrNull() is SourceSessionChangedException)
        }
        val cancellation = runCatching { gate.refresh("owner", original, { original },
            { throw CancellationException() }, { error("unexpected write") }) }
        assertTrue(cancellation.exceptionOrNull() is CancellationException)
        val late = runCatching { gate.refresh("owner", original, { original }, { auth }, { false }) }
        assertTrue(late.exceptionOrNull() is SourceSessionChangedException)
        var calls = 0
        repeat(3) {
            val failure = runCatching { gate.refresh("owner", original, { original },
                { calls++; throw IOException("offline") }, { error("unexpected write") }) }
            assertTrue(failure.exceptionOrNull() is IOException)
        }
        assertEquals(1, calls)
    }
}
