package com.futo.platformplayer.compose.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal class InteractionFeatures(context: Context) {
    val storage: SharedPreferences = context.applicationContext.getSharedPreferences("interaction_features", Context.MODE_PRIVATE)
    private val prefs = com.futo.platformplayer.compose.ResilientPreferences(storage)
    var leftHanded: Boolean
        get() = prefs.getBoolean("left_handed", false)
        set(value) { prefs.edit().putBoolean("left_handed", value).apply() }
    var recognitionEnabled: Boolean
        get() = prefs.getBoolean("song_recognition", true)
        set(value) { prefs.edit().putBoolean("song_recognition", value).apply() }
    var fullscreenVolumeGesture: Boolean
        get() = prefs.getBoolean("fullscreen_volume_gesture", false)
        set(value) { prefs.edit().putBoolean("fullscreen_volume_gesture", value).apply() }
    var fullscreenBrightnessGesture: Boolean
        get() = prefs.getBoolean("fullscreen_brightness_gesture", false)
        set(value) { prefs.edit().putBoolean("fullscreen_brightness_gesture", value).apply() }
    var autoplayDelaySeconds: Int
        get() = prefs.getInt("autoplay_delay_seconds", 10).coerceIn(0, 120)
        set(value) { prefs.edit().putInt("autoplay_delay_seconds", value.coerceIn(0, 120)).apply() }
}
internal data class InteractionControls(
    val leftHanded: Boolean = false, val recognitionEnabled: Boolean = true,
    val setLeftHanded: (Boolean) -> Unit = {}, val setRecognitionEnabled: (Boolean) -> Unit = {},
    val recognizing: Boolean = false, val recognize: () -> Unit = {},
    val dismissRecognition: () -> Unit = {},
    val volumeGesture: Boolean = false, val brightnessGesture: Boolean = false,
    val setVolumeGesture: (Boolean) -> Unit = {}, val setBrightnessGesture: (Boolean) -> Unit = {},
    val autoplayDelaySeconds: Int = 10, val setAutoplayDelay: (Int) -> Unit = {},
)
internal val LocalInteractionControls = compositionLocalOf { InteractionControls() }

/**
 * Handedness is a physical side. Rows and start/end paddings follow the layout direction, so in a
 * right-to-left layout the left-hand controls belong at the row's end, not its start.
 */
internal val InteractionControls.controlsAtLayoutStart: Boolean
    @Composable @androidx.compose.runtime.ReadOnlyComposable
    get() = leftHanded != (androidx.compose.ui.platform.LocalLayoutDirection.current ==
        androidx.compose.ui.unit.LayoutDirection.Rtl)
internal val LocalBrainrotPlayer = compositionLocalOf { false }

@Composable
internal fun InteractionFeatureHost(profileId: String, resolve: suspend (String) -> VideoUiModel,
    open: (String, Boolean) -> Unit, content: @Composable () -> Unit) {
    val controls = rememberInteractionControls()
    CompositionLocalProvider(LocalInteractionControls provides controls) {
        com.futo.platformplayer.compose.recognition.RecognitionTransitionHost(profileId, resolve, open,
            dismiss = controls.dismissRecognition, isVisible = { controls.recognizing }) {
            PlayerCardTransitionHost(profileId, content)
        }
    }
}

@Composable
internal fun rememberInteractionControls(): InteractionControls {
    val context = LocalContext.current
    val prefs = remember { InteractionFeatures(context) }
    var revision by remember { mutableIntStateOf(0) }
    var recognizing by remember { mutableStateOf(false) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        prefs.storage.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.storage.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val controls = remember(revision, recognizing) { InteractionControls(prefs.leftHanded, prefs.recognitionEnabled,
        { prefs.leftHanded = it }, { prefs.recognitionEnabled = it }, recognizing,
        { if (prefs.recognitionEnabled) recognizing = true else android.widget.Toast.makeText(context,
            com.futo.platformplayer.compose.R.string.recognition_disabled, android.widget.Toast.LENGTH_SHORT).show() },
        { recognizing = false }, prefs.fullscreenVolumeGesture, prefs.fullscreenBrightnessGesture,
        { prefs.fullscreenVolumeGesture = it }, { prefs.fullscreenBrightnessGesture = it },
        prefs.autoplayDelaySeconds, { prefs.autoplayDelaySeconds = it }) }
    return controls
}

@Composable
internal fun Modifier.recognitionBlur(): Modifier {
    val phase = com.futo.platformplayer.compose.recognition.LocalRecognitionTransition.current?.phase
    val radius by animateDpAsState(if (LocalInteractionControls.current.recognizing &&
        phase != com.futo.platformplayer.compose.recognition.RecognitionOpenPhase.Completed) 14.dp else 0.dp,
        tween(180), label = "recognition-background-blur")
    return blur(radius)
}
