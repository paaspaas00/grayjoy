package com.futo.platformplayer.compose.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.compose.PlaybackOptions
import com.futo.platformplayer.compose.ui.screens.*
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

class FullscreenPinchPanUiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var player: ExoPlayer
    private lateinit var context: Context
    private lateinit var preferenceName: String
    private var ready by mutableStateOf(false)
    private var alpha by mutableFloatStateOf(1f)
    private var fullscreen by mutableStateOf(true)
    private var toggles = 0
    private var seeks = 0
    private var seekBy = 0L
    private var holdStarts = 0
    private var holdEnds = 0
    private val video = VideoUiModel("gesture-grid", "Gesture grid", "Fixture", "", "1:00", sourceId = "youtube")

    @Before fun setup() {
        rule.runOnUiThread { rule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        rule.waitUntil(10_000) { rule.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
        rule.runOnUiThread {
            rule.activity.enableEdgeToEdge()
            player = ExoPlayer.Builder(rule.activity).build().apply {
                volume = 0f
                addListener(object : Player.Listener { override fun onPlaybackStateChanged(state: Int) { ready = state == Player.STATE_READY } })
            }
        }
        val base = rule.activity
        preferenceName = "pinch-pan-ui-" + UUID.randomUUID()
        context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) = base.getSharedPreferences(
                if (name == "playback_options") preferenceName else name, mode)
        }
        PlaybackOptions(context).pinchZoom = true
    }
    @After fun cleanup() {
        rule.runOnUiThread { player.release() }
        rule.activity.deleteSharedPreferences(preferenceName)
    }
    private fun show(hidden: Boolean = false) {
        alpha = if (hidden) 0f else 1f
        rule.setContent { CompositionLocalProvider(LocalContext provides context,
            LocalInteractionControls provides InteractionControls(volumeGesture = true, brightnessGesture = true)) {
            GrayjayTheme(dynamicColor = false, darkTheme = true) {
                PlayerSurface(video, player, PlaybackUiState(currentVideoId = video.id, durationMs = 60_000,
                    currentVideoWidth = 960, currentVideoHeight = 540), false, fullscreen,
                    canGoPrevious = false, canGoNext = false, onTogglePlayback = { toggles++ }, onSkipPrevious = {},
                    onSkipNext = {}, onSeekBy = { seekBy += it }, onSeek = { seeks++ }, onSpeedChange = {},
                    holdToSpeedEnabled = true, onSpeedHoldStart = { holdStarts++ }, onSpeedHoldEnd = { holdEnds++ },
                    onQualityChange = {}, onCaptionsEnabledChange = {}, onSubtitleLanguageChange = {},
                    onRetryPlayback = {}, onFullscreen = {}, controlsAlpha = alpha, modifier = Modifier.fillMaxSize())
            }
        } }
        rule.waitForIdle()
        if (hidden) { rule.runOnIdle { alpha = 1f }; rule.mainClock.advanceTimeBy(400) }
    }
    private fun nativeView(): PlayerView {
        fun find(view: android.view.View): PlayerView? {
            if (view is PlayerView) return view
            if (view is android.view.ViewGroup) for (index in 0 until view.childCount) find(view.getChildAt(index))?.let { return it }
            return null
        }
        return find(rule.activity.window.decorView) ?: error("No native PlayerView")
    }
    private fun transform(center: Offset, zoom: Float, pan: Offset = Offset.Zero) = rule.onNodeWithTag("media-player").performTouchInput {
        val span = 80f
        down(0, center - Offset(span/2, 0f)); down(1, center + Offset(span/2, 0f))
        repeat(12) { step ->
            val progress = (step + 1)/12f
            val half = span * (1f + (zoom - 1f)*progress) / 2
            val midpoint = center + pan*progress
            updatePointerTo(0, midpoint-Offset(half,0f)); updatePointerTo(1,midpoint+Offset(half,0f)); move(16)
        }
        up(0); up(1)
    }
    private fun capture(name: String): Bitmap {
        rule.waitForIdle()
        Thread.sleep(80)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("Screenshot unavailable")
        File(instrumentation.targetContext.getExternalFilesDir(null), "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        return bitmap
    }
    private fun assertCyan(bitmap: Bitmap, point: Offset) {
        val color = bitmap.getPixel(point.x.toInt(),point.y.toInt())
        assertTrue("Expected cyan marker at $point, got ${Integer.toHexString(color)}",
            android.graphics.Color.red(color)<80 && android.graphics.Color.green(color)>170 && android.graphics.Color.blue(color)>170)
    }

    @Test fun actualVideoKeepsThePinchFocusThenPansWithBothFingers() {
        show(hidden = true)
        val fixture = File(rule.activity.cacheDir, "gesture-grid-${UUID.randomUUID()}.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("gesture-grid.mp4").use { input -> fixture.outputStream().use { output -> input.copyTo(output) } }
        try {
            rule.runOnUiThread { player.setMediaItem(MediaItem.Builder().setMediaId(video.id).setUri(android.net.Uri.fromFile(fixture)).build()); player.prepare(); player.play() }
            rule.waitUntil(30_000) { ready && rule.onAllNodesWithTag("video-awaiting-frame").fetchSemanticsNodes().isEmpty() }
            rule.runOnUiThread { player.pause() }
            val bounds = rule.onNodeWithTag("media-player").fetchSemanticsNode().boundsInRoot
            val fitted = fittedVideoSize(Size(bounds.width,bounds.height),16f/9f)
            val marker = Offset((bounds.width-fitted.width)/2+fitted.width*732f/960f,
                (bounds.height-fitted.height)/2+fitted.height*132f/540f)
            capture("pinch-before").also { assertCyan(it,marker+Offset(bounds.left,bounds.top)); it.recycle() }
            transform(marker,2f)
            capture("pinch-focus").also { assertCyan(it,marker+Offset(bounds.left,bounds.top)); it.recycle() }
            val pan = Offset(-100f,70f)
            transform(Offset(bounds.width*.5f,bounds.height*.5f),1f,pan)
            capture("pinch-two-finger-pan").also { assertCyan(it,marker+pan+Offset(bounds.left,bounds.top)); it.recycle() }
            assertEquals(0,toggles); assertEquals(0,seeks); assertEquals(0L,seekBy)
            var x=0f; var y=0f
            rule.runOnIdle { x=nativeView().translationX; y=nativeView().translationY }
            rule.onNodeWithTag("media-player").performTouchInput { swipe(Offset(width*.5f,height*.35f),Offset(width*.6f,height*.35f)) }
            rule.runOnIdle { assertEquals(x,nativeView().translationX,.1f); assertEquals(y,nativeView().translationY,.1f); fullscreen=false }
            rule.waitForIdle()
            rule.runOnIdle { assertEquals(1f,nativeView().scaleX,.001f); assertEquals(0f,nativeView().translationX,.01f) }
        } finally { fixture.delete() }
    }

    @Test fun twoFingerGestureDoesNotChangeLevelsAndTheRemainingFingerIsQuarantined() {
        show(hidden = true)
        val audio=rule.activity.getSystemService(AudioManager::class.java)
        val oldVolume=audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val oldBrightness=rule.activity.window.attributes.screenBrightness
        try {
            rule.runOnUiThread { audio.setStreamVolume(AudioManager.STREAM_MUSIC,audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)/2,0); rule.activity.window.attributes=rule.activity.window.attributes.apply {screenBrightness=.5f} }
            val before=audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            rule.onNodeWithTag("media-player").performTouchInput {
                val a=Offset(width*.6f,height*.4f); val b=a+Offset(100f,0f)
                down(0,a); down(1,b)
                repeat(8){ step -> updatePointerTo(0,a+Offset(step*5f,-step*8f));updatePointerTo(1,b+Offset(step*12f,-step*8f));move(16) }
                up(1); moveTo(0,a+Offset(50f,-150f),100); advanceEventTime(650); up(0)
            }
            rule.runOnIdle { assertEquals(before,audio.getStreamVolume(AudioManager.STREAM_MUSIC)); assertEquals(.5f,rule.activity.window.attributes.screenBrightness,.01f) }
            assertEquals(0,holdStarts); assertEquals(0,toggles); assertEquals(0,seeks); assertEquals(0L,seekBy)
            rule.onNodeWithTag("player-settings").assertDoesNotExist()
            rule.onNodeWithTag("media-player").performTouchInput { click(center) }
            rule.onNodeWithTag("player-play-pause").performClick()
            assertEquals(1,toggles)
            rule.onNodeWithTag("media-player").performTouchInput { swipe(Offset(width*.9f,height*.6f),Offset(width*.9f,height*.25f)) }
            rule.runOnIdle { assertTrue(audio.getStreamVolume(AudioManager.STREAM_MUSIC)>before) }
        } finally { rule.runOnUiThread { audio.setStreamVolume(AudioManager.STREAM_MUSIC,oldVolume,0);rule.activity.window.attributes=rule.activity.window.attributes.apply {screenBrightness=oldBrightness} } }
    }

    @Test fun pinchingOverTheSeekBarDoesNotCommitASeekButAFreshSingleDragStillWorks() {
        show()
        val bounds=rule.onNodeWithTag("media-player").fetchSemanticsNode().boundsInRoot
        val slider=rule.onNodeWithTag("player-seek-touch-area").fetchSemanticsNode().boundsInRoot
        // Use the upper part of the seek hit area, outside Android's bottom system-gesture zone.
        val point=Offset(slider.center.x,slider.top+slider.height*.15f)-Offset(bounds.left,bounds.top)
        transform(point,1.2f,Offset(0f,-70f))
        rule.runOnIdle { assertEquals(0,seeks); assertEquals(0,toggles) }
        rule.onNodeWithTag("player-seek-touch-area").performTouchInput {
            swipe(Offset(width*.75f,height*.15f),Offset(width*.25f,height*.15f))
        }
        rule.runOnIdle { assertEquals(1,seeks) }
    }

    @Test fun twoFingersCancelAPressedTransportButtonWithoutChangingTheClickTargets() {
        show()
        val surface=rule.onNodeWithTag("media-player").fetchSemanticsNode().boundsInRoot
        val button=rule.onNodeWithTag("player-play-pause").fetchSemanticsNode().boundsInRoot
        transform(button.center-Offset(surface.left,surface.top),1.4f,Offset(20f,20f))
        rule.runOnIdle { assertEquals(0,toggles); assertEquals(0,seeks); assertEquals(0L,seekBy) }
        val after=rule.onNodeWithTag("player-play-pause").fetchSemanticsNode().boundsInRoot
        assertEquals(button,after)
        rule.onNodeWithTag("player-play-pause").performClick()
        rule.runOnIdle { assertEquals(1,toggles) }
    }
}
