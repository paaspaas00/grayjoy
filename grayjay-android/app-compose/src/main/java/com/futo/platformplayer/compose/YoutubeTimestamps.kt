package com.futo.platformplayer.compose

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

internal fun youtubeTimestampMs(url: String): Long? = runCatching {
    val uri = URI(url)
    val host = uri.host?.lowercase(Locale.ROOT) ?: return null
    if (host != "youtu.be" && host != "youtube.com" && !host.endsWith(".youtube.com") &&
        host != "youtube-nocookie.com" && !host.endsWith(".youtube-nocookie.com")) return null
    val parameters = (uri.rawQuery.orEmpty() + "&" + uri.rawFragment.orEmpty()).split('&').mapNotNull {
        val parts = it.split('=', limit = 2)
        if (parts.size != 2) null else URLDecoder.decode(parts[0], "UTF-8") to URLDecoder.decode(parts[1], "UTF-8")
    }.toMap()
    val value = sequenceOf("t", "start", "time_continue").mapNotNull(parameters::get).firstOrNull() ?: return null
    val seconds = value.toLongOrNull() ?: Regex("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?", RegexOption.IGNORE_CASE)
        .matchEntire(value)?.takeIf { value.isNotEmpty() }?.groupValues?.drop(1)?.let { groups ->
            groups.zip(listOf(3600L, 60L, 1L)).fold(0L) { total, (number, multiplier) ->
                Math.addExact(total, Math.multiplyExact(number.ifEmpty { "0" }.toLong(), multiplier))
            }
        } ?: return null
    if (seconds < 0) null else Math.multiplyExact(seconds, 1000L)
}.getOrNull()

internal fun youtubeTimestampLink(url: String, positionMs: Long): String = runCatching {
    val uri = URI(url)
    val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
    if (host != "youtu.be" && host != "youtube.com" && !host.endsWith(".youtube.com")) return url
    val parameters = uri.rawQuery.orEmpty().split('&').filter { it.isNotEmpty() &&
        it.substringBefore('=') !in setOf("t", "start", "time_continue") }
    val base = url.substringBefore('#').substringBefore('?')
    base + "?" + (parameters + "t=${positionMs.coerceAtLeast(0L) / 1000L}s").joinToString("&")
}.getOrDefault(url)
