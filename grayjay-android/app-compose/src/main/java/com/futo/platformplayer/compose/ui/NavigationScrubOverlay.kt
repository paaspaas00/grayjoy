package com.futo.platformplayer.compose.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.*
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import kotlinx.coroutines.delay

internal fun browseHeaderHeight(compact: Boolean) = if (compact) 56.dp else 64.dp

/** A fast sweep never starts a pager, image request or feed for intermediate tabs. */
@Composable
internal fun NavigationScrubOverlay(
    motion: BarMotion?, parked: GrayjayDestination?, onPark: (GrayjayDestination?) -> Unit,
) {
    val candidate = motion?.preview
    LaunchedEffect(candidate) {
        if (motion != null && candidate != null) {
            // Merely crossing a wide tab slowly must not inflate a new screen.
            // Sample the pointer here, never in composition or on every move.
            var start = motion.position
            while (true) {
                delay(165)
                val end = motion.position
                if (!end.isFinite() || kotlin.math.abs(end - start) < .14f) break
                start = end
            }
        }
        onPark(candidate)
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val placeholder = candidate?.takeUnless { it == parked }
    AnimatedContent(placeholder, modifier = Modifier.fillMaxSize(), label = "navigation-peek", transitionSpec = {
        val dir = if (((targetState?.ordinal ?: 0) >= (initialState?.ordinal ?: 0)) != rtl) 1 else -1
        val enter = fadeIn(tween(110)) + slideInHorizontally(tween(150)) { dir * it / 22 }
        val exit = if (targetState == null) fadeOut(tween(135))
            else fadeOut(tween(120, 35)) + slideOutHorizontally(tween(150)) { -dir * it / 30 }
        (enter togetherWith exit).using(null)
    }) { destination ->
        if (destination != null) ScrubOutline(destination)
    }
}

/** A single static drawing rather than a bitmap cache of potentially private pages. */
@Composable
private fun ScrubOutline(destination: GrayjayDestination) {
    val colors = MaterialTheme.colorScheme
    val settings = destination == GrayjayDestination.Settings
    val search = destination == GrayjayDestination.Search
    val following = destination == GrayjayDestination.Subscriptions
    val home = destination == GrayjayDestination.Home
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val panel = if (settings) colors.surfaceContainer else colors.background
    val compact = com.futo.platformplayer.compose.ui.screens.compactUi()
    // Like the real browse header, paint edge-to-edge but lay out all content below system icons.
    Column(Modifier.fillMaxSize().background(panel).statusBarsPadding().testTag("navbar-outline")
        .clearAndSetSemantics { }.pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        }) {
        Box(Modifier.fillMaxWidth().height(browseHeaderHeight(compact)).testTag("navbar-outline-header")
            .padding(horizontal = if (settings) 20.dp else 18.dp),
            contentAlignment = if (settings) Alignment.CenterStart else Alignment.Center) {
            val title = when {
                home -> R.string.app_name
                settings -> R.string.preferences_heading
                else -> destination.titleRes
            }
            Text(stringResource(title), maxLines = 1,
                style = if (compact && !settings) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
        }
        Canvas(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 6.dp)) {
            val width = size.width
            val ink = colors.onSurface.copy(alpha = .085f)
            val faint = colors.onSurface.copy(alpha = .045f)
            val gap = 10.dp.toPx()
            var y = 0f
            fun bar(x: Float, top: Float, w: Float, h: Float, color: androidx.compose.ui.graphics.Color, r: Float = h / 2f) {
                drawRoundRect(color, Offset(x,top), Size(w,h), CornerRadius(r))
            }
            scale(if (rtl) -1f else 1f, 1f) {
                if (settings || search) {
                    bar(0f, y, width, gap * 5, colors.surfaceContainerHigh)
                    bar(4*gap, y+2*gap, width*.52f, gap, ink)
                    y += gap * 7
                }
                if (following) {
                    val cell = width / 5
                    repeat(5) { bar(it*cell, y, cell*.8f, cell*.8f, faint) }
                    y += cell + gap
                } else if (!settings) {
                    val cell = width / 4
                    repeat(4) { bar(it*cell, y, cell-gap, gap*3, if (it == 0) colors.secondaryContainer else faint) }
                    y += gap*5
                }
                if (search) {
                    bar(0f, y, width*.62f, gap*1.35f, ink)
                    bar(0f, y+gap*2.7f, width*.85f, gap, faint)
                    return@scale
                }
                val row = gap * if (settings) 6.5f else 9.5f
                repeat(12) { i ->
                    if (y >= size.height) return@scale
                    if (settings && i % 4 == 0) {
                        y += gap
                        bar(gap, y, width*.36f, gap, ink)
                        y += gap*2.5f
                    }
                    val start = if (settings) gap*1.5f else width*.43f
                    if (settings) bar(0f, y, width, row-2.dp.toPx(), colors.surface, gap)
                    else bar(0f, y, width*.39f, row-gap*1.5f, faint, gap*1.2f)
                    bar(start, y+row*.24f, (width-start)*(if (i % 3 == 1) .6f else .81f), gap*1.1f, ink)
                    bar(start, y+row*.54f, (width-start)*.48f, gap*.85f, faint)
                    y += row
                }
            }
        }
    }
}
