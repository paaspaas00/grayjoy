package com.futo.platformplayer.compose.onboarding

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.rememberPlaybackOptions
import com.futo.platformplayer.compose.ui.LocalInteractionControls

@Composable
internal fun GestureSetupPage(pinch: Boolean, active: Boolean) {
    GestureIllustration(pinch, active, Modifier.fillMaxWidth().height(180.dp))
    GestureOptions(pinch)
}

@Composable
internal fun GestureIllustration(pinch: Boolean, active: Boolean, modifier: Modifier) {
    val phase = setupArtworkPhase(active, 3400)
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(RoundedCornerShape(24.dp))
        .background(colors.primaryContainer).testTag(if (pinch) "pinch-demo" else "levels-demo")) {
        Canvas(Modifier.matchParentSize()) {
            val p = FastOutSlowInEasing.transform(((1f - kotlin.math.abs(phase.value * 2f - 1f)) * 1.25f - .125f).coerceIn(0f, 1f))
            val w = size.width
            val h = size.height
            val focus = Offset(.61f*w, .39f*h)
            scale(if (pinch) 1f + .8f*p else 1f, pivot = focus) {
                drawCircle(colors.tertiary, h*.13f, focus)
                fun ridge(x: Float, y: Float, color: Color) {
                    drawPath(Path().apply {
                        moveTo(-.5f*w,h); lineTo(x*w,y*h); lineTo(1.5f*w,h); close()
                    }, color)
                }
                ridge(.72f,.55f,colors.primary.copy(alpha = .42f))
                ridge(.23f,.39f,colors.primary)
            }
            fun touch(point: Offset) {
                drawCircle(Color.Black.copy(.18f), 18.dp.toPx(), point)
                drawCircle(Color.White, 13.dp.toPx(), point, style = Stroke(2.dp.toPx()))
                drawCircle(Color.White.copy(.88f), 7.dp.toPx(), point)
            }
            if (pinch) {
                val d = Offset(w*(.08f+.16f*p), -h*(.09f+.18f*p))
                touch(focus - d); touch(focus + d)
            } else {
                for (side in listOf(.18f, .82f)) {
                    val top = Offset(w*side, maxOf(h*.30f, 53.dp.toPx()).coerceAtMost(h*.55f))
                    val bottom = Offset(w*side,h*.83f)
                    val finger = bottom + (top-bottom) * (if (side < .5f) p else 1f-p)
                    drawLine(colors.onPrimaryContainer.copy(.4f), top, bottom, 8.dp.toPx(), StrokeCap.Round)
                    drawLine(Color.White, bottom, finger, 6.dp.toPx(), StrokeCap.Round)
                    touch(finger)
                }
            }
        }
        if (!pinch) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Icon(Icons.Filled.WbSunny, null, Modifier.absoluteOffset(maxWidth*.18f-12.dp, 9.dp), tint = colors.onPrimaryContainer)
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.absoluteOffset(maxWidth*.82f-12.dp, 9.dp), tint = colors.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun GestureOptions(pinch: Boolean) {
    if (pinch) {
        val options = rememberPlaybackOptions()
        Text(stringResource(R.string.pinch_zoom_description))
        SetupToggle(stringResource(R.string.pinch_zoom), options.pinchZoom, { options.pinchZoom = it })
    } else {
        val controls = LocalInteractionControls.current
        Text(stringResource(R.string.fullscreen_brightness_gesture_description))
        SetupToggle(stringResource(R.string.fullscreen_brightness_gesture), controls.brightnessGesture, controls.setBrightnessGesture)
        Text(stringResource(R.string.fullscreen_volume_gesture_description))
        SetupToggle(stringResource(R.string.fullscreen_volume_gesture), controls.volumeGesture, controls.setVolumeGesture)
    }
}
