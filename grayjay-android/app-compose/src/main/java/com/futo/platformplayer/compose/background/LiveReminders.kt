package com.futo.platformplayer.compose.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import com.futo.platformplayer.compose.MainActivity
import com.futo.platformplayer.compose.GrayjayPreferences
import com.futo.platformplayer.compose.PlaybackOptions
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.data.ProfileRepository
import com.futo.platformplayer.compose.ui.ProfileProtection
import com.futo.platformplayer.compose.ui.VideoUiModel
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal fun liveReminderDelay(startMs: Long, minutes: Int, nowMs: Long): Long =
    (startMs - minutes.coerceIn(0, 1440) * 60_000L - nowMs).coerceAtLeast(0L)

internal object LiveReminders {
    const val PROFILE_EXTRA = "grayjoy.live.profile"
    private const val TAG = "grayjoy-live-reminders"
    private const val FILE = "live_reminders_v1"
    private val lock = Any()
    private val schedulingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private fun storage(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun key(profile: String, url: String) = MessageDigest.getInstance("SHA-256")
        .digest("$profile|$url".toByteArray()).joinToString("") { "%02x".format(it) }

    /** Called when a feed exposes a schedule. WorkManager persists reminders across restarts. */
    fun observe(context: Context, profile: String, videos: List<VideoUiModel>) {
        try { observeSafely(context, profile, videos) }
        catch (error: Exception) {
            com.futo.platformplayer.compose.diagnostics.DiagnosticLog.w("LiveReminders", "Could not save a live reminder", error)
        }
    }

    private fun observeSafely(context: Context, profile: String, videos: List<VideoUiModel>) {
        val now = System.currentTimeMillis()
        val upcoming = videos.filter { it.sourceId == "youtube" && it.scheduledStartAtMs > now }
        if (upcoming.isEmpty()) return
        val owner = ProfileRepository(context).allProfiles().firstOrNull { it.id == profile } ?: return
        if (owner.protection != ProfileProtection.None || profile == "private" || GrayjayPreferences(context, profile).privateSessionEnabled) return
        synchronized(lock) {
            val prefs = storage(context)
            val editor = prefs.edit()
            val toSchedule = mutableListOf<Pair<String, JSONObject>>()
            var retainedCount = prefs.all.size
            prefs.all.forEach { (id, raw) ->
                val start = runCatching { JSONObject(raw as String).optLong("start") }.getOrDefault(0L)
                if (start < now - TimeUnit.DAYS.toMillis(1)) { editor.remove(id); retainedCount-- }
            }
            upcoming.take(128).forEach { video ->
                val url = video.contentUrl.ifBlank { video.id }
                if (!validYoutubeUrl(url)) return@forEach
                val id = key(profile, url)
                val old = runCatching { JSONObject(prefs.getString(id, "").orEmpty()) }.getOrNull()
                if (old?.optLong("start") == video.scheduledStartAtMs) return@forEach
                if (old == null && retainedCount >= 512) return@forEach
                if (old == null) retainedCount++
                val record = JSONObject().put("profile", profile).put("url", url).put("title", video.title.take(300))
                    .put("start", video.scheduledStartAtMs).put("notified", false)
                editor.putString(id, record.toString())
                if (PlaybackOptions(context).liveReminders) toSchedule += id to record
            }
            editor.apply()
            toSchedule.forEach { (id, record) -> enqueue(context, id, record) }
        }
    }

    fun reschedule(context: Context) {
        if (!PlaybackOptions(context).liveReminders) {
            WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
            return
        }
        synchronized(lock) {
            storage(context).all.forEach { (id, raw) ->
                val record = runCatching { JSONObject(raw as String) }.getOrNull() ?: return@forEach
                if (record.optLong("start") > System.currentTimeMillis() && !record.optBoolean("notified")) enqueue(context, id, record)
            }
        }
    }

    fun rescheduleAsync(context: Context) {
        val app = context.applicationContext
        schedulingScope.launch {
            try { reschedule(app) }
            catch (error: Exception) {
                com.futo.platformplayer.compose.diagnostics.DiagnosticLog.w("LiveReminders", "Could not reschedule live reminders", error)
            }
        }
    }

    private fun enqueue(context: Context, id: String, record: JSONObject) {
        val request = OneTimeWorkRequestBuilder<LiveReminderWorker>()
            .setInputData(workDataOf("key" to id, "start" to record.optLong("start")))
            .setInitialDelay(liveReminderDelay(record.optLong("start"), PlaybackOptions(context).liveReminderMinutes,
                System.currentTimeMillis()), TimeUnit.MILLISECONDS).addTag(TAG).build()
        WorkManager.getInstance(context).enqueueUniqueWork("$TAG:$id", ExistingWorkPolicy.REPLACE, request)
    }

    fun scheduledVideo(context: Context, profile: String, url: String): VideoUiModel? = synchronized(lock) {
        if (!validYoutubeUrl(url)) return@synchronized null
        val record = runCatching { JSONObject(storage(context).getString(key(profile, url), "").orEmpty()) }.getOrNull()
            ?: return@synchronized null
        val start = record.optLong("start")
        if (start <= System.currentTimeMillis()) return@synchronized null
        VideoUiModel(url, record.optString("title"), "YouTube", "", "", sourceId = "youtube",
            contentUrl = url, shareUrl = url, isLive = true, scheduledStartAtMs = start)
    }

    internal fun notify(context: Context, id: String, expectedStart: Long) = synchronized(lock) {
        if (!PlaybackOptions(context).liveReminders) return@synchronized
        val prefs = storage(context)
        val record = runCatching { JSONObject(prefs.getString(id, "").orEmpty()) }.getOrNull() ?: return@synchronized
        if (record.optLong("start") != expectedStart || record.optBoolean("notified") ||
            System.currentTimeMillis() > expectedStart + TimeUnit.MINUTES.toMillis(30)) return@synchronized
        val profile = record.optString("profile")
        val owner = ProfileRepository(context).allProfiles().firstOrNull { it.id == profile } ?: return@synchronized
        if (owner.protection != ProfileProtection.None || profile == "private" || GrayjayPreferences(context, profile).privateSessionEnabled) return@synchronized
        val url = record.optString("url")
        if (!validYoutubeUrl(url)) return@synchronized
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return@synchronized
        val channel = "upcoming-lives-v1"
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, context.getString(R.string.live_reminders), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            })
        val intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(url))
            .putExtra(PROFILE_EXTRA, profile).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(context, id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            manager.notify(id, 7041, NotificationCompat.Builder(context, channel)
                .setSmallIcon(android.R.drawable.ic_menu_recent_history)
                .setContentTitle(record.optString("title"))
                .setContentText(context.getString(R.string.live_reminder_notification))
                .setContentIntent(pending).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build())
            prefs.edit().putString(id, record.put("notified", true).toString()).apply()
        } catch (error: SecurityException) {
            com.futo.platformplayer.compose.diagnostics.DiagnosticLog.w("LiveReminders", "Notification permission unavailable", error)
        }
    }

    private fun validYoutubeUrl(url: String): Boolean = runCatching {
        val uri = Uri.parse(url)
        val host = uri.host.orEmpty().lowercase(java.util.Locale.ROOT)
        uri.scheme == "https" && (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com"))
    }.getOrDefault(false)
}

class LiveReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val key = inputData.getString("key") ?: return Result.failure()
        LiveReminders.notify(applicationContext, key, inputData.getLong("start", 0))
        return Result.success()
    }
}
