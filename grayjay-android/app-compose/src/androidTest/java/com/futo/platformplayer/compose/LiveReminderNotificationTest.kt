package com.futo.platformplayer.compose

import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import androidx.core.app.NotificationManagerCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.futo.platformplayer.compose.background.LiveReminders
import com.futo.platformplayer.compose.data.ProfileRepository
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.util.UUID

class LiveReminderNotificationTest {
    private val base = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "live-reminder-test-" + UUID.randomUUID()
    private val context = object : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int) =
            base.getSharedPreferences(if (name in setOf("live_reminders_v1", "playback_options")) "$prefix-$name" else name, mode)
    }
    @Before fun removeLeftoverFixtureNotifications() {
        val manager = base.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.filter { it.tag?.startsWith("live-reminder-test-") == true }
            .forEach { manager.cancel(it.tag, it.id) }
    }
    @After fun cleanup() {
        base.getSystemService(NotificationManager::class.java).cancel(prefix, 7041)
        base.deleteSharedPreferences("$prefix-live_reminders_v1")
        base.deleteSharedPreferences("$prefix-playback_options")
    }
    private fun record(profile: String, start: Long) {
        val record = JSONObject().put("profile", profile).put("url", "https://www.youtube.com/watch?v=gjTestLive1")
            .put("title", "Test promemoria Grayjoy").put("start", start).put("notified", false)
        context.getSharedPreferences("live_reminders_v1", Context.MODE_PRIVATE).edit().putString(prefix, record.toString()).commit()
    }
    @Test fun notificationIsLocalProfileScopedAndNotRepeated() {
        Assume.assumeTrue(NotificationManagerCompat.from(base).areNotificationsEnabled())
        val profile = ProfileRepository(base).activeProfileId()
        Assume.assumeFalse(GrayjayPreferences(base, profile).privateSessionEnabled)
        val manager = base.getSystemService(NotificationManager::class.java)
        Assume.assumeTrue(manager.getNotificationChannel("upcoming-lives-v1")?.importance != NotificationManager.IMPORTANCE_NONE)
        PlaybackOptions(context).liveReminders = true
        val start = System.currentTimeMillis() + 600_000
        record(profile, start)
        LiveReminders.notify(context, prefix, start)
        val deadline = android.os.SystemClock.uptimeMillis() + 3000
        var notification = manager.activeNotifications.firstOrNull { it.tag == prefix }
        while (notification == null && android.os.SystemClock.uptimeMillis() < deadline) {
            Thread.sleep(25)
            notification = manager.activeNotifications.firstOrNull { it.tag == prefix }
        }
        assertNotNull(notification)
        assertEquals("Test promemoria Grayjoy", notification!!.notification.extras.getCharSequence("android.title").toString())
        assertEquals(base.packageName, notification.notification.contentIntent.creatorPackage)
        val firstPosted = notification.postTime
        LiveReminders.notify(context, prefix, start)
        assertEquals(firstPosted, manager.activeNotifications.first { it.tag == prefix }.postTime)
    }
    @Test fun protectedProfilesAndDisabledRemindersCannotNotify() {
        PlaybackOptions(context).liveReminders = true
        val start = System.currentTimeMillis() + 600_000
        record("private", start)
        LiveReminders.notify(context, prefix, start)
        val manager = base.getSystemService(NotificationManager::class.java)
        assertFalse(manager.activeNotifications.any { it.tag == prefix })
        record(ProfileRepository(base).activeProfileId(), start)
        PlaybackOptions(context).liveReminders = false
        LiveReminders.notify(context, prefix, start)
        assertFalse(manager.activeNotifications.any { it.tag == prefix })
    }
}
