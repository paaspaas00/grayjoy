package com.futo.platformplayer.compose.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun PlaylistPosition(index: Int, modifier: Modifier) {
    Text((index + 1).toString(), style = MaterialTheme.typography.labelSmall,
        color = Color.White, maxLines = 1, modifier = modifier.testTag("playlist-position-$index")
            .background(Color.Black.copy(alpha = .78f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp))
}
