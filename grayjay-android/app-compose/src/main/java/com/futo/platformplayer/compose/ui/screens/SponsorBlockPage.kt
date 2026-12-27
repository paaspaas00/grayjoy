package com.futo.platformplayer.compose.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.sponsorblock.SponsorBlockCategory
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource

@Composable
internal fun SponsorBlockPage(
    enabled: Boolean, automatic: Boolean, notices: Boolean, categories: Set<SponsorBlockCategory>,
    enable: (Boolean) -> Unit, setAutomatic: (Boolean) -> Unit, setNotices: (Boolean) -> Unit,
    select: (Set<SponsorBlockCategory>) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize().testTag("sponsorblock-page"), contentPadding = PaddingValues(16.dp)) {
        item("sponsorblock-page-header") { ChoiceIntroduction(PreferenceChoice.SponsorBlock, null) }
        settingsGroup("rules", null, 18.dp) {
            fun option(tag: String, title: Int, hint: Int, checked: Boolean, allowed: Boolean, change: (Boolean) -> Unit) {
                setting(tag, "toggle") {
                    PreferenceRow(stringResource(title), stringResource(hint),
                        Modifier.testTag(tag).toggleable(checked, enabled = allowed, role = Role.Switch, onValueChange = change)) {
                        AdaptiveSwitch(checked, null, enabled = allowed)
                    }
                }
            }
            option("sponsorblock-enabled", R.string.sponsorblock_enabled, R.string.sponsorblock_enabled_description,
                enabled, true, enable)
            option("sponsorblock-auto", R.string.sponsorblock_automatic_skip, R.string.sponsorblock_manual_description,
                automatic, enabled, setAutomatic)
            option("sponsorblock-skip-notices", R.string.sponsorblock_skip_notices, R.string.sponsorblock_skip_notices_description,
                notices, enabled && automatic, setNotices)
        }
        settingsGroup("segments", R.string.sponsorblock_segments_to_skip, 12.dp) {
            SponsorBlockCategory.entries.forEach { category ->
                setting("category-${category.apiValue}", "segment") {
                    val checked = category in categories
                    PreferenceRow(stringResource(category.labelRes), "",
                        Modifier.testTag("segment-${category.apiValue}").toggleable(checked, enabled = enabled, role = Role.Checkbox,
                            onValueChange = { select(if (it) categories + category else categories - category) })) {
                        Checkbox(checked, onCheckedChange = null, enabled = enabled)
                    }
                }
            }
        }
    }
}
