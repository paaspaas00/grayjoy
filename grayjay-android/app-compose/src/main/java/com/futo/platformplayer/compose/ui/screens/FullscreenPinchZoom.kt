package com.futo.platformplayer.compose.ui.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.min

internal fun pinchZoomLevel(current: Float, delta: Float): Float =
    if (!delta.isFinite() || delta <= 0f) current else (current * delta).coerceIn(1f, 3f)

internal data class PinchPanChange(val previousCentroid: Offset, val centroid: Offset, val zoom: Float, val viewport: Size)

internal fun fittedVideoSize(viewport: Size, aspectRatio: Float): Size {
    if (!viewport.width.isFinite() || !viewport.height.isFinite() || viewport.width <= 0 || viewport.height <= 0) return Size.Zero
    if (!aspectRatio.isFinite() || aspectRatio <= 0) return viewport
    val width = min(viewport.width, viewport.height * aspectRatio)
    return Size(width, width / aspectRatio)
}

@Immutable internal data class VideoViewportTransform(val scale: Float = 1f, val offset: Offset = Offset.Zero) {
    fun constrained(content: Size): VideoViewportTransform {
        val zoom = scale.takeIf { it.isFinite() }?.coerceIn(1f, 3f) ?: 1f
        if (zoom <= 1f || content.width <= 0 || content.height <= 0) return VideoViewportTransform()
        // Keep the zoomed picture covering its original fitted rectangle. Letterboxing never
        // grows beyond its unzoomed size, and every point on the picture can be the pinch focus.
        val x = content.width * (zoom - 1f) / 2f
        val y = content.height * (zoom - 1f) / 2f
        return VideoViewportTransform(zoom, Offset(
            (offset.x.takeIf { it.isFinite() } ?: 0f).coerceIn(-x, x),
            (offset.y.takeIf { it.isFinite() } ?: 0f).coerceIn(-y, y)))
    }
    fun transformed(change: PinchPanChange, aspectRatio: Float): VideoViewportTransform {
        val content = fittedVideoSize(change.viewport, aspectRatio)
        val current = constrained(content)
        val nextScale = pinchZoomLevel(current.scale, change.zoom)
        val from = change.previousCentroid
        val to = change.centroid
        if (!from.x.isFinite() || !from.y.isFinite() || !to.x.isFinite() || !to.y.isFinite()) return current
        val center = Offset(change.viewport.width / 2f, change.viewport.height / 2f)
        val ratio = nextScale / current.scale
        // The same video point stays underneath the moving midpoint of the two fingers.
        val nextOffset = (current.offset - (from - center)) * ratio + (to - center)
        return VideoViewportTransform(nextScale, nextOffset).constrained(content)
    }
}

@Stable internal class TwoFingerGestureSession {
    var generation by mutableLongStateOf(0L); private set
    var active = false; private set
    fun begin() { active = true; generation++ }
    fun end() { active = false }
}

/** Only two-pointer sequences are claimed; an already-started one-finger drag keeps ownership. */
@Composable
internal fun Modifier.fullscreenPinchZoom(enabled: Boolean, gestureKey: Any? = Unit,
    onGestureStart: () -> Unit = {}, onGestureEnd: () -> Unit = {}, onTransform: (PinchPanChange) -> Unit): Modifier {
    val transform by rememberUpdatedState(onTransform)
    val start by rememberUpdatedState(onGestureStart)
    val end by rememberUpdatedState(onGestureEnd)
    return if (!enabled) this else pointerInput(enabled, gestureKey) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var event = currentEvent
            var owned = false
            var singleDragClaimed = false
            var pair = emptyList<androidx.compose.ui.input.pointer.PointerId>()
            try {
                while (true) {
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size >= 2 && !singleDragClaimed) {
                        if (!owned) { owned = true; start() }
                        val points = pair.mapNotNull { id -> pressed.find { it.id == id } }
                        if (points.size == 2 && points.all { it.previousPressed }) {
                            val before = (points[0].previousPosition + points[1].previousPosition) / 2f
                            val now = (points[0].position + points[1].position) / 2f
                            val oldSpan = (points[0].previousPosition - points[1].previousPosition).getDistance()
                            val newSpan = (points[0].position - points[1].position).getDistance()
                            transform(PinchPanChange(before, now, if (oldSpan > 1f) newSpan / oldSpan else 1f,
                                Size(size.width.toFloat(), size.height.toFloat())))
                        } else {
                            // Added/lifted pointers establish a new baseline, never a jump.
                            pair = pressed.take(2).map { it.id }
                        }
                    }
                    // Once claimed, quarantine even the last remaining finger through its UP.
                    if (owned) event.changes.forEach { it.consume() }
                    val final = awaitPointerEvent(PointerEventPass.Final)
                    if (!owned && final.changes.any { it.previousPressed && it.pressed && it.isConsumed && it.position != it.previousPosition }) singleDragClaimed = true
                    if (pressed.isEmpty()) break
                    event = awaitPointerEvent(PointerEventPass.Initial)
                }
            } finally { if (owned) end() }
        }
    }
}
