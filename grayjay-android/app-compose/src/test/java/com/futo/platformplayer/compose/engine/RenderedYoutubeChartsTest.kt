package com.futo.platformplayer.compose.engine

import com.futo.platformplayer.backend.YoutubeChartCategory
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RenderedYoutubeChartsTest {
    private fun row(id: String, title: String = "A title") = JSONObject().put("url", "https://www.youtube.com/watch?v=$id")
        .put("title", title).put("author", "An artist").put("authorUrl", "https://www.youtube.com/channel/UCexample")
        .put("thumbnail", "https://i.ytimg.com/vi/$id/mqdefault.jpg")
    private fun page(vararg rows: JSONObject) = JSONObject().put("url", renderedChartUrl(YoutubeChartCategory.Music, "IT"))
        .put("rows", JSONArray(rows.toList()))

    @Test fun publicRowsPreserveRankAndDeduplicateWithoutSorting() {
        val result = parseRenderedChart(page(row("qZcnBdXVb6Q", "First"), row("jXKYTBJG2ok", "Second"), row("qZcnBdXVb6Q")), YoutubeChartCategory.Music, "IT")
        assertEquals(listOf("First", "Second"), result.map { it.title })
        assertEquals("https://www.youtube.com/watch?v=qZcnBdXVb6Q", result[0].url)
        assertFalse(result[0].isLive)
    }
    @Test fun differentCategoryCountryOrHostCannotMasqueradeAsTheRequestedChart() {
        val root = page(row("qZcnBdXVb6Q"))
        assertTrue(parseRenderedChart(root, YoutubeChartCategory.Trailers, "IT").isEmpty())
        assertTrue(parseRenderedChart(root, YoutubeChartCategory.Music, "GB").isEmpty())
        root.put("url", "https://charts.youtube.com.evil.example/charts/TrendingVideos/it")
        assertTrue(parseRenderedChart(root, YoutubeChartCategory.Music, "IT").isEmpty())
    }
    @Test fun foreignLinksAndMissingTitlesAreDroppedAndUnsafeArtworkIsNotLoaded() {
        val good = row("qZcnBdXVb6Q").put("authorUrl", "https://evil.example/channel").put("thumbnail", "file:///private/image")
        val bad = row("jXKYTBJG2ok").put("url", "https://evil.example/watch?v=jXKYTBJG2ok")
        val result = parseRenderedChart(page(good,bad,row("bad"),row("zzzzzzzzzzz", "")), YoutubeChartCategory.Music, "IT")
        assertEquals(1,result.size)
        assertEquals("",result[0].authorUrl)
        assertNull(result[0].thumbnailUrl)
    }
    @Test fun browserMayUseOnlyAnonymousOrTheCurrentProfilesIdentity() {
        assertTrue(chartBrowserIdentityCompatible("PREF=hl=it; VISITOR_INFO1_LIVE=visitor", emptyMap()))
        assertTrue(chartBrowserIdentityCompatible("SAPISID=current", mapOf("SAPISID" to "current")))
        assertFalse(chartBrowserIdentityCompatible("SAPISID=other", mapOf("SAPISID" to "current")))
        assertFalse(chartBrowserIdentityCompatible("SAPISID=current; __Secure-3PAPISID=other", mapOf("SAPISID" to "current")))
        assertFalse(chartBrowserIdentityCompatible("SID=unknown", emptyMap()))
        assertFalse(chartBrowserIdentityCompatible("SAPISID=unknown", emptyMap()))
    }
}
