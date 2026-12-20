package com.futo.platformplayer.compose.engine

import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.media3.common.Player
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.compose.playback.PlaybackNotificationService
import com.futo.platformplayer.compose.ui.VideoUiModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AndroidStopResumeTest {
    @get:Rule val activity = ActivityScenarioRule(ComponentActivity::class.java)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var engine: AndroidGrayjayEngine

    @Test fun playAfterAndroidStopWhilePaused() = exercise(paused = true)
    @Test fun playAfterAndroidStopWhilePlayingVideo() = exercise(paused = false)

    private fun exercise(paused: Boolean) {
        val context = instrumentation.targetContext
        val file = File.createTempFile("stop-test-", if (paused) ".wav" else ".mp4", context.cacheDir)
        try {
            if (paused) {
                // Sparse silence: reproduce the exact phone position without a 25-minute asset.
                val bytes = 1507 * 32000
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                    .put("RIFF".toByteArray()).putInt(bytes + 36).put("WAVEfmt ".toByteArray()).putInt(16)
                    .putShort(1).putShort(1).putInt(16000).putInt(32000).putShort(2).putShort(16)
                    .put("data".toByteArray()).putInt(bytes)
                RandomAccessFile(file, "rw").use { it.write(header.array()); it.setLength(44L + bytes) }
            } else instrumentation.context.assets.open("gesture-grid.mp4").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val queue = List(3) { VideoUiModel("stop-$it", "Stop fixture $it", "Fixture", "", if (paused) "25:07" else "0:08",
                sourceId = "fixture", playbackUrl = file.toURI().toString(), playbackMimeType = if (paused) "audio/wav" else "video/mp4") }
            activity.scenario.onActivity {
                engine = AndroidGrayjayEngine(it)
                engine.player.volume = 0f
                engine.open(queue, queue[1].id, true)
            }
            await("initial playback") { isPlaying && currentPosition > 20 }
            val requested = if (paused) 1_203_748L else 2_500L
            activity.scenario.onActivity {
                if (paused) engine.pausePlayback()
                engine.player.seekTo(requested)
            }
            await("seek") { playbackState == Player.STATE_READY && currentPosition >= requested - 5 && isPlaying != paused }
            instrumentation.uiAutomation.adoptShellPermissionIdentity("android.permission.MEDIA_CONTENT_CONTROL")
            val controller: MediaController
            try {
                controller = context.getSystemService(MediaSessionManager::class.java).getActiveSessions(null)
                    .single { it.packageName == context.packageName }
                controller.transportControls.stop()
            } finally { instrumentation.uiAutomation.dropShellPermissionIdentity() }
            await("Android STOP") { playbackState == Player.STATE_IDLE }
            var stopped = 0L
            activity.scenario.onActivity {
                stopped = engine.player.currentPosition
                if (paused) assertEquals(requested.toDouble(), stopped.toDouble(), 5.0)
                assertEquals(1, engine.player.currentMediaItemIndex)
                assertFalse(engine.playback.value.isPlaying)
                engine.togglePlayback()
                assertEquals(stopped, engine.player.currentPosition)
            }
            val resumed = await("Play after STOP at $stopped") { isPlaying && playbackState == Player.STATE_READY }
            assertTrue("Unexpected resume: $stopped -> $resumed", resumed in stopped..stopped + 1000)
            val advanced = await("position advancing") { isPlaying && currentPosition >= resumed + 400 }
            android.util.Log.i("GrayjoyStopTest", "paused=$paused stopped=$stopped resumed=$resumed advanced=$advanced")
            activity.scenario.onActivity {
                val player = engine.player
                assertEquals(1, player.currentMediaItemIndex)
                assertEquals(queue.map { it.id }, List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId })
                assertTrue(PlaybackNotificationService.hosts(player))
            }
            controller.transportControls.stop()
            await("second STOP") { playbackState == Player.STATE_IDLE }
            activity.scenario.onActivity {
                engine.player.seekTo(1500)
                PlaybackNotificationService.toggleAttachedPlayback()
            }
            await("PiP resume after seek") { isPlaying && currentPosition in 1550..3000 }
            controller.transportControls.stop()
            val secondPosition = await("STOP before system Play") { playbackState == Player.STATE_IDLE }
            controller.transportControls.play()
            await("system Play after STOP") { isPlaying && currentPosition in (secondPosition + 50)..(secondPosition + 1500) }
            activity.scenario.onActivity {
                engine.closePlayback()
                engine.togglePlayback()
                assertEquals(0, engine.player.mediaItemCount)
                assertFalse(engine.player.isPlaying)
            }
        } finally {
            if (::engine.isInitialized) activity.scenario.onActivity { engine.release() }
            file.delete()
        }
    }

    private fun await(label: String, condition: Player.() -> Boolean): Long {
        val deadline = SystemClock.elapsedRealtime() + 10000
        var position = -1L
        while (SystemClock.elapsedRealtime() < deadline) {
            activity.scenario.onActivity { if (engine.player.condition()) position = engine.player.currentPosition }
            if (position >= 0) return position
            Thread.sleep(25)
        }
        error("Timed out: $label")
    }
}
