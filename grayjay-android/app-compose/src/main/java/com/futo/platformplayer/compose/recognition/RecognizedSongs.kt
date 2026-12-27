package com.futo.platformplayer.compose.recognition

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.screens.RemoteBitmapImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Only recognition metadata, never PCM, fingerprints or resolved playback URLs. */
internal class RecognizedSongs(context: Context, private val profile: String) {
    private val app = context.applicationContext
    private val storage by lazy { app.getSharedPreferences("recognized_songs_$profile", Context.MODE_PRIVATE) }
    private fun unavailable() = profile.isBlank() || profile == "private" ||
        com.futo.platformplayer.compose.data.wasProfileDeleted(app, profile)

    private fun read(): List<RecognizedSong> {
        val array = runCatching { JSONArray(storage.getString("songs", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until minOf(array.length(), 200)).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val title = item.optString("title").take(300)
            if (title.isBlank()) return@mapNotNull null
            RecognizedSong(title, item.optString("artist").take(300),
                item.optString("art").takeIf { it.startsWith("https://") && it.length <= 2048 }.orEmpty())
        }.distinctBy { it.title.lowercase() to it.artist.lowercase() }
    }

    suspend fun list() = withContext(Dispatchers.IO) { synchronized(lock) { if (unavailable()) emptyList() else read() } }

    suspend fun update(song: RecognizedSong, remove: Boolean = false): List<RecognizedSong> =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                if (unavailable())
                    return@synchronized emptyList()
                val others = read().filterNot { it.title.equals(song.title, true) && it.artist.equals(song.artist, true) }
                val next = if (remove) others else (listOf(song) + others).take(200)
                val encoded = JSONArray()
                next.forEach { encoded.put(JSONObject().put("title", it.title).put("artist", it.artist).put("art", it.artwork.take(2048))) }
                storage.edit().putString("songs", encoded.toString()).apply()
                next
            }
        }
    private companion object { val lock = Any() }
}

@Composable
internal fun RecognitionHistory(items: List<RecognizedSong>, back: () -> Unit,
    select: (RecognizedSong) -> Unit, remove: (RecognizedSong) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp).testTag("recognition-history-list")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.recognized_songs), style = MaterialTheme.typography.titleLarge)
        }
        if (items.isEmpty()) Text(stringResource(R.string.recognized_empty), Modifier.padding(24.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            items(items, key = { "${it.artist.length}:${it.artist}${it.title}" }) { entry ->
                Row(Modifier.fillMaxWidth().animateItem().clip(MaterialTheme.shapes.medium)
                    .clickable { select(entry) }.padding(start = 10.dp, top = 7.dp, bottom = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (entry.artwork.isBlank()) Icon(Icons.Outlined.MusicNote, null, Modifier.size(48.dp))
                    else RemoteBitmapImage(entry.artwork, MaterialTheme.colorScheme.surfaceVariant,
                        Modifier.size(48.dp).clip(MaterialTheme.shapes.small), cropToBounds = true)
                    Column(Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(entry.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { remove(entry) }) { Icon(Icons.Outlined.Close, stringResource(R.string.remove)) }
                }
            }
        }
    }
}
