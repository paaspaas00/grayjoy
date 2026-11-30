package com.futo.platformplayer.compose

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.*
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.backend.YoutubeChartCategory
import com.futo.platformplayer.compose.ui.HomeFeedType
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class YoutubeChartsNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun actualChartsSwitchWithoutMixingRowsOrPublishingACancelledError() {
        lateinit var model: GrayjayViewModel
        rule.runOnUiThread { model = (rule.activity.application as GrayjoyApplication).playbackViewModel }
        rule.waitUntil(30_000) { !model.uiState.value.isLibraryLoading && !model.uiState.value.isSwitchingProfile }
        val original = model.uiState.value.youtubeChartCategory
        try {
            rule.runOnUiThread {
                model.selectYoutubeChartCategory(YoutubeChartCategory.Gaming)
            }
            rule.onNodeWithTag("nav-home").performClick()
            rule.onNodeWithTag("home-feed-trending").performScrollTo().performClick()
            awaitChart(model)
            val games = model.uiState.value.home.videos.map { it.id }
            assertTrue(games.isNotEmpty())
            assertTrue(model.uiState.value.home.videos.none { it.isLive })
            capture("charts-real-gaming")

            rule.runOnUiThread { model.selectYoutubeChartCategory(YoutubeChartCategory.Podcasts) }
            awaitChart(model)
            val podcasts = model.uiState.value.home.videos.map { it.id }
            assertTrue(podcasts.isNotEmpty())
            assertNotEquals(games, podcasts)
            capture("charts-real-podcasts")

            rule.runOnUiThread { model.selectYoutubeChartCategory(YoutubeChartCategory.Music) }
            awaitChart(model)
            assertTrue(model.uiState.value.home.videos.size >= 20)
            capture("charts-real-music")
            rule.runOnUiThread { model.selectYoutubeChartCategory(YoutubeChartCategory.Trailers) }
            awaitChart(model)
            assertTrue(model.uiState.value.home.videos.size >= 20)
            capture("charts-real-trailers")

            rule.runOnUiThread {
                model.selectYoutubeChartCategory(YoutubeChartCategory.Gaming)
                assertFalse(model.uiState.value.home.isLoading)
                assertEquals(games, model.uiState.value.home.videos.map { it.id })
                model.selectYoutubeChartCategory(YoutubeChartCategory.Music)
                model.refreshHome()
            }
            Thread.sleep(700)
            rule.runOnUiThread { model.selectYoutubeChartCategory(YoutubeChartCategory.Gaming) }
            rule.waitUntil(5000) { model.uiState.value.youtubeChartCategory == YoutubeChartCategory.Gaming }
            Thread.sleep(2000)
            rule.runOnIdle {
                assertEquals(games, model.uiState.value.home.videos.map { it.id })
                assertNull(model.uiState.value.home.errorMessage)
            }
        } finally { rule.runOnUiThread { model.selectYoutubeChartCategory(original) } }
    }
    private fun awaitChart(model: GrayjayViewModel) {
        rule.waitUntil(60_000) { model.uiState.value.home.let { !it.isLoading && !it.isRefreshing &&
            (it.videos.isNotEmpty() || it.errorMessage != null) } }
        assertNull(model.uiState.value.home.errorMessage)
        val title = model.uiState.value.home.videos.first().title
        rule.waitUntil(10_000) { rule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("youtube-charts-header").assertIsDisplayed()
    }
    private fun capture(name: String) {
        rule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(instrumentation.targetContext.getExternalFilesDir(null), "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
