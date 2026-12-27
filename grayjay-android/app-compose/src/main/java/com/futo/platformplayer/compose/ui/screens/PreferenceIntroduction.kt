package com.futo.platformplayer.compose.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource

@Composable
internal fun PreferenceIntroduction(page: PreferencePage, active: Boolean) {
    Column(Modifier.fillMaxWidth().testTag("settings-intro-${page.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally) {
        PreferenceIllustration(page, active, Modifier.widthIn(max = if (compactUi()) 222.dp else 276.dp)
            .fillMaxWidth().aspectRatio(300f / 144f))
        Text(stringResource(page.intro), Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun ChoiceIntroduction(option: PreferenceChoice, description: String?) {
    val hint = when (option) {
        PreferenceChoice.SponsorBlock -> R.string.sponsorblock_description
        PreferenceChoice.Theme -> R.string.setup_theme_body
        PreferenceChoice.Language -> R.string.app_language
        PreferenceChoice.Speed -> R.string.pref_hint_speed
        PreferenceChoice.Quality -> R.string.pref_hint_resolution
        PreferenceChoice.AudioQuality -> R.string.pref_hint_bitrate
        PreferenceChoice.AudioLanguage -> R.string.pref_hint_language
        PreferenceChoice.TitleLanguage -> R.string.pref_hint_titles
        PreferenceChoice.SubscriptionFetch -> R.string.pref_hint_fetch
        PreferenceChoice.YoutubeBackend -> R.string.pref_hint_backend
        PreferenceChoice.DuckVolume -> R.string.lower_volume_for_other_audio_description
        PreferenceChoice.Mobile -> R.string.pref_intro_quality
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        PreferenceMiniature(option, Modifier.size(60.dp))
        Text(description ?: stringResource(hint), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
