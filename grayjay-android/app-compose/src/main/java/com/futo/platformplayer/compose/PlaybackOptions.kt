package com.futo.platformplayer.compose

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.futo.platformplayer.compose.ui.HomeFeedType

internal fun normalizedHomeOrder(names: List<String>): List<HomeFeedType> =
    (names.mapNotNull { name -> HomeFeedType.entries.find { it.name == name } } + HomeFeedType.entries).distinct()

/** Device-wide interaction choices; credentials and source preferences remain profile-isolated. */
internal class PlaybackOptions(context: Context) {
    val storage: SharedPreferences = context.applicationContext.getSharedPreferences("playback_options", Context.MODE_PRIVATE)
    private val prefs = ResilientPreferences(storage)
    var homeOrder: List<HomeFeedType>
        get() = normalizedHomeOrder(prefs.getString("home_order", "").orEmpty().split(','))
        set(value) { prefs.edit().putString("home_order", normalizedHomeOrder(value.map { it.name }).joinToString(",") { it.name }).apply() }
    var pinchZoom: Boolean
        get() = prefs.getBoolean("pinch_zoom", false)
        set(value) { prefs.edit().putBoolean("pinch_zoom", value).apply() }
    var mobileQuality: Int
        get() = prefs.getInt("mobile_quality", 720).takeIf { it in listOf(-1, 0, 144, 240, 360, 480, 720, 1080, 1440, 2160) } ?: 720
        set(value) { prefs.edit().putInt("mobile_quality", value).apply() }
    var liveReminders: Boolean
        get() = prefs.getBoolean("live_reminders", false)
        set(value) { prefs.edit().putBoolean("live_reminders", value).apply() }
    var liveReminderMinutes: Int
        get() = prefs.getInt("live_reminder_minutes", 10).coerceIn(0, 1440)
        set(value) { prefs.edit().putInt("live_reminder_minutes", value.coerceIn(0, 1440)).apply() }
}

@Composable
internal fun rememberPlaybackOptions(): PlaybackOptions {
    val context = LocalContext.current
    val options = remember(context.applicationContext) { PlaybackOptions(context) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(options) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        options.storage.registerOnSharedPreferenceChangeListener(listener)
        onDispose { options.storage.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    // Reading the revision makes callers recompose even though the settings wrapper is stable.
    revision
    return options
}

internal fun isMobileData(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val active = manager.activeNetwork ?: return@runCatching false
    val caps = manager.getNetworkCapabilities(active) ?: return@runCatching false
    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) true
    else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) false
    else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
        // Android normally includes the VPN's underlying transports. On older/OEM systems
        // which omit them, infer only an unambiguous cellular-only connection, never merely
        // the presence of a standby cellular network alongside working Wi-Fi.
        val underlying = manager.allNetworks.mapNotNull(manager::getNetworkCapabilities).filter {
            !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        underlying.any { it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) } &&
            underlying.none { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
    } else false
}.getOrDefault(false)

internal fun playbackQuality(context: Context, usual: Int): Int =
    PlaybackOptions(context).mobileQuality.takeIf { it >= 0 && isMobileData(context) } ?: usual

/** Keep an explicit per-video selection instead of undoing it on every network change. */
internal fun networkQualityUpdate(current: Int?, previousPolicy: Int, nextPolicy: Int): Int? =
    nextPolicy.takeIf { nextPolicy != previousPolicy && (current ?: 0) == previousPolicy }
