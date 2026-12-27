package com.futo.platformplayer.compose.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import kotlinx.coroutines.delay

@Composable
internal fun rememberOpeningVisibility(id: String, opening: Boolean): MutableTransitionState<Boolean> =
    remember(id) { MutableTransitionState(false) }.apply { targetState = opening }

// The text owns the timeline's touch target until the last frame of its exit.
internal val MutableTransitionState<Boolean>.timelineAvailable: Boolean
    get() = !targetState && isIdle

@Composable
internal fun OpeningStatus(visibility: MutableTransitionState<Boolean>, modifier: Modifier = Modifier, music: Boolean = false, skipAds: Boolean = false) {
    key(visibility) {
        val opening = visibility.targetState
        AnimatedVisibility(visibility, modifier, enter = fadeIn(tween(420)), exit = fadeOut(tween(360))) {
            val messages = stringArrayResource(R.array.opening_messages)
            val ads = stringResource(R.string.opening_skip_ads)
            val order = remember(messages.contentHashCode(), music, skipAds, ads) {
                val choices = messages.filterIndexed { i, _ -> !music || i != 1 }
                (if (skipAds) choices + ads else choices).shuffled()
            }
            var index by remember(order) { mutableIntStateOf(0) }
            LaunchedEffect(opening, order) {
                while (opening) {
                    delay(2000)
                    index = (index + 1) % order.size
                }
            }
            Box(Modifier.fillMaxWidth().height(if (music) 48.dp else 56.dp).testTag("opening-status")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }, contentAlignment = Alignment.Center) {
                AnimatedContent(order[index], modifier = Modifier.clipToBounds()
                    .background(if (music) Color.Transparent else Color.Black.copy(alpha = .64f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 6.dp).clipToBounds(),
                    contentAlignment = Alignment.Center, transitionSpec = {
                        (slideInVertically(tween(260)) { -it } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(260)) { it } + fadeOut(tween(180)))
                    }, label = "opening-line") {
                    Text(it, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = if (music) MaterialTheme.colorScheme.onSurface else Color.White)
                }
            }
        }
    }
}
