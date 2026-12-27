package com.futo.platformplayer.compose.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import kotlin.math.abs

/** Small animated margin illustrations for individual radio-choice pages. */
@Composable
internal fun PreferenceMiniature(option: PreferenceChoice, modifier: Modifier) {
    PreferenceCanvas(modifier.testTag("prefs-mini-${option.name}"), true, 64f) { t ->
        val v = wave(t)
        dot(32f,32f,30f,haze)
        when (option) {
            PreferenceChoice.SponsorBlock -> {
                box(4f,29f,56f,6f,3f,sky)
                box(24f,29f,16f,6f,3f,mint)
                arc(32f,30f,11f,190f,160f,accent,2f)
                dot(8f + 48f*v,32f,5f,gold,2f)
            }
            PreferenceChoice.Theme -> {
                dot(31f,32f,21f,gold,2.4f)
                dot(23f+17f*v,28f,16f,ink)
                shine(27f+17f*v,24f,6f,paper)
                shine(12f,12f,5f,accent)
            }
            PreferenceChoice.Language -> {
                dot(30f,30f,22f,mint,2.5f)
                for (i in -1..1) {
                    val y = 30f+10f*i
                    line(12f,y,48f,y,ink,1.8f)
                }
                val r = 5f+6f*v
                draw.drawOval(ink, Offset(30f-r,8f), androidx.compose.ui.geometry.Size(2*r,44f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                dot(47f,46f,12f,paper,2f)
                tick(47f,46f,6f)
            }
            PreferenceChoice.Speed -> {
                arc(32f,39f,22f,180f,180f,accent,8f)
                arc(32f,39f,22f,180f,35f+110f*v,blue,4f)
                draw.rotate(-55f+110f*v,Offset(32f,39f)) { line(32f,39f,32f,20f,coral,3.8f) }
                dot(32f,39f,5f,gold,2f)
                line(24f,51f,40f,51f,accent,3f)
            }
            PreferenceChoice.Quality -> {
                box(6f,12f,52f,39f,7f,ink)
                box(10f,16f,44f,31f,4f,sky)
                for (i in 0..3) for (j in 0..2) {
                    val c = if (i+j<2) gold else if (i+j<4) blue else mint
                    box(13f+10f*i,19f+9f*j,8f,7f,1f,c)
                }
                line(15f+34f*v,15f,15f+34f*v,48f,ink,2.5f)
            }
            PreferenceChoice.AudioQuality -> {
                for (i in -3..3) {
                    val h = 4f+(18f-abs(i)*4f)*wave(4*t+i*.19f)
                    line(32f+i*7f,32f-h,32f+i*7f,32f+h,if (i==0) coral else accent,4.4f)
                }
            }
            PreferenceChoice.AudioLanguage -> {
                box(7f,10f,49f,38f,12f,sky,2.5f)
                line(18f,48f,18f,55f,ink,3f); line(18f,55f,27f,48f,ink,3f)
                note(29f,39f-4f*v,coral)
                shine(45f,26f,3.5f+2f*v,ink)
            }
            PreferenceChoice.TitleLanguage -> {
                box(5f,11f,54f,41f,7f,ink)
                triangle(32f,26f,8f,gold)
                line(13f,39f,49f,39f,paper,3f)
                line(18f,45f,28f+18f*v,45f,mint,3f)
            }
            PreferenceChoice.SubscriptionFetch -> {
                for (i in 2 downTo 0) {
                    val y = 14f+i*(5f+3f*v)
                    box(10f+i*3f,y,42f,25f,5f,when (i) { 0 -> paper; 1 -> blue; else -> mint },2.3f)
                }
                triangle(30f,26f,7f,ink)
            }
            PreferenceChoice.YoutubeBackend -> {
                for (i in 0..1) {
                    val x = 13f+i*37f
                    line(32f,46f,x,22f,accent,2.5f)
                    dot(x,20f,10f,lerp(sky,mint,if (i==0) v else 1f-v),2f)
                }
                dot(32f,45f,13f,coral,2.5f)
                triangle(32f,45f,6f,ink)
            }
            PreferenceChoice.DuckVolume -> {
                for (i in 0..2) {
                    val x = 15f+i*17f
                    val y = 18f+27f*wave(2*t+i*.33f)
                    line(x,12f,x,52f,accent,3f)
                    box(x-6f,y-4f,12f,8f,3f,when (i) { 0 -> mint; 1 -> gold; else -> blue },2f)
                }
            }
            PreferenceChoice.Mobile -> {
                for (i in 0..3) {
                    val h = 9f+i*10f
                    box(8f+i*13f,52f-h,9f,h,3f,lerp(sky,mint,(v*3.8f - i + .3f).coerceIn(0f,1f)),2f)
                }
            }
        }
    }
}
