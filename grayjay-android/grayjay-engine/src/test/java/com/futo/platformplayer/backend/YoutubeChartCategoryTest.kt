package com.futo.platformplayer.backend

import org.junit.Assert.*
import org.junit.Test
import org.schabi.newpipe.extractor.services.youtube.YoutubeService

class YoutubeChartCategoryTest {
    @Test fun eachCategoryUsesAnExplicitSupportedNonLiveKiosk() {
        val kiosks = YoutubeService(0).kioskList
        assertEquals(4, YoutubeChartCategory.entries.map { it.kioskId }.distinct().size)
        YoutubeChartCategory.entries.forEach {
            assertTrue(kiosks.availableKiosks.contains(it.kioskId))
            assertNotEquals("live", it.kioskId)
            assertNotEquals("Trending", it.kioskId)
        }
    }
    @Test fun corruptedStoredCategoriesRecoverToGaming() {
        assertEquals(YoutubeChartCategory.Gaming, YoutubeChartCategory.fromName(null))
        assertEquals(YoutubeChartCategory.Gaming, YoutubeChartCategory.fromName("garbage"))
        assertEquals(YoutubeChartCategory.Gaming, YoutubeChartCategory.fromName("Gaming"))
    }
}
