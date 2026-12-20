package com.futo.platformplayer.compose.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One moving background per strip. Follow scrolling immediately; animate only selection changes. */
internal class TabHighlight(private val scope: CoroutineScope) {
    private var parent: LayoutCoordinates? = null
    private var selected: Any? = null
    private var target by mutableStateOf(Rect.Zero)
    private var from = Rect.Zero
    private var animation: Job? = null
    private val progress = Animatable(1f)
    private fun bounds() = lerp(from, target, progress.value)

    @Composable
    fun strip(modifier: Modifier): Modifier {
        val color = MaterialTheme.colorScheme.secondaryContainer
        val compact = compactControls()
        return modifier.onGloballyPositioned { parent = it }.drawBehind {
            if (target.isEmpty) return@drawBehind
            val rect = bounds()
            val h = minOf(rect.height, maxOf((if (compact) 28.dp else 32.dp).toPx(), rect.height - (if (compact) 20.dp else 16.dp).toPx()))
            clipRect {
                drawRoundRect(color, Offset(rect.left, rect.center.y - h/2), Size(rect.width,h), CornerRadius(11.dp.toPx()))
            }
        }
    }

    private fun placed(key: Any, child: LayoutCoordinates) {
        val root = parent?.takeIf { it.isAttached } ?: return
        if (!child.isAttached) return
        val rect = root.localBoundingBoxOf(child, clipBounds = false)
        if (rect.isEmpty) return
        if (selected == key) { target = rect; return }
        val origin = bounds()
        selected = key
        animation?.cancel()
        from = if (origin.isEmpty) rect else origin
        target = rect
        animation = scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(230))
        }
    }

    @Composable
    fun tab(modifier: Modifier, key: Any, active: Boolean): Modifier {
        val coordinates = remember(key) { arrayOfNulls<LayoutCoordinates>(1) }
        SideEffect { if (active) coordinates[0]?.let { placed(key, it) } }
        return modifier.onGloballyPositioned {
            coordinates[0] = it
            if (active) placed(key, it)
        }
    }
}

@Composable
internal fun rememberTabHighlight(): TabHighlight {
    val scope = rememberCoroutineScope()
    return remember(scope) { TabHighlight(scope) }
}
