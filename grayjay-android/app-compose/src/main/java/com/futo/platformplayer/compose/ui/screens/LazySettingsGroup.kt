package com.futo.platformplayer.compose.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal class SettingsGroupScope {
    internal data class Row(val key: String, val type: String, val content: @Composable () -> Unit)
    internal val rows = mutableListOf<Row>()
    fun setting(key: String, type: String, content: @Composable () -> Unit) {
        rows += Row(key, type, content)
    }
}

/** Each preference is independently prefetched and reused, while keeping the grouped appearance. */
internal fun LazyListScope.settingsGroup(
    key: String,
    titleRes: Int?,
    gap: Dp,
    matches: (String) -> Boolean = { true },
    content: SettingsGroupScope.() -> Unit,
) {
    val rows = SettingsGroupScope().apply(content).rows.filter { matches(it.key) }
    if (rows.isEmpty()) return
    if (titleRes != null) item(key = "$key-heading", contentType = "settings-heading") {
        Text(
            settingsHighlightedText(stringResource(titleRes)),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
    }
    rows.forEachIndexed { index, row ->
        item(key = row.key, contentType = row.type) {
            val top = if (index == 0) 20.dp else 4.dp
            val bottom = if (index == rows.lastIndex) 20.dp else 4.dp
            val shape = RoundedCornerShape(top, top, bottom, bottom)
            Surface(
                modifier = Modifier.fillMaxWidth().padding(bottom = if (index == rows.lastIndex) gap else 2.dp),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Column {
                    row.content()
                }
            }
        }
    }
}
