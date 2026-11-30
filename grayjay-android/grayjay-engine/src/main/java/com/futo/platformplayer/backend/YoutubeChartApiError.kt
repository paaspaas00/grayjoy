package com.futo.platformplayer.backend

import org.json.JSONObject
import java.io.IOException

class YoutubeChartUnavailableException(val statusCode: Int, message: String) : IOException(message)

/** Charts can return an API error object that the upstream parser silently treats as an empty list. */
internal fun youtubeChartApiError(body: String?): YoutubeChartUnavailableException? {
    if (body == null || body.length > 16_384) return null
    return runCatching {
        val error = JSONObject(body).optJSONObject("error") ?: return null
        val code = error.optInt("code", 0)
        if (code !in 400..599) return null
        YoutubeChartUnavailableException(code, "YouTube Charts $code (${error.optString("status")}): ${error.optString("message").take(1000)}")
    }.getOrNull()
}
