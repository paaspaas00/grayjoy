package com.futo.platformplayer.compose.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.futo.platformplayer.compose.ui.screens.*
import com.futo.platformplayer.compose.ui.theme.GrayjayTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class PreferenceArtworkTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun everyPageHasItsOwnMotionInLightAndDark() {
        var dark by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            GrayjayTheme(dynamicColor = false, darkTheme = dark) {
                Column(Modifier.fillMaxSize().systemBarsPadding().background(MaterialTheme.colorScheme.surfaceContainer)
                    .testTag("preference-gallery"), verticalArrangement = Arrangement.Center) {
                    PreferencePage.entries.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            pair.forEach { PreferenceIllustration(it, true, Modifier.weight(1f, fill = false).aspectRatio(300f/144f)) }
                        }
                    }
                    PreferenceChoice.entries.chunked(6).forEach { group ->
                        Row(Modifier.fillMaxWidth().weight(.75f), horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically) {
                            group.forEach { PreferenceMiniature(it, Modifier.weight(1f, fill = false).aspectRatio(1f)) }
                        }
                    }
                }
            }
        }
        val tags = PreferencePage.entries.map { "prefs-art-${it.name}" } +
            PreferenceChoice.entries.map { "prefs-mini-${it.name}" }
        for (mode in listOf("light","dark")) {
            rule.runOnUiThread { dark = mode == "dark" }
            rule.mainClock.advanceTimeBy(if (dark) 3860 else 320)
            fun frame(suffix: String): Bitmap {
                val bitmap = rule.onNodeWithTag("preference-gallery").captureToImage().asAndroidBitmap()
                File(rule.activity.getExternalFilesDir(null), "prefs-gallery-$mode-$suffix.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                return bitmap
            }
            val first = frame("start")
            rule.mainClock.advanceTimeBy(1540)
            val second = frame("end")
            val origin = rule.onNodeWithTag("preference-gallery").fetchSemanticsNode().boundsInRoot.topLeft
            tags.forEach { tag ->
                val r = rule.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.translate(-origin)
                val w = r.width.toInt().coerceAtMost(first.width - r.left.toInt())
                val h = r.height.toInt().coerceAtMost(first.height - r.top.toInt())
                fun tile(source: Bitmap) = Bitmap.createBitmap(source, r.left.toInt(), r.top.toInt(), w, h)
                val a = tile(first)
                val b = tile(second)
                assertFalse("$mode: $tag is static", a.sameAs(b))
                a.recycle(); b.recycle()
            }
            first.recycle(); second.recycle()
        }
    }
}
