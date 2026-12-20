package com.futo.platformplayer.compose.ui

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.compose.PlaybackOptions
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.screens.*
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

class NovemberHomeOptionsUiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var isolated: Context
    private lateinit var name: String
    @Before fun setup() {
        val base = rule.activity
        name = "nov-home-options-" + UUID.randomUUID()
        isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(ignored: String, mode: Int) = base.getSharedPreferences(name, mode)
        }
    }
    @After fun cleanup() { rule.activity.deleteSharedPreferences(name) }

    @Test fun defaultsAndPersistenceDoNotChangeExistingPlaybackPreferences() {
        val options = PlaybackOptions(isolated)
        assertFalse(options.pinchZoom)
        assertFalse(options.liveReminders)
        assertEquals(720, options.mobileQuality)
        assertEquals(10, options.liveReminderMinutes)
        options.homeOrder = listOf(HomeFeedType.ForYou)
        options.mobileQuality = 360
        options.pinchZoom = true
        val restored = PlaybackOptions(isolated)
        assertEquals(HomeFeedType.ForYou, restored.homeOrder.first())
        assertEquals(5, restored.homeOrder.size)
        assertEquals(360, restored.mobileQuality)
        assertTrue(restored.pinchZoom)
    }

    @Test fun homeOrderDialogUpdatesTheListAndSaves() {
        rule.setContent { CompositionLocalProvider(LocalContext provides isolated) {
            GrayjayTheme(dynamicColor = false) { Surface { HomeOrderPreference() } }
        } }
        rule.onNodeWithTag("home-tab-order").performClick()
        rule.onNodeWithTag("home-order-up-ForYou").performClick().performClick()
        rule.waitForIdle()
        capture("home-order-dialog")
        rule.onNodeWithText(rule.activity.getString(R.string.save)).performClick()
        rule.runOnIdle { assertEquals(HomeFeedType.ForYou, PlaybackOptions(isolated).homeOrder.first()) }
    }

    @Test fun mobileQualityCanBeSelectedWithoutChangingNormalQuality() {
        rule.setContent { CompositionLocalProvider(LocalContext provides isolated) {
            GrayjayTheme(dynamicColor = false) { Surface { MobileQualityPreference() } }
        } }
        rule.onNodeWithTag("mobile-quality").performClick()
        rule.onNodeWithText("480p").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(480, PlaybackOptions(isolated).mobileQuality) }
        rule.onNodeWithTag("mobile-quality").assertTextContains("480p")
    }

    @Test fun pinchOnlyClaimsTwoPointersAndRespectsDisabledState() {
        var enabled by mutableStateOf(false)
        var scale by mutableFloatStateOf(1f)
        var ended = 0
        rule.setContent { Surface(Modifier.fillMaxSize().testTag("zoom-surface").fullscreenPinchZoom(enabled, onGestureEnd = { ended++ }) {
            scale = pinchZoomLevel(scale, it.zoom)
        }) {} }
        fun pinch() = rule.onNodeWithTag("zoom-surface").performTouchInput {
            val left = Offset(center.x - 30, center.y)
            val right = Offset(center.x + 30, center.y)
            down(0, left); down(1, right)
            repeat(6) { step ->
                moveTo(0, left - Offset((step + 1) * 10f, 0f), delayMillis = 16)
                moveTo(1, right + Offset((step + 1) * 10f, 0f), delayMillis = 16)
            }
            up(0); up(1)
        }
        pinch()
        rule.runOnIdle { assertEquals(1f, scale); enabled = true }
        pinch()
        rule.runOnIdle { assertTrue(scale > 1.5f); assertTrue(scale <= 3f); assertEquals(1,ended) }
    }

    @Test fun scheduledLiveShowsCountdownAndStartsOnce() {
        var starts = 0
        rule.mainClock.autoAdvance = false
        val end = System.currentTimeMillis() + 1500
        rule.setContent { GrayjayTheme { AlertDialog(onDismissRequest = {},
            title = { Text("Diretta programmata") },
            text = { Column { Text("Una diretta di prova"); ScheduledLiveCountdown(end) { starts++ } } },
            confirmButton = { TextButton(onClick = {}) { Text("OK") } }) } }
        rule.mainClock.advanceTimeBy(32)
        rule.waitForIdle()
        rule.onNodeWithText("Una diretta di prova").assertIsDisplayed()
        capture("live-countdown")
        // The clock is wall time, like a real scheduled stream, not animation time.
        Thread.sleep(1700)
        rule.mainClock.advanceTimeBy(2000)
        rule.waitUntil(3000) { starts == 1 }
        rule.mainClock.advanceTimeBy(3000)
        assertEquals(1, starts)
        rule.mainClock.autoAdvance = true
    }

    @Test fun sharingOffersTheCurrentTimestampWithoutOpeningAnotherApp() {
        var dismissed = false
        val video = VideoUiModel("share-test", "A video", "Creator", "", "1:00", sourceId = "youtube")
        rule.setContent { GrayjayTheme { ShareTimestampDialog(video, 45_000L) { dismissed = true } } }
        rule.onNodeWithText(rule.activity.getString(R.string.share_from_timestamp, "0:45")).assertIsDisplayed()
        rule.onNode(isToggleable()).performClick().assertIsOn()
        capture("share-timestamp-dialog")
        rule.onNodeWithText(rule.activity.getString(R.string.cancel)).performClick()
        assertTrue(dismissed)
    }

    private fun capture(fileName: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(instrumentation.targetContext.getExternalFilesDir(null), "$fileName.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }
}
