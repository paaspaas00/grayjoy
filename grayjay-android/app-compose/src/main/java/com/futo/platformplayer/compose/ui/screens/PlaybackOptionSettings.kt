package com.futo.platformplayer.compose.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.rememberPlaybackOptions
import com.futo.platformplayer.compose.background.LiveReminders

@Composable
internal fun HomeOrderPreference() {
    val options = rememberPlaybackOptions()
    var show by remember { mutableStateOf(false) }
    LinkSetting(stringResource(R.string.home_tab_order), stringResource(R.string.home_tab_order_description),
        Icons.Outlined.Reorder, { show = true }, "home-tab-order")
    if (show) {
        var order by remember { mutableStateOf(options.homeOrder) }
        AlertDialog(onDismissRequest = { show = false }, title = { Text(stringResource(R.string.home_tab_order)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.home_tab_order_description), Modifier.padding(bottom = 12.dp))
                order.forEachIndexed { index, feed ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(feed.labelRes), Modifier.weight(1f))
                        IconButton(enabled = index > 0, onClick = { order = order.toMutableList().apply { add(index - 1, removeAt(index)) } },
                            modifier = Modifier.testTag("home-order-up-${feed.name}")) {
                            Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.move_up))
                        }
                        IconButton(enabled = index < order.lastIndex, onClick = { order = order.toMutableList().apply { add(index + 1, removeAt(index)) } }) {
                            Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.move_down))
                        }
                    }
                }
            } }, confirmButton = { TextButton(onClick = { options.homeOrder = order; show = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
internal fun PinchZoomPreference() {
    val options = rememberPlaybackOptions()
    ToggleSetting(stringResource(R.string.pinch_zoom), stringResource(R.string.pinch_zoom_description),
        Icons.Outlined.ZoomIn, options.pinchZoom, { options.pinchZoom = it }, "pinch-zoom")
}

@Composable
internal fun MobileQualityPreference(openPage: (() -> Unit)? = null) {
    val options = rememberPlaybackOptions()
    var show by remember { mutableStateOf(false) }
    fun label(height: Int): String = when (height) {
        -1 -> ""
        0 -> ""
        else -> "${height}p"
    }
    val same = stringResource(R.string.mobile_quality_same)
    val automatic = stringResource(R.string.automatic)
    LinkSetting(stringResource(R.string.mobile_quality), when(options.mobileQuality) { -1 -> same; 0 -> automatic; else -> label(options.mobileQuality) },
        Icons.Outlined.SignalCellularAlt, openPage ?: { show = true }, "mobile-quality")
    if (show) AlertDialog(onDismissRequest = { show = false }, title = { Text(stringResource(R.string.mobile_quality)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            listOf(-1, 0, 144, 240, 360, 480, 720, 1080, 1440, 2160).forEach { value ->
                Row(Modifier.fillMaxWidth().clickable { options.mobileQuality = value; show = false }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(options.mobileQuality == value, onClick = null)
                    Text(when(value) { -1 -> same; 0 -> automatic; else -> label(value) }, Modifier.padding(12.dp))
                }
            }
        } }, confirmButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.cancel)) } })
}

@Composable
internal fun LiveReminderPreference() {
    val context = LocalContext.current
    val options = rememberPlaybackOptions()
    var show by remember { mutableStateOf(false) }
    val reschedule = { LiveReminders.rescheduleAsync(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        options.liveReminders = granted
        reschedule()
    }
    ToggleSetting(stringResource(R.string.live_reminders), stringResource(R.string.live_reminders_description), Icons.Outlined.NotificationsActive,
        options.liveReminders, { enabled ->
            options.liveReminders = enabled
            if (enabled && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            reschedule()
        }, "live-reminders")
    if (options.liveReminders) LinkSetting(stringResource(R.string.live_reminder_advance),
        stringResource(R.string.live_reminder_minutes, options.liveReminderMinutes), Icons.Outlined.Schedule, { show = true }, "live-reminder-minutes")
    if (show) {
        var minutes by remember { mutableFloatStateOf(options.liveReminderMinutes.toFloat()) }
        AlertDialog(onDismissRequest = { show = false }, title = { Text(stringResource(R.string.live_reminder_advance)) }, text = {
            Column {
                Text(stringResource(R.string.live_reminder_minutes, minutes.toInt()))
                Slider(minutes, { minutes = it }, valueRange = 0f..60f, steps = 59)
            }
        }, confirmButton = { TextButton(onClick = { options.liveReminderMinutes = minutes.toInt(); reschedule(); show = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.cancel)) } })
    }
}
