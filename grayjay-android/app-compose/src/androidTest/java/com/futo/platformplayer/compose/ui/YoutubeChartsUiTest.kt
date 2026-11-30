package com.futo.platformplayer.compose.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.backend.YoutubeChartCategory
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.screens.HomeScreen
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class YoutubeChartsUiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val sources = listOf(SourceUiModel("youtube", "YouTube", "", 0L, true))
    private val music = VideoUiModel("chart-first", "First ranked, fewer views", "An artist", "1K", "3:00", sourceId = "youtube", viewCount = 1000)

    @Test fun changingCategoryDropsThePreviousRowsAndKeepsTheCountryVisible() {
        var category by mutableStateOf(YoutubeChartCategory.Music)
        var home by mutableStateOf(HomeUiState(selectedFeed = HomeFeedType.Trending, videos = listOf(music)))
        rule.setContent { GrayjayTheme(dynamicColor = false, darkTheme = true) { Surface(Modifier.fillMaxSize().statusBarsPadding()) {
            HomeScreen(home, sources, onFeedSelected = {}, chartCategory = category,
                onChartCategorySelected = { category = it; home = home.copy(videos = emptyList(), isLoading = true) },
                onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } } }
        rule.onNodeWithText(music.title).assertIsDisplayed()
        rule.onNodeWithTag("youtube-chart-country").assertIsDisplayed()
        rule.onNodeWithTag("youtube-chart-Gaming").performScrollTo().performClick()
        rule.onNodeWithText(music.title).assertDoesNotExist()
        rule.runOnIdle { assertEquals(YoutubeChartCategory.Gaming, category); home = home.copy(videos = listOf(music.copy(id = "game", title = "Gaming chart")), isLoading = false) }
        rule.onNodeWithText("Gaming chart").assertIsDisplayed()
        rule.onNodeWithTag("youtube-chart-Gaming").assertIsSelected()
        capture("charts-category-gaming")
    }

    @Test fun chartRankIsPreservedEvenWhenViewsWouldSuggestTheOppositeOrder() {
        val second = music.copy(id = "second", title = "Second ranked, many views", viewCount = 999_999_999)
        rule.setContent { GrayjayTheme(dynamicColor = false) { Surface(Modifier.fillMaxSize().statusBarsPadding()) {
            HomeScreen(HomeUiState(selectedFeed = HomeFeedType.Trending, videos = listOf(music, second)), sources,
                onFeedSelected = {}, onRefresh = {}, onLoadMore = {}, onVideoClick = {}, onVideoLongClick = {})
        } } }
        val firstBounds = rule.onNodeWithText(music.title).fetchSemanticsNode().boundsInRoot
        val secondBounds = rule.onNodeWithText(second.title).fetchSemanticsNode().boundsInRoot
        assertTrue(firstBounds.top < secondBounds.top)
    }

    @Test fun unavailableChartsHaveAnExplanationAndAllCategoriesRemainSelectable() {
        var chosen: YoutubeChartCategory? = null
        rule.setContent { GrayjayTheme(dynamicColor = false) { Surface(Modifier.fillMaxSize().statusBarsPadding()) {
            HomeScreen(HomeUiState(selectedFeed = HomeFeedType.Trending), sources,
                onFeedSelected = {}, onChartCategorySelected = { chosen = it }, onRefresh = {}, onLoadMore = {},
                onVideoClick = {}, onVideoLongClick = {})
        } } }
        rule.onNodeWithText(rule.activity.getString(R.string.chart_empty)).assertIsDisplayed()
        rule.onNodeWithTag("youtube-chart-Podcasts").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(YoutubeChartCategory.Podcasts, chosen) }
    }

    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(instrumentation.targetContext.getExternalFilesDir(null), "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
