package com.futo.platformplayer.compose

import com.futo.platformplayer.compose.background.liveReminderDelay
import com.futo.platformplayer.compose.ui.HomeFeedType
import com.futo.platformplayer.compose.ui.VideoUiModel
import com.futo.platformplayer.compose.ui.countdownLabel
import com.futo.platformplayer.compose.ui.screens.pinchZoomLevel
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class NovemberHomePlaybackOptionsTest {
    @Test fun timestampsAcceptSecondsAndHourMinuteNotation() {
        assertEquals(45_000L, youtubeTimestampMs("https://www.youtube.com/watch?v=id&t=45s"))
        assertEquals(45_000L, youtubeTimestampMs("https://youtu.be/id?t=45"))
        assertEquals(3_723_000L, youtubeTimestampMs("https://youtube.com/watch?v=id&t=1h2m3s"))
        assertEquals(62_000L, youtubeTimestampMs("https://m.youtube.com/watch?v=id#t=1m2s"))
        assertEquals(0L, youtubeTimestampMs("https://youtu.be/id?start=0"))
        assertEquals(12_000L, youtubeTimestampMs("https://youtu.be/id?time_continue=12"))
    }

    @Test fun malformedAndForeignTimestampLinksAreRejected() {
        listOf("-1", "9223372036854775807", "999999999999999h", "nope", "NaN", "1m-2s", "", "%zz").forEach {
            assertNull(it, youtubeTimestampMs("https://youtube.com/watch?v=id&t=$it"))
        }
        assertNull(youtubeTimestampMs("https://youtube.com.evil.example/watch?v=id&t=45"))
        assertNull(youtubeTimestampMs("https://example.org/watch?v=id&t=45"))
        assertNull(youtubeTimestampMs("not a url"))
    }

    @Test fun sharingReplacesPreviousTimestampAndRoundTrips() {
        val url = youtubeTimestampLink("https://www.youtube.com/watch?v=id&t=20s&start=12#t=50", 45_999L)
        assertEquals("https://www.youtube.com/watch?v=id&t=45s", url)
        assertEquals(45_000L, youtubeTimestampMs(url))
        assertEquals("https://example.org/song", youtubeTimestampLink("https://example.org/song", 42L))
    }

    @Test fun timestampFuzzDoesNotOverflowOrThrow() {
        val random = Random(6101)
        repeat(10_000) {
            val value = buildString { repeat(random.nextInt(1, 45)) { append("0123456789hms-%+"[random.nextInt(15)]) } }
            youtubeTimestampMs("https://youtube.com/watch?v=x&t=$value")?.let { assertTrue(it >= 0) }
        }
    }

    @Test fun homeOrderingRepairsUnknownDuplicatesAndMissingTabs() {
        val order = normalizedHomeOrder(listOf("ForYou", "garbage", "ForYou", "Live"))
        assertEquals(HomeFeedType.ForYou, order.first())
        assertEquals(HomeFeedType.entries.size, order.size)
        assertEquals(HomeFeedType.entries.toSet(), order.toSet())
        assertEquals(HomeFeedType.entries, normalizedHomeOrder(emptyList()))
    }

    @Test fun forYouDropsLiveAndScheduledIncludingRestoredCachedCards() {
        val normal = VideoUiModel("normal", "Normal", "Creator", "", "", sourceId = "youtube")
        val items = listOf(normal, normal.copy(id = "live", isLive = true),
            normal.copy(id = "future", scheduledStartAtMs = Long.MAX_VALUE))
        assertEquals(listOf("normal"), videosForHomeFeed(HomeFeedType.ForYou, items).map { it.id })
        assertEquals(items, videosForHomeFeed(HomeFeedType.Live, items))
    }

    @Test fun pinchZoomClampsAndIgnoresInvalidInput() {
        assertEquals(3f, pinchZoomLevel(2f, 10f))
        assertEquals(1f, pinchZoomLevel(2f, .1f))
        assertEquals(2f, pinchZoomLevel(2f, Float.NaN))
        assertEquals(2f, pinchZoomLevel(2f, Float.POSITIVE_INFINITY))
        assertEquals(2f, pinchZoomLevel(2f, -1f))
    }

    @Test fun reminderDelayAndCountdownRespectZeroAndPastSchedules() {
        assertEquals(900_000L, liveReminderDelay(2_000_000, 10, 500_000))
        assertEquals(0L, liveReminderDelay(20_000, 10, 500_000))
        assertEquals(1_500_000L, liveReminderDelay(2_000_000, 0, 500_000))
        assertEquals("0:00", countdownLabel(-1))
        assertEquals("1:02", countdownLabel(62))
        assertEquals("1:01:01", countdownLabel(3661))
    }

    @Test fun mobileQualityFollowsTheNetworkButDoesNotUndoManualOverrides() {
        assertEquals(360, networkQualityUpdate(1080, 1080, 360))
        assertEquals(1080, networkQualityUpdate(360, 360, 1080))
        assertEquals(360, networkQualityUpdate(null, 0, 360))
        assertEquals(0, networkQualityUpdate(360, 360, 0))
        assertNull(networkQualityUpdate(720, 1080, 360))
        assertNull(networkQualityUpdate(360, 360, 360))
    }
}
