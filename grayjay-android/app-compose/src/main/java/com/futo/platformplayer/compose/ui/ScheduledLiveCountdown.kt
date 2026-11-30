package com.futo.platformplayer.compose.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.futo.platformplayer.compose.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

internal fun countdownLabel(seconds: Long): String {
    val value = seconds.coerceAtLeast(0)
    return if (value >= 3600) "%d:%02d:%02d".format(value / 3600, value / 60 % 60, value % 60)
        else "%d:%02d".format(value / 60, value % 60)
}

@Composable
internal fun ScheduledLiveCountdown(startMs: Long, onStart: () -> Unit) {
    var remaining by remember(startMs) { mutableLongStateOf(((startMs - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)) }
    val latestOnStart by rememberUpdatedState(onStart)
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(startMs) {
        val wasUpcoming = startMs > System.currentTimeMillis()
        while (remaining > 0) {
            delay(250)
            remaining = ((startMs - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
        }
        if (wasUpcoming || System.currentTimeMillis() - startMs < 15 * 60_000L) {
            // If YouTube postpones the actual start, the renewed waiting dialog retries slowly,
            // only while visible, for at most fifteen minutes. Never poll in the background.
            if (!wasUpcoming) delay(15_000L)
            lifecycle.currentStateFlow.first { it.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) }
            latestOnStart()
        }
    }
    Text(if (remaining > 0) stringResource(R.string.live_countdown, countdownLabel(remaining))
        else stringResource(R.string.live_waiting), style = MaterialTheme.typography.headlineSmall)
}
