package com.futo.platformplayer.backend

/** Explicit kiosk IDs: the service default is Live, never a trending chart. */
enum class YoutubeChartCategory(val kioskId: String) {
    Music("trending_music"),
    Gaming("trending_gaming"),
    Trailers("trending_movies_and_shows"),
    Podcasts("trending_podcasts_episodes");

    companion object {
        fun fromName(name: String?): YoutubeChartCategory = entries.firstOrNull { it.name == name } ?: Gaming
    }
}
