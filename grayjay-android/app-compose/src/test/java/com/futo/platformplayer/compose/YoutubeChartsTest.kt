package com.futo.platformplayer.compose

import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class YoutubeChartsTest {
    @Test fun countryUsesAnExplicitAppRegionOrTheDeviceRegionNotLanguageAsCountry() {
        assertEquals("IT", youtubeChartCountry(Locale.ITALIAN, Locale.ITALY))
        assertEquals("GB", youtubeChartCountry(Locale.UK, Locale.ITALY))
        assertEquals("IT", youtubeChartCountry(Locale.ENGLISH, Locale.ITALY))
        assertEquals("US", youtubeChartCountry(Locale.ROOT, Locale.ROOT))
    }
}
