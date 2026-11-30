package com.futo.platformplayer.compose

import android.content.Context
import android.content.res.Resources
import com.futo.platformplayer.backend.YoutubeChartCategory
import java.util.Locale

internal fun youtubeChartCountry(appLocale: Locale, systemLocale: Locale): String =
    sequenceOf(appLocale.country, systemLocale.country).map { it.uppercase(Locale.ROOT) }
        .firstOrNull { it.matches(Regex("[A-Z]{2}")) } ?: "US"

internal fun youtubeChartCountry(context: Context): String = youtubeChartCountry(
    context.resources.configuration.locales[0], Resources.getSystem().configuration.locales[0])

internal fun youtubeChartCacheKey(context: Context, category: YoutubeChartCategory): String =
    "charts-v1:${category.name}:${youtubeChartCountry(context)}"

internal val YoutubeChartCategory.labelRes: Int get() = when(this) {
    YoutubeChartCategory.Music -> R.string.chart_music
    YoutubeChartCategory.Gaming -> R.string.chart_gaming
    YoutubeChartCategory.Trailers -> R.string.chart_trailers
    YoutubeChartCategory.Podcasts -> R.string.chart_podcasts
}
