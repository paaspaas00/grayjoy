package com.futo.platformplayer.compose.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.backend.YoutubeChartCategory
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.labelRes
import com.futo.platformplayer.compose.youtubeChartCountry
import java.util.Locale

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun YoutubeChartsHeader(selected: YoutubeChartCategory, onSelect: (YoutubeChartCategory) -> Unit) {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val country = remember(locale) { Locale("", youtubeChartCountry(context)).getDisplayCountry(locale) }
    Column(Modifier.fillMaxWidth().testTag("youtube-charts-header"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.trending_now), Modifier.weight(1f),
                style = if (compactUi()) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.chart_region, country), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("youtube-chart-country"))
        }
        val highlight = rememberTabHighlight()
        Row(highlight.strip(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YoutubeChartCategory.entries.forEach { category ->
                val requester = remember(category) { BringIntoViewRequester() }
                LaunchedEffect(selected == category) { if (selected == category) requester.bringIntoView() }
                AdaptiveFilterChip(highlight = highlight, tabKey = category, selected = selected == category, onClick = { onSelect(category) },
                    label = { Text(stringResource(category.labelRes)) },
                    modifier = Modifier.bringIntoViewRequester(requester).testTag("youtube-chart-${category.name}"))
            }
        }
    }
}
