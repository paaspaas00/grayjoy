package com.futo.platformplayer.compose.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import kotlin.math.*

internal val barTabs = GrayjayDestination.entries.filter { it.showInCompactNavigation }

// Resist small movements around a tab centre. The two halves meet continuously
// at the boundary, so reversing direction never teleports the indicator.
internal fun magneticBarPosition(position: Float): Float {
    val anchor = position.roundToInt()
    val d = position - anchor
    return anchor + d * (.55f + 1.8f * d * d)
}

// The finger has to move slightly back across the boundary to reverse a choice.
internal fun barCandidate(position: Float, previous: Int): Int =
    if (abs(position - previous) <= .57f) previous else position.roundToInt()

@Stable
internal class BarMotion {
    var position by mutableFloatStateOf(Float.NaN)
    var preview by mutableStateOf<GrayjayDestination?>(null)
    var direction by mutableIntStateOf(1)
    fun clear() { position = Float.NaN; preview = null }
}

@Composable
private fun markerCenter(motion: BarMotion, index: Int): State<Float> {
    val drag = motion.position
    val moving = !drag.isNaN()
    // One spring owns the position across down, scrub, release, interruption and back.
    // Only this tiny restart scope reads pointer samples; icons read the spring on draw.
    val animated = animateFloatAsState(
        if (moving) magneticBarPosition(drag) else index.toFloat(),
        spring(if (moving) .86f else .9f, if (moving) 2000f else 580f, visibilityThreshold = .001f),
        label = "navigation-marker",
    )
    // The spring can travel just past Home or Settings. Keep the marker and
    // its icon/label transforms pinned to the same edge until it settles.
    return remember(animated) { derivedStateOf { animated.value.coerceIn(0f, barTabs.lastIndex.toFloat()) } }
}

@Composable
internal fun MotionBar(
    selected: GrayjayDestination, compact: Boolean, motion: BarMotion,
    shortcuts: NavigationShortcutState, interactions: InteractionControls,
    onSelect: (GrayjayDestination) -> Unit,
) {
    val index = barTabs.indexOf(selected).takeIf { it >= 0 } ?: barTabs.lastIndex
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val current by rememberUpdatedState(index)
    val haptics = LocalHapticFeedback.current
    val select by rememberUpdatedState<(Int) -> Unit> { target ->
        motion.direction = (if (target < index) -1 else 1) * (if (rtl) -1 else 1)
        shortcuts.visible = false
        interactions.dismissRecognition()
        onSelect(barTabs[target])
    }
    val hold by rememberUpdatedState<(GrayjayDestination) -> Unit> { dest ->
        if (dest == GrayjayDestination.Search) {
            shortcuts.visible = false; interactions.recognize()
        } else {
            interactions.dismissRecognition(); shortcuts.visible = true
        }
    }
    val center = markerCenter(motion, index)
    DisposableEffect(motion) { onDispose { motion.clear() } }
    val marker = MaterialTheme.colorScheme.secondaryContainer
    val barHeight = if (compact) 64.dp else 80.dp
    NavigationBar(modifier = Modifier.testTag("bottom-navigation-bar")
        .height(barHeight + with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() })) {
        Row(Modifier.fillMaxWidth().height(barHeight).selectableGroup().drawBehind {
            val slot = size.width / barTabs.size
            val pos = center.value
            val cx = (if (rtl) barTabs.size - .5f - pos else pos + .5f) * slot
            val elastic = 1f + .24f * abs(pos - pos.roundToInt())
            val w = min(66.dp.toPx(), slot - 6.dp.toPx()) * elastic
            val h = if (compact) 30.dp.toPx() else 34.dp.toPx()
            drawRoundRect(marker, Offset(cx-w/2f, (size.height-h)/2f - 10.dp.toPx()), Size(w,h), CornerRadius(h/2))
        }.pointerInput(rtl) {
            awaitEachGesture {
                val down = awaitFirstDown(false, PointerEventPass.Initial)
                val slot = size.width.toFloat() / barTabs.size
                fun position(x: Float): Float = ((if (rtl) size.width-x else x) / slot - .5f)
                    .coerceIn(0f, barTabs.lastIndex.toFloat())
                val start = position(down.position.x).roundToInt()
                val dest = barTabs[start]
                val longPress = dest == GrayjayDestination.Library || dest == GrayjayDestination.Search
                var last = start
                var dragged = false
                var held = false
                var cancelled = false
                down.consume()
                try {
                    while (true) {
                        val remaining = viewConfiguration.longPressTimeoutMillis - (currentEvent.changes.first().uptimeMillis - down.uptimeMillis)
                        val event = if (!dragged && !held && longPress) withTimeoutOrNull(remaining.coerceAtLeast(1)) {
                            awaitPointerEvent(PointerEventPass.Initial)
                        } else awaitPointerEvent(PointerEventPass.Initial)
                        if (event == null) {
                            held = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            hold(dest)
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (event.changes.size > 1 || change.isConsumed) cancelled = true
                        change.consume()
                        val delta = change.position - down.position
                        if (change.position.y !in -viewConfiguration.touchSlop..(size.height + viewConfiguration.touchSlop) ||
                            (!dragged && abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x))) cancelled = true
                        if (cancelled || held) break
                        if (abs(delta.x) > viewConfiguration.touchSlop) dragged = true
                        if (dragged) {
                            val p = position(change.position.x)
                            val next = barCandidate(p, last)
                            if (next != last) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            last = next
                            motion.position = p
                            motion.preview = barTabs[next].takeUnless { next == current }
                        }
                        if (!change.pressed) {
                            if (dragged) {
                                if (last != current) select(last)
                            } else select(start)
                            break
                        }
                    }
                } finally { motion.clear() }
            }
        }) {
            barTabs.forEachIndexed { i, destination ->
                val active = motion.preview?.let { it == destination } ?: (index == i)
                val longPress = destination == GrayjayDestination.Library || destination == GrayjayDestination.Search
                Column(Modifier.weight(1f).fillMaxHeight().testTag("nav-${destination.name.lowercase()}")
                    .then(if (destination == GrayjayDestination.Library) Modifier.onGloballyPositioned {
                        shortcuts.anchor = it.boundsInRoot()
                    } else Modifier)
                    .semantics { if (longPress) onLongClick { hold(destination); true } }
                    .selectable(active, role = Role.Tab, onClick = { select(i) }),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.height(if (compact) 30.dp else 34.dp), contentAlignment = Alignment.Center) {
                        Icon(destination.icon, stringResource(destination.titleRes),
                            tint = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(if (compact) 22.dp else 24.dp).graphicsLayer {
                                val near = (1f - abs(center.value - i)).coerceIn(0f,1f)
                                scaleX = 1f + near * .12f; scaleY = scaleX; translationY = -near * 1.5.dp.toPx()
                            })
                    }
                    Box(Modifier.height(20.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(destination.navigationLabelRes), maxLines = 1,
                            modifier = if (!compact) Modifier else Modifier.graphicsLayer {
                                alpha = (1f - abs(center.value - i)).coerceIn(0f, 1f)
                            },
                            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
