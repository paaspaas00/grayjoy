package com.futo.platformplayer.compose

import com.futo.platformplayer.compose.engine.PlaybackQualityPolicy
import com.futo.platformplayer.compose.recognition.CaptureGain
import com.futo.platformplayer.compose.ui.VideoUiModel
import org.junit.Assert.*
import org.junit.Test

class PlaybackDefaultsTest {
    @Test fun defaultsFollowContentAndNetworkWithoutOverridingPreferences() {
        val video = VideoUiModel("v", "Video", "Creator", "", "")
        val music = video.copy(isMusic = true)
        val wifi = PlaybackQualityPolicy(null, false, 720)
        assertEquals(1080, wifi.forItem(video))
        assertEquals(480, wifi.forItem(music))
        assertEquals(480, wifi.forItem(video.copy(sourceId = "spotify")))
        assertEquals(0, wifi.forItem(video.copy(sourceId = "other")))
        assertEquals(720, wifi.copy(mobile = true).forItem(video))
        assertEquals(360, wifi.copy(explicit = 360).forItem(music))
        assertEquals(0, wifi.copy(explicit = 0).forItem(video))
        assertEquals(1080, wifi.copy(mobile = true, mobileHeight = -1).forItem(video))
    }

    @Test fun boostDoesNotAmplifySilenceOrOverflowOnPeaks() {
        val gain = CaptureGain()
        val quiet = shortArrayOf(-60, 60)
        gain.apply(quiet, 60.0)
        assertTrue(quiet[0] < -60 && quiet[1] > 60)
        val silence = ShortArray(512)
        gain.apply(silence, 0.0)
        assertTrue(silence.all { it.toInt() == 0 })
        val peaks = shortArrayOf(Short.MIN_VALUE, Short.MAX_VALUE)
        gain.apply(peaks, 2000.0)
        assertTrue(peaks[0] < -32000 && peaks[1] > 32000)
    }
}
